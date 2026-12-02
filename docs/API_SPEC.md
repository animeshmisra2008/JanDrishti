# JanDrishti — REST API Specification

**Base URL:** `/api/v1`  
**Transport:** HTTPS only (`TLS 1.2+`)  
**Content-Type:** `application/json` (except `multipart/form-data` for image upload/analysis)

---

## 1. Conventions, Errors & Idempotency

### Standard Error Envelope
All `4xx`/`5xx` responses return a consistent JSON structure with zero stack traces, SQL errors, or PII:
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

### Error Codes & Retry Rules
- `400 BAD_REQUEST` / `422 VALIDATION_ERROR`: Client input invalid. **Never auto-retry.**
- `401 UNAUTHORIZED`: Missing/expired access token. Client attempts **one** `/auth/refresh`; if refresh fails, prompt login—**never** auto-retry auth endpoints.
- `403 FORBIDDEN`: Role or resource ownership mismatch. **Never auto-retry.**
- `409 CONFLICT`: Illegal state transition or `Idempotency-Key` reused with a different payload.
- `429 RATE_LIMITED`: Respect `Retry-After` header; surface inline wait message.
- `500` / `503` / `504`: Transient server/upstream error. Safe to retry if idempotent or `GET`.

### Idempotency & Client Timeouts
- Client enforces bounded `15–30s` `AbortController` timeouts (`25s` standard, `20s` AI analysis).
- `POST /reports` **requires** `Idempotency-Key: <uuid-v4>`. Duplicate calls from the same authenticated user with matching payload hash replay the original `201` response without creating a second complaint.

---

## 2. Health & Bootstrap

### `GET /health`
- **Auth:** Public
- **Response `200`:** `{ "status": "ok", "version": "1.0.0" }` (no DB credentials or internals).

### `GET /config`
- **Auth:** Public (single lightweight bootstrap call; optional—frontend ships sensible defaults so startup stays `<1s`).
- **Response `200`:**
  ```json
  {
    "supported_languages": ["en", "hi", "mr", "ta", "te", "kn", "bn", "gu", "ml", "pa"],
    "categories": ["garbage_dump", "overflowing_bin", "open_drain", "stagnant_water", "public_toilet_unclean", "sewage_overflow", "dead_animal", "sweeping_needed", "construction_debris", "broken_streetlight", "damaged_road_pothole", "other"],
    "max_image_bytes": 5242880,
    "default_radius_meters": 2000
  }
  ```

---

## 3. Authentication Endpoints

### `POST /auth/otp/request`
- **Auth:** Public (rate-limited: 5 req / 15 min per phone & IP)
- **Request:** `{ "phone": "9876543210" }` (normalized to `+919876543210`; validated against `^[6-9]\d{9}$`)
- **Response `200`:**
  ```json
  {
    "challenge_id": "uuid",
    "expires_in_seconds": 300,
    "resend_after_seconds": 30
  }
  ```
- **Errors:** `422 INVALID_PHONE_NUMBER`, `429 RATE_LIMITED`.

### `POST /auth/otp/verify`
- **Auth:** Public (max 5 attempts per challenge)
- **Request:** `{ "challenge_id": "uuid", "phone": "9876543210", "otp": "123456" }`
- **Response `200`:** Sets `HttpOnly; Secure; SameSite=Lax` cookie `jd_refresh` and returns:
  ```json
  {
    "access_token": "jwt...",
    "token_type": "bearer",
    "expires_in": 900,
    "user": {
      "id": "uuid",
      "masked_phone": "+91******3210",
      "display_name": null,
      "email": null,
      "preferred_lang": "en",
      "role": "citizen",
      "avatar_key": "default_1"
    }
  }
  ```
- **Errors:** `400 INVALID_OTP`, `410 OTP_EXPIRED`, `429 TOO_MANY_ATTEMPTS`. **Never auto-retried by client.**

### `POST /auth/refresh`
- **Auth:** Refresh cookie `jd_refresh`
- **Response `200`:** Rotates `jd_refresh` cookie + returns new `{ "access_token", "expires_in": 900 }`.
- **Security:** Reuse of an already-rotated token immediately revokes the entire token family (`401 SESSION_REVOKED`).

