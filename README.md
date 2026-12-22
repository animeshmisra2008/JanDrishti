# JanDrishti

Citizen-first civic issue reporting and resolution platform for Indian localities. **Android-first**, native Kotlin/Compose citizen app, browser-based operator dashboard, FastAPI backend, and PostgreSQL/PostGIS. **No AI or ML anywhere** — duplicate hints, categorization and workflows are deterministic and citizen-controlled.

> Demo/hackathon foundation. JanDrishti is not an official municipal application and is not connected to any government system. Demo content is fictional.

## What is in this repository

| Path | Contents |
|---|---|
| `android/` | Native citizen app: Kotlin, Jetpack Compose Material 3, Navigation, Room offline drafts/outbox, WorkManager sync, Retrofit/OkHttp, CameraX, Hilt, DataStore. Feature packages under `core/` and `feature/`. |
| `backend/` | FastAPI modular monolith: OTP auth with rotating refresh tokens, reports, media, public toilets, deterministic duplicate candidates, operator queue and lifecycle, seed script, Alembic migration with PostGIS. |
| `dashboard/` | React + TypeScript + Vite + Tailwind operator console: OTP sign-in, queue summary/filters/search/pagination, report detail, assignment, status workflow, progress notes, resolution photo upload. |
| `docs/` | Product requirements (`PRD.md`), architecture, API contract (`API_SPEC.md`), database schema, security/privacy, setup guide, MVP roadmap. |
| `docker-compose.yml` | PostgreSQL/PostGIS, backend, dashboard, optional MinIO (S3-compatible) profile. |

## Core features

- **Nearby discovery** around the citizen's location with list/map views, category/radius filters, support counts and public toilet finder.
- **Report an issue** with camera or gallery photo, manual category selection (six categories), description, landmark, reverse-geocoded locality, deterministic duplicate candidates with factual reasons (never auto-merged).
- **Offline-first submission** on Android: draft persisted in Room, outbox `DRAFT → QUEUED → UPLOADING → SUBMITTED` (or `FAILED`), WorkManager retries with exponential backoff, persistent `Idempotency-Key`. The success screen only appears after the server returns a real tracking code.
- **Transparent tracking** with timeline, before/after photos and status badges.
- **Citizen verification**: the reporter accepts the fix or reopens with a reason; operators cannot verify on the citizen's behalf.
- **Operator console** for triage, team assignment, in-progress updates, rejection with reason, and resolution with an after photo.
- **Public toilets** with free/accessible/women's-section filters and device directions intent.

## Quick start

Full details and troubleshooting: [`docs/SETUP.md`](docs/SETUP.md).

### One-command launcher (backend + dashboard)

**Windows** — from the repo root (or double-click `start.bat`):

```bat
start.bat
```

**macOS / Linux / WSL / Git Bash**:

```bash
chmod +x start.sh
./start.sh
```

What the launcher does:
- Uses **Docker Compose** (`db` + `backend` + `dashboard`) when Docker is installed and its daemon is running; otherwise falls back to **local mode** with a Python venv, SQLite, and the Vite dev server. No Docker is required for local mode.
- First local run creates `backend/.venv` and installs backend + dashboard dependencies. Later runs reuse them.
- Runs the idempotent demo seed, starts both services, waits for health checks, then opens the dashboard.
- Prints demo logins and URLs. Local SQLite data lives under `backend/var/`; dependency installs happen once (after pulling dependency changes, reinstall or delete `backend/.venv/.jandrishti-deps-ok` / `dashboard/node_modules`).

Flags: `--docker` forces Compose, `--local` forces SQLite + dev servers, `--no-browser` skips opening the browser, `--help` shows usage.

