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
// swept tube along a polyline with a radius per point; frames are parallel-transported so the tube never twists
G.tube = function (pts, radii, n = 10) {
  const t = [], m = pts.length, norm = a => { const l = Math.hypot(...a) || 1; return a.map(x => x / l); };
  const cr = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
  const tan = pts.map((p, i) => norm(pts[Math.min(m - 1, i + 1)].map((x, k) => x - pts[Math.max(0, i - 1)][k])));
  let u = norm(cr(tan[0], Math.abs(tan[0][1]) < 0.9 ? [0, 1, 0] : [1, 0, 0]));
  const rings = [];
  for (let i = 0; i < m; i++) {
    const w = tan[i], dp = u[0] * w[0] + u[1] * w[1] + u[2] * w[2];
    u = norm(u.map((x, k) => x - dp * w[k])); const v = cr(w, u), r = radii[i];
    rings.push(Array.from({ length: n }, (_, j) => { const th = j / n * TAU, c = Math.cos(th) * r, s = Math.sin(th) * r; return [0, 1, 2].map(k => pts[i][k] + u[k] * c + v[k] * s); }));
  }
  for (let i = 0; i < m - 1; i++) band(t, rings[i], rings[i + 1]);
  fan(t, rings[0], pts[0], true);
  const e = pts[m - 1], w = tan[m - 1], r = radii[m - 1], tip = [0, 1, 2].map(k => e[k] + w[k] * r * 0.7);
  fan(t, rings[m - 1], tip);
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
G.gem = function (cut, L, detail) {
  const c = G.CUTS[cut] || G.CUTS.round, d = G.gemDims(cut, L), t = [];
  const base = G.ccw(G.outline(cut === 'cabochon' ? 'oval' : cut, L, d.W, detail || (cut === 'round' ? 24 : 32)));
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
G.shank = function (D, segs = 96, opt = {}) {
  // opt.idMm overrides the ring size (bangles); opt.gapDeg opens the band at the bottom (cuffs)
  const rin = (opt.idMm || G.ringId(D.us)) / 2, prof = G.ccw(G.PROFILES[D.profile] || G.PROFILES['D-shape']), rings = [];
  const gap = (opt.gapDeg || 0) * Math.PI / 180, open = gap > 0, a0 = open ? -Math.PI / 2 + gap / 2 : Math.PI / 2, span = TAU - gap;
  const m = open ? segs + 1 : segs;
  for (let i = 0; i < m; i++) {
    const ang = a0 + i / segs * span, s = (1 - Math.cos(ang - Math.PI / 2)) / 2; // 0 at top, 1 at bottom
    const W = D.wTop + (D.wBot - D.wTop) * s, T = D.tTop + (D.tBot - D.tTop) * s, c = Math.cos(ang), sn = Math.sin(ang);
    rings.push(prof.map(([u, v]) => { const r = rin + u * T; return [c * r, sn * r, v * W]; }));
  }
  const t = []; for (let i = 0; i < m - 1; i++) band(t, rings[i], rings[i + 1]);
  if (open) { const cen = r => r.reduce((a, p) => [a[0] + p[0] / r.length, a[1] + p[1] / r.length, a[2] + p[2] / r.length], [0, 0, 0]); fan(t, rings[0], cen(rings[0]), true); fan(t, rings[m - 1], cen(rings[m - 1])); }
  else band(t, rings[m - 1], rings[0]);
  return G.orient(t);
};

// ---------- heads ----------
// returns metal meshes for a setting around a gem whose girdle centre is at local origin, table up; base at y = baseY
G.head = function (kind, cut, L, baseY, opt = {}) {
  const d = G.gemDims(cut, L), out = [], base = G.ccw(G.outline(cut === 'cabochon' ? 'oval' : cut, L, d.W, 32));
  if (kind === 'bezel') {
    const wall = opt.wall ?? 0.5, inner = G.offset(base, 0.05), outer = G.offset(base, 0.05 + wall);
    // seat the cup: drop its base until the edges across the band reach the metal (never through the finger hole)
    let by = baseY;
    if (opt.seat) { const c = opt.seat(0, 0, 0), e = opt.seat(Math.max(...outer.map(p => Math.abs(p[0]))), 0, 0); by = Math.min(c[1], Math.max(e[1], c[1] - opt.seatDepth)); }
    out.push(G.extrude(outer, by, d.girdle + Math.max(0.35, d.crown * (cut === 'cabochon' ? 0.4 : 0.3)), inner));
    out.push(G.extrude(inner, by, Math.min(-d.pav - 0.1, by + 0.5)));
  } else if (kind.startsWith('prong') || kind.startsWith('basket')) {
    const n = kind === 'prong4' || kind === 'basket4' ? 4 : 6, pd = opt.prongD ?? Math.min(1.4, Math.max(0.7, d.W * 0.13));
    const corners = cornerPoints(base, n, cut);
    for (const [x, z, nx, nz] of corners) {
      const tip = [x + nx * pd * 0.25, d.girdle + d.crown * 0.45, z + nz * pd * 0.25];
      const mid = [x * 0.9 + nx * pd * 0.55, -d.pav * 0.35, z * 0.9 + nz * pd * 0.55];
      const foot = opt.seat ? opt.seat(x * 0.45, z * 0.45, pd) : [x * 0.45, baseY, z * 0.45];
      out.push(G.rod(foot, mid, pd / 2, 8, false), G.rod(mid, tip, pd / 2, 8, true));
    }
    if (kind.startsWith('basket')) {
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

// ---------- accent stones ----------
G.resample = function (pts, n) {
  const m = pts.length, lens = pts.map((a, i) => { const b = pts[(i + 1) % m]; return Math.hypot(b[0] - a[0], b[1] - a[1]); });
  const P = lens.reduce((a, b) => a + b, 0), out = [];
  let si = 0, acc = 0;
  for (let k = 0; k < n; k++) {
    const d = k * P / n;
    while (si < m - 1 && acc + lens[si] < d) { acc += lens[si]; si++; }
    const a = pts[si], b = pts[(si + 1) % m], f = lens[si] ? (d - acc) / lens[si] : 0;
    out.push([a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f]);
  }
  return out;
};
const cat = arrs => { const o = []; for (const a of arrs) for (let i = 0; i < a.length; i++) o.push(a[i]); return o; };
const translate = (t, x, y, z) => G.transform(t, [1, 0, 0, 0, 1, 0, 0, 0, 1, x, y, z]);
// outer surface height of a profile (0..1) at v across the band (-0.5..0.5)
G.surf = function (profile, v) {
  const e = Math.sqrt(Math.max(0, 1 - 4 * v * v));
  return profile === 'flat' ? 1 : profile === 'knife' ? Math.max(0.1, 1 - Math.abs(v) * 1.8) : profile === 'comfort' ? 0.25 + 0.75 * e : profile === 'court heavy' ? 0.3 + 0.7 * e : 0.06 + 0.94 * e;
};
G.shankAt = (D, ang) => { const s = (1 - Math.cos(ang - Math.PI / 2)) / 2; return { W: D.wTop + (D.wBot - D.wTop) * s, T: D.tTop + (D.tBot - D.tTop) * s }; };
// a run of round melee along the outside of the shank between angles a0 < a1, with shared beads
G.paveRun = function (D, a0, a1, m, opt = {}) {
  const rin = G.ringId(D.us) / 2, gap = opt.gap ?? 0.2, pitch = m + gap, md = G.gemDims('round', m);
  let wMin = Infinity; for (let k = 0; k <= 8; k++) wMin = Math.min(wMin, G.shankAt(D, a0 + (a1 - a0) * k / 8).W);
  const fit = Math.max(0, Math.min(3, Math.floor((wMin - 0.5) / pitch)));
  const rows = opt.rows || fit;
  if (!rows) return { gems: [], metal: [], count: 0, rows: 0, fit, seat: 0, places: [] };
  const rMid = rin + G.shankAt(D, (a0 + a1) / 2).T;
  let count = Math.floor((a1 - a0) * rMid / pitch) + (opt.full ? 0 : 1);
  if (count < 1) return { gems: [], metal: [], count: 0, rows, fit, seat: 0, places: [] };
  const dA = opt.full ? (a1 - a0) / count : pitch / rMid, start = opt.full ? a0 : (a0 + a1) / 2 - dA * (count - 1) / 2;
  const tmpl = G.gem('round', m, 12).t, gv = G.volume(tmpl), gems = [], metal = [], places = [];
  const br = Math.max(0.2, m * 0.2);
  for (let i = 0; i < count; i++) {
    const ang = start + i * dA, { W, T } = G.shankAt(D, ang);
    for (let j = 0; j < rows; j++) {
      const z = (j - (rows - 1) / 2) * pitch, sh = G.surf(D.profile, z / W) * T, r = rin + sh - md.girdle - 0.05;
      gems.push(G.transform(tmpl, G.radialFrame(ang, r, z)));
      // floor: metal left between the culet and the inside of the band
      places.push({ c: [Math.cos(ang) * r, Math.sin(ang) * r, z], u: [Math.sin(ang), -Math.cos(ang), 0], a: m / 2, b: m / 2, pad: 0, part: opt.part || 'Pavé melee', floor: sh - (2 * md.girdle + 0.05 + md.pav), inner: [Math.cos(ang) * rin, Math.sin(ang) * rin, z] });
    }
  }
  // shared prongs: one between each pair of neighbouring stones, either side of the row and between rows,
  // sized so the bead overlaps both girdles and sitting at girdle height so it actually grips the stones
  for (let i = 0; i <= count - (opt.full ? 1 : 0); i++) {
    const ang = start + (i - 0.5) * dA, { W, T } = G.shankAt(D, ang);
    for (let j = 0; j <= rows; j++) {
      const zIn = (j - rows / 2) * pitch, edge = j === 0 || j === rows;
      const z = edge ? zIn - Math.sign(zIn || 1) * (pitch / 2 - m * 0.33) : zIn;
      const rowZ = Math.max(-(rows - 1) / 2, Math.min((rows - 1) / 2, Math.round(z / pitch + (rows - 1) / 2) - (rows - 1) / 2)) * pitch;
      const shS = G.surf(D.profile, rowZ / W) * T, rg = rin + shS - md.girdle - 0.05, t = dA * rg / 2;
      const reach = Math.hypot(t, z - rowZ) - m / 2, bri = Math.max(br, reach + 0.12);
      const r = rg + md.girdle + bri * 0.35;
      metal.push(G.sphere([Math.cos(ang) * r, Math.sin(ang) * r, z], bri, 6));
      // a short post ties the bead down into the band
      const rb = rin + G.surf(D.profile, Math.max(-0.48, Math.min(0.48, z / W))) * T - 0.3;
      if (r - bri * 0.5 > rb) metal.push(G.rod([Math.cos(ang) * rb, Math.sin(ang) * rb, z], [Math.cos(ang) * r, Math.sin(ang) * r, z], bri * 0.75, 6, false));
    }
  }
  return { gems: cat(gems), metal: cat(metal), count: count * rows, rows, fit, seat: count * rows * gv * 0.7, tmplVol: gv, places };
};
// a halo of melee around the centre stone, in the head's local frame (girdle at origin, table up)
G.halo = function (cut, L, m, pd, baseY, seat) {
  const d = G.gemDims(cut, L), md = G.gemDims('round', m);
  const base = G.ccw(G.outline(cut === 'cabochon' ? 'oval' : cut, L, d.W, 48));
  const path = G.offset(base, pd * 0.6 + 0.25 + m / 2), P = G.perimeter(path), pitch = m + 0.2, n = Math.max(8, Math.floor(P / pitch));
  const pts = G.resample(path, n), mids = G.resample(path, 2 * n), hy = -0.1 - md.girdle;
  const tmpl = G.gem('round', m, 12).t, gems = pts.map(p => translate(tmpl, p[0], hy, p[1]));
  const metal = [G.extrude(G.offset(path, m / 2 + 0.2), hy - md.pav - 0.25, hy - md.girdle, G.offset(path, -(m / 2 + 0.2)))];
  const br = Math.max(0.2, m * 0.2);
  for (let k = 1; k < 2 * n; k += 2) {
    const a = mids[(k - 1 + 2 * n) % (2 * n)], b = mids[(k + 1) % (2 * n)], c = mids[k], tx = b[0] - a[0], tz = b[1] - a[1], tl = Math.hypot(tx, tz) || 1, nx = tz / tl, nz = -tx / tl;
    for (const s of [1, -1]) metal.push(G.sphere([c[0] + nx * s * m / 2, hy + md.girdle + br * 0.2, c[1] + nz * s * m / 2], br, 4));
  }
  const s8 = G.resample(path, 8);
  for (const p of [s8[1], s8[3], s8[5], s8[7]]) metal.push(G.rod([p[0], hy - md.pav - 0.2, p[1]], seat ? seat(p[0] * 0.4, p[1] * 0.4, 0.9) : [p[0] * 0.4, baseY, p[1] * 0.4], 0.45, 8, false));
  const outer = G.offset(path, m / 2 + 0.2);
  return { gems: cat(gems), metal, count: n, seat: n * G.volume(tmpl) * 0.6, outerHalf: Math.max(...outer.map(p => Math.abs(p[0]))), pts: pts.map(p => [p[0], hy, p[1]]), galleryY: hy - md.pav - 0.25, outer };
};

// Where a part standing on the band should end, in the local frame of a head at angle ang and radius Rf:
// the point (x, z) is pulled inside the band's width and dropped until it sits `sink` mm into the outer surface.
G.seatFn = function (D, ang, Rf, sink = 0.35) {
  const rin = G.ringId(D.us) / 2, { W, T } = G.shankAt(D, ang);
  const fn = (x, z, pd = 0) => {
    const lim = Math.max(0, W / 2 - Math.max(0.25, pd * 0.5)), zc = Math.max(-lim, Math.min(lim, z));
    const rs = rin + G.surf(D.profile, zc / W) * T - Math.min(sink, T * 0.4);
    const xc = Math.max(-rs * 0.9, Math.min(rs * 0.9, x));
    return [xc, Math.sqrt(Math.max(0, rs * rs - xc * xc)) - Rf, zc];
  };
  fn.depth = T * 0.7;
  return fn;
};

// ---------- cathedral shoulders and under-bridge ----------
// Both are grown from the head that is actually built: every arch starts sunk into the shank shoulder and ends on a prong
// (or the bezel cup) at the lower gallery height, so a taller or larger head simply makes longer arches.
G.cathedral = function (D, d, frame, lift, pd, seat, opt = {}) {
  const P = (f, p) => [f[9] + p[0] * f[0] + p[1] * f[3] + p[2] * f[6], f[10] + p[0] * f[1] + p[1] * f[4] + p[2] * f[7], f[11] + p[0] * f[2] + p[1] * f[5] + p[2] * f[8]];
  const rin = G.ringId(D.us) / 2, rTopOut = rin + D.tTop, out = { arches: [], bridge: [], ends: {}, startHalf: 0 };
  const base = G.ccw(G.outline(D.cut === 'cabochon' ? 'oval' : D.cut, D.stoneMm, d.W, 32));
  const ey = -d.pav * 0.75, bezel = D.head === 'bezel';
  // where each arch lands on the head, per (side along the band, side across the finger)
  const endFor = (sx, sz) => {
    if (bezel) {
      // land on the outside of the cup wall, a little inside its surface so the two fuse
      const outer = G.offset(base, (D.bezelWall || 0.5) + 0.05), q = outer.reduce((b, p) => (p[0] * sx + 0.6 * p[1] * sz > b[0] * sx + 0.6 * b[1] * sz ? p : b), outer[0]);
      const l = Math.hypot(q[0], q[1]) || 1, k = Math.max(0.4, pd * 0.45) * 0.6;
      return [q[0] - q[0] / l * k, ey, q[1] - q[1] / l * k];
    }
    const cs = cornerPoints(base, D.head === 'prong4' || D.head === 'basket4' ? 4 : 6, D.cut).filter(c => c[0] * sx > 1e-6 && c[1] * sz >= -1e-6);
    const [x, z, nx, nz] = cs.reduce((b, c) => (c[0] * sx * 0.5 + c[1] * sz > b[0] * sx * 0.5 + b[1] * sz ? c : b), cs[0] || [sx * d.W / 2, 0, sx, 0]);
    const foot = seat ? seat(x * 0.45, z * 0.45, pd) : [x * 0.45, -lift - 0.4, z * 0.45];
    const mid = [x * 0.9 + nx * pd * 0.55, -d.pav * 0.35, z * 0.9 + nz * pd * 0.55];
    const t = Math.max(0, Math.min(1, (ey - foot[1]) / ((mid[1] - foot[1]) || 1)));
    return foot.map((v, k) => v + (mid[k] - v) * t);
  };
  const W = D.wTop, r0 = Math.min(0.85, Math.max(0.5, W * 0.18)), r1 = Math.max(0.4, pd * 0.45);
  const headHalf = Math.max(...base.map(p => Math.abs(p[0]))) + pd;
  const aS = (headHalf + 2.2 + lift * 0.5) / rTopOut;
  out.startHalf = aS * rTopOut + r0;
  for (const sx of [-1, 1]) for (const sz of [-1, 1]) {
    const eL = endFor(sx, sz); out.ends[`${sx},${sz}`] = eL;
    if (!opt.cathedral) continue;
    const E = P(frame, eL), ang = Math.PI / 2 - sx * aS, zS = sz * Math.max(0, W / 2 - r0 * 0.9);
    const rs = rin + G.surf(D.profile, zS / W) * D.tTop - 0.3, S = [Math.cos(ang) * rs, Math.sin(ang) * rs, zS];
    // control point: a little above the shoulder, part way in, so the arch springs up steeply under the head
    const aC = Math.PI / 2 - sx * aS * 0.5, rc = rTopOut + Math.min(lift * 0.35, 1.5), C = [Math.cos(aC) * rc, Math.sin(aC) * rc, (zS + E[2]) / 2];
    const N = 12, pts = [];
    for (let i = 0; i <= N; i++) { const t = i / N, a = (1 - t) * (1 - t), b = 2 * t * (1 - t), c = t * t; pts.push([0, 1, 2].map(k => a * S[k] + b * C[k] + c * E[k])); }
    out.arches.push(G.tube(pts, pts.map((_, i) => r0 + (r1 - r0) * i / N), 10)); (out.endsW = out.endsW || []).push(E);
  }
  if (opt.bridge) for (const sz of [-1, 1]) {
    const a = P(frame, out.ends[`-1,${sz}`]), b = P(frame, out.ends[`1,${sz}`]), rb = Math.max(0.35, pd * 0.4);
    out.bridge.push(cat([G.rod(a, b, rb, 8, false), G.sphere(a, rb, 4), G.sphere(b, rb, 4)]));
  }
  // clearance from the culet down to the bridge rails (they run either side of it, so measure in the head's frame)
  out.bridgeY = ey;
  return out;
};

// ---------- engraving ----------
// A single-stroke block font on a 4 × 6 grid (cap height 6), the way an engraver or laser traces letters.
const O_ = [[1, 0], [0, 1], [0, 5], [1, 6], [3, 6], [4, 5], [4, 1], [3, 0], [1, 0]], P_ = [[0, 0], [0, 6], [3, 6], [4, 5], [4, 4], [3, 3], [0, 3]];
G.FONT = {
  A: [[[0, 0], [2, 6], [4, 0]], [[1, 3], [3, 3]]], B: [[[0, 0], [0, 6], [3, 6], [4, 5], [4, 4], [3, 3], [0, 3]], [[3, 3], [4, 2], [4, 1], [3, 0], [0, 0]]],
  C: [[[4, 5], [3, 6], [1, 6], [0, 5], [0, 1], [1, 0], [3, 0], [4, 1]]], D: [[[0, 0], [0, 6], [3, 6], [4, 5], [4, 1], [3, 0], [0, 0]]],
  E: [[[4, 6], [0, 6], [0, 0], [4, 0]], [[0, 3], [3, 3]]], F: [[[4, 6], [0, 6], [0, 0]], [[0, 3], [3, 3]]],
  G: [[[4, 5], [3, 6], [1, 6], [0, 5], [0, 1], [1, 0], [3, 0], [4, 1], [4, 3], [2, 3]]], H: [[[0, 0], [0, 6]], [[4, 0], [4, 6]], [[0, 3], [4, 3]]],
  I: [[[1, 6], [3, 6]], [[2, 6], [2, 0]], [[1, 0], [3, 0]]], J: [[[4, 6], [4, 1], [3, 0], [1, 0], [0, 1]]],
  K: [[[0, 0], [0, 6]], [[4, 6], [0, 2]], [[1, 3], [4, 0]]], L: [[[0, 6], [0, 0], [4, 0]]],
  M: [[[0, 0], [0, 6], [2, 3], [4, 6], [4, 0]]], N: [[[0, 0], [0, 6], [4, 0], [4, 6]]], O: [O_], P: [P_],
  Q: [O_, [[2, 2], [4, 0]]], R: [P_, [[2, 3], [4, 0]]],
  S: [[[4, 5], [3, 6], [1, 6], [0, 5], [0, 4], [1, 3], [3, 3], [4, 2], [4, 1], [3, 0], [1, 0], [0, 1]]],
  T: [[[0, 6], [4, 6]], [[2, 6], [2, 0]]], U: [[[0, 6], [0, 1], [1, 0], [3, 0], [4, 1], [4, 6]]], V: [[[0, 6], [2, 0], [4, 6]]],
  W: [[[0, 6], [1, 0], [2, 4], [3, 0], [4, 6]]], X: [[[0, 6], [4, 0]], [[0, 0], [4, 6]]], Y: [[[0, 6], [2, 3], [4, 6]], [[2, 3], [2, 0]]],
  Z: [[[0, 6], [4, 6], [0, 0], [4, 0]]],
  0: [O_, [[0, 1], [4, 5]]], 1: [[[1, 5], [2, 6], [2, 0]], [[1, 0], [3, 0]]], 2: [[[0, 5], [1, 6], [3, 6], [4, 5], [4, 4], [0, 0], [4, 0]]],
  3: [[[0, 5], [1, 6], [3, 6], [4, 5], [4, 4], [3, 3], [4, 2], [4, 1], [3, 0], [1, 0], [0, 1]], [[1, 3], [3, 3]]],
  4: [[[3, 0], [3, 6], [0, 2], [4, 2]]], 5: [[[4, 6], [0, 6], [0, 3], [3, 3], [4, 2], [4, 1], [3, 0], [0, 0]]],
  6: [[[4, 5], [3, 6], [1, 6], [0, 5], [0, 1], [1, 0], [3, 0], [4, 1], [4, 2], [3, 3], [0, 3]]], 7: [[[0, 6], [4, 6], [1, 0]]],
  8: [[[1, 3], [0, 4], [0, 5], [1, 6], [3, 6], [4, 5], [4, 4], [3, 3], [1, 3], [0, 2], [0, 1], [1, 0], [3, 0], [4, 1], [4, 2], [3, 3]]],
  9: [[[4, 3], [1, 3], [0, 4], [0, 5], [1, 6], [3, 6], [4, 5], [4, 1], [3, 0], [1, 0]]],
  '.': [[[2, 0], [2, 0.5]]], ',': [[[2, 0.6], [1.5, -0.8]]], '-': [[[1, 3], [3, 3]]], "'": [[[2, 6], [2, 4.5]]], '/': [[[0, 0], [4, 6]]],
  '+': [[[2, 1.5], [2, 4.5]], [[0.5, 3], [3.5, 3]]], '&': [[[4, 0], [1, 4], [1, 5], [2, 6], [3, 5], [3, 4], [0, 2], [0, 1], [1, 0], [2, 0], [4, 2]]],
  '♥': [[[2, 0], [0, 3], [0, 5], [1, 6], [2, 5], [3, 6], [4, 5], [4, 3], [2, 0]]], '∞': [[[2, 3], [3, 4], [4, 3.5], [4, 2.5], [3, 2], [2, 3], [1, 4], [0, 3.5], [0, 2.5], [1, 2], [2, 3]]],
};
// lays a string out as strokes in glyph units (cap height 6); unknown characters become spaces
G.strokeText = function (str) {
  const strokes = []; let x = 0;
  for (const ch of String(str || '').toUpperCase()) {
    const g = G.FONT[ch];
    if (g) for (const st of g) strokes.push(st.map(([a, b]) => [a + x, b]));
    x += ch === ' ' ? 3.5 : 5.5;
  }
  return { strokes, width: Math.max(0, x - 1.5) };
};
// engraving as thin grooves: strokes are densified and mapped onto a surface by map(u, v) → [point, ...];
// returned as one mesh for display (engraving is cut after casting, so it is left out of volume and STL)
G.engraveMesh = function (str, h, map, r) {
  const { strokes, width } = G.strokeText(str), k = h / 6, parts = [];
  for (const st of strokes) {
    const pts = [];
    for (let i = 0; i < st.length - 1; i++) {
      const a = st[i], b = st[i + 1], L = Math.hypot(b[0] - a[0], b[1] - a[1]) * k, n = Math.max(1, Math.ceil(L / 0.25));
      for (let j = 0; j < n; j++) pts.push([a[0] + (b[0] - a[0]) * j / n, a[1] + (b[1] - a[1]) * j / n]);
    }
    pts.push(st[st.length - 1]);
    const P = pts.map(([gx, gy]) => map((gx - width / 2) * k, (gy - 3) * k));
    if (P.length === 1 || Math.hypot(...P[0].map((x, i) => x - P[P.length - 1][i])) < 1e-6 && P.length === 2) P.push(P[0].map((x, i) => x + (i === 2 ? r : 0)));
    parts.push(G.tube(P, P.map(() => r), 6));
  }
  return { t: cat(parts), width: width * k };
};
// where the engraving goes for each piece; returns { mesh, where, h, fit }
G.engraving = function (D, info) {
  const text = String(D.engr || '').trim(); if (!text) return null;
  const piece = D.piece || 'ring', rin = G.ringId(D.us) / 2;
  const glyphW = G.strokeText(text).width / 6; // width per mm of letter height
  if (piece === 'ring' || piece === 'bangle' || (piece === 'signet' && D.sigStone)) {
    // inside the shank, centred opposite the head, reading from inside with the letters' tops toward one edge
    const r0 = piece === 'bangle' ? D.bId / 2 : rin, W = piece === 'bangle' ? D.bW : D.wBot;
    const maxH = Math.max(0.6, W - 0.6), maxL = Math.PI * r0 * 0.9;
    let h = D.engrH > 0 ? Math.min(D.engrH, maxH) : Math.min(1.2, maxH);
    const fit = glyphW * h <= maxL; if (!fit) h = maxL / glyphW;
    const r = Math.max(0.05, h * 0.07), rr = r0 + r - 0.04;
    const m = G.engraveMesh(text, h, (u, v) => { const a = -Math.PI / 2 - u / r0; return [Math.cos(a) * rr, Math.sin(a) * rr, v]; }, r);
    return { t: m.t, where: piece === 'bangle' ? 'inside the bangle' : 'inside the band', h, fit, len: m.width };
  }
  if (piece === 'signet') {
    // a monogram on the face, as large as the inset face allows; a seal is cut in mirror image
    const faceTop = rin + Math.max(D.tTop, 1.6) + D.sigT * 0.75 + D.sigT * 0.25, inW = D.sigW - 1.6, inL = D.sigL - 1.6;
    let h = D.engrH > 0 ? D.engrH : Math.min(inL * 0.6, inW / Math.max(0.8, glyphW));
    const fit = glyphW * h <= inW && h <= inL; if (!fit) h = Math.min(inL, inW / glyphW);
    const r = Math.min(0.25, Math.max(0.08, h * 0.05)), mir = D.engrMirror ? -1 : 1;
    const m = G.engraveMesh(text, h, (u, v) => [mir * u, faceTop - r + 0.05, -v], r);
    return { t: m.t, where: D.engrMirror ? 'on the face, mirrored as a seal' : 'on the face', h, fit, len: m.width };
  }
  if (piece === 'pendant') {
    // the back of the plate, reading with the bail at the top
    const zs = []; const out = shape2(D.pShape3, D.pL, D.pWd); for (const p of out) zs.push(p[1]);
    const inW = D.pWd - 3, maxH = (Math.max(...zs) - Math.min(...zs)) * 0.25;
    let h = D.engrH > 0 ? Math.min(D.engrH, maxH) : Math.min(2.5, maxH);
    const fit = glyphW * h <= inW; if (!fit) h = inW / glyphW;
    const r = Math.min(0.2, Math.max(0.06, h * 0.06));
    const m = G.engraveMesh(text, h, (u, v) => [u, -D.plT + r - 0.05, v], r);
    return { t: m.t, where: 'on the back of the plate', h, fit, len: m.width };
  }
  return null;
};

// ---------- clearance analysis ----------
// Measures the gaps that decide whether a design can be cast and set: stone to stone, seat floors, culets and the halo gallery.
// Returns metrics plus a list of problems, each with a position for the 3D marker.
G.clearance = function (D, info) {
  const out = { problems: [], minGap: Infinity, minFloor: Infinity, minCulet: Infinity, gallery: info.checks?.gallery };
  const pl = info.places || [], rin = G.ringId(D.us) / 2;
  const radiusToward = (p, d) => {
    // ellipse radius of stone p in direction d (world), using its tangent axis u and the finger axis z
    // stones are treated as flat discs: only the part of the direction lying in the girdle plane reaches the girdle
    const du = d[0] * p.u[0] + d[1] * p.u[1] + d[2] * p.u[2], dz = d[2], l = Math.hypot(du, dz), L = Math.hypot(...d) || 1;
    if (l < 1e-9) return p.pad;
    return (1 / Math.sqrt((du / l / p.a) ** 2 + (dz / l / p.b) ** 2)) * (l / L) + p.pad;
  };
  let worst = null;
  for (let i = 0; i < pl.length; i++) for (let j = i + 1; j < pl.length; j++) {
    const p = pl[i], q = pl[j];
    if ((p.part === 'Centre stone' && q.part === 'Halo melee') || (q.part === 'Centre stone' && p.part === 'Halo melee')) continue;
    const d = [q.c[0] - p.c[0], q.c[1] - p.c[1], q.c[2] - p.c[2]], L = Math.hypot(...d);
    if (L > 30) continue;
    const gap = L - radiusToward(p, d) - radiusToward(q, d);
    if (gap < out.minGap) { out.minGap = gap; worst = [p, q]; }
  }
  if (worst && out.minGap < 0.05) {
    const [p, q] = worst;
    out.problems.push({ kind: 'clash', parts: [p.part, q.part], gap: out.minGap, at: p.c.map((v, k) => (v + q.c[k]) / 2) });
  }
  for (const p of pl) {
    if (p.floor !== undefined && p.floor < out.minFloor) { out.minFloor = p.floor; out.floorAt = p.inner; out.floorPart = p.part; }
    if (p.culet) {
      const r = Math.hypot(p.culet[0], p.culet[1]), ang = Math.atan2(p.culet[1], p.culet[0]), { W, T } = G.shankAt(D, ang);
      const surface = Math.abs(p.culet[2]) < W / 2 ? rin + G.surf(D.profile, p.culet[2] / W) * T : rin;
      const c = r - surface; if (c < out.minCulet) { out.minCulet = c; out.culetAt = p.culet; out.culetPart = p.part; }
    }
  }
  if (out.minFloor < 0.4) out.problems.push({ kind: 'floor', part: out.floorPart, floor: out.minFloor, at: out.floorAt });
  if (out.minCulet < 0.15) out.problems.push({ kind: 'culet', part: out.culetPart, clear: out.minCulet, at: out.culetAt });
  if (out.gallery !== undefined && out.gallery < 0.15) out.problems.push({ kind: 'gallery', clear: out.gallery, at: [0, rin + D.tTop, 0] });
  return out;
};

// ---------- full ring assembly ----------
// D.style: solitaire | halo | three | eternity. D.pave adds pavé shoulders.
G.buildRing = function (D) {
  const meshes = [], gems = [], info = { seat: 0, groups: [], places: [], checks: {} };
  const P = (f, p) => [f[9] + p[0] * f[0] + p[1] * f[3] + p[2] * f[6], f[10] + p[0] * f[1] + p[1] * f[4] + p[2] * f[7], f[11] + p[0] * f[2] + p[1] * f[5] + p[2] * f[8]];
  const id = G.ringId(D.us), rTopOut = id / 2 + D.tTop, style = D.style || 'solitaire';
  meshes.push({ kind: 'metal', part: 'Shank', t: G.shank(D) });
  let clear = 0; // half-width (mm, across the finger) kept free of pavé at the top
  if (style === 'eternity') {
    const full = D.etern === 'full', a0 = full ? Math.PI / 2 : 0, a1 = full ? Math.PI / 2 + Math.PI * 2 : Math.PI;
    const run = G.paveRun(D, a0, a1, D.eternMm, { rows: 1, full, gap: 0.25 });
    run.places.forEach(p => p.part = 'Eternity stones'); info.places.push(...run.places);
    if (run.count) { gems.push({ kind: 'gem', part: 'Eternity stones', t: run.gems, count: run.count, melee: false }); meshes.push({ kind: 'metal', part: 'Beads', t: run.metal }); }
    info.seat += run.seat; info.eternity = run;
    return { meshes, gems, info };
  }
  if (D.cut !== 'none' && D.head !== 'none') {
    const g = G.gem(D.cut, D.stoneMm), d = g.dims;
    const lift = D.head === 'bezel' ? d.pav + 0.3 : Math.max(d.pav + 0.4, D.setH);
    const frame = G.radialFrame(Math.PI / 2, rTopOut + lift), baseY = -lift - 0.4;
    const pd = D.prongD || Math.min(1.4, Math.max(0.7, d.W * 0.13));
    gems.push({ kind: 'gem', part: 'Centre stone', t: G.transform(g.t, frame), count: 1 });
    info.places.push({ c: P(frame, [0, 0, 0]), u: [1, 0, 0], a: d.W / 2, b: d.L / 2, pad: D.head === 'bezel' ? (D.bezelWall || 0.5) + 0.05 : pd * 0.5, part: 'Centre stone', culet: P(frame, [0, -d.girdle - d.pav, 0]) });
    const seat = G.seatFn(D, Math.PI / 2, rTopOut + lift);
    for (const m of G.head(D.head, D.cut, D.stoneMm, baseY, { prongD: D.prongD || undefined, wall: D.bezelWall, seat, seatDepth: seat.depth })) meshes.push({ kind: 'metal', part: 'Head', t: G.transform(m, frame) });
    clear = d.W / 2 + (D.head === 'bezel' ? 0.55 : pd * 0.6);
    if ((D.cathedral || D.bridge) && style !== 'three') {
      const c = G.cathedral(D, d, frame, lift, pd, seat, { cathedral: D.cathedral, bridge: D.bridge });
      for (const m of c.arches) meshes.push({ kind: 'metal', part: 'Cathedral', t: m });
      for (const m of c.bridge) meshes.push({ kind: 'metal', part: 'Under-bridge', t: m });
      if (D.cathedral) clear = Math.max(clear, c.startHalf);
      info.cathedral = { arches: c.arches.length, bridge: c.bridge.length, startHalf: c.startHalf, endsW: c.endsW || [] };
    }
    if (style === 'halo') {
      const h = G.halo(D.cut, D.stoneMm, D.meleeMm, D.head === 'bezel' ? 0.9 : pd, baseY, seat);
      gems.push({ kind: 'gem', part: 'Halo melee', t: G.transform(h.gems, frame), count: h.count, melee: true });
      for (const m of h.metal) meshes.push({ kind: 'metal', part: 'Halo', t: G.transform(m, frame) });
      info.seat += h.seat; info.halo = h; clear = h.outerHalf;
      h.pts.forEach(p => info.places.push({ c: P(frame, p), u: [1, 0, 0], a: D.meleeMm / 2, b: D.meleeMm / 2, pad: 0, part: 'Halo melee' }));
      // how far the halo gallery's underside sits above the band
      info.checks.gallery = rTopOut + lift + h.galleryY - rTopOut;
    }
    if (style === 'three') {
      const sCut = ['princess', 'emerald', 'cushion'].includes(D.cut) ? D.cut : 'round', sL = D.stoneMm * D.sideRatio;
      const sg = G.gem(sCut, sL), sd = sg.dims, sLift = Math.max(sd.pav + 0.4, Math.min(D.setH, lift) * 0.8), spd = Math.min(1.2, Math.max(0.6, sd.W * 0.13));
      let sideClear = clear + 0.25 + sd.W / 2 + spd * 0.6;
      const sGroup = [], cR = rTopOut + lift, need = clear + sd.W / 2 + spd * 0.5 + 0.25;
      // auto-place: walk the side stones out until their girdles and prongs clear the centre head in 3D
      const angOf = sc => sc / (rTopOut + sLift * 0.6);
      for (let k = 0; k < 40; k++) { const a = angOf(sideClear), x = Math.sin(a) * (rTopOut + sLift), y = Math.cos(a) * (rTopOut + sLift); if (Math.hypot(x, y - cR) >= need) break; sideClear += 0.1; }
      for (const side of [-1, 1]) {
        const ang = Math.PI / 2 + side * angOf(sideClear), f = G.radialFrame(ang, rTopOut + sLift);
        info.places.push({ c: P(f, [0, 0, 0]), u: [Math.sin(ang), -Math.cos(ang), 0], a: sd.W / 2, b: sd.L / 2, pad: spd * 0.5, part: 'Side stones', culet: P(f, [0, -sd.girdle - sd.pav, 0]) });
        sGroup.push(G.transform(sg.t, f));
        const sSeat = G.seatFn(D, ang, rTopOut + sLift);
        for (const m of G.head('prong4', sCut, sL, -sLift - 0.4, { seat: sSeat, seatDepth: sSeat.depth })) meshes.push({ kind: 'metal', part: 'Side heads', t: G.transform(m, f) });
      }
      gems.push({ kind: 'gem', part: 'Side stones', t: cat(sGroup), count: 2, cut: sCut, size: sL });
      info.side = { cut: sCut, L: sL, W: sd.W, pd: spd };
      clear = sideClear + sd.W / 2 + spd * 0.6;
    }
  }
  if (D.pave) {
    const r = rTopOut, h = (clear + 0.5) / r, span = D.paveDeg * Math.PI / 180, runs = [G.paveRun(D, Math.PI / 2 + h, Math.PI / 2 + h + span, D.meleeMm), G.paveRun(D, Math.PI / 2 - h - span, Math.PI / 2 - h, D.meleeMm)];
    const count = runs.reduce((a, x) => a + x.count, 0);
    runs.forEach(x => info.places.push(...x.places));
    if (count) { gems.push({ kind: 'gem', part: 'Pavé melee', t: cat(runs.map(x => x.gems)), count, melee: true }); meshes.push({ kind: 'metal', part: 'Pavé beads', t: cat(runs.map(x => x.metal)) }); }
    info.seat += runs.reduce((a, x) => a + x.seat, 0); info.pave = { count, rows: runs[0].rows, fit: runs[0].fit };
  }
  return { meshes, gems, info };
};

// ---------- cycle 8: more pieces ----------
// torus arc in the local XY plane (axis Z), radius R, tube r, from angle a0 to a1; closed ring when the span is 2π
G.torus = function (R, r, a0 = 0, a1 = TAU, segs = 48, n = 10) {
  const closed = Math.abs(a1 - a0 - TAU) < 1e-6, t = [], rings = [], m = closed ? segs : segs + 1;
  for (let i = 0; i < m; i++) {
    const a = a0 + (a1 - a0) * i / segs, c = Math.cos(a), s = Math.sin(a);
    rings.push(Array.from({ length: n }, (_, k) => { const th = k / n * TAU, rr = R + r * Math.cos(th); return [c * rr, s * rr, r * Math.sin(th)]; }));
  }
  for (let i = 0; i < m - 1; i++) band(t, rings[i], rings[i + 1]);
  if (closed) band(t, rings[m - 1], rings[0]);
  else { const e0 = [Math.cos(a0) * R, Math.sin(a0) * R, 0], e1 = [Math.cos(a1) * R, Math.sin(a1) * R, 0]; fan(t, rings[0], e0, true); fan(t, rings[m - 1], e1); }
  return G.orient(t);
};
// slab with a bevelled top edge: outline in XZ, from y = -t to y = 0
G.slab = function (outline, th, bevel = 0.35) {
  const t = [], o = G.ccw(outline), inset = G.offset(o, -bevel), c = [o.reduce((s, p) => s + p[0], 0) / o.length, o.reduce((s, p) => s + p[1], 0) / o.length];
  const b0 = o.map(p => [p[0], -th, p[1]]), b1 = o.map(p => [p[0], -Math.min(bevel, th * 0.4), p[1]]), b2 = inset.map(p => [p[0], 0, p[1]]);
  band(t, b0, b1); band(t, b1, b2); fan(t, b2, [c[0], 0, c[1]], true); fan(t, b0, [c[0], -th, c[1]]);
  return G.orient(t);
};
G.SIGNETS = ['oval', 'round', 'cushion', 'octagon', 'square'];
G.PENDANTS = ['oval', 'circle', 'pear', 'cushion', 'hexagon', 'octagon', 'heart'];
const shape2 = (s, L, W) => s === 'octagon' ? Array.from({ length: 8 }, (_, i) => { const a = (i + 0.5) / 8 * TAU; return [W / 2 * Math.cos(a) / Math.cos(Math.PI / 8), L / 2 * Math.sin(a) / Math.cos(Math.PI / 8)]; })
  : s === 'square' ? G.outline('cushion', L, W).map(p => p) : G.outline(s === 'circle' ? 'round' : s, L, W, 64);
// a gem in a head, at local origin with its base plate; returns metal + gem in head frame
function setStone(D, frame) {
  const g = G.gem(D.cut, D.stoneMm), d = g.dims, lift = D.head === 'bezel' ? d.pav + 0.3 : Math.max(d.pav + 0.4, D.setH);
  const f = G.mul(frame, [1, 0, 0, 0, 1, 0, 0, 0, 1, 0, lift, 0]);
  const metal = G.head(D.head, D.cut, D.stoneMm, -lift - 0.4, { prongD: D.prongD || undefined, wall: D.bezelWall }).map(m => G.transform(m, f));
  return { metal, gem: G.transform(g.t, f), d, lift };
}
// compose two 3x4 transforms: apply b then a
G.mul = function (a, b) {
  const col = i => [b[i], b[i + 1], b[i + 2]], ap = v => [a[0] * v[0] + a[3] * v[1] + a[6] * v[2], a[1] * v[0] + a[4] * v[1] + a[7] * v[2], a[2] * v[0] + a[5] * v[1] + a[8] * v[2]];
  const u = ap(col(0)), v = ap(col(3)), w = ap(col(6)), o = ap(col(9));
  return [...u, ...v, ...w, o[0] + a[9], o[1] + a[10], o[2] + a[11]];
};
const ID3 = [1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0];

G.buildPiece = function (D) {
  const r = buildPiece0(D), e = G.engraving(D, r.info);
  if (e) { r.meshes.push({ kind: 'engrave', part: 'Engraving', t: e.t }); r.info.engraving = { where: e.where, h: e.h, fit: e.fit, len: e.len }; }
  return r;
};
function buildPiece0(D) {
  const piece = D.piece || 'ring';
  if (piece === 'ring') return G.buildRing(D);
  const meshes = [], gems = [], info = { seat: 0 };
  const addStone = (frame, part = 'Centre stone') => {
    if (D.cut === 'none' || D.head === 'none') return null;
    const s = setStone(D, frame); s.metal.forEach(t => meshes.push({ kind: 'metal', part: 'Head', t })); gems.push({ kind: 'gem', part, t: s.gem, count: 1 }); return s;
  };
  if (piece === 'signet') {
    const id = G.ringId(D.us), rin = id / 2;
    const faceW = D.sigW, faceL = D.sigL, depth = D.sigT;
    // the shank widens into the face: top width and thickness follow the face
    // the shoulders flare: the shank's top thickness rises to carry the face
    const S2 = { ...D, wTop: faceL * 0.9, tTop: Math.max(D.tTop, 1.6) + depth * 0.75 };
    meshes.push({ kind: 'metal', part: 'Shank', t: G.shank(S2) });
    const out = shape2(D.sigShape, faceL, faceW), yTop = rin + S2.tTop + depth * 0.25;
    // face block: from inside the shank up to the face, in the radial frame at the top
    const sag = rin + S2.tTop - Math.sqrt(Math.max(0, (rin + S2.tTop) ** 2 - (faceW / 2) ** 2));
    const block = G.slab(out, depth * 0.25 + sag + 0.6, 0.4);
    meshes.push({ kind: 'metal', part: 'Signet face', t: G.transform(block, G.radialFrame(Math.PI / 2, yTop)) });
    info.face = { L: faceL, W: faceW, area: Math.abs(out.reduce((s, a, i) => { const b = out[(i + 1) % out.length]; return s + a[0] * b[1] - b[0] * a[1]; }, 0)) / 2 };
    // the face block's foot overlaps the shank: remove that overlap from the metal volume
    info.seat = faceL * 0.9 * faceW * 0.7 * (0.6 + sag * 0.5) * 0.85;
    // a signet stone sinks into the face: girdle just below the face, bezel lip just above it
    if (D.sigStone && D.cut !== 'none') { const d = G.gemDims(D.cut, D.stoneMm), l = D.head === 'bezel' ? d.pav + 0.3 : Math.max(d.pav + 0.4, D.setH); addStone(G.radialFrame(Math.PI / 2, yTop - l - 0.2)); }
    info.target = [0, rin * 0.3, 0]; info.size = id + 2 * depth + 4; info.floorY = -rin - D.tBot - 0.5;
    return { meshes, gems, info };
  }
  if (piece === 'bangle') {
    const B = { ...D, wTop: D.bW, wBot: D.bW, tTop: D.bT, tBot: D.bT };
    meshes.push({ kind: 'metal', part: D.cuffGap > 0 ? 'Cuff' : 'Bangle', t: G.shank(B, 160, { idMm: D.bId, gapDeg: D.cuffGap }) });
    info.target = [0, 0, 0]; info.size = D.bId + 2 * D.bT; info.floorY = -D.bId / 2 - D.bT - 0.5;
    return { meshes, gems, info };
  }
  if (piece === 'pendant') {
    const out = shape2(D.pShape3, D.pL, D.pWd);
    meshes.push({ kind: 'metal', part: 'Plate', t: G.slab(out, D.plT, Math.min(0.5, D.plT * 0.35)) });
    const zTop = Math.max(...out.map(p => p[1])), R = 2.1, r = 0.55;
    // bail: a jump ring standing on the top edge, the chain runs along X
    meshes.push({ kind: 'metal', part: 'Bail', t: G.transform(G.torus(R, r, 0, TAU, 32, 8), [0, 0, 1, 0, 1, 0, 1, 0, 0, 0, -D.plT / 2, zTop + R - r * 0.6]) });
    addStone(ID3);
    info.target = [0, 0, 2]; info.size = Math.max(D.pL + 2 * R, D.pWd) + 4; info.floorY = -D.plT - 0.3;
    return { meshes, gems, info };
  }
  if (piece === 'earring') {
    if (D.eType === 'hoop') {
      const R = D.hoopD / 2, r = D.hoopT / 2, g = 0.35;
      meshes.push({ kind: 'metal', part: 'Hoop', t: G.torus(R, r, Math.PI / 2 + g, Math.PI / 2 + TAU - g, 64, 10) });
      const a = [Math.cos(Math.PI / 2 + g) * R, Math.sin(Math.PI / 2 + g) * R, 0], b = [Math.cos(Math.PI / 2 - g) * R, Math.sin(Math.PI / 2 - g) * R, 0];
      meshes.push({ kind: 'metal', part: 'Post', t: G.rod(a, [b[0] - 0.2, b[1], 0], 0.4, 8, false) });
      info.target = [0, 0, 0]; info.size = D.hoopD + 6; info.floorY = -R - r - 0.5;
    } else {
      const s = addStone(ID3);
      const baseY = s ? -0.4 : 0, rr = s ? Math.max(1.2, s.d.W * 0.3) : 1.5;
      meshes.push({ kind: 'metal', part: 'Base', t: G.extrude(G.outline('round', rr * 2, rr * 2, 20), baseY - 0.6, baseY) });
      meshes.push({ kind: 'metal', part: 'Post', t: G.rod([0, baseY - 0.5, 0], [0, baseY - 10.5, 0], 0.4, 8, false) });
      info.target = [0, (s ? s.lift : 0) / 2 - 4, 0]; info.size = 16 + (s ? s.d.L : 0); info.floorY = baseY - 11;
    }
    info.pair = true;
    return { meshes, gems, info };
  }
  return { meshes, gems, info };
};

// ---------- STL ----------
G.stlAscii = function (meshes, name = 'telchar', scale = 1) {
  const lines = [`solid ${name}`];
  for (const m of meshes) { const t = m.t; for (let i = 0; i < t.length; i += 9) {
    const ux = t[i + 3] - t[i], uy = t[i + 4] - t[i + 1], uz = t[i + 5] - t[i + 2], vx = t[i + 6] - t[i], vy = t[i + 7] - t[i + 1], vz = t[i + 8] - t[i + 2];
    let nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx; const l = Math.hypot(nx, ny, nz) || 1;
    lines.push(` facet normal ${(nx / l).toFixed(5)} ${(ny / l).toFixed(5)} ${(nz / l).toFixed(5)}`, '  outer loop', `   vertex ${(t[i] * scale).toFixed(4)} ${(t[i + 1] * scale).toFixed(4)} ${(t[i + 2] * scale).toFixed(4)}`, `   vertex ${(t[i + 3] * scale).toFixed(4)} ${(t[i + 4] * scale).toFixed(4)} ${(t[i + 5] * scale).toFixed(4)}`, `   vertex ${(t[i + 6] * scale).toFixed(4)} ${(t[i + 7] * scale).toFixed(4)} ${(t[i + 8] * scale).toFixed(4)}`, '  endloop', ' endfacet'); } }
  lines.push(`endsolid ${name}`); return lines.join('\n');
};

window.TelcharGeo = G;
})();
