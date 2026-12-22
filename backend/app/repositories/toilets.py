"""Public toilet repository: PostGIS spatial query with SQLite fallback."""

from __future__ import annotations

from dataclasses import dataclass

from sqlalchemy import bindparam, select, text
from sqlalchemy.orm import Session

from app.models import PublicToilet
from app.repositories.spatial import haversine_meters


@dataclass
class NearbyToilets:
    toilets: list[PublicToilet]
    distances: dict
    total: int


def _is_postgres(session: Session) -> bool:
    bind = session.get_bind()
    return bind is not None and bind.dialect.name == "postgresql"


def find_nearby_toilets(
    session: Session,
    *,
    lat: float,
    lng: float,
    radius_m: float,
    free: bool | None = None,
    accessible: bool | None = None,
    women: bool | None = None,
    limit: int = 50,
) -> NearbyToilets:
    extra_clauses: list[str] = []
    extra_params: dict = {}
    if free is not None:
        extra_clauses.append("is_free = :free")
        extra_params["free"] = free
    if accessible is not None:
        extra_clauses.append("is_accessible = :accessible")
        extra_params["accessible"] = accessible
    if women is not None:
        extra_clauses.append("has_women_section = :women")
        extra_params["women"] = women

    if _is_postgres(session):
        clauses = [
            "is_operational = TRUE",
            "ST_DWithin(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :radius)",
            *extra_clauses,
        ]
        params = {"lng": lng, "lat": lat, "radius": radius_m, **extra_params}
        base = f"FROM public_toilets WHERE {' AND '.join(clauses)}"
        total = int(session.execute(text(f"SELECT COUNT(*) {base}"), params).scalar_one())
        sql = text(
            "SELECT id, ST_Distance(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography) AS distance "
            f"{base} ORDER BY distance ASC, name ASC LIMIT :limit"
        )
        rows = session.execute(sql, {**params, "limit": limit}).all()
        distances = {row.id: float(row.distance) for row in rows}
        if not distances:
            return NearbyToilets(toilets=[], distances={}, total=total)
        fetched = {
            t.id: t
            for t in session.scalars(
                select(PublicToilet).where(PublicToilet.id.in_(list(distances.keys())))
            )
        }
        ordered = [fetched[row.id] for row in rows if row.id in fetched]
        return NearbyToilets(toilets=ordered, distances=distances, total=total)

    stmt = select(PublicToilet).where(PublicToilet.is_operational.is_(True))
    if free is not None:
        stmt = stmt.where(PublicToilet.is_free == free)
    if accessible is not None:
        stmt = stmt.where(PublicToilet.is_accessible == accessible)
    if women is not None:
        stmt = stmt.where(PublicToilet.has_women_section == women)
    matches: list[tuple[PublicToilet, float]] = []
    for toilet in session.scalars(stmt).all():
        distance = haversine_meters(lat, lng, toilet.latitude, toilet.longitude)
        if distance <= radius_m:
            matches.append((toilet, distance))
    matches.sort(key=lambda item: (item[1], item[0].name))
    total = len(matches)
    window = matches[:limit]
    return NearbyToilets(
        toilets=[t for t, _ in window],
        distances={t.id: d for t, d in window},
        total=total,
    )
