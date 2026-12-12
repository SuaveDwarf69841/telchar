"""Materials, lighting rigs, cameras and render presets for jewellery."""
from math import atan, cos, pi, radians, sin, tau
import bpy
from mathutils import Vector
from . import data

COL = "Telchar Studio"


def _inp(node, name, value):
    s = node.inputs.get(name)
    if s is not None:
        try:
            s.default_value = value
        except Exception:
            pass


def _new_mat(name):
    m = bpy.data.materials.get(name) or bpy.data.materials.new(name)
    try:
        m.use_nodes = True
    except Exception:
        pass
    nt = m.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    out.location = (400, 0)
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    nt.links.new(bsdf.outputs[0], out.inputs["Surface"])
    return m, nt, bsdf, out


# Measured-style linear reflectance (F0) and edge tint for each alloy, so metals read true in renders.
PBR = {
    "Sterling silver": ((0.95, 0.94, 0.91), (0.99, 0.98, 0.96)),
    "Fine silver": ((0.97, 0.96, 0.94), (1.0, 0.99, 0.98)),
    "9k yellow": ((0.88, 0.74, 0.52), (0.97, 0.9, 0.78)),
    "14k yellow": ((0.94, 0.77, 0.46), (0.99, 0.91, 0.74)),
    "18k yellow": ((0.98, 0.78, 0.40), (1.0, 0.92, 0.72)),
    "18k rose": ((0.96, 0.67, 0.53), (1.0, 0.86, 0.78)),
    "18k white": ((0.84, 0.83, 0.80), (0.95, 0.95, 0.93)),
    "22k yellow": ((1.0, 0.76, 0.33), (1.0, 0.91, 0.66)),
    "Platinum 950": ((0.70, 0.68, 0.64), (0.9, 0.89, 0.87)),
    "Palladium 950": ((0.73, 0.70, 0.66), (0.9, 0.89, 0.87)),
    "Copper": ((0.96, 0.64, 0.54), (1.0, 0.84, 0.76)),
    "Brass": ((0.91, 0.78, 0.42), (0.99, 0.93, 0.74)),
    "Titanium": ((0.54, 0.50, 0.45), (0.8, 0.78, 0.75)),
}


def metal_material(index, finish="POLISHED"):
    name, dens, base, edge = data.METALS[index]
    mname = f"Telchar · {name} · {finish.title()}"
    m = bpy.data.materials.get(mname)
    if m:
        return m
    m, nt, b, out = _new_mat(mname)
    f0, tint = PBR.get(name, (data.hex_rgb(base), data.hex_rgb(edge)))
    _inp(b, "Base Color", (*f0, 1))
    _inp(b, "Metallic", 1.0)
    _inp(b, "Specular Tint", (*tint, 1))
    rough = {"POLISHED": 0.05, "SATIN": 0.22, "BRUSHED": 0.3, "MATTE": 0.45, "HAMMERED": 0.08}[finish]
    _inp(b, "Roughness", rough)
    if finish == "BRUSHED":
        _inp(b, "Anisotropic", 0.85)
    if finish in ("HAMMERED", "MATTE"):
        tex = nt.nodes.new("ShaderNodeTexVoronoi" if finish == "HAMMERED" else "ShaderNodeTexNoise")
        tex.location = (-500, -300)
        _inp(tex, "Scale", 1.6 if finish == "HAMMERED" else 40.0)
        bump = nt.nodes.new("ShaderNodeBump")
        bump.location = (-200, -300)
        _inp(bump, "Strength", 0.35 if finish == "HAMMERED" else 0.12)
        _inp(bump, "Distance", 0.05)
        nt.links.new(tex.outputs[0] if finish == "MATTE" else tex.outputs["Distance"], bump.inputs["Height"])
        nt.links.new(bump.outputs[0], b.inputs["Normal"])
    m.diffuse_color = (*f0, 1)
    m.metallic = 1.0
    m.roughness = rough
    m["telchar_metal"] = index
    return m


