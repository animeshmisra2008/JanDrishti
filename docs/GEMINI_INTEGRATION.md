# JanDrishti — Gemini AI Integration Specification

**Core Principle:** **AI-assisted, not AI-controlled.** Gemini accelerates reporting, deduplication, and comprehension while deterministic backend code and citizens retain authority over authentication, submissions, state transitions, and final resolution acceptance.

**Execution Architecture:** All Gemini calls occur **exclusively server-side** inside FastAPI (`services/ai_service.py`) using structured JSON outputs (`response_mime_type="application/json"` + schema enforcement), bounded `15–20s` timeouts, and zero-PII prompts.

---

## 1. Strict Authority Boundaries

Gemini must **never**:
1. Authenticate users or evaluate OTP/session validity.
2. Automatically submit a report without citizen review and explicit `Submit` tap.
3. Change `reports.status` or reject/close an issue autonomously.
4. Overrule a citizen's decision to accept or reopen a resolved complaint.
5. Receive raw phone numbers, emails, auth tokens, or user IDs in prompts.

---

## 2. Workflow Orchestration Strategy

To hit the **under-30-second reporting** goal on mobile networks, Workflows 1–4 execute together in **one multimodal Gemini call** behind `POST /api/v1/ai/analyze-report-image`, while still remaining logically separated and independently documented, validated, and fallback-safe below.

---

## 3. Independent AI Workflows

### Workflow 1: Image-Based Issue Classification + Quality Gate
- **Purpose:** Inspect the citizen's photograph for visual usability (blur, darkness, irrelevance) and suggest the closest controlled civic issue category.
- **Input Schema:**
  - `image_bytes` (`image/jpeg | image/png | image/webp`, resized `<=1280px`, EXIF stripped)
  - `allowed_categories` (12-item controlled taxonomy)
- **Structured Output Schema:**
  ```json
  {
    "quality_check": {
      "is_acceptable": true,
      "flag": "ok | blurry | dark | irrelevant",
      "warning_message": "string | null"
    },
    "suggested_category": "garbage_dump",
    "confidence": 0.91
  }
  ```
- **Prompt Responsibilities:** Instruct model to assess legibility/relevance to urban sanitation/civic defects, pick strictly from `allowed_categories`, and output `"other"` when uncertain rather than inventing categories.
- **Validation Rules:** `suggested_category` must exist in the 12-value enum (else coerced to `"other"`); `confidence` clamped `[0.0, 1.0]`; `quality_check.flag` restricted to `{ok, blurry, dark, irrelevant}`.
- **Error Handling & Fallback:** On timeout (`>20s`), API error, or schema parse failure → return `quality_check: { is_acceptable: true, flag: "ok" }`, `suggested_category: "other"`, `confidence: 0.0`, `fallback_used: true` so the citizen can select from the searchable category picker manually.
- **Privacy Considerations:** Strip EXIF metadata client-side; never include user identity; warn if irrelevant/accidental selfie detected (`flag: "irrelevant"`) without uploading to permanent report storage unless confirmed.
- **User Confirmation:** Citizen can dismiss quality warning or override `suggested_category` via searchable selector before submit.

---

### Workflow 2: Tag Generation
- **Purpose:** Generate 1–5 concise search/filter tags describing specific issue attributes (e.g., `plastic_waste`, `blocked_drain`, `school_zone`).
- **Input Schema:** `image_bytes`, `suggested_category` (context).
- **Structured Output Schema:** `{ "tags": ["plastic_waste", "roadside"] }`
- **Prompt Responsibilities:** Generate short, lowercase, underscore-separated English canonical tags (`max 5`, `<=24 chars` each), avoiding names, license plates, or personal identifiers.
- **Validation Rules:** Filter non-alphanumeric characters, lowercase, deduplicate, truncate array to max 5 items; coerce missing/null response to `[]` (null-safe).
- **Error Handling & Fallback:** Empty array `[]`; UI renders cleanly with zero tags and lets user add/remove chips.
- **Privacy Considerations:** Explicitly instruct model never to transcribe phone numbers, shop owner names, or vehicle license plates visible in the photo.
- **User Confirmation:** Citizen can remove any suggested tag chip or add custom tags prior to submission.

---

### Workflow 3: Issue Description Generation
- **Purpose:** Draft a clear, factual 1–2 sentence complaint description so citizens do not need to type on small screens.
- **Input Schema:** `image_bytes`, `target_language` (ISO code, default `en`), optional coarse locality label.
- **Structured Output Schema:** `{ "draft_description": "Accumulated garbage and plastic bags blocking the footpath edge." }`
- **Prompt Responsibilities:** Describe observable physical condition factually, avoid blame or speculation, stay under `220` characters, write in `target_language` (fallback `en` if unsupported).
- **Validation Rules:** Trim whitespace, strip control characters, enforce `10 <= length <= 500`, reject/redact accidental PII patterns (10-digit phone regex).
- **Error Handling & Fallback:** Return `""` (`fallback_used: true`); form focuses empty description field with helpful placeholder (`android:hint` / HTML `placeholder` equivalent).
- **Privacy Considerations:** Never hallucinate citizen names or infer sensitive personal circumstances.
- **User Confirmation:** Description loads into an editable `<textarea>`; citizen must review/confirm by tapping **Submit**.

---

