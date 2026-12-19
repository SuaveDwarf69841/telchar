#!/usr/bin/env python3
"""Builds web/dist: copies the preview shell and merges assets/codex/*.json into codex.json."""
import json, pathlib, shutil, sys
root = pathlib.Path(__file__).resolve().parent.parent
src, out = root / "web", root / "web/dist"
out.mkdir(parents=True, exist_ok=True)
merged = {"disciplines": [], "paths": [], "techniques": [], "eras": [], "troubles": [], "styles": [], "glossary": [], "fixes": []}
photos = {}
for f in sorted((root / "app/src/main/assets/codex").glob("*.json")):
    obj = json.loads(f.read_text(encoding="utf-8"))
    for k in ("disciplines", "paths", "techniques", "eras", "troubles", "styles", "glossary", "fixes"):
        merged[k] += obj.get(k, [])
    if "tree" in obj:
        merged["tree"] = obj["tree"]
    for tid, ps in obj.get("photos", {}).items():
        photos.setdefault(tid, []).extend(ps)
# photos kept in their own file join their technique, as the app does
for t in merged["techniques"]:
    extra = [p for p in photos.get(t["id"], []) if p["src"] not in {q["src"] for q in t.get("photos", [])}]
    if extra:
        t["photos"] = t.get("photos", []) + extra
cycle = sys.argv[1] if len(sys.argv) > 1 else "Development build"
note = sys.argv[2] if len(sys.argv) > 2 else ""
merged["build"] = {"cycle": cycle, "note": note}
(out / "codex.json").write_text(json.dumps(merged, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
for name in ["index.html", "style.css", "app.js", "fx.css", "fx.js"]:
    if (src / name).exists():
        shutil.copy(src / name, out / name)
if (root / "app/src/main/assets/photos").exists():
    shutil.copytree(root / "app/src/main/assets/photos", out / "photos", dirs_exist_ok=True)
print("built", out, (out / "codex.json").stat().st_size, "bytes")
