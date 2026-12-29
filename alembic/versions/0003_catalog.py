"""artists albums genres

Revision ID: 0003_catalog
Revises: 0002_users_tokens
Create Date: 2026-12-29
"""
from typing import Sequence, Union

from alembic import op

revision: str = "0003_catalog"
down_revision: Union[str, None] = "0002_users_tokens"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS artists (
            id UUID PRIMARY KEY,
            name VARCHAR(200) NOT NULL,
            bio TEXT,
            image_key VARCHAR(512),
            created_at TIMESTAMPTZ NOT NULL DEFAULT now()
        )
        """
    )
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS albums (
            id UUID PRIMARY KEY,
            title VARCHAR(200) NOT NULL,
            artist_id UUID NOT NULL REFERENCES artists(id) ON DELETE CASCADE,
            release_date DATE,
            cover_key VARCHAR(512),
            created_at TIMESTAMPTZ NOT NULL DEFAULT now()
        )
        """
    )
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS genres (
            id UUID PRIMARY KEY,
            name VARCHAR(80) NOT NULL UNIQUE,
            slug VARCHAR(80) NOT NULL UNIQUE
        )
        """
    )
    op.execute("CREATE INDEX IF NOT EXISTS ix_artists_created ON artists (created_at DESC, id DESC)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_albums_created ON albums (created_at DESC, id DESC)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_albums_artist ON albums (artist_id)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_artists_name_trgm ON artists USING gin (name gin_trgm_ops)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_albums_title_trgm ON albums USING gin (title gin_trgm_ops)")


def downgrade() -> None:
    op.execute("DROP TABLE IF EXISTS genres")
    op.execute("DROP TABLE IF EXISTS albums")
    op.execute("DROP TABLE IF EXISTS artists")
