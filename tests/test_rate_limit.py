import pytest
from httpx import AsyncClient


@pytest.mark.asyncio
async def test_auth_rate_limit(client: AsyncClient, app) -> None:
    app.state.rate_limiter = type(app.state.rate_limiter)()
    last_status = 200
    for _ in range(12):
        response = await client.post(
            "/auth/login",
            json={"email": "nobody@example.com", "password": "password1"},
        )
        last_status = response.status_code
        if last_status == 429:
            break
    assert last_status == 429
