from __future__ import annotations

import uuid
from datetime import datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict, EmailStr, Field, field_validator, model_validator

CategoryId = Literal[
    "overflowing_bin",
    "blocked_drain",
    "illegal_dumping",
    "road_damage",
    "public_toilet",
    "other",
]
ReportStatusId = Literal[
    "submitted",
    "in_review",
    "assigned",
    "in_progress",
    "resolved",
    "verified",
    "reopened",
    "rejected",
]
LanguageCode = Literal["en", "hi", "mr", "ta", "te", "kn", "bn", "gu", "ml", "pa"]
MediaKind = Literal["issue", "resolution"]
OperatorTargetStatus = Literal["in_review", "assigned", "in_progress", "rejected"]


def _strip_or_none(value):
    if isinstance(value, str):
        cleaned = value.strip()
        return cleaned or None
    return value


# ---------------------------------------------------------------- config / health


class CategoryOut(BaseModel):
    id: str
    label: str


class StatusOut(BaseModel):
    id: str
    label: str


class LanguageOut(BaseModel):
    code: str
    label: str
    native_label: str


class ConfigOut(BaseModel):
    app_name: str
    version: str
    categories: list[CategoryOut]
    statuses: list[StatusOut]
    languages: list[LanguageOut]
    default_radius_m: int
    max_radius_m: int
    max_image_bytes: int
    accepted_image_types: list[str]


# ---------------------------------------------------------------- auth / users


class OtpRequestIn(BaseModel):
    phone: str = Field(min_length=1, max_length=24)


class OtpRequestOut(BaseModel):
    challenge_id: uuid.UUID
    expires_in_seconds: int
    resend_after_seconds: int
    dev_otp: str | None = None


class OtpVerifyIn(BaseModel):
    challenge_id: uuid.UUID
    otp: str = Field(min_length=4, max_length=8)


class RefreshIn(BaseModel):
    refresh_token: str = Field(min_length=10, max_length=512)


class LogoutIn(BaseModel):
    refresh_token: str = Field(min_length=10, max_length=512)


class UserOut(BaseModel):
    id: uuid.UUID
    phone_masked: str
    display_name: str | None = None
    email: str | None = None
    preferred_language: str = "en"
    home_ward: str | None = None
    role: str = "citizen"
    reports_count: int = 0
    created_at: datetime


class AuthResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    expires_in: int
    refresh_token: str
    refresh_expires_in: int
    user: UserOut


class UserUpdateIn(BaseModel):
    display_name: str | None = Field(default=None, max_length=80)
    email: EmailStr | None = None
    preferred_language: LanguageCode | None = None
    home_ward: str | None = Field(default=None, max_length=64)

    @field_validator("display_name", "home_ward", mode="before")
    @classmethod
    def _strip_optional(cls, value):
        return _strip_or_none(value)

    @field_validator("email", mode="before")
    @classmethod
    def _blank_email(cls, value):
        if isinstance(value, str) and not value.strip():
            return None
        return value


# ---------------------------------------------------------------- locations / media


class LocationResult(BaseModel):
    label: str
    locality: str
    ward: str
    latitude: float
    longitude: float


class LocationSearchOut(BaseModel):
    results: list[LocationResult]


class ReverseGeocodeOut(BaseModel):
    address_text: str
    locality: str | None = None
    ward: str | None = None
    landmark_hint: str | None = None
    latitude: float
    longitude: float
    fallback_used: bool


class MediaOut(BaseModel):
    id: uuid.UUID
    url: str
    mime_type: str
    size_bytes: int
    width: int
    height: int
    kind: str


# ---------------------------------------------------------------- reports


class ReportCreateIn(BaseModel):
    category: CategoryId
    title: str = Field(min_length=5, max_length=120)
    description: str = Field(min_length=10, max_length=1000)
    landmark: str | None = Field(default=None, max_length=160)
    address_text: str = Field(min_length=1, max_length=255)
    ward: str | None = Field(default=None, max_length=64)
    latitude: float = Field(ge=-90, le=90)
    longitude: float = Field(ge=-180, le=180)
    media_ids: list[uuid.UUID] = Field(default_factory=list, max_length=3)

    @field_validator("title", "description", "landmark", "address_text", "ward", mode="before")
    @classmethod
    def _strip_strings(cls, value):
        return _strip_or_none(value) if isinstance(value, str) else value

    @field_validator("media_ids")
    @classmethod
    def _at_least_one_media(cls, value: list[uuid.UUID]) -> list[uuid.UUID]:
        if len(value) < 1:
            raise ValueError("At least one report photo is required")
        if len(set(value)) != len(value):
            raise ValueError("Duplicate media ids are not allowed")
        return value


