"""Parametric data stored on objects. Every edit rebuilds the mesh live."""
import bpy
import bmesh
from bpy.props import (BoolProperty, CollectionProperty, EnumProperty, FloatProperty, IntProperty,
                       PointerProperty, StringProperty)
from . import data, facet as F, geom

_busy = set()

SIDES = [("C", "Crown", "Above the girdle"), ("P", "Pavilion", "Below the girdle"), ("G", "Girdle", "Vertical")]
MODES = [("MEET", "Meet", "Cut until the facet passes through a meetpoint"),
         ("DEPTH", "Depth", "Cut to a fixed distance from the centre"),
         ("TABLE", "Table", "Horizontal table sized by the table %"),
         ("CULET", "Culet / base", "Flat bottom facet")]
REFS = [("GIRDLE", "Girdle centre", ""), ("GIRDLE_TOP", "Girdle top", ""), ("GIRDLE_BOT", "Girdle bottom", ""),
        ("TABLE", "Table height", ""), ("ABS", "Absolute", "")]
SHAPES = [(s, s.replace("_", " ").title(), "") for s in
          ("round", "oval", "pear", "marquise", "cushion", "princess", "emerald", "asscher", "baguette", "trillion",
           "hexagon", "cabochon")]
PROFILES = [("D", "D shape", "Flat inside, domed outside"), ("COMFORT", "Comfort fit", "Domed both sides"),
            ("COURT", "Court", "Full court, heavy dome"), ("FLAT", "Flat", "Square edges, slight chamfer"),
            ("FLAT_COURT", "Flat court", "Flat top, comfort inside"), ("KNIFE", "Knife edge", "Peaked ridge")]
KINDS = [("NONE", "None", ""), ("SHANK", "Shank", ""), ("GEM", "Gem", ""), ("PRONGS", "Prong head", ""),
         ("BEZEL", "Bezel", ""), ("CUTTER", "Cutter", ""), ("FRAME", "Frame", ""), ("BAIL", "Bail", ""),
         ("POST", "Earring post", ""), ("CHAIN", "Chain", "")]
FINISHES = [("POLISHED", "High polish", ""), ("SATIN", "Satin", ""), ("BRUSHED", "Brushed", ""),
            ("MATTE", "Sandblast matte", ""), ("HAMMERED", "Hammered", "")]


def rebuild(obj):
    if obj is None or obj.type != "MESH" or obj.name in _busy:
        return
    t = obj.telchar
    _busy.add(obj.name)
    try:
        bm = bmesh.new()
        if t.kind == "SHANK":
            ell = (t.oval_w / 2, t.oval_h / 2) if t.oval_w > 0 and t.oval_h > 0 else None
            geom.shank(bm, t.us, t.width_top, t.width_bottom, t.thick_top, t.thick_bottom, t.profile, t.segments, t.gap,
                       t.flat_top, t.shoulder, ell, t.gap_bottom)
        elif t.kind == "BAIL":
            geom.bail(bm, t.bail_h, t.bail_w, t.wire, t.bail_style)
        elif t.kind == "POST":
            geom.earring_post(bm, t.post_len, t.wire)
            if t.with_back:
                b2 = bmesh.new()
                geom.butterfly_back(b2, t.wire)
                bmesh.ops.translate(b2, vec=(0, 0, -t.post_len * 0.64 - 0.2), verts=b2.verts[:])
                tmp = bpy.data.meshes.new("tmp")
                b2.to_mesh(tmp)
                b2.free()
                bm.from_mesh(tmp)
                bpy.data.meshes.remove(tmp)
        elif t.kind == "GEM":
            d = design_of(obj)
            if t.shape != "cabochon" and not any(x.enabled for x in d.tiers):
                bm.free()
                return
            F.build_bmesh(d, bm)
            s = t.size / 2
            bmesh.ops.scale(bm, vec=(s, s, s), verts=bm.verts[:])
            zs = [v.co.z for v in bm.verts] or [0]
            t.crown_h = max(zs)
            t.pav_d = -min(zs)
            t.volume = bm.calc_volume()
            g = data.GEMS[int(t.gem)]
            t.carats = data.carats(t.volume, g[1])
            for f in bm.faces:
                f.smooth = t.shape == "cabochon"
        elif t.kind in ("PRONGS", "BEZEL", "CUTTER"):
            src = t.target
            if src is None or src.telchar.kind != "GEM":
                bm.free()
                return
            s = src.telchar
            if t.kind == "PRONGS":
                geom.prong_head(bm, s.shape, s.ratio, s.size, s.crown_h, s.pav_d, t.prongs, t.prong_d, t.tip,
                                t.head_h if t.head_h > 0 else None, t.rails, style=t.prong_style)
            elif t.kind == "BEZEL":
                geom.bezel(bm, s.shape, s.ratio, s.size, s.crown_h, s.pav_d, t.wall, t.lip,
                           t.head_h if t.head_h > 0 else None, t.seat)
            else:
                geom.cutter(bm, s.shape, s.ratio, s.size, s.crown_h, s.pav_d, t.clearance, t.up, t.hole, t.hole_depth)
        else:
            bm.free()
            return
        bm.to_mesh(obj.data)
        bm.free()
        obj.data.update()
        if t.kind == "GEM":
            for o in bpy.data.objects:
                if o.telchar.kind in ("PRONGS", "BEZEL", "CUTTER") and o.telchar.target == obj:
                    rebuild(o)
    finally:
        _busy.discard(obj.name)


