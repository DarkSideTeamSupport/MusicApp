from functools import lru_cache

from pydantic import Field, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    app_env: str = "local"
    app_debug: bool = False
    app_secret_key: str = Field(min_length=16)
    app_cors_origins: str = "http://localhost:3000"

    database_url: str
    database_pool_size: int = 20
    database_max_overflow: int = 10
    database_pool_recycle: int = 1800

    redis_url: str = "redis://localhost:6379/0"

    jwt_access_ttl_seconds: int = 900
    jwt_refresh_ttl_seconds: int = 1_209_600
    jwt_algorithm: str = "HS256"

    r2_endpoint_url: str
    r2_access_key_id: str
    r2_secret_access_key: str
    r2_bucket: str
    r2_region: str = "auto"
    r2_presign_ttl_seconds: int = 600
    r2_presign_cache_seconds: int = 300

    upload_max_track_bytes: int = 52_428_800
    upload_max_cover_bytes: int = 5_242_880
    upload_max_duration_sec: int = 900

    rate_limit_auth_per_minute: int = 10
    rate_limit_upload_per_minute: int = 20
    rate_limit_default_per_minute: int = 120

    login_max_failures: int = 2
    login_lock_base_seconds: int = 86_400

    android_version_code: int = 2
    android_version_name: str = "1.0.1"
    android_apk_url: str = ""
    android_update_message: str = "Доступна новая версия приложения"

    cache_genre_ttl: int = 300
    cache_detail_ttl: int = 60
    cache_search_ttl: int = 15
    cache_reco_ttl: int = 300

    ffprobe_timeout_seconds: int = 5
    idempotency_ttl_seconds: int = 86_400

    @field_validator("app_cors_origins")
    @classmethod
    def _strip_origins(cls, value: str) -> str:
        return value.strip()

    @property
    def cors_origin_list(self) -> list[str]:
        return [item.strip() for item in self.app_cors_origins.split(",") if item.strip()]

    @property
    def is_prod(self) -> bool:
        return self.app_env.lower() in {"prod", "production"}


@lru_cache(maxsize=1)
def get_settings() -> Settings:
    return Settings()

