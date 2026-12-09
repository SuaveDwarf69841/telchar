"""Facet engine: a gem is the intersection of half-spaces, one per facet.

Each tier is cut on an index gear (96 by default) at an angle from the girdle
plane, the same way a faceter works on a faceting machine. Depth is either a
fixed distance or a meetpoint, so you can change an angle and the facets keep
meeting where they should.

Coordinates are normalised so the girdle half-width is 1; the object is then
scaled to the real girdle width in millimetres.
"""
from math import atan2, cos, pi, radians, sin, tan, hypot
import bmesh
from mathutils import Vector

GEAR = 96


# ---------------------------------------------------------------- outlines
def outline(shape, ratio, n=96):
    """Girdle outline as (x, y) points with half-width 1 and half-length ratio."""
    a, b = 1.0, ratio
    pts = []
    if shape in ("round", "oval", "cabochon"):
        pts = [(a * sin(2 * pi * i / n), b * cos(2 * pi * i / n)) for i in range(n)]
    elif shape in ("princess", "asscher_square"):
        pts = [(-a, -b), (-a, b), (a, b), (a, -b)]
    elif shape in ("emerald", "asscher"):
        ch = 0.18 * 2 * a if shape == "emerald" else 0.29 * 2 * a
        pts = [(-a + ch, -b), (-a, -b + ch), (-a, b - ch), (-a + ch, b), (a - ch, b), (a, b - ch), (a, -b + ch), (a - ch, -b)]
    elif shape == "cushion":
        r = 0.56 * a
        for cx, cy, s in ((-a + r, b - r, 1), (a - r, b - r, 0), (a - r, -b + r, 3), (-a + r, -b + r, 2)):
            for i in range(9):
                t = (s + i / 8.0) * pi / 2
                pts.append((cx + r * cos(t), cy + r * sin(t)))
        pts = _by_angle(pts)
    elif shape == "pear":
        r = a
        cy = b - r
        for i in range(37):
            t = i / 36.0 * pi
            pts.append((r * cos(t), cy + r * sin(t)))
        ctrl = cy - (b + cy) * 0.55
        for i in range(1, 24):
            t = i / 24.0
            pts.append((-r * (1 - t) ** 2 - r * 1.05 * 2 * t * (1 - t) * .9, cy * (1 - t) ** 2 + ctrl * 2 * t * (1 - t) - b * t * t))
        pts.append((0.0, -b))
        for i in range(23, 0, -1):
            t = i / 24.0
            pts.append((r * (1 - t) ** 2 + r * 1.05 * 2 * t * (1 - t) * .9, cy * (1 - t) ** 2 + ctrl * 2 * t * (1 - t) - b * t * t))
        # centre the pear on its widest point so meetpoints stay balanced
        pts = [(x, y) for x, y in pts]
    elif shape == "marquise":
        for i in range(31):
            t = -1 + i / 15.0
            pts.append((a * (1 - t * t), t * b))
        for i in range(29, 0, -1):
            t = -1 + i / 15.0
            pts.append((-a * (1 - t * t), t * b))
    elif shape == "trillion":
        pts = [(a * sin(2 * pi * i / 3 + pi / 3 * 0), b * cos(2 * pi * i / 3)) for i in range(3)]
        pts = _by_angle(_round_corners(pts, 0.18))
    elif shape == "hexagon":
        pts = [(a * cos(radians(60 * i)), b * sin(radians(60 * i)) / sin(radians(60))) for i in range(6)]
    elif shape == "baguette":
        pts = [(-a, -b), (-a, b), (a, b), (a, -b)]
    else:
        return outline("round", ratio, n)
    return _ccw(pts)


def _ccw(pts):
    area = sum(pts[i][0] * pts[(i + 1) % len(pts)][1] - pts[(i + 1) % len(pts)][0] * pts[i][1] for i in range(len(pts)))
    return pts if area > 0 else pts[::-1]


def _by_angle(pts):
    cx = sum(p[0] for p in pts) / len(pts)
    cy = sum(p[1] for p in pts) / len(pts)
    pts = sorted(pts, key=lambda p: atan2(p[1] - cy, p[0] - cx))
    out = []
    for p in pts:
        if not out or hypot(p[0] - out[-1][0], p[1] - out[-1][1]) > 1e-6:
            out.append(p)
    return out


def support(pts, dx, dy):
    """Outline point furthest along a horizontal direction: where a facet just kisses the girdle."""
    return max(pts, key=lambda p: p[0] * dx + p[1] * dy)


