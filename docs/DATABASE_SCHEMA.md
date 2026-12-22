# JanDrishti — Database Schema & Lifecycle

**Engine:** PostgreSQL 16 + PostGIS 3.4 (Docker Compose). SQLAlchemy 2.0 models, Alembic migrations.  
**No AI/embedding/vector tables, columns, or extensions exist.** Earlier `ai_*` fields and any embedding concepts are removed.

---

## 1. Entity Relationship Overview

```text
users (1) ──< refresh_tokens
  │  ├──< reports (reporter_id)
  │  ├──< report_supports
  │  ├──< report_media (uploader_id)
  │  ├──< report_status_events (actor_id)
  │  ├──< report_assignments (assigned_by)
  │  ├──< report_verifications (reporter_id)
  │  └──< idempotency_keys

reports (1) ──< report_media
  │  ├──< report_status_events
  │  ├──< report_supports
  │  ├──< report_assignments
  │  └──< report_verifications

public_toilets (standalone catalog)
otp_challenges (standalone, phone-scoped, short-lived)
```

`reports.location` and `public_toilets.location` are `geography(Point, 4326)` generated from `latitude`/`longitude` by trigger and indexed with GIST. Lat/lng columns are the write source of truth for inserts/updates and keep SQLite test mode simple.

---

## 2. Tables

### 2.1 `users`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `uuid` | PK | |
| `phone` | `varchar(16)` | UNIQUE NOT NULL | E.164 (`+91XXXXXXXXXX`) |
| `display_name` | `varchar(80)` | NULL | Optional |
| `email` | `varchar(255)` | NULL | Optional, validated |
| `preferred_language` | `varchar(8)` | NOT NULL DEFAULT `'en'` | One of 10 supported codes |
| `home_ward` | `varchar(64)` | NULL | Optional |
| `role` | `varchar(16)` | NOT NULL DEFAULT `'citizen'` | `citizen` \| `operator` \| `admin` |
| `created_at` / `updated_at` | `timestamptz` | NOT NULL DEFAULT now() | |

Index: unique `phone`; index `role`.

### 2.2 `otp_challenges`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `uuid` | PK | |
| `phone` | `varchar(16)` | NOT NULL, INDEX | |
| `code_hash` | `varchar(64)` | NOT NULL | HMAC-SHA256; never plaintext |
| `attempts` | `smallint` | NOT NULL DEFAULT 0 | Locked at 5 |
| `expires_at` | `timestamptz` | NOT NULL | now + 5 min |
| `consumed_at` | `timestamptz` | NULL | Set on successful verify |
| `created_at` | `timestamptz` | NOT NULL DEFAULT now() | Used for rate limiting |

### 2.3 `refresh_tokens`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `uuid` | PK | |
| `user_id` | `uuid` | FK users(id) ON DELETE CASCADE NOT NULL, INDEX | |
| `family_id` | `uuid` | NOT NULL, INDEX | Rotation family |
| `token_hash` | `varchar(64)` | UNIQUE NOT NULL | SHA-256 of opaque token |
| `expires_at` | `timestamptz` | NOT NULL | |
| `revoked_at` | `timestamptz` | NULL | Rotation/logout/reuse |
| `created_at` | `timestamptz` | NOT NULL DEFAULT now() | |

### 2.4 `reports`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `uuid` | PK | |
| `tracking_code` | `varchar(16)` | UNIQUE NOT NULL | `JD-XXXXXX` |
| `reporter_id` | `uuid` | FK users(id) NOT NULL, INDEX | |
| `category` | `varchar(32)` | NOT NULL, INDEX | 6-value controlled enum |
| `title` | `varchar(120)` | NOT NULL | Citizen-authored, 5–120 chars |
| `description` | `text` | NOT NULL | Citizen-authored, 10–1000 chars |
| `landmark` | `varchar(160)` | NULL | Citizen-editable |
| `address_text` | `varchar(255)` | NOT NULL | Editable |
| `ward` | `varchar(64)` | NULL, INDEX | Derived or supplied |
| `latitude` | `double precision` | NOT NULL | CHECK -90..90 |
| `longitude` | `double precision` | NOT NULL | CHECK -180..180 |
| `location` | `geography(Point,4326)` | NULL (trigger-filled) | GIST indexed |
| `status` | `varchar(24)` | NOT NULL DEFAULT `'submitted'`, INDEX | 8-value lifecycle enum |
| `assigned_team` | `varchar(80)` | NULL | Denormalised latest team |
| `resolution_note` | `varchar(500)` | NULL | Operator note on resolution |
| `support_count` | `integer` | NOT NULL DEFAULT 0, CHECK >= 0 | Maintained transactionally |
| `resolved_at` | `timestamptz` | NULL | Set when operator resolves |
| `verified_at` | `timestamptz` | NULL | Set when reporter accepts |
| `created_at` | `timestamptz` | NOT NULL DEFAULT now(), INDEX | |
| `updated_at` | `timestamptz` | NOT NULL DEFAULT now() | |

