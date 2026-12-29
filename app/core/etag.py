import hashlib
from typing import Any

import orjson
from fastapi import Request, Response
from fastapi.responses import Response as FastAPIResponse


def make_etag(payload: Any) -> str:
    body = orjson.dumps(payload, option=orjson.OPT_SORT_KEYS)
    digest = hashlib.sha256(body).hexdigest()
    return f'"{digest}"'


def apply_public_cache(response: Response, etag: str, max_age: int) -> None:
    response.headers["ETag"] = etag
    response.headers["Cache-Control"] = f"public, max-age={max_age}"


def maybe_not_modified(request: Request, etag: str) -> FastAPIResponse | None:
    incoming = request.headers.get("if-none-match")
    if incoming and incoming == etag:
        return FastAPIResponse(status_code=304, headers={"ETag": etag})
    return None
