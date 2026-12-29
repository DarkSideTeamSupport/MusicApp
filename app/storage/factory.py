import socket
from urllib.parse import urlparse

from app.core.config import Settings
from app.storage.local_disk import LocalDiskStorage
from app.storage.protocol import StorageClient
from app.storage.r2_client import R2StorageClient


def _reachable(url: str) -> bool:
    parsed = urlparse(url)
    host = parsed.hostname or "127.0.0.1"
    port = parsed.port or (443 if parsed.scheme == "https" else 80)
    try:
        with socket.create_connection((host, port), timeout=0.4):
            return True
    except OSError:
        return False


def build_storage(settings: Settings) -> StorageClient:
    if _reachable(settings.r2_endpoint_url):
        return R2StorageClient(settings)
    return LocalDiskStorage(settings)
