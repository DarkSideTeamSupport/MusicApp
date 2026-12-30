from __future__ import annotations

import array
import math
import re
from dataclasses import dataclass

INSTRUMENTAL_MARKERS = (
    "instrumental",
    "karaoke",
    "minus",
    "минус",
    "без слов",
    "без вокала",
    "no vocal",
    "no vocals",
    "piano version",
    "piano cover",
    "lofi beat",
    "lo-fi beat",
)

_CYRILLIC = re.compile(r"[А-Яа-яЁё]")
_LATIN = re.compile(r"[A-Za-z]")


@dataclass(frozen=True)
class TextFeatures:
    language: str
    instrumental: bool


@dataclass(frozen=True)
class AudioFeatures:
    energy: float
    brightness: float
    tempo_bpm: float
    vocal_ratio: float
    instrumental: bool


def analyze_text(*parts: str | None) -> TextFeatures:
    haystack = " ".join(part for part in parts if part).strip()
    lowered = haystack.lower()
    instrumental = any(marker in lowered for marker in INSTRUMENTAL_MARKERS)
    cyr = len(_CYRILLIC.findall(haystack))
    lat = len(_LATIN.findall(haystack))
    letters = cyr + lat
    if instrumental:
        language = "instrumental"
    elif letters == 0:
        language = "unknown"
    elif cyr / letters >= 0.35:
        language = "ru"
    else:
        language = "foreign"
    return TextFeatures(language=language, instrumental=instrumental)


def pcm16le_to_floats(raw: bytes) -> list[float]:
    samples = array.array("h")
    samples.frombytes(raw[: len(raw) - (len(raw) % 2)])
    return [sample / 32768.0 for sample in samples]


def analyze_pcm(samples: list[float], sample_rate: int) -> AudioFeatures:
    if not samples or sample_rate <= 0:
        return AudioFeatures(0.0, 0.0, 0.0, 0.0, False)
    energy = _rms(samples)
    brightness = _zcr(samples)
    tempo = _tempo_bpm(samples, sample_rate)
    vocal_ratio = _vocal_ratio(samples, sample_rate)
    instrumental = vocal_ratio < 0.18 and brightness < 0.12
    return AudioFeatures(
        energy=energy,
        brightness=brightness,
        tempo_bpm=tempo,
        vocal_ratio=vocal_ratio,
        instrumental=instrumental,
    )


def mood_scores(energy: float, brightness: float, tempo_bpm: float) -> dict[str, float]:
    tempo_n = _clamp((tempo_bpm - 60.0) / 120.0)
    energy_n = _clamp(energy / 0.22)
    bright_n = _clamp(brightness / 0.18)
    return {
        "energetic": tempo_n * 0.55 + energy_n * 0.45,
        "cheerful": tempo_n * 0.35 + bright_n * 0.40 + energy_n * 0.25,
        "calm": (1.0 - tempo_n) * 0.50 + (1.0 - energy_n) * 0.50,
        "sad": (1.0 - tempo_n) * 0.35 + (1.0 - bright_n) * 0.40 + (1.0 - energy_n) * 0.25,
    }


def matches_mood(mood: str, energy: float, brightness: float, tempo_bpm: float) -> bool:
    scores = mood_scores(energy, brightness, tempo_bpm)
    if mood not in scores:
        return True
    best = max(scores.values())
    return scores[mood] >= best - 0.08 or scores[mood] >= 0.52


def matches_activity(
    activity: str,
    energy: float,
    brightness: float,
    tempo_bpm: float,
    instrumental: bool,
    vocal_ratio: float,
) -> bool:
    scores = mood_scores(energy, brightness, tempo_bpm)
    if activity == "waking":
        return scores["calm"] >= 0.48 or scores["cheerful"] >= 0.50 or (70 <= tempo_bpm <= 118 and energy <= 0.16)
    if activity == "road":
        return scores["energetic"] >= 0.50 or scores["cheerful"] >= 0.52 or tempo_bpm >= 100
    if activity == "work":
        return instrumental or vocal_ratio < 0.28 or scores["calm"] >= 0.52
    return True


def _rms(samples: list[float]) -> float:
    if not samples:
        return 0.0
    total = 0.0
    for sample in samples:
        total += sample * sample
    return math.sqrt(total / len(samples))


def _zcr(samples: list[float]) -> float:
    if len(samples) < 2:
        return 0.0
    crosses = 0
    prev = samples[0]
    for sample in samples[1:]:
        if (prev >= 0 > sample) or (prev < 0 <= sample):
            crosses += 1
        prev = sample
    return crosses / (len(samples) - 1)


def _tempo_bpm(samples: list[float], sample_rate: int) -> float:
    hop = 512
    if len(samples) < hop * 8:
        return 0.0
    envelope: list[float] = []
    for start in range(0, len(samples) - hop, hop):
        envelope.append(_rms(samples[start : start + hop]))
    onsets = [0.0]
    for index in range(1, len(envelope)):
        onsets.append(max(0.0, envelope[index] - envelope[index - 1]))
    if max(onsets) < 0.0015:
        return 74.0
    min_lag = max(1, int((60.0 * sample_rate) / (180.0 * hop)))
    max_lag = max(min_lag + 1, int((60.0 * sample_rate) / (60.0 * hop)))
    best_lag = min_lag
    best_score = -1.0
    scores: list[float] = []
    for lag in range(min_lag, min(max_lag, len(onsets) - 1)):
        score = 0.0
        for index in range(lag, len(onsets)):
            score += onsets[index] * onsets[index - lag]
        scores.append(score)
        if score > best_score:
            best_score = score
            best_lag = lag
    if best_lag <= 0 or not scores:
        return 74.0
    average = sum(scores) / len(scores)
    if best_score <= average * 1.15:
        return 78.0
    return 60.0 * sample_rate / (best_lag * hop)


def _vocal_ratio(samples: list[float], sample_rate: int) -> float:
    window = 1024
    if len(samples) < window:
        return 0.0
    vocal = 0.0
    total = 0.0
    step = window * 4
    for start in range(0, len(samples) - window, step):
        frame = samples[start : start + window]
        low = _goertzel(frame, sample_rate, 120.0)
        mid = (
            _goertzel(frame, sample_rate, 500.0)
            + _goertzel(frame, sample_rate, 1000.0)
            + _goertzel(frame, sample_rate, 2000.0)
        )
        high = _goertzel(frame, sample_rate, 6000.0)
        vocal += mid
        total += low + mid + high
    if total <= 0:
        return 0.0
    return vocal / total


def _goertzel(frame: list[float], sample_rate: int, freq: float) -> float:
    omega = 2.0 * math.pi * freq / sample_rate
    coeff = 2.0 * math.cos(omega)
    s0 = 0.0
    s1 = 0.0
    s2 = 0.0
    for sample in frame:
        s0 = sample + coeff * s1 - s2
        s2 = s1
        s1 = s0
    power = s1 * s1 + s2 * s2 - coeff * s1 * s2
    return max(0.0, power)


def _clamp(value: float) -> float:
    return max(0.0, min(1.0, value))
