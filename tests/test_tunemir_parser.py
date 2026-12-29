import asyncio

import pytest

from app.core.config import get_settings
from app.core.errors import ValidationAppError
from app.services import external_download as external_module
from app.services.external_download import ExternalDownloadService
from app.services.sources.protocol import RemoteTrack
from app.services.sources.registry import external_provider_names, get_external_source
from app.services.sources.tunemir import parse_duration, parse_items

ITEM = """
<div class="track-item   d-flex ai-center r-gap-10 c-gap-10  track-item--guest js-trc news-id-3972"
data-src="
   /c821c1cb9bb01e75/1798631086/2026-12--1796817082_platina-feat_-lovv66-odna.mp3

" data-id="3972"
data-dl="
   https://tunemir.com/index.php?do=download&id=4114&expires=1798631086&token=edc7c3b6ba8318fdf390e0e8a653bda2

"
data-title="Одна" data-subtitle="Платина, LOVV66"  data-time="02:12"
data-img="https://tunemir.com/uploads/posts/2026-12/thumbs/x.png" data-views="7"
data-link="https://tunemir.com/track/3972-platina-feat-lovv66-odna/">
<div class="track-item__img"></div></div>

<div class="track-item js-trc news-id-1491"
data-src="/c0127ae460930a30/1798631006/2026-07--1785306227_platina-feat_-voskresenskii-bassok.mp3"
data-id="1491" data-title="Басок" data-subtitle="Платина, Voskresenskii" data-time="03:17"
data-link="https://tunemir.com/track/1491-platina-feat-voskresenskii-bassok/"></div>

<div class="track-item js-trc" data-id="" data-title=""></div>
"""

BASE = "https://tunemir.com"


def test_parse_items_reads_js_trc_blocks() -> None:
    items = parse_items(ITEM, BASE)
    assert len(items) == 2
    first, second = items
    assert first.provider == "tunemir"
    assert first.remote_id == "3972-platina-feat-lovv66-odna"
    assert first.title == "Одна"
    assert first.artist == "Платина, LOVV66"
    assert first.duration_sec == 132
    assert first.mime_type == "audio/mpeg"
    assert first.source_url == (
        BASE + "/c821c1cb9bb01e75/1798631086/2026-12--1796817082_platina-feat_-lovv66-odna.mp3"
    )
    assert second.remote_id == "1491-platina-feat-voskresenskii-bassok"
    assert second.duration_sec == 197


def test_parse_items_ignores_blocks_without_title() -> None:
    html = '<div class="js-trc" data-id="" data-title=""></div>'
    assert parse_items(html, BASE) == []


def test_parse_duration() -> None:
    assert parse_duration("03:17") == 197
    assert parse_duration("1:02:03") == 3723
    assert parse_duration("bad") is None
    assert parse_duration(None) is None


def test_external_providers_follow_settings() -> None:
    settings = get_settings().model_copy(update={"external_download_providers": "tunemir, unknown"})
    assert external_provider_names(settings) == ["tunemir"]


def test_unknown_external_provider_is_rejected() -> None:
    with pytest.raises(Exception):
        get_external_source(get_settings(), "nope")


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


@pytest.mark.asyncio
async def test_search_falls_back_to_second_provider(monkeypatch: pytest.MonkeyPatch) -> None:
    tunemir_item = RemoteTrack(
        provider="tunemir",
        remote_id="1491-platina",
        title="Басок",
        artist="Платина",
        source_url="https://tunemir.com/track/1491-platina/",
    )
    sources = {"hitmo": FakeSource([]), "tunemir": FakeSource([tunemir_item])}
    monkeypatch.setattr(external_module, "external_provider_names", lambda settings: ["hitmo", "tunemir"])
    monkeypatch.setattr(
        external_module, "get_external_source", lambda settings, provider: sources[provider]
    )
    service = ExternalDownloadService(None, None, get_settings(), None)  # type: ignore[arg-type]
    items, errors = await service.search("платина басок", 5)
    assert [item.provider for item in items] == ["tunemir"]
    assert items[0].remote_id == "1491-platina"
    assert items[0].title == "Басок"
    assert errors == []


@pytest.mark.asyncio
async def test_search_merges_results_from_all_providers(monkeypatch: pytest.MonkeyPatch) -> None:
    hitmo_item = RemoteTrack(
        provider="hitmo",
        remote_id="4326884",
        title="Группа крови",
        artist="Виктор Цой",
        source_url="https://music.hitmo.net/tracks/4326884",
    )
    tunemir_item = RemoteTrack(
        provider="tunemir",
        remote_id="1491-platina",
        title="Басок",
        artist="Платина",
        source_url="https://tunemir.com/track/1491-platina/",
    )
    sources = {"hitmo": FakeSource([hitmo_item]), "tunemir": FakeSource([tunemir_item])}
    monkeypatch.setattr(external_module, "external_provider_names", lambda settings: ["tunemir", "hitmo"])
    monkeypatch.setattr(
        external_module, "get_external_source", lambda settings, provider: sources[provider]
    )
    service = ExternalDownloadService(None, None, get_settings(), None)  # type: ignore[arg-type]
    items, errors = await service.search("группа крови", 5)
    assert [item.provider for item in items] == ["tunemir", "hitmo"]
    assert errors == []