Indexes: `(status, category)`, `(latitude, longitude)` bbox, GIST `location`, `(reporter_id, created_at DESC)`.

### 2.5 `report_media`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `uuid` | PK | |
| `report_id` | `uuid` | FK reports(id) ON DELETE CASCADE, NULL, INDEX | NULL until attached |
| `uploader_id` | `uuid` | FK users(id) NOT NULL | |
| `kind` | `varchar(16)` | NOT NULL DEFAULT `'issue'` | `issue` \| `resolution` |
| `storage_key` | `varchar(255)` | NOT NULL, indexed | Object key / relative path |
| `mime_type` | `varchar(40)` | NOT NULL | After re-encode: `image/jpeg` or `image/png` |
| `size_bytes` | `integer` | NOT NULL, CHECK 0 < size_bytes <= 5242880 | |
| `width` / `height` | `integer` | NOT NULL, CHECK > 0 | |
| `sha256` | `varchar(64)` | NULL | Integrity/debug only, never used for AI |
| `created_at` | `timestamptz` | NOT NULL DEFAULT now() | |

### 2.6 `report_status_events`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `uuid` | PK | |
| `report_id` | `uuid` | FK reports(id) ON DELETE CASCADE NOT NULL, INDEX | |
| `from_status` | `varchar(24)` | NULL | NULL on creation |
| `to_status` | `varchar(24)` | NOT NULL | Equals `from_status` for progress notes |
| `actor_id` | `uuid` | FK users(id) NULL | |
| `actor_role` | `varchar(16)` | NOT NULL | `citizen` \| `operator` \| `system` |
| `note` | `varchar(1000)` | NULL | Plain-language update/reason |
| `created_at` | `timestamptz` | NOT NULL DEFAULT now() | |

Index: `(report_id, created_at)`.

### 2.7 `report_supports`
| Column | Type | Constraints |
|---|---|---|
| `report_id` | `uuid` | FK reports(id) ON DELETE CASCADE, PK part |
| `user_id` | `uuid` | FK users(id) ON DELETE CASCADE, PK part |
| `created_at` | `timestamptz` | NOT NULL DEFAULT now() |

Composite PK `(report_id, user_id)` prevents duplicate support.

### 2.8 `report_assignments`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `uuid` | PK | |
| `report_id` | `uuid` | FK reports(id) ON DELETE CASCADE NOT NULL, INDEX | |
| `team_name` | `varchar(80)` | NOT NULL | e.g. `Ward 80 Sanitation Team` |
| `assigned_by` | `uuid` | FK users(id) NOT NULL | Operator |
| `note` | `varchar(500)` | NULL | |
| `is_active` | `boolean` | NOT NULL DEFAULT true | Previous rows set false on reassignment |
| `created_at` | `timestamptz` | NOT NULL DEFAULT now() | |

### 2.9 `report_verifications`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `uuid` | PK | |
| `report_id` | `uuid` | FK reports(id) ON DELETE CASCADE NOT NULL, INDEX | |
| `reporter_id` | `uuid` | FK users(id) NOT NULL | Acting citizen |
| `decision` | `varchar(16)` | NOT NULL | `accepted` \| `reopened` |
| `note` | `varchar(500)` | NULL | Required for reopen |
| `created_at` | `timestamptz` | NOT NULL DEFAULT now() | Latest row shown in detail |

