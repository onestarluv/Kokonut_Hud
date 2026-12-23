"""Korean mob names for messages drawn by the HUD, which cannot draw translation keys.

py tools/entity_names.py [.minecraft folder]   (from Kokonut_HUD) -> common-resources/entity-names.properties
"""
import json
import os
import sys
from pathlib import Path

assets = Path(sys.argv[1] if len(sys.argv) > 1 else os.path.expandvars(r"%APPDATA%\.minecraft")) / "assets"
index = max((assets / "indexes").glob("*.json"), key=lambda p: p.stat().st_mtime)
digest = json.loads(index.read_text("utf-8"))["objects"]["minecraft/lang/ko_kr.json"]["hash"]
names = json.loads((assets / "objects" / digest[:2] / digest).read_text("utf-8"))
prefix = "entity.minecraft."
rows = [f"{k}={v}\n" for k, v in sorted(names.items()) if k.startswith(prefix)]
out = Path(__file__).resolve().parent.parent / "common-resources/entity-names.properties"
out.write_text("# 바닐라 생물 이름(ko_kr). 생성: py tools/entity_names.py\n" + "".join(rows), encoding="utf-8", newline="\n")
print(len(rows), index.name)
