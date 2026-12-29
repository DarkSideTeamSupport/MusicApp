"""Загрузка локальной папки с аудио в каталог Misuc через публичный API.

Файлы считаются вашими (свои записи, свободная лицензия, разрешение
правообладателя): скрипт ничего не скачивает из сети, только отправляет
то, что лежит на диске, тем же потоком, что и приложение:
uploads/track/init -> PUT в хранилище -> uploads/track/complete.

Пример:
    python tools/import_folder.py "E:/Music/my-tracks" \
        --api-url http://127.0.0.1:8000 \
        --email admin@example.com --password secret \
        --genre Rock --genre Jazz
"""
from __future__ import annotations

import argparse
import os
import sys
from dataclasses import dataclass
from pathlib import Path
from uuid import uuid4

import httpx
from mutagen import File as MutagenFile

AUDIO_EXTENSIONS = {
    ".mp3": "audio/mpeg",
    ".m4a": "audio/mp4",
    ".aac": "audio/aac",
    ".flac": "audio/flac",
    ".ogg": "audio/ogg",
    ".wav": "audio/wav",
}

COVER_EXTENSIONS = {".jpg": "image/jpeg", ".jpeg": "image/jpeg", ".png": "image/png", ".webp": "image/webp"}
COVER_NAMES = ("cover", "folder", "front", "artwork")


@dataclass(frozen=True)
class TrackFile:
    path: Path
    mime_type: str
    title: str
    artist: str
    album: str | None
    cover: Path | None


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Bulk-загрузка локальных аудиофайлов в каталог Misuc")
    parser.add_argument("folder", type=Path, help="Папка с аудиофайлами")
    parser.add_argument("--api-url", default=os.getenv("MISUC_API_URL", "http://127.0.0.1:8000"))
    parser.add_argument("--email", default=os.getenv("MISUC_EMAIL", ""))
    parser.add_argument("--password", default=os.getenv("MISUC_PASSWORD", ""))
    parser.add_argument("--genre", action="append", default=[], help="Жанр по имени или slug (можно несколько)")
    parser.add_argument("--artist", default=None, help="Переопределить исполнителя для всех файлов")
    parser.add_argument("--album", default=None, help="Переопределить альбом для всех файлов")
    parser.add_argument("--recursive", action="store_true", help="Обходить папки рекурсивно")
    parser.add_argument("--dry-run", action="store_true", help="Показать план без загрузки")
    parser.add_argument("--timeout", type=float, default=120.0)
    return parser.parse_args()


def read_tags(path: Path) -> tuple[str, str, str | None]:
    title = path.stem
    artist = "Unknown artist"
    album: str | None = None
    try:
        audio = MutagenFile(str(path), easy=True)
    except Exception:
        return title, artist, album
    if audio is None:
        return title, artist, album
    tags = audio.tags or {}

    def first(name: str) -> str | None:
        value = tags.get(name)
        if isinstance(value, list):
            text = str(value[0]).strip() if value else ""
        else:
            text = str(value).strip() if value else ""
        return text or None

    return first("title") or title, first("artist") or artist, first("album")




def find_cover(path: Path) -> Path | None:
    for ext in COVER_EXTENSIONS:
        candidate = path.with_suffix(ext)
        if candidate.is_file():
            return candidate
    for name in COVER_NAMES:
        for ext in COVER_EXTENSIONS:
            candidate = path.parent / f"{name}{ext}"
            if candidate.is_file():
                return candidate
    return None


def collect(folder: Path, recursive: bool) -> list[Path]:
    iterator = folder.rglob("*") if recursive else folder.glob("*")
    return sorted(
        item for item in iterator if item.is_file() and item.suffix.lower() in AUDIO_EXTENSIONS
    )


def build_track_files(paths: list[Path], artist: str | None, album: str | None) -> list[TrackFile]:
    items: list[TrackFile] = []
    for path in paths:
        title, tag_artist, tag_album = read_tags(path)
        items.append(
            TrackFile(
                path=path,
                mime_type=AUDIO_EXTENSIONS[path.suffix.lower()],
                title=title[:200],
                artist=(artist or tag_artist)[:200],
                album=(album or tag_album or None),
                cover=find_cover(path),
            )
        )
    return items


