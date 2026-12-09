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
      const al = i % 15 === 0 ? 0.35 : 0.14;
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
window.TelcharRender = R;
})();
