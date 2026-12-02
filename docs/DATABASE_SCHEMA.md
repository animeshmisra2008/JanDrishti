# JanDrishti — Database Schema & Lifecycle

**Database Engine:** PostgreSQL 16 (standard SQL; compatible with Cloud SQL, Neon, Supabase, or local Docker Postgres without requiring PostGIS extensions).

---

## 1. Core Entities & Relationships

```text
users (1) ──────< (N) refresh_tokens
  │
  ├──────< (N) reports (as reporter_id)
  ├──────< (N) report_votes
  └──────< (N) report_status_events (as actor_id)

reports (1) ────< (N) report_media
  │
  ├──────< (N) report_votes
  ├──────< (N) report_status_events
  └──────< (N) ai_resolution_checks

public_toilets (standalone civic utility catalog)
idempotency_keys (per-user write deduplication)
otp_challenges (short-lived hashed OTP verification state)
```

---

## 2. Table Definitions

### 2.1 `users`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `UUID` | `PK, DEFAULT gen_random_uuid()` | |
| `phone_e164` | `VARCHAR(16)` | `UNIQUE, NOT NULL` | e.g., `+919876543210` |
| `display_name` | `VARCHAR(80)` | `NULL` | Optional; non-blocking profile |
| `email` | `VARCHAR(255)` | `NULL` | Optional; dismissible prompt only |
| `preferred_lang` | `VARCHAR(8)` | `NOT NULL, DEFAULT 'en'` | ISO code (`en`, `hi`, `mr`, `ta`, `te`, `kn`, `bn`, `gu`, `ml`, `pa`) |
| `role` | `VARCHAR(24)` | `NOT NULL, DEFAULT 'citizen'` | `'citizen' \| 'operator' \| 'admin'` |
| `avatar_key` | `VARCHAR(32)` | `NOT NULL, DEFAULT 'default_1'` | Safe bundled default avatar key (never null) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |

### 2.2 `otp_challenges`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `UUID` | `PK` | |
| `phone_e164` | `VARCHAR(16)` | `NOT NULL, INDEX` | |
| `otp_hash` | `VARCHAR(128)` | `NOT NULL` | HMAC-SHA256 of OTP + salt; never plaintext |
| `attempt_count` | `SMALLINT` | `NOT NULL, DEFAULT 0` | Locked after 5 failed attempts |
| `expires_at` | `TIMESTAMPTZ` | `NOT NULL` | 5 minutes TTL |
| `consumed_at` | `TIMESTAMPTZ` | `NULL` | Set once verified |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |

### 2.3 `refresh_tokens`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `UUID` | `PK` | |
| `user_id` | `UUID` | `FK -> users(id) ON DELETE CASCADE, NOT NULL` | |
| `family_id` | `UUID` | `NOT NULL, INDEX` | Enables reuse detection & family revocation |
| `token_hash` | `VARCHAR(128)` | `UNIQUE, NOT NULL` | SHA-256 hash of opaque token |
| `expires_at` | `TIMESTAMPTZ` | `NOT NULL` | e.g., 14 days |
| `revoked_at` | `TIMESTAMPTZ` | `NULL` | Set on rotation or logout |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |

