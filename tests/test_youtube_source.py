import json
from pathlib import Path

import pytest

from app.core.config import get_settings
from app.core.errors import ValidationAppError
from app.services.sources import youtube as youtube_module
from app.services.sources.protocol import RemoteTrack
from app.services.sources.youtube import (
    YoutubeSource,
    normalize_video_id,
    parse_search_payload,
    parse_video_payload,
    split_artist_title,
)

SEARCH_PAYLOAD = {
    "_type": "playlist",
    "entries": [
        {
            "id": "xtxjm7ciwmc",
            "title": "Группа крови",
            "channel": "Группа КИНО",
            "duration": 285,
        },
        {
            "id": "xKpzH5bxYsk",
            "title": "Виктор Цой - Группа Крови",
            "uploader": "foleywarlocks",
            "duration": 291,
        },
        {"id": "short", "title": "Слишком короткий id", "channel": "X", "duration": 100},
        {"id": "RcQuuvMHbOM", "title": "   ", "channel": "X", "duration": 100},
        {"id": "xtxjm7ciwmc", "title": "Дубликат", "channel": "X", "duration": 100},
    ],
}

VIDEO_PAYLOAD = {
    "id": "dQw4w9WgXcQ",
    "title": "Rick Astley - Never Gonna Give You Up",
    "channel": "Rick Astley",
    "duration": 213,
}


def test_parse_search_payload_reads_entries() -> None:
    items = parse_search_payload(SEARCH_PAYLOAD, 5)
    assert [item.remote_id for item in items] == ["xtxjm7ciwmc", "xKpzH5bxYsk"]
    first = items[0]
    assert first.provider == "youtube"
    assert first.title == "Группа крови"
    assert first.artist == "Группа КИНО"
    assert first.duration_sec == 285
    assert first.mime_type == "audio/mpeg"
    assert first.source_url == "https://www.youtube.com/watch?v=xtxjm7ciwmc"
    second = items[1]
    assert (second.artist, second.title) == ("Виктор Цой", "Группа Крови")


def test_parse_search_payload_handles_garbage() -> None:
    assert parse_search_payload(None, 5) == []
    assert parse_search_payload({"entries": "nope"}, 5) == []
    assert parse_search_payload({"entries": [{}, "str"]}, 5) == []


def test_parse_search_payload_respects_limit() -> None:
    assert len(parse_search_payload(SEARCH_PAYLOAD, 1)) == 1


def test_parse_video_payload() -> None:
    track = parse_video_payload(VIDEO_PAYLOAD, "dQw4w9WgXcQ")
    assert track is not None
    assert track.artist == "Rick Astley"
    assert track.title == "Never Gonna Give You Up"
    assert track.duration_sec == 213
    assert parse_video_payload({"title": ""}, "dQw4w9WgXcQ") is None
    assert parse_video_payload(None, "dQw4w9WgXcQ") is None


def test_split_artist_title() -> None:
    assert split_artist_title("Кино - Группа крови", "Канал") == ("Кино", "Группа крови")
    assert split_artist_title("KINO — Blood Type", "HD Rock Archive") == ("KINO", "Blood Type")
    assert split_artist_title("Кино – Группа крови", "Канал") == ("Кино", "Группа крови")
    assert split_artist_title("Группа крови", "Группа КИНО") == ("Группа КИНО", "Группа крови")
    assert split_artist_title("Трек", None) == ("Unknown artist", "Трек")


def test_worker_listens_on_api_queue() -> None:
    from app.workers.queue import QUEUE_NAME
    from app.workers.settings import WorkerSettings

    assert WorkerSettings.queue_name == QUEUE_NAME


def test_normalize_video_id() -> None:
    assert normalize_video_id("dQw4w9WgXcQ") == "dQw4w9WgXcQ"
    assert normalize_video_id("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=30") == "dQw4w9WgXcQ"
    assert normalize_video_id("https://youtu.be/dQw4w9WgXcQ") == "dQw4w9WgXcQ"


