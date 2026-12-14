#!/usr/bin/env python3
"""Lays out the skill tree on a hexagon grid and writes assets/codex/06_tree.json.

The centre holds the core skills every apprentice learns first. Each discipline
gets a wedge around it, sized by how many skills it has. Skills sit further out
the more steps of prerequisites they need, so the map reads from novice in the
middle to master at the edge. Re-run after adding techniques.
"""
import json, math, pathlib, functools

root = pathlib.Path(__file__).resolve().parent.parent
codex = root / "app/src/main/assets/codex"
out = codex / "06_tree.json"

CORE = ["workshop-safety", "bench-setup", "measuring-marking", "metals-and-alloys", "jewellery-math",
        "piercing-saw", "filing-finishing", "annealing", "pickling", "drilling", "silver-soldering", "jewellery-drawing"]
ORDER = ["silver", "finishing", "casting", "setting", "gold", "filigree", "enamel", "surface", "lapidary"]
# Ready-made goals: a project and the skills it needs. The tree routes through everything they build on.
PROJECTS = [
    {"name": "Bezel-set pendant", "goal": ["bezel-setting", "pendant-bails"]},
    {"name": "Wedding band", "goal": ["comfort-fit-band"]},
    {"name": "Engraved signet ring", "goal": ["signet-ring", "monogram-engraving"]},
    {"name": "Claw-set engagement ring", "goal": ["claw-basket", "ring-head-assembly", "prong-setting"]},
    {"name": "Hinged bangle", "goal": ["hinged-bangle"]},
    {"name": "Filigree earrings", "goal": ["filigree-frames", "earring-making"]},
    {"name": "Enamelled pendant", "goal": ["champleve", "pendant-bails"]},
    {"name": "Cast ring from a wax", "goal": ["wax-carving", "lost-wax-casting", "casting-cleanup"]},
    {"name": "Hand-made chain and clasp", "goal": ["curb-chain", "box-clasp"]},
    {"name": "Locket", "goal": ["locket-making"]},
    {"name": "Granulated gold pendant", "goal": ["granulation", "high-karat-gold", "pendant-bails"]},
    {"name": "Raised silver cup", "goal": ["raising", "planishing"]},
    {"name": "Cloisonné pendant", "goal": ["cloisonne", "enamel-stoning", "pendant-bails"]},
    {"name": "Etched copper and silver cuff", "goal": ["electro-etching", "cuff-bracelet"]},
    {"name": "Tufa-cast pendant", "goal": ["tufa-casting", "pendant-bails"]},
    {"name": "Rose gold stacking rings", "goal": ["rose-gold", "stacking-rings"]},
    {"name": "Filigree bead necklace", "goal": ["filigree-doming", "filigree-beads"]},
    {"name": "Forged silver spoon", "goal": ["spoon-forging", "planishing"]},
    {"name": "Sunk silver dish", "goal": ["sinking"]},
    {"name": "Link bracelet", "goal": ["link-bracelet"]},
    {"name": "Micro pavé halo ring", "goal": ["micro-pave", "halo-setting"]},
    {"name": "Selling your own work", "goal": ["commissions", "pricing-work", "jewellery-photography"]},
    {"name": "Kundan pendant", "goal": ["kundan-setting", "pendant-bails"]},
    {"name": "Celtic knot pendant", "goal": ["celtic-knotwork", "pendant-bails"]},
    {"name": "Metal clay charm", "goal": ["metal-clay"]},
    {"name": "Engraved inscription locket", "goal": ["locket-making", "script-engraving"]},
    {"name": "Platinum solitaire ring", "goal": ["platinum-setting", "ring-head-assembly"]},
    {"name": "Cast gold ring", "goal": ["gold-casting", "casting-cleanup"]},
    {"name": "Cabochon pendant from your own rough", "goal": ["cabochon-cutting", "stone-polishing", "bezel-setting", "pendant-bails"]},
    {"name": "Your first faceted gem", "goal": ["faceting"]},
    {"name": "Bench jeweller's repair kit", "goal": ["shank-repair", "retipping-claws", "chain-repair", "ring-sizing"]},
]
RANKS = [
    {"name": "Novice", "letter": "E", "rule": "start", "blurb": "Every master started here. Learn the core skills in the centre of the grid."},
    {"name": "Apprentice", "letter": "D", "rule": "core", "blurb": "Master every core skill at the centre."},
    {"name": "Journeyman", "letter": "C", "rule": "each:3", "blurb": "Master at least 3 skills in every discipline."},
    {"name": "Craftsman", "letter": "B", "rule": "share:0.5", "blurb": "Master half of all the skills on the grid."},
    {"name": "Master", "letter": "A", "rule": "capstones+share:0.75", "blurb": "Master the masterwork of every discipline and three quarters of all skills."},
    {"name": "Master Artisan", "letter": "S", "rule": "share:1", "blurb": "Master every skill on the grid."},
]

