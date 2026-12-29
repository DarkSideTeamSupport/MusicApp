from datetime import date, datetime
from uuid import UUID

from app.schemas.common import OrmModel
from app.schemas.track_list import GenreItem


class TrackDetail(OrmModel):
    id: UUID
    title: str
    artist_id: UUID
    artist_name: str
    album_id: UUID | None = None
    album_title: str | None = None
    duration_sec: int | None = None
    mime_type: str | None = None
    bitrate: int | None = None
    status: str
    likes_count: int
    plays_count: int
    source: str
    genres: list[GenreItem] = []
    created_at: datetime


class ArtistDetail(OrmModel):
    id: UUID
    name: str
    bio: str | None = None
    created_at: datetime


class AlbumDetail(OrmModel):
    id: UUID
    title: str
    artist_id: UUID
    artist_name: str
    release_date: date | None = None
    created_at: datetime
