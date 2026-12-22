from __future__ import annotations

import uuid
from typing import Literal

from fastapi import APIRouter, Depends, Header, Query
from fastapi.responses import JSONResponse
from sqlalchemy.orm import Session

from app.api.v1.deps import get_current_user, get_optional_user
from app.core.database import get_db
from app.data.constants import (
    DEFAULT_EXCLUDED_STATUSES,
    DUPLICATE_DEFAULT_RADIUS_M,
    DUPLICATE_MAX_RADIUS_M,
    MAX_RADIUS_M,
    STATUS_IDS,
    DEFAULT_RADIUS_M,
)
from app.models import User
from app.schemas import (
    CategoryId,
    DuplicatesOut,
    NearbyReportsOut,
    ReportCreateIn,
    ReportDetailOut,
    ReportListOut,
    ReportVerificationIn,
    SupportOut,
)
from app.services import reports as reports_service

router = APIRouter(prefix="/reports", tags=["reports"])


def _parse_statuses(status: str | None) -> list[str] | None:
    if status is None or not status.strip():
        return None
    values = [s.strip() for s in status.split(",") if s.strip()]
    invalid = [s for s in values if s not in STATUS_IDS]
    if invalid:
        from app.core.errors import AppError

        raise AppError(
            422,
            "VALIDATION_ERROR",
            "Unknown report status filter.",
            [{"field": "status", "reason": f"unknown: {', '.join(invalid)}"}],
        )
    return values


@router.get("/nearby", response_model=NearbyReportsOut)
def nearby(
    lat: float = Query(..., ge=-90, le=90),
    lng: float = Query(..., ge=-180, le=180),
    radius_m: int = Query(DEFAULT_RADIUS_M, ge=50, le=MAX_RADIUS_M),
    category: CategoryId | None = Query(None),
    status: str | None = Query(None, description="Comma separated status ids"),
    limit: int = Query(50, ge=1, le=50),
    viewer: User | None = Depends(get_optional_user),
    db: Session = Depends(get_db),
) -> NearbyReportsOut:
    statuses = _parse_statuses(status)
    if statuses is None:
        statuses = [s for s in STATUS_IDS if s not in DEFAULT_EXCLUDED_STATUSES]
    return reports_service.nearby_reports(
        db,
        viewer,
        lat=lat,
        lng=lng,
        radius_m=radius_m,
        category=category,
        statuses=statuses,
        limit=limit,
    )


@router.get("/mine", response_model=ReportListOut)
def mine(
    limit: int = Query(50, ge=1, le=100),
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> ReportListOut:
    return reports_service.my_reports(db, user, limit=limit)


@router.get("/duplicates", response_model=DuplicatesOut)
def duplicates(
    lat: float = Query(..., ge=-90, le=90),
    lng: float = Query(..., ge=-180, le=180),
    radius_m: int = Query(DUPLICATE_DEFAULT_RADIUS_M, ge=10, le=DUPLICATE_MAX_RADIUS_M),
    category: CategoryId | None = Query(None),
    title: str | None = Query(None, max_length=120),
    description: str | None = Query(None, max_length=1000),
    exclude_id: uuid.UUID | None = Query(None),
    db: Session = Depends(get_db),
) -> DuplicatesOut:
    return reports_service.duplicate_candidates(
        db,
        lat=lat,
        lng=lng,
        radius_m=radius_m,
        category=category,
        title=title,
        description=description,
        exclude_id=exclude_id,
    )


@router.post("", status_code=201)
def create(
    payload: ReportCreateIn,
    idempotency_key: str = Header(..., alias="Idempotency-Key"),
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> JSONResponse:
    status_code, body = reports_service.create_report(db, user, payload, idempotency_key)
    return JSONResponse(status_code=status_code, content=body)


@router.get("/{report_id}", response_model=ReportDetailOut)
def detail(
    report_id: uuid.UUID,
    viewer: User | None = Depends(get_optional_user),
    db: Session = Depends(get_db),
) -> ReportDetailOut:
    return reports_service.report_detail(db, report_id, viewer)


@router.post("/{report_id}/support", response_model=SupportOut)
def support(
    report_id: uuid.UUID,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> SupportOut:
    return reports_service.add_support(db, report_id, user)


@router.delete("/{report_id}/support", response_model=SupportOut)
def unsupport(
    report_id: uuid.UUID,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> SupportOut:
    return reports_service.remove_support(db, report_id, user)


@router.post("/{report_id}/verification", response_model=ReportDetailOut)
def verify(
    report_id: uuid.UUID,
    payload: ReportVerificationIn,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> ReportDetailOut:
    return reports_service.verify_report(db, report_id, user, payload)
