"""Mesh builders for metalwork. Everything is in millimetres (1 BU = 1 mm)."""
from math import cos, pi, sin, sqrt, atan2, tau
import bmesh
from mathutils import Vector, Matrix
from . import facet as F


# ---------------------------------------------------------------- ring shank
def profile_points(kind, w, t, k=12):
    """Cross-section of a band as (u across the finger, v outward) with v = 0 on the inside."""
    pts = []
    if kind == "FLAT":
        c = min(w, t) * 0.12
        pts = [(-w / 2, 0), (w / 2, 0), (w / 2, t - c), (w / 2 - c, t), (-w / 2 + c, t), (-w / 2, t - c)]
        return pts
    inner = []
    for i in range(k + 1):
        s = -1 + 2 * i / k
        u = s * w / 2
        bulge = 0.0
        if kind in ("COMFORT", "COURT"):
            bulge = 0.22 * t * (s * s)  # inside rises towards the edges
        inner.append((u, bulge))
    outer = []
    for i in range(k, -1, -1):
        s = -1 + 2 * i / k
        u = s * w / 2
        if kind == "FLAT_COURT":
            v = t
        elif kind == "KNIFE":
            v = 0.3 * t + 0.7 * t * (1 - abs(s))
        elif kind == "COURT":
            v = 0.45 * t + 0.55 * t * sqrt(max(0.0, 1 - s * s))
        else:  # D and comfort
            v = 0.35 * t + 0.65 * t * sqrt(max(0.0, 1 - s * s))
        outer.append((u, v))
    if kind == "FLAT_COURT":
        pts = inner + [(w / 2, t * 0.85), (w / 2 * 0.9, t), (-w / 2 * 0.9, t), (-w / 2, t * 0.85)]
        return pts
    return inner + outer[1:-1]


def shank(bm, us, width_top, width_bottom, thick_top, thick_bottom, profile="D", segments=128, gap_deg=0.0,
          flat_top=0.0):
    """A ring band lying in the XZ plane, finger along Y, top of the ring at +Z."""
    from .data import us_to_diameter
    r = us_to_diameter(us) / 2
    rings = []
    seg = segments
    closed = gap_deg <= 0
    a0 = gap_deg / 2 if not closed else 0.0
    span = tau - (2 * a0 if not closed else 0.0)
    count = seg if closed else seg + 1
    for j in range(count):
        th = a0 + span * j / seg
        m = (1 + cos(th)) / 2  # 1 at the top, 0 at the bottom
        w = width_bottom + (width_top - width_bottom) * m
        t = thick_bottom + (thick_top - thick_bottom) * m
        ring = []
        for u, v in profile_points(profile, w, t):
            rr = r + v
            ring.append(bm.verts.new((sin(th) * rr, u, cos(th) * rr)))
        rings.append(ring)
    n = len(rings[0])
    last = len(rings) if closed else len(rings) - 1
    for j in range(last):
        a, b = rings[j], rings[(j + 1) % len(rings)]
        for i in range(n):
            bm.faces.new((a[i], a[(i + 1) % n], b[(i + 1) % n], b[i]))
    if not closed:
        bm.faces.new(rings[0][::-1])
        bm.faces.new(rings[-1])
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
    for f in bm.faces:
        f.smooth = True
    if flat_top > 0:
        # signet: shave the crown of the band to a flat face for engraving or a seal
        plane = r + thick_top - flat_top
        bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], plane_co=(0, 0, plane),
                               plane_no=(0, 0, 1), clear_outer=True)
        edges = [e for e in bm.edges if e.is_boundary]
        if edges:
            res = bmesh.ops.holes_fill(bm, edges=edges, sides=0)
            for f in res["faces"]:
                f.smooth = False
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
    return r


