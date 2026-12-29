import time

import pytest
from httpx import AsyncClient


@pytest.mark.asyncio
async def test_health_latency(client: AsyncClient) -> None:
    started = time.perf_counter()
    response = await client.get("/health")
    elapsed_ms = (time.perf_counter() - started) * 1000
    assert response.status_code == 200
    assert elapsed_ms < 200
