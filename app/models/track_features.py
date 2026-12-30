from datetime import datetime
from uuid import UUID

from sqlalchemy import Boolean, DateTime, Float, ForeignKey, String, func
from sqlalchemy.dialects.postgresql import UUID as PGUUID
from sqlalchemy.orm import Mapped, mapped_column

from app.models.base import Base


class TrackFeatures(Base):
    __tablename__ = "track_features"

    track_id: Mapped[UUID] = mapped_column(
        PGUUID(as_uuid=True), ForeignKey("tracks.id", ondelete="CASCADE"), primary_key=True
    )
    language: Mapped[str] = mapped_column(String(16), nullable=False, default="unknown")
    instrumental: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    energy: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    brightness: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    tempo_bpm: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vocal_ratio: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    analyzed_audio: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), onupdate=func.now(), nullable=False
    )
