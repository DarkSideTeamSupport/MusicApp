const TOKEN_KEY = "misuc.access";

export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token) {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
}

async function request(path, options = {}) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  const token = getToken();
  if (token) headers.Authorization = `Bearer ${token}`;
  const response = await fetch(path, { ...options, headers });
  if (response.status === 204) return null;
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    const message = data?.error?.message || "Ошибка запроса";
    throw new Error(message);
  }
  return data;
}

export const api = {
  health: () => request("/health"),
  login: (email, password) => request("/auth/login", { method: "POST", body: JSON.stringify({ email, password }) }),
  register: (email, password, display_name) =>
    request("/auth/register", { method: "POST", body: JSON.stringify({ email, password, display_name }) }),
  me: () => request("/me"),
  tracks: () => request("/tracks?limit=30"),
  track: (id) => request(`/tracks/${id}`),
  artists: () => request("/artists?limit=30"),
  artist: (id) => request(`/artists/${id}`),
  albums: () => request("/albums?limit=30"),
  album: (id) => request(`/albums/${id}`),
  genres: () => request("/genres"),
  search: (q) => request(`/search?q=${encodeURIComponent(q)}&limit=20`),
  likes: () => request("/me/likes?limit=50"),
  like: (id) => request(`/tracks/${id}/like`, { method: "POST" }),
  unlike: (id) => request(`/tracks/${id}/like`, { method: "DELETE" }),
  recommendations: () => request("/recommendations?limit=20"),
  playlists: () => request("/playlists?limit=30"),
  streamUrl: (id) => `/tracks/${id}/stream`,
};
