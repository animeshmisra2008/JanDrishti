# JanDrishti — REST API Specification

**Base URL:** `/api/v1` (health at `/health`)  
**Transport:** HTTPS in production; HTTP only for local development.  
**Content-Type:** `application/json` unless noted (`multipart/form-data` for uploads).  
**No AI endpoints exist.** Analysis, classification, generation, embeddings, and image comparison endpoints were removed.

---

## 1. Conventions

### Error envelope
Every `4xx`/`5xx` response returns:
```json
{
  "error": {
    "code": "INVALID_PHONE_NUMBER",
    "message": "Enter a valid 10-digit Indian mobile number starting with 6-9.",
    "details": [{ "field": "phone", "reason": "must_match_6_to_9_10_digits" }],
    "request_id": "req_9f2a1c4b"
  }
}
```

### Common codes
| HTTP | Code | Meaning / client behaviour |
|---|---|---|
| 400 | `INVALID_OTP` | Wrong OTP. Inline error; **never auto-retry**. |
| 401 | `UNAUTHORIZED` / `TOKEN_EXPIRED` | Missing/expired access token. Client may refresh once, then sign in. |
| 403 | `FORBIDDEN` | Wrong role or not resource owner. **Never auto-retry.** |
| 404 | `NOT_FOUND` | Missing resource. |
| 409 | `INVALID_STATE_TRANSITION` / `IDEMPOTENCY_KEY_REUSED` | Business rule conflict. **Never auto-retry.** |
| 410 | `OTP_EXPIRED` | Request a new OTP. |
| 413 | `FILE_TOO_LARGE` | Image > 5 MB. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Only JPEG, PNG, WebP. |
| 422 | `VALIDATION_ERROR` | Field-level validation failed; show inline. |
| 429 | `RATE_LIMITED` / `TOO_MANY_ATTEMPTS` | Respect `Retry-After`. |
| 500/503 | `INTERNAL_ERROR` / `SERVICE_UNAVAILABLE` | Safe to retry idempotent requests. |

### Authentication
- `Authorization: Bearer <access_token>` on protected routes.
- Access tokens are JWTs (`HS256`, 15 min, claims `sub`, `role`, `exp`, `iat`, `jti`).
- Refresh tokens are opaque random strings, stored hashed, rotated on every refresh, grouped in a family. Reuse of a revoked token revokes the family and returns `401 SESSION_REVOKED`.
- Clients bound request timeouts (20–30 s) with `OkHttp`/`AbortController`. Clients must not auto-retry `4xx`.

### Idempotency
`POST /reports` **requires** header `Idempotency-Key: <uuid>`. Scoped to authenticated user. If the key exists with the same canonical request hash, the original `201` body is replayed. If the hash differs, `409 IDEMPOTENCY_KEY_REUSED`. Keys expire after 7 days.

---

## 2. Health & Config

### `GET /health`
Public. Returns `200 {"status":"ok","database":"ok","version":"0.1.0"}`; if the DB check fails returns `503 {"status":"degraded","database":"error","version":"0.1.0"}`.

