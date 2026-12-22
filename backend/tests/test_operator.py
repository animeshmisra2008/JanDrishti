from __future__ import annotations

from tests.helpers import (
    create_report,
    create_resolved_report,
    login,
    make_image_bytes,
    operator_headers,
    upload_media,
)


def test_operator_authorization_and_queue_filters(client):
    citizen, citizen_headers = login(client, "9876543210")
    report = create_report(client, citizen_headers, title="Overflowing garbage bin near Metro Gate 2")
    report2 = create_report(
        client,
        citizen_headers,
        title="Blocked storm drain on CMH Road",
        category="blocked_drain",
        description="Drain grate clogged with leaves and plastic.",
    )

    forbidden = client.get("/api/v1/operator/reports", headers=citizen_headers)
    assert forbidden.status_code == 403
    assert forbidden.json()["error"]["code"] == "FORBIDDEN"

    _, op_headers = operator_headers(client)
    queue = client.get("/api/v1/operator/reports", headers=op_headers)
    assert queue.status_code == 200
    body = queue.json()
    assert body["total"] == 2
    assert {item["id"] for item in body["items"]} == {report["id"], report2["id"]}
    assert body["items"][0]["distance_meters"] is None

    filtered_status = client.get("/api/v1/operator/reports", params={"status": "submitted"}, headers=op_headers)
    assert filtered_status.json()["total"] == 2
    filtered_cat = client.get("/api/v1/operator/reports", params={"category": "blocked_drain"}, headers=op_headers)
    assert [i["id"] for i in filtered_cat.json()["items"]] == [report2["id"]]
    searched = client.get("/api/v1/operator/reports", params={"q": "Metro Gate"}, headers=op_headers)
    assert [i["id"] for i in searched.json()["items"]] == [report["id"]]
    bad_status = client.get("/api/v1/operator/reports", params={"status": "nonsense"}, headers=op_headers)
    assert bad_status.status_code == 422

    summary = client.get("/api/v1/operator/summary", headers=op_headers)
    assert summary.status_code == 200
    s = summary.json()
    assert s["total"] == 2
    assert s["unassigned"] == 2
    assert s["awaiting_verification"] == 0
    assert s["by_status"]["submitted"] == 2
    assert s["by_status"]["verified"] == 0


def test_operator_transitions_and_validation(client):
    _, citizen_headers = login(client, "9876543210")
    report = create_report(client, citizen_headers)
    _, op_headers = operator_headers(client)
    rid = report["id"]

    # submitted -> in_progress is illegal
    r = client.patch(f"/api/v1/operator/reports/{rid}/status", headers=op_headers, json={"status": "in_progress"})
    assert r.status_code == 409
    assert r.json()["error"]["code"] == "INVALID_STATE_TRANSITION"

    # submitted -> in_review
    r = client.patch(f"/api/v1/operator/reports/{rid}/status", headers=op_headers, json={"status": "in_review"})
    assert r.status_code == 200
    assert r.json()["status"] == "in_review"
    assert r.json()["timeline"][-1]["note"]

    # in_review -> in_progress is illegal until assigned
    r = client.patch(f"/api/v1/operator/reports/{rid}/status", headers=op_headers, json={"status": "in_progress"})
    assert r.status_code == 409

    # assigned requires a team
    r = client.patch(f"/api/v1/operator/reports/{rid}/status", headers=op_headers, json={"status": "assigned"})
    assert r.status_code == 422
    r = client.patch(
        f"/api/v1/operator/reports/{rid}/status",
        headers=op_headers,
        json={"status": "assigned", "team": "Ward 80 Sanitation Team", "note": "Crew allotted."},
    )
    assert r.status_code == 200
    assert r.json()["status"] == "assigned"
    assert r.json()["assigned_team"] == "Ward 80 Sanitation Team"
    assert r.json()["timeline"][-1]["from_status"] == "in_review"

    # Progress update keeps status and adds a timeline note.
    r = client.post(
        f"/api/v1/operator/reports/{rid}/updates",
        headers=op_headers,
        json={"note": "Crew scheduled for tomorrow morning."},
    )
    assert r.status_code == 200
    assert r.json()["status"] == "assigned"
    last = r.json()["timeline"][-1]
    assert last["from_status"] == "assigned" and last["to_status"] == "assigned"
    assert last["actor_role"] == "operator"
    assert "tomorrow morning" in last["note"]

    # assigned -> in_progress
    r = client.patch(f"/api/v1/operator/reports/{rid}/status", headers=op_headers, json={"status": "in_progress"})
    assert r.status_code == 200
    assert r.json()["status"] == "in_progress"

    # Resolving requires an operator-uploaded resolution photo.
    no_media = client.post(
        f"/api/v1/operator/reports/{rid}/resolve",
        headers=op_headers,
        json={"resolution_media_id": "00000000-0000-0000-0000-000000000000", "note": "Done"},
    )
    assert no_media.status_code == 400
    assert no_media.json()["error"]["code"] == "INVALID_MEDIA"

    # Citizens cannot upload resolution media.
    citizen_upload = client.post(
        "/api/v1/media",
        headers=citizen_headers,
        files={"file": ("after.jpg", make_image_bytes((30, 150, 90)), "image/jpeg")},
        data={"kind": "resolution"},
    )
    assert citizen_upload.status_code == 403

    media = upload_media(client, op_headers, kind="resolution", content=make_image_bytes((30, 150, 90)))
    r = client.post(
        f"/api/v1/operator/reports/{rid}/resolve",
        headers=op_headers,
        json={"resolution_media_id": media["id"], "note": "Area cleared and disinfected."},
    )
    assert r.status_code == 200
    resolved = r.json()
    assert resolved["status"] == "resolved"
    assert resolved["status_label"] == "Awaiting your verification"
    assert resolved["resolution_photo"]["id"] == media["id"]
    assert resolved["resolution_note"] == "Area cleared and disinfected."
    assert resolved["resolved_at"] is not None
    assert resolved["can_verify"] is False  # operator is not the reporter

    # resolved is owned by citizen verification; operator cannot move it.
    r = client.patch(f"/api/v1/operator/reports/{rid}/status", headers=op_headers, json={"status": "in_review"})
    assert r.status_code == 409