class ReportPhotoOut(BaseModel):
    id: uuid.UUID
    url: str
    width: int
    height: int
    kind: str
    created_at: datetime


class TimelineEventOut(BaseModel):
    id: uuid.UUID
    from_status: str | None
    to_status: str
    status_label: str
    actor_role: str
    note: str | None
    created_at: datetime


class VerificationOut(BaseModel):
    decision: str
    note: str | None
    created_at: datetime


class ReportSummaryOut(BaseModel):
    id: uuid.UUID
    tracking_code: str
    title: str
    category: str
    category_label: str
    description: str
    status: str
    status_label: str
    latitude: float
    longitude: float
    address_text: str
    landmark: str | None
    ward: str | None
    assigned_team: str | None
    support_count: int
    has_supported: bool
    primary_image_url: str | None
    distance_meters: float | None
    created_at: datetime
    updated_at: datetime
    resolved_at: datetime | None
    verified_at: datetime | None = None

    model_config = ConfigDict(from_attributes=True)


class ReportDetailOut(ReportSummaryOut):
    photos: list[ReportPhotoOut]
    resolution_photo: ReportPhotoOut | None = None
    resolution_note: str | None = None
    timeline: list[TimelineEventOut]
    verification: VerificationOut | None = None
    is_reporter: bool = False
    can_verify: bool = False


class ReportListOut(BaseModel):
    items: list[ReportSummaryOut]
    total: int


class NearbyReportsOut(ReportListOut):
    radius_m: int


class DuplicateCandidateOut(BaseModel):
    report_id: uuid.UUID
    tracking_code: str
    title: str
    category: str
    category_label: str
    status: str
    status_label: str
    distance_meters: float
    support_count: int
    primary_image_url: str | None
    reason: str
    created_at: datetime


class DuplicatesOut(BaseModel):
    candidates: list[DuplicateCandidateOut]


class SupportOut(BaseModel):
    report_id: uuid.UUID
    supported: bool
    support_count: int


class ReportVerificationIn(BaseModel):
    decision: Literal["accept", "reopen"]
    note: str | None = Field(default=None, max_length=500)

    @field_validator("note", mode="before")
    @classmethod
    def _strip_note(cls, value):
        return _strip_or_none(value)

    @model_validator(mode="after")
    def _require_note_for_reopen(self):
        if self.decision == "reopen" and (self.note is None or len(self.note) < 2):
            raise ValueError("A short reason is required to reopen a report")
        return self


# ---------------------------------------------------------------- toilets


class ToiletOut(BaseModel):
    id: uuid.UUID
    name: str
    address: str
    ward: str | None
    latitude: float
    longitude: float
    distance_meters: float
    category: str
    is_free: bool
    is_accessible: bool
    has_women_section: bool
    is_operational: bool
    open_hours: str
    amenities: list[str]
    image_url: str | None


class ToiletListOut(BaseModel):
    items: list[ToiletOut]
    total: int
    radius_m: int


# ---------------------------------------------------------------- operator


class OperatorStatusIn(BaseModel):
    status: OperatorTargetStatus
    note: str | None = Field(default=None, max_length=500)
    team: str | None = Field(default=None, max_length=80)

    @field_validator("note", "team", mode="before")
    @classmethod
    def _strip(cls, value):
        return _strip_or_none(value)


class OperatorUpdateIn(BaseModel):
    note: str = Field(min_length=2, max_length=1000)

    @field_validator("note", mode="before")
    @classmethod
    def _strip(cls, value):
        return value.strip() if isinstance(value, str) else value


class ResolveIn(BaseModel):
    resolution_media_id: uuid.UUID
    note: str | None = Field(default=None, max_length=500)

    @field_validator("note", mode="before")
    @classmethod
    def _strip_note(cls, value):
        return _strip_or_none(value)


class OperatorReportListOut(BaseModel):
    items: list[ReportSummaryOut]
    total: int
    limit: int
    offset: int


class OperatorSummaryOut(BaseModel):
    total: int
    unassigned: int
    awaiting_verification: int
    resolved: int
    by_status: dict[str, int]


# ---------------------------------------------------------------- error envelope


class ErrorDetail(BaseModel):
    field: str
    reason: str


class ErrorBody(BaseModel):
    code: str
    message: str
    details: list[ErrorDetail] = []
    request_id: str


class ErrorEnvelope(BaseModel):
    error: ErrorBody
