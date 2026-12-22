from __future__ import annotations

import uuid

from fastapi import APIRouter, Depends, File, Form, UploadFile
from fastapi.responses import FileResponse, RedirectResponse, Response
from sqlalchemy.orm import Session

from app.api.v1.deps import get_current_user
from app.core.database import get_db
from app.core.errors import AppError
from app.data.constants import MAX_IMAGE_BYTES
from app.models import ReportMedia, User
from app.schemas import MediaOut
from app.services import media as media_service
from app.storage import get_storage

router = APIRouter(prefix="/media", tags=["media"])


@router.post("", response_model=MediaOut, status_code=201)
def upload_media(
    file: UploadFile = File(...),
    kind: str = Form("issue"),
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> MediaOut:
    # Read at most one byte over the limit; store_upload rejects oversized payloads.
    data = file.file.read(MAX_IMAGE_BYTES + 1)
    row = media_service.store_upload(db, user, data, kind)
    return MediaOut(
        id=row.id,
        url=media_service.media_url(row),
        mime_type=row.mime_type,
        size_bytes=row.size_bytes,
        width=row.width,
        height=row.height,
        kind=row.kind,
    )


@router.get("/{media_id}")
def get_media(media_id: uuid.UUID, db: Session = Depends(get_db)) -> Response:
    row = db.get(ReportMedia, media_id)
    if row is None:
        raise AppError(404, "MEDIA_NOT_FOUND", "This media item was not found.")
    storage = get_storage()
    local = storage.local_path(row.storage_key)
    if local is not None:
        if not local.exists():
            raise AppError(404, "MEDIA_NOT_FOUND", "This media file is unavailable.")
        return FileResponse(
            path=local,
            media_type=row.mime_type,
            headers={
                "X-Content-Type-Options": "nosniff",
                "Cache-Control": "public, max-age=86400",
            },
        )
    url = storage.presigned_url(row.storage_key)
    if not url:
        raise AppError(404, "MEDIA_NOT_FOUND", "This media file is unavailable.")
    return RedirectResponse(url=url, status_code=307)
