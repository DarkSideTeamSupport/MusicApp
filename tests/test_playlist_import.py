import json

import pytest

from app.core.errors import ValidationAppError
from app.services.playlist_import import (
    PlaylistRef,
    parse_playlist_url,
    parse_spotify_embed,
    parse_yandex_playlist,
)

YANDEX_URL = "https://music.yandex.ru/playlists/lk.9e8e6f8b-d601-4b15-83ca-15e56f2421a9?utm_source=desktop&utm_medium=copy_link"
SPOTIFY_URL = "https://open.spotify.com/playlist/7xChFnwj03uOihCzoINKpM?si=_8E3HdHZTGGS0NfCqp-tDg"

SPOTIFY_HTML = (
    '<html><body><script id="__NEXT_DATA__" type="application/json">'
    + json.dumps(
        {
            "props": {
                "pageProps": {
                    "state": {
                        "data": {
                            "entity": {
                                "title": "Мне нравится",
                                "trackList": [
                                    {"title": "aromat", "subtitle": "gotlibgotlibgotlib", "duration": 79578},
                                    {"title": "Я в деле", "subtitle": "SLAVA MARLOW", "duration": 120000},
                                    {"title": "", "subtitle": "skip"},
                                ],
                            }
                        }
                    }
                }
            }
        },
        ensure_ascii=False,
    )
    + "</script></body></html>"
)

YANDEX_PAYLOAD = {
    "result": {
        "title": "Мне нравится",
        "trackCount": 2,
        "tracks": [
            {
                "track": {
                    "title": "aromat",
                    "durationMs": 79570,
                    "artists": [{"name": "gotlibgotlibgotlib"}],
                }
            },
            {
                "track": {
                    "title": "Пятница",
                    "durationMs": 155000,
                    "artists": [{"name": "Артист 1"}, {"name": "Артист 2"}],
                }
            },
            {"track": {"title": "", "artists": []}},
        ],
    }
}


def test_parse_yandex_url() -> None:
    ref = parse_playlist_url(YANDEX_URL)
    assert ref == PlaylistRef("yandex", "lk.9e8e6f8b-d601-4b15-83ca-15e56f2421a9")


def test_parse_spotify_url() -> None:
    assert parse_playlist_url(SPOTIFY_URL) == PlaylistRef("spotify", "7xChFnwj03uOihCzoINKpM")
    assert parse_playlist_url("https://open.spotify.com/intl-ru/playlist/7xChFnwj03uOihCzoINKpM") == (
        PlaylistRef("spotify", "7xChFnwj03uOihCzoINKpM")
    )
    assert parse_playlist_url("spotify:playlist:7xChFnwj03uOihCzoINKpM") == (
        PlaylistRef("spotify", "7xChFnwj03uOihCzoINKpM")
    )


def test_parse_url_rejects_unsupported() -> None:
    with pytest.raises(ValidationAppError):
        parse_playlist_url("https://example.com/playlist/123")
    with pytest.raises(ValidationAppError):
        parse_playlist_url("")


def test_parse_spotify_embed() -> None:
    title, entries = parse_spotify_embed(SPOTIFY_HTML)
    assert title == "Мне нравится"
    assert [(entry.title, entry.artist, entry.duration_sec) for entry in entries] == [
        ("aromat", "gotlibgotlibgotlib", 79),
        ("Я в деле", "SLAVA MARLOW", 120),
    ]


def test_parse_yandex_playlist() -> None:
    title, entries = parse_yandex_playlist(YANDEX_PAYLOAD)
    assert title == "Мне нравится"
    assert [(entry.title, entry.artist, entry.duration_sec) for entry in entries] == [
        ("aromat", "gotlibgotlibgotlib", 79),
        ("Пятница", "Артист 1, Артист 2", 155),
    ]


def test_parsers_reject_garbage() -> None:
    with pytest.raises(ValidationAppError):
        parse_spotify_embed("<html></html>")
    with pytest.raises(ValidationAppError):
        parse_yandex_playlist({})
