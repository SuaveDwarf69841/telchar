"""Telchar Forge application template.

File > New > Telchar Forge opens Blender as a jewellery CAD: millimetre scene,
the Telchar skin, render studio defaults and the Telchar Forge add-on enabled.
"""
import bpy
from bpy.app.handlers import persistent

_MODULES = ("bl_ext.user_default.telchar_forge", "bl_ext.blender_org.telchar_forge", "telchar_forge")


def _enable_addon():
    import addon_utils
    for mod in _MODULES:
        try:
            if addon_utils.check(mod)[1]:
                return mod
            m = addon_utils.enable(mod, default_set=True, persistent=True)
            if m:
                return mod
        except Exception:
            continue
    return None


@persistent
def _on_load(_):
    mod = _enable_addon()
    if mod:
        try:
            import importlib
            pkg = importlib.import_module(mod)
            pkg.theme.apply()
            pkg.theme.apply_preferences()
            for sc in bpy.data.scenes:
                if sc.unit_settings.length_unit != "MILLIMETERS":
                    pkg.ops.setup_scene(sc)
        except Exception as exc:
            print("Telchar Forge template:", exc)


def register():
    bpy.app.handlers.load_post.append(_on_load)
    bpy.app.timers.register(lambda: _on_load(None), first_interval=0.1)


def unregister():
    if _on_load in bpy.app.handlers.load_post:
        bpy.app.handlers.load_post.remove(_on_load)
