# JanDrishti — Product Requirements Document (PRD)

**Product Name:** JanDrishti  
**Document Status:** Revised foundation — Android-first, AI-free  
**Supersedes:** Earlier AI-assisted draft. All AI/Gemini/Azure AI functionality is removed by product decision.

---

## 1. Product Vision & Positioning

**JanDrishti** is an independent, citizen-first civic issue reporting and resolution platform. It connects local sanitation and civic problems with transparent action and verifiable resolution.

> **Positioning note:** JanDrishti is an independent product. It is **not** an official municipal application and has **no** integration with any municipal authority unless such an integration is explicitly implemented and announced.

The baseline study of an existing civic reporting app identified recurring failures: slow startup, forced sign-in before browsing, unsearchable category lists, fragile network handling, opaque status updates, and resolutions closed without verifiable evidence. JanDrishti is built around the citizen to fix those failures without recreating the original application.

### Product Principles

1. **Citizen-first, not bureaucracy-first** — the citizen controls what is reported and whether a fix is accepted.
2. **Photo-first, not form-first** — capture/attach a photo, pick a category, add a short description and location.
3. **Transparent, not opaque** — every status change is recorded in a chronological timeline with plain-language labels.
4. **Offline-resilient, not network-dependent** — drafts and pending reports persist locally and sync when connectivity returns.
5. **Deterministic, not AI-driven** — categories are chosen by citizens, descriptions are written by citizens, duplicates are found with distance + category rules, and resolution is verified by citizens inspecting before/after photos. **JanDrishti contains no AI, LLM, ML, embeddings, or automated image judgement.**
6. **Privacy-conscious by default** — no production logging of OTPs, tokens, phone numbers, emails, or exact coordinates; photo EXIF is stripped.
7. **Accessible to all citizens** — 48dp × 48dp minimum touch targets, meaningful accessibility labels, WCAG AA contrast, scalable text, and localisation-ready resources.

---

## 2. Target Users & Personas

| Persona | Context | Primary Needs |
|---|---|---|
| **Resident / Commuter (Citizen Reporter)** | Sees an overflowing bin or blocked drain during a commute on intermittent mobile data. | Report in under 30 seconds; never lose a draft when the network drops; know the report was actually received. |
| **Cautious Explorer (Guest)** | Wants to check nearby issues or locate a usable public toilet before signing in. | Browse nearby reports and toilets immediately without login; sign in only to submit, support, or manage profile. |
| **Sanitation Operator** | Reviews incoming complaints on a desktop dashboard, assigns teams, posts updates, uploads resolution proof. | Filterable queue, clear report detail with location and photo, one-click status progression, resolution photo upload. |
| **Citizen Verifier** | Receives an update that their issue is fixed and must judge the evidence. | Side-by-side before/after photos, clear Accept or Reopen choice. |

---

## 3. Core Citizen Journey

**Nearby / Onboarding → Report → Submit → Track → Verify Resolution**

### Journey A — Guest discovery (no account)
1. Open the Android app → Nearby dashboard loads immediately with the last known location (default Indiranagar, Ward 80 demo area if location is denied).
2. Browse nearby open reports (list or schematic map) and nearby public toilets.
3. Tap a report to view details, photos, status timeline, and support count. Guests can read everything; write actions prompt sign-in.

### Journey B — Photo-first reporting
1. From Nearby, tap the orange **Report an issue** button (or bottom-nav entry).
2. Capture a photo in-app with CameraX or choose one with the Android Photo Picker. No legacy storage permission is requested.
3. Client performs deterministic checks (file size, MIME type, decodable image, minimum dimensions, average brightness sample) and may show a helpful hint (e.g. "Photo looks dim — retake in brighter light or submit anyway").
4. Citizen picks a category chip, writes a title and short description, confirms location/landmark, and sees deterministic similar-report suggestions (same category, within radius, still open) with the option to support the existing report instead.
5. If the citizen is a guest, submitting prompts sign-in; the draft is already saved locally in Room.
6. On submit, the report is saved to the Room outbox with an idempotency key and handed to WorkManager. The app **never claims submission until the backend confirms** and returns a tracking code.
7. Confirmation screen shows the tracking code, current status, and "What happens next".

### Journey C — Tracking & citizen-verified resolution
1. **Profile → Your reports** lists the citizen's reports with status badges.
2. Report detail shows the original photo, category, title, description, location, support count, and full status timeline.
3. When an operator resolves the report with an "after" photo, the detail screen shows **Before** and **After** photographs and the resolution note.
4. The reporter explicitly taps **Accept resolution** (→ `verified`) or **Reopen issue** with a required reason (→ `reopened`). No automated system makes this decision.

