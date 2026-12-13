import bpy
from . import data, facet as F

CAT = "Telchar"


class _P:
    bl_space_type = "VIEW_3D"
    bl_region_type = "UI"
    bl_category = CAT


def _kind(context):
    o = context.active_object
    return o.telchar.kind if o is not None else "NONE"


class TELCHAR_PT_forge(_P, bpy.types.Panel):
    bl_label = "Telchar Forge"
    bl_order = 0

    def draw_header(self, context):
        self.layout.label(text="", icon="SHADERFX")

    def draw(self, context):
        L = self.layout
        st = context.scene.telchar
        u = context.scene.unit_settings
        if u.length_unit != "MILLIMETERS" or abs(u.scale_length - 0.001) > 1e-9:
            box = L.box()
            box.label(text="Scene is not in millimetres", icon="ERROR")
            box.operator("telchar.setup_scene", icon="SETTINGS")
        else:
            row = L.row(align=True)
            row.operator("telchar.setup_scene", text="Workspace", icon="SETTINGS")
            row.operator("telchar.apply_theme", text="Skin", icon="BRUSHES_ALL")
        box = L.box()
        box.label(text="Ring size", icon="MESH_CIRCLE")
        box.prop(st, "calc_us")
        s = data.size_labels(st.calc_us)
        col = box.column(align=True)
        col.label(text=f"Inner Ø {s['diameter']:.2f} mm · circ. {s['circumference']:.1f} mm")
        col.label(text=f"UK {s['uk']} · EU {s['eu']} · US {st.calc_us:g}")
        box.operator("telchar.size_from_mesh", icon="DRIVER_DISTANCE")


class TELCHAR_PT_build(_P, bpy.types.Panel):
    bl_label = "Build"
    bl_order = 1

    def draw(self, context):
        L = self.layout
        st = context.scene.telchar
        r = L.row(align=True)
        r.operator("telchar.add_shank", icon="MESH_TORUS")
        r.operator_menu_enum("telchar.add_bangle", "size", text="Bangle", icon="MESH_CIRCLE")
        r = L.row(align=True)
        r.operator("telchar.add_bail", text="Bail", icon="LINKED")
        r.operator("telchar.add_post", text="Studs", icon="PINNED")
        r.operator("telchar.chain", text="Chain", icon="LINK_BLEND")
        box = L.box()
        box.label(text="Stone", icon="SHADING_RENDERED")
        box.prop(st, "preset", text="Cut")
        box.prop(st, "new_gem", text="Stone")
        box.prop(st, "new_size")
        row = box.row(align=True)
        row.operator("telchar.add_gem", text="Prongs", icon="OUTLINER_OB_POINTCLOUD").head = "PRONGS"
        row.operator("telchar.add_gem", text="Bezel", icon="MESH_CYLINDER").head = "BEZEL"
        row.operator("telchar.add_gem", text="Loose", icon="MESH_ICOSPHERE").head = "NONE"


