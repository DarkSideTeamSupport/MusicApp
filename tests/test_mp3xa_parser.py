from app.services.sources.mp3xa import parse_search_html, parse_track_page, slug_from_href

BASE = "https://mp3xa.me"

SEARCH_HTML = """
<div class="songs-wrap action_wrap">
<div class="plyr-item" data-id="102109" >
<span class="status fixed">1</span>
<div class="name"><a href="https://mp3xa.me/singer/miyagi/">MiyaGi</a></div>
<div class="song_name"> <a href="/novye_pesni/102109-miyagi-syn.html">Сын</a> </div>
<div class="time-keep"> <span class="duration">03:31</span> </div>
<a href="/novye_pesni/102109-miyagi-syn.html" class="download_btn" title="Скачать">Скачать</a>
<div class="maudio"> <div class="audio-control">
<a class="play" data-url="https://cdn.mp3xa.me/qElrBDsqHkrd8BF08kVNNA/1798593842/L29ubGluZS9tcDMvMjAxNi8wMi9OYQ"
data-url_lq="https://cdn.mp3xa.me/lq/1798593842/L29ubGluZQ"></a>
</div> </div> <span class="plyr-item__btn-add js-btn-add-mp3" data-id="102109"></span></div>
<div class="plyr-item" data-id="593316" >
<div class="name"><a href="https://mp3xa.me/singer/miyagi/">MiyaGi</a></div>
<div class="song_name"> <a href="/track/593316-miyagi-dom.html">Дом</a> </div>
<div class="time-keep"> <span class="duration">03:17</span> </div>
<div class="maudio"> <div class="audio-control">
<a class="play" data-url="https://cdn.mp3xa.me/5rhx5Sr9I3E1BQKfa9NTaw/1798593842/L25ubGluZQ"></a>
</div> </div> </div>
</div>
"""

TRACK_PAGE = """
<div class="mp3-block main_song"><div class="songs-wrap action_wrap">
<div class="plyr-item main_song" data-id="313441">
<div class="name"> <span class="plyr-item__artist-name js-song-artist-name">
<a href="/singer/surganova/" itemprop="byArtist"><meta itemprop="name" content="Сурганова и Оркестр">Сурганова и Оркестр</a></span>
<span class="plyr-item__name-delimiter"> - </span>
<span class="plyr-item__song-name js-song-song-name"> <a href="https://mp3xa.me/track/313441-surganova-i-orkestr-angel-angel.html"
itemprop="url"> <span itemprop="name">Ангел, Ангел</span> </a></span> </div>
<a href="https://cdn.mp3xa.me/dl/1798594548/L21wMy9h.mp3" class="download_btn">Скачать</a>
<div class="time-keep"> <span class="duration">03:22</span> </div>
<div class="maudio visible"> <div class="audio-control">
<a class="play" data-url="https://cdn.mp3xa.me/VFOLq6Kv1z_gBG8AGDcZ0w/1798594548/L29ubGluZS9tcDMvMjAyMC8wMQ"
data-url_lq="https://cdn.mp3xa.me/lq/1798594548/L29ubGluZQ"></a>
</div> </div> <span class="plyr-item__btn-add js-btn-add-mp3" data-id="313441" ></span></div>
</div></div>
"""


def test_parse_search_html_reads_items() -> None:
    items = parse_search_html(SEARCH_HTML, BASE, 10)
    assert [item.remote_id for item in items] == [
        "novye_pesni/102109-miyagi-syn",
        "track/593316-miyagi-dom",
    ]
    first = items[0]
    assert first.provider == "mp3xa"
    assert first.title == "Сын"
    assert first.artist == "MiyaGi"
    assert first.duration_sec == 211
    assert first.mime_type == "audio/mpeg"
    assert first.source_url.startswith("https://cdn.mp3xa.me/qElrBDsqHkrd8BF08kVNNA/")


def test_parse_search_html_respects_limit() -> None:
    assert len(parse_search_html(SEARCH_HTML, BASE, 1)) == 1


def test_parse_track_page_reads_main_song() -> None:
    track = parse_track_page(TRACK_PAGE, "track/313441-surganova-i-orkestr-angel-angel")
    assert track is not None
    assert track.title == "Ангел, Ангел"
    assert track.artist == "Сурганова и Оркестр"
    assert track.duration_sec == 202
    assert track.mime_type == "audio/mpeg"
    assert track.source_url.startswith("https://cdn.mp3xa.me/VFOLq6Kv1z_gBG8AGDcZ0w/")


def test_parse_track_page_falls_back_to_track_id() -> None:
    track = parse_track_page(TRACK_PAGE, "313441")
    assert track is not None
    assert track.title == "Ангел, Ангел"


def test_parse_track_page_returns_none_without_match() -> None:
    assert parse_track_page(TRACK_PAGE, "track/999-unknown") is None


def test_slug_from_href_handles_absolute_and_relative() -> None:
    assert slug_from_href("https://mp3xa.me/track/1-a.html") == "track/1-a"
    assert slug_from_href("/novye_pesni/2-b.html") == "novye_pesni/2-b"
