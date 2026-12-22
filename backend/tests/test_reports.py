from __future__ import annotations

import uuid
from datetime import timedelta

from tests.helpers import (
    DEFAULT_LAT,
    DEFAULT_LNG,
    create_report,
    login,
    make_image_bytes,
    upload_media,
)


def test_create_report_requires_auth_and_idempotency_key(client, db):
    media_bytes = make_image_bytes()
    # Guests cannot upload media.
    upload = client.post(
        "/api/v1/media",
        files={"file": ("photo.jpg", media_bytes, "image/jpeg")},
        data={"kind": "issue"},
    )
    assert upload.status_code == 401

    _, headers = login(client, "9876543210")
    media = upload_media(client, headers)
    payload = {
        "category": "overflowing_bin",
        "title": "Overflowing garbage bin near bus stop",
        "description": "The bin is full and waste is spilling onto the footpath.",
        "landmark": "Near bus stop",
        "address_text": "12th Main Rd, Indiranagar",
        "latitude": DEFAULT_LAT,
        "longitude": DEFAULT_LNG,
        "media_ids": [media["id"]],
    }
    missing_key = client.post("/api/v1/reports", headers=headers, json=payload)
    assert missing_key.status_code == 422

    # Unauthenticated create with key is rejected.
    unauth = client.post(
        "/api/v1/reports",
        headers={"Idempotency-Key": f"idem-{uuid.uuid4().hex}"},
        json=payload,
    )
    assert unauth.status_code == 401


def test_create_report_idempotency_replays_and_detects_mismatch(client):
    _, headers = login(client, "9876543210")
    media = upload_media(client, headers)
    payload = {
        "category": "overflowing_bin",
        "title": "Overflowing garbage bin near bus stop",
        "description": "The bin is full and waste is spilling onto the footpath.",
        "landmark": "Near bus stop",
        "address_text": "12th Main Rd, Indiranagar",
        "latitude": DEFAULT_LAT,
        "longitude": DEFAULT_LNG,
        "media_ids": [media["id"]],
    }
    key = f"idem-{uuid.uuid4().hex}"
    first = client.post("/api/v1/reports", headers={**headers, "Idempotency-Key": key}, json=payload)
    assert first.status_code == 201, first.text
    report = first.json()
    assert report["tracking_code"].startswith("JD-")
    assert report["status"] == "submitted"
    assert report["status_label"] == "Open"
    assert report["category_label"] == "Overflowing garbage bin"
    assert report["ward"] == "Ward 80"
    assert report["photos"][0]["url"].startswith("/api/v1/media/")
    # No AI fields exist in the report payload.
    assert not any(k.startswith("ai_") for k in report.keys())
    assert len(report["timeline"]) == 1
    assert report["timeline"][0]["to_status"] == "submitted"
    assert report["timeline"][0]["actor_role"] == "citizen"
    assert report["is_reporter"] is True
    assert report["can_verify"] is False

    replay = client.post("/api/v1/reports", headers={**headers, "Idempotency-Key": key}, json=payload)
    assert replay.status_code == 201
    assert replay.json()["id"] == report["id"]
    assert replay.json()["tracking_code"] == report["tracking_code"]

    changed = {**payload, "title": "Different title for the same key"}
    conflict = client.post("/api/v1/reports", headers={**headers, "Idempotency-Key": key}, json=changed)
    assert conflict.status_code == 409
    assert conflict.json()["error"]["code"] == "IDEMPOTENCY_KEY_REUSED"

    mine = client.get("/api/v1/reports/mine", headers=headers)
    assert mine.status_code == 200
    assert mine.json()["total"] == 1


