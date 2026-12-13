import json
import os
from math import cos, pi, sin, tau, floor
import bpy
import bmesh
from bpy.props import BoolProperty, EnumProperty, FloatProperty, IntProperty, StringProperty
from bpy_extras.io_utils import ExportHelper, ImportHelper
from mathutils import Matrix, Vector
from . import checks, data, diagram, facet as F, optics, props, studio, stl, theme


def _col(context, name=None):
    if name:
        c = bpy.data.collections.get(name)
        if c is None:
            c = bpy.data.collections.new(name)
            context.scene.collection.children.link(c)
        return c
    return context.collection or context.scene.collection


def _new_obj(context, name, kind, col=None):
    me = bpy.data.meshes.new(name)
    obj = bpy.data.objects.new(name, me)
    (col or _col(context)).objects.link(obj)
    obj.telchar.kind = kind
    return obj


def _select_only(context, obj):
    for o in context.selected_objects:
        o.select_set(False)
    obj.select_set(True)
    context.view_layer.objects.active = obj


def metal_objects(scene):
    out = []
    for o in scene.objects:
        if o.type != "MESH" or o.get("telchar_rig") or not o.visible_get():
            continue
        k = o.telchar.kind
        if k in ("GEM", "CUTTER"):
            continue
        if k != "NONE" or any(m and m.get("telchar_metal") is not None for m in o.data.materials):
            out.append(o)
    return out


def gem_objects(scene):
    return [o for o in scene.objects if o.type == "MESH" and o.telchar.kind == "GEM" and o.visible_get()]


def eval_volume(obj, depsgraph):
    ev = obj.evaluated_get(depsgraph)
    me = ev.to_mesh()
    bm = bmesh.new()
    bm.from_mesh(me)
    ev.to_mesh_clear()
    s = obj.matrix_world.to_scale()
    vol = abs(bm.calc_volume(signed=False)) * abs(s.x * s.y * s.z)
    bm.free()
    return vol


def cutter_boolean(target, cutters_col):
    mod = target.modifiers.get("Telchar seats")
    if mod is None:
        mod = target.modifiers.new("Telchar seats", "BOOLEAN")
    mod.operation = "DIFFERENCE"
    mod.operand_type = "COLLECTION"
    mod.collection = cutters_col
    for solver in ("MANIFOLD", "EXACT"):
        try:
            mod.solver = solver
            break
        except Exception:
            continue
    cutters_col.hide_render = True
    return mod


def make_gem(context, preset, gem_index, size, col=None, name=None, mesh_from=None):
    obj = _new_obj(context, name or f"{data.GEMS[gem_index][0]} {size:g} mm", "GEM", col)
    if mesh_from is not None:
        # a linked duplicate: shares the mesh, carries the same parameters and tiers
        props._busy.add(obj.name)
        try:
            obj.data = mesh_from.data
            src, dst = mesh_from.telchar, obj.telchar
            for k in ("gem", "shape", "size", "ratio", "girdle", "table", "gear", "girdle_facets", "crown_h",
                      "pav_d", "volume", "carats"):
                setattr(dst, k, getattr(src, k))
            for x in src.tiers:
                y = dst.tiers.add()
                for k in ("name", "enabled", "side", "angle", "indices", "mode", "depth", "meet_r", "meet_z",
                          "meet_ref", "meet_off"):
                    setattr(y, k, getattr(x, k))
        finally:
            props._busy.discard(obj.name)
        return obj
    props._busy.add(obj.name)
    obj.telchar.gem = str(gem_index)
    obj.telchar.size = size
    props._busy.discard(obj.name)
    studio.assign_gem(obj, gem_index)
    props.load_design(obj, F.preset(preset))
    return obj


def make_cutter(context, gem, col):
    c = _new_obj(context, f"Cutter · {gem.name}", "CUTTER", col)
    c.telchar.target = gem
    props.rebuild(c)
    c.matrix_world = gem.matrix_world.copy()
    c.parent = gem
    c.matrix_parent_inverse = gem.matrix_world.inverted()
    c.display_type = "WIRE"
    c.hide_render = True
    studio._assign(c, studio.cutter_material())
    return c


# ---------------------------------------------------------------- setup
class TELCHAR_OT_setup_scene(bpy.types.Operator):
    bl_idname = "telchar.setup_scene"
    bl_label = "Set up jewellery workspace"
    bl_description = "Millimetre units, fine grid, close clipping, Telchar skin and studio render settings"
    bl_options = {"REGISTER", "UNDO"}

    skin: BoolProperty(name="Apply the Telchar skin", default=True)

    def execute(self, context):
        setup_scene(context.scene)
        if self.skin:
            theme.apply()
            theme.apply_preferences()
        setup_views(context.screen)
        self.report({"INFO"}, "Telchar Forge ready: 1 unit = 1 mm")
        return {"FINISHED"}


def setup_scene(scene):
    u = scene.unit_settings
    u.system = "METRIC"
    u.scale_length = 0.001
    u.length_unit = "MILLIMETERS"
    try:
        u.mass_unit = "GRAMS"
    except Exception:
        pass
    scene.tool_settings.use_snap = False
    try:
        scene.tool_settings.snap_elements = {"INCREMENT"}
    except Exception:
        pass
    studio.render_settings(scene, "PREVIEW")
    scene.render.fps = 30


def setup_views(screen):
    if screen is None:
        return
    for area in screen.areas:
        if area.type == "VIEW_3D":
            sp = area.spaces.active
            sp.clip_start = 0.05
            sp.clip_end = 20000
            sp.lens = 70
            sp.overlay.grid_scale = 1.0
            sp.overlay.grid_subdivisions = 10
            sp.show_region_ui = True
            try:
                sp.shading.type = "SOLID"
                sp.shading.light = "MATCAP"
                sp.shading.studio_light = "metal_carpaint.exr"
            except Exception:
                pass
            sp.shading.show_specular_highlight = True
            sp.shading.show_cavity = True


class TELCHAR_OT_apply_theme(bpy.types.Operator):
    bl_idname = "telchar.apply_theme"
    bl_label = "Apply Telchar skin"
    bl_description = "Recolour Blender's interface in the Telchar forge palette"

    def execute(self, context):
        theme.apply()
        theme.apply_preferences()
        return {"FINISHED"}


# ---------------------------------------------------------------- ring
class TELCHAR_OT_add_shank(bpy.types.Operator):
    bl_idname = "telchar.add_shank"
    bl_label = "Ring shank"
    bl_description = "Parametric band sized to the finger, with tapered width and thickness"
    bl_options = {"REGISTER", "UNDO"}

    us: FloatProperty(name="US size", default=7.0, min=0, max=16, step=25)
    profile: EnumProperty(name="Profile", items=props.PROFILES, default="COMFORT")

    def invoke(self, context, event):
        self.us = context.scene.telchar.calc_us
        return self.execute(context)

    def execute(self, context):
        obj = _new_obj(context, f"Shank US {self.us:g}", "SHANK")
        props._busy.add(obj.name)
        obj.telchar.us = self.us
        obj.telchar.profile = self.profile
        props._busy.discard(obj.name)
        props.rebuild(obj)
        studio.assign_metal(obj, int(obj.telchar.metal), obj.telchar.finish)
        _select_only(context, obj)
        return {"FINISHED"}


