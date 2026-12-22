import type { TokenResponse, User } from "./types";

/**
 * Session persistence tradeoff
 * ----------------------------
 * Tokens are kept in `localStorage` under one key so a page refresh does not sign the
 * operator out and multiple tabs share the rotated refresh token. The downside is that
 * any script running on this origin (XSS) can read them. We mitigate by never rendering
 * raw HTML from API data, keeping the dashboard same-origin only, and rotating refresh
 * tokens on every refresh (backend revokes the previous token family on reuse). If the
 * deployment threat model forbids persistent tokens, swap this module for an in-memory
 * store plus an httpOnly refresh cookie on the backend; nothing else needs to change.
 */
const STORAGE_KEY = "jandrishti.session.v1";

export interface Session {
  accessToken: string;
  refreshToken: string;
  user: User;
}

type Listener = (session: Session | null) => void;

const listeners = new Set<Listener>();
let current: Session | null | undefined;

function read(): Session | null {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<Session>;
    if (
      typeof parsed.accessToken !== "string" ||
      typeof parsed.refreshToken !== "string" ||
      !parsed.user ||
      typeof parsed.user.id !== "string"
    ) {
      return null;
    }
    return parsed as Session;
  } catch {
    return null;
  }
}

export function getSession(): Session | null {
  if (current === undefined) current = read();
  return current;
}

export function subscribeSession(listener: Listener): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

function emit() {
  const snapshot = current ?? null;
  listeners.forEach((listener) => listener(snapshot));
}

export function setSession(session: Session | null): void {
  current = session;
  try {
    if (session) window.localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
    else window.localStorage.removeItem(STORAGE_KEY);
  } catch {
    // Storage may be unavailable (private mode/quota); keep the in-memory session.
  }
  emit();
}

export function sessionFromTokens(tokens: TokenResponse): Session {
  return {
    accessToken: tokens.access_token,
    refreshToken: tokens.refresh_token,
    user: tokens.user,
  };
}

export function updateSessionUser(user: User): void {
  const s = getSession();
  if (!s) return;
  setSession({ ...s, user });
}

// Cross-tab sync: another tab refreshed or logged out.
if (typeof window !== "undefined") {
  window.addEventListener("storage", (event) => {
    if (event.key !== STORAGE_KEY) return;
    current = read();
    emit();
  });
}