### `GET /api/v1/config`
Public. Single lightweight bootstrap call (clients cache and ship defaults).
```json
{
  "app_name": "JanDrishti",
  "version": "0.1.0",
  "categories": [
    { "id": "overflowing_bin", "label": "Overflowing garbage bin" },
    { "id": "blocked_drain", "label": "Blocked storm drain" },
    { "id": "illegal_dumping", "label": "Illegal waste dumping" },
    { "id": "road_damage", "label": "Road damage" },
    { "id": "public_toilet", "label": "Public toilet issue" },
    { "id": "other", "label": "Other civic issue" }
  ],
  "statuses": [
    { "id": "submitted", "label": "Open" },
    { "id": "in_review", "label": "In review" },
    { "id": "assigned", "label": "Scheduled" },
    { "id": "in_progress", "label": "In progress" },
    { "id": "resolved", "label": "Awaiting your verification" },
    { "id": "verified", "label": "Fixed" },
    { "id": "reopened", "label": "Reopened" },
    { "id": "rejected", "label": "Rejected" }
  ],
  "languages": [
    { "code": "en", "label": "English", "native_label": "English" },
    { "code": "hi", "label": "Hindi", "native_label": "हिन्दी" },
    { "code": "mr", "label": "Marathi", "native_label": "मराठी" },
    { "code": "ta", "label": "Tamil", "native_label": "தமிழ்" },
    { "code": "te", "label": "Telugu", "native_label": "తెలుగు" },
    { "code": "kn", "label": "Kannada", "native_label": "ಕನ್ನಡ" },
    { "code": "bn", "label": "Bengali", "native_label": "বাংলা" },
    { "code": "gu", "label": "Gujarati", "native_label": "ગુજરાતી" },
    { "code": "ml", "label": "Malayalam", "native_label": "മലയാളം" },
    { "code": "pa", "label": "Punjabi", "native_label": "ਪੰਜਾਬੀ" }
  ],
  "default_radius_m": 2000,
  "max_radius_m": 25000,
  "max_image_bytes": 5242880,
  "accepted_image_types": ["image/jpeg", "image/png", "image/webp"]
}
```

---

## 3. Authentication

### `POST /api/v1/auth/otp/request`
Public, rate-limited (5 requests / 15 min per phone).  
Request: `{ "phone": "9876543210" }` (accepts `+91` prefix, spaces, dashes; normalises to `+91XXXXXXXXXX`; must match `^[6-9]\d{9}$`).  
Response `200`:
```json
{ "challenge_id": "uuid", "expires_in_seconds": 300, "resend_after_seconds": 30, "dev_otp": "123456" }
```
`dev_otp` is present **only** when backend runs with `OTP_DEV_MODE=true` (local/demo). Errors: `422 INVALID_PHONE_NUMBER`, `429 RATE_LIMITED` with `Retry-After`.

### `POST /api/v1/auth/otp/verify`
Public. Request: `{ "challenge_id": "uuid", "otp": "123456" }`. Max 5 attempts per challenge.  
Response `200`:
```json
{
  "access_token": "jwt...",
  "token_type": "bearer",
  "expires_in": 900,
  "refresh_token": "opaque...",
  "refresh_expires_in": 1209600,
  "user": { "id": "uuid", "phone_masked": "+91 ****** 3210", "display_name": null, "email": null, "preferred_language": "en", "home_ward": null, "role": "citizen", "reports_count": 0, "created_at": "..." }
}
```
Errors: `400 INVALID_OTP`, `404 CHALLENGE_NOT_FOUND`, `410 OTP_EXPIRED`, `429 TOO_MANY_ATTEMPTS`.

### `POST /api/v1/auth/refresh`
Public. Request: `{ "refresh_token": "opaque..." }`. Response `200` has the same schema as verify (new access + new refresh token, old revoked). Errors: `401 INVALID_REFRESH_TOKEN`, `401 SESSION_REVOKED`.

### `POST /api/v1/auth/logout`
Request: `{ "refresh_token": "opaque..." }`. Revokes the token family. Response `204`.

---

## 4. Users

### `GET /api/v1/users/me` (Bearer)
Returns the user object shown in verify, including `reports_count`.

### `PATCH /api/v1/users/me` (Bearer)
Request (all optional): `{ "display_name": "Asha", "email": "asha@example.com", "preferred_language": "kn", "home_ward": "Ward 80" }`.  
Response `200`: updated user object. `preferred_language` must be one of the 10 codes; email validated; `display_name` 1–80 chars.

---

## 5. Locations (deterministic local lookup)

### `GET /api/v1/locations/search?q=<query>&limit=8`
Public. Accepts short queries (≥ 2 chars; `<= 3` comma segments never rejected). Case-insensitive substring match over a bundled locality table.  
Response `200`:
```json
{
  "results": [
    { "label": "Indiranagar, Ward 80", "locality": "Indiranagar", "ward": "Ward 80", "latitude": 12.9784, "longitude": 77.6408 }
  ]
}
```