# ---------------------------------------------------------------- helpers
def tube(bm, path, radius, sides=16, cap_start=True, cap_end=True, radii=None):
    """Sweep a circle along a polyline with parallel transport, so prongs and wires stay smooth."""
    path = [Vector(p) for p in path]
    radii = radii or [radius] * len(path)
    loops = []
    t0 = (path[1] - path[0]).normalized()
    ref = Vector((0, 0, 1)) if abs(t0.z) < 0.9 else Vector((1, 0, 0))
    nrm = t0.cross(ref).normalized()
    prev_t = t0
    for i, p in enumerate(path):
        if i == 0:
            t = t0
        elif i == len(path) - 1:
            t = (path[i] - path[i - 1]).normalized()
        else:
            t = ((path[i] - path[i - 1]).normalized() + (path[i + 1] - path[i]).normalized()).normalized()
        # parallel transport the frame
        axis = prev_t.cross(t)
        if axis.length > 1e-8:
            ang = prev_t.angle(t)
            nrm = Matrix.Rotation(ang, 3, axis.normalized()) @ nrm
        prev_t = t
        bn = t.cross(nrm).normalized()
        loop = []
        for s in range(sides):
            a = tau * s / sides
            loop.append(bm.verts.new(p + (nrm * cos(a) + bn * sin(a)) * radii[i]))
        loops.append(loop)
    for i in range(len(loops) - 1):
        a, b = loops[i], loops[i + 1]
        for s in range(sides):
            f = bm.faces.new((a[s], a[(s + 1) % sides], b[(s + 1) % sides], b[s]))
            f.smooth = True
    if cap_start:
        bm.faces.new(loops[0][::-1])
    if cap_end:
        bm.faces.new(loops[-1])
    return loops


def sphere(bm, center, radius, seg=16, rings=10):
    res = bmesh.ops.create_uvsphere(bm, u_segments=seg, v_segments=rings, radius=radius,
                                    matrix=Matrix.Translation(center))
    for v in res["verts"]:
        for f in v.link_faces:
            f.smooth = True


def resample_closed(pts, n):
    """Resample a closed outline to n points evenly by arc length."""
    pts = [Vector(p) for p in pts]
    seg = [(pts[(i + 1) % len(pts)] - pts[i]).length for i in range(len(pts))]
    total = sum(seg)
    out = []
    i, acc = 0, 0.0
    for k in range(n):
        target = total * k / n
        while acc + seg[i] < target:
            acc += seg[i]
            i = (i + 1) % len(pts)
        t = (target - acc) / seg[i] if seg[i] > 0 else 0
        out.append(pts[i].lerp(pts[(i + 1) % len(pts)], t))
    return out, total


def offset_outline(pts, off):
    """Offset a convex closed outline outwards by off (negative = inwards)."""
    n = len(pts)
    out = []
    for i in range(n):
        p0, p1, p2 = Vector(pts[i - 1]), Vector(pts[i]), Vector(pts[(i + 1) % n])
        t = (p2 - p0)
        if t.length < 1e-9:
            out.append(p1)
            continue
        t.normalize()
        nrm = Vector((t.y, -t.x))
        out.append(p1 + nrm * off)
    return out


def loft(bm, loops, closed_profile=True, cap=False):
    vs = [[bm.verts.new(p) for p in loop] for loop in loops]
    n = len(vs[0])
    rng = len(vs) if closed_profile else len(vs) - 1
    for j in range(rng):
        a, b = vs[j], vs[(j + 1) % len(vs)]
        for i in range(n):
            f = bm.faces.new((a[i], a[(i + 1) % n], b[(i + 1) % n], b[i]))
            f.smooth = True
    if cap:
        bm.faces.new(vs[0][::-1])
        bm.faces.new(vs[-1])
    return vs


# ---------------------------------------------------------------- settings
def gem_outline_mm(shape, ratio, width, n=96):
    pts = F.outline(shape if shape != "cabochon" else "oval", ratio, n)
    if len(pts) < 24:
        pts, _ = resample_closed(pts, 64)
    return [Vector((x * width / 2, y * width / 2)) for x, y in pts]


def prong_head(bm, shape, ratio, width, crown_h, pav_d, prongs=4, prong_d=0.9, tip=0.6, height=None,
               rails=2, start_index=None, style="ROUND"):
    """Claw head: prongs that grip the girdle and fold over the crown, joined by gallery rails."""
    pts = F.outline(shape if shape != "cabochon" else "oval", ratio)
    half = width / 2
    height = height if height is not None else pav_d + 0.8
    r = prong_d / 2
    azis = []
    if style == "DOUBLE":
        base = [tau * i / (prongs) for i in range(prongs)]
        sep = (prong_d * 1.25) / half
        for a in base:
            azis += [a - sep / 2, a + sep / 2]
    else:
        off = (tau / prongs / 2) if start_index is None else start_index
        if prongs == 4 and ratio == 1.0 and shape in ("princess", "asscher"):
            off = tau / 8
        azis = [off + tau * i / prongs for i in range(prongs)]
    bottom_r = 0.42
    for a in azis:
        rho = F.radius_at(pts, a) * half
        d = Vector((sin(a), cos(a), 0))
        seat = d * (rho + r * 0.35)
        path = [
            d * (rho * bottom_r) + Vector((0, 0, -height)),
            d * (rho * 0.75 + r * 0.2) + Vector((0, 0, -pav_d * 0.55)),
            seat + Vector((0, 0, -crown_h * 0.15)),
            seat + Vector((0, 0, crown_h * 0.35)),
            d * (rho - r * 0.15) + Vector((0, 0, crown_h * 0.55 + tip * 0.3)),
        ]
        radii = [r * 0.85, r * 0.95, r, r, r * 0.95]
        tube(bm, path, r, sides=18, radii=radii, cap_start=True, cap_end=False)
        sphere(bm, path[-1], radii[-1], 18, 12)
    # gallery rails follow the outline under the stone
    for k in range(rails):
        z = -pav_d * (0.45 + 0.4 * k / max(1, rails - 1)) if rails > 1 else -pav_d * 0.5
        scale = 0.8 - 0.32 * (k / max(1, rails - 1)) if rails > 1 else 0.78
        loop = [Vector((x * half * scale, y * half * scale, z)) for x, y in _even(pts, 72)]
        ring_tube(bm, loop, r * 0.7)
    return azis


