from __future__ import annotations

import uuid

from sqlalchemy import func, or_, select, update
from sqlalchemy.orm import Session

from app.core.errors import AppError
from app.core.security import utcnow
from app.data.constants import (
    CATEGORY_LABELS,
    OPEN_STATUSES,
    OPERATOR_TRANSITIONS,
    STATUS_IDS,
    STATUS_LABELS,
)
from app.models import (
    Report,
    ReportAssignment,
    ReportMedia,
    ReportStatusEvent,
    ReportSupport,
    User,
)
from app.schemas import (
    OperatorReportListOut,
    OperatorStatusIn,
    OperatorSummaryOut,
    OperatorUpdateIn,
    ReportDetailOut,
    ResolveIn,
)
from app.services.report_views import build_detail, build_summary, supported_report_ids
from app.services.reports import fresh_report, get_report_or_404


def list_reports(
    session: Session,
    operator: User,
    *,
    status: str | None,
    category: str | None,
    q: str | None,
    limit: int,
    offset: int,
) -> OperatorReportListOut:
    filters = []
    if status:
        filters.append(Report.status == status)
    if category:
        filters.append(Report.category == category)
    if q and q.strip():
        pattern = f"%{q.strip()}%"
        filters.append(
            or_(
                Report.tracking_code.ilike(pattern),
                Report.title.ilike(pattern),
                Report.description.ilike(pattern),
                Report.landmark.ilike(pattern),
                Report.address_text.ilike(pattern),
                Report.ward.ilike(pattern),
            )
        )
    total = int(
        session.scalar(select(func.count()).select_from(Report).where(*filters)) or 0
    )
    reports = session.scalars(
        select(Report)
        .where(*filters)
        .order_by(Report.created_at.desc())
        .limit(limit)
        .offset(offset)
    ).all()
    supported = supported_report_ids(session, operator.id, [r.id for r in reports])
    items = [
        build_summary(report, distance_m=None, has_supported=report.id in supported)
        for report in reports
    ]
    return OperatorReportListOut(items=items, total=total, limit=limit, offset=offset)


def summary(session: Session) -> OperatorSummaryOut:
    rows = session.execute(select(Report.status, func.count()).group_by(Report.status)).all()
    counts = {status: 0 for status in STATUS_IDS}
    for status, count in rows:
        counts[status] = int(count)
    total = int(sum(counts.values()))
    unassigned = int(
        session.scalar(
            select(func.count())
            .select_from(Report)
            .where(Report.assigned_team.is_(None), Report.status.in_(["submitted", "in_review", "reopened"]))
        )
        or 0
    )
    return OperatorSummaryOut(
        total=total,
        unassigned=unassigned,
        awaiting_verification=counts.get("resolved", 0),
        resolved=counts.get("verified", 0),
        by_status=counts,
    )


def operator_detail(session: Session, report_id: uuid.UUID, operator: User) -> ReportDetailOut:
    report = get_report_or_404(session, report_id)
    return build_detail(session, report, operator)


def update_status(
    session: Session, report_id: uuid.UUID, operator: User, payload: OperatorStatusIn
) -> ReportDetailOut:
    report = get_report_or_404(session, report_id)
    target = payload.status
    allowed_sources = OPERATOR_TRANSITIONS.get(target, set())
    if report.status not in allowed_sources:
        raise AppError(
            409,
            "INVALID_STATE_TRANSITION",
            f"Cannot move a report from '{STATUS_LABELS.get(report.status, report.status)}' to '{STATUS_LABELS.get(target, target)}'.",
        )
    now = utcnow()
    previous = report.status

    if target == "assigned":
        team = (payload.team or "").strip()
        if len(team) < 2:
            raise AppError(
                422,
                "VALIDATION_ERROR",
                "A team name is required when assigning a report.",
                [{"field": "team", "reason": "required for assigned status"}],
            )
        session.execute(
            update(ReportAssignment)
            .where(ReportAssignment.report_id == report.id, ReportAssignment.is_active.is_(True))
            .values(is_active=False)
        )
        session.add(
            ReportAssignment(
                report_id=report.id, team_name=team, assigned_by=operator.id, note=payload.note
            )
        )
        report.assigned_team = team
        note = payload.note or f"Assigned to {team}."
    elif target == "in_review":
        note = payload.note or "Report is being reviewed by the sanitation team."
    elif target == "in_progress":
        note = payload.note or (
            f"Work started by {report.assigned_team}." if report.assigned_team else "Work has started."
        )
    else:  # rejected
        if not payload.note or len(payload.note) < 2:
            raise AppError(
                422,
                "VALIDATION_ERROR",
                "A reason is required when rejecting a report.",
                [{"field": "note", "reason": "required for rejected status"}],
            )
        note = payload.note

    report.status = target
    report.updated_at = now
    session.add(
        ReportStatusEvent(
            report_id=report.id,
            from_status=previous,
            to_status=target,
            actor_id=operator.id,
            actor_role="operator",
            note=note,
        )
    )
    session.commit()
    return build_detail(session, fresh_report(session, report.id), operator)


def add_update(
    session: Session, report_id: uuid.UUID, operator: User, payload: OperatorUpdateIn
) -> ReportDetailOut:
    report = get_report_or_404(session, report_id)
    now = utcnow()
    session.add(
        ReportStatusEvent(
            report_id=report.id,
            from_status=report.status,
            to_status=report.status,
            actor_id=operator.id,
            actor_role="operator",
            note=payload.note,
        )
    )
    report.updated_at = now
    session.commit()
    return build_detail(session, fresh_report(session, report.id), operator)


def resolve_report(
    session: Session, report_id: uuid.UUID, operator: User, payload: ResolveIn
) -> ReportDetailOut:
    report = get_report_or_404(session, report_id)
    if report.status != "in_progress":
        raise AppError(
            409,
            "INVALID_STATE_TRANSITION",
            "A report can only be sent for citizen verification while it is in progress.",
        )
    media = session.get(ReportMedia, payload.resolution_media_id)
    if (
        media is None
        or media.kind != "resolution"
        or media.uploader_id != operator.id
        or media.report_id is not None
    ):
        raise AppError(400, "INVALID_MEDIA", "Resolution photo is missing or not available for this report.")
    now = utcnow()
    note = payload.note or "Resolution photo uploaded. Awaiting citizen verification."
    report.status = "resolved"
    report.resolved_at = now
    report.updated_at = now
    report.resolution_note = note
    media.report_id = report.id
    session.add(
        ReportStatusEvent(
            report_id=report.id,
            from_status="in_progress",
            to_status="resolved",
            actor_id=operator.id,
            actor_role="operator",
            note=note,
        )
    )
    session.commit()
    return build_detail(session, fresh_report(session, report.id), operator)
