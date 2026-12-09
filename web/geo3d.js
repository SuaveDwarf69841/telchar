/* Telchar Forge 3D geometry. Mirrors Geo3D.kt in the Android app.
   Units are millimetres. The finger axis is Z, the ring lies in the XY plane and its top points to +Y.
   A mesh is { kind: 'metal' | 'gem', color, t: number[] } where t holds 9 numbers per triangle.
   Every mesh is a closed surface so volumes are exact and STL export is watertight. */
(function () {
const G = {};
const TAU = Math.PI * 2;

// ---------- 2D outlines (shared with the 2D forge) ----------
G.outline = function (shape, L, W, n = 32) {
  const pts = [], a = W / 2, b = L / 2;
  if (['round', 'circle', 'oval', 'cabochon'].includes(shape)) { for (let i = 0; i < n; i++) { const t = i / n * TAU; pts.push([a * Math.cos(t), b * Math.sin(t)]); } }
  else if (shape === 'princess' || shape === 'square') pts.push([a, -b], [a, b], [-a, b], [-a, -b]);
  else if (shape === 'emerald') { const c = 0.18 * W; pts.push([a, -b + c], [a, b - c], [a - c, b], [-a + c, b], [-a, b - c], [-a, -b + c], [-a + c, -b], [a - c, -b]); }
  else if (shape === 'cushion') { const r = 0.28 * W; for (const [cx, cy, s] of [[a - r, b - r, 0], [-a + r, b - r, 1], [-a + r, -b + r, 2], [a - r, -b + r, 3]]) for (let i = 0; i < 4; i++) { const t = (s + i / 4) * Math.PI / 2; pts.push([cx + r * Math.cos(t), cy + r * Math.sin(t)]); } }
  else if (shape === 'pear') {
    const r = a, cy = b - r, m = Math.max(6, n / 2 | 0);
    for (let i = 0; i <= m; i++) { const t = i / m * Math.PI; pts.push([r * Math.cos(t), cy + r * Math.sin(t)]); }
    for (let i = 1; i < m; i++) { const t = i / m; pts.push([-r * (1 - t) * (1 - t) * 1.0 - r * 0.95 * 2 * t * (1 - t), cy * (1 - t) * (1 - t) + (cy - (b + cy) * 0.55) * 2 * t * (1 - t) - b * t * t]); }
    pts.push([0, -b]);
    for (let i = m - 1; i >= 1; i--) { const t = i / m; pts.push([r * (1 - t) * (1 - t) + r * 0.95 * 2 * t * (1 - t), cy * (1 - t) * (1 - t) + (cy - (b + cy) * 0.55) * 2 * t * (1 - t) - b * t * t]); }
    pts.reverse(); pts.unshift(pts.pop());
  }
  else if (shape === 'marquise') { const m = n / 2 | 0; for (let i = 0; i < m; i++) { const t = -1 + 2 * i / m; pts.push([a * (1 - t * t), t * b]); } for (let i = 0; i < m; i++) { const t = 1 - 2 * i / m; pts.push([-a * (1 - t * t), t * b]); } }
  else if (shape === 'heart') { for (let i = 0; i < n; i++) { const t = i / n * TAU; const x = 16 * Math.sin(t) ** 3, y = -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)); pts.push([x / 32 * W, (y + 2) / 30 * L]); } pts.reverse(); }
  else if (shape === 'hexagon') for (let i = 0; i < 6; i++) { const t = (i * 60 - 90) * Math.PI / 180; pts.push([a * Math.cos(t), b * Math.sin(t)]); }
  return pts;
};
// offset a closed CCW polygon outward by d (miter, clamped)
G.offset = function (pts, d) {
  const n = pts.length, out = [];
  for (let i = 0; i < n; i++) {
    const p = pts[(i - 1 + n) % n], c = pts[i], q = pts[(i + 1) % n];
    let e1 = [c[0] - p[0], c[1] - p[1]], e2 = [q[0] - c[0], q[1] - c[1]];
    const l1 = Math.hypot(...e1) || 1, l2 = Math.hypot(...e2) || 1;
    const n1 = [e1[1] / l1, -e1[0] / l1], n2 = [e2[1] / l2, -e2[0] / l2];
    let nx = n1[0] + n2[0], ny = n1[1] + n2[1]; const nl = Math.hypot(nx, ny) || 1; nx /= nl; ny /= nl;
    const k = Math.min(2.5, 1 / Math.max(0.4, nx * n1[0] + ny * n1[1]));
    out.push([c[0] + nx * d * k, c[1] + ny * d * k]);
  }
  return out;
};
const signedArea = p => p.reduce((s, a, i) => { const b = p[(i + 1) % p.length]; return s + a[0] * b[1] - b[0] * a[1]; }, 0) / 2;
G.ccw = p => signedArea(p) < 0 ? p.slice().reverse() : p;
G.perimeter = p => p.reduce((s, a, i) => { const b = p[(i + 1) % p.length]; return s + Math.hypot(b[0] - a[0], b[1] - a[1]); }, 0);

