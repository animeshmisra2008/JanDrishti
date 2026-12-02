# JanDrishti — System Architecture

**Stack Target:** React + TypeScript + Tailwind CSS (PWA) | Python + FastAPI | PostgreSQL | Google Gemini API | Google Maps Platform | Google Cloud Run

---

## 1. Architectural Decisions & Stack Trade-Offs

### Reconciling Mobile Audit Context (`CONTEXT.md`) with Web/PWA Stack
`CONTEXT.md` captures defects from a native Android app (`WorkManager`, `EncryptedSharedPreferences`, `Photo Picker`, `48dp` rules). Implementing JanDrishti as a **mobile-first React + TypeScript PWA** on **FastAPI + PostgreSQL + Cloud Run** introduces deliberate trade-offs:

| Domain | Native Android Reference (`CONTEXT.md`) | JanDrishti PWA + FastAPI Architecture | Trade-Off & Mitigation |
|---|---|---|---|
| **Photo Capture / Picker** | Android Photo Picker (`ACTION_PICK_IMAGES`), zero `READ_EXTERNAL_STORAGE` | `<input type="file" accept="image/*" capture="environment">` / File Picker | Chromium on Android invokes the OS Photo Picker automatically with zero storage permissions. Trade-off: no custom live camera overlay; acceptable for `<30s` MVP. |
| **Offline Queue** | OS-scheduled `WorkManager` | **IndexedDB outbox** + Service Worker Background Sync (where supported) + foreground flush on `online`/app load | Browsers cannot guarantee background execution after tab termination on all OSes (notably iOS Safari). Mitigation: persist drafts/blobs in IndexedDB across restarts and auto-flush immediately on reopen/reconnect. Wrap in TWA/Capacitor post-MVP if OS-level background upload is required. |
| **Credential Storage** | Android Keystore `EncryptedSharedPreferences` | **In-memory short-lived JWT access token (`15m`)** + **`HttpOnly; Secure; SameSite=Lax` rotating refresh cookie** | Browser `localStorage` is vulnerable to XSS; `HttpOnly` cookies keep refresh tokens invisible to JS. Access token stays in React state/memory only. |
| **Touch Targets** | `48dp × 48dp` | `min-h-12 min-w-12` (`48px × 48px` CSS pixels) | CSS pixels map directly to density-independent sizing across mobile viewports (`width=device-width, initial-scale=1`). |
| **Maps & Geocoding** | Google Maps Android SDK | Google Maps JavaScript API (`@vis.gl/react-google-maps` or REST proxy) + Backend Geocoding/Places proxy | Backend proxy keeps Google Maps server keys off the client where possible; browser restricts Maps JS API key by HTTP referrer. |
| **Geospatial Queries** | Native/API radius filter | PostgreSQL indexed bounding-box + SQL **Haversine** formula | Avoids mandatory PostGIS extension setup on managed hackathon Postgres while keeping radius queries accurate and fast (`<20ms` for MVP scale). Upgrade path to PostGIS `GEOGRAPHY(Point, 4326)` is non-breaking. |

### Architecture Guardrails
- **Modular monolith backend:** Clean FastAPI routers, service layer, repository/DB layer, and AI adapter module — zero unnecessary microservices.
- **Server-side AI & secrets:** Gemini API key and OTP provider secrets exist exclusively on FastAPI.
- **Deterministic state:** Database transactions and explicit FastAPI guards own authentication, report creation, duplicate linkage, and status transitions; Gemini outputs are strictly advisory.

---

## 2. High-Level System Architecture

