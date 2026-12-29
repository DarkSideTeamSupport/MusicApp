from app.services.sources.drivemusic import parse_search_html, parse_track_page, split_label

BASE = "https://drivemusic.club"

ITEM = """
<div class="music-popular-wrapper"><div class="music-popular__item"> <div class="popular-play">
<div class="btn_player" > <button aria-label="Воспроизвести"
data-url="https://cdn5.drivemusic.club/dl/online/7f4LTAYhu32FJzGApAv-BQ/1798594550/download_music/2019/05/sladkijj-son-alye-rozy.mp3"
class="popular-play__item"><span class="icon-music-player-play icon-js"></span></button> </div>
<div class="popular-play-name"><a href="/rus_pesni_90/183218-sladkijj-son-alye-rozy.html"
class="popular-play-author">Алые розы</a><div class='popular-play-composition'><a
href="/artist/sladkijj-son.html">Сладкий Сон</a> </div></div> </div> <div class="popular-download">
<div class="popular-download-date">320 kbps</div> <div class="popular-download-number">05:52</div>
<a href="/rus_pesni_90/183218-sladkijj-son-alye-rozy.html" class="popular-download-link">Скачать</a>
</div> </div> <div class="popular-progress"></div></div>
<div class="music-popular-wrapper"><div class="music-popular__item"> <div class="popular-play">
<div class="btn_player" > <button aria-label="Воспроизвести"
data-url="https://cdn4.drivemusic.club/dl/online/yuxLO6ttRJcScnUt3oGSzg/1798594550/download_music/2018/05/sergejj-piskun-alye-rozy.mp3"
class="popular-play__item"></button> </div>
<div class="popular-play-name"><a href="/shanson/134562-sergejj-piskun-alye-rozy.html"
class="popular-play-author">Алые Розы</a><div class='popular-play-composition'><a
href="/artist/sergejj-piskun.html">Сергей Пискун</a> </div></div> </div> <div class="popular-download">
<div class="popular-download-date">320 kbps</div> <div class="popular-download-number">04:11</div>
</div> </div></div>
"""

TRACK_PAGE = """
<html><head><title>Сладкий Сон - Алые розы - скачать и слушать бесплатно</title></head><body>
<h1>Сладкий Сон - Алые розы</h1>
<button data-url="https://cdn2.drivemusic.club/dl/online/other/1798594550/download_music/2021/01/other-track.mp3"></button>
<button data-url="https://cdn5.drivemusic.club/dl/online/fresh/1798599999/download_music/2019/05/sladkijj-son-alye-rozy.mp3"></button>
</body></html>
"""


def test_parse_search_html_reads_items() -> None:
    items = parse_search_html(ITEM, BASE, 10)
    assert [item.remote_id for item in items] == [
        "rus_pesni_90/183218-sladkijj-son-alye-rozy",
        "shanson/134562-sergejj-piskun-alye-rozy",
    ]
    first = items[0]
    assert first.provider == "drivemusic"
    assert first.title == "Алые розы"
    assert first.artist == "Сладкий Сон"
    assert first.duration_sec == 352
    assert first.mime_type == "audio/mpeg"
    assert first.source_url.startswith("https://cdn5.drivemusic.club/dl/online/7f4LTAYhu32FJzGApAv-BQ/")
    assert items[1].artist == "Сергей Пискун"
    assert items[1].duration_sec == 251


def test_parse_search_html_respects_limit() -> None:
    assert len(parse_search_html(ITEM, BASE, 1)) == 1


def test_parse_search_html_skips_blocks_without_title() -> None:
    html = '<div class="music-popular__item"><div class="popular-download"></div></div>'
    assert parse_search_html(html, BASE, 10) == []


def test_parse_track_page_picks_matching_audio() -> None:
    track = parse_track_page(TRACK_PAGE, BASE, "rus_pesni_90/183218-sladkijj-son-alye-rozy")
    assert track is not None
    assert track.title == "Алые розы"
    assert track.artist == "Сладкий Сон"
    assert track.mime_type == "audio/mpeg"
    assert track.source_url.endswith("sladkijj-son-alye-rozy.mp3")


def test_parse_track_page_returns_none_without_audio() -> None:
    assert parse_track_page("<html><body>404</body></html>", BASE, "shanson/1-track") is None


def test_split_label() -> None:
    assert split_label("MiyaGi - Angel") == ("MiyaGi", "Angel")
    assert split_label("Одинокий") == ("Unknown artist", "Одинокий")
