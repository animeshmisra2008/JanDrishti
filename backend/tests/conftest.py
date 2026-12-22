"""Shared pytest fixtures. Must set environment before importing the app."""

from __future__ import annotations

import os
import shutil
from pathlib import Path

BACKEND_DIR = Path(__file__).resolve().parent.parent
TEST_MEDIA_ROOT = BACKEND_DIR / "var" / "test-media"

os.environ["DATABASE_URL"] = "sqlite+pysqlite:///:memory:"
os.environ["AUTO_CREATE_TABLES"] = "true"
os.environ["APP_ENV"] = "test"
os.environ["OTP_DEV_MODE"] = "true"
os.environ["OTP_DEV_CODE"] = "123456"
os.environ["JWT_SECRET"] = "test-jwt-secret-please-change-0123456789abcdef"
os.environ["OTP_HASH_SECRET"] = "test-otp-secret-please-change-0123456789abcdef"
os.environ["MEDIA_STORAGE"] = "local"
os.environ["MEDIA_ROOT"] = str(TEST_MEDIA_ROOT)
os.environ["CORS_ORIGINS"] = "http://localhost:5173"

import pytest  # noqa: E402
from fastapi.testclient import TestClient  # noqa: E402

from app.core.database import SessionLocal, engine  # noqa: E402
from app.main import app  # noqa: E402
from app.models import Base  # noqa: E402


@pytest.fixture()
def client():
    Base.metadata.drop_all(bind=engine)
    Base.metadata.create_all(bind=engine)
    if TEST_MEDIA_ROOT.exists():
        shutil.rmtree(TEST_MEDIA_ROOT)
    TEST_MEDIA_ROOT.mkdir(parents=True, exist_ok=True)
    with TestClient(app) as test_client:
        yield test_client
    Base.metadata.drop_all(bind=engine)


@pytest.fixture()
def db():
    session = SessionLocal()
    try:
        yield session
    finally:
        session.close()