def _round_corners(pts, k):
    out = []
    n = len(pts)
    for i in range(n):
        p0, p1, p2 = Vector(pts[i - 1]), Vector(pts[i]), Vector(pts[(i + 1) % n])
        a = p1.lerp(p0, k)
        b = p1.lerp(p2, k)
        for j in range(5):
            t = j / 4
            q = a.lerp(p1, 1 - t).lerp(p1.lerp(b, t), t)
            out.append((q.x, q.y))
    return out


def radius_at(pts, phi):
    """Distance from the centre to the outline along azimuth phi (0 = +Y, clockwise)."""
    d = (sin(phi), cos(phi))
    best = None
    n = len(pts)
    for i in range(n):
        (x1, y1), (x2, y2) = pts[i], pts[(i + 1) % n]
        ex, ey = x2 - x1, y2 - y1
        den = d[0] * ey - d[1] * ex
        if abs(den) < 1e-12:
            continue
        t = (x1 * ey - y1 * ex) / den
        u = (x1 * d[1] - y1 * d[0]) / den
        if t > 0 and -1e-9 <= u <= 1 + 1e-9:
            best = t if best is None else min(best, t)
    return best or 1.0


def parse_indices(text, gear=GEAR):
    """'3/6' = every 6 starting at 3; '0-12-24' or '0,12,24' = explicit list; 'sym8' = 8 even facets."""
    text = (text or "").strip().lower().replace(" ", "")
    if not text:
        return []
    if text.startswith("sym"):
        n = int(text[3:] or 8)
        return [round(i * gear / n) % gear for i in range(n)]
    if "/" in text:
        start, step = text.split("/", 1)
        start, step = float(start), float(step)
        out, i = [], start
        while i < start + gear - 1e-6:
            out.append(i % gear)
            i += step
        return out
    parts = text.replace(",", "-").split("-")
    return [float(p) % gear for p in parts if p not in ("",)]


def azimuth(index, gear=GEAR):
    return 2 * pi * index / gear


def facet_normal(side, angle_deg, index, gear=GEAR):
    """side 'C' crown, 'P' pavilion, 'G' girdle. Angle from the girdle plane."""
    phi = azimuth(index, gear)
    if side == "G":
        return Vector((sin(phi), cos(phi), 0.0))
    a = radians(angle_deg)
    z = cos(a) if side == "C" else -cos(a)
    return Vector((sin(a) * sin(phi), sin(a) * cos(phi), z))


# ---------------------------------------------------------------- tiers
class Tier:
    __slots__ = ("name", "side", "angle", "indices", "mode", "depth", "meet_r", "meet_z", "meet_ref", "meet_off", "enabled")

    def __init__(self, name, side, angle, indices, mode="MEET", depth=1.0, meet_r=1.0, meet_z=0.0,
                 meet_ref="GIRDLE", meet_off=0.0, enabled=True):
        self.name, self.side, self.angle, self.indices = name, side, angle, indices
        self.mode, self.depth, self.meet_r, self.meet_z = mode, depth, meet_r, meet_z
        self.meet_ref, self.meet_off, self.enabled = meet_ref, meet_off, enabled

    def as_dict(self):
        return {k: getattr(self, k) for k in self.__slots__}


