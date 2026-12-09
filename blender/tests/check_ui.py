"""Draw every Telchar panel against a recording layout and check each prop and operator exists.

    python blender/tests/check_ui.py     (with the bpy module)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import bpy  # noqa: E402
import telchar_forge as T  # noqa: E402

errors = []


class OpProps:
    def __init__(self, idname):
        cat, name = idname.split(".")
        self._rna = getattr(getattr(bpy.ops, cat), name).get_rna_type()

    def __setattr__(self, k, v):
        if k.startswith("_"):
            return object.__setattr__(self, k, v)
        if k not in self._rna.properties:
            errors.append(f"operator property {self._rna.identifier}.{k} missing")


class Layout:
    use_property_split = False
    use_property_decorate = False
    enabled = True
    active = True
    alert = False
    scale_y = 1.0

    def _sub(self, *a, **k):
        return Layout()

    row = column = box = split = column_flow = grid_flow = _sub

    def label(self, *a, **k):
        pass

    def separator(self, *a, **k):
        pass

    def prop(self, data, name, *a, **k):
        if data is None or name not in data.bl_rna.properties:
            errors.append(f"prop {getattr(data, 'bl_rna', None) and data.bl_rna.identifier}.{name} missing")

    def operator(self, idname, *a, **k):
        cat, name = idname.split(".")
        if not hasattr(getattr(bpy.ops, cat), name):
            errors.append(f"operator {idname} missing")
            return type("X", (), {"__setattr__": lambda s, k, v: None})()
        try:
            getattr(getattr(bpy.ops, cat), name).get_rna_type()
        except Exception:
            errors.append(f"operator {idname} not registered")
            return type("X", (), {"__setattr__": lambda s, k, v: None})()
        return OpProps(idname)

    def operator_menu_enum(self, idname, prop, *a, **k):
        op = self.operator(idname)
        if isinstance(op, OpProps) and prop not in op._rna.properties:
            errors.append(f"menu enum {idname}.{prop} missing")

    def template_list(self, listtype, _id, data, prop, active_data, active_prop, **k):
        for d, p in ((data, prop), (active_data, active_prop)):
            if p not in d.bl_rna.properties:
                errors.append(f"template_list {p} missing")

    def menu(self, *a, **k):
        pass


class Panel:
    pass


def draw_all(context, label):
    n = 0
    for cls in T.ui.CLASSES:
        if not hasattr(cls, "draw") or not issubclass(cls, bpy.types.Panel):
            continue
        if hasattr(cls, "poll") and not cls.poll(context):
            continue
        p = Panel()
        p.layout = Layout()
        try:
            if hasattr(cls, "draw_header"):
                cls.draw_header(p, context)
            cls.draw(p, context)
            n += 1
        except Exception as exc:
            errors.append(f"{label}: {cls.__name__} raised {exc!r}")
    return n


T.register()
C = bpy.context
for o in list(bpy.data.objects):
    bpy.data.objects.remove(o)
bpy.ops.telchar.setup_scene(skin=False)
drawn = {"empty": draw_all(C, "empty")}
bpy.ops.telchar.add_shank()
sh = C.active_object
drawn["shank"] = draw_all(C, "shank")
bpy.ops.telchar.add_gem(head="PRONGS")
gem = C.active_object
for i in range(len(gem.telchar.tiers)):
    gem.telchar.tier_index = i
    drawn[f"gem tier {i}"] = draw_all(C, f"gem tier {i}")
bpy.ops.telchar.light_return()
drawn["gem traced"] = draw_all(C, "gem traced")
for kind in ("PRONGS", "BEZEL", "CUTTER"):
    bpy.ops.object.select_all(action="DESELECT")
    gem.select_set(True)
    C.view_layer.objects.active = gem
    bpy.ops.telchar.add_setting(kind=kind)
    h = next(o for o in reversed(list(bpy.data.objects)) if o.telchar.kind == kind)
    C.view_layer.objects.active = h
    drawn[kind.lower()] = draw_all(C, kind)
# menus
for cls in T.ui.CLASSES:
    if issubclass(cls, bpy.types.Menu):
        m = Panel()
        m.layout = Layout()
        cls.draw(m, C)
print("panels drawn per state:", drawn)
if errors:
    print("\n".join(sorted(set(errors))))
    sys.exit(1)
print("UI OK")
