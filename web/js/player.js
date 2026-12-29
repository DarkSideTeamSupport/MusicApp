import { api } from "./api.js";
import { getState, trackById } from "./store.js";

const audio = new Audio();
let queue = [];
let index = 0;
let timer = null;
const listeners = new Set();

function emit() {
  listeners.forEach((fn) => fn(snapshot()));
}

function snapshot() {
  const track = queue[index] || null;
  return {
    track,
    playing: !audio.paused && Boolean(track),
    current: audio.currentTime || 0,
    duration: audio.duration || track?.duration_sec || 0,
  };
}

export function onPlayer(fn) {
  listeners.add(fn);
  fn(snapshot());
  return () => listeners.delete(fn);
}

export function currentTrack() {
  return queue[index] || null;
}

export async function playTracks(tracks, startId) {
  queue = tracks.slice();
  index = Math.max(0, queue.findIndex((item) => String(item.id) === String(startId)));
  await loadCurrent(true);
}

async function loadCurrent(autoplay) {
  const track = queue[index];
  if (!track) return;
  clearInterval(timer);
  if (getState().source === "api") {
    audio.src = api.streamUrl(track.id);
  } else {
    audio.removeAttribute("src");
    audio.currentTime = 0;
    if (autoplay) startFakeClock();
  }
  if (autoplay && audio.src) {
    try {
      await audio.play();
    } catch {
      startFakeClock();
    }
  }
  emit();
}

function startFakeClock() {
  const track = queue[index];
  audio.currentTime = 0;
  timer = setInterval(() => {
    audio.currentTime += 0.25;
    if (audio.currentTime >= (track.duration_sec || 180)) next();
    else emit();
  }, 250);
}

export async function toggle() {
  if (!queue.length) return;
  if (getState().source !== "api" || !audio.src) {
    if (timer) {
      clearInterval(timer);
      timer = null;
    } else {
      startFakeClock();
    }
    emit();
    return;
  }
  if (audio.paused) await audio.play();
  else audio.pause();
  emit();
}

export async function next() {
  if (!queue.length) return;
  index = (index + 1) % queue.length;
  await loadCurrent(true);
}

export async function prev() {
  if (!queue.length) return;
  index = (index - 1 + queue.length) % queue.length;
  await loadCurrent(true);
}

export function seek(value) {
  audio.currentTime = value;
  emit();
}

audio.addEventListener("timeupdate", emit);
audio.addEventListener("ended", next);
audio.addEventListener("play", emit);
audio.addEventListener("pause", emit);

export function formatTime(total) {
  const sec = Math.max(0, Math.floor(total || 0));
  const m = Math.floor(sec / 60);
  const s = String(sec % 60).padStart(2, "0");
  return `${m}:${s}`;
}

export function coverStyle(seed) {
  const n = String(seed || "x").length * 17;
  return `background: linear-gradient(145deg, hsl(${160 + (n % 30)} 70% 42%), #121717 58%, hsl(${42 + (n % 18)} 55% 48%));`;
}

export { trackById };
