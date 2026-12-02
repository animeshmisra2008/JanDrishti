# JanDrishti — Product Requirements Document (PRD)

**Product Name:** JanDrishti  
**Document Status:** MVP Architecture & Product Definition  
**Canonical Context Reference:** `CONTEXT.md` (derived from sanitised baseline civic reporting audit; zero proprietary code or third-party integrations)

---

## 1. Product Vision & Positioning

**JanDrishti** is an independent, citizen-first civic issue reporting and resolution platform that connects local sanitation and infrastructure problems with transparent action and verifiable resolution.

Existing civic reporting systems fail citizens through slow startup, forced authentication before browsing, unsearchable category lists, brittle connectivity handling, opaque status updates, and resolution closures without verifiable proof. JanDrishti solves these structural failures with a **photo-first, offline-resilient, AI-assisted web application (PWA)** built around citizen trust.

### Core Citizen Journey

**Onboarding → Reporting → Submission → Tracking → Resolution**

### Product Principles

1. **Citizen-first, not bureaucracy-first:** Immediate read-only local discovery without login walls or forced profile completion.
2. **Photo-first, not form-first:** Capture or select a photo first; Gemini Vision drafts category, tags, description, and landmark hints in seconds.
3. **Transparent, not opaque:** Plain-language status timelines, public nearby issue feeds, and before/after visual evidence.
4. **Offline-resilient, not network-dependent:** Local draft persistence and queued outbox retries survive poor cellular connections and app restarts.
5. **AI-assisted, not AI-controlled:** Gemini proposes structured drafts, duplicate matches, and before/after comparisons; citizens and deterministic backend rules own every decision.
6. **Privacy-conscious by default:** Zero production PII/coordinate/token logging, minimal permissions, EXIF scrubbing, and server-side AI credentials.
7. **Accessible to all citizens:** `48px × 48px` minimum touch targets, WCAG AA contrast, screen-reader semantics, and 9+ Indian languages.

---

## 2. Target Users & Personas

### Persona 1: Daily Commuter / Resident (Primary Reporter)
- **Context:** Sees overflowing garbage or open drains on a morning walk or commute using a mid-range Android phone on intermittent 4G.
- **Needs:** Report an issue in under 30 seconds without typing paragraphs or scrolling through 21 categories; reliable upload even if signal drops in transit.

### Persona 2: Curious / Cautious Citizen (Guest Explorer)
- **Context:** Wants to check whether a neighborhood issue has already been reported or locate the nearest usable public toilet before stepping out.
- **Needs:** Instant app load (`<1s`), no mandatory OTP gate to view local issues/toilets, clear empty states, and ability to upvote or add a photo later.

### Persona 3: Accessibility & Vernacular-First User
- **Context:** Prefers Hindi, Marathi, Tamil, Telugu, Kannada, Bengali, Gujarati, Malayalam, or Punjabi; may rely on large system fonts or TalkBack/screen readers.
- **Needs:** Unclipped multilingual UI, reliable language switcher with clear Close control, high-contrast labels, and large touch targets.

### Persona 4: Civic Operator / Verifier (MVP Admin/Mock Responder Role)
- **Context:** Reviews incoming reports, updates work status, and uploads "after" cleanup photos so citizens can verify completion.
- **Needs:** Clear complaint queue, duplicate clusters, location pin + landmark, and structured evidence upload.

---

## 3. Core User Journeys

### Journey 1: Instant Onboarding & Guest Discovery
1. User opens JanDrishti → app renders shell in `<1s` with zero artificial splash delays.
2. Optional pre-prompt explains location usage; user grants Approximate or Precise location OR searches locality manually (including short `<=3`-segment place names).
3. User immediately browses nearby reported issues and public toilets in read-only guest mode.
4. Language selector (9+ Indian languages) is accessible from header/onboarding with smooth scrolling and an explicit Close button.

### Journey 2: Under-30-Second Photo-First Reporting
1. Citizen taps **Report Issue** (`48px+` primary CTA). If unauthenticated, prompts streamlined `+91` OTP login (or allows drafting first and authenticating at submission—P0 prompts OTP before submit/at report entry while preserving draft).
2. Citizen takes a photo or chooses one via the OS Photo Picker (no legacy storage permissions).
3. Client validates basic file constraints, compresses/strips EXIF metadata, and uploads to `/api/v1/ai/analyze-report-image`.
4. Gemini Vision checks image quality (blurry/dark/irrelevant warning), suggests top category + tags, drafts a concise issue description, and combines image context + reverse-geocoded coordinates to suggest a landmark.
5. Citizen reviews/edits category (searchable selector), tags, landmark/address, map pin, and description; sees any nearby semantic/spatial duplicate suggestions ("Similar open report 50m away — upvote instead?").
6. Citizen taps unclipped sticky **Submit** CTA.

