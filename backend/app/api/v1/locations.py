from __future__ import annotations

from fastapi import APIRouter, Query

from app.schemas import LocationSearchOut, LocationResult, ReverseGeocodeOut
from app.services import geo

router = APIRouter(prefix="/locations", tags=["locations"])


@router.get("/search", response_model=LocationSearchOut)
def search(
    q: str = Query(..., min_length=2, max_length=120),
    limit: int = Query(8, ge=1, le=20),
) -> LocationSearchOut:
    results = geo.search_localities(q, limit=limit)
    return LocationSearchOut(results=[LocationResult(**r) for r in results])


@router.get("/reverse", response_model=ReverseGeocodeOut)
def reverse(
    lat: float = Query(..., ge=-90, le=90),
    lng: float = Query(..., ge=-180, le=180),
) -> ReverseGeocodeOut:
    return ReverseGeocodeOut(**geo.reverse_geocode(lat, lng))
