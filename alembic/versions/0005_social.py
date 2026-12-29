"""likes playlists history

Revision ID: 0005_social
Revises: 0004_tracks
Create Date: 2026-12-29
"""
from typing import Sequence, Union

from alembic import op

revision: str = "0005_social"
down_revision: Union[str, None] = "0004_tracks"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS likes (
            user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            track_id UUID NOT NULL REFERENCES tracks(id) ON DELETE CASCADE,
            created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
            PRIMARY KEY (user_id, track_id)
        )
        """
    )
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS playlists (
            id UUID PRIMARY KEY,
            owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            title VARCHAR(120) NOT NULL,
            description TEXT,
            is_public BOOLEAN NOT NULL DEFAULT false,
            cover_key VARCHAR(512),
            created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
            updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
        )
        """
    )
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS playlist_tracks (
            playlist_id UUID NOT NULL REFERENCES playlists(id) ON DELETE CASCADE,
            track_id UUID NOT NULL REFERENCES tracks(id) ON DELETE CASCADE,
            position INTEGER NOT NULL,
            added_at TIMESTAMPTZ NOT NULL DEFAULT now(),
            PRIMARY KEY (playlist_id, track_id)
        )
        """
    )
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS play_history (
            id UUID PRIMARY KEY,
            user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            track_id UUID NOT NULL REFERENCES tracks(id) ON DELETE CASCADE,
            play_id VARCHAR(64) NOT NULL,
            played_at TIMESTAMPTZ NOT NULL DEFAULT now(),
            CONSTRAINT uq_play_history_play_id UNIQUE (play_id)
        )
        """
    )
    op.execute("CREATE INDEX IF NOT EXISTS ix_likes_track ON likes (track_id)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_likes_user_created ON likes (user_id, created_at DESC)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_playlists_owner ON playlists (owner_id)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_playlists_public_created ON playlists (is_public, created_at DESC)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_play_history_user_played ON play_history (user_id, played_at DESC)")


def downgrade() -> None:
    op.execute("DROP TABLE IF EXISTS play_history")
    op.execute("DROP TABLE IF EXISTS playlist_tracks")
    op.execute("DROP TABLE IF EXISTS playlists")
    op.execute("DROP TABLE IF EXISTS likes")
