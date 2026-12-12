/* The Forge: parametric ring and pendant designer. Mirrors ForgeModel.kt / ForgeDrawing.kt in the Android app. */
{
const METALS = [
  ['Sterling silver', 10.36, '#C9D6E3'], ['Fine silver', 10.49, '#E3EAF0'], ['9k yellow', 11.2, '#D9B56A'],
  ['14k yellow', 13.1, '#E2BE62'], ['18k yellow', 15.5, '#E8C46A'], ['18k rose', 15.1, '#E9A58A'],
  ['18k white', 15.9, '#DCE3E8'], ['22k yellow', 17.8, '#F0C850'], ['Platinum 950', 21.0, '#C8D0D8'],
  ['Palladium 950', 12.0, '#C2C9CF'], ['Copper', 8.96, '#D9824F'], ['Brass', 8.5, '#D6B85A'], ['Titanium', 4.51, '#9AA4AE']];
const STONES = [
  ['Diamond', 3.52, 10, '#E8F4FF'], ['Moissanite', 3.21, 9.25, '#E8FFF8'], ['Sapphire', 4.0, 9, '#4A6CF0'], ['Ruby', 4.0, 9, '#E0315A'],
  ['Emerald', 2.72, 7.5, '#22B573'], ['Aquamarine', 2.69, 7.5, '#7FD8F0'], ['Garnet', 4.05, 7, '#9C1C2E'], ['Amethyst', 2.65, 7, '#9B5DE5'],
  ['Topaz', 3.53, 8, '#7EC8F2'], ['Peridot', 3.34, 6.5, '#A8D84A'], ['Tourmaline', 3.06, 7, '#E86FA0'], ['Tanzanite', 3.35, 6, '#6A5ACD'],
  ['Opal', 2.15, 5.5, '#BFE8E0'], ['Moonstone', 2.57, 6, '#D8E6F0'], ['Cubic zirconia', 5.8, 8, '#F2F2F2']];
// shape: [width ratio, depth ratio (of width), carat factor]
const SHAPES = { none: [1, 0, 0], round: [1, 0.61, 0.0018], oval: [0.75, 0.6, 0.002], princess: [1, 0.72, 0.0023], emerald: [0.72, 0.65, 0.0025],
  pear: [0.65, 0.6, 0.00175], marquise: [0.5, 0.6, 0.0016], cabochon: [0.75, 0.5, 0.0026] };
const PROFILES = { flat: 1.0, 'D-shape': 0.785, comfort: 0.82, knife: 0.62 };
const SETTINGS = ['bezel', '4-prong', '6-prong', 'flush', 'channel'];
const P_SHAPES = ['circle', 'oval', 'teardrop', 'shield', 'hexagon', 'marquise', 'cushion'];
const UK = ['A','A½','B','B½','C','C½','D','D½','E','E½','F','F½','G','G½','H','H½','I','I½','J','J½','K','K½','L','L½','M','M½','N','N½','O','O½','P','P½','Q','Q½','R','R½','S','S½','T','T½','U','U½','V','V½','W','W½','X','X½','Y','Y½','Z','Z½'];

const CUTS3 = ['round', 'oval', 'princess', 'emerald', 'cushion', 'pear', 'marquise', 'heart', 'cabochon', 'none'];
const HEADS = [['prong4', '4 prong'], ['prong6', '6 prong'], ['basket4', 'Basket 4'], ['basket', 'Basket 6'], ['bezel', 'Bezel'], ['none', 'None']];
const PIECES = [['ring', 'Ring'], ['signet', 'Signet'], ['bangle', 'Bangle'], ['pendant', 'Pendant'], ['earring', 'Earring']];
// typical casting shrinkage from resin or wax model to finished metal, per cent
const SHRINK = [1.5, 1.5, 1.3, 1.3, 1.3, 1.3, 1.4, 1.3, 2.0, 1.8, 1.5, 1.5, 1.0];
const STYLES = [['solitaire', 'Solitaire'], ['halo', 'Halo'], ['three', 'Three-stone'], ['eternity', 'Eternity']];
const DEF = { mode: 'ring3d', wTop: 2.4, wBot: 2.0, tTop: 1.7, tBot: 1.5, head: 'prong6', setH: 4.2, prongD: 0, cut3: 'round', wire: false, style: 'solitaire', pave: false, paveDeg: 50, meleeMm: 1.3, meleeGem: 0, sideRatio: 0.6, etern: 'half', eternMm: 2.5, piece: 'ring', sigShape: 'oval', sigL: 12, sigW: 10, sigT: 2.5, sigStone: false, bId: 62, bW: 6, bT: 2.2, cuffGap: 0, pShape3: 'oval', pL: 22, pWd: 16, plT: 1.5, eType: 'stud', hoopD: 14, hoopT: 1.6, shrink: 0, auto: true, bezelWall: 0.5, cathedral: false, bridge: false, engr: '', engrH: 0, engrMirror: false, us: 7, width: 4, thick: 1.6, profile: 'D-shape', metal: 4, shape: 'round', stoneMm: 6.5, stone: 0, setting: '6-prong', count: 1,
  pShape: 'teardrop', pW: 18, pH: 26, pT: 1.2, bail: 'tube', border: 'twisted', price: 0, stonePrice: 0, labour: 0 };
const store = { get(k, d) { try { return JSON.parse(localStorage.getItem('telchar.' + k)) ?? d; } catch { return d; } }, set(k, v) { try { localStorage.setItem('telchar.' + k, JSON.stringify(v)); } catch {} } };
let S = Object.assign({}, DEF, store.get('forge', {}));
let saved = store.get('forgeSaved', []);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const f1 = x => (Math.round(x * 10) / 10).toFixed(1), f2 = x => (Math.round(x * 100) / 100).toFixed(2);

// ---------- geometry ----------
function outline(shape, L, W, n = 72) {
  const pts = [], a = W / 2, b = L / 2;
  if (shape === 'round' || shape === 'circle' || shape === 'oval' || shape === 'cabochon') for (let i = 0; i < n; i++) { const t = i / n * 2 * Math.PI; pts.push([a * Math.cos(t), b * Math.sin(t)]); }
  else if (shape === 'princess') pts.push([-a, -b], [a, -b], [a, b], [-a, b]);
  else if (shape === 'emerald') { const c = 0.18 * W; pts.push([-a + c, -b], [a - c, -b], [a, -b + c], [a, b - c], [a - c, b], [-a + c, b], [-a, b - c], [-a, -b + c]); }
  else if (shape === 'cushion') { const r = 0.28 * W; for (const [cx, cy, s] of [[a - r, b - r, 0], [-a + r, b - r, 1], [-a + r, -b + r, 2], [a - r, -b + r, 3]]) for (let i = 0; i <= 8; i++) { const t = (s + i / 8) * Math.PI / 2; pts.push([cx + r * Math.cos(t), cy + r * Math.sin(t)]); } }
  else if (shape === 'pear' || shape === 'teardrop') {
    const r = a, cy = b - r;
    for (let i = 0; i <= 36; i++) { const t = i / 36 * Math.PI; pts.push([r * Math.cos(t), cy + r * Math.sin(t)]); }
    for (let i = 1; i < 24; i++) { const t = i / 24; const x = -r * (1 - t) * (1 - t) - r * 1.05 * 2 * t * (1 - t) * 0.9, y = cy * (1 - t) * (1 - t) + (cy - (b + cy) * 0.55) * 2 * t * (1 - t) + (-b) * t * t; pts.push([x, y]); }
    pts.push([0, -b]);
    for (let i = 23; i >= 1; i--) { const t = i / 24; const x = r * (1 - t) * (1 - t) + r * 1.05 * 2 * t * (1 - t) * 0.9, y = cy * (1 - t) * (1 - t) + (cy - (b + cy) * 0.55) * 2 * t * (1 - t) + (-b) * t * t; pts.push([x, y]); }
  }
  else if (shape === 'marquise') { for (let i = 0; i <= 30; i++) { const t = -1 + i / 15; pts.push([a * (1 - t * t), t * b]); } for (let i = 29; i > 0; i--) { const t = -1 + i / 15; pts.push([-a * (1 - t * t), t * b]); } }
  else if (shape === 'hexagon') for (let i = 0; i < 6; i++) { const t = (i * 60 - 90) * Math.PI / 180; pts.push([a * Math.cos(t), b * Math.sin(t)]); }
  else if (shape === 'shield') pts.push([-a, -b], [a, -b], [a, -b * 0.1], [a * 0.55, b * 0.55], [0, b], [-a * 0.55, b * 0.55], [-a, -b * 0.1]);
  return pts;
}
function resample(pts, n) {
  const segs = pts.map((p, i) => { const q = pts[(i + 1) % pts.length]; return [p, q, Math.hypot(q[0] - p[0], q[1] - p[1])]; });
  const total = segs.reduce((s, x) => s + x[2], 0), out = [];
  let si = 0, acc = 0;
  for (let i = 0; i < n; i++) {
    const d = i * total / n;
    while (si < segs.length - 1 && acc + segs[si][2] < d) { acc += segs[si][2]; si++; }
    const [p, q, l] = segs[si], t = l ? (d - acc) / l : 0;
    out.push([p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t]);
  }
  return out;
}
const area = pts => Math.abs(pts.reduce((s, p, i) => { const q = pts[(i + 1) % pts.length]; return s + p[0] * q[1] - q[0] * p[1]; }, 0)) / 2;
const perim = pts => pts.reduce((s, p, i) => { const q = pts[(i + 1) % pts.length]; return s + Math.hypot(q[0] - p[0], q[1] - p[1]); }, 0);
const pathOf = (pts, ox, oy, k) => 'M' + pts.map(([x, y]) => `${(ox + x * k).toFixed(1)},${(oy + y * k).toFixed(1)}`).join(' L') + ' Z';

// ---------- model ----------
function stoneInfo() {
  if (S.shape === 'none') return null;
  const [wr, dr, fac] = SHAPES[S.shape], st = STONES[S.stone];
  const L = S.stoneMm, W = S.stoneMm * wr, D = W * dr;
  const ct = fac * L * W * D * st[1];
  return { L, W, D, ct, name: st[0], sg: st[1], mohs: st[2], color: st[3] };
}
function compute() {
  const m = METALS[S.metal], st = stoneInfo(), notes = [], bom = [];
  let vol = 0, head = 0, dims = [];
  const n = S.setting === 'channel' ? S.count : 1;
  if (S.mode === 'ring') {
    const id = 11.63 + 0.8128 * S.us, od = id + 2 * S.thick, blank = Math.PI * (id + S.thick);
    const A = S.width * S.thick * PROFILES[S.profile];
    vol = A * blank;
    dims = [['Inner Ø', f2(id) + ' mm'], ['Outer Ø', f2(od) + ' mm'], ['Blank length', f1(blank) + ' mm'], ['UK / EU', `${UK[Math.round((id * Math.PI - 37.8) / 0.625)] ?? '?'} / ${Math.round(id * Math.PI)}`]];
    bom.push(`${m[0]} ${S.profile} stock ${f1(S.width)} × ${f1(S.thick)} mm, cut ${f1(blank + 0.5)} mm`);
    if (S.thick < 1.2) notes.push('Bands under 1.2 mm thick bend out of round in daily wear; 1.5 mm or more is safer for rings.');
    if (S.width > 6) notes.push('Wide band: size up about half a size for comfort, or use a comfort profile.');
    if (st && S.setting !== 'channel' && st.W > S.width + 2 && S.setting !== 'flush') notes.push('Stone is much wider than the band: build a head or gallery so it sits securely.');
    if (st && S.setting === 'flush') {
      if (st.mohs < 8) notes.push(`${st.name} (Mohs ${st.mohs}) is too soft for flush setting; burnishing pressure will chip it. Use a bezel.`);
      if (S.thick < st.D * 0.9) notes.push(`Flush setting needs metal about as deep as the stone: thicken the band to ${f1(st.D * 0.9 + 0.3)} mm or more.`);
      if (st.W > S.width - 1) notes.push('Flush-set stones need at least 0.5 mm of metal each side; widen the band.');
    }
    if (st && S.setting === 'channel') {
      if (st.W > S.width - 1.2) notes.push(`Channel walls need ≈ 0.6 mm each side: widen the band to ${f1(st.W + 1.2)} mm.`);
      const arc = n * st.L; if (arc > Math.PI * od * 0.5) notes.push('That many stones covers more than half the ring: consider a half-eternity layout.');
    }
  } else {
    const pts = outline(S.pShape, S.pH, S.pW);
    const a = area(pts), p = perim(pts);
    vol = a * S.pT;
    if (S.border === 'twisted') { vol += p * 2 * Math.PI * 0.25 * 0.25; bom.push(`Twisted border: 2 × 0.5 mm wire, ${f1(p * 1.15 + 5)} mm each`); }
    if (S.border === 'beaded') { vol += p * Math.PI * 0.45 * 0.45; bom.push(`Beaded wire 0.9 mm, ${f1(p + 3)} mm`); }
    if (S.bail === 'tube') { vol += Math.PI * (1.6 * 1.6 - 1.1 * 1.1) * 6; bom.push('Tube bail: 3.2 mm OD tubing × 6 mm'); }
    if (S.bail === 'loop') { vol += Math.PI * 0.5 * 0.5 * Math.PI * 5; bom.push('Jump ring bail: 1.0 mm wire, 4 mm ID'); }
    dims = [['Outline', `${f1(S.pW)} × ${f1(S.pH)} mm`], ['Face area', f1(a) + ' mm²'], ['Perimeter', f1(p) + ' mm'], ['Sheet', f1(S.pT) + ' mm']];
    bom.unshift(`${m[0]} sheet ${f1(S.pT)} mm, at least ${Math.ceil(S.pW + 4)} × ${Math.ceil(S.pH + 4)} mm`);
    if (st && st.W > S.pW - 3) notes.push('Stone nearly fills the pendant: leave 1.5 mm of metal around the setting.');
    if (S.pT < 0.8) notes.push('Sheet under 0.8 mm flexes and dents; use 1.0 mm or back it with a frame.');
  }
  if (st) {
    const per = Math.PI * (st.W + st.L) / 2;
    if (S.setting === 'bezel') { const h = Math.max(1.5, st.D * 0.45); head = per * h * 0.4 + st.W * st.L * 0.6; bom.push(`Fine silver bezel 0.4 × ${f1(h)} mm, ${f1(per + 0.4 * Math.PI)} mm long`); }
    if (S.setting.endsWith('prong')) { const k = +S.setting[0], pd = Math.min(1.5, Math.max(0.7, st.W * 0.14)); head = k * Math.PI * (pd / 2) ** 2 * (st.D + 2.5) + per * 0.8 * 0.8; bom.push(`${k} prongs of ${f1(pd)} mm wire, ${f1(st.D + 3)} mm each, or a ${k}-claw ${f1(st.W)} mm head`); }
    if (S.setting === 'flush') bom.push(`Seat: ${f2(st.W - 0.15)} mm hart bur; pilot drill ${f1(st.W * 0.5)} mm`);
    if (S.setting === 'channel') bom.push(`Groove bur ≈ ${f1(st.W * 0.95)} mm bearing cutter`);
    bom.push(`${n} × ${st.name} ${S.shape} ${f1(st.L)}${st.L !== st.W ? ' × ' + f1(st.W) : ''} mm (≈ ${f2(st.ct)} ct each)`);
    if (st.mohs < 7 && S.mode === 'ring') notes.push(`${st.name} is soft (Mohs ${st.mohs}) for a ring worn daily: a protective bezel is recommended.`);
    if (['Opal', 'Emerald', 'Tanzanite'].includes(st.name)) notes.push(`${st.name}: never heat, pickle or ultrasonic-clean once set.`);
  }
  vol += head * (S.mode === 'ring' ? 1 : 1);
  const grams = vol / 1000 * m[1];
  bom.push(`Solder: ${S.mode === 'ring' ? 'hard (shank seam), medium (head)' : 'medium (bezel), easy (bail)'}`);
  const waxG = vol / 1000 * 1.0;
  const cost = S.price > 0 || S.stonePrice > 0 || S.labour > 0 ? grams * 1.08 * S.price + S.stonePrice * (st ? n : 0) + S.labour : 0;
  return { m, st, n, vol, grams, waxG, dims, notes, bom, cost };
}

// ---------- drawing (figure DSL, rendered by app.js) ----------
function draw(R) {
  const it = [], T = (t, x, y, c = 'muted', a = 's', z = 10) => it.push({ t, x, y, c, a, z });
  const mc = R.m[2], st = R.st, sc = st ? st.color : '#fff';
  const dim = (x1, y1, x2, y2, label, side = -1) => {
    it.push({ l: [x1, y1, x2, y2], s: 'mith', w: 0.8 });
    const a = Math.atan2(y2 - y1, x2 - x1), h = 4;
    for (const [x, y, d] of [[x1, y1, 1], [x2, y2, -1]]) it.push({ p: `M${x + d * h * Math.cos(a - 0.4)},${y + d * h * Math.sin(a - 0.4)} L${x},${y} L${x + d * h * Math.cos(a + 0.4)},${y + d * h * Math.sin(a + 0.4)}`, s: 'mith', w: 0.8 });
    T(label, (x1 + x2) / 2, (y1 + y2) / 2 + (side < 0 ? -4 : 11), 'mith', 'm', 9);
  };
  if (S.mode === 'ring') {
    const id = 11.63 + 0.8128 * S.us, od = id + 2 * S.thick;
    const k = Math.min(185 / (od + (st && S.setting !== 'flush' && S.setting !== 'channel' ? st.D + 4 : 2)), 165 / od), cx = 92;
    const ro = od / 2 * k, ri = id / 2 * k, cy = 209 - ro;
    it.push({ p: `M${cx - ro},${cy} a${ro},${ro} 0 1,0 ${2 * ro},0 a${ro},${ro} 0 1,0 ${-2 * ro},0 Z M${cx - ri},${cy} a${ri},${ri} 0 1,1 ${2 * ri},0 a${ri},${ri} 0 1,1 ${-2 * ri},0 Z`, f: mc, o: 0.85 });
    it.push({ c: [cx, cy, (ro + ri) / 2], s: 'ember', w: 0.7, d: true, o: 0.7 });
    dim(cx - ri, cy, cx + ri, cy, `ID ${f2(id)}`);
    dim(cx - ro, cy + ro + 12, cx + ro, cy + ro + 12, `OD ${f2(od)}`, 1);
    if (st) {
      const top = cy - ro, w = st.W * k, crown = st.D * 0.28 * k, pav = st.D * 0.72 * k, gy = top - pav - 2;
      if (S.setting === 'flush') {
        const g = top + 2; it.push({ p: `M${cx - w / 2},${g} L${cx + w / 2},${g} L${cx},${g + Math.min(pav, (ro - ri) * 0.9)} Z`, f: sc, o: 0.55 }, { p: `M${cx - w / 2},${g} L${cx + w / 2},${g}`, s: 'ink', w: 0.8 });
      } else if (S.setting === 'channel') {
        it.push({ p: `M${cx - w / 2},${top + 1} L${cx - w * 0.35},${top - crown} L${cx + w * 0.35},${top - crown} L${cx + w / 2},${top + 1} Z`, f: sc, o: 0.6 });
      } else {
        const shp = S.shape === 'cabochon' ? `M${cx - w / 2},${gy} Q${cx - w / 2},${gy - crown * 2.6} ${cx},${gy - crown * 2.6} Q${cx + w / 2},${gy - crown * 2.6} ${cx + w / 2},${gy} Z`
          : `M${cx - w / 2},${gy} L${cx - w * 0.28},${gy - crown} L${cx + w * 0.28},${gy - crown} L${cx + w / 2},${gy} L${cx},${gy + pav} Z`;
        it.push({ p: shp, f: sc, o: 0.6 }, { p: shp, s: 'ink', w: 0.8 });
        if (S.setting === 'bezel') {
          it.push({ p: `M${cx - w / 2 - 2},${top + 1} L${cx - w / 2 - 2},${gy - crown * 0.6} M${cx + w / 2 + 2},${top + 1} L${cx + w / 2 + 2},${gy - crown * 0.6}`, s: mc, w: 3 });
          it.push({ p: `M${cx - w / 2 - 3},${gy + pav * 0.2} L${cx + w / 2 + 3},${gy + pav * 0.2} L${cx + w / 2 + 3},${top + 2} L${cx - w / 2 - 3},${top + 2} Z`, f: mc, o: 0.55 });
        } else {
          const kk = +S.setting[0], xs = kk === 4 ? [-0.5, 0.5] : [-0.5, 0, 0.5];
          for (const xx of xs) { const x = cx + xx * (w + 3); it.push({ p: `M${x},${top + 1} L${x},${gy - crown * 0.8}`, s: mc, w: 2.4 }); }
          it.push({ p: `M${cx - w * 0.35},${top + 1} L${cx - w * 0.2},${gy + pav * 0.6} L${cx + w * 0.2},${gy + pav * 0.6} L${cx + w * 0.35},${top + 1}`, s: mc, w: 1.6 });
        }
      }
      T(`${st.name} ${f1(st.L)}${st.L !== st.W ? '×' + f1(st.W) : ''} mm`, 255, 30, 'ink', 'm', 9);
    }
    T('FRONT', 8, 14, 'faint', 's', 9);
    // top view
    const k2 = Math.min(110 / Math.max(od, 1), 150 / Math.max(S.width + 8, (st ? st.L + 4 : 0), 1)), tx = 255, ty = 110, half = od / 2 * k2, wy = S.width / 2 * k2;
    it.push({ r: [tx - half, ty - wy, half * 2, wy * 2], f: mc, o: 0.8 });
    for (let i = 1; i < 6; i++) it.push({ l: [tx - half + i * half / 3, ty - wy, tx - half + i * half / 3, ty + wy], s: 'void', w: 0.6, o: 0.25 });
    dim(tx + half + 10, ty - wy, tx + half + 10, ty + wy, '', 1); T(`${f1(S.width)}`, tx + half + 14, ty + 3, 'mith', 's', 9);
    if (st) {
      const nn = R.n, step = st.L * k2 * (S.setting === 'channel' ? 1 : 0), start = -(nn - 1) / 2 * step;
      for (let i = 0; i < nn; i++) {
        const ox = tx + (S.setting === 'channel' ? start + i * step : 0);
        const pts = outline(S.shape, S.setting === 'channel' ? st.W : st.L, S.setting === 'channel' ? st.L : st.W);
        const pd = pathOf(pts, ox, ty, k2);
        if (S.setting === 'bezel') it.push({ p: pathOf(outline(S.shape, st.L + 1.4, st.W + 1.4), ox, ty, k2), f: mc, s: 'ink', w: 0.6 });
        it.push({ p: pd, f: sc, o: 0.7 }, { p: pd, s: 'ink', w: 0.7 });
        if (S.setting.endsWith('prong')) { const kk = +S.setting[0]; for (let j = 0; j < kk; j++) { const a = (j / kk) * 2 * Math.PI + (kk === 4 ? Math.PI / 4 : 0); it.push({ c: [ox + Math.cos(a) * st.W / 2 * k2, ty + Math.sin(a) * st.L / 2 * k2, Math.max(2, st.W * 0.07 * k2)], f: mc, s: 'ink', w: 0.5 }); } }
      }
      if (S.setting === 'channel') it.push({ l: [tx - half, ty - st.L / 2 * k2 - 1, tx + half, ty - st.L / 2 * k2 - 1], s: mc, w: 2 }, { l: [tx - half, ty + st.L / 2 * k2 + 1, tx + half, ty + st.L / 2 * k2 + 1], s: mc, w: 2 });
    }
    T('TOP', 186, 14, 'faint', 's', 9);
    // profile inset
    const pk = 7, px = 255, py = 198, pw = S.width * pk / 2, ph = S.thick * pk;
    const prof = { flat: `M${px - pw},${py} L${px + pw},${py} L${px + pw},${py - ph} L${px - pw},${py - ph} Z`, 'D-shape': `M${px - pw},${py} L${px + pw},${py} Q${px + pw},${py - ph * 1.3} ${px},${py - ph * 1.3} Q${px - pw},${py - ph * 1.3} ${px - pw},${py} Z`,
      comfort: `M${px - pw},${py - ph * 0.15} Q${px},${py + ph * 0.25} ${px + pw},${py - ph * 0.15} Q${px + pw},${py - ph * 1.25} ${px},${py - ph * 1.25} Q${px - pw},${py - ph * 1.25} ${px - pw},${py - ph * 0.15} Z`, knife: `M${px - pw},${py} L${px + pw},${py} L${px},${py - ph * 1.4} Z` }[S.profile];
    it.push({ p: prof, f: mc, o: 0.85 });
    T(`${S.profile} ${f1(S.width)}×${f1(S.thick)}`, px, py + 14, 'muted', 'm', 9);
  } else {
    const pts = outline(S.pShape, S.pH, S.pW), k = Math.min(190 / (S.pH + 10), 220 / (S.pW + 10)), cx = 150, cy = 128;
    it.push({ p: pathOf(pts, cx, cy, k), f: R.m[2], o: 0.85 });
    if (S.border === 'twisted') it.push({ p: pathOf(outline(S.pShape, S.pH - 1.2, S.pW - 1.2), cx, cy, k), s: 'void', w: 2.2, d: true, o: 0.5 });
    if (S.border === 'beaded') { const raw = outline(S.pShape, S.pH - 1.2, S.pW - 1.2); const bp = resample(raw, Math.round(perim(raw) / 1.2)); bp.forEach(([x, y]) => it.push({ c: [cx + x * k, cy + y * k, Math.max(1.2, 0.45 * k)], f: 'void', o: 0.45 })); }
    const topY = Math.min(...pts.map(p => p[1])) * k + cy;
    if (S.bail === 'tube') it.push({ r: [cx - 3.2 * k / 2, topY - 3.2 * k, 3.2 * k, 3.2 * k], f: R.m[2], s: 'ink', w: 0.6 }, { c: [cx, topY - 1.6 * k, 1.1 * k], f: 'void' });
    if (S.bail === 'loop') it.push({ c: [cx, topY - 2.6 * k, 2.5 * k], s: R.m[2], w: Math.max(1.5, k) });
    if (st) {
      if (S.setting === 'bezel' || S.setting === 'flush' || S.setting === 'channel') it.push({ p: pathOf(outline(S.shape, st.L + 1.4, st.W + 1.4), cx, cy, k), f: R.m[2], s: 'ink', w: 0.6 });
      const sp = pathOf(outline(S.shape, st.L, st.W), cx, cy, k);
      it.push({ p: sp, f: sc, o: 0.75 }, { p: sp, s: 'ink', w: 0.7 });
      if (S.setting.endsWith('prong')) { const kk = +S.setting[0]; for (let j = 0; j < kk; j++) { const a = (j / kk) * 2 * Math.PI + (kk === 4 ? Math.PI / 4 : 0); it.push({ c: [cx + Math.cos(a) * st.W / 2 * k, cy + Math.sin(a) * st.L / 2 * k, Math.max(2, st.W * 0.07 * k)], f: R.m[2], s: 'ink', w: 0.5 }); } }
    }
    const minX = Math.min(...pts.map(p => p[0])) * k + cx, maxX = Math.max(...pts.map(p => p[0])) * k + cx, maxY = Math.max(...pts.map(p => p[1])) * k + cy;
    dim(minX, maxY + 12, maxX, maxY + 12, `${f1(S.pW)} mm`, 1);
    dim(maxX + 14, topY, maxX + 14, maxY, '', 1); T(`${f1(S.pH)}`, maxX + 18, cy + 3, 'mith', 's', 9);
  }
  return { cap: '', w: 340, h: 240, items: it };
}

// ---------- UI ----------
const seg = (key, opts, labels) => `<div class="seg">${opts.map((o, i) => `<button data-k="${key}" data-v="${esc(o)}" class="${String(S[key]) === String(o) ? 'on' : ''}">${esc(labels ? labels[i] : o)}</button>`).join('')}</div>`;
// AUTO holds the values the auto-fit engine is driving right now; MIN_KEYS are only raised to a minimum, so they stay editable
let AUTO = {};
const MIN_KEYS = ['wTop', 'tTop', 'tBot'];
const slider = (key, label, min, max, step, unit = 'mm') => {
  const a = AUTO[key], locked = a !== undefined && !MIN_KEYS.includes(key), v = a !== undefined ? a : S[key];
  const tag = a !== undefined ? `<i style="font-style:normal;color:var(--mith);font-size:10px;letter-spacing:.08em;margin-left:6px">${locked ? 'AUTO' : 'AUTO MIN'}</i>` : '';
  return `<label><span>${label}${tag}<b id="v-${key}">${v}${unit ? ' ' + unit : ''}</b></span><input type="range" data-k="${key}" min="${min}" max="${max}" step="${step}" value="${v}" ${locked ? 'disabled aria-disabled="true"' : ''}></label>`;
};
const select = (key, label, arr) => `<label><span>${label}</span><select data-k="${key}">${arr.map((a, i) => `<option value="${i}" ${+S[key] === i ? 'selected' : ''}>${esc(a[0])}</option>`).join('')}</select></label>`;
const num = (key, label) => `<label><span>${label}</span><input class="field" style="width:100%;margin:0" type="number" min="0" step="any" inputmode="decimal" data-k="${key}" value="${S[key] || ''}" placeholder="0"></label>`;

function spec3() {
  const R = build3();
  return [`TELCHAR FORGE · 3D ${R.piece} spec`, `Metal: ${R.m[0]}`, ...(R.piece === 'ring' || R.piece === 'signet' ? [`US ${S.us} · ID ${f2(R.id)} mm`] : []), ...(S.shrink ? [`STL scaled ${f2(100 + S.shrink)}% for casting shrinkage`] : []), `Metal volume ${f1(R.metalVol)} mm³ · weight ${f2(R.grams)} g`,
    ...R.bom.map(b => ' - ' + b), ...(R.notes.length ? ['Checks:', ...R.notes.map(n => ' - ' + (n.t || n))] : []), ...(R.cost ? [`Quote estimate: ${R.cost.toFixed(2)}`] : [])].join('\n');
}
function specText(R) {
  return [`TELCHAR FORGE · ${S.mode === 'ring' ? 'Ring' : 'Pendant'} spec`, `Metal: ${R.m[0]}`, ...R.dims.map(([k, v]) => `${k}: ${v}`),
    `Est. metal weight: ${f2(R.grams)} g (volume ${f1(R.vol)} mm³)`, `Wax model ≈ ${f2(R.waxG)} g`,
    R.st ? `Stone: ${R.n} × ${R.st.name} ${S.shape} ${f1(R.st.L)} mm, ≈ ${f2(R.st.ct * R.n)} ct total, ${S.setting}` : 'No stone',
    'Bill of materials:', ...R.bom.map(b => ' - ' + b), ...(R.notes.length ? ['Notes:', ...R.notes.map(n => ' - ' + n)] : []),
    ...(R.cost ? [`Quote estimate: ${R.cost.toFixed(2)}`] : [])].join('\n');
}


// ---------- auto-fit engine ----------
// Derives the sizes a bench jeweller would choose from the stone, the band and the metal.
// Returns an effective copy of the design; E.__auto lists every value it set.
const clamp = (x, a, b) => Math.max(a, Math.min(b, x)), r1 = x => Math.round(x * 10) / 10, r2 = x => Math.round(x * 100) / 100, floor05 = x => Math.floor(x * 20 + 1e-9) / 20;
function autoFit(S) {
  const E = { ...S }, A = {};
  E.__auto = A;
  if (!S.auto || S.mode !== 'ring3d') return E;
  const piece = S.piece || 'ring', soft = [0, 1, 10, 11].includes(+S.metal);
  const hasStone = (piece === 'ring' && S.style !== 'eternity') || piece === 'pendant' || (piece === 'earring' && S.eType === 'stud') || (piece === 'signet' && S.sigStone);
  if (hasStone && S.cut3 !== 'none' && S.head !== 'none') {
    const gd = G3().gemDims(S.cut3, S.stoneMm);
    // girdle just high enough for the culet to clear the band (a halo needs room for its gallery)
    A.setH = E.setH = r1(gd.pav + (piece === 'ring' ? (S.style === 'halo' ? 1.2 : 0.8) : 0.5));
    // prongs ≈ 13% of the stone's width, thicker in soft metals
    A.prongD = E.prongD = r2(clamp(gd.W * 0.13 + (soft ? 0.1 : 0), 0.8, 1.6));
    A.bezelWall = E.bezelWall = r2((gd.W < 5 ? 0.4 : gd.W < 9 ? 0.5 : 0.6) + (soft ? 0.1 : 0));
    if (piece === 'ring') {
      const wMin = S.style === 'solitaire' ? 1.8 : 2.2, tMin = S.stoneMm >= 8 || S.style !== 'solitaire' ? 1.8 : 1.6;
      if (S.wTop < wMin) A.wTop = E.wTop = wMin;
      if (S.tTop < tMin) A.tTop = E.tTop = tMin;
      if (S.style === 'halo') A.meleeMm = E.meleeMm = floor05(clamp(gd.W * 0.18, 0.9, 1.8));
    }
  }
  if (piece === 'ring' && S.style !== 'eternity' && S.pave) {
    // the largest melee that still fits one row with 0.35 mm of metal each side
    const fit = floor05(clamp(Math.min(E.wTop, E.wBot) - 0.7, 0.9, 1.8));
    A.meleeMm = E.meleeMm = A.meleeMm !== undefined ? Math.min(A.meleeMm, fit) : fit;
    if (E.tTop < 1.6) A.tTop = E.tTop = 1.6;
    // leave 0.45 mm of metal under every pavé seat
    const md = G3().gemDims('round', E.meleeMm), need = Math.ceil((2 * md.girdle + 0.05 + md.pav + 0.45) * 10) / 10;
    if (E.tTop < need) A.tTop = E.tTop = need;
    if (S.paveDeg > 60 && E.tBot < need) A.tBot = E.tBot = need;
  }
  if (piece === 'ring' && S.cathedral && S.style !== 'three' && S.style !== 'eternity' && E.wTop < 2.2) A.wTop = E.wTop = 2.2;
  if (piece === 'ring' && S.style === 'eternity') {
    A.eternMm = E.eternMm = floor05(clamp(Math.min(S.wTop, S.wBot) - 0.6, 1, 5));
    const md = G3().gemDims('round', E.eternMm), need = Math.ceil((2 * md.girdle + 0.05 + md.pav + 0.45) * 10) / 10;
    if (E.tTop < need) A.tTop = E.tTop = need;
    if (E.tBot < need) A.tBot = E.tBot = need;
  }
  return E;
}

// ---------- 3D ring (Forge 2.0) ----------
const G3 = () => window.TelcharGeo, R3 = () => window.TelcharRender;
let cam3 = null, scene3 = null, last3 = null;
window.__forgeS = () => S;
let hist = [], fut = [], lastJs = null, lastT = 0;
function build3() { return build3With(autoFit(S)); }
const shade = (hex, k) => '#' + [1, 3, 5].map(i => Math.round(parseInt(hex.slice(i, i + 2), 16) * k).toString(16).padStart(2, '0')).join('');
function build3With(S) {
  const D = { us: S.us, profile: S.profile, wTop: S.wTop, wBot: S.wBot, tTop: S.tTop, tBot: S.tBot, cut: S.cut3, stoneMm: S.stoneMm, head: S.head, setH: S.setH, prongD: S.prongD || 0,
    bezelWall: S.bezelWall, style: S.style, pave: S.style !== 'eternity' && S.pave, paveDeg: S.paveDeg, meleeMm: S.meleeMm, sideRatio: S.sideRatio, etern: S.etern, eternMm: S.eternMm, cathedral: S.cathedral, bridge: S.bridge, engr: S.engr, engrH: S.engrH, engrMirror: S.engrMirror };
  const piece = S.piece || 'ring';
  Object.assign(D, { piece, sigShape: S.sigShape, sigL: S.sigL, sigW: S.sigW, sigT: S.sigT, sigStone: S.sigStone, bId: S.bId, bW: S.bW, bT: S.bT, cuffGap: S.cuffGap,
    pShape3: S.pShape3, pL: S.pL, pWd: S.pWd, plT: S.plT, eType: S.eType, hoopD: S.hoopD, hoopT: S.hoopT });
  const r = G3().buildPiece(D), m = METALS[S.metal], st = STONES[S.stone], ml = STONES[S.meleeGem];
  last3 = r;
  const rawVol = r.meshes.filter(x => x.kind === 'metal').reduce((a, x) => a + Math.abs(G3().volume(x.t)), 0), metalVol = Math.max(0, rawVol - r.info.seat);
  const gemColor = g => g.melee || g.part === 'Eternity stones' ? ml : st;
  scene3 = [...r.meshes.map(x => ({ ...x, color: x.kind === 'engrave' ? shade(m[2], 0.35) : m[2] })), ...r.gems.map(x => ({ ...x, color: gemColor(x)[3] }))];
  const tris = scene3.reduce((a, x) => a + x.t.length / 9, 0);
  const id = G3().ringId(S.us), notes = [], bom = [];
  const note = (t, fix) => notes.push(fix ? { t, label: fix[0], set: fix[1] } : t);
  const ctOf = g => Math.abs(G3().volume(g.t)) / 1000 * gemColor(g)[1] * 5 * 1.1;
  const groups = r.gems.map(g => ({ part: g.part, count: g.count, ct: ctOf(g), gem: gemColor(g) }));
  const centre = groups.find(g => g.part === 'Centre stone'), ct = centre ? centre.ct : 0, tcw = groups.reduce((a, g) => a + g.ct, 0);
  const stones = groups.reduce((a, g) => a + g.count, 0);
  const isRing = piece === 'ring', eter = isRing && S.style === 'eternity';
  const hasStone = isRing || piece === 'pendant' || (piece === 'earring' && S.eType === 'stud') || (piece === 'signet' && S.sigStone);
  const gd = hasStone && !eter && S.cut3 !== 'none' && S.head !== 'none' ? G3().gemDims(S.cut3, S.stoneMm) : null;
  const pd = S.prongD || (gd ? Math.min(1.4, Math.max(0.7, gd.W * 0.13)) : 0);
  if ((isRing || piece === 'signet') && S.tBot < 1.2) note('Shank under 1.2 mm thick at the base will bend out of round; 1.4 mm or more is safer.', ['Thicken base to 1.4 mm', { tBot: 1.4 }]);
  if (isRing && Math.min(S.wTop, S.wBot) < 1.6) note('Bands under 1.6 mm wide are fragile and hard to size.', ['Widen to 1.8 mm', { wTop: Math.max(S.wTop, 1.8), wBot: Math.max(S.wBot, 1.8) }]);
  if (gd && S.head.startsWith('prong') && pd < 0.8) note(`Prongs of ${f1(pd)} mm are thin for a ring; 0.9 mm or more holds better and survives re-tipping.`, ['Use 0.9 mm prongs', { prongD: 0.9 }]);
  if (gd && st[2] < 7) note(`${st[0]} (Mohs ${st[2]}) is soft for a daily ring: a bezel protects it best.`, ['Switch to a bezel', { head: 'bezel' }]);
  if (gd && S.head !== 'bezel' && S.setH > gd.pav + 3.5) note('A tall head snags on clothing; lower the setting height or choose a basket head.', [`Lower to ${f1(gd.pav + 2)} mm`, { setH: Math.round((gd.pav + 2) * 10) / 10 }]);
  if (gd && ['Opal', 'Emerald', 'Tanzanite'].includes(st[0])) notes.push(`${st[0]}: set after all soldering and never pickle or ultrasonic it.`);
  const usesMelee = isRing && !eter && (S.style === 'halo' || S.pave);
  if (usesMelee && S.meleeMm < 1.0) note('Melee under 1.0 mm is slow to set and hard to match; 1.1 to 1.5 mm is the trade standard.', ['Use 1.1 mm melee', { meleeMm: 1.1 }]);
  if (usesMelee && ml[2] < 7.5) note(`${ml[0]} melee (Mohs ${ml[2]}) will scuff and chip in pavé; diamond, moissanite, sapphire or ruby wear far better.`, ['Use diamond melee', { meleeGem: 0 }]);
  if (isRing && S.pave && !eter && r.info.pave && !r.info.pave.count) note(`The band is too narrow for ${f1(S.meleeMm)} mm pavé: widen the top to at least ${f1(S.meleeMm + 0.7)} mm or use smaller melee.`, [`Widen top to ${f1(Math.ceil((S.meleeMm + 0.7) * 10) / 10)} mm`, { wTop: Math.ceil((S.meleeMm + 0.7) * 10) / 10 }]);
  if (isRing && S.pave && !eter && r.info.pave?.count && S.tTop < 1.6) note('Pavé needs depth for the seats: make the shank at least 1.6 mm thick at the top.', ['Thicken top to 1.6 mm', { tTop: 1.6 }]);
  if (eter) {
    if (!r.info.eternity.count) note(`Stones of ${f1(S.eternMm)} mm don't fit this band: widen it to ${f1(S.eternMm + 0.8)} mm.`, [`Widen band to ${f1(S.eternMm + 0.8)} mm`, { wTop: Math.ceil((S.eternMm + 0.8) * 10) / 10, wBot: Math.ceil((S.eternMm + 0.8) * 10) / 10 }]);
    else if (S.eternMm > Math.min(S.wTop, S.wBot) - 0.6) note('Leave at least 0.3 mm of metal each side of eternity stones.', [`Widen band to ${f1(S.eternMm + 0.6)} mm`, { wTop: Math.ceil((S.eternMm + 0.6) * 10) / 10, wBot: Math.ceil((S.eternMm + 0.6) * 10) / 10 }]);
    if (S.etern === 'full') notes.push('A full eternity cannot be resized: confirm the finger size with a sizing gauge before casting.');
  }
  if (isRing && tcw > 1.2 && S.tTop < 1.8) note(`${f2(tcw)} ct on top is heavy: thicken the top of the shank to 1.8 mm or more so it does not spin or bend.`, ['Thicken top to 1.8 mm', { tTop: 1.8 }]);
  if (piece === 'signet') {
    if (S.sigT < 1.5) note('A face under 1.5 mm deep is too shallow for a seal; allow 2 mm or more for deep intaglio engraving.', ['Deepen face to 2 mm', { sigT: 2 }]);
    if (S.sigW > S.sigL * 1.25) note('A face much wider than it is long overhangs the finger; most signets are as long as or longer than they are wide.', ['Match width to length', { sigW: S.sigL }]);
    notes.push('Seals are engraved in reverse (mirror image) so the impression reads correctly in wax.');
    bom.push(`Signet face: ${S.sigShape} ${f1(S.sigL)} × ${f1(S.sigW)} mm, ${f1(S.sigT)} mm deep, ${f1(r.info.face.area)} mm² to engrave`);
  }
  if (piece === 'bangle') {
    if (S.bT < 1.6) note('Bangles under 1.6 mm thick dent and go oval in wear; 2 mm or more is safer.', ['Thicken to 2 mm', { bT: 2 }]);
    if (S.cuffGap > 0 && S.cuffGap < 25) note('A cuff opening under 25° is hard to slip over the wrist; most cuffs open 25° to 40°.', ['Open to 30°', { cuffGap: 30 }]);
    if (S.cuffGap === 0 && S.bId < 58) notes.push('A closed bangle must pass over the knuckles: measure the hand at its widest with the fingers together.');
    if (S.cuffGap > 0) notes.push('Work-harden a cuff after shaping (planish or tumble) so it keeps its spring.');
    bom.push(`${S.cuffGap > 0 ? 'Cuff' : 'Bangle'}: ${m[0]} ${S.profile} stock ${f1(S.bW)} × ${f1(S.bT)} mm, cut ${f1(Math.PI * (S.bId + S.bT) * (1 - S.cuffGap / 360) + (S.cuffGap > 0 ? 0 : 0.5))} mm`);
  }
  if (piece === 'pendant') {
    if (S.plT < 0.8) note('Plates under 0.8 mm flex and dent; use 1.0 mm or more.', ['Thicken to 1 mm', { plT: 1 }]);
    if (gd && gd.W > S.pWd - 2) note('The stone nearly fills the plate: leave at least 1 mm of metal around the setting.', ['Widen the plate', { pWd: Math.ceil(gd.W + 2.5) }]);
    bom.push(`Plate: ${m[0]} ${S.pShape3} ${f1(S.pL)} × ${f1(S.pWd)} mm, ${f1(S.plT)} mm thick`, 'Bail: 1.1 mm wire jump ring, 4.2 mm OD, soldered closed');
  }
  if (piece === 'earring') {
    if (S.eType === 'hoop') {
      if (S.hoopT < 1.2) note('Hoops under 1.2 mm tube bend easily; use 1.5 mm or more, or hollow tube for big hoops.', ['Use 1.5 mm wire', { hoopT: 1.5 }]);
      bom.push(`2 × hoop ${f1(S.hoopD)} mm Ø in ${f1(S.hoopT)} mm wire, ${f1(Math.PI * S.hoopD * 0.94)} mm each`, '2 × 0.8 mm latch posts');
    } else bom.push('2 × 0.8 mm (20 ga) posts, 10 mm long, with friction or screw backs');
    if (gd && gd.L > 9) notes.push('Studs over 9 mm tip forward on the ear: add a larger back or a post nearer the top.');
  }
  if (isRing || piece === 'signet') bom.push(`Shank: ${m[0]} ${S.profile}, ${f1(S.wTop)}→${f1(S.wBot)} mm wide, ${f1(S.tTop)}→${f1(S.tBot)} mm thick, US ${S.us}`);
  if (gd) {
    bom.push(`Centre: ${st[0]} ${S.cut3} ${f1(gd.L)}${gd.L !== gd.W ? ' × ' + f1(gd.W) : ''} mm, ≈ ${f2(ct)} ct`);
    if (S.head.startsWith('prong') || S.head.startsWith('basket')) bom.push(`${S.head.endsWith('4') ? 4 : 6} prongs Ø ${f1(pd)} mm${S.head.startsWith('basket') ? ' with 2 gallery rails' : ''}; seat bur ${f2(gd.W * 0.95)} mm`);
    if (S.head === 'bezel') bom.push(`Bezel wall 0.5 mm around ${f1(gd.L)} × ${f1(gd.W)} mm seat`);
  }
  for (const g of groups) if (g.part !== 'Centre stone') {
    const size = g.part === 'Side stones' ? r.info.side.L : g.part === 'Eternity stones' ? S.eternMm : S.meleeMm;
    const cut = g.part === 'Side stones' ? r.info.side.cut : 'round';
    bom.push(`${g.part}: ${g.count} × ${g.gem[0]} ${cut} ${f1(size)} mm, ≈ ${f2(g.ct)} ct total; seat bur ${f2(size * 0.95)} mm`);
  }
  const beads = r.meshes.filter(x => /Beads|Halo|Pavé/.test(x.part)).length;
  if (stones > 1) bom.push(`Setting: ${stones} stones in total${r.info.pave?.count ? `, pavé in ${r.info.pave.rows} row${r.info.pave.rows > 1 ? 's' : ''}` : ''}${r.info.halo ? `, halo of ${r.info.halo.count}` : ''}; beads raised and bright-cut`);
  if (r.info.cathedral) bom.push(`${r.info.cathedral.arches ? `Cathedral: ${r.info.cathedral.arches} arches rising from the shoulders to the head` : ''}${r.info.cathedral.arches && r.info.cathedral.bridge ? '; ' : ''}${r.info.cathedral.bridge ? `under-bridge: ${r.info.cathedral.bridge} rails joining the prongs` : ''}`);
  const eg = r.info.engraving;
  if (eg) {
    bom.push(`Engraving "${S.engr.trim().toUpperCase()}" ${eg.where}: ${f1(eg.h)} mm letters over ${f1(eg.len)} mm; cut after casting and polishing`);
    if (!eg.fit) note(`The engraving is too long for its space, so the letters were shrunk to ${f1(eg.h)} mm.`);
    if (eg.h < 0.8) note(`Letters under 0.8 mm are hard to read and wear away quickly; shorten the text, or a laser engraver can manage down to about 0.5 mm.`);
  }
  bom.push(`Wax / resin model ≈ ${f2(metalVol / 1000)} g · cast ≈ ${f2(metalVol / 1000 * m[1] * 1.4)} g metal with sprue`);
  // fit and clearance: measured from the real stone positions
  const C = isRing ? G3().clearance(D, r.info) : null;
  if (C) {
    for (const pb of C.problems) {
      if (pb.kind === 'clash') {
        const side = pb.parts.includes('Side stones');
        note(`${pb.parts[0]} and ${pb.parts[1].toLowerCase()} ${pb.gap < 0 ? `overlap by ${f2(-pb.gap)} mm` : `are only ${f2(pb.gap)} mm apart`}: stones and prongs need at least 0.05 mm, and 0.2 mm is safer for setting.`,
          side ? ['Smaller side stones', { sideRatio: Math.max(0.3, r2(S.sideRatio - 0.1)) }] : pb.parts.includes('Pavé melee') ? ['Smaller melee', { meleeMm: Math.max(0.8, floor05(S.meleeMm - 0.2)), auto: false }] : null);
      }
      if (pb.kind === 'floor') {
        const md = G3().gemDims('round', pb.part === 'Eternity stones' ? S.eternMm : S.meleeMm), need = Math.ceil((2 * md.girdle + 0.05 + md.pav + 0.45) * 10) / 10;
        note(`The ${pb.part.toLowerCase()} seats leave ${pb.floor <= 0 ? 'no' : 'only ' + f2(pb.floor) + ' mm of'} metal inside the band; 0.4 mm is the minimum before the seats break through.`,
          [`Thicken band to ${f1(need)} mm`, pb.part === 'Eternity stones' || S.paveDeg > 60 ? { tTop: need, tBot: need } : { tTop: need }]);
      }
      if (pb.kind === 'culet') note(`The ${pb.part.toLowerCase()} culet sits ${pb.clear < 0 ? f2(-pb.clear) + ' mm inside' : 'only ' + f2(pb.clear) + ' mm above'} the band; it needs clearance or the stone will rock and chip.`,
        pb.part === 'Centre stone' && gd ? [`Raise head to ${f1(gd.pav + 0.8)} mm`, { setH: r1(gd.pav + 0.8) }] : null);
      if (pb.kind === 'gallery') note('The halo gallery sits on the band: raise the head so it clears.', gd ? [`Raise head to ${f1(gd.pav + 1.2)} mm`, { setH: r1(gd.pav + 1.2) }] : null);
    }
    scene3.push(...C.problems.filter(pb => pb.at).map(pb => ({ kind: 'marker', part: 'Problem', color: '#FF4D4D', t: G3().sphere(pb.at, 0.9, 6) })));
  }
  const pair = r.info.pair ? 2 : 1;
  const grams = metalVol / 1000 * m[1] * pair;
  const cost = S.price > 0 || S.stonePrice > 0 || S.labour > 0 ? grams * 1.08 * S.price + (gd ? S.stonePrice * pair : 0) + S.labour : 0;
  return { m, st, id, metalVol: metalVol * pair, ct, tcw: tcw * pair, stones: stones * pair, groups, tris, notes, bom, grams, cost, gd, eter, beads, piece, pair, info: r.info, C };
}
function draw3() {
  const cv = document.getElementById('cv3'); if (!cv || !scene3) return;
  const dpr = window.devicePixelRatio || 1, w = cv.clientWidth, h = cv.clientHeight;
  if (cv.width !== w * dpr) { cv.width = w * dpr; cv.height = h * dpr; }
  const id = G3().ringId(S.us), fy = last3?.info?.floorY ?? -id / 2 - S.tBot - 0.5;
  R3().fit(cam3, scene3);
  // GPU renderer when WebGL is available (smooth shading, true depth); the software renderer otherwise
  if (cv.__gl === undefined) { let gl = null; if (!window.__noGL) try { gl = cv.getContext('webgl', { antialias: true, premultipliedAlpha: false }); } catch (e) {} cv.__gl = gl; if (gl) cv.style.background = 'radial-gradient(ellipse at 50% 42%, #16222c, #05080b 75%)'; }
  if (cv.__gl) { try { R3().renderGL(cv.__gl, w, h, scene3, cam3, { wire: S.wire, floorY: fy }); return; } catch (e) { console.warn('WebGL render failed, using the software renderer', e); window.__noGL = true; setTimeout(() => rerender(true)); return; } }
  const ctx = cv.getContext('2d'); ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  R3().render(ctx, w, h, scene3, cam3, { wire: S.wire, floorY: fy });
}
function fitCam(R) {
  cam3 = R3().camera();
  if (R.info.target) { cam3.target = R.info.target.slice(); cam3.dist = Math.max(30, R.info.size * 2.5); }
}
function sizeRange(R) {
  const m = R.m, base = R.metalVol / R.pair;
  const vol = over => { const r = G3().buildPiece({ ...last3D(), ...over }); return r.meshes.reduce((a, x) => a + Math.abs(G3().volume(x.t)), 0) - (r.info.seat || 0); };
  const cur = vol({});
  if (R.piece === 'ring' || R.piece === 'signet') return [4, 5, 6, 7, 8, 9, 10, 11, 12].map(us => [`US ${us} · ${f1(G3().ringId(us))} mm`, (base + vol({ us }) - cur) / 1000 * m[1]]);
  if (R.piece === 'bangle') return [54, 57, 60, 63, 66, 69, 72].map(d => [`${d} mm ID`, (base + vol({ bId: d }) - cur) / 1000 * m[1]]);
  return [];
}
function last3D() {
  const S = autoFit(window.__forgeS());
  return { us: S.us, profile: S.profile, wTop: S.wTop, wBot: S.wBot, tTop: S.tTop, tBot: S.tBot, cut: S.cut3, stoneMm: S.stoneMm, head: S.head, setH: S.setH, prongD: S.prongD || 0,
    bezelWall: S.bezelWall, style: S.style, pave: S.style !== 'eternity' && S.pave, paveDeg: S.paveDeg, meleeMm: S.meleeMm, sideRatio: S.sideRatio, etern: S.etern, eternMm: S.eternMm, cathedral: S.cathedral, bridge: S.bridge, engr: S.engr, engrH: S.engrH, engrMirror: S.engrMirror,
    piece: S.piece, sigShape: S.sigShape, sigL: S.sigL, sigW: S.sigW, sigT: S.sigT, sigStone: S.sigStone, bId: S.bId, bW: S.bW, bT: S.bT, cuffGap: S.cuffGap,
    pShape3: S.pShape3, pL: S.pL, pWd: S.pWd, plT: S.plT, eType: S.eType, hoopD: S.hoopD, hoopT: S.hoopT };
}
const stoneCtl = (withStyle) => `<div class="ctl"><label><span>Cut</span>${seg('cut3', CUTS3)}</label>
    ${S.cut3 !== 'none' ? `${select('stone', 'Gem', STONES)}${slider('stoneMm', 'Stone length', 2, 14, 0.1)}
    <label><span>Head</span>${seg('head', HEADS.map(h => h[0]), HEADS.map(h => h[1]))}</label>
    ${S.head !== 'bezel' && S.head !== 'none' ? slider('setH', 'Setting height', 2, 8, 0.1) + slider('prongD', 'Prong Ø (0 = auto)', 0, 1.8, 0.05) : ''}
    ${S.head === 'bezel' ? slider('bezelWall', 'Bezel wall', 0.3, 1.2, 0.05) : ''}
    ${withStyle && S.style === 'three' ? slider('sideRatio', 'Side stones (× centre)', 0.3, 0.9, 0.05, '') : ''}` : ''}</div>`;
const sec = t => `<div class="sec" style="--accent:var(--ember)"><div class="eb">${t}</div></div>`;
function controls3() {
  const p = S.piece || 'ring', metal = select('metal', 'Metal', METALS);
  const shank = (extra = '') => `${sec('Shank')}<div class="ctl">${metal}${slider('us', 'US size', 3, 13, 0.25, '')}
    <label><span>Profile</span>${seg('profile', Object.keys(G3().PROFILES))}</label>${extra}</div>`;
  if (p === 'ring') return `${shank(slider('wTop', 'Width at top', 1.4, 8, 0.1) + slider('wBot', 'Width at base', 1.4, 8, 0.1) + slider('tTop', 'Thickness at top', 1.0, 3.5, 0.1) + slider('tBot', 'Thickness at base', 1.0, 3.5, 0.1))}
  ${sec('Style')}<div class="ctl"><label><span>Layout</span>${seg('style', STYLES.map(x => x[0]), STYLES.map(x => x[1]))}</label></div>
  ${S.style === 'eternity' ? `${sec('Eternity stones')}
  <div class="ctl"><label><span>Coverage</span>${seg('etern', ['half', 'full'], ['Half eternity', 'Full eternity'])}</label>${select('meleeGem', 'Gem', STONES)}${slider('eternMm', 'Stone size', 1.0, 5.0, 0.05)}</div>` : `
  ${sec('Centre stone & head')}${stoneCtl(true)}
  ${S.style !== 'three' && S.cut3 !== 'none' && S.head !== 'none' ? `${sec('Shoulders & gallery')}<div class="ctl">
    <label><span>Cathedral shoulders</span>${seg('cathedral', [false, true], ['Off', 'On'])}</label>
    <label><span>Under-bridge</span>${seg('bridge', [false, true], ['Off', 'On'])}</label>
    <p class="lab" style="margin:0;text-transform:none">Arches and bridge rails are grown from the head you set: they start inside the shank and end on the prongs or bezel, whatever the stone or height.</p></div>` : ''}
  ${sec('Accent melee')}
  <div class="ctl"><label><span>Pavé shoulders</span>${seg('pave', [false, true], ['Off', 'On'])}</label>
    ${S.pave ? slider('paveDeg', 'Pavé length', 15, 150, 5, '°') : ''}
    ${S.pave || S.style === 'halo' ? select('meleeGem', 'Melee gem', STONES) + slider('meleeMm', 'Melee size', 0.8, 2.5, 0.05) : ''}</div>`}`;
  if (p === 'signet') return `${shank(slider('wBot', 'Width at base', 1.4, 8, 0.1) + slider('tTop', 'Thickness at top', 1.0, 3.5, 0.1) + slider('tBot', 'Thickness at base', 1.0, 3.5, 0.1))}
  ${sec('Signet face')}<div class="ctl"><label><span>Shape</span>${seg('sigShape', G3().SIGNETS)}</label>${slider('sigL', 'Face length', 6, 22, 0.5)}${slider('sigW', 'Face width', 6, 22, 0.5)}${slider('sigT', 'Face depth', 0.8, 5, 0.1)}
    <label><span>Set a stone in the face</span>${seg('sigStone', [false, true], ['No', 'Yes'])}</label></div>
  ${S.sigStone ? sec('Stone') + stoneCtl(false) : ''}`;
  if (p === 'bangle') return `${sec('Bangle')}<div class="ctl">${metal}<label><span>Profile</span>${seg('profile', Object.keys(G3().PROFILES))}</label>
    ${slider('bId', 'Inner diameter', 45, 80, 0.5)}${slider('bW', 'Width', 1.5, 30, 0.5)}${slider('bT', 'Thickness', 1.0, 5, 0.1)}${slider('cuffGap', 'Cuff opening (0 = closed)', 0, 90, 1, '°')}</div>`;
  if (p === 'pendant') return `${sec('Pendant plate')}<div class="ctl">${metal}<label><span>Shape</span>${seg('pShape3', G3().PENDANTS)}</label>
    ${slider('pL', 'Length', 8, 50, 0.5)}${slider('pWd', 'Width', 8, 40, 0.5)}${slider('plT', 'Thickness', 0.5, 3, 0.1)}</div>
  ${sec('Stone')}${stoneCtl(false)}`;
  return `${sec('Earring (pair)')}<div class="ctl">${metal}<label><span>Type</span>${seg('eType', ['stud', 'hoop'], ['Stud', 'Hoop'])}</label>
    ${S.eType === 'hoop' ? slider('hoopD', 'Hoop diameter', 8, 60, 0.5) + slider('hoopT', 'Wire thickness', 0.8, 4, 0.1) : ''}</div>
  ${S.eType === 'stud' ? sec('Stone') + stoneCtl(false) : ''}`;
}
function fitPanel(C) {
  const row = (label, v, ok, warn) => `<div class="spec"><div class="lab">${label}</div><b style="color:var(${v === undefined || v === Infinity ? '--muted' : v < ok ? '--ember' : v < warn ? '--gold' : '--mith'})">${v === undefined || v === Infinity ? '—' : f2(v) + ' mm'}</b></div>`;
  return `${sec('Fit & clearance')}<div class="readout">
    ${row('Closest stones', C.minGap, 0.05, 0.2)}${row('Thinnest seat floor', C.minFloor, 0.4, 0.6)}${row('Culet above band', C.minCulet, 0.15, 0.4)}${row('Halo gallery clearance', C.gallery, 0.15, 0.4)}</div>
    <p class="pad lab" style="margin-top:6px;text-transform:none">${C.problems.length ? 'Red markers in the 3D view show where to look.' : 'Measured from the real stone and seat positions: everything clears.'}</p>`;
}
function view3() {
  const R = build3();
  AUTO = autoFit(S).__auto;
  if (!cam3) fitCam(R);
  const allW = METALS.map(m => [m[0], R.metalVol / 1000 * m[1]]);
  const range = sizeRange(R), sc = 1 + S.shrink / 100, typ = SHRINK[S.metal];
  const ringish = R.piece === 'ring' || R.piece === 'signet';
  const headH = R.gd ? f1(S.head === 'bezel' ? R.gd.pav + 0.3 + R.gd.crown : Math.max(R.gd.pav + 0.4, S.setH) + R.gd.crown) + ' mm' : '—';
  const sizeCells = ringish ? `<div class="spec"><div class="lab">Inner Ø · US ${S.us}</div><b>${f2(R.id)} mm</b></div>
    <div class="spec"><div class="lab">UK / EU</div><b>${UK[Math.round((R.id * Math.PI - 37.8) / 0.625)] ?? '?'} / ${Math.round(R.id * Math.PI)}</b></div>`
    : R.piece === 'bangle' ? `<div class="spec"><div class="lab">Inner Ø</div><b>${f1(S.bId)} mm</b></div><div class="spec"><div class="lab">Inner circumference</div><b>${f1(S.bId * Math.PI)} mm</b></div>`
    : R.piece === 'pendant' ? `<div class="spec"><div class="lab">Size</div><b>${f1(S.pL)} × ${f1(S.pWd)} mm</b></div><div class="spec"><div class="lab">Plate</div><b>${f1(S.plT)} mm</b></div>`
    : `<div class="spec"><div class="lab">Per earring</div><b>${f2(R.grams / 2)} g</b></div><div class="spec"><div class="lab">${S.eType === 'hoop' ? 'Hoop' : 'Post'}</div><b>${S.eType === 'hoop' ? f1(S.hoopD) + ' mm Ø' : '0.8 × 10 mm'}</b></div>`;
  return `<div class="hdr" style="--accent:var(--ember)"><span style="width:12px"></span><div class="t"><div class="eb">Jewellery CAD · 3D</div><h2>The Forge</h2></div></div>
  <div class="pad" style="margin-bottom:8px">${seg('mode', ['ring3d', 'ring', 'pendant'], ['◉ 3D CAD', '◯ Ring plan', '◇ Pendant plan'])}</div>
  <div class="pad" style="margin-bottom:8px">${seg('piece', PIECES.map(x => x[0]), PIECES.map(x => x[1]))}</div>
  <div class="pad" style="margin-bottom:8px">${seg('auto', [true, false], ['⚙ Auto-fit on', 'Manual sizes'])}${S.auto && Object.keys(AUTO).length ? `<p class="lab" style="margin:6px 0 0;text-transform:none">Auto-fit is setting ${Object.keys(AUTO).map(k => ({ setH: 'head height', prongD: 'prongs', bezelWall: 'bezel wall', wTop: 'band width', tTop: 'band thickness', tBot: 'base thickness', meleeMm: 'melee', eternMm: 'stone size' }[k])).join(', ')}. Switch to manual to set them yourself.</p>` : ''}</div>
  <div class="cad" style="aspect-ratio:1/1;max-height:420px"><canvas id="cv3" style="width:100%;height:100%;display:block;cursor:grab" aria-label="3D model: drag to rotate, pinch or scroll to zoom"></canvas>
    <div style="position:absolute;left:8px;top:8px" class="lab">${R.tris.toLocaleString()} tris · drag to orbit</div>
    <div style="position:absolute;right:8px;top:4px;display:flex;gap:6px" class="seg"><button data-act="undo" aria-label="Undo" ${hist.length ? '' : 'disabled'}>↶</button><button data-act="redo" aria-label="Redo" ${fut.length ? '' : 'disabled'}>↷</button></div>
    <div style="position:absolute;left:8px;right:8px;bottom:8px;display:flex;gap:6px;flex-wrap:wrap" class="seg">
      ${Object.keys(R3().presets).map(k => `<button data-view="${k}">${k}</button>`).join('')}<button data-k="wire" data-v="${!S.wire}" class="${S.wire ? 'on' : ''}">wire</button></div></div>
  <div class="readout" style="margin-top:8px">
    <div class="spec"><div class="lab">Metal weight${R.pair > 1 ? ' · pair' : ''}</div><b style="font-size:20px">${f2(R.grams)} g</b></div>
    <div class="spec"><div class="lab">${R.stones > 1 ? 'Total carat · ' + R.stones + ' stones' : R.gd ? 'Centre stone' : 'Metal volume'}</div><b style="font-size:20px">${R.stones ? '≈ ' + f2(R.tcw) + ' ct' : f1(R.metalVol) + ' mm³'}</b></div>
    ${sizeCells}
    <div class="spec"><div class="lab">${R.stones > 1 && R.gd ? 'Centre stone' : 'Metal volume'}</div><b>${R.stones > 1 && R.gd ? '≈ ' + f2(R.ct) + ' ct' : f1(R.metalVol) + ' mm³'}</b></div>
    <div class="spec"><div class="lab">${R.gd ? 'Head height' : 'Wax model'}</div><b>${R.gd ? headH : f2(R.metalVol / 1000) + ' g'}</b></div>
    ${R.cost ? `<div class="spec" style="grid-column:1/-1"><div class="lab">Quote estimate</div><b style="font-size:20px">${R.cost.toFixed(2)}</b></div>` : ''}
  </div>
  ${R.notes.length ? `<div style="margin-top:12px"><div class="plate" style="--accent:var(--ember)"><div class="eb" style="--accent:var(--ember)">Manufacturability checks</div><ul class="pts" style="--c:var(--ember)">${R.notes.map((n, i) => typeof n === 'string' ? `<li data-m="!">${esc(n)}</li>` : `<li data-m="!">${esc(n.t)} <button class="tag" style="--c:var(--mith);margin-left:4px" data-fix="${i}">${esc(n.label)}</button></li>`).join('')}</ul>
      ${R.notes.filter(n => typeof n !== 'string').length > 1 ? `<button class="tag" style="--c:var(--mith);margin-top:8px" data-fix="all">Apply all fixes</button>` : ''}</div></div>` : `<div style="margin-top:12px"><div class="plate" style="--accent:var(--mith)"><div class="eb">Manufacturability checks</div><p class="small" style="margin:6px 0 0">All checks pass: walls, prongs and stone choice look workable.</p></div></div>`}
  ${R.C ? fitPanel(R.C) : ''}
  ${controls3()}
  ${(S.piece || 'ring') !== 'earring' ? `${sec('Engraving')}<div class="ctl">
    <label><span>Text ${S.piece === 'signet' && !S.sigStone ? '(monogram on the face)' : S.piece === 'pendant' ? '(back of the plate)' : '(inside the band)'}</span><input class="field" style="width:100%;margin:0" type="text" maxlength="30" data-k="engr" value="${esc(S.engr || '')}" placeholder="e.g. A & J 12.12.26 ♥" autocomplete="off"></label>
    ${slider('engrH', 'Letter height (0 = auto)', 0, 6, 0.1)}
    ${S.piece === 'signet' && !S.sigStone ? `<label><span>Cut as</span>${seg('engrMirror', [false, true], ['Monogram (reads normally)', 'Seal (mirror image)'])}</label>` : ''}
    <p class="lab" style="margin:0;text-transform:none">Block capitals, numbers and . , - ' / + & ♥ ∞. Shown as a guide in the model; engraving is cut by hand or laser after casting, so it is not in the STL.</p></div>` : ''}
  ${range.length ? `${sec(R.piece === 'bangle' ? 'Weight across sizes' : 'Weight across ring sizes')}
  <div class="tbl"><table><thead><tr><th>Size</th><th>${esc(R.m[0])}</th></tr></thead><tbody>${range.map(([n, g]) => `<tr><td>${n}</td><td>${f2(g)} g</td></tr>`).join('')}</tbody></table></div>` : ''}
  ${sec('Weight in every metal')}
  <div class="tbl"><table><thead><tr><th>Metal</th><th>Weight</th></tr></thead><tbody>${allW.map(([n, g]) => `<tr><td>${esc(n)}</td><td>${f2(g)} g</td></tr>`).join('')}</tbody></table></div>
  ${sec('Bill of materials')}
  <div class="plate" style="--accent:var(--silver)"><ul class="pts" style="--c:var(--silver);margin:0">${R.bom.map(b => `<li data-m="▸">${esc(b)}</li>`).join('')}</ul></div>
  ${sec('Quote')}
  <div class="ctl" style="grid-template-columns:repeat(3,minmax(0,1fr))">${num('price', 'Metal /g')}${num('stonePrice', 'Stone')}${num('labour', 'Labour')}</div>
  ${sec('Casting shrinkage')}
  <div class="ctl">${slider('shrink', 'Scale the STL up by', 0, 3, 0.05, '%')}
    <p class="small" style="margin:0">Metal shrinks as it cools in the flask. Typical for ${esc(R.m[0])}: about ${typ}%. ${S.shrink > 0 ? `The STL is exported at ${f2(sc * 100)}%${ringish ? `, so the print has an inner Ø of ${f2(R.id * sc)} mm and casts back to ${f2(R.id)} mm` : ''}.` : 'At 0% the STL is the finished size, for direct metal printing or a service that compensates for you.'}</p>
    ${S.shrink !== typ ? `<button class="tag" style="--c:var(--mith);justify-self:start" data-k="shrink" data-v="${typ}">Use ${typ}%</button>` : ''}</div>
  ${sec('Export & designs')}
  <div class="pad row" style="gap:8px;flex-wrap:wrap"><button class="tag" style="--c:var(--mith)" data-act="stl">Copy STL (metal)</button><button class="tag" style="--c:var(--ember)" data-act="save">Save design</button><button class="tag" style="--c:var(--mith)" data-act="copy">Copy spec sheet</button><button class="tag" style="--c:var(--muted)" data-act="reset">Reset</button><span id="fmsg" class="lab" role="status"></span></div>
  <p class="pad lab" style="margin-top:8px;text-transform:none">The Android app saves a binary STL file you can send straight to a 3D printer or casting service. The browser preview copies ASCII STL to the clipboard.</p>
  ${savedList()}`;
}
function savedList() {
  return saved.length ? saved.map((d, i) => `<div class="plate" style="--accent:var(--ember)"><div class="row"><button class="grow" data-load="${i}" style="background:none;border:0;text-align:left;cursor:pointer;padding:0;min-height:44px"><h3>${esc(d.name)}</h3><div class="lab">${esc(d.when)}</div></button><button class="icon" data-del="${i}" aria-label="Delete design" style="color:var(--muted)">✕</button></div></div>`).join('') : '<p class="empty" style="padding-top:8px">Saved designs appear here.</p>';
}

function view() {
  AUTO = {};
  if (S.mode === 'ring3d') return view3();
  const R = compute();
  const ringCtl = `${slider('us', 'US size', 3, 13, 0.25, '')}${slider('width', 'Band width', 1.5, 12, 0.1)}${slider('thick', 'Thickness', 0.8, 3, 0.1)}
    <label><span>Profile</span>${seg('profile', Object.keys(PROFILES))}</label>`;
  const pendCtl = `<label><span>Shape</span>${seg('pShape', P_SHAPES)}</label>${slider('pW', 'Width', 8, 40, 0.5)}${slider('pH', 'Height', 8, 50, 0.5)}${slider('pT', 'Sheet', 0.5, 2.5, 0.1)}
    <label><span>Bail</span>${seg('bail', ['tube', 'loop', 'none'])}</label><label><span>Border</span>${seg('border', ['none', 'twisted', 'beaded'])}</label>`;
  return `<div class="hdr" style="--accent:var(--ember)"><span style="width:12px"></span><div class="t"><div class="eb">Jewellery CAD</div><h2>The Forge</h2></div></div>
  <div class="pad" style="margin-bottom:8px">${seg('mode', ['ring3d', 'ring', 'pendant'], ['◉ 3D ring', '◯ Ring plan', '◇ Pendant'])}</div>
  <div class="cad" id="cad">${window.TelcharFig(draw(R))}</div>
  <div class="readout" style="margin-top:8px">
    <div class="spec"><div class="lab">Metal weight</div><b style="font-size:20px">${f2(R.grams)} g</b></div>
    <div class="spec"><div class="lab">${R.st ? 'Stone weight' : 'Wax model'}</div><b style="font-size:20px">${R.st ? f2(R.st.ct * R.n) + ' ct' : f2(R.waxG) + ' g'}</b></div>
    ${R.dims.map(([k, v]) => `<div class="spec"><div class="lab">${esc(k)}</div><b>${esc(v)}</b></div>`).join('')}
    ${R.cost ? `<div class="spec" style="grid-column:1/-1"><div class="lab">Quote estimate (metal +8% loss, stones, labour)</div><b style="font-size:20px">${R.cost.toFixed(2)}</b></div>` : ''}
  </div>
  ${R.notes.length ? `<div style="margin-top:12px"><div class="plate" style="--accent:var(--ember)"><div class="eb" style="--accent:var(--ember)">Smith's notes</div><ul class="pts" style="--c:var(--ember)">${R.notes.map(n => `<li data-m="!">${esc(n.t || n)}</li>`).join('')}</ul></div></div>` : ''}
  <div class="sec" style="--accent:var(--ember)"><div class="eb">${S.mode === 'ring' ? 'Band' : 'Form'}</div></div>
  <div class="ctl">${select('metal', 'Metal', METALS)}${S.mode === 'ring' ? ringCtl : pendCtl}</div>
  <div class="sec" style="--accent:var(--ember)"><div class="eb">Stone</div></div>
  <div class="ctl"><label><span>Cut</span>${seg('shape', Object.keys(SHAPES))}</label>
    ${S.shape !== 'none' ? `${select('stone', 'Gem', STONES)}${slider('stoneMm', 'Stone length', 1, S.mode === 'ring' ? 14 : 30, 0.1)}
    <label><span>Setting</span>${seg('setting', S.mode === 'ring' ? SETTINGS : SETTINGS.filter(x => x !== 'channel'))}</label>
    ${S.setting === 'channel' && S.mode === 'ring' ? slider('count', 'Stones in row', 1, 15, 1, '') : ''}` : ''}</div>
  <div class="sec" style="--accent:var(--ember)"><div class="eb">Bill of materials</div></div>
  <div class="plate" style="--accent:var(--silver)"><ul class="pts" style="--c:var(--silver);margin:0">${R.bom.map(b => `<li data-m="▸">${esc(b)}</li>`).join('')}</ul></div>
  <div class="sec" style="--accent:var(--ember)"><div class="eb">Quote</div></div>
  <div class="ctl" style="grid-template-columns:repeat(3,minmax(0,1fr))">${num('price', 'Metal /g')}${num('stonePrice', 'Per stone')}${num('labour', 'Labour')}</div>
  <div class="sec" style="--accent:var(--ember)"><div class="eb">Designs</div></div>
  <div class="pad row" style="gap:8px;flex-wrap:wrap"><button class="tag" style="--c:var(--ember)" data-act="save">Save design</button><button class="tag" style="--c:var(--mith)" data-act="copy">Copy spec sheet</button><button class="tag" style="--c:var(--muted)" data-act="reset">Reset</button><span id="fmsg" class="lab" role="status"></span></div>
  ${savedList()}`;
}

let root = null;
function rerender(keepFocus) {
  if (!root) return;
  const top = root.scrollTop; const active = document.activeElement?.dataset?.k;
  root.innerHTML = view(); root.scrollTop = top; afterRender();
  if (keepFocus && active) root.querySelector(`input[data-k="${active}"]`)?.focus();
}
// slider drags coalesce into one undo step; every other change is its own step
const commit = (drag = false) => {
  const js = JSON.stringify(S), now = Date.now();
  if (lastJs && js !== lastJs) { if (!drag || now - lastT > 700 || !lastDrag) { hist.push(lastJs); if (hist.length > 60) hist.shift(); } fut = []; }
  lastJs = js; lastT = now; lastDrag = drag; store.set('forge', S);
};
let lastDrag = false;
lastJs = JSON.stringify(S);
function afterRender() {
  const cv = document.getElementById('cv3');
  if (cv && S.mode === 'ring3d') { R3().attach(cv, cam3, draw3); draw3(); }
}
function designName() {
  if (S.mode === 'ring3d' && S.piece && S.piece !== 'ring') return `${{ signet: `US ${S.us} ${S.sigShape} signet`, bangle: `${S.bId} mm ${S.cuffGap ? 'cuff' : 'bangle'}`, pendant: `${S.pShape3} pendant ${S.pL}×${S.pWd}`, earring: S.eType === 'hoop' ? `${S.hoopD} mm hoops` : 'stud earrings' }[S.piece]} · ${METALS[S.metal][0]}`;
  if (S.mode === 'ring3d') return `US ${S.us} ${S.profile} ${S.head} ring · ${METALS[S.metal][0]}${S.cut3 !== 'none' ? ' · ' + STONES[S.stone][0] + ' ' + S.cut3 : ''}`;
  const m = METALS[S.metal][0];
  if (S.mode === 'ring') return `US ${S.us} ${S.profile} ring · ${m}${S.shape !== 'none' ? ' · ' + STONES[S.stone][0] : ''}`;
  return `${S.pShape} pendant ${S.pW}×${S.pH} · ${m}${S.shape !== 'none' ? ' · ' + STONES[S.stone][0] : ''}`;
}
window.TelcharForge = () => view();
window.TelcharForgeMount = el => {
  root = el; afterRender();
  if (el.dataset.forgeBound) return; el.dataset.forgeBound = '1';
  el.addEventListener('input', e => {
    if (location.hash !== '#forge') return;
    const k = e.target.dataset.k; if (!k) return;
    if (e.target.type === 'range') {
      S[k] = +e.target.value; commit(true);
      const lab = document.getElementById('v-' + k); if (lab) lab.textContent = S[k] + (['us', 'count', 'sideRatio'].includes(k) ? '' : ['paveDeg', 'cuffGap'].includes(k) ? ' °' : k === 'shrink' ? ' %' : ' mm');
      if (S.mode === 'ring3d') { build3(); draw3(); } else { const R = compute(); document.getElementById('cad').innerHTML = window.TelcharFig(draw(R)); }
      clearTimeout(window.__ft); window.__ft = setTimeout(() => rerender(true), 250);
    } else if (e.target.type === 'text') {
      S[k] = e.target.value.slice(0, 30); commit(true);
      if (S.mode === 'ring3d') { build3(); draw3(); }
      clearTimeout(window.__ft); window.__ft = setTimeout(() => { rerender(true); const f = root.querySelector(`input[data-k="${k}"]`); if (f) f.setSelectionRange(f.value.length, f.value.length); }, 700);
    } else if (e.target.type === 'number') { S[k] = Math.max(0, +e.target.value || 0); commit(); clearTimeout(window.__ft); window.__ft = setTimeout(() => rerender(true), 400); }
  });
  el.addEventListener('change', e => { if (location.hash !== '#forge') return; const k = e.target.dataset.k; if (k && e.target.tagName === 'SELECT') { S[k] = +e.target.value; commit(); rerender(); } });
  el.addEventListener('click', e => {
    if (location.hash !== '#forge') return;
    const b = e.target.closest('button'); if (!b) return;
    const msg = t => { const m = document.getElementById('fmsg'); if (m) m.textContent = t; };
    if (b.dataset.view) { const p = R3().presets[b.dataset.view]; cam3.yaw = p[0]; cam3.pitch = p[1]; draw3(); return; }
    if (b.dataset.k) { const v = b.dataset.v; S[b.dataset.k] = v === 'true' ? true : v === 'false' ? false : isNaN(+v) ? v : +v; if (b.dataset.k === 'mode' && S.mode === 'pendant' && S.setting === 'channel') S.setting = 'bezel'; if (b.dataset.k === 'piece') cam3 = null; commit(); rerender(); return; }
    if (b.dataset.fix) {
      if (b.dataset.fix === 'all') {
        // apply every fix, keeping the larger value where two fixes size the same part, until the checks settle
        const grow = ['wTop', 'wBot', 'tTop', 'tBot', 'bT', 'plT', 'hoopT', 'prongD', 'sigT', 'pWd', 'meleeMm'];
        for (let pass = 0; pass < 4; pass++) {
          const fx = build3().notes.filter(n => typeof n !== 'string'); if (!fx.length) break;
          const merged = {};
          for (const n of fx) for (const [k, v] of Object.entries(n.set)) merged[k] = grow.includes(k) && k in merged ? Math.max(merged[k], v) : v;
          for (const [k, v] of Object.entries(merged)) S[k] = grow.includes(k) && typeof S[k] === 'number' && k !== 'meleeMm' ? Math.max(S[k], v) : v;
        }
      } else { const n = build3().notes[+b.dataset.fix]; if (n && typeof n !== 'string') Object.assign(S, n.set); }
      commit(); rerender(); return;
    }
    if (b.dataset.act === 'undo' || b.dataset.act === 'redo') {
      const from = b.dataset.act === 'undo' ? hist : fut, to = b.dataset.act === 'undo' ? fut : hist;
      if (from.length) { to.push(JSON.stringify(S)); const prevPiece = S.piece; S = JSON.parse(from.pop()); lastJs = JSON.stringify(S); lastT = 0; store.set('forge', S); if (S.piece !== prevPiece) cam3 = null; rerender(); }
      return;
    }
    if (b.dataset.act === 'save') { saved.unshift({ name: designName(), when: new Date().toLocaleString(), s: { ...S } }); saved = saved.slice(0, 30); store.set('forgeSaved', saved); rerender(); msg('Saved'); }
    if (b.dataset.act === 'reset') { S = { ...DEF }; commit(); rerender(); }
    if (b.dataset.act === 'stl') { build3(); const t = G3().stlAscii(scene3.filter(x => x.kind === 'metal'), 'telchar_' + (S.piece || 'ring'), 1 + S.shrink / 100); navigator.clipboard?.writeText(t).then(() => msg(`STL copied (${(t.length / 1024 | 0)} KB)`), () => msg('Copy blocked')); }
    if (b.dataset.act === 'copy') { const t = S.mode === 'ring3d' ? spec3() : specText(compute()); navigator.clipboard?.writeText(t).then(() => msg('Copied'), () => msg('Copy blocked')); }
    if (b.dataset.load) { S = { ...DEF, ...saved[+b.dataset.load].s }; commit(); rerender(); }
    if (b.dataset.del) { saved.splice(+b.dataset.del, 1); store.set('forgeSaved', saved); rerender(); }
  });
};
}