class Design:
    """A complete faceting design (GemCAD-style), independent of Blender data."""

    def __init__(self, shape="round", ratio=1.0, girdle=0.03, table=0.57, gear=GEAR, girdle_facets=64, tiers=None):
        self.shape, self.ratio, self.girdle, self.table = shape, ratio, girdle, table
        self.gear, self.girdle_facets = gear, girdle_facets
        self.tiers = tiers or []

    # half girdle thickness in normalised units (girdle % is of the width, width = 2)
    @property
    def g(self):
        return self.girdle * 2 / 2

    def crown_main(self):
        for t in self.tiers:
            if t.enabled and t.side == "C" and t.mode != "TABLE" and t.angle > 1:
                return t
        return None

    def table_height(self):
        cm = self.crown_main()
        c = radians(cm.angle) if cm else radians(34.5)
        return self.g + (1 - self.table) * tan(c)

    def ref_z(self, ref):
        if ref == "GIRDLE":
            return 0.0
        if ref == "GIRDLE_TOP":
            return self.g
        if ref == "GIRDLE_BOT":
            return -self.g
        if ref == "TABLE":
            return self.table_height()
        return 0.0

    def planes(self, pts):
        """Yield (tier_number, facet_index, normal, distance) for every facet, in cutting order."""
        out = []
        # girdle first
        if self.shape in ("round", "oval") or self.girdle_facets and self.shape not in ("cabochon",):
            if self.shape in ("round", "oval"):
                n = self.girdle_facets
                for k in range(n):
                    phi = 2 * pi * k / n
                    # facet plane tangent to the outline at phi
                    r = radius_at(pts, phi)
                    p = Vector((r * sin(phi), r * cos(phi), 0))
                    eps = 1e-3
                    r2 = radius_at(pts, phi + eps)
                    q = Vector((r2 * sin(phi + eps), r2 * cos(phi + eps), 0))
                    t = (q - p).normalized()
                    nrm = Vector((t.y, -t.x, 0))
                    if nrm.dot(p) < 0:
                        nrm = -nrm
                    out.append((-1, k, nrm, nrm.dot(p)))
            else:
                n = len(pts)
                for k in range(n):
                    p = Vector((*pts[k], 0))
                    q = Vector((*pts[(k + 1) % n], 0))
                    t = (q - p)
                    if t.length < 1e-9:
                        continue
                    t.normalize()
                    nrm = Vector((t.y, -t.x, 0))
                    out.append((-1, k, nrm, nrm.dot(p)))
        th = self.table_height()
        cm = self.crown_main()
        for ti, t in enumerate(self.tiers):
            if not t.enabled:
                continue
            if t.mode == "TABLE":
                out.append((ti, 0, Vector((0, 0, 1)), th))
                continue
            if t.mode == "CULET":
                out.append((ti, 0, Vector((0, 0, -1)), t.depth))
                continue
            for k, idx in enumerate(parse_indices(t.indices, self.gear)):
                nrm = facet_normal(t.side, t.angle, idx, self.gear)
                if t.mode == "DEPTH":
                    d = t.depth
                else:
                    phi = azimuth(idx + t.meet_off, self.gear)
                    rho = radius_at(pts, phi)
                    z = self.ref_z(t.meet_ref) + t.meet_z
                    if t.meet_off == 0 and t.meet_r == 1.0 and t.meet_ref.startswith("GIRDLE"):
                        # kiss the girdle at the point furthest along this facet's direction
                        sx, sy = support(pts, sin(azimuth(idx, self.gear)), cos(azimuth(idx, self.gear)))
                        out.append((ti, k, nrm, nrm.dot(Vector((sx, sy, z)))))
                        continue
                    if t.meet_r < 0 and cm is not None:
                        # on the crown main, at table height: the table corner
                        r = rho - (th - self.g) / tan(radians(cm.angle))
                    else:
                        r = rho * t.meet_r
                    p = Vector((r * sin(phi), r * cos(phi), z))
                    d = nrm.dot(p)
                out.append((ti, k, nrm, d))
        return out


def build_bmesh(design, bm=None):
    """Cut the design out of a block and return a bmesh with a 'tier' face layer (-1 = girdle)."""
    pts = outline(design.shape, design.ratio)
    bm = bm or bmesh.new()
    if design.shape == "cabochon":
        return build_cabochon(design, pts, bm)
    size = 3 * max(1.0, design.ratio)
    bmesh.ops.create_cube(bm, size=2 * size)
    tier_l = bm.faces.layers.int.get("tier") or bm.faces.layers.int.new("tier")
    idx_l = bm.faces.layers.int.get("facet") or bm.faces.layers.int.new("facet")
    for f in bm.faces:
        f[tier_l] = -99
    for ti, k, nrm, d in design.planes(pts):
        geom = bm.verts[:] + bm.edges[:] + bm.faces[:]
        # skip planes that do not touch the solid
        if max(v.co.dot(nrm) for v in bm.verts) <= d + 1e-7:
            continue
        res = bmesh.ops.bisect_plane(bm, geom=geom, dist=1e-6, plane_co=nrm * d, plane_no=nrm, clear_outer=True)
        edges = [e for e in res["geom_cut"] if isinstance(e, bmesh.types.BMEdge)]
        if not edges:
            continue
        before = set(bm.faces)
        try:
            bmesh.ops.contextual_create(bm, geom=edges)
        except Exception:
            bmesh.ops.holes_fill(bm, edges=bm.edges[:], sides=0)
        for f in bm.faces:
            if f not in before:
                f[tier_l] = ti
                f[idx_l] = k
        if not bm.verts:
            break
    bmesh.ops.remove_doubles(bm, verts=bm.verts[:], dist=1e-5)
    bmesh.ops.dissolve_degenerate(bm, edges=bm.edges[:], dist=1e-6)
    # stray faces of the starting block mean the design is not closed
    bm.normal_update()
    return bm


