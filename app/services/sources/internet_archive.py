from __future__ import annotations

from urllib.parse import quote, urlsplit

import httpx

from app.core.config import Settings
from app.core.errors import ValidationAppError
from app.services.sources.protocol import RemoteTrack

IA_SEARCH_URL = "https://archive.org/advancedsearch.php"
IA_METADATA_URL = "https://archive.org/metadata/{identifier}"
IA_DOWNLOAD_URL = "https://archive.org/download/{identifier}/{name}"
IA_DETAILS_URL = "https://archive.org/details/{identifier}"

AUDIO_FORMAT_PREFERENCE = ("VBR MP3", "128Kbps MP3", "MP3", "Ogg Vorbis", "Flac", "24bit Flac")

FORMAT_MIME = {
    "VBR MP3": "audio/mpeg",
    "128Kbps MP3": "audio/mpeg",
    "MP3": "audio/mpeg",
    "Ogg Vorbis": "audio/ogg",
    "Flac": "audio/flac",
    "24bit Flac": "audio/flac",
}

MIME_BY_EXT = {
    ".mp3": "audio/mpeg",
    ".ogg": "audio/ogg",
    ".oga": "audio/ogg",
    ".flac": "audio/flac",
    ".m4a": "audio/mp4",
    ".wav": "audio/wav",
}


def _first(value: object) -> str | None:
    if isinstance(value, list):
        return str(value[0]) if value else None
    if value is None:
        return None
    text = str(value).strip()
    return text or None


def parse_length(value: object) -> int | None:
    text = _first(value)
    if text is None:
        return None
    if ":" in text:
        parts = text.split(":")
        try:
            seconds = 0
            for part in parts:
                seconds = seconds * 60 + int(float(part))
        except ValueError:
            return None
        return seconds or None
    try:
        return int(float(text)) or None
    except ValueError:
        return None


def parse_size(value: object) -> int | None:
    text = _first(value)
    if text is None:
        return None
    try:
        size = int(text)
    except ValueError:
        return None
    return size if size > 0 else None


def file_mime(entry: dict[str, object]) -> str | None:
    mime = FORMAT_MIME.get(str(entry.get("format") or ""))
    if mime is not None:
        return mime
    name = str(entry.get("name") or "")
    if not name:
        return None
    return MIME_BY_EXT.get(urlsplit(name).path[-5:].lower())


def _is_audio_file(entry: dict[str, object]) -> bool:
    return file_mime(entry) is not None and bool(entry.get("name"))


def select_audio_file(
    files: list[dict[str, object]], file_name: str | None = None
) -> dict[str, object] | None:
    if file_name:
        for entry in files:
            if str(entry.get("name") or "") == file_name and _is_audio_file(entry):
                return entry
        return None
    for fmt in AUDIO_FORMAT_PREFERENCE:
        for entry in files:
            if str(entry.get("format") or "") == fmt and _is_audio_file(entry):
                return entry
    for entry in files:
        if _is_audio_file(entry):
            return entry
    return None


def remote_from_search_doc(doc: dict[str, object]) -> RemoteTrack | None:
    identifier = _first(doc.get("identifier"))
    if identifier is None:
        return None
    return RemoteTrack(
        provider=InternetArchiveSource.name,
        remote_id=identifier,
        title=(_first(doc.get("title")) or identifier)[:200],
        artist=(_first(doc.get("creator")) or "Unknown artist")[:200],
        source_url=IA_DETAILS_URL.format(identifier=quote(identifier, safe="")),
        license_url=_first(doc.get("licenseurl")),
    )


def remote_from_item(
    identifier: str,
    metadata: dict[str, object],
    files: list[dict[str, object]],
    file_name: str | None = None,
) -> RemoteTrack | None:
    entry = select_audio_file(files, file_name)
    if entry is None:
        return None
    name = str(entry["name"])
    title = _first(entry.get("title")) or _first(metadata.get("title")) or name.rsplit("/", 1)[-1]
    return RemoteTrack(
        provider=InternetArchiveSource.name,
        remote_id=f"{identifier}/{name}",
        title=title[:200],
        artist=(_first(metadata.get("creator")) or "Unknown artist")[:200],
        source_url=IA_DOWNLOAD_URL.format(identifier=quote(identifier, safe=""), name=quote(name)),
        license_url=_first(metadata.get("licenseurl")),
        mime_type=file_mime(entry),
        size_bytes=parse_size(entry.get("size")),
        duration_sec=parse_length(entry.get("length")),
    )


class InternetArchiveSource:
    name = "internet_archive"

    def __init__(self, settings: Settings, client: httpx.AsyncClient | None = None) -> None:
        self._settings = settings
        self._client = client

    def _headers(self) -> dict[str, str]:
        return {"User-Agent": self._settings.import_user_agent, "Accept": "application/json"}

    async def _get_json(
        self, url: str, params: list[tuple[str, str]] | None = None
    ) -> dict[str, object]:
        timeout = self._settings.import_http_timeout_seconds
        if self._client is not None:
            response = await self._client.get(
                url, params=params, headers=self._headers(), timeout=timeout
            )
        else:
            async with httpx.AsyncClient(timeout=timeout) as client:
                response = await client.get(url, params=params, headers=self._headers())
        response.raise_for_status()
        data = response.json()
        return data if isinstance(data, dict) else {}

    async def search(self, query: str, limit: int) -> list[RemoteTrack]:
        cleaned = query.strip().replace('"', " ").replace("(", " ").replace(")", " ")[:120]
        if not cleaned:
            raise ValidationAppError("Empty search query")
        params = [
            ("q", f"({cleaned}) AND mediatype:audio AND licenseurl:*"),
            ("fl[]", "identifier"),
            ("fl[]", "title"),
            ("fl[]", "creator"),
            ("fl[]", "licenseurl"),
            ("rows", str(limit)),
            ("page", "1"),
            ("output", "json"),
            ("sort[]", "downloads desc"),
        ]
        data = await self._get_json(IA_SEARCH_URL, params=params)
        response = data.get("response")
        docs = response.get("docs") if isinstance(response, dict) else None
        if not isinstance(docs, list):
            return []
        items: list[RemoteTrack] = []
        for doc in docs:
            if isinstance(doc, dict):
                remote = remote_from_search_doc(doc)
                if remote is not None:
                    items.append(remote)
        return items

    async def resolve(self, remote_id: str) -> RemoteTrack | None:
        identifier, _, file_name = remote_id.partition("/")
        if not identifier:
            return None
        data = await self._get_json(IA_METADATA_URL.format(identifier=quote(identifier, safe="")))
        metadata = data.get("metadata")
        files = data.get("files")
        return remote_from_item(
            identifier,
            metadata if isinstance(metadata, dict) else {},
            [entry for entry in files if isinstance(entry, dict)] if isinstance(files, list) else [],
            file_name or None,
        )

    async def download(self, remote: RemoteTrack, max_bytes: int) -> bytes:
        timeout = self._settings.import_http_timeout_seconds
        client = self._client or httpx.AsyncClient(timeout=timeout, follow_redirects=True)
        try:
            async with client.stream(
                "GET", remote.source_url, headers={"User-Agent": self._settings.import_user_agent}
            ) as response:
                response.raise_for_status()
                body = bytearray()
                async for chunk in response.aiter_bytes():
                    body.extend(chunk)
                    if len(body) > max_bytes:
                        raise ValidationAppError("File is too large")
                return bytes(body)
        finally:
            if self._client is None:
                await client.aclose()
