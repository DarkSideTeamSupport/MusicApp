from hashlib import sha256


class MemoryStorageClient:
    def __init__(self) -> None:
        self.objects: dict[str, tuple[bytes, str]] = {}

    async def presign_put(self, key: str, content_type: str, expires_in: int) -> str:
        return f"https://storage.test/put/{key}?ttl={expires_in}&ct={content_type}"

    async def presign_get(self, key: str, expires_in: int) -> str:
        return f"https://storage.test/get/{key}?ttl={expires_in}"

    async def head(self, key: str) -> dict[str, str | int] | None:
        item = self.objects.get(key)
        if item is None:
            return None
        body, content_type = item
        return {"size": len(body), "content_type": content_type}

    async def get_range(self, key: str, start: int, end: int) -> bytes:
        body, _ = self.objects[key]
        return body[start : end + 1]

    async def download_to_path(self, key: str, path: str) -> None:
        body, _ = self.objects[key]
        with open(path, "wb") as handle:
            handle.write(body)

    def put(self, key: str, body: bytes, content_type: str) -> None:
        self.objects[key] = (body, content_type)

    async def put_bytes(self, key: str, body: bytes, content_type: str) -> None:
        self.objects[key] = (body, content_type)

    def fingerprint(self, key: str) -> str:
        body, _ = self.objects[key]
        return sha256(body).hexdigest()
