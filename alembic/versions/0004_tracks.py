"""tracks and relations

Revision ID: 0004_tracks
Revises: 0003_catalog
Create Date: 2026-12-29
"""
from typing import Sequence, Union

from alembic import op

revision: str = "0004_tracks"
down_revision: Union[str, None] = "0003_catalog"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS tracks (
            id UUID PRIMARY KEY,
            title VARCHAR(200) NOT NULL,
            artist_id UUID NOT NULL REFERENCES artists(id),
            album_id UUID REFERENCES albums(id),
            duration_sec INTEGER,
            file_key VARCHAR(512),
            cover_key VARCHAR(512),
            mime_type VARCHAR(80),
            size_bytes INTEGER,
            bitrate INTEGER,
            status VARCHAR(16) NOT NULL DEFAULT 'pending',
            uploaded_by UUID NOT NULL REFERENCES users(id),
            likes_count INTEGER NOT NULL DEFAULT 0,
            plays_count INTEGER NOT NULL DEFAULT 0,
            moderation_reason TEXT,
            source VARCHAR(32) NOT NULL,
            created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
            updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
        )
        """
    )
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS track_genres (
            track_id UUID NOT NULL REFERENCES tracks(id) ON DELETE CASCADE,
            genre_id UUID NOT NULL REFERENCES genres(id) ON DELETE CASCADE,
            PRIMARY KEY (track_id, genre_id)
        )
        """
    )
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS track_artists (
            track_id UUID NOT NULL REFERENCES tracks(id) ON DELETE CASCADE,
            artist_id UUID NOT NULL REFERENCES artists(id) ON DELETE CASCADE,
            role VARCHAR(32) NOT NULL DEFAULT 'primary',
            PRIMARY KEY (track_id, artist_id, role)
        )
        """
    )
    op.execute("CREATE INDEX IF NOT EXISTS ix_tracks_status ON tracks (status)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_tracks_artist ON tracks (artist_id)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_tracks_album ON tracks (album_id)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_tracks_status_created ON tracks (status, created_at DESC, id DESC)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_tracks_title_trgm ON tracks USING gin (title gin_trgm_ops)")


def downgrade() -> None:
    op.execute("DROP TABLE IF EXISTS track_artists")
    op.execute("DROP TABLE IF EXISTS track_genres")
    op.execute("DROP TABLE IF EXISTS tracks")