### `POST /auth/logout`
- **Auth:** Refresh cookie / Bearer optional
- **Response `204`:** Revokes refresh token family and clears `jd_refresh` cookie.

---

## 4. User Profile Endpoints

### `GET /me`
- **Auth:** Bearer JWT
- **Response `200`:** Safe user profile (`masked_phone`, `display_name`, `email`, `preferred_lang`, `avatar_key`, `profile_complete_hint: boolean`).

### `PATCH /me`
- **Auth:** Bearer JWT
- **Request:** Partial update `{ "display_name"?: string, "email"?: string | null, "preferred_lang"?: string }`
- **Response `200`:** Updated user object. Always optional; never blocks app navigation.

---

## 5. Location Search & Reverse Geocoding

### `GET /locations/search?q=<query>`
- **Auth:** Public (guest-friendly)
- **Rules:** Accepts short queries (`>=2` chars, handles `<=3` comma segments cleanly without rejection).
- **Response `200`:**
  ```json
  {
    "results": [
      {
        "label": "Indiranagar, Bengaluru, Karnataka",
        "latitude": 12.9784,
        "longitude": 77.6408
      }
    ]
  }
  ```

### `GET /locations/reverse?lat=12.9784&lng=77.6408`
- **Auth:** Public
- **Response `200`:** `{ "address_text": "100 Feet Road, Indiranagar, Bengaluru", "landmark_hint": "Near Metro Station", "fallback_used": false }`

---

## 6. Media & AI Assistance Endpoints

### `POST /media`
- **Auth:** Bearer JWT
- **Content-Type:** `multipart/form-data` (`file`, `purpose`: `initial_issue | resolution_after`)
- **Validation:** Magic-byte check (`jpeg/png/webp`), `<= 5 MB`.
- **Response `201`:**
  ```json
  {
    "media_id": "uuid",
    "url": "/api/v1/media/uuid/content",
    "mime_type": "image/jpeg",
    "size_bytes": 412900
  }
  ```

### `POST /ai/analyze-report-image`
- **Auth:** Bearer JWT
- **Content-Type:** `multipart/form-data` (`file`, optional `lat`, `lng`, `lang`)
- **Timeout:** `20s` bounded Gemini call with deterministic fallback.
- **Response `200`:**
  ```json
  {
    "quality_check": {
      "is_acceptable": true,
      "flag": "ok",
      "warning_message": null
    },
    "suggested_category": "garbage_dump",
    "confidence": 0.91,
    "tags": ["plastic_waste", "roadside", "uncollected"],
    "draft_description": "Accumulated household and plastic garbage dumped along the roadside edge.",
    "suggested_landmark": "Near Indiranagar 100ft Rd Junction",
    "fallback_used": false
  }
  ```
- **Fallback on AI failure (`200` with `fallback_used: true`):** Returns `suggested_category: "other"`, `tags: []`, empty `draft_description`, allowing citizen manual completion without blocking reporting.

### `GET /reports/duplicates?lat=...&lng=...&category=...&q=...`
- **Auth:** Public or Bearer JWT
- **Behaviour:** Finds open reports within `150m` and invokes Gemini semantic similarity if `>=1` spatial candidate exists.
- **Response `200`:**
  ```json
  {
    "candidates": [
      {
        "report_id": "uuid",
        "tracking_code": "JD-2026-00412",
        "category": "garbage_dump",
        "description": "Overflowing garbage pile near bus stop.",
        "distance_meters": 48,
        "similarity_reason": "Both describe roadside uncollected garbage near the same junction.",
        "vote_count": 7,
        "thumbnail_url": "/api/v1/media/uuid/content"
      }
    ]
  }
  ```

---

## 7. Reports & Resolution Endpoints