T = {}
for f in sorted(codex.glob("*.json")):
    if f.name == out.name:
        continue
    for t in json.loads(f.read_text(encoding="utf-8")).get("techniques", []):
        T[t["id"]] = t

def reqs(i):
    """Prerequisites as the tree uses them: skills with none hang off workshop safety."""
    p = [x for x in T[i].get("prereqs", []) if x in T]
    if not p and i != "workshop-safety":
        p = ["workshop-safety"]
    return p

@functools.lru_cache(None)
def depth(i):
    p = reqs(i)
    return 0 if not p else 1 + max(depth(x) for x in p)

# Hexagon grid, pointy top, axial coordinates.
def to_xy(q, r):
    return math.sqrt(3) * (q + r / 2), 1.5 * r

def ring(radius):
    if radius == 0:
        return [(0, 0)]
    dirs = [(1, 0), (1, -1), (0, -1), (-1, 0), (-1, 1), (0, 1)]
    q, r = -radius, radius
    cells = []
    for dq, dr in dirs:
        for _ in range(radius):
            cells.append((q, r)); q += dq; r += dr
    return cells

ALL = [c for k in range(40) for c in ring(k)]
used = {}

def place(i, x, y):
    best = min((c for c in ALL if c not in used), key=lambda c: (to_xy(*c)[0] - x) ** 2 + (to_xy(*c)[1] - y) ** 2)
    used[best] = i
    return best

pos = {}
core = sorted(CORE, key=lambda i: (depth(i), T[i]["level"]))
for i, c in zip(core, ring(0) + ring(1) + ring(2)):
    used[c] = i; pos[i] = c

rest = [i for i in T if i not in CORE]
counts = {d: sum(1 for i in rest if T[i]["discipline"] == d) for d in ORDER}
total = sum(counts.values())
start, wedges = -90.0, {}
for d in ORDER:
    span = 360.0 * counts[d] / total
    wedges[d] = (start, span); start += span

modules = []
for d in ORDER:
    a0, span = wedges[d]
    mine = sorted((i for i in rest if T[i]["discipline"] == d), key=lambda i: (depth(i), T[i]["level"], T[i]["title"]))
    # Fill outward: each skill aims for the next free spot in its wedge, deeper skills further out.
    for k, i in enumerate(mine):
        frac = (k * 0.618) % 1.0
        ang = math.radians(a0 + span * (0.12 + 0.76 * frac))
        rad = 3.6 + 1.25 * depth(i) + 0.08 * k
        pos[i] = place(i, rad * math.cos(ang), rad * math.sin(ang))
    mid = math.radians(a0 + span / 2)
    far = max(math.hypot(*to_xy(*pos[i])) for i in mine) + 1.6
    modules.append({"discipline": d, "x": round(far * math.cos(mid), 2), "y": round(far * math.sin(mid), 2),
                    "a0": round(a0, 2), "span": round(span, 2), "reach": round(far - 0.6, 2)})

# The masterwork of each discipline: its hardest skill, unless chosen by hand.
# Fire-gilding is left out because it is taught for recognition only (mercury).
CHOSEN = {"silver": "raising"}
NOT_MASTERWORK = {"fire-gilding"}
caps = []
for d in ORDER:
    mine = [i for i in rest if T[i]["discipline"] == d and i not in NOT_MASTERWORK]
    caps.append(CHOSEN.get(d) or max(mine, key=lambda i: (T[i]["level"], depth(i), T[i]["title"])))

def parent(i):
    """The one line drawn into a skill on the map: its deepest prerequisite, preferring its own discipline."""
    return max(reqs(i), key=lambda r: (T[r]["discipline"] == T[i]["discipline"] and r not in CORE, depth(r), r))

tree = {
    "core": CORE,
    "capstones": caps,
    "ranks": RANKS,
    "projects": [p for p in PROJECTS if all(g in T for g in p["goal"])],
    "modules": modules,
    "nodes": [{"id": i, "q": pos[i][0], "r": pos[i][1], "req": reqs(i), **({"up": parent(i)} if reqs(i) else {})}
              for i in sorted(T, key=lambda i: (depth(i), i))],
}
out.write_text(json.dumps({"tree": tree}, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
missing = [g for p in PROJECTS for g in p["goal"] if g not in T]
if missing:
    raise SystemExit(f"projects name unknown skills: {missing}")
print(f"tree: {len(tree['nodes'])} nodes, max depth {max(depth(i) for i in T)}, capstones {caps}")
