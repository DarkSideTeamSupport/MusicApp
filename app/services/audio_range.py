def parse_range(header: str | None, size: int) -> tuple[int, int, bool]:
    if size <= 0:
        return 0, 0, False
    if not header or not header.startswith("bytes="):
        return 0, size - 1, False
    spec = header.removeprefix("bytes=").split(",")[0].strip()
    start_text, _, end_text = spec.partition("-")
    if start_text == "":
        length = int(end_text or "0")
        start = max(size - length, 0)
        return start, size - 1, True
    start = int(start_text)
    end = int(end_text) if end_text else size - 1
    start = max(0, min(start, size - 1))
    end = max(start, min(end, size - 1))
    return start, end, True