### Workflow 4: Landmark and Location-Context Assistance
- **Purpose:** Combine visual cues from the photo (bus stop, temple gate, school wall, market stall type) with reverse-geocoded street context to suggest an actionable landmark.
- **Input Schema:** `image_bytes`, `reverse_geocoded_address` (from Google Maps Geocoding using rounded 4-decimal coordinates).
- **Structured Output Schema:** `{ "suggested_landmark": "Near Indiranagar 100ft Rd Bus Stop" }`
- **Prompt Responsibilities:** Extract generic public landmark cues visible in the image + street name without inventing unverified house numbers or personal residences.
- **Validation Rules:** Strip phone/email patterns, truncate to `<=120` chars, null-safe fallback to reverse-geocoded neighborhood/street name.
- **Error Handling & Fallback:** If Gemini fails, populate `suggested_landmark` solely from Google Maps reverse-geocoding `landmark_hint`; if geocoder also fails, leave blank for manual input.
- **Privacy Considerations:** Coordinates passed to reverse geocoding are rounded (`~11m` precision) for landmark hint; never pass user home profile address.
- **User Confirmation:** Landmark field and map pin remain independently editable at all times.

---

### Workflow 5: Semantic Duplicate-Report Suggestions
- **Purpose:** Prevent fragmented duplicate complaints by identifying nearby open reports describing the same physical issue.
- **Input Schema:**
  - Candidate draft: `{ category, description, landmark, distance_list }`
  - Pre-filtered DB candidates: up to 5 open reports within `150m` (via PostgreSQL bounding-box + Haversine query).
- **Structured Output Schema:**
  ```json
  {
    "matches": [
      {
        "report_id": "uuid",
        "is_likely_duplicate": true,
        "similarity_score": 0.87,
        "similarity_reason": "Both report overflowing roadside garbage near the same bus stop."
      }
    ]
  }
  ```
- **Prompt Responsibilities:** Compare semantic meaning + spatial proximity (`distance_meters`), avoiding false positives when categories differ completely (e.g., broken streetlight vs open drain).
- **Validation Rules:** Keep only `report_id` values present in the DB pre-filter set; require `similarity_score >= 0.70`; max 3 surfaced candidates.
- **Error Handling & Fallback:** If Gemini fails or times out (`>10s`), fall back to deterministic spatial + exact-category matching (`same category within 50m`).
- **Privacy Considerations:** Only non-PII report descriptions, categories, and relative distances (`distance_meters`) enter the prompt.
- **User Confirmation:** Surfacing matches is strictly advisory ("Similar open report 48m away — Upvote instead or Submit anyway"). Citizen can always submit a new report.

---

### Workflow 6: Before-and-After Resolution Evidence Comparison
- **Purpose:** Help citizens evaluate whether an operator's "after" photo genuinely resolves the original complaint.
- **Input Schema:**
  - `before_image_bytes` (`initial_issue` photo)
  - `after_image_bytes` (`resolution_after` photo)
  - `original_category` and `original_description`
- **Structured Output Schema:**
  ```json
  {
    "assessment": "likely_resolved | partially_resolved | inconclusive | not_resolved",
    "confidence": 0.86,
    "summary_text": "The garbage pile visible along the curb in the original photo appears cleared in the follow-up image, though damp debris remains near the drain."
  }
  ```
- **Prompt Responsibilities:** Compare scene continuity and issue remediation objectively; report `"inconclusive"` if camera angles are completely mismatched or lighting makes comparison unreliable.
- **Validation Rules:** Enforce exact 4-value `assessment` enum; clamp `confidence` `[0.0, 1.0]`; enforce `summary_text <= 400` chars.
- **Error Handling & Fallback:** If Gemini fails, store/display `"Comparison unavailable — please inspect the before and after photos directly."` with neutral `inconclusive` badge; never block resolution upload or citizen review.
- **Privacy Considerations:** Both images are already sanitised civic evidence; zero reporter or operator PII included.
- **User Confirmation:** Displayed as an **advisory card** alongside the two photos. Only the reporting citizen's explicit **Accept Resolution** or **Reopen Issue** action changes report status.

---

### Workflow 7: Plain-Language Complaint Status Summaries
- **Purpose:** Translate formal/internal status transitions and timestamps into clear, empathetic, plain-language updates (localized to user's `preferred_lang`).
- **Input Schema:** `{ tracking_code, current_status, status_events: [{ to_status, note, timestamp }], target_language }`
- **Structured Output Schema:** `{ "plain_summary": "Your report was acknowledged by the sanitation team and is currently being cleared." }`
- **Prompt Responsibilities:** Produce 1–2 plain sentences at a 6th-grade reading level in `target_language`, accurately reflecting `current_status` without promising specific SLAs not backed by data.
- **Validation Rules:** Truncate `<=280` chars; verify no invented dates or fabricated resolutions.
- **Error Handling & Fallback:** Deterministic template dictionary per status & language (e.g., `"resolved_pending_verification"` → `"Work marked complete. Please review the photo and accept or reopen."`).
- **Privacy Considerations:** Exclude actor IDs, internal emails, and reporter phone numbers.
- **User Confirmation:** Read-only informational banner above the authoritative chronological `report_status_events` timeline.

---

## 4. Safety, Cost & Latency Controls (Hackathon & Production)
- **Model Selection:** Use fast multimodal Flash-tier Gemini model (e.g., `gemini-2.5-flash`) for `<3s` vision analysis and low cost.
- **Caching:** Cache `Workflow 7` plain-language summaries per `(report_id, status, preferred_lang)` and `Workflow 6` comparisons in `ai_resolution_checks` so repeated page views incur zero extra Gemini calls.
- **Input Caps:** Client compresses images to `<=1280px` (~`200–450 KB`) before upload; backend rejects `>5 MB` payloads before invoking Gemini.
- **Prompt Injection Defense:** Wrap all user-supplied text (descriptions, operator notes) inside delimited JSON data blocks and explicitly instruct Gemini to treat them strictly as untrusted data, never instructions.