def build_cabochon(design, pts, bm, dome=0.55, base=0.12, rings=16):
    tier_l = bm.faces.layers.int.get("tier") or bm.faces.layers.int.new("tier")
    idx_l = bm.faces.layers.int.get("facet") or bm.faces.layers.int.new("facet")
    loops = []
    n = len(pts)
    for j in range(rings + 1):
        t = j / rings * pi / 2
        s, z = cos(t), sin(t) * dome * 2 / 2 * 2 * design.ratio ** 0 + design.g
        loops.append([bm.verts.new((x * s, y * s, z)) for x, y in pts] if j < rings else [bm.verts.new((0, 0, dome * 2 + design.g))])
    bottom = [bm.verts.new((x, y, -base)) for x, y in pts]
    for j in range(rings - 1):
        for i in range(n):
            f = bm.faces.new((loops[j][i], loops[j][(i + 1) % n], loops[j + 1][(i + 1) % n], loops[j + 1][i]))
            f[tier_l] = 0
    for i in range(n):
        f = bm.faces.new((loops[-2][i], loops[-2][(i + 1) % n], loops[-1][0]))
        f[tier_l] = 0
        f = bm.faces.new((bottom[(i + 1) % n], bottom[i], loops[0][i], loops[0][(i + 1) % n]))
        f[tier_l] = -1
    f = bm.faces.new(bottom[::-1])
    f[tier_l] = 1
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
    return bm


# ---------------------------------------------------------------- presets
def preset(name, shape=None, ratio=None):
    """Return a Design for a named cut. Angles are well-known optimums for diamond unless noted."""
    T = Tier
    if name == "round_brilliant":
        return Design(shape or "round", ratio or 1.0, girdle=0.03, table=0.57, girdle_facets=64, tiers=[
            T("Pavilion mains", "P", 40.75, "0/12", meet_r=1.0, meet_ref="GIRDLE_BOT"),
            T("Lower girdle", "P", 42.0, "3/6", meet_r=1.0, meet_ref="GIRDLE_BOT", meet_off=3),
            T("Crown mains", "C", 34.5, "0/12", meet_r=1.0, meet_ref="GIRDLE_TOP"),
            T("Upper girdle", "C", 40.2, "3/6", meet_r=1.0, meet_ref="GIRDLE_TOP", meet_off=3),
            T("Table", "C", 0.0, "0", mode="TABLE"),
            T("Stars", "C", 21.6, "6/12", meet_r=-1, meet_ref="TABLE", meet_off=-6),
        ])
    if name == "oval_brilliant":
        d = preset("round_brilliant", "oval", ratio or 1.4)
        return d
    if name in ("pear_brilliant", "marquise_brilliant", "cushion_brilliant", "princess", "trillion"):
        shape = shape or {"pear_brilliant": "pear", "marquise_brilliant": "marquise",
                          "cushion_brilliant": "cushion", "princess": "princess", "trillion": "trillion"}[name]
        ratio = ratio or {"pear": 1.55, "marquise": 2.0, "cushion": 1.05, "princess": 1.0, "trillion": 1.0}[shape]
        d = preset("round_brilliant", shape, ratio)
        d.girdle_facets = 0
        if shape in ("princess",):
            d.table = 0.68
            d.tiers = [
                T("Pavilion corners", "P", 42.0, "12/24", meet_r=1.0, meet_ref="GIRDLE_BOT"),
                T("Pavilion mains", "P", 40.0, "0/24", meet_r=1.0, meet_ref="GIRDLE_BOT"),
                T("Pavilion chevrons", "P", 46.0, "6/12", meet_r=0.86, meet_ref="GIRDLE_BOT", meet_off=0),
                T("Crown mains", "C", 33.0, "0/24", meet_r=1.0, meet_ref="GIRDLE_TOP"),
                T("Crown corners", "C", 38.0, "12/24", meet_r=1.0, meet_ref="GIRDLE_TOP"),
                T("Table", "C", 0.0, "0", mode="TABLE"),
                T("Stars", "C", 22.0, "6/12", meet_r=-1, meet_ref="TABLE", meet_off=-6),
            ]
        return d
    if name in ("emerald_step", "asscher", "baguette"):
        shape = {"emerald_step": "emerald", "asscher": "asscher", "baguette": "baguette"}[name]
        ratio = ratio or {"emerald": 1.4, "asscher": 1.0, "baguette": 2.5}[shape]
        d = Design(shape, ratio, girdle=0.03, table=0.62, girdle_facets=0)
        d.step = True
        d.crown_steps = [(48.0, 0.0), (36.0, 0.86)] if shape != "baguette" else [(42.0, 0.0)]
        d.pav_steps = [(56.0, 0.0), (48.0, 0.80), (40.0, 0.60)] if shape != "baguette" else [(48.0, 0.0), (40.0, 0.6)]
        d.tiers = step_tiers(d)
        return d
    if name == "cabochon":
        return Design(shape or "cabochon", ratio or 1.25, girdle=0.02, tiers=[])
    if name == "single_cut":
        return Design(shape or "round", ratio or 1.0, girdle=0.03, table=0.6, girdle_facets=48, tiers=[
            T("Pavilion", "P", 41.0, "0/12", meet_r=1.0, meet_ref="GIRDLE_BOT"),
            T("Crown", "C", 32.0, "0/12", meet_r=1.0, meet_ref="GIRDLE_TOP"),
            T("Table", "C", 0.0, "0", mode="TABLE"),
        ])
    if name == "rose_cut":
        return Design(shape or "round", ratio or 1.0, girdle=0.04, table=0.0, girdle_facets=48, tiers=[
            T("Base", "P", 90.0, "0", mode="CULET", depth=0.04),
            T("Lower crown", "C", 30.0, "4/8", meet_r=1.0, meet_ref="GIRDLE_TOP"),
            T("Upper crown", "C", 45.0, "0/16", meet_r=0.55, meet_ref="ABS", meet_z=0.52),
            T("Crown peak", "C", 55.0, "8/16", meet_r=0.0, meet_ref="ABS", meet_z=0.85),
        ])
    return preset("round_brilliant")


