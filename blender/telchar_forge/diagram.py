"""Cutting diagram: GemCAD-style top, bottom and side views plus the cutting table, as SVG."""
from math import degrees, acos
from . import facet as F

PAL = ["#5FE3D6", "#FF9A3D", "#E8C46A", "#F08BA0", "#8FA8FF", "#B7E36B", "#D9E2EA", "#FF6B3D", "#2B9F96"]


def _poly(points, fill, stroke="#E8EEF4", op=0.18):
    pts = " ".join(f"{x:.2f},{y:.2f}" for x, y in points)
    return f'<polygon points="{pts}" fill="{fill}" fill-opacity="{op}" stroke="{stroke}" stroke-width="0.8" stroke-linejoin="round"/>'


def _view(bm, tier_l, keep, project, ox, oy, k, depth):
    faces = [f for f in bm.faces if keep(f.normal)]
    faces.sort(key=lambda f: depth(f.calc_center_median()))
    out = []
    for f in faces:
        t = f[tier_l]
        col = "#5A6675" if t < 0 else PAL[t % len(PAL)]
        out.append(_poly([(ox + project(v.co)[0] * k, oy - project(v.co)[1] * k) for v in f.verts], col))
    return "\n".join(out)


def svg(design, bm, title="Telchar facet design", stone=None, size_mm=None):
    tier_l = bm.faces.layers.int.get("tier")
    xs = [v.co.x for v in bm.verts]
    ys = [v.co.y for v in bm.verts]
    zs = [v.co.z for v in bm.verts]
    span = max(max(xs) - min(xs), max(ys) - min(ys), 1e-6)
    k = 200 / span
    W, H = 760, 560 + 22 * max(1, len(design.tiers))
    o = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}" '
         f'font-family="JetBrains Mono, Consolas, monospace">',
         f'<rect width="{W}" height="{H}" fill="#07090D"/>',
         f'<text x="24" y="34" fill="#5FE3D6" font-size="18" letter-spacing="3">TELCHAR · FACET DESIGN</text>',
         f'<text x="24" y="56" fill="#8A97A6" font-size="12">{title}</text>']
    cx = [140, 380, 620]
    cy = 190
    for i, lab in enumerate(("CROWN (TOP)", "PAVILION (BOTTOM)", "PROFILE")):
        o.append(f'<text x="{cx[i]}" y="{cy + 140}" fill="#5A6675" font-size="11" text-anchor="middle">{lab}</text>')
    o.append(_view(bm, tier_l, lambda n: n.z > 1e-4, lambda c: (c.x, c.y), cx[0], cy, k, lambda c: c.z))
    o.append(_view(bm, tier_l, lambda n: n.z < -1e-4, lambda c: (-c.x, c.y), cx[1], cy, k, lambda c: -c.z))
    zmid = (max(zs) + min(zs)) / 2
    o.append(_view(bm, tier_l, lambda n: n.y < -1e-4, lambda c: (c.x, c.z - zmid), cx[2], cy, k, lambda c: -c.y))
    # index wheel ticks for the crown view
    from math import sin, cos, pi
    r = (max(xs) - min(xs)) * k / 2 + 18
    for i in range(0, design.gear, design.gear // 24 or 1):
        a = 2 * pi * i / design.gear
        x1, y1 = cx[0] + sin(a) * r, cy - cos(a) * r
        x2, y2 = cx[0] + sin(a) * (r + (7 if i % (design.gear // 8 or 1) == 0 else 4)), cy - cos(a) * (r + (7 if i % (design.gear // 8 or 1) == 0 else 4))
        o.append(f'<line x1="{x1:.1f}" y1="{y1:.1f}" x2="{x2:.1f}" y2="{y2:.1f}" stroke="#2F4357" stroke-width="1"/>')
        if i % (design.gear // 8 or 1) == 0:
            o.append(f'<text x="{cx[0] + sin(a) * (r + 17):.1f}" y="{cy - cos(a) * (r + 17) + 4:.1f}" fill="#5A6675" font-size="9" text-anchor="middle">{i or design.gear}</text>')
    y = 380
    o.append(f'<text x="24" y="{y}" fill="#E8C46A" font-size="12">TIER</text><text x="250" y="{y}" fill="#E8C46A" font-size="12">ANGLE</text>'
             f'<text x="330" y="{y}" fill="#E8C46A" font-size="12">INDEX ({design.gear} GEAR)</text>')
    y += 8
    o.append(f'<line x1="24" y1="{y}" x2="{W - 24}" y2="{y}" stroke="#223040"/>')
    for i, t in enumerate(design.tiers):
        if not t.enabled:
            continue
        y += 22
        side = {"C": "C", "P": "P", "G": "G"}.get(t.side, "?")
        idx = "table" if t.mode == "TABLE" else ("culet" if t.mode == "CULET" else "-".join(f"{v:g}".zfill(2) for v in F.parse_indices(t.indices, design.gear)))
        o.append(f'<rect x="24" y="{y - 10}" width="10" height="10" fill="{PAL[i % len(PAL)]}"/>'
                 f'<text x="42" y="{y}" fill="#E8EEF4" font-size="12">{side}{i + 1} {t.name}</text>'
                 f'<text x="250" y="{y}" fill="#E8EEF4" font-size="12">{t.angle:.2f}°</text>'
                 f'<text x="330" y="{y}" fill="#8A97A6" font-size="11">{idx[:62]}</text>')
    y += 34
    facts = [f"Shape {design.shape} · L/W {design.ratio:.2f} · table {design.table * 100:.0f}% · girdle {design.girdle * 100:.1f}%",
             f"Crown height {(max(zs) - design.g) / 2 * 100:.1f}% · pavilion depth {(-min(zs) - design.g) / 2 * 100:.1f}% · total depth {(max(zs) - min(zs)) / 2 * 100:.1f}%"]
    if stone:
        facts.append(stone)
    for line in facts:
        o.append(f'<text x="24" y="{y}" fill="#8A97A6" font-size="11">{line}</text>')
        y += 18
    o.append("</svg>")
    return "\n".join(o)


def cutting_text(design):
    lines = [f"TELCHAR FACET DESIGN · {design.shape} · gear {design.gear}",
             f"L/W {design.ratio:.3f}  table {design.table * 100:.1f}%  girdle {design.girdle * 100:.1f}%", ""]
    for i, t in enumerate(design.tiers):
        if not t.enabled:
            continue
        if t.mode == "TABLE":
            lines.append(f"{t.side}{i + 1:<3} {'0.00':>6}°  table")
            continue
        idx = "-".join(f"{v:g}".zfill(2) for v in F.parse_indices(t.indices, design.gear))
        how = {"MEET": f"meet {t.meet_ref.lower()} r{t.meet_r:g}", "DEPTH": f"depth {t.depth:.3f}", "CULET": "culet"}.get(t.mode, "")
        lines.append(f"{t.side}{i + 1:<3} {t.angle:6.2f}°  {idx:<48} {t.name} ({how})")
    return "\n".join(lines)
