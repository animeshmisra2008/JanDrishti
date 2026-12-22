"""Deterministic local locality search and reverse lookup (no AI, no paid API)."""

from __future__ import annotations

from app.data.localities import LOCALITIES
from app.repositories.spatial import haversine_meters

REVERSE_MAX_METERS = 25_000.0


def search_localities(query: str, limit: int = 8) -> list[dict]:
    raw = (query or "").strip()
    if len(raw) < 2:
        return []
    segments = [seg.strip().lower() for seg in raw.split(",") if seg.strip()]
    if not segments:
        return []
    if not any(len(seg) >= 2 for seg in segments):
        return []
    results: list[dict] = []
    for item in LOCALITIES:
        haystack = " ".join([item["locality"], item["ward"], *item["aliases"]]).lower()
        if all(seg in haystack for seg in segments):
            results.append(
                {
                    "label": f"{item['locality']}, {item['ward']}",
                    "locality": item["locality"],
                    "ward": item["ward"],
                    "latitude": item["latitude"],
                    "longitude": item["longitude"],
                }
            )
        if len(results) >= limit:
            break
    return results


def nearest_locality(lat: float, lng: float) -> tuple[dict | None, float | None]:
    best: dict | None = None
    best_distance: float | None = None
    for item in LOCALITIES:
        distance = haversine_meters(lat, lng, item["latitude"], item["longitude"])
        if best_distance is None or distance < best_distance:
            best = item
            best_distance = distance
    if best is None or best_distance is None or best_distance > REVERSE_MAX_METERS:
        return None, None
    return best, best_distance


def reverse_geocode(lat: float, lng: float) -> dict:
    item, distance = nearest_locality(lat, lng)
    if item is None:
        return {
            "address_text": "",
            "locality": None,
            "ward": None,
            "landmark_hint": None,
            "latitude": lat,
            "longitude": lng,
            "fallback_used": True,
        }
    return {
        "address_text": f"{item['locality']}, {item['ward']}",
        "locality": item["locality"],
        "ward": item["ward"],
        "landmark_hint": None,
        "latitude": lat,
        "longitude": lng,
        "fallback_used": False,
    }


def ward_for(lat: float, lng: float) -> str | None:
    item, _ = nearest_locality(lat, lng)
    return item["ward"] if item else None
