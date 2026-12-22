from __future__ import annotations

import io
import uuid
from hashlib import sha256

from PIL import Image, UnidentifiedImageError
from sqlalchemy.orm import Session

from app.core.errors import AppError
from app.data.constants import ALLOWED_IMAGE_MIME, MAX_IMAGE_BYTES, MAX_IMAGE_SIDE, MIN_IMAGE_SIDE
from app.models import ReportMedia, User
from app.storage import get_storage

_ALLOWED_FORMATS = {"JPEG": "image/jpeg", "PNG": "image/png", "WEBP": "image/webp"}


def media_url(media: ReportMedia) -> str:
    return f"/api/v1/media/{media.id}"


def store_upload(session: Session, user: User, data: bytes, kind: str) -> ReportMedia:
    if kind not in ("issue", "resolution"):
        raise AppError(422, "VALIDATION_ERROR", "Invalid media kind.", [{"field": "kind", "reason": "must be issue or resolution"}])
    if kind == "resolution" and user.role not in ("operator", "admin"):
        raise AppError(403, "FORBIDDEN", "Only operators can upload resolution photographs.")
    if not data:
        raise AppError(422, "VALIDATION_ERROR", "The uploaded file is empty.")
    if len(data) > MAX_IMAGE_BYTES:
        raise AppError(413, "FILE_TOO_LARGE", "Image must be 5 MB or smaller.")
    try:
        image = Image.open(io.BytesIO(data))
        image.load()
    except (UnidentifiedImageError, OSError, ValueError):
        raise AppError(415, "UNSUPPORTED_MEDIA_TYPE", "Only JPEG, PNG and WebP images are supported.")
    detected_mime = _ALLOWED_FORMATS.get(image.format or "")
    if detected_mime is None or detected_mime not in ALLOWED_IMAGE_MIME:
        raise AppError(415, "UNSUPPORTED_MEDIA_TYPE", "Only JPEG, PNG and WebP images are supported.")
    width, height = image.size
    if min(width, height) < MIN_IMAGE_SIDE:
        raise AppError(
            422,
            "IMAGE_TOO_SMALL",
            f"Image must be at least {MIN_IMAGE_SIDE}px on its shortest side.",
            [{"field": "file", "reason": "dimensions too small"}],
        )
    if max(width, height) > MAX_IMAGE_SIDE:
        raise AppError(422, "IMAGE_TOO_LARGE_DIMENSIONS", "Image dimensions are too large.")

    # Re-encode to strip EXIF and any unexpected payload segments.
    if image.mode in ("RGBA", "LA", "P"):
        rgba = image.convert("RGBA")
        background = Image.new("RGB", rgba.size, (255, 255, 255))
        background.paste(rgba, mask=rgba.split()[-1])
        output_image = background
    else:
        output_image = image.convert("RGB")
    buffer = io.BytesIO()
    output_image.save(buffer, format="JPEG", quality=85, optimize=True)
    encoded = buffer.getvalue()
    if len(encoded) > MAX_IMAGE_BYTES:
        raise AppError(413, "FILE_TOO_LARGE", "Image must be 5 MB or smaller after processing.")

    storage_key = f"{user.id}/{uuid.uuid4().hex}.jpg"
    get_storage().save(storage_key, encoded, "image/jpeg")
    media = ReportMedia(
        uploader_id=user.id,
        kind=kind,
        storage_key=storage_key,
        mime_type="image/jpeg",
        size_bytes=len(encoded),
        width=width,
        height=height,
        sha256=sha256(encoded).hexdigest(),
    )
    session.add(media)
    session.commit()
    session.refresh(media)
    return media
