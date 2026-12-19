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
    const s = document.createElement('i'); s.className = 'fx-spark' + (hot ? ' hot' : '') + (look.spark ? ' sp-' + look.spark : '');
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
  o.innerHTML = `<div class="fx-seal-ring"><svg viewBox="0 0 120 120" aria-hidden="true">${SEALS[look.seal] || SEALS.hex}<path d="M60 40l6 10-6 10-6-10z" class="gem"/><text x="60" y="84" text-anchor="middle">DONE</text></svg></div>
    <div class="fx-seal-t">Every step struck</div><div class="fx-seal-s">${title ? title.replace(/[&<>"']/g, '') : 'Guide complete'}</div><div class="fx-seal-tap">Tap to continue</div>`;
  o.addEventListener('click', () => o.remove());
  phone.appendChild(o); setTimeout(() => o.isConnected && o.classList.add('out'), 4200); setTimeout(() => o.remove(), 4800);
}
const SEALS = {
  hex: '<path d="M60 8l45 26v52l-45 26-45-26V34z"/><path d="M60 22l33 19v38l-33 19-33-19V41z" class="in"/>',
  round: '<circle cx="60" cy="60" r="52"/><circle cx="60" cy="60" r="38" class="in"/>',
  shield: '<path d="M60 8l46 14v34c0 30-20 48-46 58C34 104 14 86 14 56V22z"/><path d="M60 22l32 10v24c0 22-14 36-32 43-18-7-32-21-32-43V32z" class="in"/>',
  star: '<path d="M60 6l13 27 30-4-17 25 17 25-30-4-13 27-13-27-30 4 17-25-17-25 30 4z"/><circle cx="60" cy="60" r="30" class="in"/>',
};

/* ---- Spark crates: a surprise cosmetic for clearing the daily quests or finishing a guide for the first time.
   Decoration only, so the surprise never gates learning. Rarity: common 60%, rare 30%, legendary 10%. ---- */
const LOOK_KEY = 'telchar.look', CRATE_KEY = 'telchar.crates';
const ld = (k, d) => { try { return JSON.parse(localStorage.getItem(k)) ?? d; } catch { return d; } };
const sv = (k, v) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch {} };
const look = Object.assign({ glow: 'mithril', spark: '', seal: 'hex', owned: ['glow:mithril', 'seal:hex', 'spark:'] }, ld(LOOK_KEY, {}));
const crates = Object.assign({ n: 0, dailySeen: null, sealed: [] }, ld(CRATE_KEY, {}));
const COSMETICS = [
  { id: 'spark:blue', kind: 'spark', v: 'blue', tier: 'common', name: 'Gas-flame sparks', note: 'Sparks burn blue, like a well-tuned torch.' },
  { id: 'spark:green', kind: 'spark', v: 'green', tier: 'common', name: 'Copper-green sparks', note: 'Copper salts colour a flame green.' },
  { id: 'spark:violet', kind: 'spark', v: 'violet', tier: 'common', name: 'Potassium sparks', note: 'A lilac flame, the colour potassium gives.' },
  { id: 'spark:white', kind: 'spark', v: 'white', tier: 'common', name: 'Magnesium sparks', note: 'Brilliant white, every strike.' },
  { id: 'glow:ember', kind: 'glow', v: 'ember', tier: 'rare', name: 'Ember glow', note: 'The whole codex lit in forge orange.' },
  { id: 'glow:gold', kind: 'glow', v: 'gold', tier: 'rare', name: 'Gold glow', note: 'Lit in 22-carat yellow.' },
  { id: 'glow:rose', kind: 'glow', v: 'rose', tier: 'rare', name: 'Rose gold glow', note: 'Copper-rich rose gold.' },
  { id: 'glow:verdigris', kind: 'glow', v: 'verdigris', tier: 'rare', name: 'Verdigris glow', note: 'The green patina of old bronze.' },
  { id: 'glow:silver', kind: 'glow', v: 'silver', tier: 'rare', name: 'Fine silver glow', note: 'Cool, bright, 999 white.' },
  { id: 'seal:round', kind: 'seal', v: 'round', tier: 'legendary', name: 'Signet seal', note: 'Your finished-guide seal becomes a round signet.' },
  { id: 'seal:shield', kind: 'seal', v: 'shield', tier: 'legendary', name: 'Shield seal', note: 'A guild shield stamps each finished guide.' },
  { id: 'seal:star', kind: 'seal', v: 'star', tier: 'legendary', name: 'Star seal', note: 'An eight-point star for every finished guide.' },
];
const GLOWS = { mithril: '#5FE3D6', ember: '#FF9A3D', gold: '#E8C46A', rose: '#F0A08B', verdigris: '#6FD39A', silver: '#D9E2EA' };
function applyLook() {
  document.documentElement.style.setProperty('--mith', GLOWS[look.glow] || GLOWS.mithril);
  sv(LOOK_KEY, look);
}
function earnCrate(why) {
  crates.n++; sv(CRATE_KEY, crates);
  const t = document.createElement('div'); t.className = 'systoast fx-cratetoast'; t.style.top = '120px';
  t.innerHTML = `<div class="sys-h"><span>System</span></div><div><b>Spark crate earned</b></div><div class="lab">${why} · open it in the Hall</div>`;
  phone.appendChild(t); setTimeout(() => t.classList.add('out'), 3200); setTimeout(() => t.remove(), 3800);
}
function rollCosmetic() {
  const r = Math.random(), tier = r < 0.6 ? 'common' : r < 0.9 ? 'rare' : 'legendary';
  const left = COSMETICS.filter(c => !look.owned.includes(c.id));
  if (!left.length) return null;
  const pool = left.filter(c => c.tier === tier);
  return (pool.length ? pool : left)[Math.floor(Math.random() * (pool.length || left.length))];
}
function equip(c) { look[c.kind] = c.v; applyLook(); }
function openCrate() {
  if (crates.n < 1) return;
  crates.n--; sv(CRATE_KEY, crates);
  const c = rollCosmetic();
  if (c) { look.owned.push(c.id); equip(c); }
  const o = document.createElement('div'); o.className = 'fx-crate'; o.setAttribute('role', 'status');
  o.innerHTML = `<div class="fx-crate-box ${c ? 't-' + c.tier : ''}"><svg viewBox="0 0 100 100" aria-hidden="true"><path class="lid" d="M14 30l36-14 36 14-36 14z"/><path d="M14 30v40l36 14V44zM86 30v40L50 84V44z"/></svg></div>
    <div class="fx-crate-r">${c ? `<div class="fx-crate-tier">${c.tier}</div><div class="fx-crate-name">${c.name}</div><div class="fx-crate-note">${c.note} Equipped.</div>` : '<div class="fx-crate-name">Collection complete</div><div class="fx-crate-note">Every cosmetic is yours. Switch between them in the Hall.</div>'}</div>
    <div class="fx-seal-tap">Tap to continue</div>`;
  o.addEventListener('click', () => { o.remove(); refreshPanel(); });
  phone.appendChild(o);
  tink(3); setTimeout(() => { o.classList.add('open'); tink(c?.tier === 'legendary' ? 5 : 4, true); buzz([10, 40, 20]); if (!calm()) { const b = o.querySelector('.fx-crate-box').getBoundingClientRect(); sparks(b.left + b.width / 2, b.top + b.height / 3, 26, true); } }, calm() ? 0 : 650);
}
/* Watch for a newly cleared day of daily quests (app.js stores them under telchar.daily). */
function checkDaily() {
  const d = ld('telchar.daily', []);
  if (crates.dailySeen === null) { crates.dailySeen = d.length; sv(CRATE_KEY, crates); return; }   // first run: no back-pay, no penalty
  if (d.length > crates.dailySeen) { crates.dailySeen = d.length; earnCrate('Daily quests cleared'); }
}
applyLook();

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
    if (all.length > 1 && [...all].every(s => s.classList.contains('done'))) {
      seal(screen.querySelector('h2')?.textContent);
      if (!crates.sealed.includes(guide)) { crates.sealed.push(guide); sv(CRATE_KEY, crates); setTimeout(() => earnCrate('First time through this guide'), 900); }
    }
    checkDaily();
  }, 0);
}, true);