def design_of(obj):
    t = obj.telchar
    d = F.Design(t.shape, t.ratio if t.shape not in ("round",) else 1.0, t.girdle / 100, t.table / 100, t.gear,
                 t.girdle_facets)
    d.tiers = [F.Tier(x.name, x.side, x.angle, x.indices, x.mode, x.depth, x.meet_r, x.meet_z, x.meet_ref,
                      x.meet_off, x.enabled) for x in t.tiers]
    return d


def load_design(obj, d):
    t = obj.telchar
    _busy.add(obj.name)
    try:
        t.shape = d.shape
        t.ratio = d.ratio
        t.girdle = d.girdle * 100
        t.table = d.table * 100
        t.gear = d.gear
        t.girdle_facets = d.girdle_facets
        t.tiers.clear()
        for x in d.tiers:
            it = t.tiers.add()
            it.name, it.side, it.angle, it.indices, it.mode = x.name, x.side, x.angle, x.indices, x.mode
            it.depth, it.meet_r, it.meet_z = x.depth, x.meet_r, x.meet_z if x.meet_z is not None else 0.0
            it.meet_ref, it.meet_off, it.enabled = x.meet_ref, x.meet_off, x.enabled
    finally:
        _busy.discard(obj.name)
    rebuild(obj)


def _up(self, context):
    rebuild(self.id_data)


def _gem_mat(self, context):
    from . import studio
    obj = self.id_data
    studio.assign_gem(obj, int(self.gem))
    rebuild(obj)


def _metal_mat(self, context):
    from . import studio
    obj = self.id_data
    if self.kind not in ("GEM", "CUTTER", "NONE"):
        studio.assign_metal(obj, int(self.metal), self.finish)


class TelcharTier(bpy.types.PropertyGroup):
    name: StringProperty(default="Tier", update=_up)
    enabled: BoolProperty(default=True, update=_up)
    side: EnumProperty(items=SIDES, default="P", update=_up)
    angle: FloatProperty(name="Angle", min=0, max=90, default=41.0, precision=2, step=5, update=_up,
                         description="Angle from the girdle plane, as set on the faceting machine's quadrant")
    indices: StringProperty(name="Index", default="0/12", update=_up,
                            description="Index wheel positions: '3/6' = every 6 from 3, '0-12-24' = list, 'sym8' = 8 even")
    mode: EnumProperty(items=MODES, default="MEET", update=_up)
    depth: FloatProperty(name="Depth", default=1.0, precision=4, step=0.1, update=_up,
                         description="Distance from the centre, girdle half-width = 1")
    meet_r: FloatProperty(name="Meet radius", default=1.0, precision=3, step=0.5, update=_up,
                          description="Meetpoint radius as a fraction of the girdle outline; -1 = table corner")
    meet_z: FloatProperty(name="Meet height", default=0.0, precision=3, step=0.5, update=_up)
    meet_ref: EnumProperty(items=REFS, default="GIRDLE", update=_up)
    meet_off: FloatProperty(name="Meet index offset", default=0.0, step=50, update=_up,
                            description="Meetpoint sits this many index steps away from the facet's own index")