class TELCHAR_PT_object(_P, bpy.types.Panel):
    bl_label = "Parameters"
    bl_order = 2

    @classmethod
    def poll(cls, context):
        return _kind(context) != "NONE"

    def draw_header(self, context):
        self.layout.label(text="", icon="PROPERTIES")

    def draw(self, context):
        L = self.layout
        L.use_property_split = True
        L.use_property_decorate = False
        o = context.active_object
        t = o.telchar
        k = t.kind
        if k == "SHANK":
            L.prop(t, "us")
            s = data.size_labels(t.us)
            L.label(text=f"Ø {s['diameter']:.2f} mm · UK {s['uk']} · EU {s['eu']}")
            L.prop(t, "profile")
            c = L.column(align=True)
            c.prop(t, "width_top")
            c.prop(t, "width_bottom")
            c = L.column(align=True)
            c.prop(t, "thick_top")
            c.prop(t, "thick_bottom")
            L.prop(t, "flat_top")
            L.prop(t, "shoulder")
            c = L.column(align=True)
            c.prop(t, "oval_w")
            c.prop(t, "oval_h")
            L.prop(t, "gap")
            L.prop(t, "gap_bottom")
            L.prop(t, "segments")
            L.operator("telchar.engrave", icon="FONT_DATA")
        elif k == "GEM":
            L.prop(t, "gem")
            L.prop(t, "shape")
            L.prop(t, "size")
            if t.shape != "round":
                L.prop(t, "ratio")
            c = L.column(align=True)
            c.prop(t, "table")
            c.prop(t, "girdle")
            g = data.GEMS[int(t.gem)]
            box = L.box()
            dims = f"{t.size:.2f} mm" if t.ratio == 1 or t.shape == "round" else f"{t.size * t.ratio:.2f} × {t.size:.2f} mm"
            box.label(text=f"{dims} · ≈ {t.carats:.3f} ct", icon="INFO")
            box.label(text=f"Depth {t.crown_h + t.pav_d:.2f} mm ({(t.crown_h + t.pav_d) / t.size * 100:.1f}%) · "
                           f"RI {g[4]} · SG {g[1]}")
        elif k == "BAIL":
            L.prop(t, "bail_style")
            L.prop(t, "bail_h")
            L.prop(t, "bail_w")
            L.prop(t, "wire")
        elif k == "POST":
            L.prop(t, "post_len")
            L.prop(t, "wire")
            L.prop(t, "with_back")
        elif k in ("PRONGS", "BEZEL", "CUTTER"):
            L.prop(t, "target", text="Stone")
            if k == "PRONGS":
                L.prop(t, "prong_style")
                L.prop(t, "prongs")
                L.prop(t, "prong_d")
                L.prop(t, "tip")
                L.prop(t, "rails")
                L.prop(t, "head_h")
            elif k == "BEZEL":
                L.prop(t, "wall")
                L.prop(t, "lip")
                L.prop(t, "seat")
                L.prop(t, "head_h")
            else:
                L.prop(t, "clearance")
                L.prop(t, "up")
                L.prop(t, "hole")
                L.prop(t, "hole_depth")
        if k not in ("GEM", "CUTTER"):
            L.separator()
            L.prop(t, "metal")
            L.prop(t, "finish")


class TELCHAR_UL_tiers(bpy.types.UIList):
    def draw_item(self, context, layout, data_, item, icon, active_data, active_propname, index):
        row = layout.row(align=True)
        row.prop(item, "enabled", text="")
        row.label(text=f"{item.side}{index + 1}")
        row.prop(item, "name", text="", emboss=False)
        if item.mode == "TABLE":
            row.label(text="table")
        else:
            row.prop(item, "angle", text="", emboss=False)


class TELCHAR_PT_facets(_P, bpy.types.Panel):
    bl_label = "Facet Designer"
    bl_order = 3

    @classmethod
    def poll(cls, context):
        return _kind(context) == "GEM" and context.active_object.telchar.shape != "cabochon"

    def draw_header(self, context):
        self.layout.label(text="", icon="MOD_TRIANGULATE")

    def draw(self, context):
        L = self.layout
        o = context.active_object
        t = o.telchar
        row = L.row(align=True)
        row.operator_menu_enum("telchar.load_preset", "preset", text="Load cut", icon="PRESET")
        op = row.operator("telchar.design_io", text="", icon="FILE_FOLDER")
        op.save = False
        op = row.operator("telchar.design_io", text="", icon="FILE_TICK")
        op.save = True
        r = L.row()
        r.template_list("TELCHAR_UL_tiers", "", t, "tiers", t, "tier_index", rows=6)
        c = r.column(align=True)
        c.operator("telchar.tier_edit", text="", icon="ADD").action = "ADD"
        c.operator("telchar.tier_edit", text="", icon="REMOVE").action = "REMOVE"
        c.operator("telchar.tier_edit", text="", icon="DUPLICATE").action = "DUP"
        c.separator()
        c.operator("telchar.tier_edit", text="", icon="TRIA_UP").action = "UP"
        c.operator("telchar.tier_edit", text="", icon="TRIA_DOWN").action = "DOWN"
        if 0 <= t.tier_index < len(t.tiers):
            x = t.tiers[t.tier_index]
            b = L.box()
            b.use_property_split = True
            b.use_property_decorate = False
            b.prop(x, "side")
            b.prop(x, "mode")
            if x.mode not in ("TABLE", "CULET"):
                b.prop(x, "angle")
                b.prop(x, "indices")
                idx = F.parse_indices(x.indices, t.gear)
                b.label(text=f"{len(idx)} facets · " + "-".join(f"{v:g}".zfill(2) for v in idx[:12]) +
                        (" …" if len(idx) > 12 else ""))
            if x.mode == "MEET":
                b.prop(x, "meet_ref")
                b.prop(x, "meet_r")
                b.prop(x, "meet_off")
                if x.meet_ref == "ABS":
                    b.prop(x, "meet_z")
            elif x.mode in ("DEPTH", "CULET"):
                b.prop(x, "depth")
        c = L.column(align=True)
        c.use_property_split = True
        c.prop(t, "gear")
        c.prop(t, "girdle_facets")
        L.operator("telchar.export_diagram", icon="DOCUMENTS")


