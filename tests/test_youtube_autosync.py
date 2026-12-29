from app.core.config import get_settings
from app.services.sources.protocol import RemoteTrack
from app.services.youtube_autosync import autosync_queries, select_candidates


def track(video_id: str, duration: int | None) -> RemoteTrack:
    return RemoteTrack(
        provider="youtube",
        remote_id=video_id,
        title=f"Track {video_id}",
        artist="Artist",
        source_url=f"https://www.youtube.com/watch?v={video_id}",
        mime_type="audio/mpeg",
        duration_sec=duration,
    )


def test_autosync_queries_are_parsed() -> None:
    settings = get_settings().model_copy(
        update={"youtube_autosync_queries": "новинки 2026, хиты 2026 ,,"}
    )
    assert autosync_queries(settings) == ["новинки 2026", "хиты 2026"]


def test_default_queries_cover_2026() -> None:
    queries = autosync_queries(get_settings())
    assert queries and all("2026" in query for query in queries)


def test_select_candidates_skips_existing_and_long() -> None:
    remotes = [
        track("new1", 200),
        track("already", 190),
        track("too_long", 1200),
        track("new2", None),
    ]
    chosen = select_candidates(remotes, {"already"}, 900, 5)
    assert [item.remote_id for item in chosen] == ["new1", "new2"]


def test_select_candidates_respects_limit() -> None:
    remotes = [track("a1", 100), track("a2", 100), track("a3", 100)]
    assert [item.remote_id for item in select_candidates(remotes, set(), 900, 2)] == ["a1", "a2"]
    assert select_candidates(remotes, set(), 900, 0) == []


def test_worker_registers_autosync() -> None:
    from app.workers.settings import WorkerSettings, autosync_minutes

    names = [getattr(function, "__name__", "") for function in WorkerSettings.functions]
    assert "extract_track_metadata" in names
    assert "autosync_youtube" in names
    minutes = autosync_minutes()
    assert minutes and all(0 <= minute < 60 for minute in minutes)
