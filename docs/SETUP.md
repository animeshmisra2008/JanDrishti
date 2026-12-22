# JanDrishti — Local Setup Guide

JanDrishti has four independently runnable parts: **database**, **backend**, **operator dashboard**, and **Android app**. Start them in that order.

Requirements:
- Backend: Python 3.11+ (verified on 3.14), pip/uv
- Dashboard: Node.js 20+ with npm
- Database: Docker Desktop (recommended) **or** SQLite quick mode for backend-only evaluation
- Android: JDK 17 or 21, Android SDK (platform 35 + build-tools), an emulator or device

> **No AI setup is required.** There are no Gemini/Azure/OpenAI keys, no model downloads, no vector databases.

### Fastest start: `start.bat` / `start.sh`

From the repository root:

```bat
:: Windows
start.bat
```

```bash
# macOS / Linux / WSL / Git Bash
chmod +x start.sh
./start.sh
```

Without flags, the launcher uses Docker Compose if Docker is installed and running; otherwise it automatically uses local SQLite + Vite mode. Use `--local` or `--docker` to force a mode, `--no-browser` to skip opening the browser, and `--help` for usage.

- Local mode creates `backend/.venv`, installs dependencies on first run, seeds `backend/var/jandrishti.db`, then starts backend on `:8000` and dashboard on `:5173`.
- Local-mode logs (for `start.sh`): `backend/var/backend.log`, `backend/var/dashboard.log`. Ctrl+C stops both.
- On Windows local mode, the backend and dashboard open in separate command windows; close those windows to stop them.
- Docker mode: `docker compose up --build -d` + seed, stop with `docker compose down`.
- Android is separate: install/run it from `android/` against `http://10.0.2.2:8000`.
- First-run dependency installs are marked by `backend/.venv/.jandrishti-deps-ok`. After pulling dependency changes, run `pip install -r backend/requirements-dev.txt` and `npm install` (or delete that marker and `dashboard/node_modules`) before starting again.

The manual steps below show what the launcher runs.

---

## 1. Database (PostgreSQL + PostGIS) — recommended via Docker Compose

From the repository root:

```bash
cp .env.example .env        # optional: edit credentials
docker compose up -d db
```

The compose database is `postgis/postgis:16-3.4-alpine` on `localhost:5432`, database/user/password `jandrishti`.

Run migrations (from `backend/` with a venv active):

```bash
cd backend
alembic upgrade head
python -m app.seed
```

`alembic upgrade head` creates all tables plus the PostGIS extension, `location geography(Point,4326)` columns, triggers, and GIST indexes.

### No-Docker quick path (SQLite)
This machine may not have Docker/PostgreSQL. For API + dashboard evaluation you can run the backend on SQLite; PostGIS-specific SQL is bypassed with an equivalent haversine fallback. **Do not use this for PostGIS validation or production.**

```bash
# backend/.env (or env vars)
DATABASE_URL=sqlite+pysqlite:///./var/jandrishti.db
AUTO_CREATE_TABLES=true
```

The seed command works against SQLite too. PostGIS migration files are still present for the Postgres path.

---

## 2. Backend (FastAPI)

```bash
cd backend
python -m venv .venv
# Windows: .venv\Scripts\activate    macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env                    # edit DATABASE_URL if not using defaults
python -m app.seed                      # optional demo data (idempotent)
uvicorn app.main:app --reload --port 8000
```

Verify:
- `http://localhost:8000/health` → `{"status":"ok","database":"ok",...}`
- `http://localhost:8000/docs` → interactive OpenAPI docs
- API base: `http://localhost:8000/api/v1`
- `python scripts/smoke_api.py` from the repo root (pass `--base-url` if not on port 8000)

Run tests:
```bash
cd backend
pytest -q
```

### Docker Compose (all services)
```bash
docker compose up --build
# backend: http://localhost:8000     dashboard: http://localhost:5173
```
`backend` service entrypoint runs `alembic upgrade head` before starting uvicorn. Seed manually with `docker compose exec backend python -m app.seed`.

---

## 3. Operator Dashboard (React + TypeScript)

```bash
cd dashboard
npm install
cp .env.example .env         # VITE_API_BASE_URL=http://localhost:8000
npm run dev                  # http://localhost:5173
```

Checks:
```bash
npm run typecheck
npm run build
```

Demo operator login (after seeding with dev OTP enabled):
- Phone: `9000000001` (seeded operator)
- OTP: `123456` (from `OTP_DEV_CODE`; the login helper shows it only when backend `OTP_DEV_MODE=true`)

---

