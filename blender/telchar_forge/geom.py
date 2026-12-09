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
          flat_top=0.0, shoulder=0.0, ellipse=None, gap_bottom=False):
    """A ring band lying in the XZ plane, finger along Y, top of the ring at +Z.

    ellipse=(half_width, half_height) makes an oval band (bangles, cuffs); shoulder lifts the
    outside near the top into cathedral shoulders that rise to meet a head.
    """
    from .data import us_to_diameter
    r = us_to_diameter(us) / 2
    ea, eb = ellipse if ellipse else (r, r)
    rings = []
    seg = segments
    closed = gap_deg <= 0
    a0 = gap_deg / 2 if not closed else 0.0
    span = tau - (2 * a0 if not closed else 0.0)
    count = seg if closed else seg + 1
    for j in range(count):
        th = a0 + span * j / seg + (pi if gap_bottom else 0.0)
        m = (1 + cos(th)) / 2  # 1 at the top, 0 at the bottom
        w = width_bottom + (width_top - width_bottom) * m
        t = thick_bottom + (thick_top - thick_bottom) * m
        if shoulder > 0:
            # cathedral: a smooth rise peaking either side of the head, flat on the very top
            from math import exp
            d = min(th % tau, tau - th % tau)  # angle from the top
            t += shoulder * exp(-((d - 0.38) / 0.22) ** 2)
        px, pz = sin(th) * ea, cos(th) * eb
        nx, nz = sin(th) * eb, cos(th) * ea
        nl = sqrt(nx * nx + nz * nz) or 1.0
        nx, nz = nx / nl, nz / nl
        ring = []
        for u, v in profile_points(profile, w, t):
            ring.append(bm.verts.new((px + nx * v, u, pz + nz * v)))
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


# ---------------------------------------------------------------- findings
def oval_link(bm, length, width, wire, sides=12, seg=40):
    """One chain link: an oval (stadium) of round wire in the XZ plane, long axis along X."""
    a = max(0.0, (length - width) / 2)
    r = (width - wire) / 2
    loop = []
    for i in range(seg):
        t = tau * i / seg
        x = (a if cos(t) >= 0 else -a) + r * cos(t)
        loop.append(Vector((x, 0, r * sin(t))))
    ring_tube(bm, loop, wire / 2, sides)


def bail(bm, inner_h, inner_w, wire, style="LOOP"):
    """Pendant bail standing on +Z, the chain runs along X through it."""
    if style == "TUBE":
        # a short tube: chain threads straight through
        r_in = inner_w / 2
        loops = []
        for k, (rr, y) in enumerate(((r_in, -inner_h / 2), (r_in + wire, -inner_h / 2), (r_in + wire, inner_h / 2),
                                     (r_in, inner_h / 2))):
            loops.append([Vector((y, sin(tau * i / 48) * rr, cos(tau * i / 48) * rr + r_in + wire)) for i in range(48)])
        loft(bm, loops, closed_profile=True)
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
        return
    # teardrop loop in the YZ plane, rising from a small solder pad
    pts = []
    n = 56
    for i in range(n):
        t = tau * i / n
        y = sin(t) * (inner_w / 2 + wire / 2)
        z = (1 - cos(t)) / 2 * (inner_h + wire)
        y *= 0.55 + 0.45 * (1 - cos(t)) / 2 + 0.25 * sin(t / 2) ** 2
        pts.append(Vector((0, y, z)))
    ring_tube(bm, pts, wire / 2, 12)
    sphere(bm, Vector((0, 0, 0)), wire * 0.75, 16, 10)


def earring_post(bm, length=10.5, dia=0.8, pad=2.4, notch=True):
    """A stud post going down -Z from a round solder pad, with the groove that holds the back."""
    import bmesh as _b
    _b.ops.create_cone(bm, cap_ends=True, segments=24, radius1=pad / 2, radius2=pad / 2, depth=0.35,
                       matrix=Matrix.Translation((0, 0, -0.175)))
    path = [Vector((0, 0, -0.3)), Vector((0, 0, -length * 0.6)), Vector((0, 0, -length * 0.62)),
            Vector((0, 0, -length * 0.66)), Vector((0, 0, -length))]
    radii = [dia / 2, dia / 2, dia / 2 * (0.75 if notch else 1), dia / 2, dia / 2]
    tube(bm, path, dia / 2, sides=16, radii=radii)
    sphere(bm, path[-1], dia / 2, 16, 8)


def butterfly_back(bm, dia=0.8, size=5.0):
    """Friction back: a plate with two curled wings and a centre hole for the post."""
    plate = []
    for i in range(40):
        t = tau * i / 40
        plate.append(Vector((cos(t) * size / 2, sin(t) * size / 2 * 0.62, 0)))
    loops = [[p for p in plate], [p + Vector((0, 0, 0.35)) for p in plate]]
    loft(bm, loops, closed_profile=False, cap=True)
    for side in (-1, 1):
        curl = [Vector((side * size * 0.12 + side * 0.9 * sin(tau * k / 20 * 0.85), 0,
                        0.35 + 0.9 * (1 - cos(tau * k / 20 * 0.85)))) for k in range(21)]
        tube(bm, [Vector((c.x, -size * 0.28, c.z)) for c in curl], 0.18, sides=8)
        tube(bm, [Vector((c.x, size * 0.28, c.z)) for c in curl], 0.18, sides=8)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
