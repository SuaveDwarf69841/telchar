"""Write app_template/telchar_forge/startup.blend: a clean millimetre jewellery workspace."""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, ROOT)
import bpy  # noqa: E402
import telchar_forge as T  # noqa: E402

bpy.ops.wm.read_factory_settings(use_empty=False)
try:
    T.register()
except ValueError:
    pass
for o in list(bpy.data.objects):
    bpy.data.objects.remove(o)
sc = bpy.context.scene
sc.name = "Forge"
T.ops.setup_scene(sc)
names = {"Layout": "Forge", "Modeling": "Sculpt & Model", "Shading": "Materials", "Rendering": "Renders"}
drop = {"Animation", "Texture Paint", "UV Editing", "Compositing", "Rigging"}
try:
    bpy.data.batch_remove([ws for ws in bpy.data.workspaces if ws.name in drop])
except Exception as exc:
    print("could not trim workspaces:", exc)
for ws in list(bpy.data.workspaces):
    if ws.name in names:
        ws.name = names[ws.name]
for screen in bpy.data.screens:
    T.ops.setup_views(screen)
# a 3D cursor-centred reference: the US 7 ring circle sits on the grid as a guide
cu = bpy.data.curves.new("Size guide US 7", "CURVE")
cu.dimensions = "3D"
sp = cu.splines.new("NURBS")
from math import cos, sin, tau
r = T.data.us_to_diameter(7) / 2
sp.points.add(7)
for i, p in enumerate(sp.points):
    a = tau * i / 8
    p.co = (sin(a) * r, 0, cos(a) * r, 1)
sp.use_cyclic_u = True
sp.order_u = 4
guide = bpy.data.objects.new("Size guide US 7", cu)
sc.collection.objects.link(guide)
guide.hide_render = True
guide.hide_select = True
out = os.path.join(ROOT, "app_template", "telchar_forge", "startup.blend")
bpy.ops.wm.save_as_mainfile(filepath=out, compress=True)
print("wrote", out, [w.name for w in bpy.data.workspaces])