class MisucClient:
    def __init__(self, base_url: str, timeout: float) -> None:
        self._client = httpx.Client(base_url=base_url.rstrip("/"), timeout=timeout)
        self._token: str | None = None

    def close(self) -> None:
        self._client.close()

    def _headers(self, extra: dict[str, str] | None = None) -> dict[str, str]:
        headers = dict(extra or {})
        if self._token:
            headers["Authorization"] = f"Bearer {self._token}"
        return headers

    def login(self, email: str, password: str) -> None:
        response = self._client.post("/auth/login", json={"email": email, "password": password})
        response.raise_for_status()
        self._token = response.json()["access_token"]

    def genres(self) -> dict[str, str]:
        response = self._client.get("/genres")
        response.raise_for_status()
        mapping: dict[str, str] = {}
        for item in response.json():
            mapping[str(item["name"]).lower()] = item["id"]
            mapping[str(item["slug"]).lower()] = item["id"]
        return mapping

    def upload_track(self, item: TrackFile, genre_ids: list[str]) -> str:
        init = self._client.post(
            "/uploads/track/init",
            json={
                "title": item.title,
                "artist_name": item.artist,
                "album_title": item.album,
                "genre_ids": genre_ids,
                "mime_type": item.mime_type,
                "size_bytes": item.path.stat().st_size,
            },
            headers=self._headers({"Idempotency-Key": str(uuid4())}),
        )
        init.raise_for_status()
        payload = init.json()
        put = httpx.put(
            payload["upload_url"],
            content=item.path.read_bytes(),
            headers={"Content-Type": item.mime_type},
            timeout=120.0,
        )
        put.raise_for_status()
        complete = self._client.post(
            "/uploads/track/complete",
            json={"track_id": payload["upload_id"]},
            headers=self._headers(),
        )
        complete.raise_for_status()
        return str(payload["upload_id"])

    def upload_cover(self, track_id: str, cover: Path) -> None:
        mime = COVER_EXTENSIONS[cover.suffix.lower()]
        init = self._client.post(
            "/uploads/cover/init",
            json={
                "target_type": "track",
                "target_id": track_id,
                "mime_type": mime,
                "size_bytes": cover.stat().st_size,
            },
            headers=self._headers(),
        )
        init.raise_for_status()
        payload = init.json()
        put = httpx.put(
            payload["upload_url"],
            content=cover.read_bytes(),
            headers={"Content-Type": mime},
            timeout=60.0,
        )
        put.raise_for_status()
        complete = self._client.post(
            "/uploads/cover/complete",
            json={"target_type": "track", "target_id": track_id, "object_key": payload["object_key"]},
            headers=self._headers(),
        )
        complete.raise_for_status()


def resolve_genre_ids(names: list[str], mapping: dict[str, str]) -> list[str]:
    ids: list[str] = []
    for name in names:
        found = mapping.get(name.strip().lower())
        if found is None:
            raise SystemExit(f"Жанр не найден: {name}")
        if found not in ids:
            ids.append(found)
    return ids


def main() -> int:
    args = parse_args()
    if not args.folder.is_dir():
        print(f"Папка не найдена: {args.folder}", file=sys.stderr)
        return 2
    paths = collect(args.folder, args.recursive)
    if not paths:
        print("Аудиофайлов не найдено", file=sys.stderr)
        return 1
    items = build_track_files(paths, args.artist, args.album)
    print(f"Найдено файлов: {len(items)}")
    if args.dry_run:
        for item in items:
            cover = item.cover.name if item.cover else "-"
            print(f"[dry-run] {item.path.name} | {item.artist} - {item.title} | album={item.album} | cover={cover}")
        return 0
    if not args.email or not args.password:
        print("Нужны --email/--password или MISUC_EMAIL/MISUC_PASSWORD", file=sys.stderr)
        return 2
    client = MisucClient(args.api_url, args.timeout)
    failures = 0
    try:
        client.login(args.email, args.password)
        genre_ids = resolve_genre_ids(args.genre, client.genres()) if args.genre else []
        for index, item in enumerate(items, start=1):
            try:
                track_id = client.upload_track(item, genre_ids)
                if item.cover is not None:
                    client.upload_cover(track_id, item.cover)
                print(f"[{index}/{len(items)}] ok {item.artist} - {item.title} -> {track_id}")
            except Exception as exc:
                failures += 1
                print(f"[{index}/{len(items)}] fail {item.path.name}: {exc}", file=sys.stderr)
    finally:
        client.close()
    print(f"Готово: успешно {len(items) - failures}, ошибок {failures}")
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())

