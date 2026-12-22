from __future__ import annotations

import hmac
import re
import secrets
import uuid
from datetime import datetime, timedelta, timezone
from hashlib import sha256
from typing import Any

import jwt

from app.core.config import settings

PHONE_RE = re.compile(r"^[6-9]\d{9}$")
_DEVICE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


def normalize_phone(raw: str) -> str | None:
    """Normalise an Indian mobile number to +91XXXXXXXXXX, or return None."""
    if raw is None:
        return None
    digits = re.sub(r"[^\d]", "", raw)
    if digits.startswith("91") and len(digits) == 12:
        digits = digits[2:]
    if len(digits) != 10 or not PHONE_RE.match(digits):
        return None
    return f"+91{digits}"


def mask_phone(phone_e164: str) -> str:
    digits = re.sub(r"[^\d]", "", phone_e164)
    last4 = digits[-4:] if len(digits) >= 4 else digits
    return f"+91 ****** {last4}"


def hash_otp(phone_e164: str, otp: str) -> str:
    message = f"{phone_e164}:{otp}".encode()
    return hmac.new(settings.otp_hash_secret.encode(), message, sha256).hexdigest()


def verify_otp_hash(phone_e164: str, otp: str, expected_hash: str) -> bool:
    return hmac.compare_digest(hash_otp(phone_e164, otp), expected_hash)


def generate_otp() -> str:
    if settings.otp_dev_mode:
        return settings.otp_dev_code
    return f"{secrets.randbelow(1_000_000):06d}"


def create_access_token(user_id: uuid.UUID, role: str) -> tuple[str, int]:
    now = utcnow()
    expires_in = settings.access_token_expire_minutes * 60
    payload: dict[str, Any] = {
        "sub": str(user_id),
        "role": role,
        "iat": int(now.timestamp()),
        "exp": int((now + timedelta(seconds=expires_in)).timestamp()),
        "jti": uuid.uuid4().hex,
        "iss": "jandrishti",
    }
    token = jwt.encode(payload, settings.jwt_secret, algorithm=settings.jwt_algorithm)
    return token, expires_in


def decode_access_token(token: str) -> dict[str, Any]:
    return jwt.decode(
        token,
        settings.jwt_secret,
        algorithms=[settings.jwt_algorithm],
        issuer="jandrishti",
        options={"require": ["exp", "iat", "sub"]},
    )


def generate_refresh_token() -> tuple[str, str]:
    raw = secrets.token_urlsafe(40)
    return raw, hash_token(raw)


def hash_token(raw: str) -> str:
    return sha256(raw.encode()).hexdigest()


def generate_tracking_code() -> str:
    return "JD-" + "".join(secrets.choice(_DEVICE_ALPHABET) for _ in range(6))
