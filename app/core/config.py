from functools import lru_cache

from pydantic import Field, field_validator, model_validator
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
    app_private_mode: bool = False
    stream_access_keys: str = ""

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

    android_version_code: int = 11
    android_version_name: str = "1.0.10"
    android_apk_url: str = ""
    android_update_message: str = "Доступна новая версия приложения"

    cache_genre_ttl: int = 300
    cache_detail_ttl: int = 60
    cache_search_ttl: int = 15
    cache_reco_ttl: int = 300

    ffprobe_timeout_seconds: int = 5
    idempotency_ttl_seconds: int = 86_400

    import_enabled: bool = True
    import_max_tracks_per_request: int = 20
    import_http_timeout_seconds: int = 30
    import_user_agent: str = "MisucImporter/1.0"

    external_download_enabled: bool = True
    external_download_providers: str = "youtube"
    external_download_search_timeout_seconds: int = 20
    external_download_search_deadline_seconds: float = 8.0
    external_download_proxy: str = ""
    external_download_timeout_seconds: int = 30
    youtube_download_timeout_seconds: int = 180
    youtube_max_concurrent_downloads: int = 8

    playlist_import_enabled: bool = True
    playlist_import_max_tracks: int = 100
    playlist_import_concurrency: int = 3
    yandex_music_api_base_url: str = "https://api.music.yandex.net"
    yandex_music_proxy: str = ""
    spotify_embed_base_url: str = "https://open.spotify.com"

    youtube_autosync_enabled: bool = True
    youtube_autosync_queries: str = (
        "новинки 2026,хиты 2026,русские хиты 2026,зарубежные хиты 2026,"
        "лучшие песни 2026,топ песни 2026,популярные песни 2026,новинки музыки 2026"
    )
    youtube_autosync_batch: int = 3
    youtube_autosync_search_limit: int = 20
    youtube_autosync_interval_minutes: int = 30
    external_download_auto_approve: bool = True
    external_download_user_agent: str = (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
        "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    )

    @field_validator("app_cors_origins")
    @classmethod
    def _strip_origins(cls, value: str) -> str:
        return value.strip()

    @model_validator(mode="after")
    def _require_stream_keys(self) -> "Settings":
        if self.app_private_mode and not self.stream_key_list:
            raise ValueError("STREAM_ACCESS_KEYS is required when APP_PRIVATE_MODE=true")
        return self

    @property
    def cors_origin_list(self) -> list[str]:
        return [item.strip() for item in self.app_cors_origins.split(",") if item.strip()]

    @property
    def stream_key_list(self) -> list[str]:
        return [item.strip() for item in self.stream_access_keys.split(",") if item.strip()]

    @property
    def is_prod(self) -> bool:
        return self.app_env.lower() in {"prod", "production"}


@lru_cache(maxsize=1)
def get_settings() -> Settings:
    return Settings()