class TelcharObject(bpy.types.PropertyGroup):
    kind: EnumProperty(items=KINDS, default="NONE")
    metal: EnumProperty(name="Metal", items=data.metal_items(), default="4", update=_metal_mat)
    finish: EnumProperty(name="Finish", items=FINISHES, default="POLISHED", update=_metal_mat)
    # shank
    us: FloatProperty(name="US size", min=0, max=16, default=7.0, step=25, precision=2, update=_up)
    width_top: FloatProperty(name="Width top", min=0.5, max=30, default=2.6, unit="LENGTH", update=_up)
    width_bottom: FloatProperty(name="Width bottom", min=0.5, max=30, default=2.0, unit="LENGTH", update=_up)
    thick_top: FloatProperty(name="Thickness top", min=0.4, max=10, default=1.8, unit="LENGTH", update=_up)
    thick_bottom: FloatProperty(name="Thickness bottom", min=0.4, max=10, default=1.5, unit="LENGTH", update=_up)
    profile: EnumProperty(name="Profile", items=PROFILES, default="COMFORT", update=_up)
    segments: IntProperty(name="Segments", min=24, max=512, default=160, update=_up)
    gap: FloatProperty(name="Open gap", min=0, max=180, default=0, subtype="NONE",
                       description="Open the band (degrees) for a bypass or an adjustable ring", update=_up)
    flat_top: FloatProperty(name="Signet flat", min=0, max=10, default=0, unit="LENGTH", update=_up,
                            description="Shave this much off the top of the band to make a flat signet face")
    shoulder: FloatProperty(name="Cathedral lift", min=0, max=8, default=0, unit="LENGTH", update=_up,
                            description="Raise the shoulders into cathedral arches that rise to the head")
    oval_w: FloatProperty(name="Inside width", min=0, max=120, default=0, unit="LENGTH", update=_up,
                          description="Bangles and cuffs: inside width of the oval (0 = round, sized by US size)")
    oval_h: FloatProperty(name="Inside height", min=0, max=120, default=0, unit="LENGTH", update=_up)
    gap_bottom: BoolProperty(name="Gap at bottom", default=False, update=_up,
                             description="Open the band underneath (cuffs) instead of on top (bypass rings)")
    # findings
    bail_h: FloatProperty(name="Inside height", min=1, max=30, default=5.0, unit="LENGTH", update=_up)
    bail_w: FloatProperty(name="Inside width", min=0.5, max=20, default=3.0, unit="LENGTH", update=_up)
    wire: FloatProperty(name="Wire Ø", min=0.3, max=5, default=0.9, unit="LENGTH", update=_up)
    bail_style: EnumProperty(name="Style", items=[("LOOP", "Loop", "Teardrop loop"), ("TUBE", "Tube", "Tube bail")],
                             update=_up)
    post_len: FloatProperty(name="Post length", min=5, max=20, default=10.5, unit="LENGTH", update=_up)
    with_back: BoolProperty(name="Butterfly back", default=True, update=_up)
    # gem
    gem: EnumProperty(name="Stone", items=data.gem_items(), default="0", update=_gem_mat)
    shape: EnumProperty(name="Shape", items=SHAPES, default="round", update=_up)
    size: FloatProperty(name="Width", min=0.5, max=40, default=6.5, precision=2, unit="LENGTH", update=_up,
                        description="Girdle width in millimetres")
    ratio: FloatProperty(name="L/W ratio", min=1.0, max=4.0, default=1.0, precision=2, update=_up)
    girdle: FloatProperty(name="Girdle %", min=0, max=12, default=3.0, precision=1, update=_up)
    table: FloatProperty(name="Table %", min=0, max=90, default=57.0, precision=1, update=_up)
    gear: IntProperty(name="Index gear", min=8, max=360, default=96, update=_up)
    girdle_facets: IntProperty(name="Girdle facets", min=0, max=256, default=64, update=_up)
    tiers: CollectionProperty(type=TelcharTier)
    tier_index: IntProperty()
    crown_h: FloatProperty()
    pav_d: FloatProperty()
    volume: FloatProperty()
    carats: FloatProperty()
    lr_brightness: FloatProperty(default=-1)
    lr_fire: FloatProperty(default=-1)
    lr_leak: FloatProperty(default=-1)
    lr_contrast: FloatProperty(default=-1)
    # heads / settings
    target: PointerProperty(type=bpy.types.Object, update=_up)
    prongs: IntProperty(name="Prongs", min=2, max=12, default=4, update=_up)
    prong_style: EnumProperty(name="Style", items=[("ROUND", "Single claw", ""), ("DOUBLE", "Double claw", "")],
                              update=_up)
    prong_d: FloatProperty(name="Prong Ø", min=0.3, max=3, default=0.9, unit="LENGTH", update=_up)
    tip: FloatProperty(name="Tip", min=0, max=3, default=0.6, unit="LENGTH", update=_up)
    head_h: FloatProperty(name="Head depth", min=0, max=20, default=0, unit="LENGTH", update=_up,
                          description="0 = automatic from the stone's pavilion")
    rails: IntProperty(name="Gallery rails", min=0, max=4, default=2, update=_up)
    wall: FloatProperty(name="Wall", min=0.2, max=3, default=0.6, unit="LENGTH", update=_up)
    lip: FloatProperty(name="Lip", min=0.1, max=2, default=0.5, unit="LENGTH", update=_up)
    seat: FloatProperty(name="Seat ledge", min=0.05, max=1.5, default=0.25, unit="LENGTH", update=_up)
    clearance: FloatProperty(name="Clearance", min=0, max=1, default=0.05, unit="LENGTH", update=_up)
    up: FloatProperty(name="Height above", min=0, max=10, default=1.5, unit="LENGTH", update=_up)
    hole: FloatProperty(name="Hole ratio", min=0, max=1, default=0.6, update=_up)
    hole_depth: FloatProperty(name="Hole depth", min=0, max=20, default=3.0, unit="LENGTH", update=_up)


