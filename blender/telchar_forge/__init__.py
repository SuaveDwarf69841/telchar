"""Telchar Forge: jewellery CAD, gem faceting and studio rendering for Blender.

Part of Telchar (github.com/suavedwarf69841/telchar). Pairs with The Forge in the
Android app: both work in millimetres and share the same metals, stones and STL.
"""
bl_info = {
    "name": "Telchar Forge",
    "author": "Telchar",
    "version": (1, 0, 0),
    "blender": (4, 2, 0),
    "location": "3D View > Sidebar > Telchar, and Add > Telchar",
    "description": "Parametric jewellery CAD, GemCAD-style facet design, light return and studio rendering",
    "category": "Mesh",
}

if "bpy" in locals():
    import importlib
    for _m in (data, facet, geom, diagram, optics, theme, studio, stl, props, ops, ui):  # noqa: F821
        importlib.reload(_m)

import bpy  # noqa: E402
from . import data, facet, geom, diagram, optics, theme, studio, stl, props, ops, ui  # noqa: E402,F401


class TelcharPreferences(bpy.types.AddonPreferences):
    bl_idname = __package__

    auto_skin: bpy.props.BoolProperty(name="Apply the Telchar skin when Blender starts", default=False)

    def draw(self, context):
        self.layout.prop(self, "auto_skin")
        self.layout.operator("telchar.apply_theme", icon="BRUSHES_ALL")


def _startup():
    try:
        prefs = bpy.context.preferences.addons[__package__].preferences
        if prefs.auto_skin:
            theme.apply()
    except Exception:
        pass
    return None


def register():
    bpy.utils.register_class(TelcharPreferences)
    props.register()
    for c in ops.CLASSES:
        bpy.utils.register_class(c)
    ui.register()
    bpy.app.timers.register(_startup, first_interval=0.5)


def unregister():
    ui.unregister()
    for c in reversed(ops.CLASSES):
        bpy.utils.unregister_class(c)
    props.unregister()
    bpy.utils.unregister_class(TelcharPreferences)
