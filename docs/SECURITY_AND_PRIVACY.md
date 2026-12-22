# JanDrishti — Security & Privacy

Scope: Android citizen app, operator dashboard, FastAPI backend, PostgreSQL/PostGIS, local/S3 media storage. Principles: data minimisation, least privilege, deterministic logic, no AI processing, no production PII logging.

---

## 1. Threat Model & Mitigations

| Threat | Mitigation |
|---|---|
| OTP brute force / SMS flooding | 5 OTP requests / 15 min per phone; 5 verification attempts per challenge; 5-minute expiry; HMAC-hashed OTP in DB; constant-time compare; no auto-retry of `4xx`. |
| Token theft / replay | JWT access tokens 15 min; opaque refresh tokens hashed (SHA-256) server-side, rotated on every refresh, grouped in a family; reuse of a revoked token revokes the family. Android stores tokens in app-private DataStore; dashboard keeps access token in memory and refresh token in localStorage. |
| IDOR / privilege escalation | Every report action checks ownership or role in the service layer: only reporter can verify/reopen; only `operator`/`admin` can access `/operator/*`; media can only be attached by uploader. |
| Illegal state changes | Transition table enforced in backend services inside a transaction; clients mirror but never decide. Dashboard disables invalid actions. |
| Duplicate submissions / retries | Mandatory `Idempotency-Key` on `POST /reports` with payload hash; WorkManager reuses the same key across retries. |
| Malicious upload | 5 MB max; server decodes with Pillow to confirm JPEG/PNG/WebP (ignores client filename); dimension caps; re-encode strips metadata; stored under random UUID keys outside web root; served with correct Content-Type and `nosniff`. |
| SQL injection / mass assignment | SQLAlchemy parameterised queries; Pydantic schemas whitelist fields; no raw user SQL. |
| XSS (dashboard) | React escaping; fields rendered as text, no `dangerouslySetInnerHTML`; API returns JSON. |
| Secret leakage | `.env` git-ignored; only `.env.example` committed; Docker Compose reads env; production uses secret manager. |
| Coordinate / PII exposure | Exact coordinates shown only for the public civic issue itself (needed to locate it); never logged in production; no reporter phone/email in public responses; operator views masked phone only. |
| Prompt injection / AI abuse | Not applicable: no AI/LLM integration exists. |

---

## 2. Data Minimisation

- Only phone number is mandatory to authenticate; display name, email, home ward are optional and never block app use.
- Guests can browse nearby reports and public toilets with no account.
- Public report responses contain issue data, category, coordinates/address, support count, timeline notes, and photos — no reporter identity.
- Phone numbers returned only masked (`+91 ****** 3210`).
- Photo EXIF (GPS, device model, timestamps) is stripped: Android re-encodes captured/picked images before upload and the backend re-encodes with Pillow, discarding metadata.
- No device identifiers (IMEI, MAC, advertising ID), no location history storage, no analytics/tracking SDKs.
- No AI vendors receive any data.

---

## 3. Secrets & Configuration

- Root `.env.example`, `backend/.env.example`, `dashboard/.env.example` list variable names with safe placeholders.
- Never commit `.env`, keystores, service-account JSON, real credentials, or production data.
- Backend secrets: `DATABASE_URL`, `JWT_SECRET`, `OTP_HASH_SECRET`, `OTP_DEV_CODE` (dev only), `S3_*` credentials (if S3 storage). Rotate `JWT_SECRET` to invalidate all access tokens.
- `OTP_DEV_MODE=true` returns the OTP in the API response for local/demo use. It must be `false` in production and replaced by an SMS provider adapter.
- Docker Compose demo credentials (`jandrishti`/`jandrishti`, MinIO keys) are local-only defaults, not production values.
- Android: no API keys required; API base URL configured via Gradle property/env `JANDRISHTI_API_BASE_URL`.

---

## 4. Logging Policy

- Backend structured logs include request id, method, path, status, duration.
- A redaction filter replaces sensitive values before logging: `authorization`, `cookie`, `set-cookie`, `token`, `access_token`, `refresh_token`, `otp`, `dev_otp`, `phone`, `email`, `password`, `secret`, `x-api-key`, and `latitude`/`longitude`/`lat`/`lng` in production (`APP_ENV=production`).
- Never log request bodies for `/auth/*`, `/users/*`, `/media`, or coordinates.
- Exceptions return generic `INTERNAL_ERROR` with request id; stack traces only in server console when `APP_ENV=development`.
- Android release build: no logging of tokens, responses containing tokens, or phone numbers; debug logging gated behind `BuildConfig.DEBUG`.
- Dashboard: no `console.log` of auth tokens; errors shown generically.