class TelcharScene(bpy.types.PropertyGroup):
    calc_us: FloatProperty(name="US size", min=0, max=16, default=7.0, step=25)
    preset: EnumProperty(name="Cut", items=[(k, n, d) for k, n, d in F.PRESETS], default="round_brilliant")
    new_gem: EnumProperty(name="Stone", items=data.gem_items(), default="0")
    new_size: FloatProperty(name="Width", min=0.5, max=40, default=6.5, unit="LENGTH")
    lr_res: IntProperty(name="Rays per side", min=16, max=512, default=128)
    lr_tilt: FloatProperty(name="Tilt", min=0, max=45, default=0)
    shrink: FloatProperty(name="Casting shrinkage %", min=0, max=5, default=1.5, step=5)
    weight_metal: EnumProperty(name="Metal", items=data.metal_items(), default="4")
    studio: EnumProperty(name="Lighting", items=[
        ("FORGE", "Forge dark", "Moody dark studio with mithril and ember accents"),
        ("CATALOGUE", "Catalogue white", "Bright seamless white with soft shadow"),
        ("SOFTBOX", "Softbox", "Neutral grey light tent with strip lights, best for metal")], default="SOFTBOX")
    quality: EnumProperty(name="Quality", items=[("DRAFT", "Draft", "Fast check"), ("PREVIEW", "Preview", ""),
                                                ("FINAL", "Final", "Print quality")], default="PREVIEW")


CLASSES = (TelcharTier, TelcharObject, TelcharScene)


def register():
    for c in CLASSES:
        bpy.utils.register_class(c)
    bpy.types.Object.telchar = PointerProperty(type=TelcharObject)
    bpy.types.Scene.telchar = PointerProperty(type=TelcharScene)


def unregister():
    del bpy.types.Scene.telchar
    del bpy.types.Object.telchar
    for c in reversed(CLASSES):
        bpy.utils.unregister_class(c)