/* ---- Bench feel settings, spark crates and your cosmetics, added to the Hall ---- */
function refreshPanel() { screen.querySelector('.fx-feel')?.remove(); feelPanel(); }
function feelPanel() {
  if (!/^#?(hall)?$/.test(location.hash) || screen.querySelector('.fx-feel')) return;
  checkDaily();
  const p = document.createElement('div'); p.className = 'fx-feel';
  const chip = (k, label, on) => `<button class="fx-chip ${on ? 'on' : ''}" data-feel="${k}">${label}</button>`;
  const owned = COSMETICS.filter(c => look.owned.includes(c.id));
  const wear = (kind, v, name) => `<button class="fx-chip ${look[kind] === v ? 'on' : ''}" data-wear="${kind}:${v}">${name}</button>`;
  p.innerHTML = `<div class="fx-crates"><div><div class="lab">Spark crates</div><div class="fx-crates-n">${crates.n ? `${crates.n} to open` : 'None waiting'}</div>
      <div class="muted small">Clear the daily quests or finish a guide for the first time to earn one.</div></div>
      <button class="fx-open" data-crate ${crates.n ? '' : 'disabled'}>Open</button></div>
    <div class="lab" style="margin-top:14px">Your forge · ${owned.length} of ${COSMETICS.length} found</div>
    <div class="fx-chips">${wear('glow', 'mithril', 'Mithril glow')}${wear('spark', '', 'Ember sparks')}${wear('seal', 'hex', 'Hex seal')}${owned.map(c => wear(c.kind, c.v, c.name)).join('')}</div>
    <div class="lab" style="margin-top:14px">Quick setups</div>
    <div class="fx-chips"><button class="fx-chip" data-preset="quiet">◌ Quiet focus</button><button class="fx-chip" data-preset="full">✦ Full forge</button></div>
    <div class="lab" style="margin-top:14px">Bench feel</div>
    <div class="fx-chips">${chip('sound', feel.sound ? '♪ Sound on' : '♪ Sound off', feel.sound)}${chip('buzz', feel.buzz ? '≋ Buzz on' : '≋ Buzz off', feel.buzz)}${chip('motion', feel.motion === 'calm' ? '◌ Calm motion' : '✦ Full motion', feel.motion !== 'calm')}</div>`;
  p.addEventListener('click', e => {
    e.stopPropagation();
    if (e.target.closest('[data-crate]')) { openCrate(); return; }
    const w = e.target.closest('[data-wear]');
    if (w) { const [kind, v] = w.dataset.wear.split(':'); look[kind] = v; applyLook(); refreshPanel(); if (kind === 'spark') { const r = w.getBoundingClientRect(); sparks(r.left + r.width / 2, r.top, 16); } return; }
    const pr = e.target.closest('[data-preset]');
    if (pr) { // one tap sets every sense at once (twin of Android Comfort quick setups)
      const q = pr.dataset.preset === 'quiet'; feel.sound = !q; feel.buzz = !q; feel.motion = q ? 'calm' : 'full'; saveFeel();
      document.documentElement.classList.toggle('fx-calm', q); refreshPanel();
      if (!q) { tink(4); const r = pr.getBoundingClientRect(); sparks(r.left + r.width / 2, r.top, 14); }
      return;
    }
    const c = e.target.closest('[data-feel]'); if (!c) return;
    const k = c.dataset.feel; feel[k] = k === 'motion' ? (feel.motion === 'calm' ? 'full' : 'calm') : !feel[k]; saveFeel(); document.documentElement.classList.toggle('fx-calm', feel.motion === 'calm');
    refreshPanel(); if (k === 'sound' && feel.sound) tink(3);
  });
  screen.appendChild(p);
}
/* Page entry: animate only after a navigation (hash change), not on the re-render that follows every tap. */
let lastHash = null;
function enter() {
  if (screen.querySelector('.fx-load') || location.hash === lastHash) return;
  lastHash = location.hash;
  screen.classList.remove('fx-enter'); void screen.offsetWidth; screen.classList.add('fx-enter');
  clearTimeout(enter.t); enter.t = setTimeout(() => screen.classList.remove('fx-enter'), 700);
}
/* ---- Hall flourish: a turning sigil behind the title and a bench word that changes every day ---- */
const WORDS = [
  'Measure twice, saw once.', 'Clean metal takes solder; dirty metal takes time.', 'Let the file cut on the push stroke.',
  'Heat the work, not the solder.', 'A sharp graver is a safe graver.', 'Anneal before it fights you.',
  'Small, even blows move more metal than one big one.', 'Fit the joint first. Solder only fills a good fit.',
  'Polish removes metal: be sure before you buff.', 'Rest your eyes every half hour.', 'A finished small piece beats a perfect plan.',
  'Pickle is patient. So are you.', 'Saw with the whole blade, not the middle inch.', 'The bench pin is your third hand.',
  'Mark it, check it, then cut it.', 'Every master kept a scrap box.', 'Quench the work, never the tool.',
  'Slow is smooth, smooth is fast.', 'Ten minutes at the bench still counts.', 'Write down what went wrong. That is your next lesson.',
];
function hallFlourish() {
  const hero = screen.querySelector('.hero'); if (!hero || hero.querySelector('.fx-word')) return;
  // The hero's own anvil seal (style.css .hero::after) is the art now, so no second sigil here.
  const day = Math.floor((Date.now() - new Date().getTimezoneOffset() * 6e4) / 864e5);
  const saying = WORDS[day % WORDS.length];
  hero.insertAdjacentHTML('beforeend', `<div class="fx-word"><b>Bench word</b><span>${saying}</span></div>`);
  linkBenchWord(hero.querySelector('.fx-word'), saying);
}
// The saying's craft word becomes a tap target: a short definition opens in place, with a way on to the Glossary.
async function linkBenchWord(box, saying) {
  let gl; try { gl = (await getCodex()).glossary || []; } catch { return; }
  const stem = t => t.toLowerCase().replace(/(ing|ed|e)$/, '');
  let hit = null, at = -1, len = 0;
  for (const g of gl) {
    const m = new RegExp(`\\b${stem(g.term).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\w*`, 'i').exec(saying);
    if (m && (!hit || m.index < at || (m.index === at && m[0].length > len))) { hit = g; at = m.index; len = m[0].length; }
  }
  const span = box.querySelector('span'); if (!hit || !span || !box.isConnected) return;
  span.innerHTML = `${saying.slice(0, at)}<button class="fx-wterm" aria-expanded="false">${saying.slice(at, at + len)}</button>${saying.slice(at + len)}`;
  box.insertAdjacentHTML('afterend', `<div class="fx-wdef" hidden><b>${hit.term}</b> ${hit.def} <button class="fx-wgo">Open in Glossary ›</button></div>`);
  const def = box.nextElementSibling, btn = span.querySelector('.fx-wterm');
  btn.addEventListener('click', e => { e.stopPropagation(); def.hidden = !def.hidden; btn.setAttribute('aria-expanded', !def.hidden); if (!def.hidden) tink(); });
  def.querySelector('.fx-wgo').addEventListener('click', e => {
    e.stopPropagation(); location.hash = '#glossary';
    const fill = () => { const q = document.getElementById('glq'); if (!q) return setTimeout(fill, 40); q.value = hit.term; q.dispatchEvent(new Event('input', { bubbles: true })); };
    setTimeout(fill, 40);
  });
}
/* ---- Codex watermarks, sticky header state and guide reading progress ---- */
function codexMarks() {
  screen.querySelectorAll('a.plate[href^="#d-"]').forEach(a => {
    if (a.querySelector('.fx-wm')) return;
    const g = a.querySelector('.hex')?.textContent.trim(); if (!g) return;
    const w = document.createElement('span'); w.className = 'fx-wm'; w.setAttribute('aria-hidden', 'true'); w.textContent = g; a.prepend(w);
  });
}
function headerState() {
  const h = screen.querySelector(':scope > .hdr'); if (!h) return;
  h.classList.toggle('fx-stuck', screen.scrollTop > 8);
  if (/^#t-/.test(location.hash)) {
    let bar = h.querySelector('.fx-read'); if (!bar) { bar = document.createElement('i'); bar.className = 'fx-read'; h.appendChild(bar); }
    const max = screen.scrollHeight - screen.clientHeight;
    bar.style.transform = `scaleX(${max > 0 ? Math.min(1, screen.scrollTop / max) : 0})`;
  }
}
screen.addEventListener('scroll', () => requestAnimationFrame(headerState), { passive: true });
/* ---- Achievements: name every locked one and show how close you are. Keep in step with Forge.progress() on Android. ---- */
let achBest = null;
function achProgress() {
  if (location.hash !== '#ach') return;
  achBest = null;
  const L = ld('telchar.log', {}), days = Object.keys(L).filter(k => L[k].s || L[k].m || L[k].t).length;
  const v = { steps: ld('telchar.steps', []).length, mastered: ld('telchar.mastered', []).length, daily: ld('telchar.daily', []).length, sessions: ld('telchar.sessions', []).length, days };
  const GOALS = { 'First spark': ['steps', 1], 'Hammer rhythm': ['steps', 50], 'A thousand blows': ['steps', 500], 'Tempered': ['mastered', 1], 'Ten in the fire': ['mastered', 10],
    'Fifty forged': ['mastered', 50], 'Daily clear': ['daily', 1], 'Seven fires': ['daily', 7], 'Keeping it warm': ['days', 3], 'Eternal flame': ['days', 14],
    'Stoked': ['sessions', 1], 'Deep work': ['sessions', 10] };
  const names = Object.keys(GOALS), owned = ld('telchar.ach', []);
  // The app lists achievements in a fixed order; read each card's description to find its name.
  const ACH_BY_DESC = { 'Check off your first step': 'First spark', 'Check off 50 steps': 'Hammer rhythm', 'Check off 500 steps': 'A thousand blows', 'Master your first skill': 'Tempered',
    'Master every core skill': 'Foundation stone', 'Master 10 skills': 'Ten in the fire', 'Master 50 skills': 'Fifty forged', 'Master a skill in every discipline': 'All-rounder',
    'Master a masterwork skill': 'Masterwork', 'Clear all three daily quests': 'Daily clear', 'Clear the daily quests on 7 days': 'Seven fires',
    'Work at the bench on 3 different days': 'Keeping it warm', 'Work at the bench on 14 different days': 'Eternal flame', 'Work after 10 PM': 'Night smith',
    'Work before 7 AM': 'Dawn hammer', 'Finish a quest route': 'Quest complete', 'Finish a forge timer session': 'Stoked', 'Finish 10 forge timer sessions': 'Deep work' };
  screen.querySelectorAll('.ach:not(.on):not([data-fx])').forEach(card => {
    card.dataset.fx = 1;
    const name = ACH_BY_DESC[card.querySelector('span')?.textContent.trim()]; if (!name) return;
    card.querySelector('b').textContent = name; card.setAttribute('aria-label', `Locked: ${name}`);
    const g = GOALS[name]; if (!g || owned.includes(name)) return;
    const have = Math.min(v[g[0]], g[1]), pct = have / g[1];
    const face = card.querySelector('.card') || card, no = face.querySelector('.no');
    const near = pct >= 0.6 && pct < 1;
    const html = `<div class="fx-achbar"><i style="width:${pct * 100}%"></i></div><div class="fx-achn">${near ? 'Nearly there · ' : ''}${have} / ${g[1]}</div>`;
    no ? no.insertAdjacentHTML('beforebegin', html) : face.insertAdjacentHTML('beforeend', html);
    if (near) card.classList.add('fx-near');
    const left = g[1] - have;
    if (pct < 1 && (!achBest || pct > achBest.pct || (pct === achBest.pct && left < achBest.left))) achBest = { pct, left, name, desc: card.querySelector('span')?.textContent.trim() || '', have, of: g[1] };
  });
  // Closest to unlocking: one named, small next goal at the top beats scanning eighteen cards
  if (achBest && !screen.querySelector('.fx-closest')) {
    const grid = screen.querySelector('.ach')?.parentElement;
    grid?.insertAdjacentHTML('beforebegin', `<div class="plate fx-closest" style="--accent:var(--gold)"><div class="eb">Closest to unlocking</div>
      <h3>${achBest.name}</h3><div class="lab">${achBest.desc} · ${achBest.left === 1 ? 'one more to go' : `${achBest.left} more to go`}</div>
      <div class="fx-dprog" style="margin-top:10px"><i style="width:${achBest.pct * 100}%"></i></div></div>`);
  }
}
/* ---- Ages: eras ignite as they scroll into view, and a floating marker shows the period you're in ---- */
let ageIO = null, whenTimer = 0;
function agesLight() {
  if (location.hash !== '#ages') { phone.querySelector('.fx-when')?.remove(); return; }
  const rows = [...screen.querySelectorAll('.tl:not([data-fx])')]; if (!rows.length) return;
  if (calm()) return;
  ageIO = ageIO || new IntersectionObserver(es => es.forEach(e => {
    if (e.isIntersecting && e.target.classList.contains('fx-dark')) { e.target.classList.replace('fx-dark', 'fx-lit'); ageIO.unobserve(e.target); }
  }), { root: screen, rootMargin: '0px 0px -25% 0px' });
  rows.forEach(r => { r.dataset.fx = 1; r.classList.add('fx-dark'); ageIO.observe(r); });
}
function agesWhen() {
  if (location.hash !== '#ages') return;
  let w = phone.querySelector('.fx-when');
  if (!w) { w = document.createElement('div'); w.className = 'fx-when'; w.setAttribute('aria-hidden', 'true'); phone.appendChild(w); }
  const top = screen.getBoundingClientRect().top + 120;
  const row = [...screen.querySelectorAll('.tl')].find(r => r.getBoundingClientRect().bottom > top);
  if (!row || screen.scrollTop < 120) { w.classList.remove('on'); return; }
  const period = row.querySelector('.lab')?.textContent || '', name = row.querySelector('h3')?.textContent || '';
  w.innerHTML = `${period.replace(/[&<>]/g, '')}<b>${name.replace(/[&<>]/g, '')}</b>`;
  w.classList.add('on'); clearTimeout(whenTimer); whenTimer = setTimeout(() => w.classList.remove('on'), 1400);
}
screen.addEventListener('scroll', () => requestAnimationFrame(agesWhen), { passive: true });
/* ---- Forge with me: a focus room around the forge timer. A quiet smith works at the next bench (body doubling),
   a big ring shows the time left (time blindness), a soft forge hum is optional, and stopping early is fine. ---- */
const FOCUS = { start: 0, mins: 0, iv: 0, el: null, hum: null, said: 0 };
const NEIGHBOUR = ['Filing a bezel', 'Annealing a coil of wire', 'Sawing out a pierced panel', 'Sanding a ring shank', 'Fluxing a joint', 'Drawing down wire',
  'Setting a cabochon', 'Burnishing an edge', 'Pickling a pendant', 'Planishing a cuff', 'Sorting jump rings', 'Sharpening a graver'];
screen.addEventListener('click', e => { const b = e.target.closest('[data-timer]'); if (b) { FOCUS.start = Date.now(); FOCUS.mins = +b.dataset.timer; FOCUS.said = 0; } }, true);
function timerButton() {
  const ft = phone.querySelector('#forgetimer'); if (!ft || ft.querySelector('.fx-withme')) return;
  const b = document.createElement('button'); b.className = 'fx-withme'; b.textContent = 'Forge with me'; b.setAttribute('aria-label', 'Open focus room');
  b.addEventListener('click', e => { e.stopPropagation(); openFocus(); });
  ft.querySelector('[data-timerstop]')?.before(b);
}
new MutationObserver(timerButton).observe(phone, { childList: true, subtree: true });
function humOn() {
  if (FOCUS.hum || !feel.sound) return;
  try {
    ac = ac || new (window.AudioContext || window.webkitAudioContext)();
    const len = ac.sampleRate * 2, buf = ac.createBuffer(1, len, ac.sampleRate), d = buf.getChannelData(0);
    let last = 0; for (let i = 0; i < len; i++) { const w = Math.random() * 2 - 1; last = (last + 0.02 * w) / 1.02; d[i] = last * 3.2; }   // brown noise: a low furnace roar
    const src = ac.createBufferSource(); src.buffer = buf; src.loop = true;
    const lp = ac.createBiquadFilter(); lp.type = 'lowpass'; lp.frequency.value = 420;
    const g = ac.createGain(); g.gain.value = 0; g.gain.linearRampToValueAtTime(0.16, ac.currentTime + 2);
    src.connect(lp).connect(g).connect(ac.destination); src.start(); FOCUS.hum = { src, g };
  } catch {}
}
function humOff() { if (!FOCUS.hum) return; const h = FOCUS.hum; FOCUS.hum = null; try { h.g.gain.linearRampToValueAtTime(0, ac.currentTime + 1); setTimeout(() => h.src.stop(), 1100); } catch {} }
function openFocus() {
  if (FOCUS.el || !FOCUS.mins) return;
  const o = document.createElement('div'); o.className = 'fx-focus'; o.setAttribute('role', 'dialog'); o.setAttribute('aria-label', 'Forge with me');
  o.innerHTML = `<div class="fx-f-top"><span class="lab">Forge with me</span><button class="fx-f-x" aria-label="Back to the guide">↓</button></div>
    <div class="fx-f-ring"><svg viewBox="0 0 200 200" aria-hidden="true"><circle class="trk" cx="100" cy="100" r="88"/><circle class="arc" cx="100" cy="100" r="88"/>
      <g class="ticks">${Array.from({ length: 60 }, (_, i) => `<line x1="100" y1="${i % 5 ? 18 : 14}" x2="100" y2="22" transform="rotate(${i * 6} 100 100)"/>`).join('')}</g></svg>
      <div class="fx-f-time"><b>--:--</b><span>left at the bench</span></div></div>
    <div class="fx-f-mate"><svg viewBox="0 0 120 70" aria-hidden="true"><path class="bench" d="M8 58h104M18 58v10M102 58v10"/><path class="anvil" d="M58 58v-6h-8l-4-6h28l6 4h-6l-4 2v6z"/>
      <g class="smith"><circle cx="34" cy="22" r="6"/><path d="M34 28v18M34 46l-6 12M34 46l6 12M34 32l10 6"/><g class="arm"><path d="M44 38l8-10"/><path class="ham" d="M49 25l7 5"/></g></g>
      <g class="sparks"><i></i></g></svg>
      <div><div class="fx-f-who">A smith at the next bench</div><div class="fx-f-doing"></div></div></div>
    <div class="fx-f-nudge" hidden></div>
    <div class="fx-f-btns"><button class="fx-chip" data-hum>${feel.sound ? '♪ Forge hum' : '♪ Sound is off'}</button><button class="fx-open fx-f-done">Done for now</button></div>`;
  phone.appendChild(o); FOCUS.el = o;
  o.querySelector('.fx-f-x').addEventListener('click', closeFocus);
  o.querySelector('[data-hum]').addEventListener('click', e => { if (!feel.sound) return; FOCUS.hum ? humOff() : humOn(); e.target.classList.toggle('on', !!FOCUS.hum); });
  o.querySelector('.fx-f-done').addEventListener('click', () => {
    const m = Math.max(1, Math.round((Date.now() - FOCUS.start) / 60000));
    phone.querySelector('#forgetimer [data-timerstop]')?.click();
    o.querySelector('.fx-f-nudge').hidden = false;
    o.querySelector('.fx-f-nudge').innerHTML = `<b>${m} minute${m === 1 ? '' : 's'} at the bench.</b> Every one counts. Come back whenever you're ready.`;
    o.querySelector('.fx-f-btns').innerHTML = '<button class="fx-open fx-f-close">Close</button>';
    o.querySelector('.fx-f-close').addEventListener('click', closeFocus);
    clearInterval(FOCUS.iv); humOff();
  });
  tickFocus(); FOCUS.iv = setInterval(tickFocus, 1000);
}
function closeFocus() { clearInterval(FOCUS.iv); humOff(); FOCUS.el?.remove(); FOCUS.el = null; }
function tickFocus() {
  const o = FOCUS.el; if (!o) return;
  const total = FOCUS.mins * 60000, el = Date.now() - FOCUS.start, left = Math.max(0, total - el);
  const arc = o.querySelector('.arc'), C = 2 * Math.PI * 88;
  arc.style.strokeDasharray = C; arc.style.strokeDashoffset = C * (1 - left / total);
  o.querySelector('.fx-f-time b').textContent = `${Math.floor(left / 60000)}:${String(Math.floor(left / 1000) % 60).padStart(2, '0')}`;
  const doing = o.querySelector('.fx-f-doing'), slot = Math.floor(el / 240000);           // the neighbour changes job every four minutes
  doing.textContent = NEIGHBOUR[(slot + FOCUS.mins) % NEIGHBOUR.length] + '…';
  // A gentle nudge: halfway on long sessions rest the eyes (20-20-20); at the end stand and stretch
  const n = o.querySelector('.fx-f-nudge');
  if (FOCUS.mins >= 20 && el > total / 2 && FOCUS.said < 1) { FOCUS.said = 1; n.hidden = false; n.innerHTML = '<b>Halfway.</b> Look at something across the room for 20 seconds, then carry on.'; setTimeout(() => { if (FOCUS.said === 1) n.hidden = true; }, 20000); tink(2); }
  if (!left && FOCUS.said < 2) {
    FOCUS.said = 2; n.hidden = false; n.innerHTML = '<b>Session complete.</b> Stand up, roll your shoulders and shake out your hands.';
    o.querySelector('.fx-f-btns').innerHTML = '<button class="fx-open fx-f-close">Close</button>';
    o.querySelector('.fx-f-close').addEventListener('click', closeFocus); clearInterval(FOCUS.iv); humOff();
  }
}
/* ---- Search home: an empty search box is a dead end, so offer starting points, recent searches and a surprise ---- */
const SUGGEST = ['bezel', 'granulation', 'hard solder', 'firescale', 'annealing', 'prong setting', 'enamel', 'lost wax', 'chain', 'polishing'];
let codexIds = null;
function searchHome() {
  if (location.hash !== '#search') return;
  const q = screen.querySelector('#q'), res = screen.querySelector('#results'); if (!q || !res || screen.querySelector('.fx-shome')) return;
  const home = document.createElement('div'); home.className = 'fx-shome';
  const recent = ld('telchar.recent', []);
  home.innerHTML = `${recent.length ? `<div class="sec fx-shsec"><div class="eb">Recent</div></div><div class="fx-chips">${recent.map(r => `<button class="fx-chip" data-q="${r.replace(/[&<>"']/g, '')}">↺ ${r.replace(/[&<>"']/g, '')}</button>`).join('')}</div>` : ''}
    <div class="sec fx-shsec"><div class="eb">Try one</div></div><div class="fx-chips">${SUGGEST.map(w => `<button class="fx-chip" data-q="${w}">${w}</button>`).join('')}</div>
    <button class="fx-surprise" data-surprise><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 2.5l8.2 4.75v9.5L12 21.5l-8.2-4.75v-9.5z"/><path d="M12 8l2 4-2 4-2-4z"/></svg>
      <span><b>Surprise me</b><i>Open a random guide. Something new to learn today.</i></span></button>`;
  res.after(home);
  const show = () => { home.hidden = !!q.value.trim(); };
  let t = 0;
  q.addEventListener('input', () => { show(); clearTimeout(t); t = setTimeout(() => {
    const v = q.value.trim().toLowerCase(); if (v.length < 3 || !res.children.length) return;
    sv('telchar.recent', [v, ...ld('telchar.recent', []).filter(x => x !== v)].slice(0, 6)); }, 1500); });
  home.addEventListener('click', async e => {
    e.stopPropagation();
    const c = e.target.closest('[data-q]');
    if (c) { q.value = c.dataset.q; q.dispatchEvent(new Event('input')); q.focus(); return; }
    if (e.target.closest('[data-surprise]')) {
      try { codexIds = codexIds || (await (await fetch('codex.json')).json()).techniques.map(t => t.id); } catch { return; }
      const b = e.target.closest('[data-surprise]').getBoundingClientRect(); sparks(b.left + 30, b.top + 20, 18, true); tink(4);
      setTimeout(() => { location.hash = 't-' + codexIds[Math.floor(Math.random() * codexIds.length)]; }, calm() ? 0 : 260);
    }
  });
  show();
}
/* ---- Fix it: mark a problem solved for a small, kind reward, and see how many you've beaten ---- */
function fixSolved() {
  const rows = screen.querySelectorAll('details.fixit:not([data-fx])'); if (!rows.length) return;
  const solved = new Set(ld('telchar.solved', []));
  const count = () => { const n = ld('telchar.solved', []).length, el = screen.querySelector('.fx-solvedn'); if (el) el.textContent = n ? `${n} problem${n === 1 ? '' : 's'} solved at your bench` : ''; };
  if (location.hash === '#fix' && !screen.querySelector('.fx-solvedn')) { const h = screen.querySelector(':scope > .hdr'); h?.insertAdjacentHTML('afterend', '<div class="fx-solvedn"></div>'); }
  rows.forEach(d => {
    d.dataset.fx = 1;
    const sym = d.querySelector('summary')?.textContent.trim(); if (!sym) return;
    if (solved.has(sym)) d.classList.add('fx-solved');
    const b = document.createElement('button'); b.className = 'fx-solve' + (solved.has(sym) ? ' on' : ''); b.textContent = solved.has(sym) ? '✓ Solved' : 'I fixed it';
    b.addEventListener('click', e => {
      e.preventDefault(); e.stopPropagation();
      const now = new Set(ld('telchar.solved', [])), on = !now.has(sym);
      on ? now.add(sym) : now.delete(sym); sv('telchar.solved', [...now]);
      b.classList.toggle('on', on); b.textContent = on ? '✓ Solved' : 'I fixed it'; d.classList.toggle('fx-solved', on); count();
      if (on) { const r = b.getBoundingClientRect(); sparks(r.left + r.width / 2, r.top, 16); tink(4); buzz(12); }
    });
    d.appendChild(b);
  });
  count();
}
/* ---- Learning paths: a route line through the steps and a segmented progress bar with the next step one tap away ---- */
function pathRoute() {
  if (!/^#p-/.test(location.hash) || screen.querySelector('.fx-route')) return;
  const rows = [...screen.querySelectorAll(':scope > .row')].filter(r => r.querySelector('span.step')); if (!rows.length) return;
  const accent = getComputedStyle(screen.querySelector(':scope > .hdr') || screen).getPropertyValue('--accent').trim() || 'var(--mith)';
  let next = -1;
  const segs = rows.map((r, i) => { r.classList.add('fx-prow'); r.style.setProperty('--pa', accent);
    const done = r.querySelector('span.step').textContent.trim() === '✓'; if (done) r.classList.add('fx-pdone');
    if (!done && next < 0) { next = i; r.classList.add('fx-pnext'); }
    return `<i class="${done ? 'on' : i === next ? 'nx' : ''}"></i>`; }).join('');
  const nextRow = rows[next], title = nextRow?.querySelector('h3')?.textContent || '', href = nextRow?.querySelector('a.plate')?.getAttribute('href');
  const doneN = rows.filter(r => r.classList.contains('fx-pdone')).length;
  const box = document.createElement('div'); box.className = 'fx-route'; box.style.setProperty('--pa', accent);
  box.innerHTML = `<div class="fx-route-bar">${segs}</div><div class="fx-route-row"><span class="lab">${doneN} of ${rows.length} on the route</span>
    ${href ? `<a class="fx-route-go" href="${href}">Next up · ${title.replace(/[&<>"']/g, '')} ›</a>` : '<span class="lab" style="color:var(--pa)">Route complete</span>'}</div>`;
  rows[0].before(box);
}
/* ---- Discipline pages: a long list becomes a choosable one, filtered by level or what's still to learn ---- */
const LEVEL_NAMES = ['', 'Apprentice', 'Journeyman', 'Craftsman', 'Master', 'Grandmaster'];
let discFilter = 'all';
function discFilters() {
  if (!/^#d-/.test(location.hash) || screen.querySelector('.fx-dfilter')) return;
  const rows = [...screen.querySelectorAll(':scope > a.plate[href^="#t-"]')]; if (rows.length < 6) return;
  rows.forEach(r => { r.dataset.lv = r.querySelectorAll('.pips i.on').length; if (r.querySelector('.badge')) r.dataset.done = 1; });
  const levels = [...new Set(rows.map(r => +r.dataset.lv))].filter(Boolean).sort();
  const done = rows.filter(r => r.dataset.done).length;
  const bar = document.createElement('div'); bar.className = 'fx-dfilter';
  const chip = (k, label, n) => `<button class="fx-chip" data-df="${k}">${label} <b>${n}</b></button>`;
  bar.innerHTML = `<div class="fx-dprog"><i style="width:${done / rows.length * 100}%"></i></div><div class="lab">${done} of ${rows.length} mastered</div>
    <div class="fx-chips">${chip('all', 'All', rows.length)}${chip('todo', 'To learn', rows.length - done)}${levels.map(l => chip('l' + l, LEVEL_NAMES[l] || 'Level ' + l, rows.filter(r => +r.dataset.lv === l).length)).join('')}</div>`;
  rows[0].before(bar);
  const apply = () => {
    bar.querySelectorAll('[data-df]').forEach(c => c.classList.toggle('on', c.dataset.df === discFilter));
    rows.forEach(r => { r.hidden = discFilter === 'todo' ? !!r.dataset.done : discFilter.startsWith('l') ? r.dataset.lv !== discFilter.slice(1) : false; });
  };
  bar.addEventListener('click', e => { const c = e.target.closest('[data-df]'); if (!c) return; e.stopPropagation(); discFilter = c.dataset.df; apply(); });
  apply();
}
window.addEventListener('hashchange', () => { if (!/^#d-/.test(location.hash)) discFilter = 'all'; });

/* ---- Glossary: an A–Z strip to jump straight to a letter ---- */
function glossaryAZ() {
  if (location.hash !== '#glossary' || screen.querySelector('.fx-az')) return;
  const q = screen.querySelector('#glq'); if (!q) return;
  const az = document.createElement('div'); az.className = 'fx-az';
  az.innerHTML = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.split('').map(l => `<button data-az="${l}">${l}</button>`).join('');
  q.after(az);
  const mark = () => { const have = new Set([...screen.querySelectorAll('#glres h3, #glres b')].map(h => h.textContent.trim()[0]?.toUpperCase())); az.querySelectorAll('button').forEach(b => b.disabled = !have.has(b.dataset.az)); };
  az.addEventListener('click', e => {
    const b = e.target.closest('[data-az]'); if (!b) return; e.stopPropagation();
    const t = [...screen.querySelectorAll('#glres h3, #glres b')].find(h => h.textContent.trim().toUpperCase().startsWith(b.dataset.az));
    if (t) { const plate = t.closest('.plate') || t; screen.scrollTop += plate.getBoundingClientRect().top - screen.getBoundingClientRect().top - 120; }
  });
  q.addEventListener('input', () => setTimeout(mark, 0)); mark();
}
/* ---- Your next move (web twin of Android's NextMove): one clear action at the top of the Hall.
   Finish the guide you were halfway through, else the next step on a learning path. "Back to the bench"
   lands on the first unticked step, so starting again costs one tap. ---- */
const SEEN_KEY = 'telchar.seen';
let codexData = null;
const getCodex = async () => codexData || (codexData = await (await fetch('codex.json')).json());
function trackSeen() {
  const m = /^#t-(.+)$/.exec(location.hash); if (!m) return;
  const seen = ld(SEEN_KEY, []).filter(x => x !== m[1]); seen.unshift(m[1]); sv(SEEN_KEY, seen.slice(0, 12));
  if (sessionStorage.getItem('fx.resume') === m[1]) {
    sessionStorage.removeItem('fx.resume');
    setTimeout(() => {
      const st = screen.querySelector('.step:not(.done)'); if (!st) return;
      st.scrollIntoView({ block: 'center', behavior: calm() ? 'auto' : 'smooth' }); st.classList.add('fx-here');
      setTimeout(() => st.classList.remove('fx-here'), 2400);
    }, 120);
  }
}
async function nextMove() {
  if (!(location.hash === '' || location.hash === '#' || location.hash === '#hall')) return;
  const anchor = screen.querySelector('.hero + .plate'); if (!anchor || screen.querySelector('.fx-move')) return;
  let C; try { C = await getCodex(); } catch { return; }
  if (screen.querySelector('.fx-move') || !anchor.isConnected) return;
  const tech = id => C.techniques.find(t => t.id === id), steps = new Set(ld('telchar.steps', [])), mastered = new Set(ld('telchar.mastered', []));
  const doneOf = t => t.steps.filter((_, i) => steps.has(`${t.id}#${i}`)).length;
  const accentOf = t => C.disciplines.find(d => d.id === t.discipline)?.accent || 'var(--mithril)';
  const half = ld(SEEN_KEY, []).map(tech).find(t => t && !mastered.has(t.id) && t.steps.length && doneOf(t) > 0 && doneOf(t) < t.steps.length);
  let mv = null;
  if (half) { const d = doneOf(half); mv = { why: 'Pick up where you stopped', title: half.title, detail: `Step ${d + 1} of ${half.steps.length} is next`, go: 'Back to the bench ›', color: accentOf(half), f: d / half.steps.length, id: half.id, resume: true }; }
  else {
    const p = C.paths.find(p => { const d = p.steps.filter(id => mastered.has(id)).length; return d > 0 && d < p.steps.length; }) || C.paths.find(p => p.steps.some(id => !mastered.has(id)));
    const t = p && tech(p.steps.find(id => !mastered.has(id)));
    if (t) { const d = p.steps.filter(id => mastered.has(id)).length; mv = { why: d ? `Next on ${p.name}` : 'A good first guide', title: t.title, detail: [t.time, t.level ? LEVEL_NAMES[t.level] : ''].filter(Boolean).join(' · '), go: 'Open the guide ›', color: p.accent, f: d ? d / p.steps.length : null, id: t.id }; }
  }
  if (!mv) return;
  // Welcome back (fresh-start effect): after 3+ days away, the card greets you and asks for one step only.
  // It never counts the days missed.
  const L = ld('telchar.log', {}), today = new Date(), key = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  const act = Object.keys(L).filter(k => L[k].s || L[k].m || L[k].t).sort(), last = act[act.length - 1];
  const away = last && last !== key(today) && (today - new Date(last + 'T12:00')) / 864e5 >= 3;
  if (away) { mv.welcome = true; mv.why = 'Welcome back to the bench'; mv.detail = `One step is plenty today. ${mv.detail || ''}`.trim(); }
  const c = String(mv.color).startsWith('#') || String(mv.color).startsWith('var') ? mv.color : '#' + Number(mv.color).toString(16).slice(-6);
  anchor.insertAdjacentHTML('beforebegin', `<a class="plate fx-move${mv.welcome ? ' fx-welcome' : ''}" style="--accent:${c}" href="#t-${mv.id}" ${mv.resume ? `data-resume="${mv.id}"` : ''}>
    <div class="eb" style="--accent:${c}">Your next move</div><div class="lab fx-mwhy">${mv.why}</div>
    <h3>${mv.title.replace(/</g, '&lt;')}</h3>${mv.detail ? `<p class="fx-mdet">${mv.detail}</p>` : ''}
    ${mv.f != null ? `<div class="bar"><i style="width:${Math.round(mv.f * 100)}%"></i></div>` : ''}<span class="fx-mgo">${mv.go}</span></a>`);
}
screen.addEventListener('click', e => { const r = e.target.closest('[data-resume]'); if (r) sessionStorage.setItem('fx.resume', r.dataset.resume); });
/* ---- Guide map: long guides (20+ sections) get a small "Sections" button that opens a jump list,
   with the section you're in marked. Less scrolling hunt, less losing your place. ---- */
let secBtn = null, secSheet = null;
const guideSecs = () => [...screen.querySelectorAll('.eb')].filter(e => !e.closest('.hdr, .fx-move, .fx-word, .plate .plate') && e.textContent.trim())
  .filter((e, i, a) => a.findIndex(x => x.textContent.trim() === e.textContent.trim()) === i);
function guideMap() {
  const on = /^#t-/.test(location.hash) && guideSecs().length >= 6;
  if (!on) { secBtn?.remove(); secSheet?.remove(); secBtn = secSheet = null; return; }
  if (!secBtn) {
    secBtn = document.createElement('button'); secBtn.className = 'fx-secbtn'; secBtn.type = 'button';
    secBtn.setAttribute('aria-label', 'Jump to a section');
    secBtn.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 7h14M5 12h10M5 17h12"/></svg><span>Sections</span>';
    phone.appendChild(secBtn);
    secBtn.addEventListener('click', openSecs);
  }
  // wear the guide's own discipline colour, like the header and reading line do
  const acc = screen.querySelector(':scope > .hdr')?.style.getPropertyValue('--accent').trim();
  if (acc) secBtn.style.setProperty('--sa', acc); else secBtn.style.removeProperty('--sa');
}
function openSecs() {
  if (secSheet) { closeSecs(); return; }
  const secs = guideSecs(), top = screen.getBoundingClientRect().top + 90;
  let cur = 0; secs.forEach((e, i) => { if (e.getBoundingClientRect().top <= top) cur = i; });
  secSheet = document.createElement('div'); secSheet.className = 'fx-secs'; secSheet.setAttribute('role', 'dialog'); secSheet.setAttribute('aria-label', 'Sections'); if (secBtn?.style.getPropertyValue('--sa')) secSheet.style.setProperty('--sa', secBtn.style.getPropertyValue('--sa'));
  secSheet.innerHTML = `<div class="fx-secs-in"><div class="eb">In this guide</div>${secs.map((e, i) => `<button type="button" data-sec="${i}" class="${i === cur ? 'on' : ''}">${e.textContent.trim().split('·')[0].replace(/</g, '&lt;')}</button>`).join('')}</div>`;
  phone.appendChild(secSheet);
  requestAnimationFrame(() => secSheet && secSheet.classList.add('open'));
  { const inn = secSheet.querySelector('.fx-secs-in'), o = secSheet.querySelector('.on'); if (o) inn.scrollTop = o.offsetTop - 120; }
  secSheet.addEventListener('click', ev => {
    const b = ev.target.closest('[data-sec]');
    if (b) { const t = secs[+b.dataset.sec]; screen.scrollTo({ top: screen.scrollTop + t.getBoundingClientRect().top - screen.getBoundingClientRect().top - 70, behavior: calm() ? 'auto' : 'smooth' }); tink(1); }
    closeSecs();
  });
}
function closeSecs() { const s = secSheet; secSheet = null; if (!s) return; s.classList.remove('open'); setTimeout(() => s.remove(), 200); }
addEventListener('hashchange', closeSecs);
/* ---- Drill feel: a right answer throws sparks and rings the anvil; a quiet "in a row" count builds
   (it just resets on a miss, with no message); Next becomes one big target, and 1-4 / Enter work on a keyboard. ---- */
let rcRun = 0, rcSeen = '', rcBest = 0;
function drillFx() {
  if (!/^#(rc-|recall)/.test(location.hash)) { rcRun = 0; rcSeen = ''; rcBest = 0; return; }
  drillDone();
  const lab = screen.querySelector('.lab.pad'), nx = screen.querySelector('[data-rcnext]');
  if (nx && !nx.classList.contains('fx-next')) nx.classList.add('fx-next');
  if (lab && rcRun >= 2 && !lab.querySelector('.fx-run')) lab.insertAdjacentHTML('beforeend', `<span class="fx-run">${rcRun} in a row</span>`);
  if (!nx || !lab) return;
  const key = location.hash + lab.firstChild.textContent; if (key === rcSeen) return; rcSeen = key;
  const right = screen.querySelector('.rcopt.right'), wrong = screen.querySelector('.rcopt.wrong');
  if (right && !wrong) {
    rcRun++; rcBest = Math.max(rcBest, rcRun); const r = right.getBoundingClientRect(); sparks(r.left + 28, r.top + r.height / 2, 10 + Math.min(rcRun, 6) * 3, rcRun >= 5); tink(Math.min(1 + Math.floor(rcRun / 2), 5)); buzz(12);
    right.classList.add('fx-hit');
    const st = screen.querySelector('a[href^="#st-"]');
    if (st) { const eye = ld(EYE_KEY, []), id = st.getAttribute('href').slice(4); if (!eye.includes(id)) { eye.push(id); sv(EYE_KEY, eye); eyeNew = id; } }
    if (rcRun >= 2) { lab.querySelector('.fx-run')?.remove(); lab.insertAdjacentHTML('beforeend', `<span class="fx-run pop">${rcRun} in a row</span>`); }
  } else if (wrong) rcRun = 0;
}
/* The end of a drill: the session card gets the maker's seal stamped in with sparks, the score inside it,
   and the longest run. Missed cards are framed as coming back, never as failures. */
function drillDone() {
  const pl = [...screen.querySelectorAll('.plate')].find(p => /Session complete/i.test(p.querySelector('.eb')?.textContent || ''));
  if (!pl || pl.querySelector('.fx-done')) return;
  const m = /(\d+) of (\d+)/.exec(pl.querySelector('h3')?.textContent || ''); if (!m) return;
  const [got, of] = [+m[1], +m[2]];
  pl.classList.add('fx-donecard');
  pl.insertAdjacentHTML('afterbegin', `<div class="fx-done"><svg viewBox="0 0 120 120" aria-hidden="true">${SEALS[look.seal] || SEALS.hex}<text x="60" y="66" text-anchor="middle" class="n">${got}/${of}</text><text x="60" y="84" text-anchor="middle">RIGHT</text></svg></div>`);
  if (rcBest >= 2) pl.querySelector('h3').insertAdjacentHTML('afterend', `<div class="lab fx-best">Longest run: ${rcBest} in a row</div>`);
  requestAnimationFrame(() => { const r = pl.querySelector('.fx-done').getBoundingClientRect(); sparks(r.left + r.width / 2, r.top + r.height / 2, 30, true); tink(5, true); buzz([12, 60, 24]); });
  rcBest = 0;
}
addEventListener('keydown', e => {
  if (!/^#(rc-|recall)/.test(location.hash) || e.target.closest('input, textarea')) return;
  const n = '1234'.indexOf(e.key);
  if (n >= 0) screen.querySelectorAll('.rcopt:not([disabled])')[n]?.click();
  else if (e.key === 'Enter' || e.key === ' ') { const nx = screen.querySelector('[data-rcnext]'); if (nx) { e.preventDefault(); nx.click(); } }
});
/* ---- Your eye: every style you've named right in "Identify the style" gets a gold stamp in the Styles atlas,
   with a "N of 53 recognised" bar on the training card. A collection that only grows. ---- */
const EYE_KEY = 'telchar.eye';
let eyeNew = '';
function styleEye() {
  if (location.hash !== '#styles') return;
  const train = screen.querySelector('a.plate[href="#rc-styles"]'); if (!train || train.querySelector('.fx-eye')) return;
  const eye = new Set(ld(EYE_KEY, [])), rows = [...screen.querySelectorAll('a.plate[href^="#st-"]')];
  const got = rows.filter(a => eye.has(a.getAttribute('href').slice(4))).length;
  train.insertAdjacentHTML('beforeend', `<div class="fx-eye"><div class="bar"><i style="width:${rows.length ? got / rows.length * 100 : 0}%"></i></div><span>${got ? `${got} of ${rows.length} recognised` : `Name one right and it gets a gold stamp`}</span></div>`);
  rows.forEach(a => { const id = a.getAttribute('href').slice(4); if (eye.has(id)) { a.classList.add('fx-seen'); a.insertAdjacentHTML('beforeend', `<span class="fx-stamp${id === eyeNew ? ' new' : ''}" aria-label="Recognised">◆ Seen</span>`); } });
  eyeNew = '';
}
/* ---- Work through it: on a Troubleshooter problem, each cause gets "That fixed it" and "Still stuck".
   Still stuck folds that cause away and brings up the next one, so you face one thing at a time.
   That fixed it throws sparks and counts the problem as beaten. Nothing is ever marked as a failure. ---- */
const BEAT_KEY = 'telchar.beaten';
let trCauses = [], trId = '';
function troubleSteps() {
  const m = /^#tr-(.+)$/.exec(location.hash); if (!m) return;
  const sec = [...screen.querySelectorAll('.sec')].find(x => /Likely causes/i.test(x.textContent)); if (!sec || sec.dataset.fx) return; sec.dataset.fx = '1';
  const causes = []; for (let el = sec.nextElementSibling; el && el.classList.contains('plate') && el.querySelector('h2'); el = el.nextElementSibling) causes.push(el);
  if (!causes.length) return;
  trCauses = causes; trId = m[1];
  const beaten = ld(BEAT_KEY, []);
  causes.forEach((pl, i) => {
    pl.classList.add('fx-cause');
    pl.querySelector('.grow')?.insertAdjacentHTML('beforeend', `<div class="fx-try"><button type="button" class="chip" data-fixed="${i}">That fixed it</button>${i < causes.length - 1 ? `<button type="button" class="chip fx-stuck" data-stuck="${i}">Still stuck ›</button>` : ''}</div>`);
  });
  if (beaten.includes(m[1])) sec.insertAdjacentHTML('afterend', `<div class="fx-beat">◆ You've beaten this one before</div>`);

}
screen.addEventListener('click', ev => {
  if (!/^#tr-/.test(location.hash)) return; const causes = trCauses;
  const f = ev.target.closest('[data-fixed]'), st = ev.target.closest('[data-stuck]');
  if (st) {
    const i = +st.dataset.stuck; causes[i].classList.add('fx-folded'); tink(1);
    const nx = causes[i + 1]; nx.classList.add('fx-here'); setTimeout(() => nx.classList.remove('fx-here'), 2400);
    setTimeout(() => nx.scrollIntoView({ block: 'center', behavior: calm() ? 'auto' : 'smooth' }), 60);
  }
  if (f) {
    const pl = causes[+f.dataset.fixed], r = f.getBoundingClientRect();
    sparks(r.left + r.width / 2, r.top, 26, true); tink(5, true); buzz(30);
    pl.classList.add('fx-won'); f.closest('.fx-try').innerHTML = '<span class="fx-wonlab">◆ Beaten. Nice work at the bench.</span>';
    const b = ld(BEAT_KEY, []); if (!b.includes(trId)) { b.push(trId); sv(BEAT_KEY, b); }
  }
});
/* ---- Tree list: a locked craft shows what opens it and the very next core skill, instead of a dead end
   (goal gradient: the gap feels short when you can see it closing). ---- */
function treeLocks() {
  if (location.hash !== '#tree') return;
  const locks = [...screen.querySelectorAll('p.muted.small')].filter(p => /Master the core skills first/.test(p.textContent));
  if (!locks.length) return;
  const core = [...screen.querySelectorAll('.sec')].find(x => x.querySelector('h2')?.textContent.trim() === 'Core skills');
  const m = /(\d+)\s*\/\s*(\d+)/.exec(core?.querySelector('.eb')?.textContent || ''); if (!m) return;
  let next = null; for (let el = core.nextElementSibling; el && !el.classList.contains('sec'); el = el.nextElementSibling) { const a = el.matches('a.plate') ? el : el.querySelector?.('a.plate'); if (a) { next = a; break; } }
  const title = next?.querySelector('h3')?.textContent.trim(), left = +m[2] - +m[1];
  locks.forEach(p => {
    const d = document.createElement('div'); d.className = 'fx-lock';
    d.innerHTML = `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 11V8a5 5 0 0 1 10 0v3"/><rect x="5" y="11" width="14" height="9" rx="1"/></svg>
      <div class="grow"><div class="t">Opens with the core skills</div><div class="s">${left} core skill${left === 1 ? '' : 's'} to go${title ? ` · next: ${title.replace(/</g, '&lt;')}` : ''}</div></div>${next ? `<a class="chip" href="${next.getAttribute('href')}">Start ›</a>` : ''}`;
    p.replaceWith(d);
  });
}
/* ---- An age's techniques: how many of them your hands already know. All of them earns a line of
   identity: you could have worked in that workshop. ---- */
function eraHands() {
  if (!/^#e-/.test(location.hash)) return;
  const sec = [...screen.querySelectorAll('.sec')].find(x => /Techniques of this age/i.test(x.textContent)); if (!sec || sec.querySelector('.fx-hands')) return;
  const rows = []; for (let el = sec.nextElementSibling; el && el.matches('a.plate[href^="#t-"]'); el = el.nextElementSibling) rows.push(el);
  if (!rows.length) return;
  const m = new Set(ld('telchar.mastered', [])), got = rows.filter(a => m.has(a.getAttribute('href').slice(3))).length;
  const era = screen.querySelector(':scope > .hdr h2')?.textContent.trim() || 'this age';
  sec.insertAdjacentHTML('beforeend', `<div class="fx-hands"><div class="fx-dprog"><i style="width:${got / rows.length * 100}%"></i></div>
    <div class="lab">${got === rows.length ? `◆ You could have worked in a ${era.replace(/</g, '&lt;')} workshop` : got ? `Your hands know ${got} of ${rows.length}` : `${rows.length} techniques · start with any of them`}</div></div>`);
}
new MutationObserver(() => { enter(); hallFlourish(); codexMarks(); headerState(); achProgress(); agesLight(); searchHome(); fixSolved(); pathRoute(); discFilters(); glossaryAZ(); feelPanel(); trackSeen(); nextMove(); guideMap(); drillFx(); styleEye(); troubleSteps(); treeLocks(); eraHands(); }).observe(screen, { childList: true });
document.documentElement.classList.toggle('fx-calm', feel.motion === 'calm');
}
