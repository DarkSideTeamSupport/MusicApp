from __future__ import annotations

from dataclasses import dataclass
from typing import Protocol


@dataclass(frozen=True)
class RemoteTrack:
    provider: str
    remote_id: str
    title: str
    artist: str
    source_url: str
    license_url: str | None = None
    album: str | None = None
    mime_type: str | None = None
    size_bytes: int | None = None
    duration_sec: int | None = None


class TrackSource(Protocol):
    name: str

    async def search(self, query: str, limit: int) -> list[RemoteTrack]: ...

    async def resolve(self, remote_id: str) -> RemoteTrack | None: ...

    async def download(self, remote: RemoteTrack, max_bytes: int) -> bytes: ...
