"""Bench checks a caster or setter would make before a piece goes to production."""
import bmesh
from mathutils import Vector
from mathutils.bvhtree import BVHTree
from mathutils.kdtree import KDTree

# minimum wall a casting house will usually accept, mm
MIN_WALL = {"Sterling silver": 0.8, "Fine silver": 0.9, "Platinum 950": 0.6, "Titanium": 1.0}
DEFAULT_WALL = 0.7


def wall_thickness(obj, depsgraph, limit):
    """Thickness at every vertex by casting inwards; paints a 'Telchar thickness' colour attribute.

    Returns (min thickness, number of thin vertices, total vertices).
    """
    ev = obj.evaluated_get(depsgraph)
    me = ev.to_mesh()
    bm = bmesh.new()
    bm.from_mesh(me)
    ev.to_mesh_clear()
    bm.normal_update()
    bvh = BVHTree.FromBMesh(bm)
    thick = []
    for v in bm.verts:
        n = v.normal
        if n.length < 0.5:
            thick.append(99.0)
            continue
        hit = bvh.ray_cast(v.co - n * 1e-3, -n)
        thick.append((hit[3] + 1e-3) if hit[0] is not None else 99.0)
    bm.free()
    # paint on the original mesh when vertex counts match (no generative modifiers)
    me = obj.data
    if len(me.vertices) == len(thick):
        attr = me.color_attributes.get("Telchar thickness") or me.color_attributes.new(
            "Telchar thickness", "FLOAT_COLOR", "POINT")
        for i, t in enumerate(thick):
            if t < limit:
                c = (1.0, 0.18, 0.1, 1)
            elif t < limit * 1.5:
                c = (1.0, 0.6, 0.24, 1)
            else:
                c = (0.37, 0.89, 0.84, 1)
            attr.data[i].color = c
        me.color_attributes.active_color = attr
    thin = sum(1 for t in thick if t < limit)
    return (min(thick) if thick else 0.0), thin, len(thick)


def _world_bvh(obj, cache):
    b = cache.get(obj.name)
    if b is None:
        mw = obj.matrix_world
        verts = [mw @ v.co for v in obj.data.vertices]
        polys = [tuple(p.vertices) for p in obj.data.polygons]
        b = cache[obj.name] = (BVHTree.FromPolygons(verts, polys), verts)
    return b


def stone_clashes(gems, min_gap):
    """Pairs of stones closer than min_gap, measured on the real faceted surfaces.

    A KD-tree finds neighbours cheaply, then each close pair is measured exactly, so a centre stone
    sitting over a row of melee is not flagged unless its pavilion really comes near them.
    """
    if len(gems) < 2:
        return []
    kd = KDTree(len(gems))
    rad = []
    for i, g in enumerate(gems):
        kd.insert(g.matrix_world.translation, i)
        s = g.matrix_world.to_scale()
        rad.append(g.telchar.size * max(1.0, g.telchar.ratio) / 2 * max(s))
    kd.balance()
    rmax = max(rad)
    cache = {}
    out = []
    for i, g in enumerate(gems):
        p = g.matrix_world.translation
        for co, j, d in kd.find_range(p, rad[i] + rmax + min_gap):
            if j <= i:
                continue
            if d - rad[i] - rad[j] >= min_gap:
                continue
            ba, va = _world_bvh(g, cache)
            bb, vb = _world_bvh(gems[j], cache)
            if ba.overlap(bb):
                gap = -0.0
            else:
                gap = min(min((bb.find_nearest(v)[3] for v in va), default=99),
                          min((ba.find_nearest(v)[3] for v in vb), default=99))
            if gap < min_gap:
                out.append((g, gems[j], gap))
    return out