### 2.4 `reports`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `UUID` | `PK` | |
| `tracking_code` | `VARCHAR(16)` | `UNIQUE, NOT NULL` | Human-readable e.g. `JD-2026-00412` |
| `reporter_id` | `UUID` | `FK -> users(id), NOT NULL, INDEX` | |
| `category` | `VARCHAR(40)` | `NOT NULL, INDEX` | Controlled enum (12 values) |
| `tags` | `JSONB` | `NOT NULL, DEFAULT '[]'::jsonb` | Array of up to 5 normalised lowercase strings |
| `description` | `TEXT` | `NOT NULL` | 10–1000 chars, citizen-confirmed |
| `landmark` | `VARCHAR(160)` | `NULL` | Editable landmark hint |
| `address_text` | `VARCHAR(255)` | `NOT NULL` | Editable reverse-geocoded/manual address |
| `latitude` | `DOUBLE PRECISION` | `NOT NULL` | Range `[-90, 90]` |
| `longitude` | `DOUBLE PRECISION` | `NOT NULL` | Range `[-180, 180]` |
| `location_precision` | `VARCHAR(16)` | `NOT NULL, DEFAULT 'precise'` | `'precise' \| 'approximate' \| 'manual'` |
| `status` | `VARCHAR(36)` | `NOT NULL, DEFAULT 'submitted', INDEX` | Controlled lifecycle enum |
| `ai_assisted` | `BOOLEAN` | `NOT NULL, DEFAULT false` | Transparency flag |
| `ai_suggested_category` | `VARCHAR(40)` | `NULL` | Stored for model quality audit |
| `vote_count` | `INTEGER` | `NOT NULL, DEFAULT 1` | Denormalised counter (`>= 0`) |
| `duplicate_of_id` | `UUID` | `FK -> reports(id), NULL` | Optional link if citizen chose to merge/reference |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now(), INDEX` | |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |
| `resolved_at` | `TIMESTAMPTZ` | `NULL` | Timestamp when operator uploaded resolution |
| `closed_at` | `TIMESTAMPTZ` | `NULL` | Timestamp when citizen verified closure |

**Spatial Index:** Composite B-tree index `(latitude, longitude, status, created_at DESC)` supports fast bounding-box pre-filtering before exact Haversine distance calculation in SQL.

### 2.5 `report_media`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `UUID` | `PK` | |
| `report_id` | `UUID` | `FK -> reports(id) ON DELETE CASCADE, NULL` | `NULL` briefly during pre-submit staged upload; linked atomically on submit |
| `uploader_id` | `UUID` | `FK -> users(id), NOT NULL` | |
| `purpose` | `VARCHAR(24)` | `NOT NULL` | `'initial_issue' \| 'citizen_followup' \| 'resolution_after'` |
| `storage_key` | `VARCHAR(255)` | `UNIQUE, NOT NULL` | GCS object key or local dev path |
| `mime_type` | `VARCHAR(40)` | `NOT NULL` | `'image/jpeg' \| 'image/png' \| 'image/webp'` |
| `size_bytes` | `INTEGER` | `NOT NULL, CHECK (size_bytes > 0 AND size_bytes <= 5242880)` | Max 5 MB |
| `width` | `INTEGER` | `NULL` | |
| `height` | `INTEGER` | `NULL` | |
| `quality_flag` | `VARCHAR(24)` | `NOT NULL, DEFAULT 'ok'` | `'ok' \| 'blurry' \| 'dark' \| 'irrelevant'` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |

### 2.6 `report_status_events`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `UUID` | `PK` | |
| `report_id` | `UUID` | `FK -> reports(id) ON DELETE CASCADE, NOT NULL, INDEX` | |
| `from_status` | `VARCHAR(36)` | `NULL` | `NULL` on initial creation |
| `to_status` | `VARCHAR(36)` | `NOT NULL` | |
| `actor_id` | `UUID` | `FK -> users(id), NOT NULL` | |
| `actor_role` | `VARCHAR(24)` | `NOT NULL` | `'citizen' \| 'operator' \| 'admin'` |
| `note` | `TEXT` | `NULL` | Plain-language explanation / reopen reason |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |

### 2.7 `report_votes`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `report_id` | `UUID` | `FK -> reports(id) ON DELETE CASCADE, PK` | Composite PK `(report_id, user_id)` |
| `user_id` | `UUID` | `FK -> users(id) ON DELETE CASCADE, PK` | Prevents duplicate upvotes |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |

### 2.8 `ai_resolution_checks`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `UUID` | `PK` | |
| `report_id` | `UUID` | `FK -> reports(id) ON DELETE CASCADE, NOT NULL, INDEX` | |
| `before_media_id` | `UUID` | `FK -> report_media(id), NOT NULL` | |
| `after_media_id` | `UUID` | `FK -> report_media(id), NOT NULL` | |
| `assessment` | `VARCHAR(32)` | `NOT NULL` | `'likely_resolved' \| 'partially_resolved' \| 'inconclusive' \| 'not_resolved'` |
| `confidence` | `REAL` | `NOT NULL, CHECK (confidence >= 0 AND confidence <= 1)` | |
| `summary_text` | `TEXT` | `NOT NULL` | Neutral advisory comparison for citizen |
| `model_name` | `VARCHAR(64)` | `NOT NULL` | Auditability |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |

### 2.9 `public_toilets`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `UUID` | `PK` | |
| `name` | `VARCHAR(160)` | `NOT NULL` | |
| `address` | `VARCHAR(255)` | `NOT NULL` | |
| `latitude` | `DOUBLE PRECISION` | `NOT NULL` | |
| `longitude` | `DOUBLE PRECISION` | `NOT NULL` | |
| `category` | `VARCHAR(32)` | `NOT NULL, DEFAULT 'public'` | `'public' \| 'community' \| 'pink_toilet' \| 'accessible'` |
| `is_accessible` | `BOOLEAN` | `NOT NULL, DEFAULT false` | Wheelchair-friendly flag |
| `is_free` | `BOOLEAN` | `NOT NULL, DEFAULT true` | |
| `open_hours` | `VARCHAR(64)` | `NOT NULL, DEFAULT '06:00 - 22:00'` | |
| `is_operational` | `BOOLEAN` | `NOT NULL, DEFAULT true` | |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | |

### 2.10 `idempotency_keys`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `user_id` | `UUID` | `PK` | Composite PK `(user_id, idempotency_key)` |
| `idempotency_key` | `VARCHAR(64)` | `PK` | Client UUID v4 |
| `request_hash` | `VARCHAR(64)` | `NOT NULL` | Detects mismatched payload reuse (`409 Conflict`) |
| `response_status` | `SMALLINT` | `NOT NULL` | e.g., `201` |
| `response_body` | `JSONB` | `NOT NULL` | Replayed identically on retry |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL, DEFAULT now()` | Prune after 7 days |