### 2.10 `public_toilets`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `uuid` | PK | |
| `name` | `varchar(160)` | NOT NULL | |
| `address` | `varchar(255)` | NOT NULL | |
| `ward` | `varchar(64)` | NULL | |
| `latitude` | `double precision` | NOT NULL | |
| `longitude` | `double precision` | NOT NULL | |
| `location` | `geography(Point,4326)` | NULL (trigger-filled) | GIST indexed |
| `category` | `varchar(24)` | NOT NULL DEFAULT `'public'` | `public` \| `community` \| `pink` \| `accessible` |
| `is_operational` | `boolean` | NOT NULL DEFAULT true | |
| `is_free` | `boolean` | NOT NULL DEFAULT true | |
| `is_accessible` | `boolean` | NOT NULL DEFAULT false | Wheelchair access |
| `has_women_section` | `boolean` | NOT NULL DEFAULT false | |
| `open_hours` | `varchar(64)` | NOT NULL | Display string |
| `amenities` | `jsonb` | NOT NULL DEFAULT `'[]'::jsonb` | Array of short labels |
| `image_url` | `varchar(255)` | NULL | Static seed path or stored asset URL |
| `created_at` / `updated_at` | `timestamptz` | NOT NULL DEFAULT now() | |

### 2.11 `idempotency_keys`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| `user_id` | `uuid` | FK users(id) ON DELETE CASCADE, PK part | |
| `key` | `varchar(64)` | PK part | Client `Idempotency-Key` |
| `request_hash` | `varchar(64)` | NOT NULL | SHA-256 canonical payload |
| `response_status` | `smallint` | NOT NULL | e.g. 201 |
| `response_body` | `jsonb` | NOT NULL | Replayed body |
| `created_at` | `timestamptz` | NOT NULL DEFAULT now() | Prune > 7 days |

---

## 3. PostGIS Objects (Alembic migration)

```sql
CREATE EXTENSION IF NOT EXISTS postgis;

ALTER TABLE reports ADD COLUMN location geography(Point, 4326);
ALTER TABLE public_toilets ADD COLUMN location geography(Point, 4326);

CREATE OR REPLACE FUNCTION jandrishti_sync_location() RETURNS trigger AS $$
BEGIN
  NEW.location := ST_SetSRID(ST_MakePoint(NEW.longitude, NEW.latitude), 4326)::geography;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER reports_sync_location BEFORE INSERT OR UPDATE OF latitude, longitude
  ON reports FOR EACH ROW EXECUTE FUNCTION jandrishti_sync_location();
CREATE TRIGGER toilets_sync_location BEFORE INSERT OR UPDATE OF latitude, longitude
  ON public_toilets FOR EACH ROW EXECUTE FUNCTION jandrishti_sync_location();

CREATE INDEX ix_reports_location_gist ON reports USING GIST (location);
CREATE INDEX ix_public_toilets_location_gist ON public_toilets USING GIST (location);
```

Radius queries use `ST_DWithin(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :radius_m)` and `ST_Distance(location, ...)` for ordering. On SQLite (tests/quick local only) the repository uses a haversine fallback; the schema does not create PostGIS objects.

---

## 4. Report Lifecycle

```text
                         (operator)              (operator)
 submitted ──> in_review ──> assigned ──> in_progress ──(resolve + photo)──> resolved
    │              │             │              │                               │
    ├──> rejected  ├──> rejected ├──> rejected  │                    (reporter accepts)    (reporter reopens +note)
    │              │             │              │                               v                 v
    |              |             └──> in_review │                            verified          reopened
    └──────────────┴─────────────┴──────────────────────────────────────────────────────────> in_review / assigned
```

Allowed operator transitions (`PATCH /operator/reports/{id}/status`):
| From | To | Conditions |
|---|---|---|
| `submitted`, `reopened` | `in_review` | optional note |
| `submitted`, `in_review`, `reopened`, `assigned` | `assigned` | `team` required (2–80 chars) |
| `assigned` | `in_progress` | optional note |
| `submitted`, `in_review`, `assigned` | `rejected` | `note` required (2–500 chars) |

Resolution: `in_progress` → `resolved` only via `/resolve`, requiring an unattached `resolution` media uploaded by the operator.  
Citizen verification (reporter only): `resolved` → `verified` (accept) or `reopened` (reopen, note 2–500 chars required).  
`verified` and `rejected` are terminal.  
Progress notes append `report_status_events` with `from_status = to_status`; they do not change status.  
No automated/AI process can trigger transitions.

---

## 5. Null-safety & Integrity Rules
- Lists default to arrays, never null: `amenities` default `[]`, report timeline/photos always arrays, `/reports/mine` returns `[]` for zero-report users.
- Optional timestamps serialise as JSON `null`; clients guard parsing.
- Media uploads validate decode/dimensions server-side and strip metadata by re-encoding.
- Unattached media older than 24 h may be pruned by a future cleanup job (not part of MVP).
- SQLite test mode: SQLAlchemy models use portable types (`Uuid`, JSON variant, timestamps); PostGIS `location` columns/triggers are Postgres-only migration objects.