def _even(pts, n):
    out, _ = resample_closed(pts, n)
    return [(p.x, p.y) for p in out]


def ring_tube(bm, loop, radius, sides=12):
    """Closed tube around a loop of 3D points (a wire rail)."""
    n = len(loop)
    loops = []
    for i in range(n):
        p = loop[i]
        t = (loop[(i + 1) % n] - loop[i - 1]).normalized()
        up = Vector((0, 0, 1))
        side = t.cross(up)
        if side.length < 1e-6:
            side = t.cross(Vector((1, 0, 0)))
        side.normalize()
        nn = side.cross(t).normalized()
        loops.append([bm.verts.new(p + (side * cos(tau * s / sides) + nn * sin(tau * s / sides)) * radius) for s in range(sides)])
    for i in range(n):
        a, b = loops[i], loops[(i + 1) % n]
        for s in range(sides):
            f = bm.faces.new((a[s], a[(s + 1) % sides], b[(s + 1) % sides], b[s]))
            f.smooth = True


def bezel(bm, shape, ratio, width, crown_h, pav_d, wall=0.6, lip=0.5, depth=None, seat=0.25, n=96):
    """Bezel cup: outer wall, a lip that rolls over the girdle, and a seat ledge inside."""
    out = gem_outline_mm(shape, ratio, width, n)
    out, _ = resample_closed(out, n)
    depth = depth if depth is not None else pav_d * 0.8
    top = crown_h * 0.35 + lip * 0.3
    def ring(off, z):
        return [Vector((p.x, p.y, z)) for p in offset_outline(out, off)]
    loops = [
        ring(wall, -depth),                 # outer bottom
        ring(wall, top - lip * 0.4),        # outer top
        ring(wall * 0.45, top),             # rounded top edge
        ring(-0.04, top - lip * 0.25),      # lip, burnished just over the girdle
        ring(-0.02, crown_h * 0.05),        # inside wall at the girdle
        ring(-seat, -0.05),                 # seat ledge the girdle sits on
        ring(-seat, -depth),                # inner bottom
    ]
    loft(bm, loops, closed_profile=True)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])


def cutter(bm, shape, ratio, width, crown_h, pav_d, clearance=0.05, up=1.5, hole=0.6, hole_depth=3.0, n=64):
    """Stone seat cutter for booleans: clearance above, pavilion cone, and a light hole below."""
    out = gem_outline_mm(shape, ratio, width, 96)
    out, _ = resample_closed(out, n)
    def ring(scale, off, z):
        return [Vector((p.x * scale, p.y * scale, z)) + Vector((0, 0, 0)) for p in offset_outline(out, off)]
    loops = [
        ring(1.0, clearance, crown_h + up),
        ring(1.0, clearance, 0.0),
        ring(1.0, clearance - 0.03, -0.06),
        ring(hole, 0.0, -pav_d * 0.85),
        ring(hole, 0.0, -pav_d - hole_depth),
    ]
    loft(bm, loops, closed_profile=False, cap=True)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])


def halo_frame(bm, loop2d, z, width, height):
    """A flat rail under a halo of stones."""
    inner = offset_outline(loop2d, -width / 2)
    outer = offset_outline(loop2d, width / 2)
    loops = [
        [Vector((p.x, p.y, z - height)) for p in inner],
        [Vector((p.x, p.y, z - height)) for p in outer],
        [Vector((p.x, p.y, z)) for p in outer],
        [Vector((p.x, p.y, z)) for p in inner],
    ]
    loft(bm, loops, closed_profile=True)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
