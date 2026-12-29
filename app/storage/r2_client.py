import inspect
from typing import Any

import aioboto3
from botocore.config import Config

from app.core.config import Settings


class R2StorageClient:
    def __init__(self, settings: Settings) -> None:
        self._settings = settings
        self._session = aioboto3.Session()
        self._config = Config(signature_version="s3v4", s3={"addressing_style": "path"})

    def _client(self) -> Any:
        return self._session.client(
            "s3",
            endpoint_url=self._settings.r2_endpoint_url,
            aws_access_key_id=self._settings.r2_access_key_id,
            aws_secret_access_key=self._settings.r2_secret_access_key,
            region_name=self._settings.r2_region,
            config=self._config,
        )

    async def presign_put(self, key: str, content_type: str, expires_in: int) -> str:
        async with self._client() as client:
            url = client.generate_presigned_url(
                "put_object",
                Params={
                    "Bucket": self._settings.r2_bucket,
                    "Key": key,
                    "ContentType": content_type,
                },
                ExpiresIn=expires_in,
            )
            return await url if inspect.isawaitable(url) else url

    async def presign_get(self, key: str, expires_in: int) -> str:
        async with self._client() as client:
            url = client.generate_presigned_url(
                "get_object",
                Params={"Bucket": self._settings.r2_bucket, "Key": key},
                ExpiresIn=expires_in,
            )
            return await url if inspect.isawaitable(url) else url

    async def head(self, key: str) -> dict[str, str | int] | None:
        async with self._client() as client:
            try:
                response = await client.head_object(Bucket=self._settings.r2_bucket, Key=key)
            except client.exceptions.ClientError:
                return None
            return {
                "size": int(response.get("ContentLength", 0)),
                "content_type": str(response.get("ContentType", "")),
            }

    async def get_range(self, key: str, start: int, end: int) -> bytes:
        async with self._client() as client:
            response = await client.get_object(
                Bucket=self._settings.r2_bucket,
                Key=key,
                Range=f"bytes={start}-{end}",
            )
            return await response["Body"].read()

    async def download_to_path(self, key: str, path: str) -> None:
        async with self._client() as client:
            await client.download_file(self._settings.r2_bucket, key, path)

    async def put_bytes(self, key: str, body: bytes, content_type: str) -> None:
        async with self._client() as client:
            await client.put_object(
                Bucket=self._settings.r2_bucket,
                Key=key,
                Body=body,
                ContentType=content_type,
            )