def test_idempotency_key_expires_after_seven_days(client):
    from app.core.database import SessionLocal
    from app.core.security import utcnow
    from app.models import IdempotencyKey

    _, headers = login(client, "9876543210")
    media = upload_media(client, headers)
    payload = {
        "category": "overflowing_bin",
        "title": "Overflowing garbage bin near bus stop",
        "description": "The bin is full and waste is spilling onto the footpath.",
        "landmark": "Near bus stop",
        "address_text": "12th Main Rd, Indiranagar",
        "latitude": DEFAULT_LAT,
        "longitude": DEFAULT_LNG,
        "media_ids": [media["id"]],
    }
    key = f"idem-{uuid.uuid4().hex}"
    first = client.post("/api/v1/reports", headers={**headers, "Idempotency-Key": key}, json=payload)
    assert first.status_code == 201

    session = SessionLocal()
    try:
        # Locate by key (scoped lookup).
        from sqlalchemy import select

        stored = session.scalar(select(IdempotencyKey).where(IdempotencyKey.key == key))
        assert stored is not None
        stored.created_at = utcnow() - timedelta(days=8)
        session.commit()
    finally:
        session.close()

    media2 = upload_media(client, headers)
    second = client.post(
        "/api/v1/reports",
        headers={**headers, "Idempotency-Key": key},
        json={**payload, "title": "Overflowing garbage bin near park gate", "media_ids": [media2["id"]]},
    )
    assert second.status_code == 201, second.text
    assert second.json()["id"] != first.json()["id"]


def test_zero_report_user_gets_safe_empty_state(client):
    _, headers = login(client, "9876543210")
    mine = client.get("/api/v1/reports/mine", headers=headers)
    assert mine.status_code == 200
    assert mine.json() == {"items": [], "total": 0}


def test_create_report_validation_and_media_ownership(client):
    _, headers = login(client, "9876543210")
    _, other_headers = login(client, "9876543211")
    other_media = upload_media(client, other_headers)
    base = {
        "category": "overflowing_bin",
        "title": "Overflowing garbage bin near bus stop",
        "description": "The bin is full and waste is spilling onto the footpath.",
        "address_text": "12th Main Rd, Indiranagar",
        "latitude": DEFAULT_LAT,
        "longitude": DEFAULT_LNG,
        "media_ids": [other_media["id"]],
    }
    stolen = client.post(
        "/api/v1/reports",
        headers={**headers, "Idempotency-Key": f"idem-{uuid.uuid4().hex}"},
        json=base,
    )
    assert stolen.status_code == 400
    assert stolen.json()["error"]["code"] == "INVALID_MEDIA"

    too_short = client.post(
        "/api/v1/reports",
        headers={**headers, "Idempotency-Key": f"idem-{uuid.uuid4().hex}"},
        json={**base, "title": "Bad"},
    )
    assert too_short.status_code == 422
    assert too_short.json()["error"]["code"] == "VALIDATION_ERROR"

    bad_category = client.post(
        "/api/v1/reports",
        headers={**headers, "Idempotency-Key": f"idem-{uuid.uuid4().hex}"},
        json={**base, "category": "ai_classified"},
    )
    assert bad_category.status_code == 422


def test_guest_nearby_discovery_and_distance_filtering(client):
    _, headers_a = login(client, "9876543210")
    report_near = create_report(client, headers_a, title="Overflowing bin near bus stop", lat=12.9789, lng=77.6415)
    report_far = create_report(
        client, headers_a, title="Garbage pile at park corner", lat=12.9807, lng=77.6439, category="illegal_dumping"
    )

    # Guest can browse with no Authorization header.
    response = client.get(
        "/api/v1/reports/nearby",
        params={"lat": DEFAULT_LAT, "lng": DEFAULT_LNG, "radius_m": 500},
    )
    assert response.status_code == 200
    body = response.json()
    assert body["radius_m"] == 500
    assert body["total"] == 2
    ids = [item["id"] for item in body["items"]]
    assert ids == [report_near["id"], report_far["id"]]  # sorted by distance
    assert body["items"][0]["distance_meters"] < body["items"][1]["distance_meters"]
    assert body["items"][0]["has_supported"] is False
    assert body["items"][0]["primary_image_url"]

    small = client.get(
        "/api/v1/reports/nearby",
        params={"lat": DEFAULT_LAT, "lng": DEFAULT_LNG, "radius_m": 100},
    )
    assert [item["id"] for item in small.json()["items"]] == [report_near["id"]]

    category = client.get(
        "/api/v1/reports/nearby",
        params={"lat": DEFAULT_LAT, "lng": DEFAULT_LNG, "radius_m": 500, "category": "illegal_dumping"},
    )
    assert [item["id"] for item in category.json()["items"]] == [report_far["id"]]

    # Invalid status filter rejected.
    bad = client.get(
        "/api/v1/reports/nearby",
        params={"lat": DEFAULT_LAT, "lng": DEFAULT_LNG, "status": "made_up"},
    )
    assert bad.status_code == 422

    # Guest opening detail works; no PII fields exposed.
    detail = client.get(f"/api/v1/reports/{report_near['id']}")
    assert detail.status_code == 200
    data = detail.json()
    assert data["is_reporter"] is False
    assert data["can_verify"] is False
    assert "phone" not in detail.text
    assert "9876543210" not in detail.text