@pytest.mark.asyncio
async def test_search_interleaves_providers_and_respects_limit(monkeypatch: pytest.MonkeyPatch) -> None:
    def build(provider: str, remote_id: str) -> RemoteTrack:
        return RemoteTrack(
            provider=provider,
            remote_id=remote_id,
            title="Трек",
            artist="Артист",
            source_url=f"https://example.com/{remote_id}",
        )

    sources = {
        "hitmo": FakeSource([build("hitmo", "1"), build("hitmo", "2")]),
        "tunemir": FakeSource([build("tunemir", "3"), build("tunemir", "4")]),
    }
    monkeypatch.setattr(external_module, "external_provider_names", lambda settings: ["hitmo", "tunemir"])
    monkeypatch.setattr(
        external_module, "get_external_source", lambda settings, provider: sources[provider]
    )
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

    fast = RemoteTrack(
        provider="tunemir",
        remote_id="1491-platina",
        title="Басок",
        artist="Платина",
        source_url="https://tunemir.com/track/1491-platina/",
    )
    sources = {"tunemir": FakeSource([fast]), "hitmo": SlowSource([])}
    settings = get_settings().model_copy(
        update={"external_download_search_deadline_seconds": 0.2}
    )
    monkeypatch.setattr(external_module, "external_provider_names", lambda settings: ["tunemir", "hitmo"])
    monkeypatch.setattr(
        external_module, "get_external_source", lambda settings, provider: sources[provider]
    )
    service = ExternalDownloadService(None, None, settings, None)  # type: ignore[arg-type]
    items, errors = await service.search("платина басок", 5)
    assert [item.remote_id for item in items] == ["1491-platina"]
    assert errors == []


@pytest.mark.asyncio
async def test_search_retries_with_single_word(monkeypatch: pytest.MonkeyPatch) -> None:
    class QuerySource(FakeSource):
        def __init__(self, answers: dict[str, list[RemoteTrack]]) -> None:
            super().__init__([])
            self._answers = answers

        async def search(self, query: str, limit: int) -> list[RemoteTrack]:
            return self._answers.get(query, [])[:limit]

    item = RemoteTrack(
        provider="drivemusic",
        remote_id="shanson/1-track",
        title="Трек",
        artist="Артист",
        source_url="https://drivemusic.club/shanson/1-track.html",
    )
    sources = {"drivemusic": QuerySource({"ангел": [item]})}
    monkeypatch.setattr(external_module, "external_provider_names", lambda settings: ["drivemusic"])
    monkeypatch.setattr(
        external_module, "get_external_source", lambda settings, provider: sources[provider]
    )
    service = ExternalDownloadService(None, None, get_settings(), None)  # type: ignore[arg-type]
    items, errors = await service.search("мияги ангел", 5)
    assert [item.remote_id for item in items] == ["shanson/1-track"]
    assert errors == []


@pytest.mark.asyncio
async def test_search_reports_timeout(monkeypatch: pytest.MonkeyPatch) -> None:
    class SlowSource(FakeSource):
        async def search(self, query: str, limit: int) -> list[RemoteTrack]:
            await asyncio.sleep(1)
            return []

    settings = get_settings().model_copy(update={"external_download_search_timeout_seconds": 0})
    monkeypatch.setattr(external_module, "external_provider_names", lambda settings: ["muzkit"])
    monkeypatch.setattr(
        external_module, "get_external_source", lambda settings, provider: SlowSource([])
    )
    service = ExternalDownloadService(None, None, settings, None)  # type: ignore[arg-type]
    items, errors = await service.search("трек", 5)
    assert items == []
    assert [(error.provider, error.reason) for error in errors] == [("muzkit", "timeout")]


@pytest.mark.asyncio
async def test_search_reports_blocked_provider(monkeypatch: pytest.MonkeyPatch) -> None:
    tunemir_item = RemoteTrack(
        provider="tunemir",
        remote_id="1491-platina",
        title="Басок",
        artist="Платина",
        source_url="https://tunemir.com/track/1491-platina/",
    )

    class BlockedSource(FakeSource):
        async def search(self, query: str, limit: int) -> list[RemoteTrack]:
            raise ValidationAppError("External source did not return a track page", {"status": 403})

    sources = {"hitmo": BlockedSource([]), "tunemir": FakeSource([tunemir_item])}
    monkeypatch.setattr(external_module, "external_provider_names", lambda settings: ["hitmo", "tunemir"])
    monkeypatch.setattr(
        external_module, "get_external_source", lambda settings, provider: sources[provider]
    )
    service = ExternalDownloadService(None, None, get_settings(), None)  # type: ignore[arg-type]
    items, errors = await service.search("платина басок", 5)
    assert [item.provider for item in items] == ["tunemir"]
    assert [(error.provider, error.reason) for error in errors] == [("hitmo", "blocked")]
