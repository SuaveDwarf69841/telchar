#!/usr/bin/env python3
"""Validates assets/codex/*.json: structure, unique ids and cross references.
Exits non-zero on errors; prints warnings for dangling links."""
import json, pathlib, sys

root = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/codex"
tree = None
data = {"disciplines": [], "techniques": [], "eras": [], "tables": [], "paths": [], "glossary": [], "fixes": []}
errors, warnings = [], []
for f in sorted(root.glob("*.json")):
    try:
        obj = json.loads(f.read_text(encoding="utf-8"))
    except Exception as e:
        errors.append(f"{f.name}: invalid JSON: {e}")
        continue
    for k in data:
        data[k] += [dict(x, _file=f.name) for x in obj.get(k, [])]
    if "tree" in obj:
        tree = obj["tree"]

def ids(kind):
    seen = {}
    for x in data[kind]:
        if x["id"] in seen:
            errors.append(f"duplicate {kind} id {x['id']} in {x['_file']} and {seen[x['id']]}")
        seen[x["id"]] = x["_file"]
    return set(seen)

disc, tech, eras, tables, paths = ids("disciplines"), ids("techniques"), ids("eras"), ids("tables"), ids("paths")
seen_sym = set()
for fx in data["fixes"]:
    if not all(fx.get(k) for k in ("group", "sym", "why", "fix")):
        errors.append(f"fix in {fx['_file']}: needs group, sym, why and fix")
    if fx.get("sym") in seen_sym:
        errors.append(f"fix '{fx.get('sym')}' is listed twice")
    seen_sym.add(fx.get("sym"))
    for r in fx.get("ids", []):
        if r not in tech:
            errors.append(f"fix '{fx.get('sym')}': technique '{r}' not found")
for p in data["paths"]:
    for r in p.get("steps", []):
        if r not in tech:
            errors.append(f"path {p['id']}: technique '{r}' not found")
for t in data["techniques"]:
    where = f"{t['_file']}:{t['id']}"
    if t["discipline"] not in disc:
        errors.append(f"{where}: unknown discipline {t['discipline']}")
    if not 1 <= t.get("level", 1) <= 5:
        errors.append(f"{where}: level out of range")
        for v in t.get("videos", []):
            if not (v.get("title") and str(v.get("url", "")).startswith("https://")):
                errors.append(f"{where}: video needs a title and an https url")
    for s in t.get("steps", []):
        if not s.get("t") or not s.get("d"):
            errors.append(f"{where}: step missing t/d")
        if "f" in s and not 0 <= s["f"] < len(t.get("figs", [])):
            errors.append(f"{where}: step figure index {s['f']} out of range")
    for i in t.get("pf", []):
        if not 0 <= i < len(t.get("figs", [])):
            errors.append(f"{where}: pitfall figure index {i} out of range")
    if "why" in t and not isinstance(t["why"], str):
        errors.append(f"{where}: why must be text")
    if not all(isinstance(v, str) and v for v in t.get("variations", [])):
        errors.append(f"{where}: variations must be non-empty text")
    for s in t.get("specs", []):
        if len(s) != 2:
            errors.append(f"{where}: spec must be a [key, value] pair")
    for r in t.get("prereqs", []):
        if r not in tech:
            errors.append(f"{where}: prerequisite '{r}' not found")
        if r == t["id"]:
            errors.append(f"{where}: lists itself as a prerequisite")
    for r in t.get("related", []):
        if r not in tech:
            warnings.append(f"{where}: related technique '{r}' not found")
    for e in t.get("eras", []):
        if e not in eras:
            warnings.append(f"{where}: era '{e}' not found")
prereq = {t["id"]: t.get("prereqs", []) for t in data["techniques"]}
def loop(n, stack):
    if n in stack:
        return stack[stack.index(n):] + [n]
    for m in prereq.get(n, []):
        r = loop(m, stack + [n])
        if r:
            return r
for n in prereq:
    r = loop(n, [])
    if r:
        errors.append("prerequisites go round in a loop: " + " > ".join(r))
        break
for e in data["eras"]:
    for r in e.get("techniques", []):
        if r not in tech:
            warnings.append(f"era {e['id']}: technique '{r}' not found")
for tb in data["tables"]:
    n = len(tb["columns"])
    for i, row in enumerate(tb["rows"]):
        if len(row) != n:
            errors.append(f"table {tb['id']} row {i}: {len(row)} cells, expected {n}")

seen_terms = set()
for g in data["glossary"]:
    if not g.get("term") or not g.get("def"):
        errors.append(f"glossary entry missing term/def: {g}")
    if g.get("term", "").lower() in seen_terms:
        errors.append(f"glossary term repeated: {g['term']}")
    seen_terms.add(g.get("term", "").lower())
    for r in g.get("see", []):
        if r not in tech:
            errors.append(f"glossary {g.get('term')}: technique '{r}' not found")

# The skill tree must place every technique exactly once; rebuild it with tools/build_tree.py.
if tree is None:
    errors.append("skill tree missing: run tools/build_tree.py")
else:
    placed = [n["id"] for n in tree["nodes"]]
    cells = [(n["q"], n["r"]) for n in tree["nodes"]]
    missing, extra = set(tech) - set(placed), set(placed) - set(tech)
    if missing or extra or len(placed) != len(set(placed)):
        errors.append(f"skill tree out of date (missing {sorted(missing)[:5]}, extra {sorted(extra)[:5]}): run tools/build_tree.py")
    if len(cells) != len(set(cells)):
        errors.append("skill tree has two skills on one hexagon")
    for x in tree["core"] + tree["capstones"]:
        if x not in tech:
            errors.append(f"skill tree: core or masterwork '{x}' not found")
    by_id = {t["id"]: t for t in data["techniques"]}
    for n in tree["nodes"]:
        want = [r for r in by_id.get(n["id"], {}).get("prereqs", []) if r in tech] or (["workshop-safety"] if n["id"] != "workshop-safety" else [])
        if sorted(n["req"]) != sorted(want):
            errors.append(f"skill tree out of date for {n['id']}: run tools/build_tree.py")

strict = "--strict" in sys.argv
for w in warnings:
    print("warning:", w)
for e in errors:
    print("ERROR:", e)
print(f"{len(paths)} paths, {len(disc)} disciplines, {len(tech)} techniques, {len(eras)} eras, {len(tables)} tables; "
      f"{len(errors)} errors, {len(warnings)} warnings")
sys.exit(1 if errors or (strict and warnings) else 0)