def test_deterministic_duplicate_candidates(client):
    _, headers = login(client, "9876543210")
    existing = create_report(
        client,
        headers,
        title="Overflowing garbage bin near Metro Gate 2",
        description="Green municipal bin full of plastic waste near the metro gate.",
        category="overflowing_bin",
        lat=12.9789,
        lng=77.6415,
    )
    # Unauthenticated duplicate lookup is allowed.
    nearby = client.get(
        "/api/v1/reports/duplicates",
        params={
            "lat": 12.9792,
            "lng": 77.6415,
            "radius_m": 150,
            "category": "overflowing_bin",
            "title": "Overflowing bin with plastic waste",
            "description": "Plastic waste overflowing near metro gate",
        },
    )
    assert nearby.status_code == 200
    candidates = nearby.json()["candidates"]
    assert len(candidates) == 1
    candidate = candidates[0]
    assert candidate["report_id"] == existing["id"]
    assert candidate["distance_meters"] < 60
    assert "Same category" in candidate["reason"]
    assert "m away" in candidate["reason"]
    assert "shared keyword" in candidate["reason"]

    different_category = client.get(
        "/api/v1/reports/duplicates",
        params={"lat": 12.9792, "lng": 77.6415, "radius_m": 150, "category": "road_damage"},
    )
    assert different_category.json()["candidates"] == []

    outside_radius = client.get(
        "/api/v1/reports/duplicates",
        params={"lat": 12.9792, "lng": 77.6415, "radius_m": 20, "category": "overflowing_bin"},
    )
    assert outside_radius.json()["candidates"] == []


def test_support_toggle_is_idempotent_and_scoped(client):
    _, headers_a = login(client, "9876543210")
    report = create_report(client, headers_a)

    guest = client.post(f"/api/v1/reports/{report['id']}/support")
    assert guest.status_code == 401

    _, headers_b = login(client, "9876543211")
    first = client.post(f"/api/v1/reports/{report['id']}/support", headers=headers_b)
    assert first.status_code == 200
    assert first.json() == {"report_id": report["id"], "supported": True, "support_count": 1}
    again = client.post(f"/api/v1/reports/{report['id']}/support", headers=headers_b)
    assert again.json()["support_count"] == 1

    detail = client.get(f"/api/v1/reports/{report['id']}", headers=headers_b)
    assert detail.json()["has_supported"] is True
    assert detail.json()["support_count"] == 1
    detail_guest = client.get(f"/api/v1/reports/{report['id']}")
    assert detail_guest.json()["has_supported"] is False

    removed = client.delete(f"/api/v1/reports/{report['id']}/support", headers=headers_b)
    assert removed.status_code == 200
    assert removed.json() == {"report_id": report["id"], "supported": False, "support_count": 0}
    removed_again = client.delete(f"/api/v1/reports/{report['id']}/support", headers=headers_b)
    assert removed_again.json()["support_count"] == 0