class TELCHAR_PT_optics(_P, bpy.types.Panel):
    bl_label = "Light Performance"
    bl_order = 4

    @classmethod
    def poll(cls, context):
        return _kind(context) == "GEM" and context.active_object.telchar.shape != "cabochon"

    def draw_header(self, context):
        self.layout.label(text="", icon="LIGHT_SUN")

    def draw(self, context):
        L = self.layout
        st = context.scene.telchar
        t = context.active_object.telchar
        row = L.row(align=True)
        row.prop(st, "lr_res", text="Rays")
        row.prop(st, "lr_tilt", text="Tilt")
        L.operator("telchar.light_return", icon="LIGHT_SUN")
        if t.lr_brightness >= 0:
            col = L.column(align=True)
            for label, v, scale in (("Brightness", t.lr_brightness, 100), ("Contrast", t.lr_contrast, 100),
                                    ("Fire", t.lr_fire, 1000), ("Leakage", t.lr_leak, 100)):
                r = col.row()
                r.label(text=label)
                r.label(text=f"{v * scale:.1f}" + ("%" if scale == 100 else ""))
        L.operator("telchar.optimise", icon="MODIFIER")


class TELCHAR_PT_layout(_P, bpy.types.Panel):
    bl_label = "Settings & Layouts"
    bl_order = 5

    def draw_header(self, context):
        self.layout.label(text="", icon="PARTICLES")

    def draw(self, context):
        L = self.layout
        c = L.column(align=True)
        c.label(text="For selected stones")
        r = c.row(align=True)
        r.operator("telchar.add_setting", text="Prongs").kind = "PRONGS"
        r.operator("telchar.add_setting", text="Bezel").kind = "BEZEL"
        r.operator("telchar.add_setting", text="Cutter").kind = "CUTTER"
        L.operator("telchar.cut_seats", icon="MOD_BOOLEAN")
        c = L.column(align=True)
        c.label(text="Layouts")
        c.operator("telchar.halo", icon="MESH_CIRCLE")
        c.operator("telchar.eternity", icon="MESH_TORUS")
        c.operator("telchar.pave_curve", icon="CURVE_BEZCURVE")


