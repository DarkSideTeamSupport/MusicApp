import time
from typing import Any

from cachetools import LRUCache


class MemoryCache:
    def __init__(self, maxsize: int = 4096) -> None:
        self._store: LRUCache[str, tuple[float, Any]] = LRUCache(maxsize=maxsize)

    def get(self, key: str) -> Any | None:
        item = self._store.get(key)
        if item is None:
            return None
        expires_at, value = item
        if expires_at < time.time():
            self._store.pop(key, None)
            return None
        return value

    def set(self, key: str, value: Any, ttl: int) -> None:
        self._store[key] = (time.time() + ttl, value)

    def delete(self, key: str) -> None:
        self._store.pop(key, None)

    def delete_prefix(self, prefix: str) -> None:
        for key in [item for item in self._store.keys() if item.startswith(prefix)]:
            self._store.pop(key, None)
