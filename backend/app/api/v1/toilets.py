from __future__ import annotations

from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.data.constants import DEFAULT_RADIUS_M, MAX_RADIUS_M
from app.repositories.toilets import find_nearby_toilets
from app.schemas import ToiletListOut, ToiletOut

router = APIRouter(prefix="/toilets", tags=["toilets"])


@router.get("", response_model=ToiletListOut)
def list_toilets(
    lat: float = Query(..., ge=-90, le=90),
    lng: float = Query(..., ge=-180, le=180),
    radius_m: int = Query(DEFAULT_RADIUS_M, ge=50, le=MAX_RADIUS_M),
    free: bool | None = Query(None),
    accessible: bool | None = Query(None),
    women: bool | None = Query(None),
    limit: int = Query(50, ge=1, le=50),
    db: Session = Depends(get_db),
) -> ToiletListOut:
    result = find_nearby_toilets(
        db,
        lat=lat,
        lng=lng,
        radius_m=radius_m,
        free=free,
        accessible=accessible,
        women=women,
        limit=limit,
    )
    items = [
        ToiletOut(
            id=toilet.id,
            name=toilet.name,
            address=toilet.address,
            ward=toilet.ward,
            latitude=toilet.latitude,
            longitude=toilet.longitude,
            distance_meters=round(result.distances.get(toilet.id, 0.0), 1),
            category=toilet.category,
            is_free=toilet.is_free,
            is_accessible=toilet.is_accessible,
            has_women_section=toilet.has_women_section,
            is_operational=toilet.is_operational,
            open_hours=toilet.open_hours,
            amenities=list(toilet.amenities or []),
            image_url=toilet.image_url,
        )
        for toilet in result.toilets
    ]
    return ToiletListOut(items=items, total=result.total, radius_m=radius_m)
