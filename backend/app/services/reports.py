from __future__ import annotations

import json
import re
import uuid
from datetime import timedelta
from hashlib import sha256

from sqlalchemy import func, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.errors import AppError
from app.core.security import generate_tracking_code, utcnow
from app.data.constants import (
    OPEN_STATUSES,
    STATUS_LABELS,
    STOP_WORDS,
)
from app.models import (
    IdempotencyKey,
    Report,
    ReportMedia,
    ReportStatusEvent,
    ReportSupport,
    ReportVerification,
    User,
)
from app.repositories.reports import find_nearby_reports, list_duplicate_candidates
from app.schemas import (
    DuplicateCandidateOut,
    DuplicatesOut,
    NearbyReportsOut,
    ReportCreateIn,
    ReportDetailOut,
    ReportListOut,
    ReportSummaryOut,
    ReportVerificationIn,
    SupportOut,
)
from app.services.geo import ward_for
from app.services.report_views import build_detail, build_summary, supported_report_ids


def get_report_or_404(session: Session, report_id: uuid.UUID) -> Report:
    report = session.get(Report, report_id)
    if report is None:
        raise AppError(404, "REPORT_NOT_FOUND", "This report was not found.")
    return report


def fresh_report(session: Session, report_id: uuid.UUID) -> Report:
    session.expire_all()
    return session.scalars(
        select(Report).where(Report.id == report_id).execution_options(populate_existing=True)
    ).one()


def _request_hash(payload: ReportCreateIn) -> str:
    canonical = json.dumps(payload.model_dump(mode="json"), sort_keys=True, separators=(",", ":"))
    return sha256(canonical.encode()).hexdigest()


def _unique_tracking_code(session: Session) -> str:
    for _ in range(10):
        code = generate_tracking_code()
        exists = session.scalar(select(Report.id).where(Report.tracking_code == code))
        if exists is None:
            return code
    raise AppError(500, "INTERNAL_ERROR", "Could not allocate a tracking code. Please retry.")


def create_report(
    session: Session, user: User, payload: ReportCreateIn, idempotency_key: str
) -> tuple[int, dict]:
    key = idempotency_key.strip()
    if len(key) < 8 or len(key) > 64:
        raise AppError(
            422,
            "VALIDATION_ERROR",
            "Idempotency-Key must be between 8 and 64 characters.",
            [{"field": "Idempotency-Key", "reason": "invalid length"}],
        )
    request_hash = _request_hash(payload)
    existing = session.get(IdempotencyKey, (user.id, key))
    if existing is not None and existing.created_at < utcnow() - timedelta(days=7):
        # Keys are retained for 7 days, then may be reused.
        session.delete(existing)
        session.flush()
        existing = None
    if existing is not None:
        if existing.request_hash != request_hash:
            raise AppError(
                409,
                "IDEMPOTENCY_KEY_REUSED",
                "This Idempotency-Key was already used with a different report payload.",
            )
        return existing.response_status, existing.response_body

    media_rows = session.scalars(
        select(ReportMedia).where(ReportMedia.id.in_(payload.media_ids))
    ).all()
    if len(media_rows) != len(payload.media_ids):
        raise AppError(400, "INVALID_MEDIA", "One or more photos could not be found. Please re-upload.")
    for media in media_rows:
        if media.uploader_id != user.id or media.kind != "issue" or media.report_id is not None:
            raise AppError(400, "INVALID_MEDIA", "One or more photos are not available for this report.")

    report = Report(
        tracking_code=_unique_tracking_code(session),
        reporter_id=user.id,
        category=payload.category,
        title=payload.title,
        description=payload.description,
        landmark=payload.landmark,
        address_text=payload.address_text,
        ward=payload.ward or ward_for(payload.latitude, payload.longitude),
        latitude=payload.latitude,
        longitude=payload.longitude,
        status="submitted",
        support_count=0,
    )
    session.add(report)
    session.flush()

    for media in media_rows:
        media.report_id = report.id
    session.add(
        ReportStatusEvent(
            report_id=report.id,
            from_status=None,
            to_status="submitted",
            actor_id=user.id,
            actor_role="citizen",
            note="Report submitted with photo and location.",
        )
    )
    session.flush()
    session.commit()

    fresh = fresh_report(session, report.id)
    detail = build_detail(session, fresh, user)
    body = detail.model_dump(mode="json")
    session.add(
        IdempotencyKey(
            user_id=user.id,
            key=key,
            request_hash=request_hash,
            response_status=201,
            response_body=body,
        )
    )
    try:
        session.commit()
    except IntegrityError:
        session.rollback()
        stored = session.get(IdempotencyKey, (user.id, key))
        if stored is not None and stored.request_hash == request_hash:
            return stored.response_status, stored.response_body
        raise AppError(409, "IDEMPOTENCY_KEY_REUSED", "This Idempotency-Key is already in use.")
    return 201, body


def nearby_reports(
    session: Session,
    viewer: User | None,
    *,
    lat: float,
    lng: float,
    radius_m: int,
    category: str | None,
    statuses: list[str] | None,
    limit: int,
) -> NearbyReportsOut:
    result = find_nearby_reports(
        session,
        lat=lat,
        lng=lng,
        radius_m=radius_m,
        statuses=statuses,
        category=category,
        limit=limit,
    )
    ids = [r.id for r in result.reports]
    supported = supported_report_ids(session, viewer.id if viewer else None, ids)
    items = [
        build_summary(
            report,
            distance_m=result.distances.get(report.id),
            has_supported=report.id in supported,
        )
        for report in result.reports
    ]
    return NearbyReportsOut(items=items, total=result.total, radius_m=radius_m)


