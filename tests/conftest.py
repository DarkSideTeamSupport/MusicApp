import os
from collections.abc import AsyncIterator
from uuid import uuid4

import pytest
from httpx import ASGITransport, AsyncClient
from sqlalchemy import text
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine

os.environ.setdefault("APP_SECRET_KEY", "test-secret-key-32-bytes-minimum")
os.environ.setdefault("DATABASE_URL", os.getenv("TEST_DATABASE_URL", "postgresql+asyncpg://misuc:misuc@localhost:5432/misuc"))
os.environ.setdefault("R2_ENDPOINT_URL", "http://localhost:9000")
os.environ.setdefault("R2_ACCESS_KEY_ID", "minioadmin")
os.environ.setdefault("R2_SECRET_ACCESS_KEY", "minioadmin")
os.environ.setdefault("R2_BUCKET", "misuc-audio")
os.environ.setdefault("REDIS_URL", "redis://localhost:6379/0")
os.environ.setdefault("APP_ENV", "local")

from app.cache.layered import LayeredCache
from app.cache.memory import MemoryCache
from app.core.config import get_settings
from app.core.database import init_engine
from app.main import create_app
from app.middleware.rate_limit import MemoryRateLimiter
from app.models import Base
from app.storage.memory import MemoryStorageClient
from app.workers.queue import MemoryJobQueue

get_settings.cache_clear()


@pytest.fixture
async def engine():
    settings = get_settings()
    engine = create_async_engine(settings.database_url, pool_pre_ping=True)
    async with engine.begin() as conn:
        await conn.execute(text("CREATE EXTENSION IF NOT EXISTS citext"))
        await conn.execute(text("CREATE EXTENSION IF NOT EXISTS pg_trgm"))
        await conn.run_sync(Base.metadata.create_all)
    yield engine
    await engine.dispose()


@pytest.fixture
async def app(engine):
    init_engine(get_settings())
    application = create_app()
    application.state.cache = LayeredCache(MemoryCache())
    application.state.storage = MemoryStorageClient()
    application.state.queue = MemoryJobQueue()
    application.state.rate_limiter = MemoryRateLimiter()
    return application


@pytest.fixture
async def client(app) -> AsyncIterator[AsyncClient]:
    transport = ASGITransport(app=app)
    async with AsyncClient(transport=transport, base_url="http://test") as ac:
        yield ac


@pytest.fixture
def unique_email() -> str:
    return f"user-{uuid4()}@example.com"
