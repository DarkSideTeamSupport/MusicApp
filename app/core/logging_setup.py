import logging
import sys

from pythonjsonlogger.json import JsonFormatter


class RedactingFilter(logging.Filter):
    _blocked = ("password", "token", "authorization", "presign", "cookie", "secret")

    def filter(self, record: logging.LogRecord) -> bool:
        message = str(record.getMessage()).lower()
        if any(word in message for word in self._blocked):
            record.msg = "[redacted log line]"
            record.args = ()
        return True


def setup_logging(debug: bool) -> None:
    handler = logging.StreamHandler(sys.stdout)
    handler.setFormatter(
        JsonFormatter("%(asctime)s %(levelname)s %(name)s %(message)s")
    )
    handler.addFilter(RedactingFilter())
    root = logging.getLogger()
    root.handlers.clear()
    root.addHandler(handler)
    root.setLevel(logging.DEBUG if debug else logging.INFO)
    logging.getLogger("uvicorn.access").setLevel(logging.WARNING)
