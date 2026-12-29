from pathlib import Path
root = Path(r"E:\projects\MisucApp\android\app\src\main\java\com\misuc\app\ui")
for path in sorted(root.rglob("*.kt")):
    text = path.read_text(encoding="utf-8")
    print(f"{path.relative_to(root)} lines={text.count(chr(10))+1} start={text.splitlines()[0]}")