- In local mode, Windows opens two service windows (close them to stop); `start.sh` runs in the foreground with logs in `backend/var/backend.log` and `backend/var/dashboard.log` (press Ctrl+C to stop).
- In Docker mode, stop with `docker compose down`.
- The **Android app is not launched by these scripts** — start an emulator/device and run from `android/` (see [Android](#android) below). The Android emulator reaches the backend at `http://10.0.2.2:8000`.

### Option A — Docker Compose (PostgreSQL + PostGIS)

```bash
cp .env.example .env
docker compose up --build -d
docker compose exec backend python -m app.seed
```

- Dashboard: http://localhost:5173
- API docs: http://localhost:8000/docs
- Health: http://localhost:8000/health

### Option B — No Docker (SQLite quick mode, backend + dashboard only)

```powershell
cd backend
python -m venv .venv; .\.venv\Scripts\Activate.ps1
pip install -r requirements-dev.txt
$env:DATABASE_URL="sqlite+pysqlite:///./var/jandrishti.db"
$env:AUTO_CREATE_TABLES="true"
python -m app.seed
uvicorn app.main:app --reload --port 8000
```

```powershell
cd dashboard
npm install
npm run dev
```

SQLite mode uses an equivalent haversine fallback for radius queries. PostGIS `geography` columns, triggers and GIST indexes are only created by the Alembic migration on PostgreSQL.

### Demo logins (dev OTP mode only)

| Role | Phone | OTP |
|---|---|---|
| Operator | `9000000001` | `123456` (`OTP_DEV_CODE`) |
| Citizen (Ananya) | `9876543210` | `123456` |

Any valid 10-digit Indian mobile starting with 6–9 can sign in. `dev_otp` is returned by `/auth/otp/request` only when `OTP_DEV_MODE=true`; set it to `false` and integrate an SMS provider before any real deployment.

### Android

```powershell
cd android
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

Default API base is `http://10.0.2.2:8000` for the Android emulator. Override with `-PJANDRISHTI_API_BASE_URL=http://<host-lan-ip>:8000`. No maps API key is needed (schematic Compose map); no AI keys exist.

## Status lifecycle

`submitted → in_review → assigned → in_progress → resolved → verified`, with `rejected` possible before work starts and `reopened → assigned` if a citizen rejects the resolution. All transitions append timeline events. See [`docs/API_SPEC.md`](docs/API_SPEC.md) and [`docs/DATABASE_SCHEMA.md`](docs/DATABASE_SCHEMA.md).

## Validation

| Area | Command | Result |
|---|---|---|
| Backend | `pytest -q` | 31 passed on SQLite |
| PostGIS migration | `alembic upgrade head --sql` | PostgreSQL SQL generated (PostGIS columns/triggers/GIST indexes); not run live |
| Dashboard | `npm run typecheck` / `npm run build` | Both pass |
| Android | `gradlew.bat :app:assembleDebug :app:testDebugUnitTest` | Build successful, 16 JVM tests passed |
| Launcher | `start.bat --local --no-browser` | Backend + dashboard started and health-checked |

Details and caveats in [`docs/SETUP.md`](docs/SETUP.md#9-validation-status).

## Documentation

- [Setup guide](docs/SETUP.md)
- [Product requirements](docs/PRD.md)
- [Architecture](docs/ARCHITECTURE.md)
- [API specification](docs/API_SPEC.md)
- [Database schema](docs/DATABASE_SCHEMA.md)
- [Security & privacy](docs/SECURITY_AND_PRIVACY.md)
- [MVP roadmap & team plan](docs/MVP_ROADMAP.md)
- [Contributing](CONTRIBUTING.md)

## Known limitations

- No live PostgreSQL/PostGIS or Docker validation was possible on the setup machine; PostGIS SQL is validated by offline SQL generation only. The SQLite fallback is for local evaluation, not production.
- The Android app has not been exercised on a physical device or emulator in this environment.
- The schematic map is illustrative; a real basemap provider can replace it behind an interface.
- OTP delivery is dev-mode only; SMS, moderation tooling, analytics and push notifications are future work.
- Photos and demo data are generated illustrations; no real citizen or municipal data is included.
