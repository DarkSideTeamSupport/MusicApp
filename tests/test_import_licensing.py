import pytest

from app.core.config import get_settings
from app.core.errors import ValidationAppError
from app.services.sources.internet_archive import (
    parse_length,
    remote_from_item,
    select_audio_file,
)
from app.services.sources.licensing import (
    BLOCK_DURATION_TOO_LONG,
    BLOCK_FILE_TOO_LARGE,
    BLOCK_LICENSE_MISSING,
    BLOCK_LICENSE_NOT_ALLOWED,
    BLOCK_UNSUPPORTED_MIME,
    import_block_reason,
    license_is_allowed,
)
from app.services.sources.protocol import RemoteTrack
from app.services.sources.registry import get_source

FILES = [
    {"name": "cover.jpg", "format": "JPEG", "size": "120000"},
    {"name": "track.flac", "format": "Flac", "size": "30000000", "length": "212.5"},
    {"name": "track.mp3", "format": "VBR MP3", "size": "3000000", "length": "212"},
]

CC_BY = "https://creativecommons.org/licenses/by/4.0/"
PUBLIC_DOMAIN = "https://creativecommons.org/publicdomain/mark/1.0/"


def _remote(**overrides: object) -> RemoteTrack:
    data: dict[str, object] = {
        "provider": "internet_archive",
        "remote_id": "item1/track.mp3",
        "title": "Track",
        "artist": "Artist",
        "source_url": "https://archive.org/download/item1/track.mp3",
        "license_url": CC_BY,
        "mime_type": "audio/mpeg",
        "size_bytes": 1024,
        "duration_sec": 120,
    }
    data.update(overrides)
    return RemoteTrack(**data)  # type: ignore[arg-type]


@pytest.mark.parametrize("url", [CC_BY, PUBLIC_DOMAIN, "http://creativecommons.org/licenses/by-sa/3.0/"])
def test_license_allowed(url: str) -> None:
    assert license_is_allowed(url) is True


@pytest.mark.parametrize(
    "url",
    [
        None,
        "",
        "   ",
        "https://creativecommons.org.evil.example/licenses/by/4.0/",
        "https://music.hitmo.net/track/4326884",
        "https://example.com/licenses/by/4.0/",
        "ftp://creativecommons.org/licenses/by/4.0/",
    ],
)
def test_license_rejected(url: str | None) -> None:
    assert license_is_allowed(url) is False


def test_import_block_reason_accepts_licensed_track() -> None:
    assert import_block_reason(_remote(), get_settings()) is None


@pytest.mark.parametrize(
    ("overrides", "reason"),
    [
        ({"license_url": None}, BLOCK_LICENSE_MISSING),
        ({"license_url": "https://music.hitmo.net/track/1"}, BLOCK_LICENSE_NOT_ALLOWED),
        ({"mime_type": None}, BLOCK_UNSUPPORTED_MIME),
        ({"mime_type": "video/mp4"}, BLOCK_UNSUPPORTED_MIME),
        ({"size_bytes": 10**12}, BLOCK_FILE_TOO_LARGE),
        ({"duration_sec": 10**6}, BLOCK_DURATION_TOO_LONG),
    ],
)
def test_import_block_reason_rejects(overrides: dict[str, object], reason: str) -> None:
    assert import_block_reason(_remote(**overrides), get_settings()) == reason


def test_select_audio_file_prefers_mp3_then_falls_back() -> None:
    selected = select_audio_file(FILES)
    assert selected is not None
    assert selected["name"] == "track.mp3"


def test_select_audio_file_by_name() -> None:
    selected = select_audio_file(FILES, "track.flac")
    assert selected is not None
    assert selected["format"] == "Flac"


def test_select_audio_file_skips_non_audio() -> None:
    assert select_audio_file([{"name": "cover.jpg", "format": "JPEG"}]) is None


def test_parse_length_handles_hms_and_seconds() -> None:
    assert parse_length("212.5") == 212
    assert parse_length("1:02:03") == 3723
    assert parse_length("") is None
    assert parse_length(None) is None


def test_remote_from_item_requires_license() -> None:
    track = remote_from_item("item1", {"title": "Album"}, FILES)
    assert track is not None
    assert track.license_url is None
    assert import_block_reason(track, get_settings()) == BLOCK_LICENSE_MISSING


def test_remote_from_item_keeps_license_and_duration() -> None:
    track = remote_from_item("item1", {"title": "Album", "creator": ["A"], "licenseurl": CC_BY}, FILES)
    assert track is not None
    assert track.license_url == CC_BY
    assert track.artist == "A"
    assert track.remote_id == "item1/track.mp3"
    assert track.mime_type == "audio/mpeg"
    assert import_block_reason(track, get_settings()) is None


def test_unknown_provider_is_rejected() -> None:
    with pytest.raises(ValidationAppError):
        get_source(get_settings(), "unknown_source")


def test_youtube_provider_is_registered() -> None:
    assert get_source(get_settings(), "youtube").name == "youtube"