# ---------------------------------------------------------------- gems
class TELCHAR_OT_add_gem(bpy.types.Operator):
    bl_idname = "telchar.add_gem"
    bl_label = "Add gem"
    bl_description = "A faceted stone built from a real cutting design. Sits on the active shank if there is one"
    bl_options = {"REGISTER", "UNDO"}

    head: EnumProperty(name="Setting", items=[("NONE", "Loose stone", ""), ("PRONGS", "Prong head", ""),
                                              ("BEZEL", "Bezel", "")], default="PRONGS")

    def execute(self, context):
        st = context.scene.telchar
        shank = context.active_object if context.active_object and context.active_object.telchar.kind == "SHANK" else None
        gem = make_gem(context, st.preset, int(st.new_gem), st.new_size)
        if shank:
            t = shank.telchar
            top = data.us_to_diameter(t.us) / 2 + t.thick_top
            z = top + gem.telchar.pav_d + 0.4
            gem.matrix_world = shank.matrix_world @ Matrix.Translation((0, 0, z))
        else:
            gem.location = context.scene.cursor.location
        if self.head != "NONE" and gem.telchar.shape != "cabochon" or self.head == "BEZEL":
            h = _new_obj(context, f"{self.head.title()} · {gem.name}", self.head)
            if self.head == "PRONGS" and gem.telchar.shape in ("pear", "marquise", "trillion"):
                h.telchar.prongs = {"pear": 5, "marquise": 4, "trillion": 3}[gem.telchar.shape]
            if self.head == "PRONGS" and gem.telchar.size >= 7.5:
                h.telchar.prongs = 6
            h.telchar.target = gem
            h.matrix_world = gem.matrix_world.copy()
            h.parent = gem
            h.matrix_parent_inverse = gem.matrix_world.inverted()
            studio.assign_metal(h, int(shank.telchar.metal) if shank else 4, "POLISHED")
            if shank:
                h.telchar.metal = shank.telchar.metal
        _select_only(context, gem)
        return {"FINISHED"}


class TELCHAR_OT_load_preset(bpy.types.Operator):
    bl_idname = "telchar.load_preset"
    bl_label = "Load cut"
    bl_description = "Replace the active stone's facet design with a preset"
    bl_options = {"REGISTER", "UNDO"}

    preset: EnumProperty(items=[(k, n, d) for k, n, d in F.PRESETS])

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.telchar.kind == "GEM"

    def execute(self, context):
        props.load_design(context.active_object, F.preset(self.preset))
        return {"FINISHED"}


class TELCHAR_OT_tier_edit(bpy.types.Operator):
    bl_idname = "telchar.tier_edit"
    bl_label = "Edit tiers"
    bl_options = {"REGISTER", "UNDO"}
    action: EnumProperty(items=[("ADD", "Add", ""), ("REMOVE", "Remove", ""), ("UP", "Up", ""), ("DOWN", "Down", ""),
                                ("DUP", "Duplicate", "")])

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.telchar.kind == "GEM"

    def execute(self, context):
        obj = context.active_object
        t = obj.telchar
        i = t.tier_index
        props._busy.add(obj.name)
        try:
            if self.action == "ADD":
                x = t.tiers.add()
                x.name, x.side, x.angle, x.indices = f"Tier {len(t.tiers)}", "P", 42.0, "0/12"
                t.tier_index = len(t.tiers) - 1
            elif self.action == "DUP" and 0 <= i < len(t.tiers):
                src = t.tiers[i]
                x = t.tiers.add()
                for k in ("side", "angle", "indices", "mode", "depth", "meet_r", "meet_z", "meet_ref", "meet_off"):
                    setattr(x, k, getattr(src, k))
                x.name = src.name + " copy"
                t.tiers.move(len(t.tiers) - 1, i + 1)
                t.tier_index = i + 1
            elif self.action == "REMOVE" and 0 <= i < len(t.tiers):
                t.tiers.remove(i)
                t.tier_index = max(0, i - 1)
            elif self.action == "UP" and i > 0:
                t.tiers.move(i, i - 1)
                t.tier_index = i - 1
            elif self.action == "DOWN" and i < len(t.tiers) - 1:
                t.tiers.move(i, i + 1)
                t.tier_index = i + 1
        finally:
            props._busy.discard(obj.name)
        props.rebuild(obj)
        return {"FINISHED"}


class TELCHAR_OT_export_diagram(bpy.types.Operator, ExportHelper):
    bl_idname = "telchar.export_diagram"
    bl_label = "Export cutting diagram"
    bl_description = "SVG facet diagram with top, bottom and profile views and the cutting table, plus a text copy"
    filename_ext = ".svg"
    filter_glob: StringProperty(default="*.svg", options={"HIDDEN"})

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.telchar.kind == "GEM"

    def execute(self, context):
        obj = context.active_object
        d = props.design_of(obj)
        bm = F.build_bmesh(d)
        t = obj.telchar
        g = data.GEMS[int(t.gem)]
        info = f"{g[0]} · {t.size:.2f} mm wide · ≈ {t.carats:.2f} ct · RI {g[4]}"
        with open(self.filepath, "w", encoding="utf-8") as fh:
            fh.write(diagram.svg(d, bm, obj.name, info))
        bm.free()
        txt = diagram.cutting_text(d)
        with open(os.path.splitext(self.filepath)[0] + ".txt", "w", encoding="utf-8") as fh:
            fh.write(txt + "\n")
        tb = bpy.data.texts.get("Telchar cutting") or bpy.data.texts.new("Telchar cutting")
        tb.from_string(txt)
        self.report({"INFO"}, f"Saved {os.path.basename(self.filepath)}")
        return {"FINISHED"}


class TELCHAR_OT_design_io(bpy.types.Operator, ImportHelper):
    bl_idname = "telchar.design_io"
    bl_label = "Facet design file"
    bl_description = "Save or load a facet design as JSON (.tcut) to share cuts between stones and projects"
    filename_ext = ".tcut"
    filter_glob: StringProperty(default="*.tcut;*.json", options={"HIDDEN"})
    save: BoolProperty(default=False, options={"HIDDEN"})

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.telchar.kind == "GEM"

    def execute(self, context):
        obj = context.active_object
        if self.save:
            d = props.design_of(obj)
            path = self.filepath if self.filepath.endswith(".tcut") else self.filepath + ".tcut"
            with open(path, "w", encoding="utf-8") as fh:
                json.dump({"telchar_cut": 1, "shape": d.shape, "ratio": d.ratio, "girdle": d.girdle, "table": d.table,
                           "gear": d.gear, "girdle_facets": d.girdle_facets,
                           "tiers": [x.as_dict() for x in d.tiers]}, fh, indent=1)
            return {"FINISHED"}
        with open(self.filepath, encoding="utf-8") as fh:
            j = json.load(fh)
        d = F.Design(j["shape"], j["ratio"], j["girdle"], j["table"], j.get("gear", 96), j.get("girdle_facets", 64))
        d.tiers = [F.Tier(**x) for x in j["tiers"]]
        props.load_design(obj, d)
        return {"FINISHED"}


