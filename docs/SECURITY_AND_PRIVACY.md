# JanDrishti — Security, Privacy & Accessibility Specification

Every control in this document is **non-negotiable** from P0 implementation onward, derived directly from `CONTEXT.md` baseline audit findings and adapted cleanly for the React PWA + FastAPI + Cloud Run stack.

---

## 1. Threat Model & Mitigations

| Threat | Mitigation in JanDrishti |
|---|---|
| **Credential / PII Leakage in Logs** | Production logging uses structured JSON with an enforced redaction filter; OTPs, JWTs, cookies, phone numbers, emails, API keys, and exact coordinates are never logged in prod. |
| **XSS Token Theft** | Refresh tokens live exclusively in `HttpOnly; Secure; SameSite=Lax` cookies; short-lived JWT access tokens (`15m`) reside in React memory only (never `localStorage`). |
| **OTP Brute-Force / SMS Flooding** | Rate limit `/auth/otp/request` (`5 / 15 min` per phone & IP), store HMAC-SHA256 hashed OTPs with `5-min` TTL, lock challenge after `5` wrong guesses, and disable auto-retry on `4xx` in client. |
| **Refresh Token Replay** | Rotate refresh tokens on every `/auth/refresh`; store SHA-256 hashes with `family_id`. Reuse of an old token revokes the entire session family immediately. |
| **AI Key Exposure / Prompt Abuse** | `GEMINI_API_KEY` stays strictly on FastAPI (`Secret Manager`). Untrusted text is delimited inside prompts; outputs undergo strict JSON schema & enum validation. |
| **Malicious File Upload** | Enforce `5 MB` cap, validate binary magic bytes (`jpeg/png/webp`, never trust filename/Content-Type alone), strip EXIF via client re-encode + server image check, serve with `X-Content-Type-Options: nosniff`. |
| **Duplicate Submission / Race Conditions** | Mandatory `Idempotency-Key` on `POST /reports` + transactional row locking (`SELECT ... FOR UPDATE`) on status transitions. |

---

## 2. Data Minimisation & User Privacy

1. **Guest-First Access:** Citizens browse nearby issues and public toilets without creating an account or sharing phone numbers.
2. **EXIF Metadata Scrubbing:** Client re-encodes selected/captured photos on `<canvas>` before upload, stripping camera model, serial number, timestamps, and embedded GPS tags.
3. **Public Feed Anonymisation:** `GET /reports` and `GET /reports/{id}` never return reporter phone numbers, emails, or full user records.
4. **Coordinate Protection:**
   - Logs never record raw `(lat, lng)` in production (at most coarse region/error metadata).
   - Citizens may use Android 12+ Approximate Location or manual locality search; exact home addresses are never requested.
5. **No Invasive Identifiers:** Zero collection of MAC addresses, IMEI, advertising IDs, or cross-site tracking pixels.
6. **Honest Privacy Copy:** Any privacy/consent screen accurately states what is collected (submitted photo, issue coordinates, optional display name/email, and masked phone for login) and confirms Gemini AI only assists with issue classification/comparison.

---

## 3. Secret Management

- **Never commit secrets** (`.env`, service account JSONs, API keys, OTP test secrets, proprietary audit artifacts) to git.
- Repository includes only `.env.example` with placeholder variable names:
  - `DATABASE_URL`
  - `JWT_SECRET`
  - `OTP_HASH_SECRET`
  - `GEMINI_API_KEY`
  - `MAPS_SERVER_API_KEY`
  - `VITE_MAPS_JS_API_KEY` (public browser key strictly restricted by HTTP referrer in Google Cloud Console)
  - `OTP_PROVIDER` (`mock` for local/demo, `msg91`/`twilio` for production)
- **Cloud Run Production:** All backend secrets injected via Google Cloud Secret Manager with least-privilege IAM service accounts.

---

## 4. Logging Policy

- **Debug vs Production Gate:** Verbose request/diagnostic logging is gated strictly behind `APP_ENV=development` and **never** enabled in production (`APP_ENV=production`).
- **Mandatory Redaction Filter:** FastAPI logging middleware & exception handlers scrub:
  - Headers: `Authorization`, `Cookie`, `Set-Cookie`, `X-Api-Key`
  - JSON fields: `otp`, `phone`, `phone_e164`, `email`, `access_token`, `refresh_token`, `password`, `api_key`
  - Query params / payloads matching `lat`, `lng`, `latitude`, `longitude` in production logs.
- **Client Console Hygiene:** Production Vite build strips `console.debug` / `console.log` statements via build config; error boundaries never log user tokens or phone numbers.

---

## 5. Least-Privilege Permission Strategy

| Capability | Browser / Mobile Web Mechanism | Guardrail |
|---|---|---|
| **Photos** | `<input type="file" accept="image/*" capture="environment">` | Uses OS Photo Picker / native camera sheet with **zero** legacy storage permissions (`READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` never needed). |
| **Location** | `navigator.geolocation.getCurrentPosition` | Preceded by clear in-app rationale modal; gracefully accepts Approximate location, denial, or manual locality search fallback. |
| **Phone Dialing (Helplines)** | `<a href="tel:...">` | Equivalent to `ACTION_DIAL` — opens system dialer without direct calling privileges (`CALL_PHONE` never used). |
| **Microphone** | Not requested in MVP | Avoid unused permission prompts entirely. |

---

## 6. Authentication Security Rules

1. **Phone Validation:** Prefix `+91` locked in UI; client and server enforce `^[6-9]\d{9}$`.
2. **Inline Error Persistence:** Auth errors render inline (`role="alert"`) until corrected—never ephemeral toasts that vanish before screen readers or users read them.
3. **Non-Blocking Navigation:** Back/Edit Phone remains clickable during OTP resend countdowns.
4. **No `4xx` Auto-Retry:** HTTP `400`, `401`, `403`, `422`, `429` on `/auth/*` endpoints never trigger automatic retries.
5. **Transport Security:** Enforce HTTPS (`Strict-Transport-Security`, no cleartext HTTP traffic in production).

---

## 7. Accessibility Baseline (WCAG AA & `48px` Touch Rules)

1. **Touch Targets:** Every interactive element (buttons, icon buttons, OTP digit inputs, list items, map controls, language rows, close buttons) enforces minimum `48px × 48px` (`min-h-12 min-w-12` in Tailwind).
2. **Meaningful Accessible Labels:** Every icon-only button, FAB, map pin/recenter button, category badge, and modal close button carries descriptive `aria-label` text (never empty or whitespace).
3. **Proper Form Semantics:** Use `<label htmlFor="...">` and `placeholder="..."` attributes—never pre-fill placeholder text as an input `value`.
4. **Contrast:** Text meets `>= 4.5:1` contrast (large text/UI components `>= 3:1`) across light surfaces, cards, disabled states, and status badges.
5. **Multilingual Layout Resilience:** Avoid fixed-height buttons or `truncate` on primary CTAs; use `min-h-12`, flexible wrapping, and `rem` typography so longer Hindi/Tamil/Malayalam/Telugu labels remain unclipped up to `200%` text scaling.
6. **Sticky Safe-Area CTAs:** Report `Submit` and modal primary buttons respect `env(safe-area-inset-bottom)` so mobile gesture bars never obscure clickable actions.
