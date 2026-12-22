# JanDrishti — System Architecture

**Target stack:** Native Android (Kotlin, Jetpack Compose) · React + TypeScript operator dashboard · Python FastAPI backend · PostgreSQL + PostGIS · S3-compatible object storage · Docker Compose for local development.

**No AI layer exists.** There is no Gemini/Azure AI/LLM/ML dependency, no embeddings, no vector store, and no AI-generated content or judgements anywhere in the system.

---

## 1. Architectural Overview

```text
        +-----------------------------------+
        |   Android Citizen App (primary)   |
        |   Kotlin · Jetpack Compose M3     |
        |   Hilt · Retrofit/OkHttp · Room   |
        |   WorkManager · CameraX · DataStore|
        +----------------+------------------+
                         | HTTPS JSON / multipart (20-30s timeout)
                         v
+----------------------------------+       +------------------------------+
| FastAPI Modular Monolith (:8000) |<------| Operator Dashboard (React TS)|
|  api/v1 routers                  | HTTPS |  Vite · Tailwind · TanStack  |
|  services (business rules)       |       |  Query · RHF · Zod · Router  |
|  repositories (SQLAlchemy/PostGIS)|      +------------------------------+
|  core (security, logging, errors)|
+------+-----------------+---------+
       |                 |
       v                 v
+----------------+  +----------------------+
| PostgreSQL 16  |  | S3-compatible storage|
| + PostGIS 3.4  |  | (MinIO in compose;   |
| geography,     |  |  local disk default) |
| GIST index     |  +----------------------+
+----------------+
```

Single backend serves both clients through one versioned contract (`docs/API_SPEC.md`), keeping Android and dashboard development independent.

---

## 2. Component Responsibilities

### 2.1 Android application (`android/`)
Native Kotlin app, feature-based packages with manual dependency injection via Hilt.

```text
android/
├── app/                      # Application, MainActivity, NavHost, DI entry
└── core/
    ├── common/               # Result wrappers, formatters, constants
    ├── database/             # Room database, Draft/Outbox/Cache DAOs & entities
    ├── datastore/            # Preferences DataStore for tokens & preferences
    ├── designsystem/         # Material3 theme, colors, reusable components
    ├── location/             # Android LocationManager wrapper, permission helpers
    └── network/              # Retrofit API, OkHttp auth interceptor, DTOs, mappers
└── feature/
    ├── nearby/               # Nearby dashboard (list + schematic map)
    ├── reports/              # Camera capture, report form, duplicates, submitted
    ├── tracking/             # Report detail, timeline, support, verification
    ├── toilets/              # Public toilet discovery with filters
    ├── authentication/       # Phone + OTP sign-in
    └── profile/              # Profile, language preference, own reports, sign out
```

- **UI layer:** Compose screens + ViewModels exposing `StateFlow<UiState>`.
- **Domain layer:** Use cases / pure validators (phone regex, title/description, photo checks, status labels).
- **Data layer:** Retrofit remote source, Room local source, DataStore session; repositories combine them.
- **Offline sync:** `ReportOutbox` table in Room + `SyncOutboxWorker` (WorkManager, `CONNECTED` constraint, exponential backoff, unique work name). Worker uploads image → creates report with stored `Idempotency-Key` → marks `SUBMITTED` with returned tracking code, or `FAILED` with error. HTTP `4xx` stops automatic retry; network/`5xx` retries with backoff.
- **No storage permissions:** CameraX writes into app-private `filesDir`; picker uses `ActivityResultContracts.PickVisualMedia` (Photo Picker).
- **Location:** Platform `LocationManager` (precise or approximate), graceful fallback to manual locality/default demo location. No Google Maps SDK/API key is required; "Map" view is a deterministic schematic plotting relative coordinates.
- **String resources:** all user-facing strings in `res/values/strings.xml`, ready for translation into the 10 supported locales.

### 2.2 Operator dashboard (`dashboard/`)
Separate React application for sanitation operators.
- **Routing:** React Router (`/login`, `/`, `/reports/:id`), protected layout.
- **Server state:** TanStack Query for fetching/caching/invalidation.
- **Forms/validation:** React Hook Form + Zod (login, filters, status actions, resolution upload).
- **UI:** Tailwind CSS + shadcn/ui-style local components (button, card, badge, input, select, table, dialog); desktop command-centre layout.
- **Auth:** Access token held in memory; refresh token stored in `localStorage` (dashboard-only; contains no PII). Automatic single refresh on `401`; never retries other `4xx`.
- **API base URL:** `VITE_API_BASE_URL` (default `http://localhost:8000`).

