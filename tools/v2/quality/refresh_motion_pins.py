"""Re-pin reviewed motion exceptions after an owner-approved rewrite of their screens.

Usage: python3 tools/v2/quality/refresh_motion_pins.py [--write]
Without --write it only reports which pinned sources changed. A pin is refreshed only
when its primitive still sits on the pinned line; otherwise it is reported and left as is,
so the gate keeps flagging a moved or new animation.
"""
import hashlib
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
REGISTRY = ROOT / "tools/v2/quality/registry.json"


def main(write: bool) -> int:
    raw = REGISTRY.read_text(encoding="utf-8")
    data = json.loads(raw)
    stale = 0
    for pin in data.get("d56_v2_motion", []):
        text = (ROOT / pin["path"]).read_text(encoding="utf-8")
        digest = hashlib.sha256(text.encode("utf-8")).hexdigest()
        if digest == pin["source_sha256"]:
            continue
        lines = text.splitlines()
        on_line = 0 < pin["line"] <= len(lines) and pin["primitive"] in lines[pin["line"] - 1]
        print(("refresh " if on_line else "MOVED   ") + f"{pin['path']}:{pin['line']} {pin['primitive']}")
        stale += 1
        if write and on_line:
            raw = raw.replace(pin["source_sha256"], digest)
    if write:
        REGISTRY.write_text(raw, encoding="utf-8")
    print(f"{stale} pin(s) changed" + ("" if write else " (dry run)"))
    return 0


if __name__ == "__main__":
    sys.exit(main("--write" in sys.argv[1:]))
