import { getSession, sessionFromTokens, setSession } from "./session";
import type {
  OperatorActionStatus,
  TokenResponse,
  MediaUploadResponse,
  ReportDetail,
} from "./types";

const RAW_BASE = (import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8000").trim().replace(/\/+$/, "");

const API_SUFFIX = "/api/v1";
const HAS_SUFFIX = RAW_BASE.endsWith(API_SUFFIX);

/** Origin serving `/api/v1/media/...` and `/static/...` assets (base URL minus `/api/v1`). */
export const API_ORIGIN = HAS_SUFFIX ? RAW_BASE.slice(0, -API_SUFFIX.length) : RAW_BASE;
/** Full API root, e.g. `http://localhost:8000/api/v1`. */
export const API_ROOT = HAS_SUFFIX ? RAW_BASE : `${RAW_BASE}${API_SUFFIX}`;

/** Resolve relative media URLs (e.g. `/api/v1/media/<id>`) against the API origin. */
export function resolveMediaUrl(url: string | null | undefined): string | null {
  if (!url) return null;
  if (/^https?:\/\//i.test(url) || url.startsWith("data:") || url.startsWith("blob:")) return url;
  return `${API_ORIGIN}${url.startsWith("/") ? "" : "/"}${url}`;
}

export interface ApiErrorDetail {
  field?: string;
  reason?: string;
  [key: string]: unknown;
}

export class ApiError extends Error {
  readonly code: string;
  readonly details: ApiErrorDetail[];
  readonly requestId: string | null;
  readonly status: number;
  readonly retryAfter: number | null;

  constructor(args: {
    code: string;
    message: string;
    details?: ApiErrorDetail[];
    requestId?: string | null;
    status: number;
    retryAfter?: number | null;
  }) {
    super(args.message);
    this.name = "ApiError";
    this.code = args.code;
    this.details = args.details ?? [];
    this.requestId = args.requestId ?? null;
    this.status = args.status;
    this.retryAfter = args.retryAfter ?? null;
  }
}

export function isApiError(error: unknown): error is ApiError {
  return error instanceof ApiError;
}

export function getErrorMessage(error: unknown): string {
  if (error instanceof ApiError) return error.message;
  if (error instanceof Error) return error.message;
  return "Something went wrong.";
}

const REQUEST_TIMEOUT_MS = 25_000;

function parseRetryAfter(value: string | null): number | null {
  if (!value) return null;
  const seconds = Number(value);
  if (Number.isFinite(seconds) && seconds >= 0) return Math.ceil(seconds);
  const date = Date.parse(value);
  if (Number.isFinite(date)) return Math.max(0, Math.ceil((date - Date.now()) / 1000));
  return null;
}

async function toApiError(response: Response): Promise<ApiError> {
  const retryAfter = parseRetryAfter(response.headers.get("Retry-After"));
  let code = `HTTP_${response.status}`;
  let message = response.statusText || "Request failed.";
  let details: ApiErrorDetail[] = [];
  let requestId: string | null = null;

  const text = await response.text().catch(() => "");
  if (text) {
    try {
      const body = JSON.parse(text) as {
        error?: { code?: string; message?: string; details?: unknown; request_id?: string };
        detail?: unknown;
      };
      const env = body.error;
      if (env && typeof env === "object") {
        if (typeof env.code === "string") code = env.code;
        if (typeof env.message === "string") message = env.message;
        if (Array.isArray(env.details)) details = env.details as ApiErrorDetail[];
        if (typeof env.request_id === "string") requestId = env.request_id;
      } else if (typeof body.detail === "string") {
        message = body.detail;
      }
    } catch {
      // Non-JSON error body; keep the HTTP status fallback text.
    }
  }

  if (response.status === 0) message = "Network error.";

  return new ApiError({ code, message, details, requestId, status: response.status, retryAfter });
}

function networkError(): ApiError {
  return new ApiError({
    code: "NETWORK_ERROR",
    message: `Cannot reach the JanDrishti server at ${API_ORIGIN}. Check that the backend is running and reachable.`,
    status: 0,
  });
}

function timeoutError(): ApiError {
  return new ApiError({
    code: "TIMEOUT",
    message: "The server took too long to respond. Please try again.",
    status: 0,
  });
}

interface RequestOptions {
  method?: "GET" | "POST" | "PATCH" | "PUT" | "DELETE";
  body?: unknown;
  formData?: FormData;
  auth?: boolean;
  signal?: AbortSignal;
  timeoutMs?: number;
}

async function rawFetch<T>(url: string, init: RequestInit, timeoutMs: number): Promise<T> {
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), timeoutMs);
  const external = init.signal;
  if (external) {
    if (external.aborted) controller.abort();
    else external.addEventListener("abort", () => controller.abort(), { once: true });
  }
  let response: Response;
  try {
    response = await fetch(url, { ...init, signal: controller.signal });
  } catch (error) {
    if (external?.aborted) throw error;
    if (controller.signal.aborted && !external?.aborted) throw timeoutError();
    throw networkError();
  } finally {
    window.clearTimeout(timer);
  }

  if (response.status === 204) return undefined as T;
  if (!response.ok) throw await toApiError(response);
  if (response.status === 202 && response.headers.get("content-length") === "0") return undefined as T;
  const text = await response.text();
  if (!text) return undefined as T;
  try {
    return JSON.parse(text) as T;
  } catch {
    throw new ApiError({
      code: "INVALID_RESPONSE",
      message: "The server returned an unreadable response.",
      status: response.status,
    });
  }
}

