/* Telchar Forge 3D renderer: painter's-algorithm software renderer with studio metal shading.
   Mirrors Render3D.kt in the Android app. */
(function () {
const R = {};
const hex = h => { const n = parseInt(h.slice(1), 16); return [(n >> 16) & 255, (n >> 8) & 255, n & 255]; };
// camera: yaw (around Y), pitch (around X), dist, target
R.camera = (yaw = -0.6, pitch = 0.35, dist = 60) => ({ yaw, pitch, dist, target: [0, 2, 0] });
R.presets = { iso: [-0.6, 0.35], front: [0, 0], side: [-Math.PI / 2, 0], top: [0, Math.PI / 2 - 0.001] };

function basis(cam) {
  const cy = Math.cos(cam.yaw), sy = Math.sin(cam.yaw), cp = Math.cos(cam.pitch), sp = Math.sin(cam.pitch);
  // camera looks at target from direction f (from camera to target = -back)
  const back = [sy * cp, sp, cy * cp];
  const right = [cy, 0, -sy];
  const up = [-sy * sp, cp, -cy * sp];
  return { back, right, up };
}

R.render = function (ctx, W, H, scene, cam, opt = {}) {
  const { back, right, up } = basis(cam);
  const eye = [cam.target[0] + back[0] * cam.dist, cam.target[1] + back[1] * cam.dist, cam.target[2] + back[2] * cam.dist];
  const f = Math.min(W, H) * 1.6;
  // background
  const g = ctx.createRadialGradient(W / 2, H * 0.42, 10, W / 2, H / 2, Math.max(W, H) * 0.75);
  g.addColorStop(0, '#16222c'); g.addColorStop(1, '#05080b');
  ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
  const proj = (x, y, z) => {
    const dx = x - eye[0], dy = y - eye[1], dz = z - eye[2];
    const cz = -(dx * back[0] + dy * back[1] + dz * back[2]);
    const cx = dx * right[0] + dy * right[1] + dz * right[2], cyv = dx * up[0] + dy * up[1] + dz * up[2];
    const s = f / Math.max(cz, 1);
    return [W / 2 + cx * s, H / 2 - cyv * s, cz];
  };
  // floor grid
  if (opt.grid !== false) {
    const fy = opt.floorY ?? -14;
    ctx.lineWidth = 1;
    for (let i = -30; i <= 30; i += 3) {
      const a = proj(i, fy, -30), b = proj(i, fy, 30), c = proj(-30, fy, i), d = proj(30, fy, i);
      const al = i % 15 === 0 ? 0.4 : 0.18;
      ctx.strokeStyle = `rgba(95,227,214,${al})`;
      if (a[2] > 1 && b[2] > 1) { ctx.beginPath(); ctx.moveTo(a[0], a[1]); ctx.lineTo(b[0], b[1]); ctx.stroke(); }
      if (c[2] > 1 && d[2] > 1) { ctx.beginPath(); ctx.moveTo(c[0], c[1]); ctx.lineTo(d[0], d[1]); ctx.stroke(); }
    }
  }
  // collect triangles
  const L = norm([0.4, 0.8, 0.45]), L2 = norm([-0.6, 0.2, -0.5]);
  const list = [];
  for (const m of scene) {
    const base = hex(m.color || '#cccccc'), t = m.t, marker = m.kind === 'marker', gem = m.kind === 'gem' || marker;
    for (let i = 0; i < t.length; i += 9) {
      const ax = t[i], ay = t[i + 1], az = t[i + 2], bx = t[i + 3], by = t[i + 4], bz = t[i + 5], cx = t[i + 6], cy = t[i + 7], cz = t[i + 8];
      let nx = (by - ay) * (cz - az) - (bz - az) * (cy - ay), ny = (bz - az) * (cx - ax) - (bx - ax) * (cz - az), nz = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
      const nl = Math.hypot(nx, ny, nz); if (!nl) continue; nx /= nl; ny /= nl; nz /= nl;
      const mx = (ax + bx + cx) / 3, my = (ay + by + cy) / 3, mz = (az + bz + cz) / 3;
      const vx = eye[0] - mx, vy = eye[1] - my, vz = eye[2] - mz, vl = Math.hypot(vx, vy, vz);
      const facing = (nx * vx + ny * vy + nz * vz) / vl;
      if (!gem && facing < 0 && !opt.xray) continue; // back-face cull for closed metal
      const pa = proj(ax, ay, az), pb = proj(bx, by, bz), pc = proj(cx, cy, cz);
      if (pa[2] < 1 || pb[2] < 1 || pc[2] < 1) continue;
      const fn = facing < 0 ? -1 : 1, Nx = nx * fn, Ny = ny * fn, Nz = nz * fn;
      let col, alpha = 1;
      if (gem) {
        const d1 = Math.max(0, Nx * L[0] + Ny * L[1] + Nz * L[2]);
        const glint = Math.pow(Math.max(0, reflectDot(Nx, Ny, Nz, vx / vl, vy / vl, vz / vl, L)), 24);
        const sparkle = ((i * 2654435761) >>> 0) % 7 === 0 ? 0.35 : 0;
        const k = 0.35 + 0.55 * d1 + sparkle;
        col = [base[0] * k + 255 * glint, base[1] * k + 255 * glint, base[2] * k + 255 * glint];
        alpha = marker ? 0.5 : 0.72;
      } else {
        // studio metal: diffuse + two speculars + environment band from reflection vector
        const d1 = Math.max(0, Nx * L[0] + Ny * L[1] + Nz * L[2]), d2 = Math.max(0, Nx * L2[0] + Ny * L2[1] + Nz * L2[2]);
        const vxn = vx / vl, vyn = vy / vl, vzn = vz / vl, dn = Nx * vxn + Ny * vyn + Nz * vzn;
        const ry = 2 * dn * Ny - vyn; // reflection vector Y: sky above, floor below
        const env = ry > 0.15 ? 0.95 : ry > -0.1 ? 0.35 + (ry + 0.1) * 2.4 : 0.22 + 0.1 * (1 + ry);
        const s1 = Math.pow(Math.max(0, reflectDot(Nx, Ny, Nz, vxn, vyn, vzn, L)), 40), s2 = Math.pow(Math.max(0, reflectDot(Nx, Ny, Nz, vxn, vyn, vzn, L2)), 18) * 0.5;
        const k = 0.16 + 0.32 * d1 + 0.12 * d2 + 0.55 * env;
        col = [base[0] * k + 255 * (s1 + s2), base[1] * k + 255 * (s1 + s2), base[2] * k + 255 * (s1 + s2)];
        if (opt.xray) alpha = 0.35;
      }
      list.push([(pa[2] + pb[2] + pc[2]) / 3, pa, pb, pc, col, alpha, gem]);
    }
  }
  list.sort((a, b) => b[0] - a[0]);
  ctx.lineJoin = 'round';
  for (const [, a, b, c, col, alpha, gem] of list) {
    const css = `rgba(${Math.min(255, col[0]) | 0},${Math.min(255, col[1]) | 0},${Math.min(255, col[2]) | 0},${alpha})`;
    ctx.beginPath(); ctx.moveTo(a[0], a[1]); ctx.lineTo(b[0], b[1]); ctx.lineTo(c[0], c[1]); ctx.closePath();
    ctx.fillStyle = css; ctx.fill();
    if (opt.wire) { ctx.strokeStyle = gem ? 'rgba(255,255,255,.35)' : 'rgba(95,227,214,.45)'; ctx.lineWidth = 0.5; ctx.stroke(); }
    else if (!gem) { ctx.strokeStyle = css; ctx.lineWidth = 0.6; ctx.stroke(); } // hide seams between triangles
    else { ctx.strokeStyle = 'rgba(255,255,255,.18)'; ctx.lineWidth = 0.5; ctx.stroke(); }
  }
  return list.length;
};
function norm(v) { const l = Math.hypot(...v); return v.map(x => x / l); }
function reflectDot(nx, ny, nz, vx, vy, vz, L) { const d = nx * L[0] + ny * L[1] + nz * L[2]; const rx = 2 * d * nx - L[0], ry = 2 * d * ny - L[1], rz = 2 * d * nz - L[2]; return rx * vx + ry * vy + rz * vz; }

// attach orbit / zoom interaction to a canvas; calls redraw()
R.attach = function (canvas, cam, redraw) {
  let pts = new Map(), lastDist = 0;
  canvas.style.touchAction = 'none';
  canvas.addEventListener('pointerdown', e => { canvas.setPointerCapture(e.pointerId); pts.set(e.pointerId, [e.clientX, e.clientY]); });
  canvas.addEventListener('pointermove', e => {
    if (!pts.has(e.pointerId)) return;
    const prev = pts.get(e.pointerId); pts.set(e.pointerId, [e.clientX, e.clientY]);
    if (pts.size === 1) { cam.yaw -= (e.clientX - prev[0]) * 0.01; cam.pitch = Math.max(-1.5, Math.min(1.55, cam.pitch + (e.clientY - prev[1]) * 0.01)); redraw(); }
    else if (pts.size === 2) { const [p, q] = [...pts.values()], d = Math.hypot(p[0] - q[0], p[1] - q[1]); if (lastDist) { cam.user = true; cam.dist = Math.max(18, Math.min(160, cam.dist * lastDist / d)); redraw(); } lastDist = d; }
  });
  const up = e => { pts.delete(e.pointerId); if (pts.size < 2) lastDist = 0; };
  canvas.addEventListener('pointerup', up); canvas.addEventListener('pointercancel', up);
  canvas.addEventListener('wheel', e => { e.preventDefault(); cam.user = true; cam.dist = Math.max(18, Math.min(160, cam.dist * (e.deltaY > 0 ? 1.1 : 0.9))); redraw(); }, { passive: false });
};

// frame a scene: centre on its bounding box and back off far enough to see all of it
R.bounds = function (scene) {
  const lo = [Infinity, Infinity, Infinity], hi = [-Infinity, -Infinity, -Infinity];
  for (const m of scene) for (let i = 0; i < m.t.length; i += 3) for (let k = 0; k < 3; k++) { const v = m.t[i + k]; if (v < lo[k]) lo[k] = v; if (v > hi[k]) hi[k] = v; }
  return { center: lo.map((v, k) => (v + hi[k]) / 2), diag: Math.hypot(hi[0] - lo[0], hi[1] - lo[1], hi[2] - lo[2]) };
};
R.fit = function (cam, scene) { if (cam.user || !scene.length) return; const b = R.bounds(scene); cam.target = b.center; cam.dist = Math.max(30, b.diag * 1.9); };

// ---------- GPU renderer (WebGL) ----------
// Smooth normals with a crease angle, a real depth buffer and per-pixel polished-metal shading:
// Fresnel reflection of a studio environment (softboxes above, dark floor below) tinted by the metal colour.
const VS = `attribute vec3 p; attribute vec3 n; attribute vec4 c;
uniform vec3 eye, rt, up, bk; uniform float fx, fy;
varying vec3 vP, vN; varying vec4 vC;
void main() { vec3 d = p - eye; float cz = -dot(d, bk); vP = p; vN = n; vC = c;
  gl_Position = vec4(dot(d, rt) * fx, dot(d, up) * fy, cz * 1.002 - 2.002, cz); }`;
const FS = `precision highp float;
uniform vec3 eye; uniform int mode;
varying vec3 vP, vN; varying vec4 vC;
void main() {
  if (mode == 2) { gl_FragColor = vC; return; }
  vec3 N = normalize(vN); vec3 V = normalize(eye - vP); if (dot(N, V) < 0.0) N = -N;
  vec3 L1 = normalize(vec3(0.4, 0.8, 0.45)), L2 = normalize(vec3(-0.6, 0.2, -0.5)), L3 = normalize(vec3(-0.2, 0.9, -0.3));
  vec3 R = reflect(-V, N);
  float d1 = max(dot(N, L1), 0.0), d2 = max(dot(N, L2), 0.0);
  if (mode == 1) {
    // brilliance: facet glints from the softboxes, a cool sky reflection and a little dispersion ("fire")
    float g = 1.6 * pow(max(dot(R, L1), 0.0), 60.0) + 0.9 * pow(max(dot(R, L3), 0.0), 30.0) + 0.5 * pow(max(dot(R, L2), 0.0), 16.0);
    float sk = smoothstep(-0.1, 0.6, R.y);
    vec3 fire = 0.5 + 0.5 * cos(6.2832 * (vec3(0.0, 0.33, 0.67) + dot(N, vec3(3.1, 5.7, 2.3))));
    vec3 col = vC.rgb * (0.42 + 0.45 * d1) + vec3(0.22, 0.25, 0.3) * sk + fire * 0.12 * (0.3 + g) + vec3(g);
    gl_FragColor = vec4(col, min(1.0, vC.a + g * 0.4)); return;
  }
  float sky = smoothstep(-0.25, 0.35, R.y);
  vec3 env = mix(vec3(0.07, 0.09, 0.11), vec3(0.95, 0.97, 1.0), sky);
  env += vec3(1.6) * pow(max(dot(R, L1), 0.0), 60.0) + vec3(0.9) * pow(max(dot(R, L3), 0.0), 24.0) + vec3(0.5) * pow(max(dot(R, L2), 0.0), 10.0);
  float ring = smoothstep(0.0, 0.08, abs(R.y - 0.12));
  env *= mix(0.55, 1.0, ring);
  vec3 F = vC.rgb + (1.0 - vC.rgb) * pow(1.0 - max(dot(N, V), 0.0), 5.0);
  vec3 col = vC.rgb * (0.06 + 0.18 * d1 + 0.06 * d2) + F * env * 0.82;
  gl_FragColor = vec4(pow(col, vec3(0.92)), vC.a);
}`;
function program(gl) {
  if (gl.__prog) return gl.__prog;
  const sh = (t, src) => { const s = gl.createShader(t); gl.shaderSource(s, src); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); return s; };
  const pr = gl.createProgram(); gl.attachShader(pr, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(pr, sh(gl.FRAGMENT_SHADER, FS)); gl.linkProgram(pr);
  if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(pr));
  const u = n => gl.getUniformLocation(pr, n);
  gl.__prog = { pr, p: gl.getAttribLocation(pr, 'p'), n: gl.getAttribLocation(pr, 'n'), c: gl.getAttribLocation(pr, 'c'), eye: u('eye'), rt: u('rt'), up: u('up'), bk: u('bk'), fx: u('fx'), fy: u('fy'), mode: u('mode') };
  return gl.__prog;
}
// per-vertex normals: average the normals of neighbouring faces within the crease angle of this face
R.smoothNormals = function (t, crease = 38) {
  const nt = t.length / 9, fn = new Float32Array(nt * 3), cosC = Math.cos(crease * Math.PI / 180), map = new Map();
  const key = (x, y, z) => `${Math.round(x * 1e4)},${Math.round(y * 1e4)},${Math.round(z * 1e4)}`;
  for (let f = 0; f < nt; f++) {
    const i = f * 9, ax = t[i], ay = t[i + 1], az = t[i + 2];
    let nx = (t[i + 4] - ay) * (t[i + 8] - az) - (t[i + 5] - az) * (t[i + 7] - ay), ny = (t[i + 5] - az) * (t[i + 6] - ax) - (t[i + 3] - ax) * (t[i + 8] - az), nz = (t[i + 3] - ax) * (t[i + 7] - ay) - (t[i + 4] - ay) * (t[i + 6] - ax);
    fn[f * 3] = nx; fn[f * 3 + 1] = ny; fn[f * 3 + 2] = nz; // area-weighted
    for (let v = 0; v < 3; v++) { const k = key(t[i + v * 3], t[i + v * 3 + 1], t[i + v * 3 + 2]); let l = map.get(k); if (!l) map.set(k, l = []); l.push(f); }
  }
  const unit = f => { const x = fn[f * 3], y = fn[f * 3 + 1], z = fn[f * 3 + 2], l = Math.hypot(x, y, z) || 1; return [x / l, y / l, z / l]; };
  const out = new Float32Array(t.length);
  for (let f = 0; f < nt; f++) {
    const uf = unit(f);
    for (let v = 0; v < 3; v++) {
      const i = f * 9 + v * 3, l = map.get(key(t[i], t[i + 1], t[i + 2]));
      let sx = 0, sy = 0, sz = 0;
      for (const g of l) { const ug = unit(g); if (ug[0] * uf[0] + ug[1] * uf[1] + ug[2] * uf[2] >= cosC) { sx += fn[g * 3]; sy += fn[g * 3 + 1]; sz += fn[g * 3 + 2]; } }
      const sl = Math.hypot(sx, sy, sz) || 1; out[i] = sx / sl; out[i + 1] = sy / sl; out[i + 2] = sz / sl;
    }
  }
  return out;
};
const cache = new WeakMap();
function buffers(gl, scene) {
  let b = cache.get(scene); if (b && b.gl === gl) return b;
  const groups = { metal: [], gem: [], engrave: [] };
  for (const m of scene) {
    const gem = m.kind === 'gem' || m.kind === 'marker', t = m.t, n = gem ? null : R.smoothNormals(t), base = hex(m.color || '#cccccc').map(x => x / 255), a = m.kind === 'marker' ? 0.5 : gem ? 0.72 : 1;
    const P = new Float32Array(t), N = new Float32Array(t.length), C = new Float32Array(t.length / 3 * 4);
    for (let f = 0; f < t.length / 9; f++) {
      const i = f * 9;
      let nx, ny, nz;
      if (gem) { nx = (t[i + 4] - t[i + 1]) * (t[i + 8] - t[i + 2]) - (t[i + 5] - t[i + 2]) * (t[i + 7] - t[i + 1]); ny = (t[i + 5] - t[i + 2]) * (t[i + 6] - t[i]) - (t[i + 3] - t[i]) * (t[i + 8] - t[i + 2]); nz = (t[i + 3] - t[i]) * (t[i + 7] - t[i + 1]) - (t[i + 4] - t[i + 1]) * (t[i + 6] - t[i]); const l = Math.hypot(nx, ny, nz) || 1; nx /= l; ny /= l; nz /= l; }
      const sp = gem && ((f * 2654435761) >>> 0) % 7 === 0 ? 1.4 : 1;
      for (let v = 0; v < 3; v++) {
        const j = i + v * 3;
        if (gem) { N[j] = nx; N[j + 1] = ny; N[j + 2] = nz; } else { N[j] = n[j]; N[j + 1] = n[j + 1]; N[j + 2] = n[j + 2]; }
        const q = (f * 3 + v) * 4; C[q] = Math.min(1, base[0] * sp); C[q + 1] = Math.min(1, base[1] * sp); C[q + 2] = Math.min(1, base[2] * sp); C[q + 3] = a;
      }
    }
    groups[gem ? 'gem' : m.kind === 'engrave' ? 'engrave' : 'metal'].push({ P, N, C });
  }
  const upload = list => {
    const len = list.reduce((s, x) => s + x.P.length, 0), P = new Float32Array(len), N = new Float32Array(len), C = new Float32Array(len / 3 * 4);
    let o = 0, oc = 0; for (const x of list) { P.set(x.P, o); N.set(x.N, o); C.set(x.C, oc); o += x.P.length; oc += x.C.length; }
    const mk = arr => { const buf = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, buf); gl.bufferData(gl.ARRAY_BUFFER, arr, gl.STATIC_DRAW); return buf; };
    // wire edges
    const E = new Float32Array(len * 2); for (let i = 0, e = 0; i < len; i += 9) for (const [a, c] of [[0, 3], [3, 6], [6, 0]]) { for (let k = 0; k < 3; k++) { E[e + k] = P[i + a + k]; E[e + 3 + k] = P[i + c + k]; } e += 6; }
    return { p: mk(P), n: mk(N), c: mk(C), e: mk(E), count: len / 3 };
  };
  b = { gl, metal: upload(groups.metal), gem: upload(groups.gem), engrave: upload(groups.engrave) };
  const old = cache.get(scene); cache.set(scene, b);
  return b;
}
R.renderGL = function (gl, W, H, scene, cam, opt = {}) {
  const pg = program(gl), { back, right, up } = basis(cam);
  const eye = [cam.target[0] + back[0] * cam.dist, cam.target[1] + back[1] * cam.dist, cam.target[2] + back[2] * cam.dist], f = Math.min(W, H) * 1.6;
  gl.viewport(0, 0, gl.drawingBufferWidth, gl.drawingBufferHeight);
  gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
  gl.useProgram(pg.pr);
  gl.uniform3fv(pg.eye, eye); gl.uniform3fv(pg.rt, right); gl.uniform3fv(pg.up, up); gl.uniform3fv(pg.bk, back); gl.uniform1f(pg.fx, f / (W / 2)); gl.uniform1f(pg.fy, f / (H / 2));
  gl.enable(gl.DEPTH_TEST); gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
  const bind = (buf, loc, size) => { if (loc < 0) return; gl.bindBuffer(gl.ARRAY_BUFFER, buf); gl.enableVertexAttribArray(loc); gl.vertexAttribPointer(loc, size, gl.FLOAT, false, 0, 0); };
  // floor grid
  if (opt.grid !== false) {
    const fy = opt.floorY ?? -14, gk = 'g' + fy;
    if (gl.__gridKey !== gk) {
      const P = [], C = [];
      for (let i = -30; i <= 30; i += 3) { const al = i % 15 === 0 ? 0.35 : 0.14; P.push(i, fy, -30, i, fy, 30, -30, fy, i, 30, fy, i); for (let k = 0; k < 4; k++) C.push(0.37, 0.89, 0.84, al); }
      const mk = arr => { const buf = gl.__grid?.[arr === P ? 'p' : 'c'] || gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, buf); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(arr), gl.STATIC_DRAW); return buf; };
      gl.__grid = { p: mk(P), c: mk(C), count: P.length / 3 }; gl.__gridKey = gk;
    }
    gl.uniform1i(pg.mode, 2); gl.depthMask(false);
    bind(gl.__grid.p, pg.p, 3); bind(gl.__grid.c, pg.c, 4); if (pg.n >= 0) { gl.disableVertexAttribArray(pg.n); gl.vertexAttrib3f(pg.n, 0, 1, 0); }
    gl.drawArrays(gl.LINES, 0, gl.__grid.count); gl.depthMask(true);
  }
  const b = buffers(gl, scene);
  const draw = (g, mode) => { if (!g.count) return; bind(g.p, pg.p, 3); bind(g.n, pg.n, 3); bind(g.c, pg.c, 4); gl.uniform1i(pg.mode, mode); gl.drawArrays(gl.TRIANGLES, 0, g.count); };
  gl.disable(gl.CULL_FACE);
  draw(b.metal, 0);
  // engraving sits as a shallow groove: pull it towards the camera so it reads on the surface
  if (b.engrave.count) { gl.enable(gl.POLYGON_OFFSET_FILL); gl.polygonOffset(-4, -40); draw(b.engrave, 0); gl.disable(gl.POLYGON_OFFSET_FILL); }
  gl.depthMask(false); draw(b.gem, 1); gl.depthMask(true);
  if (opt.wire) {
    gl.uniform1i(pg.mode, 2); gl.disable(gl.DEPTH_TEST);
    for (const g of [b.metal, b.gem]) { if (!g.count) continue; bind(g.e, pg.p, 3); gl.disableVertexAttribArray(pg.c); gl.vertexAttrib4f(pg.c, 0.37, 0.89, 0.84, 0.35); gl.drawArrays(gl.LINES, 0, g.count * 2); }
    gl.enable(gl.DEPTH_TEST);
  }
  return b.metal.count / 3 + b.gem.count / 3;
};
window.TelcharRender = R;
})();
