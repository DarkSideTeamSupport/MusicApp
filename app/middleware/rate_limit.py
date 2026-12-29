import time
from collections import defaultdict

from fastapi import Request

from app.core.config import Settings
from app.core.errors import RateLimitError


class MemoryRateLimiter:
    def __init__(self) -> None:
        self._hits: dict[str, list[float]] = defaultdict(list)

    def hit(self, key: str, limit: int, window: int = 60) -> None:
        now = time.time()
        bucket = [stamp for stamp in self._hits[key] if now - stamp < window]
        if len(bucket) >= limit:
            self._hits[key] = bucket
            raise RateLimitError()
        bucket.append(now)
        self._hits[key] = bucket


class RedisRateLimiter:
    def __init__(self, redis) -> None:  # type: ignore[no-untyped-def]
        self._redis = redis

    async def hit(self, key: str, limit: int, window: int = 60) -> None:
        window_id = int(time.time() // window)
        redis_key = f"rl:{key}:{window_id}"
        count = await self._redis.incr(redis_key)
        if count == 1:
            await self._redis.expire(redis_key, window)
        if count > limit:
            raise RateLimitError()


def client_ip(request: Request) -> str:
    forwarded = request.headers.get("x-forwarded-for")
    if forwarded:
        return forwarded.split(",")[0].strip()
    return request.client.host if request.client else "unknown"


async def enforce_rate_limit(request: Request, bucket: str, limit: int) -> None:
    limiter = request.app.state.rate_limiter
    ident = getattr(request.state, "user_id", None) or client_ip(request)
    key = f"{bucket}:{ident}"
    if hasattr(limiter, "hit") and callable(limiter.hit):
        result = limiter.hit(key, limit)
        if hasattr(result, "__await__"):
            await result


def limit_for(settings: Settings, bucket: str) -> int:
    if bucket == "auth":
        return settings.rate_limit_auth_per_minute
    if bucket == "upload":
        return settings.rate_limit_upload_per_minute
    return settings.rate_limit_default_per_minute