### 2.3 Backend (`backend/`)
Modular monolith:
```text
backend/app/
├── main.py               # FastAPI app, middleware, routers, exception handlers
├── core/                 # settings, database, security (JWT/OTP hashing), logging, errors
├── models/               # SQLAlchemy 2.0 ORM models + enums
├── schemas/              # Pydantic v2 request/response models
├── api/v1/               # Routers: health/config, auth, users, locations, media, reports, toilets, operator
├── services/             # Business logic: auth, reports, duplicates, operator workflow, media, geo
├── repositories/         # DB queries incl. PostGIS spatial queries
├── data/                 # Bundled locality table & categories/status/language constants
├── storage/              # StorageBackend: LocalStorage / S3Storage (boto3)
└── seed.py               # Idempotent demo seed (operator, citizen, reports, toilets, images)
```
- **Determinism:** report lifecycle transitions are validated in services and applied within a DB transaction. No ML components.
- **Spatial queries:** `reports.location` and `public_toilets.location` are `geography(Point, 4326)` populated by triggers from `latitude`/`longitude`, GIST-indexed. PostgreSQL path uses `ST_DWithin(location, ST_SetSRID(ST_MakePoint(:lng,:lat),4326)::geography, :radius)` and `ST_Distance(...)` for ordering. A pure-Python haversine fallback exists only for SQLite test/quick-local mode.
- **Auth:** OTP hashed with HMAC-SHA256 (`OTP_HASH_SECRET`); compare with `hmac.compare_digest`; 5-minute expiry; 5 attempts; request rate-limit 5/15 min. `OTP_DEV_MODE=true` returns `dev_otp` and uses `OTP_DEV_CODE` (default `123456`) — forbidden in production.
- **Tokens:** JWT access (HS256, 15 min) + opaque refresh (14 days, stored SHA-256 hash, rotation + family reuse detection). Logout revokes family.
- **Media:** Pillow validation (decode, dimensions), re-encode to strip metadata, 5 MB cap, MIME allowlist; local disk (`MEDIA_ROOT`, served by FastAPI) or S3-compatible (MinIO) via `boto3`.
- **Idempotency:** `idempotency_keys` table stores user, key, request hash, response status/body.
- **Duplicate detection:** SQL radius query + same category + optional word-token overlap (stop-words removed); factual explanation string. Never merges.
- **Errors/logging:** unified JSON envelope; request-id middleware; production logger redacts Authorization/Cookie headers, OTPs, tokens, phones, emails, coordinates.

### 2.4 Database (`backend/alembic/`)
PostgreSQL 16 with PostGIS. Alembic owns schema creation in production; `Base.metadata.create_all` is used for SQLite test/quick-local mode. See `docs/DATABASE_SCHEMA.md`.

---

## 3. Key Data Flows

### 3.1 Photo-first report (online)
1. CameraX capture → local file; or Photo Picker → copy into app cache.
2. Client decodes bounds, checks size/type/min dimensions, samples brightness → optional dim hint.
3. User selects category (chips), enters title/description; location fetched or manual; `/locations/reverse` fills address/ward.
4. Draft autosaved to Room. `/reports/duplicates` queried; candidates shown with "Support instead" or dismiss.
5. Submit (auth required; guest redirected to Sign in, draft retained):
   - Save/update Room draft as `QUEUED`, generate `Idempotency-Key`.
   - Enqueue `SyncOutboxWorker`.
6. Worker: `POST /media` (multipart) → `POST /reports` (`Idempotency-Key`, media_id) → store returned `tracking_code`; mark `SUBMITTED`. UI navigates to Submitted screen when confirmed. On network failure → `QUEUED`/retry; on `4xx` → `FAILED` with inline reason and Retry/Edit.

### 3.2 Operator resolution & citizen verification
1. Operator uploads `POST /media` (`kind=resolution`) → `POST /operator/reports/{id}/resolve` (status must be `in_progress`).
2. Backend sets `resolved`, links resolution media, appends timeline event.
3. Citizen's report detail shows before/after photos + resolution note and Accept/Reopen controls.
4. `POST /reports/{id}/verification` transitions to `verified` or `reopened` (note required), appends event/verification row. Only reporter allowed.

### 3.3 Public toilet discovery
Client sends lat/lng/radius/filters → backend PostGIS radius query sorted by distance → list cards with distance, open hours, amenities, "Get directions" (`geo:` intent).

---

## 4. Deployment & Environments

### Local development
- **Docker Compose (recommended parity):** `db` (postgis/postgis:16-3.4-alpine), `minio` (S3-compatible; optional profile), `backend` (builds `backend/Dockerfile`, runs Alembic upgrade + uvicorn), `dashboard` (builds `dashboard/Dockerfile`, nginx serving Vite build). Android connects to host `10.0.2.2:8000` from emulator or LAN IP from device.
- **No-Docker quick path (this machine / constrained laptops):** run backend with `DATABASE_URL=sqlite+pysqlite:///./var/jandrishti.db` and `AUTO_CREATE_TABLES=true`; media stored on local disk under `backend/var/media`. This path is for quick setup/tests only; PostGIS features require Postgres.

### Production (suggested)
Google Cloud Run (single backend container + static dashboard behind same domain/CDN reverse proxy), Cloud SQL for PostgreSQL with PostGIS enabled, S3-compatible object storage (GCS XML API interoperability or S3), Secret Manager for `DATABASE_URL`, `JWT_SECRET`, `OTP_HASH_SECRET`, S3 keys. `OTP_DEV_MODE=false` and a real SMS provider adapter are required before public deployment.

---

## 5. Architectural Decisions & Trade-offs

| Decision | Why | Trade-off / mitigation |
|---|---|---|
| Native Android over PWA | User requirement; CameraX, WorkManager, Room, and robust background sync. | Higher setup cost; mitigated by single app module with package-based features and stable API contract. |
| Single backend for both clients | Small team, one contract, fewer moving parts. | None significant at this scale. |
| PostGIS geography instead of lat/lng-only | Accurate distance, indexed radius queries, future clustering. | Local tests can run on SQLite haversine fallback; production requires Postgres/PostGIS provided by Compose. |
| Deterministic duplicate detection | No AI; explainable, testable, cheap. | Less semantic than embeddings; acceptable by product decision; optional perceptual hashes listed as future deterministic enhancement. |
| Schematic map (Canvas) in Android | No paid Maps SDK/API key required for local dev. | Not a street basemap; a real map provider can replace the composable later behind an interface. |
| Local disk storage default, S3 option | Zero paid dependencies; MinIO available in Compose for S3 parity. | Multi-instance production must use S3-compatible storage. |
| Dev OTP returned only in dev mode | Hackathon/demo usability without SMS dependency. | Must be disabled in production; documented and env-gated. |