// ---------- mesh helpers ----------
function tri(t, a, b, c) { t.push(a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]); }
function quad(t, a, b, c, d) { tri(t, a, b, c); tri(t, a, c, d); }
// connect ring A to ring B (same length, closed loops)
function band(t, A, B) { const n = A.length; for (let i = 0; i < n; i++) { const j = (i + 1) % n; quad(t, A[i], A[j], B[j], B[i]); } }
function fan(t, ring, apex, flip) { const n = ring.length; for (let i = 0; i < n; i++) { const j = (i + 1) % n; flip ? tri(t, apex, ring[j], ring[i]) : tri(t, apex, ring[i], ring[j]); } }
G.volume = function (t) { let v = 0; for (let i = 0; i < t.length; i += 9) v += (t[i] * (t[i + 4] * t[i + 8] - t[i + 5] * t[i + 7]) - t[i + 1] * (t[i + 3] * t[i + 8] - t[i + 5] * t[i + 6]) + t[i + 2] * (t[i + 3] * t[i + 7] - t[i + 4] * t[i + 6])) / 6; return v; };
// make the winding outward (positive volume)
G.orient = function (t) { if (G.volume(t) < 0) for (let i = 0; i < t.length; i += 9) for (let k = 0; k < 3; k++) { const a = t[i + 3 + k]; t[i + 3 + k] = t[i + 6 + k]; t[i + 6 + k] = a; } return t; };
// apply a 3x4 transform [ux,uy,uz, vx,vy,vz, wx,wy,wz, ox,oy,oz]: local x→u, y→v, z→w
G.transform = function (t, m) { const o = new Array(t.length); for (let i = 0; i < t.length; i += 3) { const x = t[i], y = t[i + 1], z = t[i + 2]; o[i] = m[9] + x * m[0] + y * m[3] + z * m[6]; o[i + 1] = m[10] + x * m[1] + y * m[4] + z * m[7]; o[i + 2] = m[11] + x * m[2] + y * m[5] + z * m[8]; } return o; };
// frame that places local +Y along the radial direction at angle ang (in the ring plane) at radius r, local Z along the finger axis
G.radialFrame = function (ang, r, z = 0) { const c = Math.cos(ang), s = Math.sin(ang); return [s, -c, 0, c, s, 0, 0, 0, 1, c * r, s * r, z]; };

// cylinder / capsule between two points
G.rod = function (a, b, r, n = 8, capTop = true) {
  const t = [], d = [b[0] - a[0], b[1] - a[1], b[2] - a[2]], L = Math.hypot(...d) || 1, w = d.map(x => x / L);
  let u = Math.abs(w[1]) < 0.9 ? [0, 1, 0] : [1, 0, 0];
  u = [w[1] * u[2] - w[2] * u[1], w[2] * u[0] - w[0] * u[2], w[0] * u[1] - w[1] * u[0]]; const ul = Math.hypot(...u); u = u.map(x => x / ul);
  const v = [w[1] * u[2] - w[2] * u[1], w[2] * u[0] - w[0] * u[2], w[0] * u[1] - w[1] * u[0]];
  const ring = (p, rr) => Array.from({ length: n }, (_, i) => { const th = i / n * TAU, c = Math.cos(th) * rr, s = Math.sin(th) * rr; return [p[0] + u[0] * c + v[0] * s, p[1] + u[1] * c + v[1] * s, p[2] + u[2] * c + v[2] * s]; });
  const A = ring(a, r), B = ring(b, r);
  band(t, A, B); fan(t, A, a, true);
  if (capTop) { const m = [b[0] + w[0] * r * 0.6, b[1] + w[1] * r * 0.6, b[2] + w[2] * r * 0.6], C = ring([b[0] + w[0] * r * 0.35, b[1] + w[1] * r * 0.35, b[2] + w[2] * r * 0.35], r * 0.75); band(t, B, C); fan(t, C, m); }
  else fan(t, B, b);
  return G.orient(t);
};
G.sphere = function (c, r, n = 8) {
  const t = [], rings = [];
  for (let i = 1; i < n; i++) { const ph = i / n * Math.PI, y = Math.cos(ph) * r, rr = Math.sin(ph) * r; rings.push(Array.from({ length: n * 2 }, (_, k) => { const th = k / (n * 2) * TAU; return [c[0] + Math.cos(th) * rr, c[1] + y, c[2] + Math.sin(th) * rr]; })); }
  fan(t, rings[0], [c[0], c[1] + r, c[2]], true);
  for (let i = 0; i < rings.length - 1; i++) band(t, rings[i], rings[i + 1]);
  fan(t, rings[rings.length - 1], [c[0], c[1] - r, c[2]]);
  return G.orient(t);
};
// prism from a 2D outline (in XZ) between heights y0 and y1, optionally a hollow ring (inner outline)
G.extrude = function (outer, y0, y1, inner) {
  const t = [], o0 = outer.map(p => [p[0], y0, p[1]]), o1 = outer.map(p => [p[0], y1, p[1]]);
  band(t, o0, o1);
  if (inner) { const i0 = inner.map(p => [p[0], y0, p[1]]), i1 = inner.map(p => [p[0], y1, p[1]]); band(t, i1, i0); band(t, o1, i1); band(t, i0, o0); }
  else { const c0 = centroid(outer); fan(t, o1, [c0[0], y1, c0[1]], true); fan(t, o0, [c0[0], y0, c0[1]]); }
  return G.orient(t);
};
const centroid = p => [p.reduce((s, a) => s + a[0], 0) / p.length, p.reduce((s, a) => s + a[1], 0) / p.length];

