"""Report repository: PostGIS spatial queries with an SQLite haversine fallback."""

from __future__ import annotations

import uuid
from dataclasses import dataclass

from sqlalchemy import bindparam, select, text
from sqlalchemy.orm import Session

from app.models import Report
from app.repositories.spatial import haversine_meters


@dataclass
class NearbyReports:
    reports: list[Report]
    distances: dict[uuid.UUID, float]
    total: int


def _is_postgres(session: Session) -> bool:
    bind = session.get_bind()
    return bind is not None and bind.dialect.name == "postgresql"


def _sort_key(item: tuple[Report, float]) -> tuple[float, float]:
    report, distance = item
    return (round(distance, 2), -report.created_at.timestamp())


def find_nearby_reports(
    session: Session,
    *,
    lat: float,
    lng: float,
    radius_m: float,
    statuses: list[str] | None = None,
    category: str | None = None,
    limit: int = 50,
    offset: int = 0,
) -> NearbyReports:
    if _is_postgres(session):
        clauses = [
            "ST_DWithin(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :radius)"
        ]
        params: dict = {"lng": lng, "lat": lat, "radius": radius_m}
        if statuses:
            clauses.append("status IN :statuses")
            params["statuses"] = statuses
        if category:
            clauses.append("category = :category")
            params["category"] = category
        where_sql = " AND ".join(clauses)
        count_sql = text(f"SELECT COUNT(*) FROM reports WHERE {where_sql}")
        if statuses:
            count_sql = count_sql.bindparams(bindparam("statuses", expanding=True))
            rows_sql = text(
                "SELECT id, ST_Distance(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography) AS distance "
                f"FROM reports WHERE {where_sql} ORDER BY distance ASC, created_at DESC LIMIT :limit OFFSET :offset"
            ).bindparams(bindparam("statuses", expanding=True))
        else:
            rows_sql = text(
                "SELECT id, ST_Distance(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography) AS distance "
                f"FROM reports WHERE {where_sql} ORDER BY distance ASC, created_at DESC LIMIT :limit OFFSET :offset"
            )
        total = int(session.execute(count_sql, params).scalar_one())
        rows = session.execute(
            rows_sql, {**params, "limit": limit, "offset": offset}
        ).all()
        distances = {row.id: float(row.distance) for row in rows}
        if not distances:
            return NearbyReports(reports=[], distances={}, total=total)
        fetched = {
            r.id: r
            for r in session.scalars(select(Report).where(Report.id.in_(list(distances.keys()))))
        }
        ordered = [fetched[row.id] for row in rows if row.id in fetched]
        return NearbyReports(reports=ordered, distances=distances, total=total)

    stmt = select(Report)
    if statuses:
        stmt = stmt.where(Report.status.in_(statuses))
    if category:
        stmt = stmt.where(Report.category == category)
    candidates = session.scalars(stmt).all()
    matches: list[tuple[Report, float]] = []
    for report in candidates:
        distance = haversine_meters(lat, lng, report.latitude, report.longitude)
        if distance <= radius_m:
            matches.append((report, distance))
    matches.sort(key=_sort_key)
    total = len(matches)
    window = matches[offset : offset + limit]
    return NearbyReports(
        reports=[report for report, _ in window],
        distances={report.id: distance for report, distance in window},
        total=total,
    )


def list_duplicate_candidates(
    session: Session,
    *,
    lat: float,
    lng: float,
    radius_m: float,
    statuses: list[str],
    category: str | None = None,
    exclude_id: uuid.UUID | None = None,
    limit: int = 10,
) -> list[tuple[Report, float]]:
    if _is_postgres(session):
        clauses = [
            "ST_DWithin(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :radius)",
            "status IN :statuses",
        ]
        params: dict = {"lng": lng, "lat": lat, "radius": radius_m, "statuses": statuses}
        if category:
            clauses.append("category = :category")
            params["category"] = category
        if exclude_id:
            clauses.append("id <> :exclude_id")
            params["exclude_id"] = exclude_id
        sql = text(
            "SELECT id, ST_Distance(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography) AS distance "
            f"FROM reports WHERE {' AND '.join(clauses)} ORDER BY distance ASC, support_count DESC LIMIT :limit"
        ).bindparams(bindparam("statuses", expanding=True))
        rows = session.execute(sql, {**params, "limit": limit}).all()
        if not rows:
            return []
        distances = {row.id: float(row.distance) for row in rows}
        fetched = {
            r.id: r
            for r in session.scalars(select(Report).where(Report.id.in_(list(distances.keys()))))
        }
        return [(fetched[row.id], distances[row.id]) for row in rows if row.id in fetched]

    stmt = select(Report).where(Report.status.in_(statuses))
    if category:
        stmt = stmt.where(Report.category == category)
    if exclude_id:
        stmt = stmt.where(Report.id != exclude_id)
    matches: list[tuple[Report, float]] = []
    for report in session.scalars(stmt).all():
        distance = haversine_meters(lat, lng, report.latitude, report.longitude)
        if distance <= radius_m:
            matches.append((report, distance))
    matches.sort(key=lambda item: (item[1], -item[0].support_count))
    return matches[:limit]
