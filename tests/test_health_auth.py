import pytest
from httpx import AsyncClient

from tests.helpers import register_and_login


@pytest.mark.asyncio
async def test_health(client: AsyncClient) -> None:
    response = await client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "ok"


@pytest.mark.asyncio
async def test_register_conflict(client: AsyncClient, unique_email: str) -> None:
    payload = {"email": unique_email, "password": "password1", "display_name": "A"}
    first = await client.post("/auth/register", json=payload)
    second = await client.post("/auth/register", json=payload)
    assert first.status_code == 201
    assert second.status_code == 409


@pytest.mark.asyncio
async def test_login_generic_error(client: AsyncClient, unique_email: str) -> None:
    missing = await client.post("/auth/login", json={"email": unique_email, "password": "password1"})
    await client.post(
        "/auth/register",
        json={"email": unique_email, "password": "password1", "display_name": "A"},
    )
    wrong = await client.post("/auth/login", json={"email": unique_email, "password": "password2"})
    assert missing.status_code == 401
    assert wrong.status_code == 401
    assert missing.json()["error"]["message"] == wrong.json()["error"]["message"]


@pytest.mark.asyncio
async def test_me_requires_auth(client: AsyncClient) -> None:
    response = await client.get("/me")
    assert response.status_code == 401


@pytest.mark.asyncio
async def test_refresh_rotation(client: AsyncClient, unique_email: str) -> None:
    tokens = await register_and_login(client, unique_email)
    first = await client.post("/auth/refresh", json={"refresh_token": tokens["refresh"]})
    second = await client.post("/auth/refresh", json={"refresh_token": tokens["refresh"]})
    assert first.status_code == 200
    assert second.status_code == 401