def gem_material(index):
    name, sg, mohs, col, ior, disp, abbe = data.GEMS[index]
    mname = f"Telchar · {name}"
    m = bpy.data.materials.get(mname)
    if m:
        return m
    m, nt, b, out = _new_mat(mname)
    rgb = data.hex_rgb(col)
    tint = tuple(0.65 + 0.35 * c for c in rgb)
    clear = name in ("Diamond", "Moissanite", "Cubic zirconia", "Quartz (clear)")
    _inp(b, "Base Color", (*(tint if not clear else (1, 1, 1)), 1))
    _inp(b, "Roughness", 0.0)
    _inp(b, "IOR", ior)
    _inp(b, "Transmission Weight", 1.0 if name not in ("Opal", "Moonstone") else 0.6)
    if abbe > 0:
        # Cycles takes 1 / Abbe number; doubled a touch so fire reads in a still image
        _inp(b, "Dispersion", 2.0 / abbe)
    if name in ("Opal", "Moonstone"):
        _inp(b, "Subsurface Weight", 0.6)
        _inp(b, "Coat Weight", 1.0)
        _inp(b, "Thin Film Thickness", 380.0)
    if not clear:
        vol = nt.nodes.new("ShaderNodeVolumeAbsorption")
        vol.location = (100, -250)
        _inp(vol, "Color", (*rgb, 1))
        _inp(vol, "Density", 0.35)
        nt.links.new(vol.outputs[0], out.inputs["Volume"])
    for attr, val in (("surface_render_method", "BLENDED"), ("use_raytrace_refraction", True),
                      ("use_screen_refraction", True), ("blend_method", "BLEND")):
        try:
            setattr(m, attr, val)
        except Exception:
            pass
    m.diffuse_color = (*rgb, 0.6)
    m["telchar_gem"] = index
    return m


def cutter_material():
    m = bpy.data.materials.get("Telchar · Cutter")
    if m:
        return m
    m, nt, b, out = _new_mat("Telchar · Cutter")
    _inp(b, "Base Color", (1.0, 0.35, 0.1, 1))
    _inp(b, "Alpha", 0.25)
    m.diffuse_color = (1.0, 0.45, 0.15, 0.3)
    return m


def _assign(obj, mat):
    if obj.type != "MESH":
        return
    obj.data.materials.clear()
    obj.data.materials.append(mat)


def assign_metal(obj, index, finish="POLISHED"):
    _assign(obj, metal_material(index, finish))


def assign_gem(obj, index):
    _assign(obj, gem_material(index))


