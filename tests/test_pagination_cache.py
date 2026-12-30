from uuid import uuid4

import pytest
from httpx import AsyncClient
from sqlalchemy import event

from tests.helpers import approve_track, register_and_login


@pytest.mark.asyncio
async def test_tracks_keyset_page(client: AsyncClient) -> None:
    first = await client.get("/tracks", params={"limit": 1})
    assert first.status_code == 200
    body = first.json()
    assert "items" in body
    assert body.get("next_cursor") is None or isinstance(body.get("next_cursor"), str)


@pytest.mark.asyncio
async def test_search_cache_hit(client: AsyncClient, app) -> None:
    first = await client.get("/search", params={"q": "ab", "type": "track"})
    second = await client.get("/search", params={"q": "ab", "type": "track"})
    assert first.status_code == 200
    assert second.status_code == 200
    cached = await app.state.cache.get("v1:search:track:ab:-:20")
    assert cached is not None


@pytest.mark.asyncio
async def test_list_tracks_query_count_stable(client: AsyncClient, engine) -> None:
    statements: list[str] = []

    def before_cursor(conn, cursor, statement, parameters, context, executemany):  # type: ignore[no-untyped-def]
        statements.append(statement)

    event.listen(engine.sync_engine, "before_cursor_execute", before_cursor)
    statements.clear()
    await client.get("/tracks", params={"limit": 5})
    small = len(statements)
    statements.clear()
    await client.get("/tracks", params={"limit": 20})
    large = len(statements)
    event.remove(engine.sync_engine, "before_cursor_execute", before_cursor)
    assert large <= small + 1


@pytest.mark.asyncio
async def test_play_id_retry(client: AsyncClient, app, unique_email: str) -> None:
    headers = await register_and_login(client, unique_email)
    init = await client.post(
        "/uploads/track/init",
        headers={**headers, "Idempotency-Key": str(uuid4())},
        json={
            "title": f"Song {uuid4()}",
            "artist_name": "Artist",
            "mime_type": "audio/mpeg",
            "size_bytes": 12,
        },
    )
    track_id = init.json()["upload_id"]
    app.state.storage.put(init.json()["object_key"], b"ID3" + b"\x00" * 16, "audio/mpeg")
    await client.post("/uploads/track/complete", headers=headers, json={"track_id": track_id})
    await approve_track(track_id)
    play_id = str(uuid4())
    first = await client.post(f"/tracks/{track_id}/play", headers=headers, json={"play_id": play_id})
    second = await client.post(f"/tracks/{track_id}/play", headers=headers, json={"play_id": play_id})
    assert first.json()["counted"] is True
    assert second.json()["counted"] is False
    assert first.json()["plays_count"] == second.json()["plays_count"]



