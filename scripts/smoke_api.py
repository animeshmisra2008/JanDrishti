"""End-to-end smoke check against a running JanDrishti backend.

Usage (from repo root, with backend dev dependencies installed):
    python scripts/smoke_api.py
    python scripts/smoke_api.py --base-url http://localhost:8000

Requires seeded demo data and OTP_DEV_MODE=true for the operator login step.
"""

from __future__ import annotations

import argparse
import os
import sys

import httpx


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument(
        "--base-url",
        default=os.environ.get("JANDRISHTI_BASE_URL", "http://localhost:8000"),
    )
    args = parser.parse_args()
    base = args.base_url.rstrip("/")
    checks: list[tuple[str, bool, str]] = []

    with httpx.Client(base_url=base, timeout=20) as client:
        health = client.get("/health")
        checks.append(("health", health.status_code == 200, health.text[:120]))

        config = client.get("/api/v1/config")
        body = config.json() if config.status_code == 200 else {}
        checks.append(
            (
                "config",
                config.status_code == 200
                and len(body.get("categories", [])) == 6
                and len(body.get("statuses", [])) == 8,
                f"categories={len(body.get('categories', []))} statuses={len(body.get('statuses', []))}",
            )
        )

        nearby = client.get(
            "/api/v1/reports/nearby",
            params={"lat": 12.9784, "lng": 77.6408, "radius_m": 3000},
        )
        nearby_body = nearby.json() if nearby.status_code == 200 else {}
        checks.append(
            (
                "nearby demo reports",
                nearby.status_code == 200 and nearby_body.get("total", 0) >= 1,
                f"total={nearby_body.get('total')}",
            )
        )

        toilets = client.get("/api/v1/toilets", params={"lat": 12.9784, "lng": 77.6408})
        toilets_body = toilets.json() if toilets.status_code == 200 else {}
        checks.append(
            (
                "public toilets",
                toilets.status_code == 200 and toilets_body.get("total", 0) >= 1,
                f"total={toilets_body.get('total')}",
            )
        )

        otp = client.post("/api/v1/auth/otp/request", json={"phone": "9000000001"})
        otp_body = otp.json() if otp.status_code == 200 else {}
        dev_otp = otp_body.get("dev_otp")
        if otp.status_code != 200 or not dev_otp:
            checks.append(
                (
                    "operator dev login",
                    False,
                    "OTP_DEV_MODE must be true and the backend reachable",
                )
            )
        else:
            verify = client.post(
                "/api/v1/auth/otp/verify",
                json={"challenge_id": otp_body["challenge_id"], "otp": dev_otp},
            )
            auth = verify.json() if verify.status_code == 200 else {}
            headers = {"Authorization": f"Bearer {auth.get('access_token', '')}"}
            summary = client.get("/api/v1/operator/summary", headers=headers)
            queue = client.get("/api/v1/operator/reports", headers=headers)
            checks.append(
                (
                    "operator login + queue",
                    verify.status_code == 200
                    and auth.get("user", {}).get("role") == "operator"
                    and summary.status_code == 200
                    and queue.status_code == 200,
                    f"queue_total={queue.json().get('total') if queue.status_code == 200 else 'n/a'}",
                )
            )

    failed = 0
    for name, ok, detail in checks:
        print(f"[{'PASS' if ok else 'FAIL'}] {name}: {detail}")
        failed += 0 if ok else 1
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