---

## 3. Report Lifecycle & Allowed Status Transitions

All transitions are enforced deterministically by backend business logic inside a database transaction (`SELECT ... FOR UPDATE` on `reports`). AI never triggers any transition.

```text
  [submitted] ──(operator)──> [acknowledged] ──(operator)──> [in_progress]
       │                             │                              │
       │(operator: invalid/spam)     │(operator: invalid/spam)      │(operator + after_media_id)
       v                             v                              v
   [rejected]                    [rejected]        [resolved_pending_verification]
                                                        │                 │
                                 (reporter: accept) ────┘                 └──── (reporter: reopen + reason)
                                        v                                               v
                                [verified_closed]                                  [reopened]
                                                                                        │
                                                                    (operator) ─────────┘
                                                                        └──────> [in_progress]
```

### Transition Rules
1. `submitted` → `acknowledged` | `rejected` (operator/admin only; `rejected` requires non-empty `note`).
2. `acknowledged` → `in_progress` | `rejected` (operator/admin only).
3. `in_progress` | `reopened` → `resolved_pending_verification` (operator/admin only; **requires** at least one `resolution_after` `report_media` record).
4. `resolved_pending_verification` → `verified_closed` (reporting citizen only; explicit action).
5. `resolved_pending_verification` → `reopened` (reporting citizen only; **requires** non-empty reason `note`).

---

## 4. Null-Safety & Attachment Rules

- `tags` defaults to `[]` (JSON array) and is never `NULL`.
- `avatar_key` defaults to `'default_1'` so UI never renders broken avatars.
- Missing optional timestamps (`resolved_at`, `closed_at`) serialize explicitly as `null` in JSON; frontend formatters guard every date parse.
- Unlinked staged `report_media` older than 24 hours are swept by a cleanup job.
- Every uploaded image undergoes server-side magic-byte verification and client-side EXIF stripping so camera GPS/device serial metadata is never persisted.
