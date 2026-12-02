# Janadrishti — Project Context

Public-safe product, UX, reliability, and security context for building **Janadrishti**, a next-generation citizen sanitation & civic issue reporting application. Derived from a static and runtime audit of the existing MoHUA Swachhata citizen workflow (`v2.11.9` baseline) — contains **no** proprietary code, decompiled source, third-party endpoints/keys, or user PII.

---

## 1. Mission & Core Journey

Build a fast, accessible, AI-assisted civic reporting app covering the end-to-end citizen loop:

**Onboarding → Reporting → Submission → Tracking → Resolution**

Primary user goals:
- Report a local sanitation issue in under 30 seconds (photo-first, minimal typing).
- Discover nearby issues and public toilets immediately (guest-friendly read-only browsing).
- Track resolution progress transparently and confirm whether an issue was actually fixed.

---

## 2. Baseline Pain Points to Solve (Audit-Derived Requirements)

Every requirement below directly addresses a confirmed defect or friction point in the baseline citizen app:

### A. Onboarding, Location & Navigation
- **Instant startup (`<1s`):** No artificial `Thread.sleep` delays, no duplicate bootstrap config calls, and no broken placeholder URL parameters.
- **Guest read-only mode:** Let citizens browse city issues and public toilets before requiring OTP login; gate only writes (report, vote, comment, profile) behind auth.
- **Language picker:** Support 9+ Indian languages with accurate metadata, visible scroll affordance, unclipped list items, and a dedicated accessible Close button.
- **Phone & OTP UX:** Show `+91` prefix, validate Indian 10-digit mobile numbers (`[6-9]` start), keep Back navigation functional during OTP resend countdowns (or explain clearly), display persistent inline validation/error messages instead of ephemeral Toasts, and **never** auto-retry `4xx` auth failures.
- **Location resilience:** Support Android 12+ Approximate (`ACCESS_COARSE_LOCATION`) and Precise (`ACCESS_FINE_LOCATION`) seamlessly; ensure manual locality search runs UI error handling on the main thread (never `Toast` from a background `Filter` thread), accepts short place names (`<=3` comma segments), and provides a geocoder fallback.
- **No navigation hijacks:** Never block the `Profile` tab with a forced email-capture screen; keep optional profile completion as a dismissible banner.

### B. Reporting & Submission
- **Photo-first reporting (Gemini Multimodal):** Remove intermediate single-button camera splash screens and flat 21-item unsearchable category lists. Let users snap or pick a photo (using Android Photo Picker / scoped storage without legacy storage permissions), then use **Gemini Vision** to:
  1. Auto-suggest the top issue category + tags.
  2. Flag blurry, dark, or irrelevant photos before upload.
  3. Draft a concise landmark/issue description from image context + reverse-geocoded location.
- **Complete, editable form:** Keep the address/landmark editable alongside the map pin, enforce null-safe parsing when tags/metadata are empty, and ensure the `Submit` CTA is never clipped behind system gesture navigation.
- **Offline-first outbox & deduplication:** Replace long/multi-hour socket timeouts and blocking `ProgressDialog` spinners with bounded 15–30s timeouts, a `WorkManager` offline queue for unreliable cellular connections, and **Gemini semantic + spatial deduplication** ("Similar open report 50m away — upvote/add photo instead?").

### C. Tracking, Utility Discovery & Resolution
- **Null-safe empty & first-run states:** Ensure new users with 0 reports never hit `NullPointerException` on missing timestamps/arrays, provide valid default avatars, and render clear empty states with retry/expand-radius actions on Public Toilet Locator and Notification feeds.
- **AI resolution verification:** When an issue is marked resolved, support before/after photo comparison (**Gemini Vision**) and a clear citizen accept/reopen flow with plain-language status timelines.

---

## 3. Non-Negotiable Security, Privacy & Accessibility Baseline

### Security & Privacy
- **Zero production credential/PII logging:** Gate all HTTP, preference, and diagnostic logging strictly behind `BuildConfig.DEBUG` and redact `Authorization` headers, OAuth tokens, OTPs, phone numbers, emails, API keys, and coordinates.
- **Encrypted local storage:** Store session tokens in Android Keystore-backed `EncryptedSharedPreferences` (never plaintext `SharedPreferences`), use short-lived access tokens with clean refresh rotation, and enforce HTTPS (`usesCleartextTraffic="false"`).
- **Least-privilege permissions & honest copy:**
  - Do not declare `CALL_PHONE` when using `ACTION_DIAL`.
  - Do not request `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` when using Android Photo Picker or camera-only capture.
  - Do not collect device MAC addresses.
  - Show clear pre-prompt rationale before Location / Camera / Microphone permissions.
  - Keep privacy UI copy accurate to actual telemetry/analytics behaviour.

### Accessibility (`>=420dpi` Verified Rules)
- Enforce minimum `48dp x 48dp` touch targets on all buttons, OTP boxes, list rows, icons, and links.
- Set meaningful `contentDescription` on all icons, FABs, map buttons, category images, and close buttons (no blank or single-space descriptions).
- Use `android:hint` rather than `text` for input placeholders, and ensure WCAG AA contrast across light/dark cards and disabled buttons.

---

## 4. Prioritised Build Roadmap

| Priority | Workstream | Focus |
|---|---|---|
| **P0** | Secure Auth & Unblocked Onboarding | Encrypted token storage, zero release log leaks, `<1s` startup, working OTP Back/inline errors, reliable manual location search |
| **P1** | AI Photo-First Reporting & Offline Outbox | Direct camera/picker -> Gemini Vision category/tag/caption + quality gate, `WorkManager` upload queue, spatial/semantic duplicate detection |
| **P1** | Guest Discovery & Reliable Tracking | Guest read-only feed/toilets, null-safe empty states (`0` reports / `0` toilets), non-blocking Profile tab |
| **P2** | Accessibility, Multilingual UX & AI Resolution | `>=48dp` targets, screen-reader labels, unclipped 9+ language picker, Gemini before/after cleanup verification & status summaries |
| **P3** | Operational Hygiene | Clean permission manifest, dynamic/fresh campaign copy, verified bundled fallback assets |

---

## 5. Repository Boundary Note

When working on the public **Janadrishti** app repository, copy only this `CONTEXT.md` (and your new clean source code). Keep any third-party APKs, decompiled trees, vendor URLs, API keys, and device logs strictly out of public version control.
