"""track audio and language features for wave filters

Revision ID: 0008_track_features
Revises: 0007_import_source
Create Date: 2026-12-30
"""
from typing import Sequence, Union

from alembic import op

revision: str = "0008_track_features"
down_revision: Union[str, None] = "0007_import_source"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS track_features (
            track_id UUID PRIMARY KEY REFERENCES tracks(id) ON DELETE CASCADE,
            language VARCHAR(16) NOT NULL DEFAULT 'unknown',
            instrumental BOOLEAN NOT NULL DEFAULT FALSE,
            energy DOUBLE PRECISION NOT NULL DEFAULT 0,
            brightness DOUBLE PRECISION NOT NULL DEFAULT 0,
            tempo_bpm DOUBLE PRECISION NOT NULL DEFAULT 0,
            vocal_ratio DOUBLE PRECISION NOT NULL DEFAULT 0,
            analyzed_audio BOOLEAN NOT NULL DEFAULT FALSE,
            updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
        )
        """
    )


def downgrade() -> None:
    op.execute("DROP TABLE IF EXISTS track_features")
