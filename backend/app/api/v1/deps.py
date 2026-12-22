from __future__ import annotations

import uuid

import jwt
from fastapi import Depends
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.errors import AppError
from app.core.security import decode_access_token
from app.models import User

bearer_scheme = HTTPBearer(auto_error=False)


def _resolve_user(
    credentials: HTTPAuthorizationCredentials | None, db: Session
) -> User | None:
    if credentials is None or credentials.scheme.lower() != "bearer":
        return None
    try:
        payload = decode_access_token(credentials.credentials)
    except jwt.ExpiredSignatureError:
        raise AppError(401, "TOKEN_EXPIRED", "Your session has expired. Please refresh or sign in again.")
    except jwt.PyJWTError:
        raise AppError(401, "UNAUTHORIZED", "Invalid authentication token.")
    subject = payload.get("sub")
    try:
        user_id = uuid.UUID(subject)
    except (TypeError, ValueError):
        raise AppError(401, "UNAUTHORIZED", "Invalid authentication token.")
    user = db.get(User, user_id)
    if user is None:
        raise AppError(401, "UNAUTHORIZED", "Invalid authentication token.")
    return user


def get_current_user(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> User:
    user = _resolve_user(credentials, db)
    if user is None:
        raise AppError(
            401, "UNAUTHORIZED", "Sign in to continue.", headers={"WWW-Authenticate": "Bearer"}
        )
    return user


def get_optional_user(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> User | None:
    """Guest-friendly: an invalid/expired token is treated as no viewer."""
    try:
        return _resolve_user(credentials, db)
    except AppError:
        return None


def require_operator(user: User = Depends(get_current_user)) -> User:
    if user.role not in ("operator", "admin"):
        raise AppError(403, "FORBIDDEN", "Operator access is required for this action.")
    return user
