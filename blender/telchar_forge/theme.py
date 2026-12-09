"""The Telchar skin for Blender: the same forge palette as the Android app.

Applied by walking the live theme, so it survives theme changes between
Blender versions: anything missing in a given version is skipped.
"""
import bpy

P = {
    "void": "#07090D", "deep": "#0B1016", "panel": "#0F161E", "panel_hi": "#16202B",
    "line": "#223040", "line_hi": "#2F4357", "mith": "#5FE3D6", "mith_dim": "#2B6F69",
    "ember": "#FF9A3D", "gold": "#E8C46A", "silver": "#D9E2EA", "rose": "#F08BA0",
    "text": "#E8EEF4", "muted": "#8A97A6", "faint": "#5A6675", "flame": "#FF6B3D",
}


def c(name, a=1.0):
    h = P[name].lstrip("#")
    return (int(h[0:2], 16) / 255, int(h[2:4], 16) / 255, int(h[4:6], 16) / 255, a)


def _set(obj, attr, val):
    if obj is None or not hasattr(obj, attr):
        return
    try:
        cur = getattr(obj, attr)
        n = len(cur)
        setattr(obj, attr, val[:n])
    except Exception:
        pass


WIDGETS = {
    # widget: (inner, inner_sel, outline, item, text, text_sel)
    "wcol_regular": ("panel_hi", "mith_dim", "line", "mith", "text", "text"),
    "wcol_tool": ("panel_hi", "mith_dim", "line", "mith", "text", "text"),
    "wcol_toolbar_item": ("panel", "mith_dim", "line", "mith", "text", "text"),
    "wcol_radio": ("panel_hi", "mith_dim", "line", "mith", "muted", "text"),
    "wcol_text": ("deep", "panel_hi", "line", "mith", "text", "text"),
    "wcol_option": ("deep", "mith_dim", "line_hi", "mith", "text", "text"),
    "wcol_toggle": ("panel_hi", "mith_dim", "line", "mith", "text", "text"),
    "wcol_num": ("deep", "panel_hi", "line", "mith", "text", "mith"),
    "wcol_numslider": ("deep", "panel_hi", "line", "mith_dim", "text", "text"),
    "wcol_box": ("panel", "panel_hi", "line", "mith", "text", "text"),
    "wcol_menu": ("panel_hi", "panel_hi", "line", "mith", "text", "mith"),
    "wcol_pulldown": ("panel", "panel_hi", "line", "mith", "text", "mith"),
    "wcol_menu_back": ("panel", "panel_hi", "line_hi", "mith", "muted", "text"),
    "wcol_pie_menu": ("panel", "mith_dim", "line_hi", "mith", "text", "text"),
    "wcol_tooltip": ("void", "void", "mith_dim", "mith", "text", "text"),
    "wcol_menu_item": ("panel", "mith_dim", "line", "mith", "text", "text"),
    "wcol_scroll": ("deep", "line_hi", "line", "line_hi", "muted", "text"),
    "wcol_progress": ("deep", "mith_dim", "line", "mith", "text", "text"),
    "wcol_list_item": ("panel", "mith_dim", "line", "mith", "text", "text"),
    "wcol_tab": ("deep", "panel_hi", "line", "mith", "muted", "mith"),
    "wcol_curve": ("deep", "panel_hi", "line", "mith", "text", "text"),
}