### `GET /reports` (Guest Read-Only Discovery)
- **Auth:** Public (if authenticated, includes `viewer_has_voted`)
- **Query Params:** `lat`, `lng`, `radius_m` (default `2000`, max `25000`), `category`, `status`, `limit` (`<=50`), `offset` (`>=0`).
- **Response `200`:**
  ```json
  {
    "items": [
      {
        "id": "uuid",
        "tracking_code": "JD-2026-00412",
        "category": "garbage_dump",
        "tags": ["plastic_waste", "roadside"],
        "description": "...",
        "landmark": "Near Bus Stop",
        "address_text": "100 Feet Road, Indiranagar",
        "latitude": 12.9784,
        "longitude": 77.6408,
        "distance_meters": 180,
        "status": "submitted",
        "vote_count": 4,
        "viewer_has_voted": false,
        "primary_image_url": "/api/v1/media/uuid/content",
        "created_at": "2026-12-02T08:15:00Z"
      }
    ],
    "total": 1,
    "radius_m": 2000
  }
  ```

### `GET /reports/mine`
- **Auth:** Bearer JWT
- **Response `200`:** Same list envelope; safely returns `{ "items": [], "total": 0 }` for first-run users (`0` reports).

### `POST /reports`
- **Auth:** Bearer JWT
- **Headers:** `Idempotency-Key: <uuid-v4>` (Required)
- **Request:**
  ```json
  {
    "media_ids": ["uuid"],
    "category": "garbage_dump",
    "tags": ["plastic_waste", "roadside"],
    "description": "Uncollected garbage heap blocking pedestrian path.",
    "landmark": "Opposite Primary School Gate",
    "address_text": "12th Main, Indiranagar",
    "latitude": 12.9784,
    "longitude": 77.6408,
    "location_precision": "precise",
    "ai_assisted": true,
    "ai_suggested_category": "garbage_dump"
  }
  ```
- **Response `201`:** Full created report object with `tracking_code` and initial `submitted` timeline event.

### `GET /reports/{report_id}`
- **Auth:** Public (PII of reporter is never exposed; only anonymized/first-name or "Citizen Reporter")
- **Response `200`:** Full report detail including `media` (`initial_issue`, `resolution_after`), `timeline` (`report_status_events`), `plain_language_summary` (cached/generated), and `ai_resolution_check` (if resolved).

### `POST /reports/{report_id}/vote`
- **Auth:** Bearer JWT
- **Response `200`:** `{ "report_id": "uuid", "vote_count": 5, "viewer_has_voted": true }` (toggles or idempotently ensures upvote via `POST` / `DELETE`).

### `POST /reports/{report_id}/status` (Operator / Demo Responder Action)
- **Auth:** Bearer JWT (`role in ['operator', 'admin']`)
- **Request:** `{ "to_status": "resolved_pending_verification", "after_media_id": "uuid", "note": "Area cleared and disinfected." }`
- **Side Effect:** When `to_status == "resolved_pending_verification"`, triggers Gemini before/after comparison (`ai_resolution_checks`) asynchronously or within `15s` bounded wait with safe fallback if AI is unavailable.
- **Response `200`:** Updated report + timeline event + advisory comparison.

### `POST /reports/{report_id}/verify` (Citizen Accept / Reopen)
- **Auth:** Bearer JWT (must match `report.reporter_id`)
- **Precondition:** `report.status == "resolved_pending_verification"` (else `409 INVALID_STATE_TRANSITION`).
- **Request:** `{ "decision": "accept" | "reopen", "reason"?: string }` (`reason` required when `decision == "reopen"`).
- **Response `200`:** Updated report transitioning deterministically to `verified_closed` or `reopened`.

---

## 8. Public Toilet Discovery Endpoints

### `GET /toilets`
- **Auth:** Public (guest-friendly)
- **Query Params:** `lat`, `lng`, `radius_m` (default `2000`), `accessible_only` (`boolean`), `free_only` (`boolean`)
- **Response `200`:**
  ```json
  {
    "items": [
      {
        "id": "uuid",
        "name": "BBMP Public Convenience — Indiranagar",
        "address": "CMH Road, Indiranagar",
        "latitude": 12.9789,
        "longitude": 77.6412,
        "distance_meters": 220,
        "category": "accessible",
        "is_accessible": true,
        "is_free": true,
        "open_hours": "06:00 - 22:00",
        "is_operational": true
      }
    ],
    "total": 1,
    "radius_m": 2000
  }
  ```
- **Empty State Behaviour:** Returns `200` with `items: []`, `total: 0` so UI offers `Expand Radius` (`2km -> 5km -> 10km`).
