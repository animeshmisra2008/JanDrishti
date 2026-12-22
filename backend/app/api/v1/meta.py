from __future__ import annotations

from fastapi import APIRouter

from app.core.config import settings
from app.data.constants import (
    ALLOWED_IMAGE_MIME,
    CATEGORIES,
    DEFAULT_RADIUS_M,
    LANGUAGES,
    MAX_IMAGE_BYTES,
    MAX_RADIUS_M,
    STATUSES,
)
from app.schemas import ConfigOut

router = APIRouter(tags=["meta"])


@router.get("/config", response_model=ConfigOut)
def config() -> ConfigOut:
    return ConfigOut(
        app_name=settings.app_name,
        version=settings.app_version,
        categories=CATEGORIES,
        statuses=STATUSES,
        languages=LANGUAGES,
        default_radius_m=DEFAULT_RADIUS_M,
        max_radius_m=MAX_RADIUS_M,
        max_image_bytes=MAX_IMAGE_BYTES,
        accepted_image_types=ALLOWED_IMAGE_MIME,
    )
