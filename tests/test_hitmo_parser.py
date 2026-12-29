import pytest

from app.services.sources.hitmo import (
    audio_url_in,
    mime_for_url,
    parse_search_html,
    parse_track_page,
    split_artist_title,
)

BASE = "https://music.hitmo.net"

JSON_HTML = """
<html><head><title>Поиск</title></head><body>
<script type="application/json" id="__NEXT_DATA__">
{"props":{"pageProps":{"tracks":[
  {"id":4326884,"title":"Группа крови","artists":[{"name":"Виктор Цой"}],
   "audio":"/audio/4326884.mp3","duration":252},
  {"id":4326885,"title":"Звезда по имени Солнце","artist":"Кино","duration":220}
]}}}
</script>
</body></html>
"""

BUTTON_HTML = """
<html><body>
<div class="track-row">
  <a href="/tracks/4326884">Виктор Цой - Группа крови</a>
  <button title="Скачать трек Виктор Цой - Группа крови" aria-label="Скачать трек Виктор Цой - Группа крови"
          data-id="4326884" class="__adv_download z-10 flex h-6 w-6"></button>
</div>
</body></html>
"""

TRACK_PAGE_HTML = """
<html><head><title>Виктор Цой - Группа крови слушать онлайн</title></head><body>
<audio src="https://dl.hitmo.net/files/4326884.mp3" preload="none"></audio>
<button title="Скачать трек Виктор Цой - Группа крови" class="__adv_download" data-id="4326884"></button>
</body></html>
"""


def test_audio_url_in_handles_protocol_relative() -> None:
    assert audio_url_in('src="//dl.hitmo.net/a.mp3?t=1"') == "https://dl.hitmo.net/a.mp3?t=1"


def test_mime_for_url() -> None:
    assert mime_for_url("https://dl.hitmo.net/a.mp3") == "audio/mpeg"
    assert mime_for_url("https://dl.hitmo.net/a.flac") == "audio/flac"
    assert mime_for_url("https://dl.hitmo.net/a.bin") is None


def test_split_artist_title() -> None:
    assert split_artist_title("Скачать трек Виктор Цой - Группа крови") == ("Виктор Цой", "Группа крови")
    assert split_artist_title("Скачать трек Одинокий") == ("Unknown artist", "Одинокий")


def test_parse_search_html_reads_json_payload() -> None:
    items = parse_search_html(JSON_HTML, BASE, 10)
    assert [item.remote_id for item in items] == ["4326884", "4326885"]
    first = items[0]
    assert first.title == "Группа крови"
    assert first.artist == "Виктор Цой"
    assert first.duration_sec == 252
    assert first.mime_type == "audio/mpeg"
    assert first.source_url == f"{BASE}/audio/4326884.mp3"
    assert items[1].artist == "Кино"
    assert items[1].mime_type is None


def test_parse_search_html_reads_download_button() -> None:
    items = parse_search_html(BUTTON_HTML, BASE, 10)
    assert len(items) == 1
    assert items[0].remote_id == "4326884"
    assert items[0].artist == "Виктор Цой"
    assert items[0].title == "Группа крови"
    assert items[0].source_url == f"{BASE}/tracks/4326884"


def test_parse_search_html_respects_limit() -> None:
    assert len(parse_search_html(JSON_HTML, BASE, 1)) == 1


def test_parse_track_page_finds_audio_flag() -> None:
    track = parse_track_page(TRACK_PAGE_HTML, BASE, "4326884")
    assert track is not None
    assert track.source_url == "https://dl.hitmo.net/files/4326884.mp3"
    assert track.mime_type == "audio/mpeg"


def test_parse_track_page_returns_none_without_audio() -> None:
    assert parse_track_page("<html><body>403 Forbidden</body></html>", BASE, "4326884") is None


@pytest.mark.parametrize("payload", [JSON_HTML, BUTTON_HTML])
def test_parse_search_html_ignores_unparsable_json(payload: str) -> None:
    html = payload.replace("</body>", '<script type="application/json">{bad json</script></body>')
    assert parse_search_html(html, BASE, 10)
