/* Telchar bench feel: instant feedback for every step, a heat combo for momentum and a seal for a finished guide.
   A self-contained add-on to app.js: it only watches clicks and the DOM, and stores its settings under telchar.feel.
   Keep in step with BenchFeel.kt on Android. */
{
const phone = document.getElementById('phone'), screen = document.getElementById('screen');
const FEEL_KEY = 'telchar.feel';
const feel = Object.assign({ sound: true, buzz: true, motion: 'full' }, (() => { try { return JSON.parse(localStorage.getItem(FEEL_KEY)) || {}; } catch { return {}; } })());
const saveFeel = () => { try { localStorage.setItem(FEEL_KEY, JSON.stringify(feel)); } catch {} };
const calm = () => feel.motion === 'calm' || matchMedia('(prefers-reduced-motion: reduce)').matches;

/* ---- Sound: a short synthesised anvil "tink". No audio files; pitch climbs a little with heat. ---- */
let ac = null;
function tink(level = 1, big = false) {
  if (!feel.sound) return;
  try {
    ac = ac || new (window.AudioContext || window.webkitAudioContext)();
    const t = ac.currentTime, base = 1180 * Math.pow(1.06, level - 1), out = ac.createGain();
    out.gain.value = big ? 0.12 : 0.07; out.connect(ac.destination);
    // A struck bar rings at inharmonic partials; three of them read as metal.
    [[1, 1], [2.76, 0.45], [5.4, 0.2]].forEach(([ratio, amp]) => {
      const o = ac.createOscillator(), g = ac.createGain();
      o.type = 'sine'; o.frequency.value = base * ratio;
      g.gain.setValueAtTime(amp, t); g.gain.exponentialRampToValueAtTime(0.0001, t + (big ? 1.4 : 0.35) / ratio);
      o.connect(g).connect(out); o.start(t); o.stop(t + 1.5);
    });
  } catch {}
}
const buzz = ms => { if (feel.buzz && navigator.vibrate) try { navigator.vibrate(ms); } catch {} };

/* ---- Sparks at the strike point ---- */
function sparks(x, y, n = 14, hot = false) {
  if (calm()) return;
  const r = phone.getBoundingClientRect();
  for (let i = 0; i < n; i++) {
    const s = document.createElement('i'); s.className = 'fx-spark' + (hot ? ' hot' : '');
    const a = -Math.PI / 2 + (Math.random() - 0.5) * Math.PI * 1.5, d = 30 + Math.random() * (hot ? 90 : 55);
    s.style.left = `${x - r.left}px`; s.style.top = `${y - r.top}px`;
    s.style.setProperty('--dx', `${Math.cos(a) * d}px`); s.style.setProperty('--dy', `${Math.sin(a) * d + 30}px`);
    s.style.animationDuration = `${420 + Math.random() * 380}ms`;
    phone.appendChild(s); setTimeout(() => s.remove(), 900);
  }
}

/* ---- Heat: steps checked within 90 s of each other build heat 1 to 5. It cools quietly; nothing is ever lost. ---- */
const HEAT_WINDOW = 90_000, HEAT_NAMES = ['', 'Warm', 'Cherry red', 'Orange heat', 'Yellow heat', 'White heat'];
let heat = 0, lastStrike = 0, coolTimer = 0, gauge = null;
function strike() {
  const now = Date.now();
  heat = now - lastStrike < HEAT_WINDOW ? Math.min(5, heat + 1) : 1; lastStrike = now;
  showGauge(); clearTimeout(coolTimer); coolTimer = setTimeout(cool, HEAT_WINDOW);
  return heat;
}
function cool() { heat = 0; if (gauge) { gauge.classList.add('out'); const g = gauge; gauge = null; setTimeout(() => g.remove(), 500); } }
function showGauge() {
  if (heat < 2) return;            // one step is just a step; the gauge appears when a rhythm starts
  if (!gauge) { gauge = document.createElement('div'); gauge.className = 'fx-heat'; gauge.setAttribute('role', 'status'); phone.appendChild(gauge); }
  gauge.dataset.h = heat;
  gauge.innerHTML = `<span class="fx-heat-name">${HEAT_NAMES[heat]}</span><span class="fx-heat-pips">${[1, 2, 3, 4, 5].map(i => `<i class="${i <= heat ? 'on' : ''}"></i>`).join('')}</span><span class="fx-heat-cool"><i></i></span>`;
  // restart the cooling bar
  const bar = gauge.querySelector('.fx-heat-cool i'); bar.style.animationDuration = `${HEAT_WINDOW}ms`;
  if (heat === 5 && !calm()) { gauge.classList.remove('flare'); void gauge.offsetWidth; gauge.classList.add('flare'); }
}

/* ---- Seal: the last step of a guide stamps a maker's mark ---- */
function seal(title) {
  tink(5, true); buzz([12, 60, 24]);
  const o = document.createElement('div'); o.className = 'fx-seal'; o.setAttribute('role', 'status');
  o.innerHTML = `<div class="fx-seal-ring"><svg viewBox="0 0 120 120" aria-hidden="true"><path d="M60 8l45 26v52l-45 26-45-26V34z"/><path d="M60 22l33 19v38l-33 19-33-19V41z" class="in"/><path d="M60 40l6 10-6 10-6-10z" class="gem"/><text x="60" y="84" text-anchor="middle">DONE</text></svg></div>
    <div class="fx-seal-t">Every step struck</div><div class="fx-seal-s">${title ? title.replace(/[&<>"']/g, '') : 'Guide complete'}</div><div class="fx-seal-tap">Tap to continue</div>`;
  o.addEventListener('click', () => o.remove());
  phone.appendChild(o); setTimeout(() => o.isConnected && o.classList.add('out'), 4200); setTimeout(() => o.remove(), 4800);
}

/* ---- Wiring: watch step clicks in the capture phase, then act after app.js has re-rendered ---- */
screen.addEventListener('click', ev => {
  const b = ev.target.closest('[data-step]'); if (!b || b.classList.contains('done')) return;   // only a new check, never an uncheck
  const id = b.dataset.step, guide = id.split('#')[0], x = ev.clientX || b.getBoundingClientRect().left + 30, y = ev.clientY || b.getBoundingClientRect().top + 20;
  const h = strike();
  tink(h); buzz(h >= 4 ? 18 : 10); sparks(x, y, 10 + h * 3, h >= 4);
  setTimeout(() => {
    const now = screen.querySelector(`[data-step="${CSS.escape(id)}"]`);
    if (now && !calm()) now.classList.add('fx-quench');
    const all = screen.querySelectorAll(`.step[data-step^="${CSS.escape(guide)}#"]`);
    if (all.length > 1 && [...all].every(s => s.classList.contains('done'))) seal(screen.querySelector('h2')?.textContent);
  }, 0);
}, true);

/* ---- Bench feel settings, added to the Hall ---- */
function feelPanel() {
  if (!/^#?(hall)?$/.test(location.hash) || screen.querySelector('.fx-feel')) return;
  const p = document.createElement('div'); p.className = 'fx-feel';
  const chip = (k, label) => `<button class="fx-chip" data-feel="${k}">${label}</button>`;
  p.innerHTML = `<div class="lab">Bench feel</div><div class="fx-chips">${chip('sound', feel.sound ? '♪ Sound on' : '♪ Sound off')}${chip('buzz', feel.buzz ? '≋ Buzz on' : '≋ Buzz off')}${chip('motion', feel.motion === 'calm' ? '◌ Calm motion' : '✦ Full motion')}</div>`;
  p.querySelectorAll('.fx-chip').forEach(c => { c.classList.toggle('on', c.dataset.feel === 'motion' ? feel.motion === 'full' : feel[c.dataset.feel]); });
  p.addEventListener('click', e => {
    const c = e.target.closest('[data-feel]'); if (!c) return; e.stopPropagation();
    const k = c.dataset.feel; feel[k] = k === 'motion' ? (feel.motion === 'calm' ? 'full' : 'calm') : !feel[k]; saveFeel(); document.documentElement.classList.toggle('fx-calm', feel.motion === 'calm');
    p.remove(); feelPanel(); if (k === 'sound' && feel.sound) tink(3);
  });
  screen.appendChild(p);
}
new MutationObserver(feelPanel).observe(screen, { childList: true });
document.documentElement.classList.toggle('fx-calm', feel.motion === 'calm');
}
