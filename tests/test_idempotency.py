from uuid import uuid4

import pytest
from httpx import AsyncClient

from tests.helpers import approve_track, register_and_login


@pytest.mark.asyncio
async def test_upload_init_idempotent(client: AsyncClient, unique_email: str) -> None:
    headers = await register_and_login(client, unique_email)
    key = str(uuid4())
    payload = {
        "title": f"Song {uuid4()}",
        "artist_name": "Artist",
        "mime_type": "audio/mpeg",
        "size_bytes": 2048,
    }
    first = await client.post("/uploads/track/init", headers={**headers, "Idempotency-Key": key}, json=payload)
    second = await client.post("/uploads/track/init", headers={**headers, "Idempotency-Key": key}, json=payload)
    assert first.status_code == 200
    assert second.status_code == 200
    assert first.json()["upload_id"] == second.json()["upload_id"]
    assert first.json()["upload_url"] == second.json()["upload_url"]


@pytest.mark.asyncio
async def test_playlist_create_idempotent(client: AsyncClient, unique_email: str) -> None:
    headers = await register_and_login(client, unique_email)
    key = str(uuid4())
    payload = {"title": "Mix", "is_public": True}
    first = await client.post("/playlists", headers={**headers, "Idempotency-Key": key}, json=payload)
    second = await client.post("/playlists", headers={**headers, "Idempotency-Key": key}, json=payload)
    assert first.json()["id"] == second.json()["id"]


@pytest.mark.asyncio
async def test_like_is_idempotent(client: AsyncClient, app, unique_email: str) -> None:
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
    object_key = init.json()["object_key"]
    app.state.storage.put(object_key, b"ID3" + b"\x00" * 16, "audio/mpeg")
    complete = await client.post("/uploads/track/complete", headers=headers, json={"track_id": track_id})
    assert complete.status_code == 200
    await approve_track(track_id)
    first = await client.post(f"/tracks/{track_id}/like", headers=headers)
    second = await client.post(f"/tracks/{track_id}/like", headers=headers)
    assert first.status_code == 200
    assert second.status_code == 200
    assert first.json()["likes_count"] == second.json()["likes_count"]
