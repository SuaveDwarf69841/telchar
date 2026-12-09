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
  } else if (kind.startsWith('prong') || kind.startsWith('basket')) {
    const n = kind === 'prong4' || kind === 'basket4' ? 4 : 6, pd = opt.prongD ?? Math.min(1.4, Math.max(0.7, d.W * 0.13));
    const corners = cornerPoints(base, n, cut);
    for (const [x, z, nx, nz] of corners) {
      const tip = [x + nx * pd * 0.25, d.girdle + d.crown * 0.45, z + nz * pd * 0.25];
      const mid = [x * 0.9 + nx * pd * 0.55, -d.pav * 0.35, z * 0.9 + nz * pd * 0.55];
      const foot = [x * 0.45, baseY, z * 0.45];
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
  if (!rows) return { gems: [], metal: [], count: 0, rows: 0, fit, seat: 0 };
  const rMid = rin + G.shankAt(D, (a0 + a1) / 2).T;
  let count = Math.floor((a1 - a0) * rMid / pitch) + (opt.full ? 0 : 1);
  if (count < 1) return { gems: [], metal: [], count: 0, rows, fit, seat: 0 };
  const dA = opt.full ? (a1 - a0) / count : pitch / rMid, start = opt.full ? a0 : (a0 + a1) / 2 - dA * (count - 1) / 2;
  const tmpl = G.gem('round', m, 12).t, gv = G.volume(tmpl), gems = [], metal = [];
  const br = Math.max(0.2, m * 0.2);
  for (let i = 0; i < count; i++) {
    const ang = start + i * dA, { W, T } = G.shankAt(D, ang);
    for (let j = 0; j < rows; j++) { const z = (j - (rows - 1) / 2) * pitch, r = rin + G.surf(D.profile, z / W) * T - md.girdle - 0.05; gems.push(G.transform(tmpl, G.radialFrame(ang, r, z))); }
  }
  for (let i = 0; i <= count - (opt.full ? 1 : 0); i++) {
    const ang = start + (i - 0.5) * dA, { W, T } = G.shankAt(D, ang);
    for (let j = 0; j <= rows; j++) { const z = (j - rows / 2) * pitch, r = rin + G.surf(D.profile, z / W) * T + br * 0.15; metal.push(G.sphere([Math.cos(ang) * r, Math.sin(ang) * r, z], br, 4)); }
  }
  return { gems: cat(gems), metal: cat(metal), count: count * rows, rows, fit, seat: count * rows * gv * 0.7, tmplVol: gv };
};
// a halo of melee around the centre stone, in the head's local frame (girdle at origin, table up)
G.halo = function (cut, L, m, pd, baseY) {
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
  for (const p of [s8[1], s8[3], s8[5], s8[7]]) metal.push(G.rod([p[0], hy - md.pav - 0.2, p[1]], [p[0] * 0.4, baseY, p[1] * 0.4], 0.45, 8, false));
  const outer = G.offset(path, m / 2 + 0.2);
  return { gems: cat(gems), metal, count: n, seat: n * G.volume(tmpl) * 0.6, outerHalf: Math.max(...outer.map(p => Math.abs(p[0]))) };
};

// ---------- full ring assembly ----------
// D.style: solitaire | halo | three | eternity. D.pave adds pavé shoulders.
G.buildRing = function (D) {
  const meshes = [], gems = [], info = { seat: 0, groups: [] };
  const id = G.ringId(D.us), rTopOut = id / 2 + D.tTop, style = D.style || 'solitaire';
  meshes.push({ kind: 'metal', part: 'Shank', t: G.shank(D) });
  let clear = 0; // half-width (mm, across the finger) kept free of pavé at the top
  if (style === 'eternity') {
    const full = D.etern === 'full', a0 = full ? Math.PI / 2 : 0, a1 = full ? Math.PI / 2 + Math.PI * 2 : Math.PI;
    const run = G.paveRun(D, a0, a1, D.eternMm, { rows: 1, full, gap: 0.25 });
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
    for (const m of G.head(D.head, D.cut, D.stoneMm, baseY, { prongD: D.prongD || undefined })) meshes.push({ kind: 'metal', part: 'Head', t: G.transform(m, frame) });
    clear = d.W / 2 + (D.head === 'bezel' ? 0.55 : pd * 0.6);
    if (style === 'halo') {
      const h = G.halo(D.cut, D.stoneMm, D.meleeMm, D.head === 'bezel' ? 0.9 : pd, baseY);
      gems.push({ kind: 'gem', part: 'Halo melee', t: G.transform(h.gems, frame), count: h.count, melee: true });
      for (const m of h.metal) meshes.push({ kind: 'metal', part: 'Halo', t: G.transform(m, frame) });
      info.seat += h.seat; info.halo = h; clear = h.outerHalf;
    }
    if (style === 'three') {
      const sCut = ['princess', 'emerald', 'cushion'].includes(D.cut) ? D.cut : 'round', sL = D.stoneMm * D.sideRatio;
      const sg = G.gem(sCut, sL), sd = sg.dims, sLift = Math.max(sd.pav + 0.4, Math.min(D.setH, lift) * 0.8), spd = Math.min(1.2, Math.max(0.6, sd.W * 0.13));
      const sideClear = clear + 0.25 + sd.W / 2 + spd * 0.6, sGroup = [];
      for (const side of [-1, 1]) {
        const ang = Math.PI / 2 + side * sideClear / (rTopOut + sLift * 0.6), f = G.radialFrame(ang, rTopOut + sLift);
        sGroup.push(G.transform(sg.t, f));
        for (const m of G.head('prong4', sCut, sL, -sLift - 0.4, {})) meshes.push({ kind: 'metal', part: 'Side heads', t: G.transform(m, f) });
      }
      gems.push({ kind: 'gem', part: 'Side stones', t: cat(sGroup), count: 2, cut: sCut, size: sL });
      info.side = { cut: sCut, L: sL, W: sd.W, pd: spd };
      clear = sideClear + sd.W / 2 + spd * 0.6;
    }
  }
  if (D.pave) {
    const r = rTopOut, h = (clear + 0.5) / r, span = D.paveDeg * Math.PI / 180, runs = [G.paveRun(D, Math.PI / 2 + h, Math.PI / 2 + h + span, D.meleeMm), G.paveRun(D, Math.PI / 2 - h - span, Math.PI / 2 - h, D.meleeMm)];
    const count = runs.reduce((a, x) => a + x.count, 0);
    if (count) { gems.push({ kind: 'gem', part: 'Pavé melee', t: cat(runs.map(x => x.gems)), count, melee: true }); meshes.push({ kind: 'metal', part: 'Pavé beads', t: cat(runs.map(x => x.metal)) }); }
    info.seat += runs.reduce((a, x) => a + x.seat, 0); info.pave = { count, rows: runs[0].rows, fit: runs[0].fit };
  }
  return { meshes, gems, info };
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
