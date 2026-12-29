from app.services.sources.muzkit import parse_search_html, parse_track_page

BASE = "https://muzkit.net"

SEARCH_HTML = """
<div class="muzv-item fx-row fx-middle js-item" data-track="https://muzkit.net/uploads/music/2026/12/Ten_Belye_rozy.mp3"
data-title="Белые розы" data-artist="Тень" data-img="/templates/kit/dleimages/no_image.svg">
<div class="muzv-play fx-col fx-center anim js-play"><span class="fas fa-play"></span></div>
<a class="muzv-link fx-1 fx-row fx-middle" href="https://muzkit.net/2446-ten-belye-rozy.html">
<div class="muzv-link fx-1"><div class="muzv-title nowrap">Белые розы</div>
<div class="muzv-subtitle nowrap">Тень</div> </div> </a> <div class="muzv-time">4:28</div> </div>
<div class="muzv-item fx-row fx-middle js-item" data-track="https://muzkit.net/uploads/music/2026/11/Damir_Shatunov_Belye_rozy_Cover.mp3"
data-title="Белые розы (Cover)" data-artist="Дамир Шатунов" data-img="/templates/kit/dleimages/no_image.svg">
<a class="muzv-link fx-1 fx-row fx-middle" href="https://muzkit.net/1441-damir-shatunov-belye-rozy-cover.html">
<div class="muzv-title nowrap">Белые розы (Cover)</div> </a> <div class="muzv-time">3:20</div> </div>
"""

TRACK_PAGE = """
<html><body>
<h1 class="razdel-title razdel-header">Тень - Белые розы</h1>
<ul><li><span>Продолжительность:</span> <span>4:28</span></li></ul>
<div class="muzv-item fx-row fx-middle js-item fctrl" data-track="https://muzkit.net/uploads/music/2026/12/Ten_Belye_rozy.mp3"
data-title="Белые розы" data-artist="Тень" data-img="/templates/kit/dleimages/no_image.svg">
<a href="https://muzkit.net/uploads/music/2026/12/Ten_Belye_rozy.mp3" class="fdl btn" download>Скачать трек</a> </div>
<div class="muzv-item fx-row fx-middle js-item sect-col" data-track="https://muzkit.net/uploads/music/2026/11/Damir_Shatunov_Belye_rozy_Cover.mp3"
data-title="Белые розы (Cover)" data-artist="Дамир Шатунов" data-img="/templates/kit/dleimages/no_image.svg"></div>
</body></html>
"""


def test_parse_search_html_reads_items() -> None:
    items = parse_search_html(SEARCH_HTML, BASE, 10)
    assert [item.remote_id for item in items] == [
        "2446-ten-belye-rozy",
        "1441-damir-shatunov-belye-rozy-cover",
    ]
    first = items[0]
    assert first.provider == "muzkit"
    assert first.title == "Белые розы"
    assert first.artist == "Тень"
    assert first.duration_sec == 268
    assert first.mime_type == "audio/mpeg"
    assert first.source_url == "https://muzkit.net/uploads/music/2026/12/Ten_Belye_rozy.mp3"


def test_parse_search_html_respects_limit() -> None:
    assert len(parse_search_html(SEARCH_HTML, BASE, 1)) == 1


def test_parse_track_page_matches_by_slug_and_reads_duration() -> None:
    track = parse_track_page(TRACK_PAGE, BASE, "2446-ten-belye-rozy")
    assert track is not None
    assert track.remote_id == "2446-ten-belye-rozy"
    assert track.title == "Белые розы"
    assert track.artist == "Тень"
    assert track.duration_sec == 268
    assert track.source_url == "https://muzkit.net/uploads/music/2026/12/Ten_Belye_rozy.mp3"


def test_parse_track_page_returns_none_without_match() -> None:
    assert parse_track_page(TRACK_PAGE, BASE, "9999-unknown-track") is None
