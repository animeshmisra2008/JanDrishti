# JanDrishti — MVP Roadmap & Team Plan

**Goal:** A functional hackathon foundation with a native Android citizen app, React operator dashboard, FastAPI backend, PostgreSQL/PostGIS schema, and demo seed — with **no AI functionality**.

---

## 1. Repository Structure & Ownership

```text
Janadrishti/
├── android/          # Native Kotlin + Jetpack Compose citizen app
├── backend/          # FastAPI modular monolith + Alembic + tests
├── dashboard/        # React + TypeScript + Vite operator dashboard
├── docs/             # PRD, Architecture, API spec, DB schema, security, setup
├── scripts/          # Local helper scripts
├── docker-compose.yml
├── .env.example
└── README.md
```

| Area | Primary files | Parallel-safe boundary | Coordinates with |
|---|---|---|---|
| **Backend** | `backend/app/**`, `backend/alembic/**`, `backend/tests/**` | Owns DB + API implementation | Changes API only with doc update |
| **Database** | `backend/app/models/**`, `backend/alembic/versions/**` | Owns migrations | Backend services |
| **Android** | `android/**` | Consumes `docs/API_SPEC.md` only; no backend edits | Backend on contract changes |
| **Operator dashboard** | `dashboard/**` | Consumes `docs/API_SPEC.md` only; no backend edits | Backend on contract changes |
| **Docs & infra** | `docs/**`, `docker-compose.yml`, `.env.example`, `scripts/**` | Shared | Everyone |

**Contract rule:** `docs/API_SPEC.md` is the shared contract. Any field/endpoint change must update the spec and notify Android/dashboard owners in the same PR. Backend additions are backward-compatible by default.

**Naming conventions**
- Backend: snake_case API/DB fields, PascalCase SQLAlchemy models, service functions named after business actions; route prefixes `/api/v1/<resource>`.
- Android: packages `com.jandrishti.app.core.*` / `.feature.*`; Composables PascalCase; state classes `XxxUiState`; routes snake_case constants.
- Dashboard: feature folders under `src/features/`; API types in `src/lib/api.ts`; server state via TanStack Query; UI primitives in `src/components/ui/`.
- Git: short imperative commits (`backend: add report duplicate query`), one logical change per PR, no secrets.

**Testing expectations**
- Backend: `pytest` covering auth validation, idempotency, duplicate rules, lifecycle transitions, verification permissions, media validation, toilets filters, health.
- Android: `./gradlew :app:testDebugUnitTest` for pure validators/photo checks/timeout logic; `./gradlew :app:assembleDebug` must pass.
- Dashboard: `npm run typecheck` and `npm run build` must pass; smoke-check routes.

---

## 2. Prioritised Implementation Sequence

### Phase 0 — Foundation (done in this setup)
- Docs rewritten without AI; API/DB contracts finalised.
- Backend scaffolding, models, migration, auth, reports, toilets, media, locations, operator endpoints, seed, tests.
- Dashboard scaffold with login, queue, detail, actions, upload, resolution flow.
- Android scaffold: Compose theme/components, navigation, Nearby, Report/Camera, Submitted, Detail/Tracking, Toilets, Sign-in, Profile, Room outbox + WorkManager.
- Docker Compose (Postgres/PostGIS, MinIO, backend, dashboard), env examples, README/SETUP.

### Phase 1 — End-to-end demo hardening (next)
1. Run Compose stack; apply Alembic migration on PostGIS; run seed; validate PostGIS radius ordering against SQLite fallback results.
2. Real SMS provider adapter (e.g. MSG91/Twilio) behind `OTP_PROVIDER`; disable `OTP_DEV_MODE`.
3. Replace schematic Android map with a consented map provider or keep schematic + polished list; verify radius expansion and location permission denial flows on device.
4. Polish Android screenshot-aligned screens with real demo photos; verify 48dp touch targets and screen reader labels with TalkBack.
5. Dashboard polish: loading skeletons, empty/error states, responsive table, toast/inline feedback.
6. Integration smoke script: login → upload → submit → operator assign → progress → resolve → citizen reopen/accept.

### Phase 2 — Production readiness
- Move dashboard refresh token to `HttpOnly` cookies; HTTPS/HSTS; secret manager; S3 production bucket + CDN for media.
- Rate limit at API gateway; prune expired OTP/idempotency/media jobs.
- Full localisation of Android strings for 10 languages; accessibility audit; instrumented Compose UI tests.
- Deletion/export policy; notification adapter.

---

## 3. One-Day Hackathon Plan (team of 3–4)