# ---------------------------------------------------------------- world / lights
def _world(scene, rig):
    w = bpy.data.worlds.get("Telchar " + rig) or bpy.data.worlds.new("Telchar " + rig)
    try:
        w.use_nodes = True
    except Exception:
        pass
    nt = w.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputWorld")
    out.location = (900, 0)
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.location = (700, 0)
    nt.links.new(bg.outputs[0], out.inputs[0])
    tc = nt.nodes.new("ShaderNodeTexCoord")
    tc.location = (-900, 0)
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    sep.location = (-700, 120)
    nt.links.new(tc.outputs["Generated"], sep.inputs[0])
    # vertical gradient: floor, horizon, ceiling
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.location = (-450, 200)
    nt.links.new(sep.outputs["Z"], ramp.inputs[0])
    # strips around the azimuth: a light tent with vertical softboxes
    rad = nt.nodes.new("ShaderNodeTexGradient")
    rad.gradient_type = "RADIAL"
    rad.location = (-450, -100)
    nt.links.new(tc.outputs["Generated"], rad.inputs[0])
    mul = nt.nodes.new("ShaderNodeMath")
    mul.operation = "MULTIPLY"
    mul.location = (-250, -100)
    nt.links.new(rad.outputs[1], mul.inputs[0])
    frac = nt.nodes.new("ShaderNodeMath")
    frac.operation = "FRACT"
    frac.location = (-80, -100)
    nt.links.new(mul.outputs[0], frac.inputs[0])
    strip = nt.nodes.new("ShaderNodeValToRGB")
    strip.location = (80, -100)
    nt.links.new(frac.outputs[0], strip.inputs[0])
    band = nt.nodes.new("ShaderNodeMapRange")
    band.location = (-250, -350)
    nt.links.new(sep.outputs["Z"], band.inputs[0])
    add = nt.nodes.new("ShaderNodeMix")
    add.data_type = "RGBA"
    add.blend_type = "ADD"
    add.location = (500, 100)
    _inp(add, "Factor", 1.0)
    nt.links.new(ramp.outputs[0], add.inputs[6])
    # strips only inside a vertical band above the horizon
    smask = nt.nodes.new("ShaderNodeMix")
    smask.data_type = "RGBA"
    smask.blend_type = "MULTIPLY"
    smask.location = (300, -200)
    _inp(smask, "Factor", 1.0)
    nt.links.new(strip.outputs[0], smask.inputs[6])
    nt.links.new(band.outputs[0], smask.inputs[7])
    nt.links.new(smask.outputs[2], add.inputs[7])
    nt.links.new(add.outputs[2], bg.inputs["Color"])
    # band mask: strips only between z 0.0 and 0.75
    band.inputs[1].default_value = 0.0
    band.inputs[2].default_value = 0.12
    band.inputs[3].default_value = 0.0
    band.inputs[4].default_value = 1.0
    els = ramp.color_ramp.elements
    sels = strip.color_ramp.elements
    strip.color_ramp.interpolation = "EASE"
    if rig == "FORGE":
        mul.inputs[1].default_value = 3.0
        els[0].color = (0.002, 0.003, 0.005, 1)
        els[1].position = 1.0
        els[1].color = (0.25, 0.27, 0.3, 1)
        e = els.new(0.5)
        e.color = (0.01, 0.012, 0.016, 1)
        sels[0].color = (0, 0, 0, 1)
        sels[1].position = 0.5
        sels[1].color = (0, 0, 0, 1)
        for p, c in ((0.08, (0.6, 2.8, 2.6, 1)), (0.12, (0, 0, 0, 1)), (0.42, (2.6, 1.2, 0.3, 1)),
                     (0.47, (0, 0, 0, 1)), (0.7, (3.5, 3.5, 3.6, 1)), (0.8, (0, 0, 0, 1))):
            x = sels.new(p)
            x.color = c
        bg.inputs["Strength"].default_value = 1.0
    elif rig == "CATALOGUE":
        mul.inputs[1].default_value = 4.0
        els[0].color = (0.75, 0.75, 0.75, 1)
        els[1].color = (1.4, 1.4, 1.4, 1)
        sels[0].color = (0, 0, 0, 1)
        sels[1].position = 0.6
        sels[1].color = (0, 0, 0, 1)
        x = sels.new(0.3)
        x.color = (2.5, 2.5, 2.5, 1)
        bg.inputs["Strength"].default_value = 1.0
    else:  # SOFTBOX
        mul.inputs[1].default_value = 4.0
        els[0].color = (0.22, 0.22, 0.24, 1)
        els[1].position = 1.0
        els[1].color = (1.6, 1.6, 1.65, 1)
        e = els.new(0.52)
        e.color = (0.45, 0.45, 0.48, 1)
        sels[0].color = (0, 0, 0, 1)
        sels[1].position = 0.5
        sels[1].color = (0, 0, 0, 1)
        for p, c in ((0.15, (4, 4, 4, 1)), (0.3, (0, 0, 0, 1))):
            x = sels.new(p)
            x.color = c
        bg.inputs["Strength"].default_value = 1.0
    scene.world = w
    return w


def _collection(scene):
    col = bpy.data.collections.get(COL)
    if col is None:
        col = bpy.data.collections.new(COL)
    if col.name not in scene.collection.children:
        scene.collection.children.link(col)
    return col


def _clear_rig(scene):
    col = bpy.data.collections.get(COL)
    if not col:
        return
    for o in list(col.objects):
        if o.get("telchar_rig"):
            bpy.data.objects.remove(o, do_unlink=True)


def _light(col, name, kind, loc, energy, size, color=(1, 1, 1), shape="RECTANGLE", size_y=None, target=Vector()):
    ld = bpy.data.lights.new(name, kind)
    ld.energy = energy
    ld.color = color
    if kind == "AREA":
        ld.shape = shape
        ld.size = size
        ld.size_y = size_y or size
    o = bpy.data.objects.new(name, ld)
    o["telchar_rig"] = True
    o.location = loc
    d = (target - Vector(loc)).normalized()
    o.rotation_euler = d.to_track_quat("-Z", "Y").to_euler()
    col.objects.link(o)
    return o


