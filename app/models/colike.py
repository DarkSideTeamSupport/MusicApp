from datetime import datetime
from uuid import UUID

from sqlalchemy import DateTime, Float, Integer, func
from sqlalchemy.dialects.postgresql import UUID as PGUUID
from sqlalchemy.orm import Mapped, mapped_column

from app.models.base import Base


class TrackColike(Base):
    __tablename__ = "track_colikes"

    track_id: Mapped[UUID] = mapped_column(PGUUID(as_uuid=True), primary_key=True)
    related_track_id: Mapped[UUID] = mapped_column(PGUUID(as_uuid=True), primary_key=True)
    score: Mapped[float] = mapped_column(Float, nullable=False)
    overlap: Mapped[int] = mapped_column(Integer, nullable=False)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), nullable=False
    )