```text
+-------------------------------------------------------------------+
|                   Citizen Browser / Mobile PWA                    |
|  React + TypeScript + Tailwind CSS + Vite PWA                     |
|  - Shell (<1s load) & i18n (9+ Indian languages)                  |
|  - Photo Capture/Picker + Client Resize & EXIF Strip              |
|  - IndexedDB Offline Draft & Outbox Queue                         |
|  - In-Memory Access Token + HttpOnly Refresh Cookie               |
+------------------------+-----------------------+------------------+
                         | HTTPS (15-30s timeout)| Maps JS SDK (Referrer-restricted)
                         v                       v
+----------------------------------------+   +----------------------+
|     Google Cloud Run: FastAPI API      |   | Google Maps Platform |
|  - Auth & OTP Module (JWT + Rotation)  |   | (Map Tiles/Pin UI)   |
|  - Reports, Toilets & Discovery API    |   +----------------------+
|  - Idempotency Guard                   |
|  - Structured Redacting Logger         |
|  - Gemini AI Orchestrator (Strict JSON)|
|  - Geocoding / Places Proxy            |
+--------+--------------------+----------+
         |                    |
         v                    v
+----------------+   +-------------------------------+
|  PostgreSQL    |   | External Managed APIs         |
|  - Users       |   | - Google Gemini API           |
|  - Reports     |   |   (Vision + Text structured)  |
|  - Evidence    |   | - Google Maps Geocoding/Places|
|  - Toilets     |   | - Google Cloud Storage (Media)|
|  - Idempotency |   | - SMS OTP Gateway (Mock/Prod) |
+----------------+   +-------------------------------+
```

---

## 3. Component Responsibilities

### 3.1 Frontend (`frontend/` — React + TypeScript + Tailwind)
- **`app/` & `router/`:** Lightweight SPA routes (`/`, `/discover`, `/toilets`, `/report`, `/reports/:id`, `/my-reports`, `/profile`) with lazy-loaded heavy views (maps) so initial bundle loads in `<1s`.
- **`features/auth/`:** `+91` phone input (`[6-9]\d{9}`), persistent inline errors, non-blocking Back navigation during OTP countdown, silent refresh interceptor (never auto-retrying `4xx`).
- **`features/report/`:** Photo picker/camera input, canvas-based image compression (`<=1280px`, JPEG ~`0.8`, strips EXIF GPS/device tags), Gemini pre-fill integration, searchable 12-category picker, editable address/landmark/description, sticky unclipped `Submit` CTA.
- **`features/offline/`:** IndexedDB wrapper (`drafts` and `outbox` stores), `Idempotency-Key` UUID generator, online/offline listener, bounded `AbortController` (`25s` timeout), queue UI badge.
- **`features/discovery/`:** Guest-accessible Nearby Issues and Public Toilets map/list, loading skeletons, `0`-result empty states with `Expand Radius` & `Retry`.
- **`features/i18n/`:** Locale context + lazy JSON dictionaries (`en`, `hi`, `mr`, `ta`, `te`, `kn`, `bn`, `gu`, `ml`, `pa`), accessible language selector modal with explicit Close button.

### 3.2 Backend (`backend/` — Python + FastAPI)
- **`api/v1/`:** Versioned REST endpoints with Pydantic v2 request/response validation and unified error envelope.
- **`core/security.py`:** JWT mint/verify (`HS256` or `RS256`), refresh token hashing + rotation + reuse detection, OTP rate limiting (`max 5 requests / 15m` per phone/IP).
- **`core/logging.py`:** JSON structured logging with mandatory redaction filter stripping `Authorization`, `Cookie`, OTPs, phone numbers, emails, API keys, and raw high-precision coordinates in production.
- **`services/ai_service.py`:** Google GenAI SDK wrapper enforcing JSON schema outputs, `15s` Gemini timeout, deterministic post-validation (category enum check, max tag count, character limits), and safe fallbacks.
- **`services/storage_service.py`:** Media upload abstraction (`GCSStorage` in Cloud Run, `LocalDiskStorage` in local dev) validating MIME magic bytes (`image/jpeg`, `image/png`, `image/webp`) and max file size (`5 MB`).
- **`services/report_service.py`:** Idempotency lookup, spatial bounding-box + Haversine query, atomic status transition state machine, citizen verification gate.
- **`services/geo_service.py`:** Google Geocoding & Places Autocomplete proxy with short-query (`<=3` comma segments) support and graceful coordinate-only fallback.

---

## 4. Key Data Flows

