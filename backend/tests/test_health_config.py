from __future__ import annotations


def test_health_ok(client):
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok", "database": "ok", "version": "0.1.0"}


def test_root_metadata(client):
    response = client.get("/")
    assert response.status_code == 200
    assert response.json()["name"] == "JanDrishti API"


def test_config_exposes_deterministic_catalogues(client):
    response = client.get("/api/v1/config")
    assert response.status_code == 200
    data = response.json()
    assert data["app_name"] == "JanDrishti"
    assert [c["id"] for c in data["categories"]] == [
        "overflowing_bin",
        "blocked_drain",
        "illegal_dumping",
        "road_damage",
        "public_toilet",
        "other",
    ]
    assert len(data["statuses"]) == 8
    assert len(data["languages"]) == 10
    assert "hi" in [lang["code"] for lang in data["languages"]]
    assert data["max_image_bytes"] == 5 * 1024 * 1024
    # No AI-related configuration keys exist.
    assert "ai" not in str(data.keys()).lower()


def test_unknown_route_uses_error_envelope_with_request_id(client):
    response = client.get("/api/v1/does-not-exist")
    assert response.status_code == 404
    body = response.json()
    assert body["error"]["code"] == "NOT_FOUND"
    assert body["error"]["request_id"].startswith("req_")
    assert response.headers["X-Request-ID"] == body["error"]["request_id"]
    assert response.headers["X-Content-Type-Options"] == "nosniff"


def test_logging_redacts_sensitive_values():
    from app.core.logging import redact_text

    raw = (
        "Authorization: Bearer abc.def.ghi phone=+919876543210 email=a@b.co "
        "otp=123456 latitude=12.9784 refresh_token=secretvalue"
    )
    cleaned = redact_text(raw)
    for secret in ["abc.def.ghi", "9876543210", "a@b.co", "otp=123456", "12.9784", "secretvalue"]:
        assert secret not in cleaned
    assert "[REDACTED]" in cleaned


def test_validation_error_envelope(client):
    response = client.post("/api/v1/auth/otp/request", json={})
    assert response.status_code == 422
    body = response.json()
    assert body["error"]["code"] == "VALIDATION_ERROR"
    assert body["error"]["details"][0]["field"] == "phone"
