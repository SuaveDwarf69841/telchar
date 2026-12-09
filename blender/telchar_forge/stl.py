"""Binary STL in millimetres, byte-compatible with the Telchar app's exporter."""
import struct
import bpy
import bmesh
from mathutils import Matrix, Vector


def write(filepath, objects, depsgraph, scale=1.0, name="telchar"):
    tris = []
    for obj in objects:
        ev = obj.evaluated_get(depsgraph)
        me = ev.to_mesh()
        bm = bmesh.new()
        bm.from_mesh(me)
        ev.to_mesh_clear()
        bm.transform(Matrix.Scale(scale, 4) @ obj.matrix_world)
        bmesh.ops.triangulate(bm, faces=bm.faces[:])
        for f in bm.faces:
            tris.append([v.co.copy() for v in f.verts])
        bm.free()
    with open(filepath, "wb") as fh:
        header = f"Telchar Forge {name} (mm)".encode()[:80].ljust(80, b"\0")
        fh.write(header)
        fh.write(struct.pack("<I", len(tris)))
        for a, b, c in tris:
            n = (b - a).cross(c - a)
            n = n.normalized() if n.length > 0 else n
            fh.write(struct.pack("<12fH", n.x, n.y, n.z, a.x, a.y, a.z, b.x, b.y, b.z, c.x, c.y, c.z, 0))
    return len(tris)


def read(filepath):
    with open(filepath, "rb") as fh:
        raw = fh.read()
    verts, faces = [], []
    index = {}

    def vid(p):
        k = (round(p[0], 5), round(p[1], 5), round(p[2], 5))
        i = index.get(k)
        if i is None:
            i = index[k] = len(verts)
            verts.append(k)
        return i

    ascii_ = raw[:5].lower() == b"solid" and b"facet" in raw[:2048]
    if ascii_:
        cur = []
        for line in raw.decode(errors="ignore").splitlines():
            t = line.split()
            if t and t[0] == "vertex":
                cur.append(vid(tuple(float(x) for x in t[1:4])))
                if len(cur) == 3:
                    faces.append(cur)
                    cur = []
    else:
        n = struct.unpack_from("<I", raw, 80)[0]
        off = 84
        for _ in range(n):
            vals = struct.unpack_from("<12f", raw, off)
            faces.append([vid(vals[3:6]), vid(vals[6:9]), vid(vals[9:12])])
            off += 50
    return verts, faces


def import_object(filepath, collection):
    import os
    verts, faces = read(filepath)
    name = os.path.splitext(os.path.basename(filepath))[0]
    me = bpy.data.meshes.new(name)
    me.from_pydata(verts, [], faces)
    me.validate()
    me.update()
    obj = bpy.data.objects.new(name, me)
    collection.objects.link(obj)
    return obj
