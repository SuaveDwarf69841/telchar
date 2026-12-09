"""Light return ray tracer for gem designs, in the spirit of GemRay.

Rays leave the viewer's eye, refract into the crown, bounce inside the stone
(total internal reflection plus Fresnel), and are scored by where they leave.
A ray that exits upwards sees the lit room and counts as brightness, unless
it lands inside the viewer's own head shadow, which gives contrast. Rays that
escape through the pavilion are leakage. Three wavelengths give fire.
"""
from math import cos, radians, sin, sqrt
from mathutils import Vector, Matrix
from mathutils.bvhtree import BVHTree


def fresnel(cos_i, n1, n2):
    """Unpolarised Fresnel reflectance. Returns (R, cos_t) or (1, None) for TIR."""
    eta = n1 / n2
    sin_t2 = eta * eta * max(0.0, 1.0 - cos_i * cos_i)
    if sin_t2 >= 1.0:
        return 1.0, None
    cos_t = sqrt(1.0 - sin_t2)
    rs = (n1 * cos_i - n2 * cos_t) / (n1 * cos_i + n2 * cos_t)
    rp = (n1 * cos_t - n2 * cos_i) / (n1 * cos_t + n2 * cos_i)
    return 0.5 * (rs * rs + rp * rp), cos_t


def refract(d, n, eta, cos_i, cos_t):
    # d incident (unit), n normal facing against d, cos_i = -d·n
    return (d * eta + n * (eta * cos_i - cos_t)).normalized()


def reflect(d, n):
    return (d - n * (2 * d.dot(n))).normalized()


def trace(bvh, origin, direction, ior, head_deg=15.0, max_bounces=24):
    """Trace one eye ray. Returns (brightness, leak, head, hit)."""
    hit = bvh.ray_cast(origin, direction)
    if hit[0] is None:
        return 0.0, 0.0, 0.0, False
    p, nrm = hit[0], hit[1]
    d = direction
    cos_i = -d.dot(nrm)
    if cos_i <= 0:
        nrm = -nrm
        cos_i = -cos_i
    R, cos_t = fresnel(cos_i, 1.0, ior)
    w = 1.0 - R
    d = refract(d, nrm, 1.0 / ior, cos_i, cos_t)
    bright = leak = head = 0.0
    eps = 1e-5
    head_cos = cos(radians(head_deg))
    for _ in range(max_bounces):
        h = bvh.ray_cast(p + d * eps, d)
        if h[0] is None:
            break
        p, n_out = h[0], h[1]
        c = d.dot(n_out)
        if c <= 0:
            n_out = -n_out
            c = -c
        R, cos_t = fresnel(c, ior, 1.0)
        if cos_t is not None:
            out = refract(d, -n_out, ior, c, cos_t)
            t = w * (1 - R)
            if out.z > 0:
                if out.z > head_cos:
                    head += t
                else:
                    bright += t * (0.35 + 0.65 * out.z)
            else:
                leak += t
            w *= R
            if w < 0.01:
                break
        d = reflect(d, n_out)
    return bright, leak, head, True


def light_return(verts, polys, ior, dispersion=0.0, res=96, tilt_deg=0.0, head_deg=15.0):
    """verts/polys of a gem in local space (table up). Returns stats and RGBA pixels."""
    bvh = BVHTree.FromPolygons(verts, polys, all_triangles=False, epsilon=0.0)
    xs = [v[0] for v in verts]
    ys = [v[1] for v in verts]
    zs = [v[2] for v in verts]
    cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    half = max(max(xs) - min(xs), max(ys) - min(ys)) / 2 * 1.06
    top = max(zs) + half * 4
    rot = Matrix.Rotation(radians(tilt_deg), 3, "X")
    down = (rot @ Vector((0, 0, -1))).normalized()
    iors = (ior - dispersion / 2, ior, ior + dispersion / 2) if dispersion > 0 else (ior, ior, ior)
    px = []
    n_hit = 0
    tot_b = tot_l = tot_h = fire = 0.0
    for j in range(res):
        for i in range(res):
            x = cx + (i + 0.5) / res * 2 * half - half
            y = cy + (j + 0.5) / res * 2 * half - half
            o = rot @ Vector((x - cx, y - cy, top)) + Vector((cx, cy, 0))
            chans = []
            hit_any = False
            lk = hd = 0.0
            for k, n in enumerate(iors):
                if k > 0 and dispersion <= 0:
                    chans.append(chans[0])
                    continue
                b, l, h, hit = trace(bvh, o, down, n, head_deg)
                hit_any = hit_any or hit
                chans.append(b)
                if k == 1 or dispersion <= 0:
                    lk, hd = l, h
            if not hit_any:
                px.append((0.027, 0.035, 0.05, 1.0))
                continue
            n_hit += 1
            r, g, bl = chans
            tot_b += g
            tot_l += lk
            tot_h += hd
            # fire is colour split in light that actually comes back, not colour from a window leaking
            if g > 0.3:
                fire += min(0.3, max(chans) - min(chans))
            px.append((min(1, r), min(1, g), min(1, bl), 1.0))
    n = max(1, n_hit)
    return {
        "brightness": tot_b / n, "leakage": tot_l / n, "contrast": tot_h / n,
        "fire": fire / n, "pixels": px, "res": res, "hits": n_hit,
    }
