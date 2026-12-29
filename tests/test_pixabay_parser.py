from app.services.sources.pixabay import (
    parse_iso_duration,
    parse_item_page,
    parse_results,
    parse_search_ld,
    slug_from_href,
)

BASE = "https://pixabay.com"

BOOTSTRAP = {
    "page": {
        "results": [
            {
                "id": 634887,
                "name": "Soft Ambient",
                "duration": 246,
                "href": "/music/ambient-soft-ambient-634887/",
                "sources": {"src": "https://cdn.pixabay.com/audio/2026/11/16/audio_3906695995.mp3"},
                "user": {"id": 1, "username": "Sub_Clair"},
            },
            {
                "id": 464862,
                "name": "Weiße Rosen aus Athen",
                "duration": 186,
                "href": "/music/greece-wei%C3%9Fe-rosen-aus-athen-464862/",
                "sources": {"src": "https://cdn.pixabay.com/audio/2026/01/12/audio_37b1867be7.mp3"},
                "user": {"id": 2, "username": "bernhardsbl51"},
            },
            {"id": 1, "name": "Broken", "href": "/music/broken-1/", "sources": {}},
        ]
    }
}

SEARCH_LD = """
<script type="application/ld+json">
{"@type":"SearchResultsPage","mainEntity":{"@type":"ItemList","itemListElement":[
 {"@type":"ListItem","position":1,"item":{"@type":"MusicRecording","name":"Soft Ambient",
  "url":"https://pixabay.com/music/ambient-soft-ambient-634887/",
  "author":{"@type":"Person","name":"Sub_Clair"},"duration":"PT4M6S","encodingFormat":"audio/mpeg"}}]}}
</script>
"""

ITEM_PAGE = """
<html><head><title>Soft Ambient</title></head><body>
<script type="application/ld+json">
{"@context":"https://schema.org","@type":["MusicRecording","AudioObject"],
 "name":"Soft Ambient","duration":"PT4M6S","encodingFormat":"audio/mpeg",
 "author":{"@type":"Person","name":"Sub_Clair"},
 "contentUrl":"https://cdn.pixabay.com/download/audio/2026/11/16/audio_3906695995.mp3?filename=sub_clair-soft-ambient-634887.mp3"}
</script>
</body></html>
"""


def test_parse_results_reads_bootstrap_payload() -> None:
    items = parse_results(BOOTSTRAP, 10)
    assert [item.remote_id for item in items] == [
        "ambient-soft-ambient-634887",
        "greece-weiße-rosen-aus-athen-464862",
    ]
    first = items[0]
    assert first.provider == "pixabay"
    assert first.title == "Soft Ambient"
    assert first.artist == "Sub_Clair"
    assert first.duration_sec == 246
    assert first.mime_type == "audio/mpeg"
    assert first.source_url == "https://cdn.pixabay.com/audio/2026/11/16/audio_3906695995.mp3"


def test_parse_results_handles_bad_payload() -> None:
    assert parse_results(None, 10) == []
    assert parse_results({"page": {"results": "nope"}}, 10) == []


def test_parse_results_respects_limit() -> None:
    assert len(parse_results(BOOTSTRAP, 1)) == 1


def test_parse_search_ld_reads_music_recordings() -> None:
    items = parse_search_ld(SEARCH_LD, BASE, 10)
    assert len(items) == 1
    assert items[0].remote_id == "ambient-soft-ambient-634887"
    assert items[0].title == "Soft Ambient"
    assert items[0].artist == "Sub_Clair"
    assert items[0].duration_sec == 246
    assert items[0].source_url == f"{BASE}/music/ambient-soft-ambient-634887/"


def test_parse_item_page_reads_content_url() -> None:
    track = parse_item_page(ITEM_PAGE, BASE, "ambient-soft-ambient-634887")
    assert track is not None
    assert track.title == "Soft Ambient"
    assert track.artist == "Sub_Clair"
    assert track.duration_sec == 246
    assert track.source_url.startswith("https://cdn.pixabay.com/download/audio/2026/11/16/audio_3906695995.mp3")


def test_parse_item_page_returns_none_without_audio() -> None:
    assert parse_item_page("<html><body>403 Forbidden</body></html>", BASE, "slug") is None


def test_parse_iso_duration() -> None:
    assert parse_iso_duration("PT4M6S") == 246
    assert parse_iso_duration("PT1H2M3S") == 3723
    assert parse_iso_duration("bad") is None
    assert parse_iso_duration(None) is None


def test_slug_from_href() -> None:
    assert slug_from_href("/music/ambient-soft-ambient-634887/") == "ambient-soft-ambient-634887"
    assert slug_from_href("https://pixabay.com/music/greece-wei%C3%9Fe-rosen-aus-athen-464862/") == (
        "greece-weiße-rosen-aus-athen-464862"
    )
    assert slug_from_href(None) is None
