from typing import Any

from app.cache.memory import MemoryCache
from app.cache.redis_cache import RedisCache


class LayeredCache:
    def __init__(self, memory: MemoryCache, redis: RedisCache | None = None) -> None:
        self._memory = memory
        self._redis = redis

    async def get(self, key: str) -> Any | None:
        local = self._memory.get(key)
        if local is not None:
            return local
        if self._redis is None:
            return None
        remote = await self._redis.get(key)
        if remote is not None:
            self._memory.set(key, remote, ttl=15)
        return remote

    async def set(self, key: str, value: Any, ttl: int) -> None:
        self._memory.set(key, value, ttl)
        if self._redis is not None:
            await self._redis.set(key, value, ttl)

    async def delete(self, key: str) -> None:
        self._memory.delete(key)
        if self._redis is not None:
            await self._redis.delete(key)

    async def delete_prefix(self, prefix: str) -> None:
        self._memory.delete_prefix(prefix)
        if self._redis is not None:
            await self._redis.delete_prefix(prefix)
