const artists = [
  { id: "a1", name: "Nord Lane", bio: "Ночной электро-поп с холодным вокалом." },
  { id: "a2", name: "Mira Sol", bio: "Тёплые синты и мягкий грув." },
  { id: "a3", name: "Kite Room", bio: "Инди с плотным басом." },
  { id: "a4", name: "Vela", bio: "Медленные треки для позднего вечера." },
];

const tracks = [
  { id: "t1", title: "Северный свет", artist_id: "a1", artist_name: "Nord Lane", album_id: "al1", duration_sec: 214, likes_count: 128, plays_count: 2400 },
  { id: "t2", title: "Тихий ток", artist_id: "a1", artist_name: "Nord Lane", album_id: "al1", duration_sec: 198, likes_count: 96, plays_count: 1800 },
  { id: "t3", title: "Линия горизонта", artist_id: "a2", artist_name: "Mira Sol", album_id: "al2", duration_sec: 241, likes_count: 210, plays_count: 4100 },
  { id: "t4", title: "Мята", artist_id: "a2", artist_name: "Mira Sol", album_id: "al2", duration_sec: 187, likes_count: 77, plays_count: 980 },
  { id: "t5", title: "Комната ветра", artist_id: "a3", artist_name: "Kite Room", album_id: "al3", duration_sec: 226, likes_count: 154, plays_count: 2700 },
  { id: "t6", title: "После полуночи", artist_id: "a4", artist_name: "Vela", album_id: "al4", duration_sec: 255, likes_count: 188, plays_count: 3300 },
  { id: "t7", title: "Стеклянный город", artist_id: "a3", artist_name: "Kite Room", album_id: "al3", duration_sec: 203, likes_count: 64, plays_count: 860 },
  { id: "t8", title: "Золотая пыль", artist_id: "a4", artist_name: "Vela", album_id: "al4", duration_sec: 232, likes_count: 141, plays_count: 1900 },
];

const albums = [
  { id: "al1", title: "Polar Draft", artist_id: "a1", artist_name: "Nord Lane" },
  { id: "al2", title: "Soft Current", artist_id: "a2", artist_name: "Mira Sol" },
  { id: "al3", title: "Open Window", artist_id: "a3", artist_name: "Kite Room" },
  { id: "al4", title: "Late Gold", artist_id: "a4", artist_name: "Vela" },
];

const genres = [
  { id: "g1", name: "Электро", slug: "electro" },
  { id: "g2", name: "Инди", slug: "indie" },
  { id: "g3", name: "Поп", slug: "pop" },
  { id: "g4", name: "Вечер", slug: "evening" },
];

export const demo = { artists, tracks, albums, genres };
