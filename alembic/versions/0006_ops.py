"""idempotency rate limits colikes

Revision ID: 0006_ops
Revises: 0005_social
Create Date: 2026-12-29
"""
from typing import Sequence, Union

from alembic import op

revision: str = "0006_ops"
down_revision: Union[str, None] = "0005_social"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS idempotency_keys (
            id UUID PRIMARY KEY,
            user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            key VARCHAR(128) NOT NULL,
            endpoint VARCHAR(128) NOT NULL,
            request_hash VARCHAR(64) NOT NULL,
            response_status INTEGER,
            response_body JSONB,
            expires_at TIMESTAMPTZ NOT NULL,
            created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
            CONSTRAINT uq_idempotency_user_key_endpoint UNIQUE (user_id, key, endpoint)
        )
        """
    )
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS rate_limits (
            key TEXT NOT NULL,
            window_start TIMESTAMPTZ NOT NULL,
            count INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (key, window_start)
        )
        """
    )
    op.execute(
        """
        CREATE TABLE IF NOT EXISTS track_colikes (
            track_id UUID NOT NULL,
            related_track_id UUID NOT NULL,
            score DOUBLE PRECISION NOT NULL,
            overlap INTEGER NOT NULL,
            updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
            PRIMARY KEY (track_id, related_track_id)
        )
        """
    )
    op.execute("CREATE INDEX IF NOT EXISTS ix_idempotency_expires ON idempotency_keys (expires_at)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_rate_limits_window ON rate_limits (window_start)")
    op.execute("CREATE INDEX IF NOT EXISTS ix_colikes_related ON track_colikes (related_track_id, score DESC)")


def downgrade() -> None:
    op.execute("DROP TABLE IF EXISTS track_colikes")
    op.execute("DROP TABLE IF EXISTS rate_limits")
    op.execute("DROP TABLE IF EXISTS idempotency_keys")