---

## 5. Permissions (Android)

| Capability | Mechanism | Permission |
|---|---|---|
| Take photo | CameraX with in-app capture screen | `CAMERA` (runtime, with rationale) |
| Choose photo | `ActivityResultContracts.PickVisualMedia` (system Photo Picker) | None (no storage permissions) |
| Location | Platform `LocationManager` / `getCurrentLocation` | `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` (runtime; approximate accepted) |
| Network | Retrofit/OkHttp | `INTERNET`, `ACCESS_NETWORK_STATE` (for WorkManager constraints) |
| Get directions | `Intent(ACTION_VIEW, geo:lat,lng?q=...)` | None; **no `CALL_PHONE`** |

- Request location only when the user triggers nearby discovery/location; explain rationale in-line if denied; never loop permission prompts. Permission denial falls back to manual locality search/demo default.
- App manifest must not declare `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `CALL_PHONE`, `READ_PHONE_STATE`, or `ACCESS_BACKGROUND_LOCATION` for the MVP.

---

## 6. Authentication Security

- Phone validation: fixed `+91`, normalised to E.164, ten digits starting `6–9`.
- OTP request responses do not reveal whether a user exists; challenges are keyed by `challenge_id`.
- Wrong OTP shows persistent inline error; OTP expiry returns `410`; attempts exhausted returns `429`.
- No automatic client retry of `400/401/403/404/409/410/422/429`.
- One automatic refresh attempt on `401 TOKEN_EXPIRED` via `/auth/refresh`; failure returns user to sign-in.
- Password login does not exist; there are no default production credentials. Seeded operator (`+91 90000 00001`) plus dev OTP is demo-only.

---

## 7. Transport & Deployment Hardening

- HTTPS enforced in production at the load balancer/proxy; `Strict-Transport-Security`; Android release build disallows cleartext (`usesCleartextTraffic="false"`); debug builds allow cleartext only for local development hosts via `network_security_config.xml`.
- CORS restricted to configured dashboard origins (`CORS_ORIGINS`); no wildcard with credentials.
- Security headers on API (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`).
- Dashboard stores refresh token in `localStorage`; acceptable for the operator demo, moving to `HttpOnly` cookies is a post-MVP hardening step.
- Rate limiting on OTP endpoints; add gateway rate limiting before public exposure.

---

## 8. Data Retention & User Rights (MVP posture)

- Users may edit optional profile fields; account deletion/export is not yet implemented and must be added before public launch.
- OTP challenges are short-lived; expired rows can be pruned.
- Reports remain public civic records unless a deletion policy is introduced.
- Uploaded media is stored under UUID keys; no original filename is retained.

---

## 9. Accessibility Baseline

- Minimum 48dp × 48dp touch targets for every interactive control (buttons, chips, OTP boxes, list rows, icon buttons, bottom navigation).
- Meaningful `contentDescription` on icons/images and `aria-label`/labels in dashboard forms; decorative images marked as such.
- Contrast ≥ 4.5:1 for body text, ≥ 3:1 for large text/UI components; status badges combine colour with text labels.
- Inputs use visible labels and hints, inline errors announced to accessibility services, no placeholder-as-label.
- Text scalable up to 200% without clipped CTAs; long translated strings wrap; primary screen CTAs in scrollable content/sticky safe-area padding.
- Language picker lists native names, scrolls smoothly, shows all entries unclipped, and has an accessible Close button.
- Toilet "open now" indicators are text + colour, not colour alone.

---

## 10. Security Checklist before any public deployment
- [ ] `OTP_DEV_MODE=false` and real SMS provider configured
- [ ] `APP_ENV=production`, unique high-entropy `JWT_SECRET` and `OTP_HASH_SECRET` in secret manager
- [ ] HTTPS + HSTS enforced; Android release cleartext disabled
- [ ] CORS origins restricted to production dashboard
- [ ] Logs verified free of OTPs, tokens, phone numbers, emails, coordinates
- [ ] Rate limiting verified at edge + app
- [ ] Dependency vulnerability scan and backup/restore drill completed