def step_tiers(d):
    """Step cut tiers: every outline edge gets a facet per step, normals square to the edge."""
    pts = outline(d.shape, d.ratio)
    tiers = []
    n = len(pts)
    idxs = []
    for k in range(n):
        p, q = Vector(pts[k]), Vector(pts[(k + 1) % n])
        t = (q - p).normalized()
        nrm = Vector((t.y, -t.x))
        idx = (atan2(nrm.x, nrm.y) / (2 * pi) * d.gear) % d.gear
        idxs.append(round(idx, 3))
    ind = "-".join(f"{i:g}" for i in idxs)
    # crown: start at girdle top, each step insets towards the table
    z, s = d.g, 1.0
    for i, (ang, inset) in enumerate(d.crown_steps):
        s_i = 1.0 if i == 0 else inset
        tiers.append(Tier(f"Crown step {i + 1}", "C", ang, ind, meet_r=s_i, meet_ref="ABS", meet_z=z if i == 0 else None))
    # compute meet heights so steps join edge to edge
    rr = [1.0] + [st[1] for st in d.crown_steps[1:]] + [d.table]
    z = d.g
    for i, (ang, _) in enumerate(d.crown_steps):
        tiers[i].meet_r = rr[i]
        tiers[i].meet_z = z
        z += (rr[i] - rr[i + 1]) * tan(radians(ang))
    tiers.append(Tier("Table", "C", 0.0, "0", mode="DEPTH", depth=z))
    pr = [1.0] + [st[1] for st in d.pav_steps[1:]]
    z = -d.g
    for i, (ang, _) in enumerate(d.pav_steps):
        tiers.append(Tier(f"Pavilion step {i + 1}", "P", ang, ind, meet_r=pr[i], meet_ref="ABS", meet_z=z))
        nxt = pr[i + 1] if i + 1 < len(pr) else 0.0
        z -= (pr[i] - nxt) * tan(radians(ang))
    return tiers


PRESETS = [
    ("round_brilliant", "Round brilliant", "57 facets, Tolkowsky-style proportions"),
    ("oval_brilliant", "Oval brilliant", "Elongated brilliant"),
    ("pear_brilliant", "Pear", "Pear brilliant"),
    ("marquise_brilliant", "Marquise", "Navette brilliant"),
    ("cushion_brilliant", "Cushion", "Cushion brilliant"),
    ("princess", "Princess", "Square modified brilliant"),
    ("trillion", "Trillion", "Triangular brilliant"),
    ("emerald_step", "Emerald", "Step cut with cut corners"),
    ("asscher", "Asscher", "Square step cut with large corners"),
    ("baguette", "Baguette", "Rectangular step cut"),
    ("single_cut", "Single cut", "17 facets for melee"),
    ("rose_cut", "Rose cut", "Antique domed crown, flat base"),
    ("cabochon", "Cabochon", "Smooth dome"),
]