### 4.1 Photo-First Reporting Flow
1. Citizen picks/captures image → client resizes to max `1280px` & strips EXIF via `<canvas>` export (`blob`).
2. Client obtains coarse/precise browser coordinates (or manual locality center).
3. Client uploads image + rounded coords (e.g., 4 decimals ~11m for landmark lookup) to `POST /api/v1/ai/analyze-report-image`.
4. Backend stores temporary/draft upload or analyzes bytes in-memory with Gemini Vision + reverse geocodes landmark via Google Maps Geocoding.
5. Backend returns validated JSON: `{ quality_check, suggested_category, tags, draft_description, suggested_landmark, ai_confidence }`.
6. Client populates editable form; concurrently queries `GET /api/v1/reports/duplicates?lat=...&lng=...&category=...&q=...` to check nearby open reports.
7. Citizen edits if needed and taps **Submit** → `POST /api/v1/reports` with `Idempotency-Key`.

### 4.2 Offline Outbox Flow
1. If `navigator.onLine === false` OR `POST /api/v1/reports` times out (`25s`) / fails with `5xx`/network error:
   - Report payload + compressed photo `Blob` + `Idempotency-Key` remain in IndexedDB `outbox` with `status = "queued"`.
   - **Never** queue or auto-retry `4xx` validation/auth errors (`400`, `401`, `403`, `422`); mark `failed` with inline user action (e.g., "Sign in again to send").
2. When `window` receives `online` event, app launches, or user taps **Retry**:
   - Outbox worker acquires lock, sets item `submitting`, uploads photo via `POST /api/v1/media` (if not already uploaded), then calls `POST /api/v1/reports` with the same `Idempotency-Key`.
   - On `200`/`201`, removes item from `outbox` and updates local cache.

### 4.3 Authentication Flow
1. Guest visits `/` → `GET /api/v1/reports` & `GET /api/v1/toilets` succeed with zero auth cookies/headers.
2. Citizen attempts write action → enters `+91` 10-digit number → `POST /api/v1/auth/otp/request`.
3. Citizen enters 6-digit OTP → `POST /api/v1/auth/otp/verify`.
4. Backend verifies OTP (constant-time comparison), upserts `users` row, issues:
   - JSON body: `{ access_token, expires_in: 900, user }`
   - Header: `Set-Cookie: jd_refresh=<opaque_token>; HttpOnly; Secure; SameSite=Lax; Path=/api/v1/auth`
5. When access token nears expiry or returns `401`, client calls `POST /api/v1/auth/refresh` once; backend rotates refresh token family and returns fresh access token.

---

## 5. Deployment Architecture (Google Cloud Run)

- **Frontend Hosting:** Built static Vite bundle served via Cloud Run (Nginx/FastAPI static mount for single-container hackathon simplicity, or Firebase Hosting / Cloud Storage CDN). **Single Cloud Run service serving FastAPI + built React static assets** eliminates CORS/cookie cross-site friction (`SameSite=Lax` works natively on same origin) and deploys in one `gcloud run deploy` command.
- **Database:** Cloud SQL for PostgreSQL (or managed PostgreSQL e.g. Neon/Supabase with TLS `sslmode=require`).
- **Media Bucket:** Google Cloud Storage bucket with private object access + signed/proxied read URLs (or public-read prefix strictly for sanitised report images without user PII).
- **Secrets:** Cloud Run Secret Manager environment injection (`GEMINI_API_KEY`, `JWT_SECRET`, `DATABASE_URL`, `MAPS_SERVER_API_KEY`, `OTP_PROVIDER_KEY`).

### Single-Service Same-Origin Advantage for MVP
Serving the React build from FastAPI (or behind one Cloud Run URL / Firebase rewrite) gives:
1. Same-origin `HttpOnly` refresh cookies without third-party cookie blocking on Safari/Chrome.
2. Single deployment pipeline and healthcheck.
3. Clean separation in source directories (`frontend/` and `backend/`) so splitting into independent CDN + API services post-hackathon takes zero code changes.