// ---------- gems: local coords, girdle centred at origin, table facing +Y, outline in XZ ----------
G.CUTS = { // width ratio, crown height, pavilion depth (fractions of width), table ratio
  round: [1, 0.162, 0.431, 0.56], oval: [0.72, 0.15, 0.43, 0.55], princess: [1, 0.11, 0.62, 0.7], emerald: [0.72, 0.12, 0.43, 0.62],
  cushion: [0.9, 0.16, 0.45, 0.55], pear: [0.62, 0.15, 0.43, 0.55], marquise: [0.5, 0.15, 0.43, 0.5], heart: [0.95, 0.14, 0.45, 0.52], cabochon: [0.75, 0.45, 0.06, 0] };
G.gemDims = (cut, L) => { const [wr, ch, pd] = G.CUTS[cut] || G.CUTS.round; const W = L * wr; return { L, W, crown: W * ch, pav: W * pd, girdle: W * 0.015 }; };
G.gem = function (cut, L) {
  const c = G.CUTS[cut] || G.CUTS.round, d = G.gemDims(cut, L), t = [];
  const base = G.ccw(G.outline(cut === 'cabochon' ? 'oval' : cut, L, d.W, cut === 'round' ? 24 : 32));
  const ring = (s, y) => base.map(p => [p[0] * s, y, p[1] * s]);
  const top = ring(1, d.girdle), bot = ring(1, -d.girdle);
  band(t, bot, top);
  if (cut === 'cabochon') {
    let prev = top; for (let i = 1; i <= 5; i++) { const a = i / 6 * Math.PI / 2, r = ring(Math.cos(a), d.girdle + Math.sin(a) * d.crown); band(t, prev, r); prev = r; }
    fan(t, prev, [0, d.girdle + d.crown, 0], true); fan(t, bot, [0, -d.girdle - d.pav, 0]);
    return { kind: 'gem', t: G.orient(t), dims: d };
  }
  if (cut === 'emerald' || cut === 'princess') {
    const steps = cut === 'emerald' ? [[0.9, 0.45], [0.78, 0.8], [c[3], 1]] : [[c[3], 1]];
    let prev = top; for (const [s, h] of steps) { const r = ring(s, d.girdle + d.crown * h); band(t, prev, r); prev = r; }
    fan(t, prev, [0, d.girdle + d.crown, 0], true);
    prev = bot; for (const [s, h] of [[0.66, 0.33], [0.33, 0.66]]) { const r = ring(s, -d.girdle - d.pav * h); band(t, r, prev); prev = r; }
    fan(t, prev, [0, -d.girdle - d.pav, 0]);
  } else {
    // brilliant: star ring between table and girdle, then pavilion mains
    const star = base.map((p, i) => { const s = i % 2 ? 0.82 : 0.76; return [p[0] * s, d.girdle + d.crown * 0.55, p[1] * s]; });
    const table = ring(c[3], d.girdle + d.crown);
    band(t, star, top); band(t, table, star);
    fan(t, table, [0, d.girdle + d.crown, 0], true);
    const pm = base.map((p, i) => { const s = i % 2 ? 0.5 : 0.42; return [p[0] * s, -d.girdle - d.pav * 0.55, p[1] * s]; });
    band(t, bot, pm); fan(t, pm, [0, -d.girdle - d.pav, 0]);
  }
  return { kind: 'gem', t: G.orient(t), dims: d };
};

