from __future__ import annotations

import uuid

from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session

from app.api.v1.deps import require_operator
from app.core.database import get_db
from app.data.constants import CATEGORY_IDS, STATUS_IDS
from app.models import User
from app.schemas import (
    CategoryId,
    OperatorReportListOut,
    OperatorStatusIn,
    OperatorSummaryOut,
    OperatorUpdateIn,
    ReportDetailOut,
    ResolveIn,
)
from app.services import operator as operator_service

router = APIRouter(prefix="/operator", tags=["operator"])


@router.get("/reports", response_model=OperatorReportListOut)
def list_reports(
    status: str | None = Query(None),
    category: CategoryId | None = Query(None),
    q: str | None = Query(None, max_length=120),
    limit: int = Query(50, ge=1, le=100),
    offset: int = Query(0, ge=0),
    operator: User = Depends(require_operator),
    db: Session = Depends(get_db),
) -> OperatorReportListOut:
    if status is not None and status not in STATUS_IDS:
        from app.core.errors import AppError

        raise AppError(
            422,
            "VALIDATION_ERROR",
            "Unknown report status filter.",
            [{"field": "status", "reason": f"must be one of {', '.join(STATUS_IDS)}"}],
        )
    return operator_service.list_reports(
        db, operator, status=status, category=category, q=q, limit=limit, offset=offset
    )


@router.get("/summary", response_model=OperatorSummaryOut)
def summary(
    operator: User = Depends(require_operator), db: Session = Depends(get_db)
) -> OperatorSummaryOut:
    return operator_service.summary(db)


@router.get("/reports/{report_id}", response_model=ReportDetailOut)
def detail(
    report_id: uuid.UUID,
    operator: User = Depends(require_operator),
    db: Session = Depends(get_db),
) -> ReportDetailOut:
    return operator_service.operator_detail(db, report_id, operator)


@router.patch("/reports/{report_id}/status", response_model=ReportDetailOut)
def update_status(
    report_id: uuid.UUID,
    payload: OperatorStatusIn,
    operator: User = Depends(require_operator),
    db: Session = Depends(get_db),
) -> ReportDetailOut:
    return operator_service.update_status(db, report_id, operator, payload)


@router.post("/reports/{report_id}/updates", response_model=ReportDetailOut)
def add_update(
    report_id: uuid.UUID,
    payload: OperatorUpdateIn,
    operator: User = Depends(require_operator),
    db: Session = Depends(get_db),
) -> ReportDetailOut:
    return operator_service.add_update(db, report_id, operator, payload)


@router.post("/reports/{report_id}/resolve", response_model=ReportDetailOut)
def resolve(
    report_id: uuid.UUID,
    payload: ResolveIn,
    operator: User = Depends(require_operator),
    db: Session = Depends(get_db),
) -> ReportDetailOut:
    return operator_service.resolve_report(db, report_id, operator, payload)