### Journey 3: Offline-Resilient Submission
1. If offline or experiencing a network timeout (`15–30s` bound), the report and photo blob persist in the IndexedDB outbox (`queued`).
2. User sees clear status badges (`Queued`, `Submitting`, `Submitted`, `Failed`) across app restarts.
3. On reconnect or app reopen, the outbox submits with an `Idempotency-Key` so retries never create duplicate records.

### Journey 4: Tracking & Citizen-Verified Resolution
1. Citizen opens **My Reports** or **Nearby Issues** (safe `0`-report empty states with zero null crashes).
2. Timeline displays plain-language status steps (`Submitted` → `Acknowledged` → `In Progress` → `Resolved — Pending Your Verification` → `Verified & Closed` / `Reopened`).
3. When marked resolved with an "after" photo, Gemini Vision generates an advisory before-and-after comparison summary.
4. Citizen explicitly chooses **Accept Resolution** or **Reopen Issue** with a reason. AI never auto-closes a complaint.

---

## 4. Audit-Derived Functional Requirements

Every requirement maps directly to confirmed baseline defects in `CONTEXT.md` (distinguishing **Baseline Failure** from **JanDrishti Requirement**).

### 4.1 Onboarding, Auth & Navigation
- **FR-ONB-01 (`<1s` Startup):** Eliminate blocking splash sleeps and duplicate bootstrap network calls; render app shell immediately with progressive hydration.
- **FR-ONB-02 (Guest Read-Only Mode):** Unauthenticated citizens can view nearby issues, issue details, and public toilets. Auth is required only for writes (create report, upvote/support, comment, accept/reopen, profile edits).
- **FR-ONB-03 (Multilingual Picker):** Support English + 9 Indian languages (`hi`, `mr`, `ta`, `te`, `kn`, `bn`, `gu`, `ml`, `pa`), accurate native + English labels, visible scroll affordance, unclipped rows, and dedicated accessible Close button.
- **FR-ONB-04 (`+91` Phone & OTP UX):** Fixed `+91` prefix, validate `^[6-9]\d{9}$`, keep Back/Change Number active during OTP resend countdowns, render persistent inline errors (`role="alert"`), and **never** auto-retry `4xx` auth responses.
- **FR-ONB-05 (Location Resilience):** Support coarse and precise browser/OS geolocation with a clear pre-prompt rationale; support manual locality search on the main UI thread accepting short place names (`<=3` comma segments) with geocoder fallback.
- **FR-ONB-06 (Non-Blocking Profile):** Never gate the Profile view behind forced email/name entry; surface optional completion as a dismissible banner.

### 4.2 Photo-First AI Reporting
- **FR-REP-01 (Direct Photo Entry):** Launch directly into camera/Photo Picker choice without an intermediate splash screen or legacy external storage permissions.
- **FR-REP-02 (Image Quality Gate):** Flag blurry, severely underexposed/dark, or off-topic images before submission, allowing retake or citizen override with confirmation.
- **FR-REP-03 (AI Pre-Fill & Searchable Categories):** Replace flat unsearchable 21-item category lists with Gemini top category + searchable category selector (12 concise categories), auto-generated tags (null-safe when empty), drafted description, and landmark suggestion.
- **FR-REP-04 (Editable Form & Sticky CTA):** Address, landmark, description, category, tags, and map pin remain fully editable; `Submit` CTA sits above safe-area insets and never clips behind mobile navigation bars.
- **FR-REP-05 (Duplicate Detection):** Surface nearby open reports within configurable radius (e.g., `100m`) ranked by spatial + Gemini semantic similarity with an "Upvote / Add Context Instead" option.

### 4.3 Offline-First Outbox & Submission
- **FR-OFF-01 (Draft & Outbox Persistence):** Store in-progress drafts and queued submissions (including compressed image blob) in IndexedDB across browser/app restarts.
- **FR-OFF-02 (Bounded Timeouts & Idempotency):** Enforce `15–30s` API request timeouts; attach a UUID `Idempotency-Key` per submission so retries cannot duplicate complaints.
- **FR-OFF-03 (Visible Sync States):** Display explicit `Draft`, `Queued`, `Submitting`, `Submitted`, and `Failed` states with manual retry action.

### 4.4 Discovery & Public Toilets
- **FR-DIS-01 (Nearby Issues & Toilets):** Map + list views for nearby civic issues and public toilets sorted by distance.
- **FR-DIS-02 (Resilient Empty/Error States):** Render explicit loading skeletons, retryable failure cards, and `0`-result states with **Expand Radius** (`2km → 5km → 10km`) and **Retry** actions; zero blank screens or broken image placeholders.
- **FR-DIS-03 (First-Run Zero-Report Safety):** New users with `0` reports receive a clean empty state with a primary "Report Your First Issue" CTA—never crashing on missing timestamps or empty arrays.

