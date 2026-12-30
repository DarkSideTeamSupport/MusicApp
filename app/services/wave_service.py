from __future__ import annotations

import asyncio
import logging
import tempfile
from dataclasses import dataclass
from pathlib import Path
from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.models.user import User
from app.repositories.feature_repo import FeatureRepository
from app.repositories.like_repo import LikeRepository
from app.repositories.play_repo import PlayRepository
from app.repositories.track_repo import TrackRepository
from app.schemas.track_list import TrackListItem
from app.services.mappers import track_item_from_row
from app.services.track_analyzer import (
    analyze_pcm,
    analyze_text,
    matches_activity,
    matches_mood,
    pcm16le_to_floats,
)
from app.storage.factory import build_storage

logger = logging.getLogger(__name__)

OCCUPATIONS = {"waking", "road", "work"}
CHARACTERS = {"favorite", "unknown", "popular"}
MOODS = {"energetic", "cheerful", "calm", "sad"}
LANGUAGES = {"ru", "foreign", "instrumental"}


@dataclass(frozen=True)
class WaveFilters:
    occupation: str | None = None
    character: str | None = None
    mood: str | None = None
    language: str | None = None

    @property
    def active(self) -> bool:
        return any((self.occupation, self.character, self.mood, self.language))


class WaveService:
    def __init__(self, session: AsyncSession, settings: Settings) -> None:
        self._session = session
        self._settings = settings
        self._features = FeatureRepository(session)
        self._likes = LikeRepository(session)
        self._plays = PlayRepository(session)
        self._storage = build_storage(settings)

    async def build(self, user: User | None, filters: WaveFilters, limit: int) -> list[TrackListItem]:
        rows = await self._features.list_wave_rows()
        if not rows:
            return []
        await self._ensure_features(
            rows,
            need_audio=bool(filters.mood or filters.occupation or filters.language == "instrumental"),
        )
        features = await self._features.map_for_tracks([row[0] for row in rows])
        liked = set(await self._likes.liked_ids_for_user(user.id, limit=2000)) if user else set()
        heard = set(await self._plays.heard_track_ids(user.id)) if user else set()
        popular_cut = _popular_cutoff([int(row[8] or 0) for row in rows])
        matched: list[tuple] = []
        for row in rows:
            feature = features.get(row[0])
            if feature is None:
                continue
            if not _matches(row, feature, filters, liked, heard, popular_cut, user is not None):
                continue
            matched.append(row)
        if filters.character == "favorite":
            matched.sort(key=lambda row: row[0] not in liked)
        elif filters.character == "popular":
            matched.sort(key=lambda row: int(row[8] or 0), reverse=True)
        return [track_item_from_row(_as_list_row(row)) for row in matched[:limit]]

    async def build_from_track(self, track_id: UUID, user: User | None, limit: int) -> list[TrackListItem]:
        rows = await self._features.list_wave_rows()
        seed = next((row for row in rows if row[0] == track_id), None)
        if seed is None:
            return []
        ordered = [seed] + [row for row in rows if row[0] != track_id]
        await self._ensure_features(ordered, need_audio=True)
        features = await self._features.map_for_tracks([row[0] for row in ordered])
        seed_feature = features.get(track_id)
        scored: list[tuple[float, tuple]] = []
        for row in ordered[1:]:
            scored.append((_similarity(seed, seed_feature, row, features.get(row[0])), row))
        scored.sort(key=lambda item: item[0], reverse=True)
        picked = [seed] + [row for _, row in scored[: max(0, limit - 1)]]
        return [track_item_from_row(_as_list_row(row)) for row in picked]


    async def analyze_track(self, track_id: UUID) -> None:
        rows = await self._features.list_wave_rows()
        row = next((item for item in rows if item[0] == track_id), None)
        if row is None:
            detail = await TrackRepository(self._session).get_detail_row(track_id)
            if detail is None:
                return
            track, artist_name, album_title = detail
            row = (
                track.id,
                track.title,
                track.artist_id,
                artist_name,
                track.album_id,
                album_title,
                track.duration_sec,
                track.likes_count,
                track.plays_count,
                track.created_at,
                track.file_key,
            )
        await self._analyze_row(row, force_audio=True)
        await self._session.commit()

    async def backfill(self, limit: int = 20) -> int:
        missing = await self._features.list_missing_audio(limit)
        rows = {row[0]: row for row in await self._features.list_wave_rows()}
        done = 0
        for track_id in missing:
            row = rows.get(track_id)
            if row is None:
                continue
            await self._analyze_row(row, force_audio=True)
            done += 1
        if done:
            await self._session.commit()
        return done

    async def _ensure_features(self, rows: list[tuple], need_audio: bool) -> None:
        features = await self._features.map_for_tracks([row[0] for row in rows])
        pending_audio: list[tuple] = []
        for row in rows:
            current = features.get(row[0])
            if current is None:
                await self._analyze_row(row, force_audio=False)
            if need_audio and (current is None or not current.analyzed_audio):
                pending_audio.append(row)
        if pending_audio:
            for row in pending_audio[:12]:
                await self._analyze_row(row, force_audio=True)
        await self._session.commit()

    async def _analyze_row(self, row: tuple, force_audio: bool) -> None:
        text = analyze_text(row[1], row[3], row[5])
        energy = 0.0
        brightness = 0.0
        tempo = 0.0
        vocal_ratio = 0.0
        instrumental = text.instrumental
        language = text.language
        analyzed_audio = False
        file_key = row[10]
        if force_audio and file_key:
            audio = await self._analyze_audio(file_key)
            if audio is not None:
                energy = audio.energy
                brightness = audio.brightness
                tempo = audio.tempo_bpm
                vocal_ratio = audio.vocal_ratio
                instrumental = text.instrumental or audio.instrumental
                if instrumental:
                    language = "instrumental"
                analyzed_audio = True
            else:
                existing = await self._features.get(row[0])
                if existing is not None and existing.analyzed_audio:
                    return
        elif not force_audio:
            existing = await self._features.get(row[0])
            if existing is not None and existing.analyzed_audio:
                return
        await self._features.upsert(
            row[0],
            language=language,
            instrumental=instrumental,
            energy=energy,
            brightness=brightness,
            tempo_bpm=tempo,
            vocal_ratio=vocal_ratio,
            analyzed_audio=analyzed_audio,
        )

    async def _analyze_audio(self, file_key: str):
        try:
            with tempfile.TemporaryDirectory() as tmp:
                path = str(Path(tmp) / "audio.bin")
                await self._storage.download_to_path(file_key, path)
                raw = await _decode_preview(path, timeout=20)
            if not raw:
                return None
            samples = pcm16le_to_floats(raw)
            return await asyncio.to_thread(analyze_pcm, samples, 16000)
        except Exception:
            logger.exception("track_audio_analyze_failed", extra={"file_key": file_key})
            return None