def subject_bounds(scene):
    objs = [o for o in scene.objects if o.type == "MESH" and o.visible_get() and not o.get("telchar_rig")
            and o.telchar.kind != "CUTTER"]
    if not objs:
        return Vector(), 20.0
    pts = [o.matrix_world @ Vector(c) for o in objs for c in o.bound_box]
    lo = Vector((min(p.x for p in pts), min(p.y for p in pts), min(p.z for p in pts)))
    hi = Vector((max(p.x for p in pts), max(p.y for p in pts), max(p.z for p in pts)))
    return (lo + hi) / 2, max((hi - lo).length, 1.0)


def build_studio(scene, rig="SOFTBOX"):
    _clear_rig(scene)
    col = _collection(scene)
    c, size = subject_bounds(scene)
    _world(scene, rig)
    s = size
    e = s * s  # area lights scale with the square of the subject size in mm
    if rig == "FORGE":
        _light(col, "Key softbox", "AREA", c + Vector((0, -1.2 * s, 2.2 * s)), 9 * e, 2.0 * s, target=c)
        _light(col, "Mithril strip", "AREA", c + Vector((-2 * s, 0.4 * s, 0.6 * s)), 5 * e, 0.25 * s,
               (0.37, 0.9, 0.84), "RECTANGLE", 2.5 * s, target=c)
        _light(col, "Ember rim", "AREA", c + Vector((2 * s, 1.4 * s, 0.4 * s)), 2.2 * e, 0.25 * s,
               (1.0, 0.62, 0.3), "RECTANGLE", 2.5 * s, target=c)
        _light(col, "Top white", "AREA", c + Vector((0.4 * s, 0.2 * s, 2.6 * s)), 6 * e, 1.4 * s, target=c)
    elif rig == "CATALOGUE":
        _light(col, "Top softbox", "AREA", c + Vector((0, 0, 3 * s)), 10 * e, 3 * s, target=c)
        _light(col, "Front fill", "AREA", c + Vector((0, -3 * s, 1 * s)), 4 * e, 2.5 * s, target=c)
    else:
        _light(col, "Key softbox", "AREA", c + Vector((-1.2 * s, -1.5 * s, 2 * s)), 8 * e, 1.6 * s, target=c)
        _light(col, "Strip L", "AREA", c + Vector((-2 * s, 0.5 * s, 0.5 * s)), 5 * e, 0.2 * s, shape="RECTANGLE",
               size_y=2.4 * s, target=c)
        _light(col, "Strip R", "AREA", c + Vector((2 * s, 0.6 * s, 0.6 * s)), 5 * e, 0.2 * s, shape="RECTANGLE",
               size_y=2.4 * s, target=c)
    # seamless floor
    lo_z = c.z - _half_height(scene)
    me = bpy.data.meshes.new("Telchar floor")
    import bmesh
    bm = bmesh.new()
    k = 12 * s
    # seamless sweep: dead flat under the piece, then a quarter-circle cove up to a back wall
    prof = [(-k, 0.0), (-k * 0.3, 0.0), (0.0, 0.0), (k * 0.3, 0.0)]
    rc = k * 0.4
    for i in range(1, 13):
        a = (pi / 2) * i / 12
        prof.append((k * 0.3 + sin(a) * rc, rc - cos(a) * rc))
    prof.append((k * 0.3 + rc, k))
    rows = [[bm.verts.new((x, y, z)) for x in (-k, k)] for y, z in prof]
    for r0, r1 in zip(rows, rows[1:]):
        f = bm.faces.new((r0[0], r0[1], r1[1], r1[0]))
        f.smooth = True
    bm.to_mesh(me)
    bm.free()
    fl = bpy.data.objects.new("Telchar floor", me)
    fl["telchar_rig"] = True
    fl.location = (c.x, c.y, lo_z - 0.01)
    col.objects.link(fl)
    fm, nt, b, out = _new_mat("Telchar · Floor " + rig)
    fcol = {"FORGE": (0.008, 0.01, 0.014, 1), "CATALOGUE": (0.9, 0.9, 0.9, 1), "SOFTBOX": (0.32, 0.33, 0.35, 1)}[rig]
    _inp(b, "Base Color", fcol)
    _inp(b, "Roughness", 0.35 if rig == "FORGE" else 0.8)
    fl.data.materials.append(fm)
    try:
        fl.visible_glossy = rig == "FORGE"
    except Exception:
        pass
    cam = frame_camera(scene, c, size)
    return cam


