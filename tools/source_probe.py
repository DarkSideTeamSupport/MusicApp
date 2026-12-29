"""Диагностика источника треков (YouTube через yt-dlp): поиск, resolve и скачивание.

Запуск:
    python tools/source_probe.py youtube "кино группа крови"
    python tools/source_probe.py all "кино группа крови" --download
"""
from __future__ import annotations

import argparse
import asyncio
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
sys.stdout.reconfigure(encoding="utf-8", errors="replace")

from app.core.config import Settings  # noqa: E402
from app.services.sources.registry import external_provider_names, get_external_source  # noqa: E402
from app.storage.mime import detect_audio_mime  # noqa: E402


async def probe(settings: Settings, provider: str, query: str, limit: int, download: bool) -> None:
    source = get_external_source(settings, provider)
    try:
        items = await source.search(query, limit)
    except Exception as exc:  # noqa: BLE001
        print(f"[{provider}] поиск упал: {exc!r}")
        return
    print(f"[{provider}] найдено: {len(items)}")
    for item in items:
        print(
            f"  {item.remote_id} | {item.artist} - {item.title} | "
            f"{item.duration_sec} c | {item.mime_type} | {item.source_url[:110]}"
        )
    if not items:
        return
    try:
        track = await source.resolve(items[0].remote_id)
    except Exception as exc:  # noqa: BLE001
        print(f"[{provider}] resolve упал: {exc!r}")
        return
    if track is None:
        print(f"[{provider}] resolve вернул None")
        return
    print(f"[{provider}] resolve: {track.artist} - {track.title} | {track.mime_type}")
    if not download:
        return
    try:
        body = await source.download(track, settings.upload_max_track_bytes)
    except Exception as exc:  # noqa: BLE001
        print(f"[{provider}] скачивание упало: {exc!r}")
        return
    print(f"[{provider}] скачано {len(body)} байт, mime={detect_audio_mime(body[:32])}")


async def main() -> int:
    parser = argparse.ArgumentParser(description="Проверка внешних источников треков")
    parser.add_argument("provider", help="имя провайдера или all")
    parser.add_argument("query", nargs="?", default="кино группа крови")
    parser.add_argument("--limit", type=int, default=5)
    parser.add_argument("--download", action="store_true", help="скачать первый найденный трек")
    args = parser.parse_args()

    settings = Settings()
    names = external_provider_names(settings) if args.provider == "all" else [args.provider]
    for name in names:
        await probe(settings, name, args.query, args.limit, args.download)
    return 0


if __name__ == "__main__":
    raise SystemExit(asyncio.run(main()))