## 4. Android Application (Kotlin + Jetpack Compose)

Requirements: JDK 17/21, Android SDK platform 35, build-tools, an emulator or device.

```bash
cd android
# Windows: gradlew.bat     macOS/Linux: ./gradlew
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Install on a running emulator/device:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Backend URL:
- Default for emulator: `http://10.0.2.2:8000` (maps to host localhost).
- Physical device: pass your machine's LAN IP at build time:
  `./gradlew :app:assembleDebug -PJANDRISHTI_API_BASE_URL=http://192.168.1.20:8000`
- In-app override: Profile → API base URL (debug convenience) is not required for the default emulator flow.

Android app permissions requested: `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`. No storage permissions (Photo Picker), no phone permissions.

Demo citizen login: any valid Indian mobile number starting 6–9, OTP `123456` in dev mode. Seeded citizen: `9876543210`.

> If the device cannot reach the backend, the app still renders cached/empty/error states and keeps drafts; offline submissions queue in Room and sync when the backend becomes reachable.

---

## 5. Docker Compose reference

`.env.example` (root) defines:
- `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT`
- `JWT_SECRET`, `OTP_HASH_SECRET`, `OTP_DEV_MODE`, `OTP_DEV_CODE`
- `MEDIA_STORAGE` (`local` or `s3`), `S3_ENDPOINT_URL`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`, `S3_BUCKET`, `S3_REGION`
- `MINIO_ROOT_USER`, `MINIO_ROOT_PASSWORD`

Services: `db` (PostGIS), `minio` (optional, profile/minio), `backend`, `dashboard`.

---

## 6. Seeded demo data

`python -m app.seed` creates (idempotently):
- Operator: phone `+919000000001` (role `operator`), name "Ward 80 Sanitation Cell"
- Citizen: phone `+919876543210`, name "Ananya Kulkarni", home ward "Ward 80"
- 5 civic reports around Indiranagar, Bengaluru with different statuses (open, in review, assigned, in progress, resolved awaiting verification, verified) and photos (before/after for resolved)
- 5 public toilets around Indiranagar with varied filters (free, accessible, women's section)

Seed data is fictional demo content; it is not official municipal data.

---

## 7. Environment variables

See `backend/.env.example`, `dashboard/.env.example`, and root `.env.example`. Never commit real `.env` files.

Android configuration uses Gradle properties, no secret keys.

---

## 8. Troubleshooting

- **Backend health says database error:** confirm `DATABASE_URL` and that `db` is healthy (`docker compose ps`).
- **SQLite mode complaining about PostGIS:** expected only on Postgres; SQLite uses the fallback automatically.
- **Dashboard CORS error:** add its origin (default `http://localhost:5173`) to `CORS_ORIGINS` in `backend/.env`.
- **Android emulator cannot reach API:** use `http://10.0.2.2:8000`, not `localhost`; debug builds allow cleartext for local hosts.
- **Photo permission denied:** the app uses system Photo Picker and CameraX permission separately; location denial falls back to manual/default locality.

---

## 9. Validation status

Recorded on the development machine (Windows, no Docker daemon, no PostgreSQL server, no Android emulator):

| Area | Command | Result |
|---|---|---|
| Backend tests | `cd backend && pytest -q` | **31 passed** (SQLite in-memory; includes auth, idempotency, duplicates, operator lifecycle, citizen verification, media, toilets, locations, seed, logging redaction) |
| PostGIS migration | `alembic upgrade head --sql` with the PostgreSQL URL | **Generated** PostgreSQL SQL including `CREATE EXTENSION postgis`, `geography(Point,4326)` columns, location triggers and GIST indexes. Not executed against a live PostGIS database here. |
| API smoke | `python scripts/smoke_api.py --base-url http://127.0.0.1:8011` against seeded SQLite | **PASS** for health, config, nearby demo reports, public toilets, operator OTP login + queue |
| Dashboard | `cd dashboard && npm run typecheck && npm run build` | **Passed**; production bundle generated in `dashboard/dist` |
| Android | `cd android && gradlew.bat :app:assembleDebug :app:testDebugUnitTest` | **BUILD SUCCESSFUL**; 16 JVM unit tests passed; `app/build/outputs/apk/debug/app-debug.apk` produced |
| Launcher | `start.bat --local --no-browser` | **Works**: created the venv, seeded SQLite, started backend and dashboard, health checks passed. `start.sh` is documented but was not executed here (no bash/WSL installed). |

Not verified on this machine: live PostgreSQL/PostGIS queries, Docker Compose, Android UI on a device/emulator, and browser-based visual review of the dashboard.

