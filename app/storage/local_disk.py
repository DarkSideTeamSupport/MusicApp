import hashlib
import hmac
import time
from pathlib import Path
from urllib.parse import quote, urlencode

from app.core.config import Settings


class LocalDiskStorage:
    def __init__(self, settings: Settings, root: Path | None = None) -> None:
        self._settings = settings
        self._root = root or Path("data/storage")
        self._root.mkdir(parents=True, exist_ok=True)
        self._base = "http://127.0.0.1:8000"

    def _path(self, key: str) -> Path:
        if ".." in key or key.startswith(("/", "\\")):
            raise ValueError("Invalid object key")
        path = (self._root / key).resolve()
        if self._root.resolve() not in path.parents and path != self._root.resolve():
            raise ValueError("Invalid object key")
        return path

    def sign(self, method: str, key: str, expires_at: int, content_type: str) -> str:
        payload = f"{method}:{key}:{expires_at}:{content_type}".encode()
        return hmac.new(self._settings.app_secret_key.encode(), payload, hashlib.sha256).hexdigest()

    def verify(self, method: str, key: str, expires_at: int, content_type: str, signature: str) -> bool:
        if expires_at < int(time.time()):
            return False
        expected = self.sign(method, key, expires_at, content_type)
        return hmac.compare_digest(expected, signature)

    def _url(self, method: str, key: str, content_type: str, expires_in: int) -> str:
        expires_at = int(time.time()) + expires_in
        query = urlencode(
            {
                "exp": str(expires_at),
                "sig": self.sign(method, key, expires_at, content_type),
                "ct": content_type,
            }
        )
        return f"{self._base}/storage/object/{quote(key, safe='/')}?{query}"

    async def presign_put(self, key: str, content_type: str, expires_in: int) -> str:
        return self._url("PUT", key, content_type, expires_in)

    async def presign_get(self, key: str, expires_in: int) -> str:
        return self._url("GET", key, "", expires_in)

    async def head(self, key: str) -> dict[str, str | int] | None:
        path = self._path(key)
        meta = path.with_suffix(path.suffix + ".meta")
        if not path.is_file():
            return None
        content_type = "application/octet-stream"
        if meta.is_file():
            content_type = meta.read_text(encoding="utf-8").strip() or content_type
        return {"size": path.stat().st_size, "content_type": content_type}

    async def get_range(self, key: str, start: int, end: int) -> bytes:
        path = self._path(key)
        with path.open("rb") as handle:
            handle.seek(start)
            return handle.read(end - start + 1)

    async def download_to_path(self, key: str, path: str) -> None:
        Path(path).write_bytes(self._path(key).read_bytes())

    async def put_bytes(self, key: str, body: bytes, content_type: str) -> None:
        path = self._path(key)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(body)
        path.with_suffix(path.suffix + ".meta").write_text(content_type, encoding="utf-8")