// ---------- ring shank ----------
G.PROFILES = {
  flat: Array.from({ length: 16 }, (_, i) => { const k = i / 4 | 0, f = (i % 4) / 3, r = 0.14, cs = [[1 - r, 0.5 - r * 0.5, 0], [r, 0.5 - r * 0.5, 1], [r, -0.5 + r * 0.5, 2], [1 - r, -0.5 + r * 0.5, 3]][k]; const a = (cs[2] + f) * Math.PI / 2; return [cs[0] + r * Math.cos(a), cs[1] + r * 0.5 * Math.sin(a)]; }),
  'D-shape': [...Array.from({ length: 13 }, (_, i) => { const a = i / 12 * Math.PI; return [0.06 + 0.94 * Math.sin(a), 0.5 * Math.cos(a)]; }), [0, -0.47], [0, 0.47]],
  comfort: [...Array.from({ length: 13 }, (_, i) => { const a = i / 12 * Math.PI; return [0.25 + 0.75 * Math.sin(a), 0.5 * Math.cos(a)]; }), ...Array.from({ length: 7 }, (_, i) => { const v = -0.45 + i / 6 * 0.9; return [0.18 * (1 - (v / 0.45) ** 2), v]; })],
  knife: [[0.1, 0.5], [0.55, 0.25], [1, 0], [0.55, -0.25], [0.1, -0.5], [0, -0.4], [0, 0.4]],
  'court heavy': [...Array.from({ length: 13 }, (_, i) => { const a = i / 12 * Math.PI; return [0.3 + 0.7 * Math.sin(a), 0.5 * Math.cos(a)]; }), ...Array.from({ length: 7 }, (_, i) => { const v = -0.45 + i / 6 * 0.9; return [0.3 * (1 - (v / 0.45) ** 2), v]; })]
};
G.ringId = us => 11.63 + 0.8128 * us;
// profile points are (u, v): u = 0 at the finger, 1 at the outside; v across the band width from -0.5 to 0.5
G.shank = function (D, segs = 96) {
  const id = G.ringId(D.us), rin = id / 2, prof = G.ccw(G.PROFILES[D.profile] || G.PROFILES['D-shape']), rings = [];
  for (let i = 0; i < segs; i++) {
    const ang = Math.PI / 2 + i / segs * TAU, s = (1 - Math.cos(ang - Math.PI / 2)) / 2; // 0 at top, 1 at bottom
    const W = D.wTop + (D.wBot - D.wTop) * s, T = D.tTop + (D.tBot - D.tTop) * s, c = Math.cos(ang), sn = Math.sin(ang);
    rings.push(prof.map(([u, v]) => { const r = rin + u * T; return [c * r, sn * r, v * W]; }));
  }
  const t = []; for (let i = 0; i < segs; i++) band(t, rings[i], rings[(i + 1) % segs]);
  return G.orient(t);
};

