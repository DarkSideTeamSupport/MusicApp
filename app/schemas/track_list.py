from datetime import datetime
from uuid import UUID

from app.schemas.common import OrmModel


class TrackListItem(OrmModel):
    id: UUID
    title: str
    artist_id: UUID
    artist_name: str
    album_id: UUID | None = None
    duration_sec: int | None = None
    likes_count: int
    plays_count: int
    created_at: datetime


class ArtistListItem(OrmModel):
    id: UUID
    name: str


class AlbumListItem(OrmModel):
    id: UUID
    title: str
    artist_id: UUID
    artist_name: str


class GenreItem(OrmModel):
    id: UUID
    name: str
    slug: str
