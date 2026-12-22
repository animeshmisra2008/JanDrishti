from __future__ import annotations

from fastapi import APIRouter, Depends, Response
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.schemas import AuthResponse, LogoutIn, OtpRequestIn, OtpRequestOut, OtpVerifyIn, RefreshIn
from app.services import auth as auth_service
from app.services.users import serialize_user

router = APIRouter(prefix="/auth", tags=["auth"])


@router.post("/otp/request", response_model=OtpRequestOut, response_model_exclude_none=True)
def request_otp(payload: OtpRequestIn, db: Session = Depends(get_db)) -> OtpRequestOut:
    return OtpRequestOut(**auth_service.request_otp(db, payload.phone))


@router.post("/otp/verify", response_model=AuthResponse)
def verify_otp(payload: OtpVerifyIn, db: Session = Depends(get_db)) -> AuthResponse:
    user, tokens = auth_service.verify_otp(db, payload.challenge_id, payload.otp)
    return AuthResponse(**tokens, user=serialize_user(db, user))


@router.post("/refresh", response_model=AuthResponse)
def refresh(payload: RefreshIn, db: Session = Depends(get_db)) -> AuthResponse:
    user, tokens = auth_service.refresh_session(db, payload.refresh_token)
    return AuthResponse(**tokens, user=serialize_user(db, user))


@router.post("/logout", status_code=204)
def logout(payload: LogoutIn, db: Session = Depends(get_db)) -> Response:
    auth_service.logout(db, payload.refresh_token)
    return Response(status_code=204)