def _lr_image(name, res, pixels):
    img = bpy.data.images.get(name)
    if img is None or img.size[0] != res:
        if img:
            bpy.data.images.remove(img)
        img = bpy.data.images.new(name, res, res, alpha=False, float_buffer=True)
    flat = [c for px in pixels for c in px]
    img.pixels.foreach_set(flat)
    img.update()
    img.pack()
    return img


def run_light_return(obj, res=128, tilt=0.0):
    t = obj.telchar
    d = props.design_of(obj)
    bm = F.build_bmesh(d)
    verts = [v.co.copy() for v in bm.verts]
    polys = [[v.index for v in f.verts] for f in bm.faces]
    bm.free()
    g = data.GEMS[int(t.gem)]
    r = optics.light_return(verts, polys, g[4], g[5], res=res, tilt_deg=tilt)
    t.lr_brightness, t.lr_fire, t.lr_leak, t.lr_contrast = r["brightness"], r["fire"], r["leakage"], r["contrast"]
    return r


class TELCHAR_OT_light_return(bpy.types.Operator):
    bl_idname = "telchar.light_return"
    bl_label = "Ray trace light return"
    bl_description = ("Trace rays through the stone's facets: brightness, fire, leakage and contrast, "
                      "with a face-up image of what the eye sees")

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.telchar.kind == "GEM" and o.telchar.shape != "cabochon"

    def execute(self, context):
        st = context.scene.telchar
        obj = context.active_object
        r = run_light_return(obj, st.lr_res, st.lr_tilt)
        img = _lr_image("Telchar light return", r["res"], r["pixels"])
        for area in (context.screen.areas if context.screen else []):
            if area.type == "IMAGE_EDITOR":
                area.spaces.active.image = img
        self.report({"INFO"}, f"Brightness {r['brightness'] * 100:.1f}% · fire {r['fire'] * 100:.2f} · "
                              f"leakage {r['leakage'] * 100:.1f}% · contrast {r['contrast'] * 100:.1f}%")
        return {"FINISHED"}


class TELCHAR_OT_optimise(bpy.types.Operator):
    bl_idname = "telchar.optimise"
    bl_label = "Optimise angles for this stone"
    bl_description = ("Search pavilion and crown main angles for the best balance of brightness and fire "
                      "for this stone's refractive index, then apply them")
    bl_options = {"REGISTER", "UNDO"}

    fire_weight: FloatProperty(name="Fire weight", default=2.0, min=0, max=20)

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.telchar.kind == "GEM" and any(x.side == "P" for x in o.telchar.tiers)

    def execute(self, context):
        obj = context.active_object
        t = obj.telchar
        pav = [x for x in t.tiers if x.side == "P" and x.mode == "MEET"]
        crn = [x for x in t.tiers if x.side == "C" and x.mode == "MEET" and x.meet_r > 0]
        if not pav:
            return {"CANCELLED"}
        p0 = pav[0].angle
        c0 = crn[0].angle if crn else None
        pdeltas = [x.angle - p0 for x in pav]
        cdeltas = [x.angle - c0 for x in crn] if crn else []
        g = data.GEMS[int(t.gem)]
        import math
        crit = math.degrees(math.asin(1 / g[4]))
        best = None
        prange = [crit + 6 + i * 0.5 for i in range(int((52 - crit - 6) / 0.5) + 1)] if crit < 40 else [p0]
        prange = [p for p in prange if 36 <= p <= 50] or [p0]
        crange = [c0 + d for d in (-6, -4, -2, 0, 2, 4)] if crn else [None]
        wm = context.window_manager
        wm.progress_begin(0, len(prange) * len(crange))
        step = 0
        for p in prange:
            for c in crange:
                props._busy.add(obj.name)
                for x, dd in zip(pav, pdeltas):
                    x.angle = p + dd
                if c is not None:
                    for x, dd in zip(crn, cdeltas):
                        x.angle = c + dd
                props._busy.discard(obj.name)
                r = run_light_return(obj, 56)
                # light that comes back to the viewer counts whether it is bright or head shadow (contrast)
                score = r["brightness"] + r["contrast"] + r["fire"] * self.fire_weight - 2 * r["leakage"]
                if best is None or score > best[0]:
                    best = (score, p, c)
                step += 1
                wm.progress_update(step)
        wm.progress_end()
        props._busy.add(obj.name)
        for x, dd in zip(pav, pdeltas):
            x.angle = best[1] + dd
        if best[2] is not None:
            for x, dd in zip(crn, cdeltas):
                x.angle = best[2] + dd
        props._busy.discard(obj.name)
        props.rebuild(obj)
        run_light_return(obj, context.scene.telchar.lr_res)
        self.report({"INFO"}, f"Pavilion {best[1]:.2f}°" + (f", crown {best[2]:.2f}°" if best[2] else ""))
        return {"FINISHED"}


# ---------------------------------------------------------------- settings
class TELCHAR_OT_add_setting(bpy.types.Operator):
    bl_idname = "telchar.add_setting"
    bl_label = "Add setting"
    bl_description = "Build a prong head, bezel or seat cutter for every selected stone"
    bl_options = {"REGISTER", "UNDO"}

    kind: EnumProperty(items=[("PRONGS", "Prong head", ""), ("BEZEL", "Bezel", ""), ("CUTTER", "Seat cutter", "")])

    @classmethod
    def poll(cls, context):
        return any(o.telchar.kind == "GEM" for o in context.selected_objects)

    def execute(self, context):
        gems = [o for o in context.selected_objects if o.telchar.kind == "GEM"]
        col = _col(context, "Telchar cutters") if self.kind == "CUTTER" else None
        for g in gems:
            if self.kind == "CUTTER":
                make_cutter(context, g, col)
                continue
            h = _new_obj(context, f"{self.kind.title()} · {g.name}", self.kind)
            h.telchar.target = g
            h.matrix_world = g.matrix_world.copy()
            h.parent = g
            h.matrix_parent_inverse = g.matrix_world.inverted()
            studio.assign_metal(h, int(h.telchar.metal), h.telchar.finish)
        return {"FINISHED"}


class TELCHAR_OT_cut_seats(bpy.types.Operator):
    bl_idname = "telchar.cut_seats"
    bl_label = "Cut seats into active metal"
    bl_description = "Boolean all cutters in the Telchar cutters collection out of the active metal object"
    bl_options = {"REGISTER", "UNDO"}

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.type == "MESH" and o.telchar.kind not in ("GEM", "CUTTER")

    def execute(self, context):
        sel = [o for o in context.selected_objects if o.telchar.kind == "CUTTER"]
        col = _col(context, "Telchar cutters")
        for c in sel:
            if c.name not in col.objects:
                col.objects.link(c)
        cutter_boolean(context.active_object, col)
        return {"FINISHED"}


# ---------------------------------------------------------------- layouts
def _orient(z_axis, x_hint):
    z = z_axis.normalized()
    x = (x_hint - z * x_hint.dot(z)).normalized()
    y = z.cross(x)
    m = Matrix((x, y, z)).transposed().to_4x4()
    return m


