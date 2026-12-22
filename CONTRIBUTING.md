# Contributing to JanDrishti

## Ground rules
- **No AI functionality:** do not add LLM/ML/vision/embedding APIs, models, generated content, or AI-style auto-decisions. Product decisions are deterministic and citizen-controlled.
- **No official-integration claims:** do not describe JanDrishti as an official municipal app or imply live municipal APIs unless they exist in the code.
- **No secrets:** never commit `.env`, API keys, keystores, real personal data, or production logs.
- **Contract-first:** `docs/API_SPEC.md` and `docs/DATABASE_SCHEMA.md` are the shared contract. Change them alongside backend changes and tell Android/dashboard owners.
- Preserve repository separation from any research artifacts; do not copy decompiled code or proprietary assets.

## Workstreams (parallel-safe)
| Workstream | Directories | Notes |
|---|---|---|
| Backend & DB | `backend/app`, `backend/alembic`, `backend/tests` | Owns migrations and API behaviour |
| Android | `android/` | Consumes API spec; no server edits |
| Operator dashboard | `dashboard/` | Consumes API spec; no server edits |
| Infra/docs | `docs/`, root env/compose/scripts | Coordinate with everyone |

## Branch & commit conventions
- Branch: `feat/android-report`, `fix/backend-idempotency`, `docs/api-update`.
- Commits: short imperative subject with scope (`backend: enforce reporter-only verification`).
- One logical change per PR; include evidence (commands run, screenshots for UI).

## API change process
1. Update `docs/API_SPEC.md` first (fields, status codes, examples).
2. Implement backend + tests.
3. Update dashboard types/client and Android DTO/mappers.
4. Keep changes additive where possible; never silently rename fields.

## Definition of done for a change
- Backend: `pytest -q` passes; new rules have tests; no PII in logs.
- Dashboard: `npm run typecheck` and `npm run build` pass.
- Android: `./gradlew :app:assembleDebug` and `:app:testDebugUnitTest` pass.
- Docs updated if behaviour, endpoints, env vars, or setup changed.
- No new AI dependencies or dead references.

## Code style
- Backend: Python type hints, Pydantic v2, SQLAlchemy 2.0 style, services own business rules, routers thin.
- Android: Kotlin, feature packages, Compose state hoisting, immutable UI state, strings in resources, 48dp touch targets.
- Dashboard: strict TypeScript, Zod schemas at boundaries, TanStack Query for server state, accessible labelled controls.

## Reporting issues
Include component, steps to reproduce, expected vs actual, and relevant non-sensitive logs (never OTPs, tokens, phone numbers, emails, or exact coordinates).