### `GET /api/v1/locations/reverse?lat=12.9784&lng=77.6408`
Public. Returns nearest locality within 25 km.
```json
{ "address_text": "Indiranagar, Ward 80", "locality": "Indiranagar", "ward": "Ward 80", "landmark_hint": null, "latitude": 12.9784, "longitude": 77.6408, "fallback_used": false }
```
If nothing is within 25 km: `address_text: ""`, `ward: null`, `fallback_used: true`.

---

## 6. Media

### `POST /api/v1/media` (Bearer, multipart/form-data)
Fields: `file` (required, JPEG/PNG/WebP, ≤ 5 MB, shortest side ≥ 64 px, max 8000 px side), `kind` (`issue` default, or `resolution` for operators only).  
Server validates MIME by decoding magic bytes/image with Pillow (ignores client filename/Content-Type), verifies dimensions, strips any remaining metadata by re-encoding, stores in local media root or S3-compatible storage.  
Response `201`:
```json
{ "id": "uuid", "url": "/api/v1/media/uuid", "mime_type": "image/jpeg", "size_bytes": 412900, "width": 1280, "height": 960, "kind": "issue" }
```

### `GET /api/v1/media/{media_id}`
Public. Returns image bytes (`200`, correct `Content-Type`, `X-Content-Type-Options: nosniff`) or redirects to a short-lived S3 URL. Errors: `404 MEDIA_NOT_FOUND`.

---

## 7. Reports

### Category IDs
`overflowing_bin`, `blocked_drain`, `illegal_dumping`, `road_damage`, `public_toilet`, `other`.

### Status IDs and labels
| Status | Label | Meaning |
|---|---|---|
| `submitted` | Open | Received, awaiting operator review |
| `in_review` | In review | Operator is checking the report |
| `assigned` | Scheduled | Assigned to a team |
| `in_progress` | In progress | Team is working on it |
| `resolved` | Awaiting your verification | Resolution photo uploaded; reporter must accept or reopen |
| `verified` | Fixed | Reporter accepted resolution |
| `reopened` | Reopened | Reporter rejected resolution; needs operator action |
| `rejected` | Rejected | Operator rejected with reason |

### Report summary object
```json
{
  "id": "uuid",
  "tracking_code": "JD-7K3M2Q",
  "title": "Overflowing garbage bin near Metro Gate 2",
  "category": "overflowing_bin",
  "category_label": "Overflowing garbage bin",
  "description": "Green municipal bin is full...",
  "status": "submitted",
  "status_label": "Open",
  "latitude": 12.9784,
  "longitude": 77.6408,
  "address_text": "12th Main Rd, Indiranagar",
  "landmark": "Near Metro Gate 2",
  "ward": "Ward 80",
  "assigned_team": null,
  "support_count": 14,
  "has_supported": false,
  "primary_image_url": "/api/v1/media/uuid",
  "distance_meters": 180,
  "created_at": "...",
  "updated_at": "...",
  "resolved_at": null,
  "verified_at": null
}
```

### Report detail object
Summary fields plus:
```json
{
  "photos": [ { "id": "uuid", "url": "/api/v1/media/uuid", "width": 1280, "height": 960, "kind": "issue", "created_at": "..." } ],
  "resolution_photo": { "id": "uuid", "url": "/api/v1/media/uuid", "width": 1280, "height": 960, "kind": "resolution", "created_at": "..." },
  "resolution_note": "Area cleared and disinfected.",
  "timeline": [
    { "id": "uuid", "from_status": null, "to_status": "submitted", "status_label": "Open", "actor_role": "citizen", "note": null, "created_at": "..." }
  ],
  "verification": { "decision": "accepted", "note": null, "created_at": "..." },
  "is_reporter": false,
  "can_verify": false
}
```
`verification` is the latest verification record or `null`. `can_verify` is true only when the viewer is the reporter and status is `resolved`.

