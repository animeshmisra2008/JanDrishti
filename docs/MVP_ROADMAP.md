# JanDrishti — MVP Implementation Roadmap

**Goal:** Deliver a reliable, end-to-end citizen reporting and verification prototype within a **one-day hackathon** sprint, prioritising a rock-solid P0 citizen journey over half-built extras.

---

## 1. Prioritised Build Sequence

### Phase 0: Repository & Foundation Guardrails (Hours 0–1.5)
- Scaffold `backend/` (FastAPI + Pydantic v2 + SQLAlchemy/psycopg + Alembic/SQL schema) and `frontend/` (React + TypeScript + Vite + Tailwind CSS + PWA manifest).
- Configure `.env.example` (zero secrets committed), structured redacting logger, HTTPS/security headers, and `min-h-12 min-w-12` (`48px`) Tailwind design tokens.
- Verify database connection and execute initial PostgreSQL schema + seed script (`10–15` sample public toilets + `5` realistic civic reports for demo discovery).

### Phase 1: P0 Core Auth & Guest Discovery (Hours 1.5–4.0)
- **Backend:**
  - `GET /health`, `GET /config`
  - `POST /auth/otp/request`, `POST /auth/otp/verify` (with `OTP_PROVIDER=mock` deterministic demo OTP `123456` gated strictly to non-prod/demo env + rate limiting), `POST /auth/refresh`, `POST /auth/logout`, `GET /me`, `PATCH /me`
  - `GET /reports` (bounding-box + Haversine), `GET /locations/search`, `GET /locations/reverse`
- **Frontend:**
  - `<1s` shell startup with guest-accessible Nearby Issues feed & map pin view.
  - `+91` phone + OTP flow with `[6-9]` validation, persistent inline errors, working Back button during countdown, and zero `4xx` auto-retry.
  - Non-blocking Profile route with dismissible optional name/email banner.

### Phase 2: P0 Photo-First AI Reporting & Submission (Hours 4.0–7.5)
- **Backend:**
  - `POST /media` (magic-byte validation + local/GCS storage adapter)
  - `POST /ai/analyze-report-image` (Gemini Vision Workflows 1–4: quality gate, category, tags, description, landmark + deterministic fallback)
  - `POST /reports` (with mandatory `Idempotency-Key` guard) and `GET /reports/mine`, `GET /reports/{id}`
- **Frontend:**
  - Direct photo capture/picker (client canvas resize + EXIF strip).
  - Pre-filled editable report form with searchable 12-category selector, removable tag chips, editable landmark/address + map pin, and sticky unclipped `Submit` CTA.
  - Basic My Reports list (safe `0`-report empty state) and complaint timeline view.

### Phase 3: P1 Offline Outbox, Toilets & Deduplication (Hours 7.5–10.0)
- **Offline Outbox:** IndexedDB `drafts` + `outbox` store, `25s` `AbortController` timeouts, `Queued`/`Submitting`/`Submitted`/`Failed` badges, automatic flush on `online`/reopen.
- **Public Toilet Locator:** `GET /toilets` + UI tab with `0`-result empty state, `Expand Radius` (`2km -> 5km -> 10km`), and `Retry`.
- **Duplicate Check:** `GET /reports/duplicates` (spatial + Gemini Workflow 5) surfaced non-blockingly on the review form ("Similar issue 50m away — Upvote instead?").

### Phase 4: P2 Resolution Verification, Multilingual & Demo Polish (Hours 10.0–12.0)
- **Citizen Verification Flow:** Operator demo toggle/route (`POST /reports/{id}/status` with "after" photo) → triggers Gemini Workflow 6 (before/after comparison) → Citizen **Accept Resolution** / **Reopen Issue** (`POST /reports/{id}/verify`).
- **Multilingual Picker:** Accessible 9+ Indian language modal (`en`, `hi`, `mr`, `ta`, `te`, `kn`, `bn`, `gu`, `ml`, `pa`) with smooth scrolling, unclipped rows, explicit Close button, and localized core UI strings (complete translations for `en` + `hi` + `mr` in Day-1 demo, remaining locales structured and selectable with safe `en` key fallback).
- **Accessibility & Security Audit Pass:** Verify `48px` touch targets, `aria-label`s, zero PII/token console or server logs, and deploy single container to Google Cloud Run.

---

## 2. Dependency Graph

```text
[DB Schema + Seed] ──> [Auth + Guest GET /reports & /toilets]
                                    │
          ┌─────────────────────────┼─────────────────────────┐
          v                         v                         v
 [Media + Gemini Vision]   [Locations Proxy]         [Frontend Shell + Auth UI]
          │                         │                         │
          └────────────┬────────────┴─────────────────────────┘
                       v
        [POST /reports + Idempotency + My Reports]
                       │
          ┌────────────┴────────────┐
          v                         v
 [IndexedDB Offline Outbox]   [Duplicates + Toilets UI]
          │                         │
          └────────────┬────────────┘
                       v
     [Resolution After-Photo + Gemini Compare + Accept/Reopen]
                       │
                       v
         [i18n Picker + A11y/Log Audit + Cloud Run Deploy]
```

---

## 3. Demo Milestones (Judge Walkthrough Script)

1. **Milestone 1 — Instant Guest Discovery (`T+0:15`):** Open JanDrishti cold → `<1s` render, browse nearby civic issues and public toilets immediately without login; test empty-radius `Expand Radius` control.
2. **Milestone 2 — Resilient Auth (`T+0:45`):** Tap Report → show invalid number inline error (`1234567890`), valid `+91` entry, Back button working during OTP countdown, and login completion.
3. **Milestone 3 — `<30s` Photo-First AI Report (`T+1:30`):** Upload sanitation photo → Gemini detects category, tags, landmark, and description (plus demonstrate blurry/irrelevant photo warning if tested) → show nearby duplicate prompt → edit landmark → submit with sticky CTA.
4. **Milestone 4 — Offline Outbox Proof (`T+2:15`):** Toggle browser Offline → submit second report → see `Queued` badge persist across page reload → restore network → observe automatic single submission via `Idempotency-Key`.
5. **Milestone 5 — Verifiable Resolution (`T+3:00`):** Switch to demo operator view to upload an "after" cleanup photo → return to citizen view → inspect Gemini before/after comparison → tap **Accept Resolution** (or **Reopen**) and show updated plain-language timeline.

---

## 4. Known Hackathon MVP Limitations & Post-MVP Path

| Area | MVP Limitation | Post-MVP Upgrade |
|---|---|---|
| **SMS OTP Delivery** | Uses sandbox/mock OTP provider unless SMS vendor keys are configured. | Plug in MSG91 / Twilio Verify adapter behind `OTP_PROVIDER` env var. |
| **Background Sync (iOS/Closed Tab)** | IndexedDB outbox persists across restarts and flushes when reopened/online; closed-tab background upload only works on browsers supporting Background Sync. | Package PWA via Trusted Web Activity (TWA) or Capacitor with native `WorkManager` upload worker. |
| **Full 10-Language Copy** | Core navigation and reporting strings translated for top demo languages (`en`, `hi`, `mr`), with verified fallback keys for remaining 7 languages. | Complete professional/community translation pass across all 10 JSON dictionaries. |
| **Municipal Routing** | Reports enter a unified demo operator queue rather than live ULB/ward-level municipal routing tables. | Add ward polygon geospatial boundaries and municipal SLA webhooks. |
| **PostGIS Clustering** | Uses indexed bounding-box + Haversine SQL for fast zero-extension deployment. | Enable PostGIS for server-side map clustering at city/national scale (`>100k` reports). |
