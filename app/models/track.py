from datetime import datetime
from uuid import UUID, uuid4

from sqlalchemy import DateTime, ForeignKey, Integer, String, Text, func
from sqlalchemy.dialects.postgresql import UUID as PGUUID
from sqlalchemy.orm import Mapped, mapped_column

from app.models.base import Base


class Track(Base):
    __tablename__ = "tracks"

    id: Mapped[UUID] = mapped_column(PGUUID(as_uuid=True), primary_key=True, default=uuid4)
    title: Mapped[str] = mapped_column(String(200), nullable=False)
    artist_id: Mapped[UUID] = mapped_column(
        PGUUID(as_uuid=True), ForeignKey("artists.id"), nullable=False
    )
    album_id: Mapped[UUID | None] = mapped_column(PGUUID(as_uuid=True), ForeignKey("albums.id"))
    duration_sec: Mapped[int | None] = mapped_column(Integer)
    file_key: Mapped[str | None] = mapped_column(String(512))
    cover_key: Mapped[str | None] = mapped_column(String(512))
    mime_type: Mapped[str | None] = mapped_column(String(80))
    size_bytes: Mapped[int | None] = mapped_column(Integer)
    bitrate: Mapped[int | None] = mapped_column(Integer)
    status: Mapped[str] = mapped_column(String(16), nullable=False, default="pending")
    uploaded_by: Mapped[UUID] = mapped_column(
        PGUUID(as_uuid=True), ForeignKey("users.id"), nullable=False
    )
    likes_count: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    plays_count: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
    moderation_reason: Mapped[str | None] = mapped_column(Text)
    source: Mapped[str] = mapped_column(String(32), nullable=False)
    external_id: Mapped[str | None] = mapped_column(String(300))
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), nullable=False
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), onupdate=func.now(), nullable=False
    )


class TrackGenre(Base):
    __tablename__ = "track_genres"

    track_id: Mapped[UUID] = mapped_column(
        PGUUID(as_uuid=True), ForeignKey("tracks.id", ondelete="CASCADE"), primary_key=True
    )
    genre_id: Mapped[UUID] = mapped_column(
        PGUUID(as_uuid=True), ForeignKey("genres.id", ondelete="CASCADE"), primary_key=True
    )


class TrackArtist(Base):
    __tablename__ = "track_artists"

    track_id: Mapped[UUID] = mapped_column(
        PGUUID(as_uuid=True), ForeignKey("tracks.id", ondelete="CASCADE"), primary_key=True
    )
    artist_id: Mapped[UUID] = mapped_column(
        PGUUID(as_uuid=True), ForeignKey("artists.id", ondelete="CASCADE"), primary_key=True
    )
    role: Mapped[str] = mapped_column(String(32), primary_key=True, default="primary")
