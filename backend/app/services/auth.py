from __future__ import annotations

import uuid
from datetime import timedelta

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.core.config import settings
from app.core.errors import AppError
from app.core.security import (
    create_access_token,
    generate_otp,
    generate_refresh_token,
    hash_otp,
    hash_token,
    normalize_phone,
    utcnow,
    verify_otp_hash,
)
from app.models import OtpChallenge, RefreshToken, User


def _issue_token_pair(
    session: Session, user: User, family_id: uuid.UUID | None = None
) -> dict:
    access_token, expires_in = create_access_token(user.id, user.role)
    raw_refresh, refresh_hash = generate_refresh_token()
    now = utcnow()
    refresh_expires_in = int(settings.refresh_token_expire_days * 86400)
    session.add(
        RefreshToken(
            user_id=user.id,
            family_id=family_id or uuid.uuid4(),
            token_hash=refresh_hash,
            expires_at=now + timedelta(seconds=refresh_expires_in),
        )
    )
    return {
        "access_token": access_token,
        "token_type": "bearer",
        "expires_in": expires_in,
        "refresh_token": raw_refresh,
        "refresh_expires_in": refresh_expires_in,
    }


def request_otp(session: Session, raw_phone: str) -> dict:
    phone = normalize_phone(raw_phone)
    if phone is None:
        raise AppError(
            422,
            "INVALID_PHONE_NUMBER",
            "Enter a valid 10-digit Indian mobile number starting with 6-9.",
            [{"field": "phone", "reason": "must_match_6_to_9_10_digits"}],
        )
    now = utcnow()
    window_start = now - timedelta(minutes=settings.otp_rate_limit_window_minutes)
    recent = (
        session.scalar(
            select(func.count())
            .select_from(OtpChallenge)
            .where(OtpChallenge.phone == phone, OtpChallenge.created_at >= window_start)
        )
        or 0
    )
    if recent >= settings.otp_rate_limit_max_requests:
        raise AppError(
            429,
            "RATE_LIMITED",
            "Too many OTP requests. Please wait a few minutes and try again.",
            headers={"Retry-After": str(settings.otp_rate_limit_window_minutes * 60)},
        )
    code = generate_otp()
    challenge = OtpChallenge(
        phone=phone,
        code_hash=hash_otp(phone, code),
        expires_at=now + timedelta(minutes=settings.otp_expire_minutes),
    )
    session.add(challenge)
    session.commit()
    session.refresh(challenge)
    response = {
        "challenge_id": challenge.id,
        "expires_in_seconds": settings.otp_expire_minutes * 60,
        "resend_after_seconds": 30,
    }
    if settings.otp_dev_mode:
        response["dev_otp"] = code
    return response


def verify_otp(session: Session, challenge_id: uuid.UUID, otp: str) -> tuple[User, dict]:
    now = utcnow()
    challenge = session.get(OtpChallenge, challenge_id)
    if challenge is None:
        raise AppError(404, "CHALLENGE_NOT_FOUND", "This OTP request was not found. Request a new code.")
    if challenge.consumed_at is not None:
        raise AppError(400, "INVALID_OTP", "This OTP has already been used. Request a new code.")
    if challenge.expires_at <= now:
        raise AppError(410, "OTP_EXPIRED", "This OTP has expired. Request a new code.")
    if challenge.attempts >= settings.otp_max_attempts:
        raise AppError(429, "TOO_MANY_ATTEMPTS", "Too many incorrect attempts. Request a new OTP.")
    if not verify_otp_hash(challenge.phone, otp.strip(), challenge.code_hash):
        challenge.attempts += 1
        session.commit()
        if challenge.attempts >= settings.otp_max_attempts:
            raise AppError(429, "TOO_MANY_ATTEMPTS", "Too many incorrect attempts. Request a new OTP.")
        raise AppError(400, "INVALID_OTP", "Incorrect OTP. Please check the 6-digit SMS and try again.")

    challenge.consumed_at = now
    user = session.scalar(select(User).where(User.phone == challenge.phone))
    if user is None:
        user = User(phone=challenge.phone, role="citizen", preferred_language="en")
        session.add(user)
        session.flush()
    tokens = _issue_token_pair(session, user)
    session.commit()
    session.refresh(user)
    return user, tokens


def refresh_session(session: Session, raw_refresh: str) -> tuple[User, dict]:
    now = utcnow()
    token_hash = hash_token(raw_refresh)
    token = session.scalar(select(RefreshToken).where(RefreshToken.token_hash == token_hash))
    if token is None:
        raise AppError(401, "INVALID_REFRESH_TOKEN", "Your session is invalid. Please sign in again.")
    if token.revoked_at is not None:
        # Reuse of a rotated token: revoke the whole family.
        family = session.scalars(
            select(RefreshToken).where(
                RefreshToken.family_id == token.family_id, RefreshToken.revoked_at.is_(None)
            )
        ).all()
        for item in family:
            item.revoked_at = now
        session.commit()
        raise AppError(401, "SESSION_REVOKED", "Your session was revoked. Please sign in again.")
    if token.expires_at <= now:
        token.revoked_at = now
        session.commit()
        raise AppError(401, "INVALID_REFRESH_TOKEN", "Your session has expired. Please sign in again.")
    user = session.get(User, token.user_id)
    if user is None:
        raise AppError(401, "INVALID_REFRESH_TOKEN", "Your session is invalid. Please sign in again.")
    token.revoked_at = now
    tokens = _issue_token_pair(session, user, family_id=token.family_id)
    session.commit()
    return user, tokens


def logout(session: Session, raw_refresh: str) -> None:
    token_hash = hash_token(raw_refresh)
    token = session.scalar(select(RefreshToken).where(RefreshToken.token_hash == token_hash))
    if token is None:
        return
    now = utcnow()
    family = session.scalars(
        select(RefreshToken).where(
            RefreshToken.family_id == token.family_id, RefreshToken.revoked_at.is_(None)
        )
    ).all()
    for item in family:
        item.revoked_at = now
    session.commit()
