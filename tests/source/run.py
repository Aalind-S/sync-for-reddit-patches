"""Run from the repository root with python tests/source/run.py (JDK 21).

Compile the production methods verbatim with local stand-ins for Android APIs.
No network, real providers, or user files are accessed.
"""
from pathlib import Path
import subprocess
import tempfile

root = Path("extensions/syncforreddit/src/main/java/app/morphe/extension/syncforreddit")
with tempfile.TemporaryDirectory() as tmp:
    for fixture in sorted(Path(__file__).parent.glob("*Test.java")):
        text = fixture.read_text(encoding="utf-8")
        for line in text.splitlines():
            if line.startswith("// include "):
                path, start, stop = line[11:].split("|")
                source_path = Path(path) if path.startswith("extensions/") else root / path
                source = source_path.read_text(encoding="utf-8")
                first = source.index(start)
                last = source.index(stop, first) if stop else source.rindex("}")
                text = text.replace(line, source[first:last].replace(
                    "app.morphe.extension.syncforreddit.ui.feedback.record.OnScreen", "OnScreen"))
        target = Path(tmp) / fixture.name
        target.write_text(text, encoding="utf-8")
        subprocess.run(["java", "-ea", str(target)], check=True)