### 4.5 Tracking & Verification
- **FR-TRK-01 (Plain-Language Timeline):** Show chronological status events with human-readable descriptions (optionally summarised by Gemini).
- **FR-TRK-02 (Before/After Resolution Evidence):** Display original citizen photo side-by-side with operator resolution photo and Gemini Vision advisory comparison.
- **FR-TRK-03 (Citizen Accept / Reopen):** Only the reporting citizen (or explicit policy timeout outside MVP) transitions `resolved_pending_verification` → `verified_closed` or `reopened`.

---

## 5. Non-Functional Requirements

| Category | Requirement |
|---|---|
| **Performance** | Initial interactive shell render `<1.0s` on warm cache / `<2.5s` on fast 4G; photo-to-submitted-report `<30s` user time; API timeouts bounded `15–30s`. |
| **Security** | HTTPS only; short-lived JWT access tokens (`15m`) + rotating `HttpOnly` refresh cookies; zero production logging of OTPs, tokens, phones, emails, API keys, or exact lat/lng; Gemini keys strictly server-side. |
| **Privacy** | EXIF GPS/device metadata stripped before upload; least-privilege browser permissions with pre-prompt rationale; accurate privacy disclosure; no MAC/device fingerprinting. |
| **Accessibility** | Minimum `48px × 48px` (`min-h-12 min-w-12`) touch targets; WCAG AA contrast (`>=4.5:1` text, `>=3:1` UI); meaningful `aria-label`s; true `placeholder` attributes; scalable `rem` typography; flexible wrapping for long Indian-language translations. |
| **Reliability** | Null-safe JSON parsing across all client/server boundaries; deterministic state transitions; strict schema validation on all Gemini responses. |

---

## 6. MVP Scope (Prioritised)

| Priority | Scope | Included in Hackathon MVP? |
|---|---|---|
| **P0 — Essential Citizen Journey** | `<1s` shell startup, guest nearby browsing, `+91` OTP auth (with mock/sandbox provider for demo), photo-first capture/picker, Gemini Vision classification + tags + description + landmark draft, editable report form, idempotent report submission, basic My Reports & status timeline | **Yes — Core Demo** |
| **P1 — Reliability & Discovery** | IndexedDB draft & offline outbox queue with status badges, nearby issue discovery + radius expansion, public toilet locator, spatial + Gemini semantic duplicate check, null-safe loading/empty/error states | **Yes — Core Reliability** |
| **P2 — Differentiation** | 9+ Indian language picker & translations, Gemini before/after resolution evidence comparison + citizen Accept/Reopen flow, WCAG AA + `48px` accessibility audit pass, category/status filtering | **Partial in Day-1 (Accept/Reopen + Comparison + Picker shell); full 9-language translation post-P1** |

*Note on `CONTEXT.md` alignment:* `CONTEXT.md` groups offline outbox and guest discovery in P1 while this PRD elevates guest browsing and core submission to P0 and keeps offline outbox + toilet discovery in P1 so a complete end-to-end P0 journey ships first. Non-negotiable security and accessibility foundations (`48px` targets, zero log leaks, server-side Gemini keys, `4xx` no-retry) are built into P0 from line one.

---

## 7. Acceptance Criteria

1. **Startup & Guest Mode:** Opening the app as an unauthenticated visitor renders the nearby feed/discover shell in `<1s` without calling auth endpoints or displaying login blockers.
2. **Auth Validation:** Entering `1234567890` triggers a persistent inline error without calling `/auth/otp/request`; entering a valid `[6-9]XXXXXXXXX` number advances to OTP; tapping Back during the 30s resend timer returns to phone edit immediately; a `400`/`401` OTP response never triggers an automatic retry.
3. **Photo-First Reporting (`<30s`):** Selecting a photo skips splash screens, invokes Gemini Vision within bounded timeout, pre-fills category/tags/description/landmark, warns if the photo is blurry/dark, keeps all fields editable, and submits cleanly without clipping the `Submit` button on `360×640` mobile viewports.
4. **Offline & Idempotency:** Disconnecting network before tapping `Submit` saves the report + photo to IndexedDB as `Queued`, survives a page reload, and submits once (single DB row) with `Idempotency-Key` upon reconnection.
5. **Zero-State & Toilet Discovery:** A brand-new user with `0` reports views a clean empty state on **My Reports**; **Public Toilets** displays distance-sorted entries or an empty/error card with working **Expand Radius** and **Retry** controls.
6. **Resolution Control:** Uploading an "after" photo moves a report to `resolved_pending_verification` and displays Gemini's comparison summary; status becomes `verified_closed` or `reopened` **only** after explicit citizen action.
7. **Security & Accessibility:** Production logs contain zero phone numbers, OTPs, tokens, API keys, or precise coordinates; every interactive button/input meets `>=48px × 48px` and has an accessible label.
