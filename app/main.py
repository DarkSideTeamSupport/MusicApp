from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.middleware.gzip import GZipMiddleware
from fastapi.responses import ORJSONResponse
from redis.asyncio import Redis

from app.api.router import api_router
from app.cache.layered import LayeredCache
from app.cache.memory import MemoryCache
from app.cache.redis_cache import RedisCache
from app.core.config import get_settings
from app.core.database import dispose_engine, init_engine
from app.core.error_handlers import register_error_handlers
from app.core.logging_setup import setup_logging
from app.middleware.rate_limit import MemoryRateLimiter, RedisRateLimiter
from app.middleware.request_context import RequestContextMiddleware
from app.middleware.security_headers import SecurityHeadersMiddleware
from app.middleware.timing import TimingMiddleware
from app.storage.factory import build_storage
from app.workers.queue import QUEUE_NAME, ArqJobQueue, MemoryJobQueue


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = get_settings()
    setup_logging(settings.app_debug)
    init_engine(settings)
    redis = Redis.from_url(settings.redis_url, decode_responses=True)
    app.state.redis = redis
    app.state.cache = LayeredCache(MemoryCache(), RedisCache(redis))
    app.state.storage = build_storage(settings)
    app.state.rate_limiter = RedisRateLimiter(redis)
    try:
        from arq import create_pool
        from arq.connections import RedisSettings

        pool = await create_pool(
            RedisSettings.from_dsn(settings.redis_url), default_queue_name=QUEUE_NAME
        )
        app.state.arq = pool
        app.state.queue = ArqJobQueue(pool)
    except Exception:
        app.state.queue = MemoryJobQueue()
    yield
    await redis.aclose()
    await dispose_engine()


def create_app() -> FastAPI:
    settings = get_settings()
    app = FastAPI(
        title="Misuc API",
        default_response_class=ORJSONResponse,
        lifespan=lifespan,
        docs_url=None if settings.is_prod else "/docs",
        redoc_url=None,
    )
    app.add_middleware(GZipMiddleware, minimum_size=500)
    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.cors_origin_list,
        allow_credentials=True,
        allow_methods=["GET", "POST", "PATCH", "PUT", "DELETE"],
        allow_headers=["Authorization", "Content-Type", "Idempotency-Key", "X-Request-Id"],
    )
    app.add_middleware(SecurityHeadersMiddleware)
    app.add_middleware(TimingMiddleware)
    app.add_middleware(RequestContextMiddleware)
    register_error_handlers(app)
    app.include_router(api_router)
    return app


app = create_app()
