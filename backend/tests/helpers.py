from __future__ import annotations

import io
import uuid

from PIL import Image
from sqlalchemy import select

from app.core.database import SessionLocal
from app.models import User

DEFAULT_LAT = 12.9784
DEFAULT_LNG = 77.6408


def make_image_bytes(color=(220, 80, 50), size=(800, 600), fmt="JPEG") -> bytes:
    image = Image.new("RGB", size, color)
    buffer = io.BytesIO()
    image.save(buffer, format=fmt)
    return buffer.getvalue()


def login(client, phone: str = "9876543210") -> tuple[dict, dict]:
    response = client.post("/api/v1/auth/otp/request", json={"phone": phone})
    assert response.status_code == 200, response.text
    challenge = response.json()
    verify = client.post(
        "/api/v1/auth/otp/verify",
        json={"challenge_id": challenge["challenge_id"], "otp": challenge["dev_otp"]},
    )
    assert verify.status_code == 200, verify.text
    data = verify.json()
    return data, {"Authorization": f"Bearer {data['access_token']}"}


def promote_to_operator(phone: str) -> None:
    session = SessionLocal()
    try:
        user = session.scalar(select(User).where(User.phone == f"+91{phone[-10:]}"))
        assert user is not None
        user.role = "operator"
        session.commit()
    finally:
        session.close()


def operator_headers(client, phone: str = "9000000001") -> tuple[dict, dict]:
    data, headers = login(client, phone)
    promote_to_operator(phone)
    return data, headers


def upload_media(client, headers: dict, kind: str = "issue", content: bytes | None = None) -> dict:
    files = {"file": ("photo.jpg", content or make_image_bytes(), "image/jpeg")}
    response = client.post(
        "/api/v1/media", headers=headers, files=files, data={"kind": kind}
    )
    assert response.status_code == 201, response.text
    return response.json()


def create_report(
    client,
    headers: dict,
    *,
    title: str = "Overflowing garbage bin near bus stop",
    description: str = "The municipal bin is overflowing onto the footpath near the bus stop.",
    category: str = "overflowing_bin",
    lat: float = DEFAULT_LAT,
    lng: float = DEFAULT_LNG,
    idempotency_key: str | None = None,
    media_ids: list[str] | None = None,
    address_text: str = "12th Main Rd, Indiranagar",
) -> dict:
    if media_ids is None:
        media = upload_media(client, headers)
        media_ids = [media["id"]]
    key = idempotency_key or f"idem-{uuid.uuid4().hex}"
    payload = {
        "category": category,
        "title": title,
        "description": description,
        "landmark": "Near bus stop",
        "address_text": address_text,
        "latitude": lat,
        "longitude": lng,
        "media_ids": media_ids,
    }
    response = client.post(
        "/api/v1/reports",
        headers={**headers, "Idempotency-Key": key},
        json=payload,
    )
    assert response.status_code == 201, response.text
    return response.json()


def create_resolved_report(client) -> tuple[dict, dict, dict, dict]:
    """Create citizen report, resolve as operator. Returns (report, citizen, citizen_headers, operator_headers)."""
    citizen, citizen_headers = login(client, "9876543210")
    report = create_report(client, citizen_headers)
    _, operator_headers_ = operator_headers(client)
    r = client.patch(
        f"/api/v1/operator/reports/{report['id']}/status",
        headers=operator_headers_,
        json={"status": "assigned", "team": "Ward 80 Sanitation Team"},
    )
    assert r.status_code == 200, r.text
    r = client.patch(
        f"/api/v1/operator/reports/{report['id']}/status",
        headers=operator_headers_,
        json={"status": "in_progress", "note": "Crew dispatched."},
    )
    assert r.status_code == 200, r.text
    media = upload_media(client, operator_headers_, kind="resolution", content=make_image_bytes((40, 160, 100)))
    r = client.post(
        f"/api/v1/operator/reports/{report['id']}/resolve",
        headers=operator_headers_,
        json={"resolution_media_id": media["id"], "note": "Area cleared and disinfected."},
    )
    assert r.status_code == 200, r.text
    return r.json(), citizen, citizen_headers, operator_headers_
