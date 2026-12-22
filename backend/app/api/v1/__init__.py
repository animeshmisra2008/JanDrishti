from __future__ import annotations

from fastapi import APIRouter

from app.api.v1 import auth, locations, media, meta, operator, reports, toilets, users

api_router = APIRouter()
api_router.include_router(meta.router)
api_router.include_router(auth.router)
api_router.include_router(users.router)
api_router.include_router(locations.router)
api_router.include_router(media.router)
api_router.include_router(reports.router)
api_router.include_router(toilets.router)
api_router.include_router(operator.router)