| Time | Workstream A (Backend/DB) | Workstream B (Android) | Workstream C (Dashboard) | Workstream D (Demo/Deck) |
|---|---|---|---|---|
| 09:00–10:30 | Compose Postgres/PostGIS up, migrate, seed, verify PostGIS queries | Open project, build, run on emulator/device against local API | Run dev server, login as seeded operator, verify queue | Script 3-minute demo, capture seed data |
| 10:30–13:00 | Integration fixes found by clients; photo strip & limits verify | CameraX + Photo Picker + form + outbox verify; fix UI states | Queue filters + detail actions + resolution upload verify | Build slide skeleton (problem → product → demo) |
| 13:00–15:00 | Add missing endpoint/filter requested by clients (spec first) | Report detail verification accept/reopen, toilets filters | Polish states, error handling, operator flow | Record screen walkthrough |
| 15:00–16:30 | Full pytest pass; production env checklist | Offline test: airplane mode submit, kill app, reconnect | Typecheck/build pass; deploy or run local | Record demo video, embed seeds |
| 16:30–17:00 | Final merge, README verification | Final build APK | Final build | Submit |

---

## 4. Demo Milestones (3-minute walkthrough)

1. **Guest nearby (0:00–0:20):** Open Android app — nearby reports with status badges/distances appear without login; toggle List/Map; switch to Toilets, filter Free/Wheelchair, tap Get directions. *(Do not claim municipal integration; label demo area as Ward 80 demo data.)*
2. **Photo-first report (0:20–0:55):** Tap Report an issue → Take photo (CameraX) → pick category chip, type title/description, location auto-filled, dim-photo hint if applicable → similar open report appears with "Support instead" or submit new.
3. **Offline resilience (0:55–1:20):** Enable airplane mode → Submit → shows **Queued — waiting for connection**, not "submitted" → force-close and reopen app → draft still listed → disable airplane mode → WorkManager uploads → status becomes Submitted with tracking reference JD-XXXXXX.
4. **Operator dashboard (1:20–2:10):** Sign in as operator (+91 90000 00001 / dev OTP) → new report in queue → open → assign team → start progress + note → upload after photo → resolve (awaiting citizen verification).
5. **Citizen verification (2:10–2:40):** Back in Android → report detail shows Before/After photos + note → Accept resolution → status Fixed; or Reopen with reason → status Reopened (mandatory note). Confirms citizen, not AI, decides.
6. **Deterministic honesty (2:40–3:00):** Show identical category + nearby open report producing a duplicate suggestion with distance explanation; show that no AI features exist and language preference is stored.

---

## 5. Dependencies

- **Backend:** Python 3.11+ (tested 3.14), FastAPI, SQLAlchemy, Alembic, psycopg 3, Pydantic v2, Pillow, boto3, PyJWT, httpx (tests), pytest.
- **Database:** PostgreSQL 16 + PostGIS 3.4 (Docker image `postgis/postgis:16-3.4-alpine`).
- **Dashboard:** Node 20+, npm, Vite, React, TypeScript, Tailwind, TanStack Query, React Router, RHF, Zod, lucide-react.
- **Android:** JDK 17/21, Android SDK compileSdk 35, AGP 8.11.0, Kotlin 2.0.21, Compose BOM, CameraX, Room, WorkManager, Retrofit, OkHttp, Hilt, DataStore, Coil, kotlinx.serialization. No Google Maps API key required.
- **Infra:** Docker + Docker Compose for the full local stack; optional without Docker: SQLite quick mode for backend + dashboard (Android still needs backend reachable).

---

## 6. Known Limitations (initial setup)

| Area | Current State / Limitation | Next Step |
|---|---|---|
| SMS OTP | Dev code returned only when `OTP_DEV_MODE=true`; no real SMS provider wired yet. | Add provider adapter before any public deployment. |
| PostGIS validation locally | This machine had no Docker/PostgreSQL; backend tests ran on SQLite haversine fallback and migration SQL was compiled offline. Must run `docker compose up` + `alembic upgrade head` on a Docker host to validate PostGIS path. | Validate on Docker host; add PostGIS integration test. |
| Android device validation | Build/unit tests verified via Gradle; interactive flows need emulator/device with backend running. | Run on emulator; test CameraX, permissions, WorkManager on device. |
| Maps | Android "Map" is a schematic coordinates plot (no key/paid dependency); no street basemap. | Add optional map provider behind composable interface. |
| Localisation | Android uses string resources; UI copy currently English with 10 language codes stored as preference and picker in Profile. | Translate `values-*` resource folders. |
| Media | Default local disk; MinIO included in Compose but optional. | Enable S3 for multi-instance. |
| Dashboard auth | Refresh token in localStorage for demo; access token in memory. | Move to secure HttpOnly cookies. |
| Notifications | None (SMS/status notifications not implemented). | Add provider adapter in Phase 2. |
