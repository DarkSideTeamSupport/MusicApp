from uuid import uuid4

import pytest
from httpx import AsyncClient

from tests.helpers import register_and_login


@pytest.mark.asyncio
async def test_playlist_idor(client: AsyncClient) -> None:
    owner = await register_and_login(client, f"owner-{uuid4()}@example.com")
    stranger = await register_and_login(client, f"stranger-{uuid4()}@example.com")
    created = await client.post(
        "/playlists",
        headers={**owner, "Idempotency-Key": str(uuid4())},
        json={"title": "Secret", "is_public": False},
    )
    playlist_id = created.json()["id"]
    leaked = await client.get(f"/playlists/{playlist_id}", headers=stranger)
    patched = await client.patch(
        f"/playlists/{playlist_id}",
        headers=stranger,
        json={"title": "Hacked"},
    )
    assert leaked.status_code == 403
    assert patched.status_code == 403


@pytest.mark.asyncio
async def test_admin_forbidden_for_user(client: AsyncClient, unique_email: str) -> None:
    headers = await register_and_login(client, unique_email)
    response = await client.get("/admin/users", headers=headers)
    assert response.status_code == 403


@pytest.mark.asyncio
async def test_invalid_audio_mime(client: AsyncClient, unique_email: str) -> None:
    headers = await register_and_login(client, unique_email)
    response = await client.post(
        "/uploads/track/init",
        headers={**headers, "Idempotency-Key": str(uuid4())},
        json={
            "title": f"Song {uuid4()}",
            "artist_name": "Artist",
            "mime_type": "application/x-msdownload",
            "size_bytes": 1024,
        },
    )
    assert response.status_code == 422


@pytest.mark.asyncio
async def test_extra_fields_forbidden(client: AsyncClient, unique_email: str) -> None:
    response = await client.post(
        "/auth/register",
        json={
            "email": unique_email,
            "password": "password1",
            "display_name": "A",
            "role": "admin",
        },
    )
    assert response.status_code == 422
