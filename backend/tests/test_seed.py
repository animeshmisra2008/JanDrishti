from __future__ import annotations

from sqlalchemy import func, select

from app.core.database import SessionLocal
from app.models import PublicToilet, Report, ReportMedia
from app.seed import seed
from tests.helpers import login


def test_seed_is_idempotent_and_seed_data_works_end_to_end(client):
    seed()
    seed()  # running twice must not duplicate rows

    session = SessionLocal()
    try:
        assert session.scalar(select(func.count()).select_from(Report)) == 6
        assert session.scalar(select(func.count()).select_from(PublicToilet)) == 5
        media_count = session.scalar(select(func.count()).select_from(ReportMedia))
        assert media_count == 8  # 6 issue photos + 2 resolution photos
    finally:
        session.close()

    # Seeded citizen can log in and see reports.
    _, citizen_headers = login(client, "9876543210")
    mine = client.get("/api/v1/reports/mine", headers=citizen_headers)
    assert mine.status_code == 200
    assert mine.json()["total"] == 2

    # Nearby discovery as a guest.
    nearby = client.get(
        "/api/v1/reports/nearby", params={"lat": 12.9784, "lng": 77.6408, "radius_m": 3000}
    )
    assert nearby.status_code == 200
    assert nearby.json()["total"] == 6
    assert nearby.json()["items"][0]["primary_image_url"].startswith("/api/v1/media/")

    # Seeded operator can log in and see the queue.
    _, op_headers = login(client, "9000000001")
    queue = client.get("/api/v1/operator/reports", headers=op_headers)
    assert queue.status_code == 200
    assert queue.json()["total"] == 6

    # Seeded public toilets work with images.
    toilets = client.get("/api/v1/toilets", params={"lat": 12.9784, "lng": 77.6408, "radius_m": 5000})
    assert toilets.status_code == 200
    assert toilets.json()["total"] == 5
    image = client.get(toilets.json()["items"][0]["image_url"])
    assert image.status_code == 200

    # The resolved demo report is awaiting citizen verification for Ananya.
    resolved = next(i for i in nearby.json()["items"] if i["tracking_code"] == "JD-DEMO05")
    detail = client.get(f"/api/v1/reports/{resolved['id']}", headers=citizen_headers)
    assert detail.status_code == 200
    assert detail.json()["can_verify"] is True
    assert detail.json()["resolution_photo"] is not None
