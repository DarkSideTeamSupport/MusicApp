import pytest

from app.core.config import Settings
from app.core.deps import require_stream_access
from app.core.errors import ForbiddenError


class FakeRequest:
    def __init__(self, headers: dict[str, str] | None = None) -> None:
        self.headers = headers or {}


def _settings(**overrides: object) -> Settings:
    data: dict[str, object] = {"app_private_mode": True, "stream_access_keys": "alpha,beta"}
    data.update(overrides)
    return Settings(_env_file=None, **data)  # type: ignore[arg-type]


@pytest.mark.asyncio
async def test_private_mode_disabled_allows_anyone() -> None:
    settings = _settings(app_private_mode=False, stream_access_keys="")
    await require_stream_access(FakeRequest(), settings, None)  # type: ignore[arg-type]


@pytest.mark.asyncio
async def test_private_mode_accepts_header_key() -> None:
    settings = _settings()
    await require_stream_access(FakeRequest({"X-Access-Key": "beta"}), settings, None)  # type: ignore[arg-type]


@pytest.mark.asyncio
async def test_private_mode_accepts_query_key() -> None:
    settings = _settings()
    await require_stream_access(FakeRequest(), settings, "alpha")  # type: ignore[arg-type]


@pytest.mark.asyncio
@pytest.mark.parametrize("headers,key", [({}, None), ({"X-Access-Key": "wrong"}, None), ({}, "wrong")])
async def test_private_mode_rejects_missing_or_wrong_key(headers: dict[str, str], key: str | None) -> None:
    settings = _settings()
    with pytest.raises(ForbiddenError):
        await require_stream_access(FakeRequest(headers), settings, key)  # type: ignore[arg-type]


def test_private_mode_requires_keys() -> None:
    with pytest.raises(ValueError):
        _settings(stream_access_keys="")