@pytest.mark.asyncio
async def test_search_uses_yt_dlp_and_filters_long_tracks(monkeypatch: pytest.MonkeyPatch) -> None:
    calls: list[list[str]] = []

    async def fake_run(args: list[str], timeout: int) -> tuple[int, str, str]:
        calls.append(args)
        return 0, json.dumps(SEARCH_PAYLOAD), ""

    monkeypatch.setattr(youtube_module, "run_ytdlp", fake_run)
    settings = get_settings().model_copy(update={"upload_max_duration_sec": 290})
    source = YoutubeSource(settings)
    items = await source.search("кино группа крови", 5)
    assert [item.remote_id for item in items] == ["xtxjm7ciwmc"]
    assert calls and calls[0][-1] == "ytsearch5:кино группа крови"
    assert "--flat-playlist" in calls[0] and "--dump-single-json" in calls[0]


@pytest.mark.asyncio
async def test_search_raises_when_yt_dlp_fails(monkeypatch: pytest.MonkeyPatch) -> None:
    async def fake_run(args: list[str], timeout: int) -> tuple[int, str, str]:
        return 1, "", "ERROR: bot check"

    monkeypatch.setattr(youtube_module, "run_ytdlp", fake_run)
    source = YoutubeSource(get_settings())
    with pytest.raises(ValidationAppError):
        await source.search("трек", 3)


REMOTE = RemoteTrack(
    provider="youtube",
    remote_id="dQw4w9WgXcQ",
    title="Track",
    artist="Artist",
    source_url="https://www.youtube.com/watch?v=dQw4w9WgXcQ",
    mime_type="audio/mpeg",
)


@pytest.mark.asyncio
async def test_download_converts_to_mp3(monkeypatch: pytest.MonkeyPatch) -> None:
    payload = b"ID3" + b"\x00" * 2048
    seen: list[list[str]] = []

    async def fake_run(args: list[str], timeout: int) -> tuple[int, str, str]:
        seen.append(args)
        template = args[args.index("-o") + 1]
        Path(template.replace("%(id)s", "dQw4w9WgXcQ").replace("%(ext)s", "mp3")).write_bytes(payload)
        return 0, "", ""

    monkeypatch.setattr(youtube_module, "run_ytdlp", fake_run)
    data = await YoutubeSource(get_settings()).download(REMOTE, 10_000)
    assert data == payload
    args = seen[0]
    assert args[-1] == "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    assert "-x" in args and args[args.index("--audio-format") + 1] == "mp3"


@pytest.mark.asyncio
async def test_download_rejects_oversized_file(monkeypatch: pytest.MonkeyPatch) -> None:
    async def fake_run(args: list[str], timeout: int) -> tuple[int, str, str]:
        template = args[args.index("-o") + 1]
        Path(template.replace("%(id)s", "dQw4w9WgXcQ").replace("%(ext)s", "mp3")).write_bytes(
            b"ID3" + b"\x00" * 4096
        )
        return 0, "", ""

    monkeypatch.setattr(youtube_module, "run_ytdlp", fake_run)
    with pytest.raises(ValidationAppError):
        await YoutubeSource(get_settings()).download(REMOTE, 100)


@pytest.mark.asyncio
async def test_download_raises_when_no_file(monkeypatch: pytest.MonkeyPatch) -> None:
    async def fake_run(args: list[str], timeout: int) -> tuple[int, str, str]:
        return 0, "", ""

    monkeypatch.setattr(youtube_module, "run_ytdlp", fake_run)
    with pytest.raises(ValidationAppError):
        await YoutubeSource(get_settings()).download(REMOTE, 10_000)


def test_download_semaphore_is_shared() -> None:
    from app.services.sources.youtube import download_semaphore

    assert download_semaphore(1) is download_semaphore(5)
    assert download_semaphore(1)._value >= 1


def test_common_args_adds_proxy() -> None:
    settings = get_settings().model_copy(update={"external_download_proxy": "http://127.0.0.1:8080"})
    args = YoutubeSource(settings)._common_args()
    assert args[args.index("--proxy") + 1] == "http://127.0.0.1:8080"
    assert "--proxy" not in YoutubeSource(get_settings())._common_args()
