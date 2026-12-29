import asyncio

import pytest

from app.core.config import get_settings
from app.core.errors import ValidationAppError
from app.services import external_download as external_module
from app.services.external_download import ExternalDownloadService
from app.services.sources.protocol import RemoteTrack
from app.services.sources.registry import external_provider_names, get_external_source


class FakeSource:
    def __init__(self, items: list[RemoteTrack]) -> None:
        self._items = items
        self.name = "fake"

    async def search(self, query: str, limit: int) -> list[RemoteTrack]:
        return self._items[:limit]

    async def resolve(self, remote_id: str) -> RemoteTrack | None:
        return None

    async def download(self, remote: RemoteTrack, max_bytes: int) -> bytes:
        return b""


def build(provider: str, remote_id: str) -> RemoteTrack:
    return RemoteTrack(
        provider=provider,
        remote_id=remote_id,
        title="Трек",
        artist="Артист",
        source_url=f"https://www.youtube.com/watch?v={remote_id}",
    )


def patch_providers(
    monkeypatch: pytest.MonkeyPatch, providers: list[str], sources: dict[str, FakeSource]
) -> None:
    monkeypatch.setattr(external_module, "external_provider_names", lambda settings: providers)
    monkeypatch.setattr(
        external_module, "get_external_source", lambda settings, provider: sources[provider]
    )


def test_external_providers_follow_settings() -> None:
    settings = get_settings().model_copy(update={"external_download_providers": "youtube, unknown"})
    assert external_provider_names(settings) == ["youtube"]


def test_default_provider_is_youtube() -> None:
    settings = get_settings().model_copy(update={"external_download_providers": ""})
    assert external_provider_names(settings) == ["youtube"]


def test_unknown_external_provider_is_rejected() -> None:
    with pytest.raises(ValidationAppError):
        get_external_source(get_settings(), "nope")


def test_youtube_source_is_registered() -> None:
    assert get_external_source(get_settings(), "youtube").name == "youtube"


@pytest.mark.asyncio
async def test_search_merges_results_from_all_providers(monkeypatch: pytest.MonkeyPatch) -> None:
    sources = {
        "youtube": FakeSource([build("youtube", "video-one")]),
        "backup": FakeSource([build("backup", "track-two")]),
    }
    patch_providers(monkeypatch, ["youtube", "backup"], sources)
    service = ExternalDownloadService(None, None, get_settings(), None)  # type: ignore[arg-type]
    items, errors = await service.search("группа крови", 5)
    assert [item.provider for item in items] == ["youtube", "backup"]
    assert errors == []


@pytest.mark.asyncio
async def test_search_interleaves_providers_and_respects_limit(
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    sources = {
        "first": FakeSource([build("first", "1"), build("first", "2")]),
        "second": FakeSource([build("second", "3"), build("second", "4")]),
    }
    patch_providers(monkeypatch, ["first", "second"], sources)
    service = ExternalDownloadService(None, None, get_settings(), None)  # type: ignore[arg-type]
    items, errors = await service.search("трек", 3)
    assert [item.remote_id for item in items] == ["1", "3", "2"]
    assert errors == []


@pytest.mark.asyncio
async def test_search_skips_provider_over_deadline(monkeypatch: pytest.MonkeyPatch) -> None:
    class SlowSource(FakeSource):
        async def search(self, query: str, limit: int) -> list[RemoteTrack]:
            await asyncio.sleep(2)
            return []

    sources = {"youtube": FakeSource([build("youtube", "video-one")]), "slow": SlowSource([])}
    settings = get_settings().model_copy(update={"external_download_search_deadline_seconds": 0.2})
    patch_providers(monkeypatch, ["youtube", "slow"], sources)
    service = ExternalDownloadService(None, None, settings, None)  # type: ignore[arg-type]
    items, errors = await service.search("трек", 5)
    assert [item.remote_id for item in items] == ["video-one"]
    assert errors == []


@pytest.mark.asyncio
async def test_search_retries_with_single_word(monkeypatch: pytest.MonkeyPatch) -> None:
    class QuerySource(FakeSource):
        def __init__(self, answers: dict[str, list[RemoteTrack]]) -> None:
            super().__init__([])
            self._answers = answers

        async def search(self, query: str, limit: int) -> list[RemoteTrack]:
            return self._answers.get(query, [])[:limit]

    sources = {"youtube": QuerySource({"ангел": [build("youtube", "video-angel")]})}
    patch_providers(monkeypatch, ["youtube"], sources)
    service = ExternalDownloadService(None, None, get_settings(), None)  # type: ignore[arg-type]
    items, errors = await service.search("мияги ангел", 5)
    assert [item.remote_id for item in items] == ["video-angel"]
    assert errors == []


@pytest.mark.asyncio
async def test_search_reports_blocked_provider(monkeypatch: pytest.MonkeyPatch) -> None:
    class BlockedSource(FakeSource):
        async def search(self, query: str, limit: int) -> list[RemoteTrack]:
            raise ValidationAppError("External source did not return a track page", {"status": 403})

    sources = {"youtube": FakeSource([build("youtube", "video-one")]), "blocked": BlockedSource([])}
    patch_providers(monkeypatch, ["youtube", "blocked"], sources)
    service = ExternalDownloadService(None, None, get_settings(), None)  # type: ignore[arg-type]
    items, errors = await service.search("трек", 5)
    assert [item.provider for item in items] == ["youtube"]
    assert [(error.provider, error.reason) for error in errors] == [("blocked", "blocked")]


@pytest.mark.asyncio
async def test_search_reports_timeout(monkeypatch: pytest.MonkeyPatch) -> None:
    class SlowSource(FakeSource):
        async def search(self, query: str, limit: int) -> list[RemoteTrack]:
            await asyncio.sleep(1)
            return []

    settings = get_settings().model_copy(update={"external_download_search_timeout_seconds": 0})
    patch_providers(monkeypatch, ["youtube"], {"youtube": SlowSource([])})
    service = ExternalDownloadService(None, None, settings, None)  # type: ignore[arg-type]
    items, errors = await service.search("трек", 5)
    assert items == []
    assert [(error.provider, error.reason) for error in errors] == [("youtube", "timeout")]