async def _decode_preview(path: str, timeout: int) -> bytes:
    proc = await asyncio.create_subprocess_exec(
        "ffmpeg",
        "-v",
        "error",
        "-i",
        path,
        "-ac",
        "1",
        "-ar",
        "16000",
        "-t",
        "30",
        "-f",
        "s16le",
        "pipe:1",
        stdout=asyncio.subprocess.PIPE,
        stderr=asyncio.subprocess.PIPE,
    )
    try:
        stdout, _ = await asyncio.wait_for(proc.communicate(), timeout=timeout)
    except TimeoutError:
        proc.kill()
        await proc.wait()
        return b""
    if proc.returncode != 0:
        return b""
    return stdout


def _matches(
    row,
    feature,
    filters: WaveFilters,
    liked: set[UUID],
    heard: set[UUID],
    popular_cut: int,
    logged_in: bool,
) -> bool:
    track_id = row[0]
    plays = int(row[8] or 0)
    if filters.character == "favorite":
        if not logged_in or track_id not in liked:
            return False
    elif filters.character == "unknown":
        if track_id in liked or track_id in heard:
            return False
    elif filters.character == "popular":
        if plays < popular_cut:
            return False
    if filters.language == "ru" and feature.language != "ru":
        return False
    if filters.language == "foreign" and feature.language != "foreign":
        return False
    if filters.language == "instrumental" and not feature.instrumental and feature.language != "instrumental":
        return False
    if filters.mood and feature.analyzed_audio:
        if not matches_mood(filters.mood, feature.energy, feature.brightness, feature.tempo_bpm):
            return False
    elif filters.mood and not feature.analyzed_audio:
        return False
    if filters.occupation and feature.analyzed_audio:
        if not matches_activity(
            filters.occupation,
            feature.energy,
            feature.brightness,
            feature.tempo_bpm,
            feature.instrumental,
            feature.vocal_ratio,
        ):
            return False
    elif filters.occupation and not feature.analyzed_audio:
        return False
    return True


def _popular_cutoff(plays: list[int]) -> int:
    if not plays:
        return 0
    ordered = sorted(plays)
    index = min(len(ordered) - 1, max(0, int(len(ordered) * 0.7)))
    return max(1, ordered[index]) if ordered[index] > 0 else 0


def _as_list_row(row: tuple) -> tuple:
    return (row[0], row[1], row[2], row[3], row[4], row[6], row[7], row[8], row[9])


def _similarity(seed_row, seed_feature, row, feature) -> float:
    score = 0.0
    if seed_row[2] == row[2]:
        score += 3.2
    if seed_row[4] and seed_row[4] == row[4]:
        score += 2.1
    seed_duration = int(seed_row[6] or 0)
    duration = int(row[6] or 0)
    if seed_duration and duration:
        score += max(0.0, 1.0 - abs(seed_duration - duration) / 180.0)
    if seed_feature is None or feature is None:
        return score
    if seed_feature.language and seed_feature.language == feature.language:
        score += 1.1
    if bool(seed_feature.instrumental) == bool(feature.instrumental):
        score += 0.4
    if seed_feature.analyzed_audio and feature.analyzed_audio:
        score += 1.0 - min(1.0, abs(float(seed_feature.energy) - float(feature.energy)))
        score += 1.0 - min(1.0, abs(float(seed_feature.brightness) - float(feature.brightness)))
        score += 1.0 - min(1.0, abs(float(seed_feature.tempo_bpm) - float(feature.tempo_bpm)) / 80.0)
        score += 1.0 - min(1.0, abs(float(seed_feature.vocal_ratio) - float(feature.vocal_ratio)))
    return score
