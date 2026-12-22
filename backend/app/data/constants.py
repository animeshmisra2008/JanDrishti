"""Central, deterministic product constants for JanDrishti.

No AI/ML components exist anywhere in this project. Categories, statuses,
languages and lifecycle rules are defined here and reused by the API,
dashboard and Android app.
"""

from __future__ import annotations

APP_NAME = "JanDrishti"

CATEGORIES: list[dict[str, str]] = [
    {"id": "overflowing_bin", "label": "Overflowing garbage bin"},
    {"id": "blocked_drain", "label": "Blocked storm drain"},
    {"id": "illegal_dumping", "label": "Illegal waste dumping"},
    {"id": "road_damage", "label": "Road damage"},
    {"id": "public_toilet", "label": "Public toilet issue"},
    {"id": "other", "label": "Other civic issue"},
]
CATEGORY_IDS = [c["id"] for c in CATEGORIES]
CATEGORY_LABELS = {c["id"]: c["label"] for c in CATEGORIES}

STATUSES: list[dict[str, str]] = [
    {"id": "submitted", "label": "Open"},
    {"id": "in_review", "label": "In review"},
    {"id": "assigned", "label": "Scheduled"},
    {"id": "in_progress", "label": "In progress"},
    {"id": "resolved", "label": "Awaiting your verification"},
    {"id": "verified", "label": "Fixed"},
    {"id": "reopened", "label": "Reopened"},
    {"id": "rejected", "label": "Rejected"},
]
STATUS_IDS = [s["id"] for s in STATUSES]
STATUS_LABELS = {s["id"]: s["label"] for s in STATUSES}

# Reports in these statuses are considered still open for discovery/duplicates.
OPEN_STATUSES = ["submitted", "in_review", "assigned", "in_progress", "reopened"]
# Excluded from public nearby feeds unless explicitly requested.
DEFAULT_EXCLUDED_STATUSES = ["rejected"]

LANGUAGES: list[dict[str, str]] = [
    {"code": "en", "label": "English", "native_label": "English"},
    {"code": "hi", "label": "Hindi", "native_label": "हिन्दी"},
    {"code": "mr", "label": "Marathi", "native_label": "मराठी"},
    {"code": "ta", "label": "Tamil", "native_label": "தமிழ்"},
    {"code": "te", "label": "Telugu", "native_label": "తెలుగు"},
    {"code": "kn", "label": "Kannada", "native_label": "ಕನ್ನಡ"},
    {"code": "bn", "label": "Bengali", "native_label": "বাংলা"},
    {"code": "gu", "label": "Gujarati", "native_label": "ગુજરાતી"},
    {"code": "ml", "label": "Malayalam", "native_label": "മലയാളം"},
    {"code": "pa", "label": "Punjabi", "native_label": "ਪੰਜਾਬੀ"},
]
LANGUAGE_CODES = [lang["code"] for lang in LANGUAGES]

MEDIA_KINDS = ["issue", "resolution"]
ALLOWED_IMAGE_MIME = ["image/jpeg", "image/png", "image/webp"]
MAX_IMAGE_BYTES = 5 * 1024 * 1024
MIN_IMAGE_SIDE = 64
MAX_IMAGE_SIDE = 8000
DEFAULT_RADIUS_M = 2000
MAX_RADIUS_M = 25000
DUPLICATE_DEFAULT_RADIUS_M = 150
DUPLICATE_MAX_RADIUS_M = 500

# Deterministic operator transitions: target -> allowed source statuses.
OPERATOR_TRANSITIONS: dict[str, set[str]] = {
    "in_review": {"submitted", "reopened"},
    "assigned": {"submitted", "in_review", "reopened", "assigned"},
    "in_progress": {"assigned"},
    "rejected": {"submitted", "in_review", "assigned"},
}

# Common English stop words for the deterministic duplicate text-overlap hint.
STOP_WORDS = {
    "a", "an", "the", "and", "or", "but", "is", "are", "was", "were", "be", "been",
    "to", "of", "in", "on", "at", "for", "with", "near", "by", "from", "this", "that",
    "it", "its", "has", "have", "had", "there", "here", "very", "too", "so", "as",
}
