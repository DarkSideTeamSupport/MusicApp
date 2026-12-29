from typing import Any, Protocol

QUEUE_NAME = "default"


class JobQueue(Protocol):
    async def enqueue(self, name: str, *args: Any) -> None: ...


class MemoryJobQueue:
    def __init__(self) -> None:
        self.jobs: list[tuple[str, tuple[Any, ...]]] = []

    async def enqueue(self, name: str, *args: Any) -> None:
        self.jobs.append((name, args))


class ArqJobQueue:
    def __init__(self, redis: Any) -> None:
        self._redis = redis

    async def enqueue(self, name: str, *args: Any) -> None:
        await self._redis.enqueue_job(name, *args)