def _half_height(scene):
    objs = [o for o in scene.objects if o.type == "MESH" and not o.get("telchar_rig") and o.telchar.kind != "CUTTER"]
    if not objs:
        return 10.0
    zs = [(o.matrix_world @ Vector(v)).z for o in objs for v in o.bound_box]
    c, _ = subject_bounds(scene)
    return c.z - min(zs)


def frame_camera(scene, center=None, size=None, direction=Vector((0.55, -1.0, 0.62))):
    if center is None:
        center, size = subject_bounds(scene)
    col = _collection(scene)
    cam = scene.camera if scene.camera and scene.camera.get("telchar_cam") else None
    if cam is None:
        cd = bpy.data.cameras.new("Telchar camera")
        cam = bpy.data.objects.new("Telchar camera", cd)
        cam["telchar_cam"] = True
        col.objects.link(cam)
        scene.camera = cam
    cd = cam.data
    cd.lens = 100
    cd.sensor_width = 36
    from math import tan
    r = scene.render
    aspect = min(1.0, r.resolution_y / r.resolution_x) if r.resolution_x else 1.0
    fov = 2 * atan(18 * aspect / 100)  # the narrower side decides the framing
    dist = size / 2 / tan(fov / 2) * 1.08
    cam.location = center + direction.normalized() * dist
    cam.rotation_euler = (center - cam.location).to_track_quat("-Z", "Y").to_euler()
    cd.clip_start = max(0.1, dist * 0.01)
    cd.clip_end = dist * 50
    cd.dof.use_dof = False
    cd.dof.focus_distance = dist
    cd.dof.aperture_fstop = 11
    return cam


def turntable(scene, frames=120):
    center, size = subject_bounds(scene)
    cam = frame_camera(scene, center, size)
    col = _collection(scene)
    piv = bpy.data.objects.get("Telchar turntable")
    if piv is None:
        piv = bpy.data.objects.new("Telchar turntable", None)
        col.objects.link(piv)
    piv.location = center
    mw = cam.matrix_world.copy()
    cam.parent = piv
    cam.matrix_parent_inverse = piv.matrix_world.inverted()
    cam.matrix_world = mw
    piv.driver_remove("rotation_euler", 2)
    fc = piv.driver_add("rotation_euler", 2)
    fc.driver.expression = f"(frame - {scene.frame_start}) / {frames} * 2 * pi"
    scene.frame_end = scene.frame_start + frames - 1
    return piv


def render_settings(scene, quality="PREVIEW"):
    scene.render.engine = "CYCLES"
    cy = scene.cycles
    try:
        prefs = bpy.context.preferences.addons["cycles"].preferences
        prefs.refresh_devices()
        has_gpu = any(d.type != "CPU" for d in prefs.devices)
        cy.device = "GPU" if has_gpu and prefs.compute_device_type != "NONE" else "CPU"
    except Exception:
        pass
    samples, pct, res = {"DRAFT": (48, 50, 1600), "PREVIEW": (192, 100, 1600), "FINAL": (768, 100, 3000)}[quality]
    cy.samples = samples
    cy.preview_samples = 64
    cy.use_denoising = True
    for attr, val in (("max_bounces", 32), ("diffuse_bounces", 4), ("glossy_bounces", 16),
                      ("transmission_bounces", 32), ("transparent_max_bounces", 16), ("volume_bounces", 2),
                      ("caustics_reflective", True), ("caustics_refractive", True), ("blur_glossy", 0.4),
                      ("sample_clamp_indirect", 20.0), ("use_adaptive_sampling", True)):
        try:
            setattr(cy, attr, val)
        except Exception:
            pass
    r = scene.render
    r.resolution_x = res
    r.resolution_y = res
    r.resolution_percentage = pct
    r.film_transparent = False
    vs = scene.view_settings
    for vt in ("Khronos PBR Neutral", "AgX", "Filmic"):
        try:
            vs.view_transform = vt
            break
        except Exception:
            continue
    try:
        vs.look = "None"
    except Exception:
        pass