// ---------- heads ----------
// returns metal meshes for a setting around a gem whose girdle centre is at local origin, table up; base at y = baseY
G.head = function (kind, cut, L, baseY, opt = {}) {
  const d = G.gemDims(cut, L), out = [], base = G.ccw(G.outline(cut === 'cabochon' ? 'oval' : cut, L, d.W, 32));
  if (kind === 'bezel') {
    const wall = opt.wall ?? 0.5, inner = G.offset(base, 0.05), outer = G.offset(base, 0.05 + wall);
    out.push(G.extrude(outer, baseY, d.girdle + Math.max(0.35, d.crown * (cut === 'cabochon' ? 0.4 : 0.3)), inner));
    out.push(G.extrude(inner, baseY, Math.min(-d.pav - 0.1, baseY + 0.5)));
  } else if (kind.startsWith('prong') || kind === 'basket') {
    const n = kind === 'prong4' || (kind === 'basket' && opt.prongs === 4) ? 4 : 6, pd = opt.prongD ?? Math.min(1.4, Math.max(0.7, d.W * 0.13));
    const corners = cornerPoints(base, n, cut);
    for (const [x, z, nx, nz] of corners) {
      const tip = [x + nx * pd * 0.25, d.girdle + d.crown * 0.45, z + nz * pd * 0.25];
      const mid = [x * 0.9 + nx * pd * 0.55, -d.pav * 0.35, z * 0.9 + nz * pd * 0.55];
      const foot = [x * 0.45, baseY, z * 0.45];
      out.push(G.rod(foot, mid, pd / 2, 8, false), G.rod(mid, tip, pd / 2, 8, true));
    }
    if (kind === 'basket') {
      for (const [h, s] of [[-d.pav * 0.3, 0.95], [-d.pav * 0.75, 0.6]]) out.push(G.extrude(G.offset(base.map(p => [p[0] * s, p[1] * s]), pd * 0.45), h - pd * 0.3, h + pd * 0.3, G.offset(base.map(p => [p[0] * s, p[1] * s]), -pd * 0.15)));
    }
  }
  return out;
};
function cornerPoints(base, n, cut) {
  const res = [], m = base.length;
  if (cut === 'princess') { for (const p of base) { const l = Math.hypot(p[0], p[1]) || 1; res.push([p[0], p[1], p[0] / l, p[1] / l]); } return res; }
  if (cut === 'emerald') {
    for (let i = 0; i < m; i++) { const a = base[i], b = base[(i + 1) % m], dx = b[0] - a[0], dz = b[1] - a[1];
      if (Math.abs(dx) > 1e-6 && Math.abs(dz) > 1e-6) { const x = (a[0] + b[0]) / 2, z = (a[1] + b[1]) / 2, l = Math.hypot(dx, dz); res.push([x, z, dz / l, -dx / l]); } }
    return res;
  }
  const P = G.perimeter(base), segs = base.map((a, i) => { const b = base[(i + 1) % m]; return [a, b, Math.hypot(b[0] - a[0], b[1] - a[1])]; });
  const offset = cut === 'pear' || cut === 'marquise' || cut === 'heart' ? 0 : (n === 4 ? 0.125 : 1 / 12);
  for (let k = 0; k < n; k++) {
    let d = ((k / n + offset) % 1) * P, i = 0; while (i < segs.length - 1 && d > segs[i][2]) { d -= segs[i][2]; i++; }
    const [a, b, l] = segs[i], f = l ? d / l : 0, x = a[0] + (b[0] - a[0]) * f, z = a[1] + (b[1] - a[1]) * f;
    const ex = b[0] - a[0], ez = b[1] - a[1], el = Math.hypot(ex, ez) || 1;
    res.push([x, z, ez / el, -ex / el]);
  }
  return res;
}

// ---------- full ring assembly ----------
G.buildRing = function (D) {
  const meshes = [], gems = [];
  const id = G.ringId(D.us), rTopOut = id / 2 + D.tTop;
  meshes.push({ kind: 'metal', part: 'Shank', t: G.shank(D) });
  if (D.cut !== 'none' && D.head !== 'none') {
    const g = G.gem(D.cut, D.stoneMm), d = g.dims;
    const lift = D.head === 'bezel' ? d.pav + 0.3 : Math.max(d.pav + 0.4, D.setH);
    const frame = G.radialFrame(Math.PI / 2, rTopOut + lift);
    // the gem outline's length runs along local Z, which the frame maps to the finger axis (north-south setting)
    gems.push({ kind: 'gem', part: 'Centre stone', t: G.transform(g.t, frame), dims: d });
    for (const m of G.head(D.head, D.cut, D.stoneMm, -lift - 0.4, { prongD: D.prongD || undefined })) meshes.push({ kind: 'metal', part: 'Head', t: G.transform(m, frame) });
  }
  return { meshes, gems };
};

// ---------- STL ----------
G.stlAscii = function (meshes, name = 'telchar') {
  const lines = [`solid ${name}`];
  for (const m of meshes) { const t = m.t; for (let i = 0; i < t.length; i += 9) {
    const ux = t[i + 3] - t[i], uy = t[i + 4] - t[i + 1], uz = t[i + 5] - t[i + 2], vx = t[i + 6] - t[i], vy = t[i + 7] - t[i + 1], vz = t[i + 8] - t[i + 2];
    let nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx; const l = Math.hypot(nx, ny, nz) || 1;
    lines.push(` facet normal ${(nx / l).toFixed(5)} ${(ny / l).toFixed(5)} ${(nz / l).toFixed(5)}`, '  outer loop', `   vertex ${t[i].toFixed(4)} ${t[i + 1].toFixed(4)} ${t[i + 2].toFixed(4)}`, `   vertex ${t[i + 3].toFixed(4)} ${t[i + 4].toFixed(4)} ${t[i + 5].toFixed(4)}`, `   vertex ${t[i + 6].toFixed(4)} ${t[i + 7].toFixed(4)} ${t[i + 8].toFixed(4)}`, '  endloop', ' endfacet'); } }
  lines.push(`endsolid ${name}`); return lines.join('\n');
};

window.TelcharGeo = G;
})();