let refreshInFlight: Promise<boolean> | null = null;

/** Single-flight refresh: concurrent 401s share one `/auth/refresh` call. */
export function refreshSession(): Promise<boolean> {
  if (refreshInFlight) return refreshInFlight;
  const session = getSession();
  if (!session?.refreshToken) return Promise.resolve(false);

  refreshInFlight = (async () => {
    try {
      const tokens = await rawFetch<TokenResponse>(
        `${API_ROOT}/auth/refresh`,
        {
          method: "POST",
          headers: { "Content-Type": "application/json", Accept: "application/json" },
          body: JSON.stringify({ refresh_token: session.refreshToken }),
        },
        REQUEST_TIMEOUT_MS,
      );
      setSession(sessionFromTokens(tokens));
      return true;
    } catch {
      setSession(null);
      return false;
    } finally {
      refreshInFlight = null;
    }
  })();

  return refreshInFlight;
}

/**
 * Core JSON/form request helper.
 * - Adds `Authorization: Bearer` when a session exists.
 * - On 401 for authenticated calls, refreshes once (single-flight) and replays the request.
 * - Never auto-retries other 4xx responses.
 */
export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { method = "GET", body, formData, auth = true, signal, timeoutMs = REQUEST_TIMEOUT_MS } = options;
  const url = path.startsWith("http") ? path : `${API_ROOT}${path.startsWith("/") ? "" : "/"}${path}`;

  const buildInit = (): RequestInit => {
    const headers: Record<string, string> = { Accept: "application/json" };
    const session = auth ? getSession() : null;
    if (session?.accessToken) headers.Authorization = `Bearer ${session.accessToken}`;
    let payload: BodyInit | undefined;
    if (formData) {
      payload = formData;
    } else if (body !== undefined) {
      headers["Content-Type"] = "application/json";
      payload = JSON.stringify(body);
    }
    return { method, headers, body: payload, signal };
  };

  try {
    return await rawFetch<T>(url, buildInit(), timeoutMs);
  } catch (error) {
    if (auth && error instanceof ApiError && error.status === 401 && getSession()) {
      const refreshed = await refreshSession();
      if (refreshed) {
        try {
          return await rawFetch<T>(url, buildInit(), timeoutMs);
        } catch (retryError) {
          if (retryError instanceof ApiError && retryError.status === 401) setSession(null);
          throw retryError;
        }
      }
    }
    throw error;
  }
}

// ---------------------------------------------------------------------------
// Endpoint helpers
// ---------------------------------------------------------------------------

export const authApi = {
  requestOtp(phone: string) {
    return apiRequest<{
      challenge_id: string;
      expires_in_seconds: number;
      resend_after_seconds: number;
      dev_otp?: string | null;
    }>("/auth/otp/request", { method: "POST", body: { phone }, auth: false });
  },
  verifyOtp(challengeId: string, otp: string) {
    return apiRequest<TokenResponse>("/auth/otp/verify", {
      method: "POST",
      body: { challenge_id: challengeId, otp },
      auth: false,
    });
  },
  async logout(refreshToken: string) {
    await apiRequest<void>("/auth/logout", { method: "POST", body: { refresh_token: refreshToken } });
  },
  me() {
    return apiRequest<import("./types").User>("/users/me");
  },
};

export const operatorApi = {
  summary(signal?: AbortSignal) {
    return apiRequest<import("./types").OperatorSummary>("/operator/summary", { signal });
  },
  listReports(
    params: { status?: string; category?: string; q?: string; limit: number; offset: number },
    signal?: AbortSignal,
  ) {
    const search = new URLSearchParams();
    if (params.status) search.set("status", params.status);
    if (params.category) search.set("category", params.category);
    if (params.q) search.set("q", params.q);
    search.set("limit", String(params.limit));
    search.set("offset", String(params.offset));
    return apiRequest<import("./types").OperatorListResponse>(`/operator/reports?${search.toString()}`, {
      signal,
    });
  },
  getReport(id: string, signal?: AbortSignal) {
    return apiRequest<ReportDetail>(`/operator/reports/${encodeURIComponent(id)}`, { signal });
  },
  updateStatus(id: string, body: { status: OperatorActionStatus; note?: string; team?: string }) {
    return apiRequest<ReportDetail>(`/operator/reports/${encodeURIComponent(id)}/status`, {
      method: "PATCH",
      body,
    });
  },
  addUpdate(id: string, note: string) {
    return apiRequest<ReportDetail>(`/operator/reports/${encodeURIComponent(id)}/updates`, {
      method: "POST",
      body: { note },
    });
  },
  resolve(id: string, body: { resolution_media_id: string; note?: string }) {
    return apiRequest<ReportDetail>(`/operator/reports/${encodeURIComponent(id)}/resolve`, {
      method: "POST",
      body,
    });
  },
  uploadResolution(file: File) {
    const form = new FormData();
    form.append("file", file);
    form.append("kind", "resolution");
    return apiRequest<MediaUploadResponse>("/media", { method: "POST", formData: form, timeoutMs: 60_000 });
  },
};
