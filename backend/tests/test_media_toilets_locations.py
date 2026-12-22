from __future__ import annotations

import uuid

from tests.conftest import TEST_MEDIA_ROOT
from tests.helpers import make_image_bytes, upload_media


def test_media_upload_validation_and_serving(client):
    from tests.helpers import login

    _, headers = login(client, "9876543210")

    # Non-image bytes are rejected by decoding, not filename.
    bad = client.post(
        "/api/v1/media",
        headers=headers,
        files={"file": ("photo.jpg", b"this is not an image", "image/jpeg")},
        data={"kind": "issue"},
    )
    assert bad.status_code == 415
    assert bad.json()["error"]["code"] == "UNSUPPORTED_MEDIA_TYPE"

    # Too small dimensions are rejected.
    tiny = client.post(
        "/api/v1/media",
        headers=headers,
        files={"file": ("tiny.png", make_image_bytes((10, 10, 10), size=(32, 32), fmt="PNG"), "image/png")},
        data={"kind": "issue"},
    )
    assert tiny.status_code == 422
    assert tiny.json()["error"]["code"] == "IMAGE_TOO_SMALL"

    # Oversized payload rejected before decoding.
    oversized = client.post(
        "/api/v1/media",
        headers=headers,
        files={"file": ("big.jpg", b"x" * (5 * 1024 * 1024 + 10), "image/jpeg")},
        data={"kind": "issue"},
    )
    assert oversized.status_code == 413
    assert oversized.json()["error"]["code"] == "FILE_TOO_LARGE"

    # Valid upload is re-encoded to JPEG and served publicly.
    uploaded = upload_media(client, headers, content=make_image_bytes((200, 120, 40), size=(640, 480), fmt="PNG"))
    assert uploaded["mime_type"] == "image/jpeg"
    assert uploaded["width"] == 640
    assert uploaded["height"] == 480
    assert uploaded["url"] == f"/api/v1/media/{uploaded['id']}"

    served = client.get(uploaded["url"])
    assert served.status_code == 200
    assert served.headers["content-type"] == "image/jpeg"
    assert served.headers["x-content-type-options"] == "nosniff"
    assert served.content[:2] == b"\xff\xd8"  # JPEG magic bytes

    missing = client.get(f"/api/v1/media/{uuid.uuid4()}")
    assert missing.status_code == 404
    assert missing.json()["error"]["code"] == "MEDIA_NOT_FOUND"

    files = list(TEST_MEDIA_ROOT.rglob("*.jpg"))
    assert files, "media file should be persisted on local disk"


def test_locations_search_and_reverse_are_deterministic(client):
    # Short comma-separated segments are accepted.
    search = client.get("/api/v1/locations/search", params={"q": "Indiranagar, Ward 80"})
    assert search.status_code == 200
    results = search.json()["results"]
    assert results and results[0]["locality"] == "Indiranagar"
    assert results[0]["ward"] == "Ward 80"

    short = client.get("/api/v1/locations/search", params={"q": "ind"})
    assert short.status_code == 200
    assert any(r["locality"] == "Indiranagar" for r in short.json()["results"])

    typical = client.get("/api/v1/locations/search", params={"q": "12th Main, Indiranagar"})
    assert typical.status_code == 200
    assert typical.json()["results"]

    reverse = client.get("/api/v1/locations/reverse", params={"lat": 12.9784, "lng": 77.6408})
    assert reverse.status_code == 200
    body = reverse.json()
    assert "Indiranagar" in body["address_text"]
    assert body["ward"] == "Ward 80"
    assert body["fallback_used"] is False

    # Ocean coordinates fall back gracefully.
    fallback = client.get("/api/v1/locations/reverse", params={"lat": 0, "lng": 0})
    assert fallback.status_code == 200
    assert fallback.json()["fallback_used"] is True
    assert fallback.json()["address_text"] == ""


def test_public_toilets_filters_sorting_and_empty_radius(client, db):
    from app.models import PublicToilet

    db.add_all(
        [
            PublicToilet(
                name="Metro Sulabh",
                address="CMH Road",
                ward="Ward 80",
                latitude=12.9789,
                longitude=77.6412,
                category="public",
                is_free=True,
                is_accessible=True,
                has_women_section=True,
                is_operational=True,
                open_hours="5:30 AM – 10:30 PM",
                amenities=["Running water", "Wheelchair ramp"],
                image_url="/static/seed/toilet_metro.jpg",
            ),
            PublicToilet(
                name="Market Paid Toilet",
                address="Market Road",
                ward="Ward 80",
                latitude=12.9769,
                longitude=77.6402,
                category="community",
                is_free=False,
                is_accessible=False,
                has_women_section=True,
                is_operational=True,
                open_hours="6:00 AM – 9:00 PM",
                amenities=["Attendant on duty"],
            ),
            PublicToilet(
                name="Closed Facility",
                address="Nearby lane",
                ward="Ward 80",
                latitude=12.9784,
                longitude=77.6409,
                category="public",
                is_free=True,
                is_accessible=True,
                has_women_section=True,
                is_operational=False,
                open_hours="Closed",
                amenities=[],
            ),
        ]
    )
    db.commit()

    all_toilets = client.get("/api/v1/toilets", params={"lat": 12.9784, "lng": 77.6408, "radius_m": 2000})
    assert all_toilets.status_code == 200
    body = all_toilets.json()
    assert body["total"] == 2  # non-operational excluded
    assert [t["name"] for t in body["items"]] == ["Metro Sulabh", "Market Paid Toilet"]
    assert body["items"][0]["distance_meters"] < body["items"][1]["distance_meters"]

    free = client.get("/api/v1/toilets", params={"lat": 12.9784, "lng": 77.6408, "free": "true"})
    assert [t["name"] for t in free.json()["items"]] == ["Metro Sulabh"]

    accessible = client.get("/api/v1/toilets", params={"lat": 12.9784, "lng": 77.6408, "accessible": "true"})
    assert [t["name"] for t in accessible.json()["items"]] == ["Metro Sulabh"]

    # Empty radius gives a clean empty list (UI offers Expand Radius).
    empty = client.get("/api/v1/toilets", params={"lat": 12.9784, "lng": 77.6408, "radius_m": 50})
    assert empty.status_code == 200
    assert empty.json()["items"] == []
    assert empty.json()["total"] == 0

    far = client.get("/api/v1/toilets", params={"lat": 13.0, "lng": 77.7, "radius_m": 2000})
    assert far.status_code == 200
    assert far.json()["total"] == 0


def test_otp_dev_otp_is_hidden_when_disabled(client, monkeypatch):
    from app.core.config import settings

    monkeypatch.setattr(settings, "otp_dev_mode", False)
    response = client.post("/api/v1/auth/otp/request", json={"phone": "9876543210"})
    assert response.status_code == 200
    assert "dev_otp" not in response.json()