def my_reports(session: Session, user: User, limit: int = 50) -> ReportListOut:
    reports = session.scalars(
        select(Report)
        .where(Report.reporter_id == user.id)
        .order_by(Report.created_at.desc())
        .limit(limit)
    ).all()
    supported = supported_report_ids(session, user.id, [r.id for r in reports])
    items = [
        build_summary(report, distance_m=None, has_supported=report.id in supported)
        for report in reports
    ]
    return ReportListOut(items=items, total=len(items))


def _tokens(text: str) -> set[str]:
    words = re.findall(r"[a-z0-9]+", (text or "").lower())
    return {w for w in words if len(w) >= 3 and w not in STOP_WORDS}


def duplicate_candidates(
    session: Session,
    *,
    lat: float,
    lng: float,
    radius_m: int,
    category: str | None,
    title: str | None,
    description: str | None,
    exclude_id: uuid.UUID | None,
) -> DuplicatesOut:
    matches = list_duplicate_candidates(
        session,
        lat=lat,
        lng=lng,
        radius_m=radius_m,
        statuses=OPEN_STATUSES,
        category=category,
        exclude_id=exclude_id,
        limit=10,
    )
    query_tokens = _tokens(f"{title or ''} {description or ''}")
    candidates: list[DuplicateCandidateOut] = []
    from app.data.constants import CATEGORY_LABELS
    from app.services.report_views import _primary_image_url

    for report, distance in matches[:5]:
        overlap = query_tokens & _tokens(f"{report.title} {report.description}") if query_tokens else set()
        reason_parts = [
            f"Same category ({CATEGORY_LABELS.get(report.category, report.category)})",
            f"{int(round(distance))} m away",
            STATUS_LABELS.get(report.status, report.status),
        ]
        if overlap:
            reason_parts.append(f"{len(overlap)} shared keyword{'s' if len(overlap) != 1 else ''}")
        candidates.append(
            DuplicateCandidateOut(
                report_id=report.id,
                tracking_code=report.tracking_code,
                title=report.title,
                category=report.category,
                category_label=CATEGORY_LABELS.get(report.category, report.category),
                status=report.status,
                status_label=STATUS_LABELS.get(report.status, report.status),
                distance_meters=round(distance, 1),
                support_count=report.support_count,
                primary_image_url=_primary_image_url(report),
                reason=" · ".join(reason_parts),
                created_at=report.created_at,
            )
        )
    return DuplicatesOut(candidates=candidates)


def report_detail(session: Session, report_id: uuid.UUID, viewer: User | None) -> ReportDetailOut:
    report = get_report_or_404(session, report_id)
    return build_detail(session, report, viewer)


def _support_count(session: Session, report_id: uuid.UUID) -> int:
    return int(
        session.scalar(
            select(func.count()).select_from(ReportSupport).where(ReportSupport.report_id == report_id)
        )
        or 0
    )


def add_support(session: Session, report_id: uuid.UUID, user: User) -> SupportOut:
    report = get_report_or_404(session, report_id)
    if report.status == "rejected":
        raise AppError(409, "INVALID_STATE_TRANSITION", "Rejected reports cannot be supported.")
    existing = session.get(ReportSupport, (report.id, user.id))
    if existing is None:
        session.add(ReportSupport(report_id=report.id, user_id=user.id))
        session.flush()
    report.support_count = _support_count(session, report.id)
    report.updated_at = utcnow()
    session.commit()
    return SupportOut(report_id=report.id, supported=True, support_count=report.support_count)


def remove_support(session: Session, report_id: uuid.UUID, user: User) -> SupportOut:
    report = get_report_or_404(session, report_id)
    existing = session.get(ReportSupport, (report.id, user.id))
    if existing is not None:
        session.delete(existing)
        session.flush()
    report.support_count = _support_count(session, report.id)
    report.updated_at = utcnow()
    session.commit()
    return SupportOut(report_id=report.id, supported=False, support_count=report.support_count)


def verify_report(
    session: Session, report_id: uuid.UUID, user: User, payload: ReportVerificationIn
) -> ReportDetailOut:
    report = get_report_or_404(session, report_id)
    if report.reporter_id != user.id:
        raise AppError(403, "FORBIDDEN", "Only the citizen who submitted this report can verify its resolution.")
    if report.status != "resolved":
        raise AppError(
            409,
            "INVALID_STATE_TRANSITION",
            "Only a report awaiting citizen verification can be accepted or reopened.",
        )
    now = utcnow()
    if payload.decision == "accept":
        report.status = "verified"
        report.verified_at = now
        note = payload.note or "Citizen accepted the resolution."
        verification = ReportVerification(
            report_id=report.id, reporter_id=user.id, decision="accepted", note=payload.note
        )
    else:
        if not payload.note:
            raise AppError(422, "VALIDATION_ERROR", "A reason is required to reopen this report.")
        report.status = "reopened"
        note = payload.note
        verification = ReportVerification(
            report_id=report.id, reporter_id=user.id, decision="reopened", note=payload.note
        )
    report.updated_at = now
    session.add(verification)
    session.add(
        ReportStatusEvent(
            report_id=report.id,
            from_status="resolved",
            to_status=report.status,
            actor_id=user.id,
            actor_role="citizen",
            note=note,
        )
    )
    session.commit()
    return build_detail(session, fresh_report(session, report.id), user)
