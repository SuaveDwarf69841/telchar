#!/usr/bin/env python3
"""Validates assets/codex/*.json: structure, unique ids and cross references.
Exits non-zero on errors; prints warnings for dangling links."""
import json, pathlib, sys

root = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/codex"
data = {"disciplines": [], "techniques": [], "eras": [], "tables": [], "paths": [], "glossary": []}
errors, warnings = [], []
for f in sorted(root.glob("*.json")):
    try:
        obj = json.loads(f.read_text(encoding="utf-8"))
    except Exception as e:
        errors.append(f"{f.name}: invalid JSON: {e}")
        continue
    for k in data:
        data[k] += [dict(x, _file=f.name) for x in obj.get(k, [])]

def ids(kind):
    seen = {}
    for x in data[kind]:
        if x["id"] in seen:
            errors.append(f"duplicate {kind} id {x['id']} in {x['_file']} and {seen[x['id']]}")
        seen[x["id"]] = x["_file"]
    return set(seen)

disc, tech, eras, tables, paths = ids("disciplines"), ids("techniques"), ids("eras"), ids("tables"), ids("paths")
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
    for s in t.get("steps", []):
        if not s.get("t") or not s.get("d"):
            errors.append(f"{where}: step missing t/d")
        if "f" in s and not 0 <= s["f"] < len(t.get("figs", [])):
            errors.append(f"{where}: step figure index {s['f']} out of range")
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

strict = "--strict" in sys.argv
for w in warnings:
    print("warning:", w)
for e in errors:
    print("ERROR:", e)
print(f"{len(paths)} paths, {len(disc)} disciplines, {len(tech)} techniques, {len(eras)} eras, {len(tables)} tables; "
      f"{len(errors)} errors, {len(warnings)} warnings")
sys.exit(1 if errors or (strict and warnings) else 0)