### Journey D — Operator resolution (dashboard)
1. Operator signs in with phone + OTP on the React dashboard.
2. Reviews the queue with status/category/search filters and summary cards.
3. Opens a report, assigns it to a team (`submitted`/`in_review`/`reopened` → `assigned`), starts work (`assigned` → `in_progress`), posts progress updates, or rejects with a reason.
4. Uploads a resolution photograph and submits the issue for citizen verification (`in_progress` → `resolved`). Status now waits for citizen acceptance or reopening.

---

## 4. Functional Requirements

### 4.1 Android citizen app (native Kotlin + Jetpack Compose)
- **FR-AND-01 Navigation:** Bottom navigation with Nearby, Toilets, Profile; stack navigation for Report, Camera, Submitted, Report detail, Sign in.
- **FR-AND-02 Guest mode:** Nearby feed, report details, and public toilets are readable without auth; report submit, support, and profile edits require sign-in.
- **FR-AND-03 Deterministic nearby feed:** List and schematic map views, radius/area selector (2 km default, expandable to 5 km/10 km), pull-to-refresh, loading / empty / error states with Retry, and distance + status badges.
- **FR-AND-04 Photo capture:** CameraX in-app capture screen and Android Photo Picker; images saved to app-private storage; no `READ_EXTERNAL_STORAGE`/`WRITE_EXTERNAL_STORAGE` permissions.
- **FR-AND-05 Deterministic photo checks:** Reject files > 5 MB or non-image MIME; check decodable dimensions (≥ 320 px shortest side); sample average luminance and show a dim-image hint when low. Citizens may still submit.
- **FR-AND-06 Manual classification:** Six centrally defined categories: Overflowing garbage bin, Blocked storm drain, Illegal waste dumping, Road damage, Public toilet issue, Other civic issue. No automatic suggestion.
- **FR-AND-07 Citizen-authored report content:** Title (5–120 chars) and description (10–1000 chars) written by the citizen with inline validation hints; no generated text.
- **FR-AND-08 Location:** Uses Android location APIs with runtime permission; accepts approximate or precise fix; manual "Use this location" fallback (demo default coordinates) and editable address/landmark. Reverse geocoding uses the backend's deterministic locality lookup.
- **FR-AND-09 Deterministic duplicate suggestions:** Calls `/reports/duplicates` using lat/lng/category (optional title/description tokens) and shows nearby open reports with a factual explanation (category + distance + age). "Support instead" registers support on the existing report. Reports are never auto-merged.
- **FR-AND-10 Offline-first drafts & outbox:** Room stores the draft and outbox items (photo path, payload, idempotency key, status, attempts, last error). Drafts survive process death. WorkManager uploads photo then report with network constraint, exponential backoff, and idempotency key. UI shows `Draft`, `Queued`, `Uploading`, `Submitted`, `Failed` truthfully.
- **FR-AND-11 Report tracking & verification:** Timeline, status badges, support button, before/after photos, Accept resolution and Reopen (with reason) for the reporter.
- **FR-AND-12 Public toilets:** Distance-sorted facilities with filters (All nearby, Free, Wheelchair access, Women's section), open status, amenities, "Get directions" via geo intent, empty/error state with Expand radius and Retry.
- **FR-AND-13 Auth:** `+91` prefix, 10-digit validation (`[6-9]` first digit), OTP request/verify, resend countdown that never blocks Back/Edit phone, persistent inline errors, no automatic retry of `4xx` responses, secure local token storage (DataStore).
- **FR-AND-14 Profile:** Guest state with Sign in; signed-in state shows masked phone, editable display name, preferred language picker (10 languages), home ward, report count, "Your reports" list, sign out. Profile completion is optional and never blocks app usage.
- **FR-AND-15 Design system:** Light blue/lavender background, deep navy primary actions, green success/fixed indicators, warm orange reporting actions, rounded cards, status pills, 48dp touch targets, accessible content descriptions, string resources for localisation.

### 4.2 Operator dashboard (React + TypeScript)
- **FR-OPS-01 Auth:** Phone + OTP login; operator role required (403 shows clear message); session persists in memory/localStorage with refresh; sign out.
- **FR-OPS-02 Queue:** Summary cards (total, unassigned, awaiting verification, resolved) and filterable table (status, category, search text, pagination).
- **FR-OPS-03 Detail:** Photo(s), full description, location coordinates/address/landmark/ward, support count, timeline, reporter masked phone.
- **FR-OPS-04 Actions:** Assign team, move to in review / in progress, reject with mandatory note, post progress update, upload resolution photo and send for citizen verification. Actions disabled when the transition is illegal, mirroring backend rules.
- **FR-OPS-05 Design:** Desktop-oriented command centre, clean light theme with navy accents, sidebar/topbar, responsive enough for tablet; not a stretched mobile layout.

### 4.3 Backend (FastAPI modular monolith)
- Versioned `/api/v1`, Pydantic v2 validation, unified error envelope, health check, config endpoint, CORS.
- OTP auth with hashed OTPs, rate limiting, short-lived JWT access tokens, rotating refresh tokens with reuse detection.
- Reports CRUD/lifecycle, idempotent creation, supports, duplicate suggestions, operator workflow, citizen verification, media upload with validation, public toilets, localities search/reverse lookup.
- Deterministic rules only.
- Structured logging with redaction; secrets from environment.

### 4.4 Database (PostgreSQL + PostGIS)
- Relational model for users, OTP challenges, refresh tokens, reports, media, status events, supports, assignments, verifications, public toilets, idempotency keys.
- `geography(Point, 4326)` `location` columns on `reports` and `public_toilets`, populated by trigger, GIST-indexed, queried with `ST_DWithin` / `ST_Distance`.
- Alembic migration includes PostGIS extension and spatial objects.
- Deterministic rules only.

---

## 5. Non-Functional Requirements

| Category | Requirement |
|---|---|
| **Performance** | Nearby dashboard first meaningful frame on cached data < 1s; API p95 < 300 ms locally; image upload capped at 5 MB. |
| **Reliability** | No lost drafts across restarts; bounded 20–30 s network timeouts; WorkManager retries with backoff; idempotent submissions; all `4xx` never auto-retried. |
| **Security & Privacy** | HTTPS in production; OTPs stored as HMAC hashes; tokens stored hashed server-side; no PII/credentials/coordinates in production logs; EXIF stripped client-side; no `CALL_PHONE` (geo intent only); no storage permissions with Photo Picker; secrets only in env/Secret Manager. |
| **Accessibility** | 48dp × 48dp minimum touch targets; meaningful `contentDescription`/`aria-label`; contrast ≥ 4.5:1 body text; text scaling tolerant layouts; accessible form hints. |
| **Maintainability** | Feature-based Android modules/packages; typed API contracts; shared docs; tests for backend rules; lint/type-checks in CI. |
| **Localisation** | Android string resources and 10 supported language codes; dashboard English; dates/numbers formatted via platform conventions. |

---

## 6. MVP Scope

### Included (foundation + demo-ready path)
- **P0:** Guest nearby feed, deterministic nearby report cards/map schematic, photo capture (CameraX) + Photo Picker, manual category/title/description/location form, deterministic photo checks, OTP sign-in, idempotent report submission, confirmation screen, report detail with timeline, support action, public toilets list with filters and directions, profile with reports and language preference.
- **P1:** Room drafts + outbox, WorkManager sync with retry/backoff and truthful states, deterministic duplicate suggestions with "Support instead", expand-radius empty/error states, operator dashboard queue + detail + actions + resolution upload, citizen Accept/Reopen verification.
- **P2 (foundation-ready, incremental):** Full translations for all 10 language resources, schematic map pin adjustment, richer caching, notifications.

### Explicitly out of scope
- Any AI / LLM / ML / computer-vision classification / embeddings / semantic search / generated text / AI image comparison.
- Government/municipal API integration or official branding claims.
- Real SMS gateway in local development (dev OTP code; provider adapter is a production follow-up).
- Payments, chat, live GPS tracking, iOS app, push notifications.

---

## 7. Acceptance Criteria

1. **Guest browsing:** Fresh install without login shows seeded nearby reports and toilets; no auth wall.
2. **Photo-first reporting:** Capture or pick an image, select category, write title/description, submit → backend returns tracking code; submitted screen shows it. No AI is invoked anywhere.
3. **Deterministic photo validation:** Oversized file, unsupported type, tiny image, and dark image produce appropriate inline hints without crashing; dark image still submittable.
4. **Offline resilience:** With the API unreachable, Submit queues the report locally (`Queued`), survives force-stop/relaunch, and syncs automatically once reachable, creating exactly one server report despite retries.
5. **Duplicate suggestions:** A same-category open report within 100 m appears with an explanation; tapping "Support instead" increments its support count and does not create a duplicate.
6. **Auth UX:** Invalid phone formats show persistent inline error; Back works during resend countdown; wrong OTP shows persistent inline error; no automatic request retries after `4xx`.
7. **Citizen verification:** Operator uploads resolution photo → reporter sees Before/After and resolution note → Accept sets `verified`; Reopen requires a reason and sets `reopened`. Non-reporters receive `403`.
8. **Toilets:** Filters return appropriate subset; empty state offers radius expansion; "Get directions" opens a geo intent.
9. **Operator dashboard:** Operator login, filtering, assignment, status update, reject, progress note, resolution upload all work against the real API; illegal transitions are blocked by backend and reflected in UI.
10. **Privacy:** Server logs contain no OTP, token, phone number, email, or raw coordinates; uploaded photos contain no EXIF metadata.
