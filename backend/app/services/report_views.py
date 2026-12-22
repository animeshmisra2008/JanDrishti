from __future__ import annotations

import uuid

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.data.constants import CATEGORY_LABELS, STATUS_LABELS
from app.models import Report, ReportMedia, ReportSupport, ReportVerification, User
from app.schemas import (
    ReportDetailOut,
    ReportPhotoOut,
    ReportSummaryOut,
    TimelineEventOut,
    VerificationOut,
)
from app.services.media import media_url


def supported_report_ids(
    session: Session, viewer_id: uuid.UUID | None, report_ids: list[uuid.UUID]
) -> set[uuid.UUID]:
    if viewer_id is None or not report_ids:
        return set()
    rows = session.scalars(
        select(ReportSupport.report_id).where(
            ReportSupport.user_id == viewer_id, ReportSupport.report_id.in_(report_ids)
        )
    ).all()
    return set(rows)


def _primary_image_url(report: Report) -> str | None:
    for media in report.media:
        if media.kind == "issue":
            return media_url(media)
    if report.media:
        return media_url(report.media[0])
    return None


def _photo(media: ReportMedia) -> ReportPhotoOut:
    return ReportPhotoOut(
        id=media.id,
        url=media_url(media),
        width=media.width,
        height=media.height,
        kind=media.kind,
        created_at=media.created_at,
    )


def build_summary(
    report: Report, *, distance_m: float | None, has_supported: bool
) -> ReportSummaryOut:
    return ReportSummaryOut(
        id=report.id,
        tracking_code=report.tracking_code,
        title=report.title,
        category=report.category,
        category_label=CATEGORY_LABELS.get(report.category, report.category),
        description=report.description,
        status=report.status,
        status_label=STATUS_LABELS.get(report.status, report.status),
        latitude=report.latitude,
        longitude=report.longitude,
        address_text=report.address_text,
        landmark=report.landmark,
        ward=report.ward,
        assigned_team=report.assigned_team,
        support_count=report.support_count,
        has_supported=has_supported,
        primary_image_url=_primary_image_url(report),
        distance_meters=round(distance_m, 1) if distance_m is not None else None,
        created_at=report.created_at,
        updated_at=report.updated_at,
        resolved_at=report.resolved_at,
        verified_at=report.verified_at,
    )


def build_detail(
    session: Session,
    report: Report,
    viewer: User | None,
    *,
    distance_m: float | None = None,
) -> ReportDetailOut:
    photos = sorted(
        [_photo(media) for media in report.media if media.kind == "issue"],
        key=lambda p: p.created_at,
    )
    resolution_media = [m for m in report.media if m.kind == "resolution"]
    resolution_photo = _photo(sorted(resolution_media, key=lambda m: m.created_at)[-1]) if resolution_media else None
    has_supported = (
        viewer is not None
        and session.get(ReportSupport, (report.id, viewer.id)) is not None
    )
    summary = build_summary(report, distance_m=distance_m, has_supported=has_supported)
    timeline = [
        TimelineEventOut(
            id=event.id,
            from_status=event.from_status,
            to_status=event.to_status,
            status_label=STATUS_LABELS.get(event.to_status, event.to_status),
            actor_role=event.actor_role,
            note=event.note,
            created_at=event.created_at,
        )
        for event in sorted(report.events, key=lambda e: e.created_at)
    ]
    verification: VerificationOut | None = None
    if report.verifications:
        latest: ReportVerification = sorted(
            report.verifications, key=lambda v: v.created_at, reverse=True
        )[0]
        verification = VerificationOut(
            decision=latest.decision, note=latest.note, created_at=latest.created_at
        )
    is_reporter = viewer is not None and viewer.id == report.reporter_id
    return ReportDetailOut(
        **summary.model_dump(),
        photos=photos,
        resolution_photo=resolution_photo,
        resolution_note=report.resolution_note,
        timeline=timeline,
        verification=verification,
        is_reporter=is_reporter,
        can_verify=is_reporter and report.status == "resolved",
    )
