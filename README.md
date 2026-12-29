# Misuc API

Backend музыкального стримингового сервиса: каталог, поиск, плейлисты, лайки, загрузка треков, модерация, рекомендации и стриминг через presigned URL.

Импорт и скачивание треков из YouTube и других внешних площадок в этот сервис не входят. В каталог попадают только файлы, которые загрузили пользователи или администраторы.

## Стек

Python 3.12, FastAPI, SQLAlchemy 2 async, asyncpg, Alembic, PostgreSQL 16, Redis, ARQ, Cloudflare R2 (S3 API). Локально MinIO заменяет R2.

## Запуск

1. Скопируйте `.env.example` в `.env` и задайте `APP_SECRET_KEY`.
2. `docker compose up --build`
3. API: `http://localhost:8000/health`

Для ручного запуска:

```
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
alembic upgrade head
uvicorn app.main:app --reload
arq app.workers.settings.WorkerSettings
```

Первого администратора назначьте SQL-запросом:

```
UPDATE users SET role = 'admin' WHERE email = 'you@example.com';
```

## API

- Auth: `POST /auth/register`, `/auth/login`, `/auth/refresh`, `GET /me`
- Каталог: `GET /tracks`, `/tracks/{id}`, `/artists`, `/albums`, `/genres`
- Поиск: `GET /search?q=&type=&limit=`
- Лайки: `POST/DELETE /tracks/{id}/like`, `GET /me/likes`
- Плейлисты: CRUD и треки плейлиста
- Рекомендации: `GET /recommendations`
- Загрузка: `POST /uploads/track/init|complete`, `/uploads/cover/init|complete`
- Стрим: `GET /tracks/{id}/stream` → 302 на presigned GET
- Прослушивание: `POST /tracks/{id}/play` с `play_id`
- Админка: модерация треков, CRUD артистов/альбомов/жанров, роли

Списки используют keyset-пагинацию: `cursor` и `limit`, в ответе `next_cursor`.

Загрузка идёт напрямую в bucket: клиент получает presigned PUT, затем вызывает `complete`. Аудио через FastAPI не проксируется.

## Безопасность

- Пароли: argon2id
- JWT access 15 минут + refresh с ротацией и отзывом
- Приватный bucket, короткий TTL presigned URL
- Проверка magic bytes, whitelist MIME
- Rate limit на auth и upload
- Блокировка после серии неудачных логинов
- Секреты только в `.env`

Проверка зависимостей: `pip install pip-audit && pip-audit -r requirements.txt`

## Производительность

Цели на сервере: чтение каталога с медианой < 50 мс, p95 < 150 мс; стрим отвечает редиректом.

Что уже заложено:

- async SQLAlchemy + пул соединений
- keyset вместо OFFSET
- атомарные счётчики `likes_count` / `plays_count`
- `select` только нужных колонок, батч-выборка артистов для списков
- in-process LRU + Redis
- кэш поиска 15 с, рекомендаций 5 мин, presigned URL короче TTL
- метаданные аудио считает воркер ARQ
- матрица co-like пересчитывается cron-задачей

Бенчмарк:

```
pip install locust
# либо
wrk -t4 -c64 -d30s http://localhost:8000/tracks
hey -n 2000 -c 50 http://localhost:8000/health
```

Смотрите p50/p95, число SQL round-trip, hit ratio Redis, длительность воркера метаданных. Узкие места обычно: холодный кэш поиска, argon2 на логине, пул Postgres.

Медленные запросы (> 200 мс) пишутся в лог как `slow_request`.

## Тесты

Нужны PostgreSQL 16 с расширениями `citext` и `pg_trgm`.

```
pytest
```

