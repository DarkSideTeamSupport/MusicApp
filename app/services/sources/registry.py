from __future__ import annotations

from app.core.config import Settings
from app.core.errors import ValidationAppError
from app.services.sources.hitmo import HitmoSource
from app.services.sources.internet_archive import InternetArchiveSource
from app.services.sources.protocol import TrackSource
from app.services.sources.tunemir import TunemirSource

_EXTERNAL_SOURCES: dict[str, type] = {
    HitmoSource.name: HitmoSource,
    TunemirSource.name: TunemirSource,
}


def provider_names() -> list[str]:
    return [InternetArchiveSource.name]


def external_provider_names(settings: Settings) -> list[str]:
    configured = [
        item.strip().lower()
        for item in settings.external_download_providers.split(",")
        if item.strip()
    ]
    names = [name for name in configured if name in _EXTERNAL_SOURCES]
    return names or list(_EXTERNAL_SOURCES)


def get_external_source(settings: Settings, provider: str) -> TrackSource:
    source_cls = _EXTERNAL_SOURCES.get(provider)
    if source_cls is None:
        raise ValidationAppError("Unknown external provider")
    return source_cls(settings)


def get_source(settings: Settings, provider: str) -> TrackSource:
    if provider == InternetArchiveSource.name:
        return InternetArchiveSource(settings)
    if provider in _EXTERNAL_SOURCES:
        return _EXTERNAL_SOURCES[provider](settings)
    raise ValidationAppError("Unknown import provider")
