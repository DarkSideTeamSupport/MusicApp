from __future__ import annotations

from urllib.parse import urlsplit

from app.core.config import Settings
from app.services.sources.protocol import RemoteTrack
from app.storage.mime import AUDIO_MIME_TO_EXT

ALLOWED_LICENSE_HOSTS = ("creativecommons.org",)
ALLOWED_LICENSE_PATH_MARKERS = ("/licenses/", "/publicdomain/")

BLOCK_LICENSE_MISSING = "license_missing"
BLOCK_LICENSE_NOT_ALLOWED = "license_not_allowed"
BLOCK_UNSUPPORTED_MIME = "unsupported_media_type"
BLOCK_FILE_TOO_LARGE = "file_too_large"
BLOCK_DURATION_TOO_LONG = "duration_too_long"


def normalize_license_url(value: str | None) -> str | None:
    if value is None:
        return None
    normalized = value.strip().lower()
    if normalized.startswith("http://"):
        normalized = "https://" + normalized[len("http://") :]
    normalized = normalized.rstrip("/")
    return normalized or None


def license_is_allowed(value: str | None) -> bool:
    normalized = normalize_license_url(value)
    if normalized is None:
        return False
    parsed = urlsplit(normalized)
    if parsed.scheme != "https":
        return False
    if parsed.hostname not in ALLOWED_LICENSE_HOSTS:
        return False
    return any(marker in parsed.path for marker in ALLOWED_LICENSE_PATH_MARKERS)


def license_block_reason(value: str | None) -> str | None:
    if normalize_license_url(value) is None:
        return BLOCK_LICENSE_MISSING
    if not license_is_allowed(value):
        return BLOCK_LICENSE_NOT_ALLOWED
    return None


def media_block_reason(remote: RemoteTrack, settings: Settings) -> str | None:
    if remote.mime_type is None or remote.mime_type not in AUDIO_MIME_TO_EXT:
        return BLOCK_UNSUPPORTED_MIME
    if remote.size_bytes is not None and remote.size_bytes > settings.upload_max_track_bytes:
        return BLOCK_FILE_TOO_LARGE
    if remote.duration_sec is not None and remote.duration_sec > settings.upload_max_duration_sec:
        return BLOCK_DURATION_TOO_LONG
    return None


def import_block_reason(remote: RemoteTrack, settings: Settings) -> str | None:
    return license_block_reason(remote.license_url) or media_block_reason(remote, settings)
