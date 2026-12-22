from __future__ import annotations

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.core.errors import AppError
from app.core.security import mask_phone
from app.models import Report, User
from app.schemas import UserOut, UserUpdateIn


def serialize_user(session: Session, user: User) -> UserOut:
    reports_count = (
        session.scalar(select(func.count()).select_from(Report).where(Report.reporter_id == user.id))
        or 0
    )
    return UserOut(
        id=user.id,
        phone_masked=mask_phone(user.phone),
        display_name=user.display_name,
        email=user.email,
        preferred_language=user.preferred_language,
        home_ward=user.home_ward,
        role=user.role,
        reports_count=int(reports_count),
        created_at=user.created_at,
    )


def update_user(session: Session, user: User, payload: UserUpdateIn) -> UserOut:
    fields = payload.model_fields_set
    if "display_name" in fields:
        user.display_name = payload.display_name
    if "email" in fields:
        user.email = str(payload.email) if payload.email else None
    if "home_ward" in fields:
        user.home_ward = payload.home_ward
    if "preferred_language" in fields and payload.preferred_language is not None:
        user.preferred_language = payload.preferred_language
    if not fields:
        raise AppError(422, "VALIDATION_ERROR", "No profile fields were provided.")
    session.commit()
    session.refresh(user)
    return serialize_user(session, user)