class TELCHAR_OT_halo(bpy.types.Operator):
    bl_idname = "telchar.halo"
    bl_label = "Halo"
    bl_description = "Ring the active stone with melee, evenly spaced on its outline, with a seat rail and cutters"
    bl_options = {"REGISTER", "UNDO"}

    size: FloatProperty(name="Melee Ø", default=1.3, min=0.5, max=5, unit="LENGTH")
    gap: FloatProperty(name="Gap", default=0.12, min=0, max=1, unit="LENGTH")
    offset: FloatProperty(name="Offset from centre stone", default=0.35, min=0, max=3, unit="LENGTH")
    drop: FloatProperty(name="Drop", default=0.3, min=-2, max=4, unit="LENGTH",
                        description="How far the halo tables sit below the centre stone's girdle")
    rail: BoolProperty(name="Seat rail", default=True)
    cut: BoolProperty(name="Cutters", default=True)

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.telchar.kind == "GEM"

    def execute(self, context):
        from . import geom
        c = context.active_object
        t = c.telchar
        out = geom.gem_outline_mm(t.shape, t.ratio, t.size, 192)
        out, _ = geom.resample_closed(out, 192)
        path = geom.offset_outline(out, self.offset + self.size / 2)
        _, per = geom.resample_closed(path, 400)
        n = max(3, int(per // (self.size + self.gap)))
        pos, _ = geom.resample_closed(path, n)
        col = _col(context, f"Halo · {c.name}")
        ccol = _col(context, f"Halo cutters · {c.name}") if self.cut else None
        first = make_gem(context, "round_brilliant", int(t.gem), self.size, col, f"Halo · {c.name}")
        z = -self.drop - first.telchar.crown_h
        stones = []
        for i, p in enumerate(pos):
            g = first if i == 0 else make_gem(context, "", int(t.gem), self.size, col, f"Halo · {c.name}", mesh_from=first)
            g.matrix_world = c.matrix_world @ Matrix.Translation((p.x, p.y, z))
            g.parent = c
            g.matrix_parent_inverse = c.matrix_world.inverted()
            stones.append(g)
            if self.cut:
                make_cutter(context, g, ccol)
        if self.rail:
            bm = bmesh.new()
            geom.halo_frame(bm, path, z - first.telchar.pav_d * 0.2, self.size + 0.5, first.telchar.pav_d + 0.6)
            fr = _new_obj(context, f"Halo frame · {c.name}", "FRAME", col)
            bm.to_mesh(fr.data)
            bm.free()
            fr.matrix_world = c.matrix_world.copy()
            fr.parent = c
            fr.matrix_parent_inverse = c.matrix_world.inverted()
            head = next((o for o in bpy.data.objects if o.telchar.kind in ("PRONGS", "BEZEL") and o.telchar.target == c), None)
            props._busy.add(fr.name)
            fr.telchar.metal = head.telchar.metal if head else fr.telchar.metal
            props._busy.discard(fr.name)
            studio.assign_metal(fr, int(fr.telchar.metal), "POLISHED")
            if self.cut:
                ccol.hide_viewport = False
                cutter_boolean(fr, ccol)
        self.report({"INFO"}, f"{n} stones of {self.size:g} mm")
        return {"FINISHED"}


class TELCHAR_OT_eternity(bpy.types.Operator):
    bl_idname = "telchar.eternity"
    bl_label = "Eternity / channel row"
    bl_description = "Set a row of stones around the active shank, with cutters booleaned into the band"
    bl_options = {"REGISTER", "UNDO"}

    size: FloatProperty(name="Stone Ø", default=1.8, min=0.5, max=8, unit="LENGTH")
    gap: FloatProperty(name="Gap", default=0.15, min=0, max=2, unit="LENGTH")
    coverage: FloatProperty(name="Coverage", default=360, min=10, max=360, description="Degrees of the band")
    preset: EnumProperty(name="Cut", items=[(k, n, d) for k, n, d in F.PRESETS], default="round_brilliant")
    rows: IntProperty(name="Rows", default=1, min=1, max=5)

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.telchar.kind == "SHANK"

    def execute(self, context):
        sh = context.active_object
        t = sh.telchar
        r_in = data.us_to_diameter(t.us) / 2
        col = _col(context, f"Eternity · {sh.name}")
        ccol = _col(context, f"Eternity cutters · {sh.name}")
        first = make_gem(context, self.preset, int(sh.telchar.gem if False else 0), self.size, col, "Eternity stone")
        crown = first.telchar.crown_h
        r_c = r_in + (t.thick_top + t.thick_bottom) / 2 - crown + 0.05
        pitch = self.size * first.telchar.ratio + self.gap
        full = self.coverage >= 359.9
        arc = tau * self.coverage / 360
        n = int(arc * r_c // pitch) if full else int(arc * r_c // pitch) + 1
        n = max(1, n)
        step = (arc / n) if full else pitch / r_c
        start = -step * (n - 1) / 2 if not full else 0
        row_pitch = self.size + self.gap
        k = 0
        for row in range(self.rows):
            y = (row - (self.rows - 1) / 2) * row_pitch
            for i in range(n):
                th = start + i * step + (step / 2 if row % 2 else 0)
                m = (1 + cos(th)) / 2
                thick = t.thick_bottom + (t.thick_top - t.thick_bottom) * m
                r = r_in + thick - crown + 0.05
                radial = Vector((sin(th), 0, cos(th)))
                tang = Vector((cos(th), 0, -sin(th)))
                g = first if k == 0 else make_gem(context, "", 0, self.size, col, "Eternity stone", mesh_from=first)
                g.matrix_world = sh.matrix_world @ (Matrix.Translation(radial * r + Vector((0, y, 0))) @ _orient(radial, Vector((0, 1, 0))))
                g.parent = sh
                g.matrix_parent_inverse = sh.matrix_world.inverted()
                make_cutter(context, g, ccol)
                k += 1
        cutter_boolean(sh, ccol)
        self.report({"INFO"}, f"{k} stones · {k * first.telchar.carats:.2f} ct total")
        return {"FINISHED"}


class TELCHAR_OT_pave_curve(bpy.types.Operator):
    bl_idname = "telchar.pave_curve"
    bl_label = "Stones along curve"
    bl_description = ("Select a curve, then the metal surface (active). Stones are spaced along the curve and "
                      "seated flush to the surface")
    bl_options = {"REGISTER", "UNDO"}

    size: FloatProperty(name="Stone Ø", default=1.5, min=0.5, max=8, unit="LENGTH")
    gap: FloatProperty(name="Gap", default=0.15, min=0, max=2, unit="LENGTH")
    graduate: FloatProperty(name="Graduate to Ø", default=0.0, min=0, max=8, unit="LENGTH",
                            description="0 = all the same size; otherwise stones shrink or grow to this size at the end")

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o and o.type == "MESH" and any(s.type == "CURVE" for s in context.selected_objects)

    def execute(self, context):
        target = context.active_object
        curve = next(s for s in context.selected_objects if s.type == "CURVE")
        dg = context.evaluated_depsgraph_get()
        ev = curve.evaluated_get(dg)
        me = ev.to_mesh()
        pts = [curve.matrix_world @ v.co for v in me.vertices]
        ev.to_mesh_clear()
        if len(pts) < 2:
            return {"CANCELLED"}
        seg = [(pts[i + 1] - pts[i]).length for i in range(len(pts) - 1)]
        total = sum(seg)
        col = _col(context, f"Pavé · {curve.name}")
        ccol = _col(context, f"Pavé cutters · {target.name}")
        inv = target.matrix_world.inverted()
        cache = {}
        dist = self.size / 2
        k = 0
        while dist < total - self.size / 2 + 1e-6:
            f = dist / total
            size = self.size if self.graduate <= 0 else self.size + (self.graduate - self.size) * f
            size = round(size * 20) / 20
            acc, i = 0.0, 0
            while i < len(seg) - 1 and acc + seg[i] < dist:
                acc += seg[i]
                i += 1
            p = pts[i].lerp(pts[i + 1], (dist - acc) / seg[i] if seg[i] else 0)
            tang = (pts[i + 1] - pts[i]).normalized()
            ok, loc, nrm, _ = target.closest_point_on_mesh(inv @ p)
            if ok:
                loc = target.matrix_world @ loc
                nrm = (target.matrix_world.to_3x3() @ nrm).normalized()
            else:
                loc, nrm = p, Vector((0, 0, 1))
            src = cache.get(size)
            g = make_gem(context, "round_brilliant", 0, size, col, "Pavé stone", mesh_from=src)
            cache.setdefault(size, g)
            g.matrix_world = Matrix.Translation(loc - nrm * (g.telchar.crown_h - 0.05)) @ _orient(nrm, tang)
            make_cutter(context, g, ccol)
            k += 1
            nxt = self.size if self.graduate <= 0 else self.size + (self.graduate - self.size) * min(1, (dist + size) / total)
            dist += size / 2 + self.gap + nxt / 2
        cutter_boolean(target, ccol)
        self.report({"INFO"}, f"{k} stones along {total:.1f} mm")
        return {"FINISHED"}


# ---------------------------------------------------------------- studio
class TELCHAR_OT_studio(bpy.types.Operator):
    bl_idname = "telchar.studio"
    bl_label = "Build photo studio"
    bl_description = "Lighting rig, seamless floor, 100 mm macro camera framed on the piece, and Cycles settings"
    bl_options = {"REGISTER", "UNDO"}

    def execute(self, context):
        st = context.scene.telchar
        studio.render_settings(context.scene, st.quality)
        studio.build_studio(context.scene, st.studio)
        return {"FINISHED"}


class TELCHAR_OT_turntable(bpy.types.Operator):
    bl_idname = "telchar.turntable"
    bl_label = "Turntable animation"
    bl_description = "Orbit the camera once around the piece over 4 seconds"
    bl_options = {"REGISTER", "UNDO"}
    frames: IntProperty(name="Frames", default=120, min=24, max=1200)

    def execute(self, context):
        studio.turntable(context.scene, self.frames)
        return {"FINISHED"}


class TELCHAR_OT_quality(bpy.types.Operator):
    bl_idname = "telchar.quality"
    bl_label = "Apply render quality"
    bl_options = {"REGISTER", "UNDO"}

    def execute(self, context):
        studio.render_settings(context.scene, context.scene.telchar.quality)
        return {"FINISHED"}


class TELCHAR_OT_metal(bpy.types.Operator):
    bl_idname = "telchar.metal"
    bl_label = "Apply metal"
    bl_description = "Give the selected metal parts this alloy and finish"
    bl_options = {"REGISTER", "UNDO"}
    metal: EnumProperty(items=data.metal_items())
    finish: EnumProperty(items=props.FINISHES)

    def execute(self, context):
        for o in context.selected_objects:
            if o.type == "MESH" and o.telchar.kind not in ("GEM", "CUTTER"):
                props._busy.add(o.name)
                o.telchar.metal = self.metal
                o.telchar.finish = self.finish
                props._busy.discard(o.name)
                studio.assign_metal(o, int(self.metal), self.finish)
        return {"FINISHED"}


# ---------------------------------------------------------------- spec / export
def spec_text(scene, depsgraph, metal_index=None):
    lines = ["TELCHAR FORGE · SPEC SHEET", ""]
    mets = metal_objects(scene)
    by_metal = {}
    total_vol = 0.0
    for o in mets:
        v = eval_volume(o, depsgraph)
        mi = int(o.telchar.metal) if metal_index is None else metal_index
        by_metal.setdefault(mi, 0.0)
        by_metal[mi] += v
        total_vol += v
        lines.append(f"  {o.name:<34} {v:9.2f} mm³")
    lines.append("")
    for mi, v in by_metal.items():
        m = data.METALS[mi]
        lines.append(f"{m[0]:<20} {data.grams(v, m[1]):7.2f} g finished · cast ≈ {data.grams(v, m[1]) * 1.4:.2f} g with sprue")
    lines += ["", "Same model in other metals:"]
    for m in data.METALS:
        lines.append(f"  {m[0]:<18} {data.grams(total_vol, m[1]):7.2f} g")
    gems = gem_objects(scene)
    if gems:
        lines += ["", "STONES"]
        groups = {}
        for g in gems:
            t = g.telchar
            key = (data.GEMS[int(t.gem)][0], t.shape, round(t.size, 2), round(t.ratio, 2))
            groups.setdefault(key, []).append(t.carats)
        total_ct = 0
        for (name, shape, size, ratio), cts in sorted(groups.items()):
            dims = f"{size:g} mm" if ratio == 1 else f"{size * ratio:g}×{size:g} mm"
            lines.append(f"  {len(cts):3d} × {name} {shape} {dims} · {cts[0]:.3f} ct each · {sum(cts):.2f} ct")
            total_ct += sum(cts)
        lines.append(f"  Total {len(gems)} stones · {total_ct:.2f} ct")
    lines += ["", "Wax / resin model ≈ " + f"{total_vol / 1000:.2f} g (density 1.0)"]
    return "\n".join(lines), total_vol


class TELCHAR_OT_spec(bpy.types.Operator):
    bl_idname = "telchar.spec"
    bl_label = "Spec sheet"
    bl_description = "Metal weights, stone list and carat totals as a text block"

    def execute(self, context):
        txt, _ = spec_text(context.scene, context.evaluated_depsgraph_get())
        tb = bpy.data.texts.get("Telchar spec") or bpy.data.texts.new("Telchar spec")
        tb.from_string(txt)
        self.report({"INFO"}, "Spec written to the 'Telchar spec' text")
        return {"FINISHED"}


class TELCHAR_OT_export_stl(bpy.types.Operator, ExportHelper):
    bl_idname = "telchar.export_stl"
    bl_label = "Export STL"
    bl_description = "Selected metal (or all metal) as one watertight binary STL in mm, scaled for casting shrinkage"
    filename_ext = ".stl"
    filter_glob: StringProperty(default="*.stl", options={"HIDDEN"})
    include_gems: BoolProperty(name="Include stones", default=False)

    def execute(self, context):
        sel = [o for o in context.selected_objects if o.type == "MESH" and o.telchar.kind != "CUTTER"]
        objs = sel or metal_objects(context.scene)
        if not self.include_gems:
            objs = [o for o in objs if o.telchar.kind != "GEM"]
        if not objs:
            self.report({"WARNING"}, "Nothing to export")
            return {"CANCELLED"}
        sc = 1 + context.scene.telchar.shrink / 100
        n = stl.write(self.filepath, objs, context.evaluated_depsgraph_get(), sc,
                      os.path.splitext(os.path.basename(self.filepath))[0])
        self.report({"INFO"}, f"{n} triangles at {sc * 100:.1f}%")
        return {"FINISHED"}


class TELCHAR_OT_import_stl(bpy.types.Operator, ImportHelper):
    bl_idname = "telchar.import_stl"
    bl_label = "Import STL"
    bl_description = "Bring in an STL from the Telchar app or any CAD, in millimetres"
    filename_ext = ".stl"
    filter_glob: StringProperty(default="*.stl", options={"HIDDEN"})

    def execute(self, context):
        obj = stl.import_object(self.filepath, _col(context))
        studio.assign_metal(obj, 4, "POLISHED")
        _select_only(context, obj)
        return {"FINISHED"}


class TELCHAR_OT_size_from_diameter(bpy.types.Operator):
    bl_idname = "telchar.size_from_mesh"
    bl_label = "Measure ring size"
    bl_description = "Read the finger size from the active object's inner diameter (largest inscribed circle in XZ)"

    def execute(self, context):
        o = context.active_object
        if o is None or o.type != "MESH":
            return {"CANCELLED"}
        vs = [o.matrix_world @ v.co for v in o.data.vertices]
        c = sum(vs, Vector()) / len(vs)
        r = min(((v - c).xz.length for v in vs), default=0)
        context.scene.telchar.calc_us = max(0.0, data.diameter_to_us(2 * r))
        self.report({"INFO"}, f"Inner Ø {2 * r:.2f} mm = US {data.diameter_to_us(2 * r):.2f}")
        return {"FINISHED"}


class TELCHAR_OT_check_walls(bpy.types.Operator):
    bl_idname = "telchar.check_walls"
    bl_label = "Check wall thickness"
    bl_description = ("Measure metal thickness everywhere on the selected parts (or all metal) and paint thin "
                      "spots red, amber when close, mithril when safe to cast")

    limit: FloatProperty(name="Minimum wall", default=0.0, min=0, max=5, unit="LENGTH",
                         description="0 = the usual casting minimum for each part's metal")

    def execute(self, context):
        objs = [o for o in context.selected_objects if o.type == "MESH" and o.telchar.kind not in ("GEM", "CUTTER")]
        objs = objs or metal_objects(context.scene)
        dg = context.evaluated_depsgraph_get()
        worst = []
        for o in objs:
            name = data.METALS[int(o.telchar.metal)][0]
            lim = self.limit or checks.MIN_WALL.get(name, checks.DEFAULT_WALL)
            mn, thin, n = checks.wall_thickness(o, dg, lim)
            o["telchar_min_wall"] = mn
            if thin:
                worst.append(f"{o.name} {mn:.2f} mm ({thin} spots)")
        for area in (context.screen.areas if context.screen else []):
            if area.type == "VIEW_3D":
                sh = area.spaces.active.shading
                if sh.type == "SOLID":
                    sh.color_type = "VERTEX"
        if worst:
            self.report({"WARNING"}, "Thin: " + "; ".join(worst[:4]))
        else:
            self.report({"INFO"}, f"All {len(objs)} parts are thick enough to cast")
        return {"FINISHED"}


class TELCHAR_OT_check_stones(bpy.types.Operator):
    bl_idname = "telchar.check_stones"
    bl_label = "Check stone spacing"
    bl_description = "Find stones that touch or sit closer than a setter can work, and select them"

    gap: FloatProperty(name="Minimum gap", default=0.08, min=0, max=2, unit="LENGTH")

    def execute(self, context):
        gems = gem_objects(context.scene)
        bad = checks.stone_clashes(gems, self.gap)
        for o in context.selected_objects:
            o.select_set(False)
        for a, b, g in bad:
            a.select_set(True)
            b.select_set(True)
        if bad:
            worst = min(g for _, _, g in bad)
            self.report({"WARNING"}, f"{len(bad)} tight pairs, worst {worst:.2f} mm (selected)")
        else:
            self.report({"INFO"}, f"{len(gems)} stones, none closer than {self.gap:.2f} mm")
        return {"FINISHED"}


class TELCHAR_OT_engrave(bpy.types.Operator):
    bl_idname = "telchar.engrave"
    bl_label = "Engrave inside"
    bl_description = "Cut text into the inside of the active shank, centred at the bottom of the band"
    bl_options = {"REGISTER", "UNDO"}

    text: StringProperty(name="Text", default="Telchar")
    size: FloatProperty(name="Letter height", default=1.2, min=0.3, max=10, unit="LENGTH")
    depth: FloatProperty(name="Depth", default=0.15, min=0.02, max=2, unit="LENGTH")
    flip: BoolProperty(name="Flip", default=False, description="Mirror the reading direction")

    @classmethod
    def poll(cls, context):
        o = context.active_object
        return o is not None and o.telchar.kind == "SHANK"

    def execute(self, context):
        sh = context.active_object
        t = sh.telchar
        r_in = data.us_to_diameter(t.us) / 2
        cu = bpy.data.curves.new("Telchar engraving", "FONT")
        cu.body = self.text
        cu.size = self.size
        cu.align_x = "CENTER"
        cu.align_y = "CENTER"
        e = (self.depth + 0.1) / 2
        cu.extrude = e
        cu.resolution_u = 6
        tmp = bpy.data.objects.new("tmp text", cu)
        context.scene.collection.objects.link(tmp)
        dg = context.evaluated_depsgraph_get()
        me = bpy.data.meshes.new_from_object(tmp.evaluated_get(dg))
        bpy.data.objects.remove(tmp)
        bpy.data.curves.remove(cu)
        sgn = -1 if self.flip else 1
        for v in me.vertices:
            x, y, z = v.co
            th = pi + sgn * x / r_in
            rr = r_in + self.depth - (z + e)
            v.co = (sin(th) * rr, y, cos(th) * rr)
        me.update()
        # wrapping the letters round the band can turn them inside out; booleans need them outward
        bm = bmesh.new()
        bm.from_mesh(me)
        if bm.calc_volume(signed=True) < 0:
            me.flip_normals()
        bm.free()
        old = bpy.data.objects.get(f"Engraving · {sh.name}")
        if old:
            bpy.data.objects.remove(old)
        eng = bpy.data.objects.new(f"Engraving · {sh.name}", me)
        _col(context).objects.link(eng)
        eng.matrix_world = sh.matrix_world.copy()
        eng.parent = sh
        eng.matrix_parent_inverse = sh.matrix_world.inverted()
        eng.display_type = "WIRE"
        eng.hide_render = True
        mod = sh.modifiers.get("Telchar engraving") or sh.modifiers.new("Telchar engraving", "BOOLEAN")
        mod.operation = "DIFFERENCE"
        mod.operand_type = "OBJECT"
        mod.object = eng
        try:
            mod.solver = "EXACT"
        except Exception:
            pass
        _select_only(context, sh)
        return {"FINISHED"}


class TELCHAR_OT_add_bangle(bpy.types.Operator):
    bl_idname = "telchar.add_bangle"
    bl_label = "Bangle / cuff"
    bl_description = "Oval bangle sized to the hand, or an open cuff"
    bl_options = {"REGISTER", "UNDO"}

    size: EnumProperty(name="Size", items=[("S", "Small", "58 × 48 mm inside"), ("M", "Medium", "62 × 52 mm inside"),
                                           ("L", "Large", "66 × 55 mm inside")], default="M")
    cuff: BoolProperty(name="Open cuff", default=False)

    def execute(self, context):
        w, h = {"S": (58, 48), "M": (62, 52), "L": (66, 55)}[self.size]
        obj = _new_obj(context, ("Cuff " if self.cuff else "Bangle ") + self.size, "SHANK")
        t = obj.telchar
        props._busy.add(obj.name)
        t.oval_w, t.oval_h = w, h
        t.width_top = t.width_bottom = 8.0 if self.cuff else 5.0
        t.thick_top = t.thick_bottom = 1.8 if self.cuff else 2.2
        t.profile = "D" if self.cuff else "COURT"
        t.segments = 256
        t.gap, t.gap_bottom = (70.0, True) if self.cuff else (0.0, False)
        props._busy.discard(obj.name)
        props.rebuild(obj)
        studio.assign_metal(obj, int(t.metal), t.finish)
        obj.location = context.scene.cursor.location
        _select_only(context, obj)
        return {"FINISHED"}


def _top_of(obj):
    """The pendant's top in its own design view: pieces are drawn flat, hanging towards -Y."""
    mw = obj.matrix_world
    me = obj.data if obj.type == "MESH" else None
    if me and me.vertices:
        far = max(me.vertices, key=lambda v: v.co.y)
        return mw @ Vector((0.0, far.co.y, 0.0))
    pts = [mw @ Vector(c) for c in obj.bound_box]
    return Vector((0, max(p.y for p in pts), 0))


class TELCHAR_OT_add_bail(bpy.types.Operator):
    bl_idname = "telchar.add_bail"
    bl_label = "Pendant bail"
    bl_description = "A loop or tube bail on top of the active piece, sized for the chain"
    bl_options = {"REGISTER", "UNDO"}

    style: EnumProperty(items=[("LOOP", "Loop", ""), ("TUBE", "Tube", "")], default="LOOP")

    def execute(self, context):
        act = context.active_object
        obj = _new_obj(context, "Bail", "BAIL")
        props._busy.add(obj.name)
        obj.telchar.bail_style = self.style
        props._busy.discard(obj.name)
        props.rebuild(obj)
        if act is not None and act != obj:
            # bails rise out of the top edge of a flat-drawn pendant, the loop square to its face
            obj.matrix_world = Matrix.Translation(_top_of(act) - act.matrix_world.to_3x3() @ Vector(
                (0, obj.telchar.wire * 0.4, 0))) @ act.matrix_world.to_3x3().to_4x4() @ Matrix.Rotation(-pi / 2, 4, "X")
            obj.parent = act
            obj.matrix_parent_inverse = act.matrix_world.inverted()
            if act.telchar.kind not in ("GEM", "CUTTER", "NONE"):
                obj.telchar.metal = act.telchar.metal
        else:
            obj.location = context.scene.cursor.location
        studio.assign_metal(obj, int(obj.telchar.metal), obj.telchar.finish)
        _select_only(context, obj)
        return {"FINISHED"}


class TELCHAR_OT_add_post(bpy.types.Operator):
    bl_idname = "telchar.add_post"
    bl_label = "Stud post"
    bl_description = "Turn the selected stones or heads into studs: a post with a groove and a butterfly back under each"
    bl_options = {"REGISTER", "UNDO"}

    pair: BoolProperty(name="Make a pair", default=True, description="Add a mirrored twin 20 mm to the side")

    def execute(self, context):
        sel = [o for o in context.selected_objects if o.telchar.kind not in ("CUTTER", "POST")] or []
        if not sel:
            obj = _new_obj(context, "Stud post", "POST")
            props.rebuild(obj)
            obj.location = context.scene.cursor.location
            studio.assign_metal(obj, int(obj.telchar.metal), obj.telchar.finish)
            return {"FINISHED"}
        for o in sel:
            pts = [o.matrix_world @ Vector(c) for c in o.bound_box]
            bottom = min(p.z for p in pts)
            c = sum(pts, Vector()) / 8
            post = _new_obj(context, f"Post · {o.name}", "POST")
            props.rebuild(post)
            post.location = (c.x, c.y, bottom + 0.1)
            post.parent = o
            post.matrix_parent_inverse = o.matrix_world.inverted()
            studio.assign_metal(post, int(post.telchar.metal), post.telchar.finish)
        if self.pair:
            roots = {o if o.parent is None or o.parent not in sel else o.parent for o in sel}
            for r in roots:
                tree = [r] + list(r.children_recursive)
                mapping = {}
                for o in tree:
                    cpy = o.copy()
                    _col(context).objects.link(cpy)
                    mapping[o] = cpy
                for o, cpy in mapping.items():
                    if o.parent in mapping:
                        cpy.parent = mapping[o.parent]
                mapping[r].location.x += 20
        return {"FINISHED"}


class TELCHAR_OT_chain(bpy.types.Operator):
    bl_idname = "telchar.chain"
    bl_label = "Chain"
    bl_description = "Cable chain of round-wire links along the selected curve, or straight if no curve is selected"
    bl_options = {"REGISTER", "UNDO"}

    wire: FloatProperty(name="Wire Ø", default=0.6, min=0.2, max=4, unit="LENGTH")
    length: FloatProperty(name="Link length", default=4.0, min=1, max=30, unit="LENGTH")
    width: FloatProperty(name="Link width", default=2.8, min=0.8, max=20, unit="LENGTH")
    total: FloatProperty(name="Chain length", default=450, min=10, max=1200, unit="LENGTH",
                         description="Used when no curve is selected (450 mm = 18 inch)")

    def execute(self, context):
        from . import geom
        curve = next((o for o in context.selected_objects if o.type == "CURVE"), None)
        pts = None
        if curve:
            dg = context.evaluated_depsgraph_get()
            ev = curve.evaluated_get(dg)
            me = ev.to_mesh()
            pts = [curve.matrix_world @ v.co for v in me.vertices]
            ev.to_mesh_clear()
        if not pts or len(pts) < 2:
            o = context.scene.cursor.location
            pts = [o + Vector((0, 0, 0)), o + Vector((self.total, 0, 0))]
        seg = [(pts[i + 1] - pts[i]).length for i in range(len(pts) - 1)]
        tot = sum(seg)
        pitch = self.length - 2 * self.wire  # inside length: each link nests into the next
        n = max(1, int(tot // pitch))
        bm = bmesh.new()
        geom.oval_link(bm, self.length, self.width, self.wire)
        me = bpy.data.meshes.new("Chain link")
        bm.to_mesh(me)
        bm.free()
        col = _col(context, "Chain")
        mat = studio.metal_material(4)
        me.materials.append(mat)
        for k in range(n):
            d = (k + 0.5) * pitch
            acc, i = 0.0, 0
            while i < len(seg) - 1 and acc + seg[i] < d:
                acc += seg[i]
                i += 1
            p = pts[i].lerp(pts[i + 1], (d - acc) / seg[i] if seg[i] else 0)
            tng = (pts[i + 1] - pts[i]).normalized()
            q = tng.to_track_quat("X", "Z")
            rot = q.to_matrix().to_4x4() @ Matrix.Rotation(pi / 2 * (k % 2), 4, "X")
            o = bpy.data.objects.new(f"Link {k + 1:03d}", me)
            o.telchar.kind = "CHAIN"
            o.matrix_world = Matrix.Translation(p) @ rot
            col.objects.link(o)
        vol = 0.0
        bm = bmesh.new()
        bm.from_mesh(me)
        vol = bm.calc_volume() * n
        bm.free()
        g = data.grams(vol, data.METALS[4][1])
        self.report({"INFO"}, f"{n} links · {n * pitch:.0f} mm · {g:.2f} g in 18k")
        return {"FINISHED"}


SHAPE_PRESET = {
    "round": "round_brilliant", "oval": "oval_brilliant", "pear": "pear_brilliant", "marquise": "marquise_brilliant",
    "cushion": "cushion_brilliant", "princess": "princess", "trillion": "trillion", "emerald": "emerald_step",
    "asscher": "asscher", "baguette": "baguette", "cabochon": "cabochon", "single": "single_cut", "rose": "rose_cut",
}


def _index_by_name(table, name, fallback):
    key = (name or "").strip().lower()
    for i, row in enumerate(table):
        if row[0].lower() == key:
            return i
    return fallback


def open_piece(context, piece, report=lambda *a: None):
    """Build a piece described by a Telchar app .tpiece dict. Returns (shank, gem or None)."""
    if piece.get("telchar_piece") != 1:
        raise ValueError("Not a Telchar piece file (telchar_piece must be 1)")
    sh = piece.get("shank") or {}
    profile = sh.get("profile", "COMFORT")
    if profile not in {p[0] for p in props.PROFILES}:
        report({"WARNING"}, f"Unknown profile {profile}, using comfort")
        profile = "COMFORT"
    metal = _index_by_name(data.METALS, sh.get("metal"), 4)
    if sh.get("metal") and data.METALS[metal][0].lower() != str(sh.get("metal")).lower():
        report({"WARNING"}, f"Unknown metal {sh.get('metal')}, using 18k yellow")
    finish = sh.get("finish", "POLISHED")
    if finish not in {f[0] for f in props.FINISHES}:
        finish = "POLISHED"
    for o in context.selected_objects:
        o.select_set(False)
    bpy.ops.telchar.add_shank(us=float(sh.get("us", 7.0)), profile=profile)
    shank = context.active_object
    t = shank.telchar
    props._busy.add(shank.name)
    try:
        for k in ("width_top", "width_bottom", "thick_top", "thick_bottom"):
            if sh.get(k) is not None:
                setattr(t, k, float(sh[k]))
        t.metal = str(metal)
        t.finish = finish
    finally:
        props._busy.discard(shank.name)
    props.rebuild(shank)
    studio.assign_metal(shank, metal, finish)
    title = (piece.get("from") or {}).get("title")
    if title:
        shank.name = f"{title} · shank"
    st = piece.get("stone")
    gem = None
    if st:
        sc = context.scene.telchar
        shape = st.get("shape", "round")
        sc.preset = SHAPE_PRESET.get(shape, "round_brilliant")
        gi = _index_by_name(data.GEMS, st.get("gem"), 0)
        sc.new_gem = str(gi)
        sc.new_size = float(st.get("size", 6.5))
        head = st.get("head", "PRONGS")
        if head not in ("PRONGS", "BEZEL", "NONE"):
            head = "PRONGS"
        context.view_layer.objects.active = shank
        bpy.ops.telchar.add_gem(head=head)
        gem = context.active_object
        ratio = float(st.get("ratio") or 1.0)
        if shape not in ("round",) and ratio >= 1.0 and abs(gem.telchar.ratio - ratio) > 1e-6:
            gem.telchar.ratio = ratio
        for o in bpy.data.objects:
            if o.telchar.kind in ("PRONGS", "BEZEL") and o.telchar.target == gem:
                props._busy.add(o.name)
                o.telchar.metal, o.telchar.finish = str(metal), finish
                props._busy.discard(o.name)
                studio.assign_metal(o, metal, finish)
    _select_only(context, shank)
    return shank, gem


class TELCHAR_OT_open_piece(bpy.types.Operator, ImportHelper):
    bl_idname = "telchar.open_piece"
    bl_label = "Open app piece"
    bl_description = "Build a ring sent from the Telchar app (.tpiece): shank, stone and its setting"
    bl_options = {"REGISTER", "UNDO"}
    filename_ext = ".tpiece"
    filter_glob: StringProperty(default="*.tpiece;*.json", options={"HIDDEN"})

    def execute(self, context):
        try:
            with open(self.filepath, encoding="utf-8") as fh:
                piece = json.load(fh)
            shank, gem = open_piece(context, piece, self.report)
        except (OSError, ValueError) as exc:
            self.report({"ERROR"}, str(exc))
            return {"CANCELLED"}
        self.report({"INFO"}, f"Opened {shank.name}" + (f" with {gem.name}" if gem else ""))
        return {"FINISHED"}


CLASSES = (TELCHAR_OT_open_piece, TELCHAR_OT_add_bangle, TELCHAR_OT_add_bail, TELCHAR_OT_add_post, TELCHAR_OT_chain,
           TELCHAR_OT_check_walls, TELCHAR_OT_check_stones, TELCHAR_OT_engrave, TELCHAR_OT_setup_scene, TELCHAR_OT_apply_theme, TELCHAR_OT_add_shank, TELCHAR_OT_add_gem,
           TELCHAR_OT_load_preset, TELCHAR_OT_tier_edit, TELCHAR_OT_export_diagram, TELCHAR_OT_design_io,
           TELCHAR_OT_light_return, TELCHAR_OT_optimise, TELCHAR_OT_add_setting, TELCHAR_OT_cut_seats,
           TELCHAR_OT_halo, TELCHAR_OT_eternity, TELCHAR_OT_pave_curve, TELCHAR_OT_studio, TELCHAR_OT_turntable,
           TELCHAR_OT_quality, TELCHAR_OT_metal, TELCHAR_OT_spec, TELCHAR_OT_export_stl, TELCHAR_OT_import_stl,
           TELCHAR_OT_size_from_diameter)
