from __future__ import annotations

import re
from uuid import UUID

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.genre import Genre
from app.repositories.track_repo import TrackRepository

GENRE_KEYWORDS: dict[str, tuple[str, ...]] = {
    "Поп": ("поп", "pop"),
    "Рок": ("рок", "rock"),
    "Рэп и хип-хоп": ("рэп", "rap", "hip-hop", "хип-хоп", "trap", "дрилл"),
    "Шансон": ("шансон", "chanson"),
    "Электроника": ("remix", "ремикс", "house", "techno", "electronic", "club mix"),
    "Джаз": ("jazz", "джаз"),
    "Классика": ("classic", "симфони", "symphony", "оркестр"),
    "Инди": ("indie", "инди"),
    "Регги": ("reggae", "регги"),
    "Лоу-фай": ("lofi", "lo-fi", "лоу-фай", "chill"),
}

DEFAULT_GENRES: tuple[str, ...] = tuple(GENRE_KEYWORDS)


def match_genre_names(*texts: str) -> list[str]:
    haystack = " ".join(text for text in texts if text).lower()
    if not haystack:
        return []
    return [name for name, keys in GENRE_KEYWORDS.items() if any(key in haystack for key in keys)]


_TRANSLIT = {
    "а": "a", "б": "b", "в": "v", "г": "g", "д": "d", "е": "e", "ё": "e", "ж": "zh",
    "з": "z", "и": "i", "й": "y", "к": "k", "л": "l", "м": "m", "н": "n", "о": "o",
    "п": "p", "р": "r", "с": "s", "т": "t", "у": "u", "ф": "f", "х": "h", "ц": "c",
    "ч": "ch", "ш": "sh", "щ": "sch", "ъ": "", "ы": "y", "ь": "", "э": "e", "ю": "yu",
    "я": "ya",
}


def slugify(name: str) -> str:
    lowered = name.lower()
    transliterated = "".join(_TRANSLIT.get(char, char) for char in lowered)
    slug = re.sub(r"[^a-z0-9]+", "-", transliterated).strip("-")
    return slug or "genre"


async def assign_genres(
    session: AsyncSession,
    tracks: TrackRepository,
    track_id: UUID,
    *texts: str,
) -> list[str]:
    """Проставляет жанры треку по ключевым словам в названии/исполнителе (создаёт жанр при необходимости)."""
    names = match_genre_names(*texts)
    if not names:
        return []
    rows = (await session.execute(select(Genre).where(Genre.name.in_(names)))).scalars().all()
    existing = {genre.name: genre for genre in rows}
    assigned: list[str] = []
    for name in names:
        genre = existing.get(name)
        if genre is None:
            genre = Genre(name=name, slug=slugify(name))
            session.add(genre)
            await session.flush()
            existing[name] = genre
        await tracks.add_genre(track_id, genre.id)
        assigned.append(name)
    return assigned
