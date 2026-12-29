"""track external id for licensed import

Revision ID: 0007_import_source
Revises: 0006_ops
Create Date: 2026-12-29
"""
from typing import Sequence, Union

from alembic import op

revision: str = "0007_import_source"
down_revision: Union[str, None] = "0006_ops"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.execute("ALTER TABLE tracks ADD COLUMN IF NOT EXISTS external_id VARCHAR(300)")
    op.execute(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS uq_tracks_source_external
        ON tracks (source, external_id)
        WHERE external_id IS NOT NULL
        """
    )


def downgrade() -> None:
    op.execute("DROP INDEX IF EXISTS uq_tracks_source_external")
    op.execute("ALTER TABLE tracks DROP COLUMN IF EXISTS external_id")
