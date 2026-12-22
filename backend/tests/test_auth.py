from __future__ import annotations

from datetime import timedelta

from sqlalchemy import select

from app.core.database import SessionLocal
from app.core.security import utcnow
from app.models import OtpChallenge
from tests.helpers import login


def test_invalid_phone_numbers_rejected(client):
    for phone in ["12345", "5123456789", "+1 4155550100", "98765abcde"]:
        response = client.post("/api/v1/auth/otp/request", json={"phone": phone})
        assert response.status_code == 422, (phone, response.text)
        assert response.json()["error"]["code"] == "INVALID_PHONE_NUMBER"


def test_otp_request_normalises_phone_and_returns_dev_code(client):
    response = client.post("/api/v1/auth/otp/request", json={"phone": "+91 98765 43210"})
    assert response.status_code == 200
    body = response.json()
    assert body["dev_otp"] == "123456"
    assert body["resend_after_seconds"] == 30
    assert body["expires_in_seconds"] == 300
    assert body["challenge_id"]

    session = SessionLocal()
    try:
        challenge = session.scalar(select(OtpChallenge))
        assert challenge.phone == "+919876543210"
        assert "123456" not in challenge.code_hash  # hashed, never plaintext
    finally:
        session.close()


def test_otp_verify_wrong_then_correct_and_profile(client):
    challenge = client.post("/api/v1/auth/otp/request", json={"phone": "9876543210"}).json()
    wrong = client.post(
        "/api/v1/auth/otp/verify",
        json={"challenge_id": challenge["challenge_id"], "otp": "000000"},
    )
    assert wrong.status_code == 400
    assert wrong.json()["error"]["code"] == "INVALID_OTP"
    assert "Incorrect OTP" in wrong.json()["error"]["message"]

    ok = client.post(
        "/api/v1/auth/otp/verify",
        json={"challenge_id": challenge["challenge_id"], "otp": "123456"},
    )
    assert ok.status_code == 200
    data = ok.json()
    assert data["token_type"] == "bearer"
    assert data["expires_in"] == 900
    assert data["refresh_token"]
    assert data["user"]["phone_masked"] == "+91 ****** 3210"
    assert data["user"]["role"] == "citizen"
    assert data["user"]["reports_count"] == 0
    assert "phone" not in data["user"]

    headers = {"Authorization": f"Bearer {data['access_token']}"}
    me = client.get("/api/v1/users/me", headers=headers)
    assert me.status_code == 200
    assert me.json()["phone_masked"] == "+91 ****** 3210"

    # Optional profile fields only; preferred language validated.
    patched = client.patch(
        "/api/v1/users/me",
        headers=headers,
        json={"display_name": "Asha", "preferred_language": "kn", "home_ward": "Ward 80"},
    )
    assert patched.status_code == 200
    assert patched.json()["display_name"] == "Asha"
    assert patched.json()["preferred_language"] == "kn"
    bad_lang = client.patch("/api/v1/users/me", headers=headers, json={"preferred_language": "xx"})
    assert bad_lang.status_code == 422


def test_otp_expired_and_attempts_limit(client):
    challenge = client.post("/api/v1/auth/otp/request", json={"phone": "9876543210"}).json()
    session = SessionLocal()
    try:
        row = session.scalar(select(OtpChallenge))
        row.expires_at = utcnow() - timedelta(seconds=1)
        session.commit()
    finally:
        session.close()
    expired = client.post(
        "/api/v1/auth/otp/verify",
        json={"challenge_id": challenge["challenge_id"], "otp": "123456"},
    )
    assert expired.status_code == 410
    assert expired.json()["error"]["code"] == "OTP_EXPIRED"

    challenge2 = client.post("/api/v1/auth/otp/request", json={"phone": "9876543211"}).json()
    for i in range(5):
        resp = client.post(
            "/api/v1/auth/otp/verify",
            json={"challenge_id": challenge2["challenge_id"], "otp": "000000"},
        )
        if i < 4:
            assert resp.status_code == 400
        else:
            assert resp.status_code == 429
    locked = client.post(
        "/api/v1/auth/otp/verify",
        json={"challenge_id": challenge2["challenge_id"], "otp": "123456"},
    )
    assert locked.status_code == 429
    assert locked.json()["error"]["code"] == "TOO_MANY_ATTEMPTS"


def test_otp_request_rate_limit(client):
    for _ in range(5):
        response = client.post("/api/v1/auth/otp/request", json={"phone": "9876543210"})
        assert response.status_code == 200
    blocked = client.post("/api/v1/auth/otp/request", json={"phone": "9876543210"})
    assert blocked.status_code == 429
    assert blocked.json()["error"]["code"] == "RATE_LIMITED"
    assert "Retry-After" in blocked.headers


def test_refresh_rotation_and_reuse_detection(client):
    _, _ = login(client, "9876543210")
    # Login again to get a fresh raw refresh token via OTP verify response.
    challenge = client.post("/api/v1/auth/otp/request", json={"phone": "9876543211"}).json()
    verify = client.post(
        "/api/v1/auth/otp/verify",
        json={"challenge_id": challenge["challenge_id"], "otp": "123456"},
    ).json()
    r1 = verify["refresh_token"]
    refreshed = client.post("/api/v1/auth/refresh", json={"refresh_token": r1})
    assert refreshed.status_code == 200
    r2 = refreshed.json()["refresh_token"]
    assert r2 != r1

    reuse = client.post("/api/v1/auth/refresh", json={"refresh_token": r1})
    assert reuse.status_code == 401
    assert reuse.json()["error"]["code"] == "SESSION_REVOKED"

    # Reuse detection revoked the whole family, including r2.
    family_revoked = client.post("/api/v1/auth/refresh", json={"refresh_token": r2})
    assert family_revoked.status_code == 401
    assert family_revoked.json()["error"]["code"] == "SESSION_REVOKED"


def test_logout_revokes_refresh_token(client):
    challenge = client.post("/api/v1/auth/otp/request", json={"phone": "9876543210"}).json()
    verify = client.post(
        "/api/v1/auth/otp/verify",
        json={"challenge_id": challenge["challenge_id"], "otp": "123456"},
    ).json()
    refresh_token = verify["refresh_token"]
    logout = client.post("/api/v1/auth/logout", json={"refresh_token": refresh_token})
    assert logout.status_code == 204
    refreshed = client.post("/api/v1/auth/refresh", json={"refresh_token": refresh_token})
    assert refreshed.status_code == 401
    assert refreshed.json()["error"]["code"] == "SESSION_REVOKED"


def test_protected_routes_require_valid_bearer(client):
    assert client.get("/api/v1/users/me").status_code == 401
    assert client.get("/api/v1/users/me", headers={"Authorization": "Bearer not-a-jwt"}).status_code == 401
    assert client.get("/api/v1/reports/mine").status_code == 401