### `GET /api/v1/reports/nearby`
Public, Bearer optional (for `has_supported`). Query: `lat` (required), `lng` (required), `radius_m` (default 2000, max 25000), `category` (optional), `status` (optional, comma-separated allowed), `limit` (1–50, default 50). Excludes `rejected` by default unless requested. Sorted by distance ascending. Uses PostGIS `ST_DWithin`/`ST_Distance` on PostgreSQL.  
Response: `{ "items": [ReportSummary], "total": 3, "radius_m": 2000 }`.

### `GET /api/v1/reports/mine` (Bearer)
Response `{ "items": [ReportSummary], "total": 0 }` (never null; zero-report users get empty array). Sorted by created_at desc.

### `GET /api/v1/reports/duplicates`
Public, Bearer optional. Deterministic duplicate-candidate finder — **never auto-merges**.  
Query: `lat`, `lng`, `radius_m` (default 150, max 500), `category` (optional), `title` (optional), `description` (optional), `exclude_id` (optional).  
Logic:
- Candidates are open reports (`submitted`, `in_review`, `assigned`, `in_progress`, `reopened`) within `radius_m`.
- If `category` is supplied, same category is required.
- Optional text overlap is computed with simple lowercased word-token overlap (stop-words removed); no ML, embeddings, or statistical models.
- Ranked by distance ascending, then support count descending. Max 5.
- `reason` is a factual string, e.g. `"Same category (Overflowing garbage bin) · 48 m away · Open for 2 days"`.
Response:
```json
{
  "candidates": [
    {
      "report_id": "uuid", "tracking_code": "JD-7K3M2Q", "title": "Overflowing garbage bin on 12th Main",
      "category": "overflowing_bin", "category_label": "Overflowing garbage bin",
      "status": "in_review", "status_label": "In review",
      "distance_meters": 48, "support_count": 14, "primary_image_url": "/api/v1/media/uuid",
      "reason": "Same category (Overflowing garbage bin) · 48 m away · 14 supporters",
      "created_at": "..."
    }
  ]
}
```

### `POST /api/v1/reports` (Bearer, requires `Idempotency-Key`)
Request:
```json
{
  "category": "overflowing_bin",
  "title": "Overflowing garbage bin near Metro Gate 2",
  "description": "Green municipal bin is full and waste has spilled onto the footpath.",
  "landmark": "Near Metro Gate 2",
  "address_text": "12th Main Rd, Indiranagar",
  "ward": "Ward 80",
  "latitude": 12.9784,
  "longitude": 77.6408,
  "media_ids": ["uuid"]
}
```
Validation: `title` 5–120; `description` 10–1000; lat ∈ [-90, 90]; lng ∈ [-180, 180]; `media_ids` 1–3 items, each must exist, belong to caller, `kind = "issue"`, and be unattached. If `ward` is absent, nearest known locality ward is used when within 25 km.  
Response `201` = ReportDetail. Links media, creates `submitted` timeline event, stores idempotency record. Errors: `422`, `400 INVALID_MEDIA`, `409 IDEMPOTENCY_KEY_REUSED`.

### `GET /api/v1/reports/{report_id}`
Public, Bearer optional. Returns ReportDetail (same as above). Errors: `404 REPORT_NOT_FOUND`.

### `POST /api/v1/reports/{report_id}/support` (Bearer)
Idempotently adds caller's support. Response `200 {"report_id": "...", "supported": true, "support_count": 15}`.

### `DELETE /api/v1/reports/{report_id}/support` (Bearer)
Idempotently removes caller's support. Response `200 {"report_id": "...", "supported": false, "support_count": 14}`.

### `POST /api/v1/reports/{report_id}/verification` (Bearer, reporter only)
Request: `{ "decision": "accept" | "reopen", "note": "optional, required for reopen (2–500 chars)" }`.  
Precondition: `status == "resolved"` (else `409 INVALID_STATE_TRANSITION`), caller is reporter (else `403 FORBIDDEN`).  
Effects: `accept` → `verified`; `reopen` → `reopened`. Inserts `report_verifications` row and timeline event. Response `200` = ReportDetail.

