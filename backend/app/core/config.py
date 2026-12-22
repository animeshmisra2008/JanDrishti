from __future__ import annotations

from functools import lru_cache
from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
        case_sensitive=False,
    )

    app_name: str = "JanDrishti"
    app_version: str = "0.1.0"
    app_env: str = "development"
    api_v1_prefix: str = "/api/v1"

    database_url: str = (
        "postgresql+psycopg://jandrishti:jandrishti_dev_password@localhost:5432/jandrishti"
    )
    auto_create_tables: bool = False

    jwt_secret: str = "change-me-dev-jwt-secret-at-least-32-chars"
    jwt_algorithm: str = "HS256"
    access_token_expire_minutes: int = 15
    refresh_token_expire_days: int = 14

    otp_hash_secret: str = "change-me-dev-otp-secret-at-least-32-chars"
    otp_dev_mode: bool = True
    otp_dev_code: str = "123456"
    otp_expire_minutes: int = 5
    otp_max_attempts: int = 5
    otp_rate_limit_max_requests: int = 5
    otp_rate_limit_window_minutes: int = 15

    cors_origins: str = "http://localhost:5173,http://127.0.0.1:5173"

    media_storage: str = "local"
    media_root: str = "./var/media"
    s3_endpoint_url: str | None = None
    s3_access_key: str | None = None
    s3_secret_key: str | None = None
    s3_bucket: str | None = None
    s3_region: str = "us-east-1"

    log_level: str = "INFO"

    @property
    def cors_origins_list(self) -> list[str]:
        return [o.strip() for o in self.cors_origins.split(",") if o.strip()]

    @property
    def is_production(self) -> bool:
        return self.app_env.lower() in {"production", "prod"}

    @property
    def media_root_path(self) -> Path:
        return Path(self.media_root).expanduser().resolve()


@lru_cache
def get_settings() -> Settings:
    return Settings()


settings = get_settings()