class TELCHAR_PT_weight(_P, bpy.types.Panel):
    bl_label = "Weight & Stones"
    bl_order = 6

    def draw_header(self, context):
        self.layout.label(text="", icon="SORTSIZE")

    def draw(self, context):
        from .ops import metal_objects, gem_objects, eval_volume
        L = self.layout
        sc = context.scene
        dg = context.evaluated_depsgraph_get()
        mets = metal_objects(sc)
        vol = sum(eval_volume(o, dg) for o in mets) if len(mets) < 40 else 0.0
        st = sc.telchar
        L.prop(st, "weight_metal", text="")
        m = data.METALS[int(st.weight_metal)]
        box = L.box()
        box.label(text=f"{data.grams(vol, m[1]):.2f} g  in {m[0]}", icon="SORTSIZE")
        box.label(text=f"{vol:.1f} mm³ · {len(mets)} metal parts · cast ≈ {data.grams(vol, m[1]) * 1.4:.2f} g")
        gems = gem_objects(sc)
        if gems:
            ct = sum(g.telchar.carats for g in gems)
            box.label(text=f"{len(gems)} stones · {ct:.2f} ct", icon="SHADING_RENDERED")
        L.operator("telchar.spec", icon="TEXT")
        c = L.column(align=True)
        c.label(text="Bench checks")
        r = c.row(align=True)
        r.operator("telchar.check_walls", text="Walls", icon="MOD_THICKNESS")
        r.operator("telchar.check_stones", text="Stones", icon="STICKY_UVS_DISABLE")


class TELCHAR_PT_studio(_P, bpy.types.Panel):
    bl_label = "Render Studio"
    bl_order = 7

    def draw_header(self, context):
        self.layout.label(text="", icon="RESTRICT_RENDER_OFF")

    def draw(self, context):
        L = self.layout
        st = context.scene.telchar
        L.prop(st, "studio")
        L.prop(st, "quality")
        r = L.row(align=True)
        r.operator("telchar.studio", icon="LIGHT_AREA")
        r.operator("telchar.quality", text="", icon="FILE_REFRESH")
        L.operator("telchar.turntable", icon="CON_ROTLIKE")
        L.operator_menu_enum("telchar.metal", "metal", text="Metal for selected", icon="MATERIAL")


class TELCHAR_PT_export(_P, bpy.types.Panel):
    bl_label = "Print & Cast"
    bl_order = 8

    def draw_header(self, context):
        self.layout.label(text="", icon="EXPORT")

    def draw(self, context):
        L = self.layout
        st = context.scene.telchar
        L.prop(st, "shrink")
        L.operator("telchar.export_stl", icon="EXPORT")
        L.operator("telchar.import_stl", icon="IMPORT")
        L.operator("telchar.open_piece", icon="FILE_TICK")


class TELCHAR_MT_add(bpy.types.Menu):
    bl_idname = "TELCHAR_MT_add"
    bl_label = "Telchar"

    def draw(self, context):
        L = self.layout
        L.operator("telchar.open_piece", text="Piece from the app…", icon="FILE_TICK")
        L.separator()
        L.operator("telchar.add_shank", icon="MESH_TORUS")
        L.operator("telchar.add_bangle", text="Bangle", icon="MESH_CIRCLE")
        L.operator("telchar.add_bangle", text="Open cuff", icon="MESH_CIRCLE").cuff = True
        L.operator("telchar.add_bail", icon="LINKED")
        L.operator("telchar.add_post", icon="PINNED")
        L.operator("telchar.chain", icon="LINK_BLEND")
        L.separator()
        L.operator("telchar.add_gem", text="Stone in prongs", icon="SHADING_RENDERED").head = "PRONGS"
        L.operator("telchar.add_gem", text="Stone in bezel", icon="MESH_CYLINDER").head = "BEZEL"
        L.operator("telchar.add_gem", text="Loose stone", icon="MESH_ICOSPHERE").head = "NONE"


def _add_menu(self, context):
    self.layout.menu("TELCHAR_MT_add", icon="SHADERFX")


CLASSES = (TELCHAR_PT_forge, TELCHAR_PT_build, TELCHAR_PT_object, TELCHAR_UL_tiers, TELCHAR_PT_facets,
           TELCHAR_PT_optics, TELCHAR_PT_layout, TELCHAR_PT_weight, TELCHAR_PT_studio, TELCHAR_PT_export,
           TELCHAR_MT_add)


def register():
    for c in CLASSES:
        bpy.utils.register_class(c)
    bpy.types.VIEW3D_MT_add.prepend(_add_menu)


def unregister():
    bpy.types.VIEW3D_MT_add.remove(_add_menu)
    for c in reversed(CLASSES):
        bpy.utils.unregister_class(c)