---

## 8. Public Toilets

### `GET /api/v1/toilets`
Public. Query: `lat`, `lng` (required), `radius_m` (default 2000, max 25000), `free` (bool), `accessible` (bool), `women` (bool), `limit` (1–50, default 50). Sorted by distance; uses PostGIS on PostgreSQL. Only operational toilets are returned.  
Response:
```json
{
  "items": [
    {
      "id": "uuid", "name": "Indiranagar Metro Sulabh Complex", "address": "CMH Road, Indiranagar", "ward": "Ward 80",
      "latitude": 12.9789, "longitude": 77.6412, "distance_meters": 240,
      "category": "public", "is_free": true, "is_accessible": true, "has_women_section": true,
      "is_operational": true, "open_hours": "5:30 AM – 10:30 PM",
      "amenities": ["Running water", "Wheelchair ramp", "Women's section"],
      "image_url": "/static/seed/toilet_indiranagar_metro.jpg"
    }
  ],
  "total": 1,
  "radius_m": 2000
}
```

---

## 9. Operator Endpoints (Bearer, role `operator` or `admin`; else 403)

### `GET /api/v1/operator/reports`
Query: `status` (optional), `category` (optional), `q` (optional, matches tracking code, title, description, landmark, address), `limit` (1–100, default 50), `offset` (≥ 0). Sorted newest first.  
Response: `{ "items": [ReportSummary], "total": 12, "limit": 50, "offset": 0 }`.

### `GET /api/v1/operator/summary`
Response: `{ "total": 12, "unassigned": 5, "awaiting_verification": 2, "resolved": 3, "by_status": { "submitted": 3, "in_review": 2, "assigned": 1, "in_progress": 2, "resolved": 2, "verified": 1, "reopened": 1, "rejected": 0 } }`.

### `GET /api/v1/operator/reports/{report_id}`
Returns ReportDetail.

### `PATCH /api/v1/operator/reports/{report_id}/status`
Request: `{ "status": "in_review" | "assigned" | "in_progress" | "rejected", "note": "optional", "team": "optional, required for assigned" }`.  
Allowed transitions only:
- `in_review` ← `submitted`, `reopened`
- `assigned` ← `submitted`, `in_review`, `reopened`, `assigned` (team required 2–80 chars; updates `assigned_team`, creates assignment row)
- `in_progress` ← `assigned`
- `rejected` ← `submitted`, `in_review`, `assigned` (note required 2–500 chars)

Otherwise `409 INVALID_STATE_TRANSITION`. Appends timeline event; sets `updated_at`. Response `200` = ReportDetail.

### `POST /api/v1/operator/reports/{report_id}/updates`
Request: `{ "note": "Material and crew dispatched." }` (2–1000 chars). Adds a timeline event with `from_status == to_status == current status` and `actor_role = "operator"`; does not change status. Response `200` = ReportDetail.

### `POST /api/v1/operator/reports/{report_id}/resolve`
Request: `{ "resolution_media_id": "uuid", "note": "Area cleared and disinfected." }` (`note` optional 2–500).  
Preconditions: current status must be `in_progress`; media must exist, `kind = "resolution"`, uploaded by caller, unattached.  
Effects: status → `resolved`, `resolved_at = now`, media linked to report, `resolution_note` stored, timeline event appended. Report then awaits reporter verification. Response `200` = ReportDetail. Errors: `409 INVALID_STATE_TRANSITION`, `400 INVALID_MEDIA`.

---

## 10. Media URL handling
All `url`, `primary_image_url`, `image_url` values may be relative to the API origin (`/api/v1/media/...` or `/static/...`). Clients resolve them against the API base origin. Android's Coil image loader follows redirects; dashboard uses the same helper.