def apply(theme=None):
    theme = theme or bpy.context.preferences.themes[0]
    ui = theme.user_interface
    for name, (inner, inner_sel, outline, item, text, text_sel) in WIDGETS.items():
        w = getattr(ui, name, None)
        if w is None:
            continue
        _set(w, "inner", c(inner))
        _set(w, "inner_sel", c(inner_sel))
        _set(w, "outline", c(outline))
        _set(w, "outline_sel", c("mith"))
        _set(w, "item", c(item))
        _set(w, "text", c(text))
        _set(w, "text_sel", c(text_sel))
        for a in ("shadetop", "shadedown"):
            if hasattr(w, a):
                setattr(w, a, 0)
        if hasattr(w, "roundness"):
            w.roundness = 0.25
    _set(getattr(ui, "wcol_state", None), "inner_anim", c("ember", .6))
    _set(getattr(ui, "wcol_state", None), "inner_key", c("gold", .6))
    _set(getattr(ui, "wcol_state", None), "inner_driven", c("rose", .6))

    for attr, col in {
        "widget_emboss": c("void", .5), "editor_border": c("void"), "editor_outline": c("line"),
        "editor_outline_active": c("mith_dim"), "widget_text_cursor": c("ember"),
        "panel_header": c("panel"), "panel_title": c("mith"), "panel_text": c("text"),
        "panel_back": c("deep"), "panel_sub_back": c("panel", .6), "panel_outline": c("line"),
        "panel_active": c("mith_dim"), "link": c("mith"),
        "axis_x": c("flame"), "axis_y": c("mith"), "axis_z": c("gold"),
        "gizmo_hi": c("ember"), "gizmo_primary": c("mith"), "gizmo_secondary": c("gold"),
        "gizmo_view_align": c("silver"), "gizmo_a": c("mith"), "gizmo_b": c("ember"),
        "icon_scene": c("silver"), "icon_collection": c("silver"), "icon_object": c("ember"),
        "icon_object_data": c("mith"), "icon_modifier": c("gold"), "icon_shading": c("rose"),
        "icon_folder": c("gold"), "icon_autokey": c("flame"),
        "transparent_checker_primary": c("panel"), "transparent_checker_secondary": c("deep"),
    }.items():
        _set(ui, attr, col)

    # every editor: background, header, text
    for prop in theme.bl_rna.properties:
        sp = getattr(theme, prop.identifier, None)
        space = getattr(sp, "space", None)
        if space is None:
            continue
        _set(space, "back", c("deep"))
        _set(space, "header", c("panel"))
        _set(space, "header_text", c("text"))
        _set(space, "text", c("text"))
        _set(space, "text_hi", c("mith"))
        _set(space, "button", c("panel"))
        _set(space, "tab_active", c("panel_hi"))
        _set(space, "tab_inactive", c("deep"))
        _set(space, "tab_back", c("void"))
        _set(space, "navigation_bar", c("void"))
        _set(space, "execution_buts", c("void"))
        _set(space, "list", c("deep"))
        _set(space, "list_text", c("muted"))
        _set(space, "list_text_hi", c("mith"))
        pc = getattr(space, "panelcolors", None)
        if pc:
            _set(pc, "header", c("panel"))
            _set(pc, "back", c("deep"))
            _set(pc, "sub_back", c("panel", .6))

    regions = getattr(theme, "regions", None)
    if regions:
        for sub, attrs in (("sidebars", {"back": c("panel", .96), "tab_back": c("void")}),
                           ("asset_shelf", {"back": c("panel", .96), "header_back": c("deep")}),
                           ("channels", {"back": c("panel"), "text": c("text"), "text_selected": c("mith")}),
                           ("scrubbing", {"back": c("void", .9), "text": c("muted"),
                                          "time_marker": c("ember"), "time_marker_selected": c("gold")})):
            r = getattr(regions, sub, None)
            for k, v in attrs.items():
                _set(r, k, v)

    for sp in (getattr(theme, "topbar", None), getattr(theme, "statusbar", None)):
        if sp is not None:
            _set(sp.space, "back", c("void"))
            _set(sp.space, "header", c("void"))

    o = getattr(theme, "outliner", None)
    if o:
        _set(o, "match", c("ember"))
        _set(o, "selected_highlight", c("mith_dim", .5))
        _set(o, "active", c("mith_dim"))
        _set(o, "selected_object", c("gold"))
        _set(o, "active_object", c("ember"))
        _set(o, "row_alternate", c("panel", .35))
    pr = getattr(theme, "properties", None)
    if pr:
        _set(pr, "match", c("ember"))

    v = theme.view_3d
    g = getattr(v.space, "gradients", None)
    if g:
        _set(g, "high_gradient", c("panel"))
        _set(g, "gradient", c("void"))
        for a in ("background_type",):
            if hasattr(g, a):
                try:
                    setattr(g, a, "LINEAR")
                except Exception:
                    pass
        if hasattr(g, "show_grad"):
            g.show_grad = True
    for attr, col in {
        "grid": c("line_hi", .55), "grid_major": c("mith_dim", .6), "wire": c("faint"), "wire_edit": c("muted"),
        "object_selected": c("ember"), "object_active": c("gold"), "camera": c("silver"), "empty": c("mith"),
        "light": c("gold", .3), "vertex": c("muted"), "vertex_select": c("ember"), "edge_select": c("ember"),
        "edge_mode_select": c("ember"), "face": c("void", .1), "face_select": c("ember", .2),
        "face_mode_select": c("ember", .15), "editmesh_active": c("text", .5), "normal": c("mith"),
        "vertex_normal": c("gold"), "split_normal": c("rose"), "view_overlay": c("text"), "transform": c("text"),
        "bevel": c("mith"), "seam": c("flame"), "sharp": c("mith"), "crease": c("rose"),
        "extra_edge_len": c("mith"), "extra_edge_angle": c("gold"), "extra_face_angle": c("rose"),
        "extra_face_area": c("silver"), "clipping_border_3d": c("line"), "camera_passepartout": c("void"),
        "face_front": c("mith", .15), "face_back": c("flame", .25),
    }.items():
        _set(v, attr, col)

    n = getattr(theme, "node_editor", None)
    if n:
        for attr, col in {"node_selected": c("ember"), "node_active": c("gold"), "wire": c("faint"),
                          "wire_select": c("mith"), "grid": c("panel"), "node_backdrop": c("panel_hi", .92),
                          "converter_node": c("mith_dim"), "color_node": c("gold"), "group_node": c("rose"),
                          "shader_node": c("mith_dim"), "geometry_node": c("mith_dim"), "texture_node": c("gold"),
                          "vector_node": c("line_hi"), "input_node": c("flame"), "output_node": c("ember")}.items():
            _set(n, attr, col)
    te = getattr(theme, "text_editor", None)
    if te:
        for attr, col in {"syntax_builtin": c("mith"), "syntax_symbols": c("muted"), "syntax_special": c("gold"),
                          "syntax_preprocessor": c("rose"), "syntax_reserved": c("ember"), "syntax_comment": c("faint"),
                          "syntax_string": c("gold"), "syntax_numbers": c("rose"), "line_numbers": c("faint"),
                          "line_numbers_background": c("void"), "selected_text": c("mith_dim"),
                          "cursor": c("ember"), "current_line": c("panel")}.items():
            _set(te, attr, col)
    return theme


def apply_preferences(prefs=None):
    """Interface settings that suit precise CAD work."""
    prefs = prefs or bpy.context.preferences
    v = prefs.view
    for attr, val in (("show_splash", True), ("show_tooltips_python", False), ("show_statusbar_stats", True),
                      ("show_statusbar_scene_duration", False), ("color_picker_type", "SQUARE_SV")):
        try:
            setattr(v, attr, val)
        except Exception:
            pass
    try:
        prefs.inputs.use_rotate_around_active = True
        prefs.inputs.use_zoom_to_mouse = True
        prefs.inputs.use_auto_perspective = True
        prefs.edit.undo_steps = 64
    except Exception:
        pass
