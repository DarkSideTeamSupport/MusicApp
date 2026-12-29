"""Диагностика парсера hitmo: показывает, что реально отдаёт сайт.

Запуск с машины, где сайт открывается (без VPN-блокировки):
    python tools/hitmo_probe.py https://music.hitmo.net/artists/4326884
    python tools/hitmo_probe.py "https://music.hitmo.net/search?q=группа крови" --search
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

import httpx

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.core.config import Settings  # noqa: E402
from app.services.sources.hitmo import (  # noqa: E402
    DOWNLOAD_BUTTON,
    audio_url_in,
    parse_search_html,
    parse_track_page,
)

UA = Settings.model_fields["external_download_user_agent"].default


def main() -> int:
    parser = argparse.ArgumentParser(description="Проверка парсера hitmo")
    parser.add_argument("url")
    parser.add_argument("--search", action="store_true", help="Разобрать как страницу поиска")
    parser.add_argument("--id", default=None, help="remote_id для режима страницы трека")
    parser.add_argument("--dump", default=None, help="Сохранить HTML в файл")
    args = parser.parse_args()
    headers = {"User-Agent": UA, "Accept-Language": "ru-RU,ru;q=0.9"}
    response = httpx.get(args.url, headers=headers, timeout=30, follow_redirects=True)
    html = response.text
    print("status:", response.status_code, "bytes:", len(html))
    if args.dump:
        Path(args.dump).write_text(html, encoding="utf-8")
        print("saved:", args.dump)
    print("has __adv_download:", DOWNLOAD_BUTTON in html, "audio url in html:", audio_url_in(html))
    if "403 Forbidden" in html and DOWNLOAD_BUTTON not in html:
        print("сайт вернул заглушку 403 (VPN/гео-блокировка)")
    if args.search:
        items = parse_search_html(html, "https://music.hitmo.net", 10)
        print("parsed tracks:", len(items))
        for item in items:
            print(" ", item.remote_id, "|", item.artist, "-", item.title, "|", item.mime_type)
    else:
        remote_id = args.id
        track = parse_track_page(html, "https://music.hitmo.net", remote_id) if remote_id else None
        print("parsed track:", track)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
