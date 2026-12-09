"""Build the Telchar Forge showcase ring and render it.

    python hero.py OUTPUT.png WIDTH HEIGHT SAMPLES [RIG] [--blend FILE]

Runs with Blender's Python module (pip install bpy) or `blender -b -P hero.py -- ...`.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))

import bpy  # noqa: E402
from mathutils import Vector  # noqa: E402
import telchar_forge as T  # noqa: E402

argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
blend = None
if "--blend" in argv:
    i = argv.index("--blend")
    blend = argv[i + 1]
    argv = argv[:i] + argv[i + 2:]
out = argv[0] if argv else "/tmp/telchar_hero.png"
W = int(argv[1]) if len(argv) > 1 else 1600
H = int(argv[2]) if len(argv) > 2 else 1600
S = int(argv[3]) if len(argv) > 3 else 128
RIG = argv[4] if len(argv) > 4 else "FORGE"

try:
    T.register()
except ValueError:
    pass
C = bpy.context
sc = C.scene
for o in list(bpy.data.objects):
    bpy.data.objects.remove(o)
bpy.ops.telchar.setup_scene(skin=False)

bpy.ops.telchar.add_shank(us=6.5, profile="COMFORT")
sh = C.active_object
sh.telchar.width_top, sh.telchar.width_bottom = 2.4, 1.9
sh.telchar.thick_top, sh.telchar.thick_bottom = 1.9, 1.6
sh.telchar.metal = "8"  # platinum
st = sc.telchar
st.preset, st.new_gem, st.new_size = "oval_brilliant", "0", 6.0
bpy.ops.telchar.add_gem(head="PRONGS")
gem = C.active_object
gem.telchar.ratio = 1.38
head = next(o for o in bpy.data.objects if o.telchar.kind == "PRONGS")
head.telchar.prong_style = "DOUBLE"
head.telchar.prongs = 4
head.telchar.prong_d = 0.7
head.telchar.metal = "4"  # 18k yellow claws over a platinum band
bpy.ops.telchar.halo(size=1.2, gap=0.12, offset=0.45, drop=0.35)
for o in bpy.data.objects:
    if o.name.startswith("Halo frame"):
        o.telchar.metal = "8"
bpy.ops.object.select_all(action="DESELECT")
C.view_layer.objects.active = sh
sh.select_set(True)
bpy.ops.telchar.eternity(size=1.4, gap=0.12, coverage=150)

sc.telchar.studio = RIG
sc.telchar.quality = "PREVIEW"
sc.render.resolution_x, sc.render.resolution_y = W, H
bpy.ops.telchar.studio()
cam = sc.camera
c, size = T.studio.subject_bounds(sc)
T.studio.frame_camera(sc, c, size * (1.6 if W > H else 1.0), Vector((0.9, -1.0, 0.55)))
if W > H:
    # put the ring on the right third, leaving room for the title on the left
    cam.data.shift_x = -0.18
sc.render.resolution_x, sc.render.resolution_y, sc.render.resolution_percentage = W, H, 100
sc.cycles.samples = S
sc.render.filepath = out
if blend:
    bpy.ops.wm.save_as_mainfile(filepath=blend)
bpy.ops.render.render(write_still=True)
print("rendered", out)
