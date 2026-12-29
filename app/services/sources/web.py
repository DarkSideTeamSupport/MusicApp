from __future__ import annotations

from collections.abc import Mapping
from urllib.parse import urlsplit

import httpx

from app.core.config import Settings
from app.core.errors import ValidationAppError

AUDIO_EXT_MIME = {
    ".mp3": "audio/mpeg",
    ".m4a": "audio/mp4",
    ".aac": "audio/aac",
    ".flac": "audio/flac",
    ".ogg": "audio/ogg",
}


def audio_mime_for_url(url: str | None) -> str | None:
    if not url:
        return None
    path = urlsplit(url).path.lower()
    for ext, mime in AUDIO_EXT_MIME.items():
        if path.endswith(ext):
            return mime
    return None


def parse_time_label(value: str | None) -> int | None:
    if not value:
        return None
    try:
        total = 0
        for part in value.strip().split(":"):
            total = total * 60 + int(part)
    except ValueError:
        return None
    return total or None


def source_headers(
    settings: Settings,
    base_url: str,
    *,
    accept: str = "text/html,application/xhtml+xml",
    extra: Mapping[str, str] | None = None,
) -> dict[str, str]:
    headers = {
        "User-Agent": settings.external_download_user_agent,
        "Accept": accept,
        "Accept-Language": "ru-RU,ru;q=0.9",
        "Referer": f"{base_url.rstrip('/')}/",
    }
    if extra:
        headers.update(extra)
    return headers


def proxy_for(settings: Settings) -> str | None:
    return settings.external_download_proxy.strip() or None


def ensure_ok(response: httpx.Response) -> httpx.Response:
    if response.status_code >= 400:
        raise ValidationAppError(
            "External source did not return a track page",
            {"status": response.status_code},
        )
    return response


async def fetch_text(
    url: str,
    *,
    headers: Mapping[str, str],
    timeout: int,
    client: httpx.AsyncClient | None = None,
    method: str = "GET",
    data: Mapping[str, str] | None = None,
    proxy: str | None = None,
) -> str:
    if client is not None:
        response = await client.request(method, url, data=data, headers=headers, timeout=timeout)
    else:
        async with httpx.AsyncClient(timeout=timeout, follow_redirects=True, proxy=proxy) as own:
            response = await own.request(method, url, data=data, headers=headers)
    return ensure_ok(response).text


async def download_audio(
    url: str,
    *,
    headers: Mapping[str, str],
    timeout: int,
    max_bytes: int,
    client: httpx.AsyncClient | None = None,
    proxy: str | None = None,
) -> bytes:
    own = client or httpx.AsyncClient(timeout=timeout, follow_redirects=True, proxy=proxy)
    try:
        async with own.stream("GET", url, headers=headers) as response:
            ensure_ok(response)
            body = bytearray()
            async for chunk in response.aiter_bytes():
                body.extend(chunk)
                if len(body) > max_bytes:
                    raise ValidationAppError("File is too large")
            return bytes(body)
    finally:
        if client is None:
            await own.aclose()
