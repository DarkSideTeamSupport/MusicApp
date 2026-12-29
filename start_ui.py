import subprocess
from pathlib import Path

python = Path(r"E:\Python313\python.exe")
subprocess.check_call(
    [
        str(python),
        "-m",
        "uvicorn",
        "app.main:app",
        "--host",
        "127.0.0.1",
        "--port",
        "8000",
    ],
    cwd=r"E:\projects\MisucApp",
)