def test_reject_requires_reason_and_blocks_support(client):
    _, citizen_headers = login(client, "9876543210")
    report = create_report(client, citizen_headers)
    _, op_headers = operator_headers(client)
    rid = report["id"]

    r = client.patch(f"/api/v1/operator/reports/{rid}/status", headers=op_headers, json={"status": "rejected"})
    assert r.status_code == 422
    r = client.patch(
        f"/api/v1/operator/reports/{rid}/status",
        headers=op_headers,
        json={"status": "rejected", "note": "Duplicate of an existing issue."},
    )
    assert r.status_code == 200
    assert r.json()["status"] == "rejected"
    assert r.json()["timeline"][-1]["note"] == "Duplicate of an existing issue."

    support = client.post(f"/api/v1/reports/{rid}/support", headers=citizen_headers)
    assert support.status_code == 409


def test_citizen_verification_accept_reopen_and_permissions(client):
    resolved, citizen, citizen_headers, op_headers = create_resolved_report(client)
    rid = resolved["id"]
    assert resolved["status"] == "resolved"

    # Non-reporters cannot verify, even with a valid account.
    _, other_headers = login(client, "9876543211")
    other = client.post(
        f"/api/v1/reports/{rid}/verification", headers=other_headers, json={"decision": "accept"}
    )
    assert other.status_code == 403

    # Reporter sees verification controls.
    detail = client.get(f"/api/v1/reports/{rid}", headers=citizen_headers)
    assert detail.status_code == 200
    data = detail.json()
    assert data["is_reporter"] is True
    assert data["can_verify"] is True
    assert data["resolution_photo"]
    assert data["photos"]

    # Reopen requires a reason.
    no_reason = client.post(
        f"/api/v1/reports/{rid}/verification", headers=citizen_headers, json={"decision": "reopen"}
    )
    assert no_reason.status_code == 422

    reopened = client.post(
        f"/api/v1/reports/{rid}/verification",
        headers=citizen_headers,
        json={"decision": "reopen", "note": "Garbage is still visible behind the bin."},
    )
    assert reopened.status_code == 200
    body = reopened.json()
    assert body["status"] == "reopened"
    assert body["can_verify"] is False
    assert body["verification"]["decision"] == "reopened"
    assert body["verification"]["note"] == "Garbage is still visible behind the bin."
    assert body["timeline"][-1]["to_status"] == "reopened"
    assert body["timeline"][-1]["actor_role"] == "citizen"
    assert body["timeline"][-1]["note"] == "Garbage is still visible behind the bin."

    # Operator can reassign a reopened report and resolve again.
    r = client.patch(
        f"/api/v1/operator/reports/{rid}/status",
        headers=op_headers,
        json={"status": "assigned", "team": "Ward 80 Sanitation Team"},
    )
    assert r.status_code == 200
    r = client.patch(f"/api/v1/operator/reports/{rid}/status", headers=op_headers, json={"status": "in_progress"})
    assert r.status_code == 200
    media = upload_media(client, op_headers, kind="resolution", content=make_image_bytes((20, 140, 100)))
    r = client.post(
        f"/api/v1/operator/reports/{rid}/resolve",
        headers=op_headers,
        json={"resolution_media_id": media["id"], "note": "Second clean-up completed."},
    )
    assert r.status_code == 200

    accepted = client.post(
        f"/api/v1/reports/{rid}/verification",
        headers=citizen_headers,
        json={"decision": "accept"},
    )
    assert accepted.status_code == 200
    body = accepted.json()
    assert body["status"] == "verified"
    assert body["status_label"] == "Fixed"
    assert body["verified_at"] is not None
    assert body["can_verify"] is False
    assert body["verification"]["decision"] == "accepted"
    assert body["timeline"][-1]["to_status"] == "verified"

    # Terminal state cannot be verified again.
    again = client.post(
        f"/api/v1/reports/{rid}/verification", headers=citizen_headers, json={"decision": "accept"}
    )
    assert again.status_code == 409
    assert again.json()["error"]["code"] == "INVALID_STATE_TRANSITION"

    # Operator detail endpoint is available.
    op_detail = client.get(f"/api/v1/operator/reports/{rid}", headers=op_headers)
    assert op_detail.status_code == 200
    assert op_detail.json()["status"] == "verified"
