{
const S = document.getElementById('screen');
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const store = {
  get(k, d) { try { return JSON.parse(localStorage.getItem('telchar.' + k)) ?? d; } catch { return d; } },
  set(k, v) { try { localStorage.setItem('telchar.' + k, JSON.stringify(v)); } catch {} }
};
let C = null; // codex
const P = { mastered: new Set(store.get('mastered', [])), marked: new Set(store.get('marked', [])), steps: new Set(store.get('steps', [])) };
const save = () => { store.set('mastered', [...P.mastered]); store.set('marked', [...P.marked]); store.set('steps', [...P.steps]); };
const toggle = (set, v) => { set.has(v) ? set.delete(v) : set.add(v); save(); };
const LEVELS = ['', 'Apprentice', 'Journeyman', 'Craftsman', 'Master', 'Grandmaster'];
const ICON = {
  back: '<svg viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg>',
  search: '<svg viewBox="0 0 24 24"><circle cx="10.5" cy="10.5" r="6"/><path d="M15 15l5 5"/></svg>',
  mark: '<svg viewBox="0 0 24 24"><path d="M6 3.5h12v17l-6-4.5-6 4.5z"/></svg>',
  markOn: '<svg viewBox="0 0 24 24"><path d="M6 3.5h12v17l-6-4.5-6 4.5z" fill="currentColor"/></svg>',
  ok: '<svg viewBox="0 0 24 24"><path d="M12 2.8l2.4 1.8 3-.1.9 2.8 2.4 1.8-.9 2.9.9 2.9-2.4 1.8-.9 2.8-3-.1L12 21.2l-2.4-1.8-3 .1-.9-2.8-2.4-1.8.9-2.9-.9-2.9 2.4-1.8.9-2.8 3 .1z"/><path d="M8.5 12l2.3 2.3 4.7-4.7"/></svg>'
};
const pips = n => `<span class="pips">${[1,2,3,4,5].map(i => `<i class="${i <= n ? 'on' : ''}"></i>`).join('')}</span>`;
const acc = d => d ? d.accent : '#5FE3D6';
const disc = id => C.disciplines.find(d => d.id === id);
const tech = id => C.techniques.find(t => t.id === id);
const era = id => C.eras.find(e => e.id === id);
const techsFor = id => C.techniques.filter(t => t.discipline === id).sort((a, b) => a.level - b.level);
const yr = y => y < 0 ? `${-y} BCE` : `${y} CE`;

function header(title, eyebrow, accent, back, actions = '') {
  return `<div class="hdr" style="--accent:${accent}">${back ? `<button class="back" data-back aria-label="Back">${ICON.back}</button>` : '<span style="width:12px"></span>'}
    <div class="t"><div class="eb">${esc(eyebrow)}</div><h2>${esc(title)}</h2></div>${actions}</div>`;
}
function techRow(t) {
  const d = disc(t.discipline);
  return `<a class="plate" style="--accent:${acc(d)}" href="#t-${t.id}"><div class="row"><div class="grow">
    <div class="lab" style="color:${acc(d)}">${esc(d?.name)}</div><h3>${esc(t.title)}</h3>
    <div class="muted small" style="display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden">${esc(t.summary)}</div>
    <div style="margin-top:8px">${pips(t.level)} <span class="lab" style="margin-left:8px;color:var(--faint)">${esc(t.time)}</span></div></div>
    ${P.mastered.has(t.id) ? '<span class="badge">MASTERED</span>' : ''}</div></a>`;
}
function ring(ratio) {
  const r = 38, c = 2 * Math.PI * r;
  const ticks = Array.from({length: 24}, (_, i) => { const a = i * Math.PI / 12, r1 = 30, r2 = i % 6 ? 27 : 24;
    return `<line x1="${46 + r1 * Math.cos(a)}" y1="${46 + r1 * Math.sin(a)}" x2="${46 + r2 * Math.cos(a)}" y2="${46 + r2 * Math.sin(a)}" stroke="#2F4357" stroke-width="1.5"/>`; }).join('');
  return `<svg class="ring" viewBox="0 0 92 92"><circle cx="46" cy="46" r="${r}" fill="none" stroke="#223040" stroke-width="7"/>
    <circle cx="46" cy="46" r="${r}" fill="none" stroke="#FF9A3D" stroke-width="7" stroke-linecap="round" stroke-dasharray="${c * ratio} ${c}" transform="rotate(-90 46 46)"/>${ticks}
    <text x="46" y="52" text-anchor="middle" fill="#E8EEF4" font-family="Chakra Petch" font-size="18">${Math.round(ratio * 100)}%</text></svg>`;
}

const views = {
  hall() {
    const n = C.techniques.length || 1, m = C.techniques.filter(t => P.mastered.has(t.id)).length;
    const today = C.techniques[Math.floor(Date.now() / 864e5) % C.techniques.length];
    const marked = [...P.marked].map(tech).filter(Boolean);
    return `<div class="hero"><div class="row"><div class="grow"><div class="eb" style="--accent:var(--ember)">The Smith's Codex</div><h1>TELCHAR</h1></div>
      <a class="icon" href="#search" aria-label="Search">${ICON.search}</a></div>
      <p class="muted small" style="margin:0">Every technique of metal and stone, from the first hammered gold to modern CAD. Learn it, log it, design it.</p></div>
      <div class="plate" style="--accent:var(--ember)"><div class="row">${ring(m / n)}<div><div class="eb" style="--accent:var(--ember)">Mastery</div>
      <h3 style="font-size:19px">${m} / ${C.techniques.length} techniques</h3><div class="lab">${P.marked.size} marked · ${C.eras.length} ages · ${C.tables.length} tables</div></div></div></div>
      <div class="sec"><div class="eb">Choose a path</div><h2>Disciplines</h2></div>
      <div class="hscroll">${C.disciplines.map(d => { const l = techsFor(d.id);
        return `<a class="plate" style="--accent:${d.accent}" href="#d-${d.id}"><div class="hex" style="--accent:${d.accent}">${esc(d.glyph)}</div>
        <h3 style="margin-top:10px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(d.name)}</h3><div class="lab">${l.filter(t => P.mastered.has(t.id)).length} / ${l.length} learned</div></a>`; }).join('')}</div>
      ${today ? `<div class="sec"><div class="eb" style="--accent:var(--gold)">Daily technique</div><h2>Today at the bench</h2></div>${techRow(today)}` : ''}
      ${marked.length ? `<div class="sec"><div class="eb" style="--accent:var(--rose)">Your queue</div><h2>Marked to study</h2></div>${marked.map(techRow).join('')}` : ''}`;
  },
  codex() {
    return header('The Codex', `${C.techniques.length} techniques · ${C.disciplines.length} disciplines`, '#5FE3D6', false, `<a class="icon" href="#search" aria-label="Search">${ICON.search}</a>`) +
      C.disciplines.map(d => { const l = techsFor(d.id), m = l.filter(t => P.mastered.has(t.id)).length;
        return `<a class="plate" style="--accent:${d.accent}" href="#d-${d.id}"><div class="row"><div class="hex" style="--accent:${d.accent};width:52px;height:52px">${esc(d.glyph)}</div>
        <div class="grow"><h3 style="font-size:19px">${esc(d.name)}</h3><div class="muted small">${esc(d.tagline)}</div></div></div>
        <div class="bar"><i style="width:${l.length ? m / l.length * 100 : 0}%"></i></div><div class="lab" style="margin-top:6px;color:var(--faint)">${m} of ${l.length} mastered</div></a>`; }).join('');
  },
  d(id) {
    const d = disc(id); if (!d) return views.codex();
    const l = techsFor(id);
    return header(d.name, d.tagline, d.accent, true) + `<p class="pad" style="color:rgba(232,238,244,.85)">${esc(d.blurb)}</p>` +
      (l.length ? l.map(techRow).join('') : '<p class="empty">More techniques for this path are being forged.</p>');
  },
  t(id) {
    const t = tech(id); if (!t) return views.codex();
    const d = disc(t.discipline), a = acc(d);
    const done = t.steps.filter((_, i) => P.steps.has(`${t.id}#${i}`)).length;
    const list = (title, items, c, m) => items?.length ? `<div style="margin-top:20px"><div class="plate" style="--accent:${c}"><div class="eb" style="--accent:${c}">${title}</div>
      <ul class="pts" style="--c:${c}">${items.map(x => `<li data-m="${m}">${esc(x)}</li>`).join('')}</ul></div></div>` : '';
    const eras = (t.eras || []).map(era).filter(Boolean), rel = (t.related || []).map(tech).filter(Boolean);
    return header(t.title, d?.name || 'Technique', a, true, `<span class="togs">
        <button class="icon ${P.marked.has(t.id) ? 'on' : ''}" style="--c:var(--rose);color:${P.marked.has(t.id) ? 'var(--rose)' : 'var(--muted)'}" data-mark="${t.id}" aria-label="Mark to study">${P.marked.has(t.id) ? ICON.markOn : ICON.mark}</button>
        <button class="icon" style="color:${P.mastered.has(t.id) ? 'var(--mith)' : 'var(--muted)'}" data-master="${t.id}" aria-label="Mastered">${ICON.ok}</button></span>`) +
      `<div class="pad" style="--accent:${a}"><div>${pips(t.level)} <span class="lab" style="color:var(--ember);margin-left:8px">${LEVELS[t.level]}</span> <span class="lab" style="margin-left:10px">⏱ ${esc(t.time)}</span></div>
      <p style="margin:12px 0 0">${esc(t.summary)}</p></div>` +
      (t.specs?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Specifications</div></div><div class="specs" style="--accent:${a}">${t.specs.map(([k, v]) => `<div class="spec"><div class="lab">${esc(k)}</div><b>${esc(v)}</b></div>`).join('')}</div>` : '') +
      (t.tools?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Tools</div></div><div class="tags">${t.tools.map(x => `<span class="tag" style="--c:var(--silver)">${esc(x)}</span>`).join('')}</div>` : '') +
      (t.materials?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Materials</div></div><div class="tags">${t.materials.map(x => `<span class="tag" style="--c:var(--gold)">${esc(x)}</span>`).join('')}</div>` : '') +
      (t.steps?.length ? `<div class="sec row" style="--accent:${a}"><div class="eb grow">Bench procedure</div><button class="lab" data-reset="${t.id}" style="background:none;border:0;cursor:pointer;min-height:32px">${done}/${t.steps.length}${done ? ' ↺' : ''}</button></div>` +
        t.steps.map((s, i) => { const on = P.steps.has(`${t.id}#${i}`);
          return `<button class="step ${on ? 'done' : ''}" style="--accent:${a}" data-step="${t.id}#${i}"><span class="n">${on ? '✓' : String(i + 1).padStart(2, '0')}</span><span class="grow"><h3>${esc(s.t)}</h3><p>${esc(s.d)}</p></span></button>`; }).join('') : '') +
      list('Common failures', t.pitfalls, '#FF9A3D', '✕') + list("Master's notes", t.tips, '#E8C46A', '✦') + list('Safety', t.safety, '#F08BA0', '!') +
      (eras.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Seen in the ages</div></div><div class="tags">${eras.map(e => `<a class="tag" style="--c:var(--gold)" href="#e-${e.id}">${esc(e.name)}</a>`).join('')}</div>` : '') +
      (rel.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Related techniques</div></div>${rel.map(techRow).join('')}` : '');
  },
  ages() {
    return header('Ages of the Craft', `${C.eras.length} eras · timeline`, '#E8C46A', false) +
      (C.eras.length ? C.eras.map(e => `<div class="tl"><div class="rail"></div><a class="plate" style="--accent:var(--gold)" href="#e-${e.id}">
        <div class="lab" style="color:var(--gold)">${esc(e.period)}</div><h3 style="font-size:19px">${esc(e.name)}</h3><div class="lab">${esc(e.region)}</div>
        <p class="muted small" style="margin:6px 0 0;display:-webkit-box;-webkit-line-clamp:3;-webkit-box-orient:vertical;overflow:hidden">${esc(e.summary)}</p></a></div>`).join('')
        : '<p class="empty">The chronicle is being written in the next development cycle.</p>');
  },
  e(id) {
    const e = era(id); if (!e) return views.ages();
    const ts = [...new Set([...(e.techniques || []), ...C.techniques.filter(t => (t.eras || []).includes(id)).map(t => t.id)])].map(tech).filter(Boolean);
    const pl = (title, items, c, m) => items?.length ? `<div style="margin-top:20px"><div class="plate" style="--accent:${c}"><div class="eb" style="--accent:${c}">${title}</div><ul class="pts" style="--c:${c}">${items.map(x => `<li data-m="${m}">${esc(x)}</li>`).join('')}</ul></div></div>` : '';
    return header(e.name, e.period, '#E8C46A', true) + `<div class="pad"><div class="lab">${esc(e.region)}</div><p>${esc(e.summary)}</p></div>` +
      pl('How to recognise it', e.hallmarks, '#E8C46A', '◆') +
      (e.materials?.length ? `<div class="sec" style="--accent:var(--gold)"><div class="eb">Materials</div></div><div class="tags">${e.materials.map(x => `<span class="tag" style="--c:var(--silver)">${esc(x)}</span>`).join('')}</div>` : '') +
      pl('Iconic pieces & makers', e.iconic, '#5FE3D6', '▸') +
      (ts.length ? `<div class="sec" style="--accent:var(--gold)"><div class="eb">Techniques of this age</div></div>${ts.map(techRow).join('')}` : '');
  },
  tables() {
    const groups = {}; C.tables.forEach(t => (groups[t.group] ??= []).push(t));
    return header('Bench Tables', 'Reference data', '#D9E2EA', false) +
      (C.tables.length ? Object.entries(groups).map(([g, ts]) => `<div class="sec" style="--accent:var(--silver);padding-top:16px"><div class="eb">${esc(g)}</div></div>` +
        ts.map(t => `<a class="plate" style="--accent:var(--silver)" href="#b-${t.id}"><h3>${esc(t.title)}</h3><div class="lab" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${t.rows.length} rows · ${esc(t.columns.join(' · '))}</div></a>`).join('')).join('')
        : '<p class="empty">Tables are being inscribed in a later development cycle.</p>');
  },
  b(id) {
    const t = C.tables.find(x => x.id === id); if (!t) return views.tables();
    return header(t.title, t.group, '#D9E2EA', true) + (t.note ? `<p class="pad muted small">${esc(t.note)}</p>` : '') +
      `<div class="tbl"><table><thead><tr>${t.columns.map(c => `<th>${esc(c)}</th>`).join('')}</tr></thead><tbody>${t.rows.map(r => `<tr>${r.map(c => `<td>${esc(c)}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`;
  },
  search() {
    return header('Search the Codex', 'Techniques · ages · tables', '#5FE3D6', true) +
      `<input class="field" id="q" type="search" placeholder="e.g. bezel, granulation, 18k solder" autocomplete="off" value="${esc(lastQ)}"><div id="results"></div>`;
  },
  forge() {
    return (window.TelcharForge ? window.TelcharForge(C) : header('The Forge', 'Jewellery CAD', '#FF9A3D', false) + '<p class="empty">The parametric ring and pendant designer arrives in a later development cycle.</p>');
  }
};

let lastQ = '';
function runSearch(q) {
  lastQ = q;
  const terms = q.toLowerCase().split(/\s+/).filter(Boolean), out = document.getElementById('results');
  if (!out) return;
  if (!terms.length) { out.innerHTML = ''; return; }
  const hit = (...f) => { const h = f.join(' ').toLowerCase(); return terms.every(x => h.includes(x)); };
  const ts = C.techniques.filter(t => hit(t.title, t.summary, (t.tools || []).join(), (t.materials || []).join(), t.steps.map(s => s.t + ' ' + s.d).join(' '), (t.specs || []).flat().join(' ')))
    .sort((a, b) => hit(b.title) - hit(a.title));
  const es = C.eras.filter(e => hit(e.name, e.summary, e.region, (e.hallmarks || []).join(), (e.iconic || []).join()));
  const bs = C.tables.filter(t => hit(t.title, t.note, t.rows.flat().join(' ')));
  out.innerHTML = (!ts.length && !es.length && !bs.length ? `<p class="empty">Nothing in the codex matches “${esc(q)}”.</p>` : '') +
    (ts.length ? `<div class="sec"><div class="eb">Techniques · ${ts.length}</div></div>${ts.map(techRow).join('')}` : '') +
    (es.length ? `<div class="sec" style="--accent:var(--gold)"><div class="eb">Ages · ${es.length}</div></div>${es.map(e => `<a class="plate" style="--accent:var(--gold)" href="#e-${e.id}"><div class="lab" style="color:var(--gold)">${esc(e.period)}</div><h3>${esc(e.name)}</h3></a>`).join('')}` : '') +
    (bs.length ? `<div class="sec" style="--accent:var(--silver)"><div class="eb">Tables · ${bs.length}</div></div>${bs.map(t => `<a class="plate" style="--accent:var(--silver)" href="#b-${t.id}"><h3>${esc(t.title)}</h3><div class="lab">${esc(t.group)}</div></a>`).join('')}` : '');
}

const hist = [];
function route(keepScroll) {
  const h = location.hash.slice(1) || 'hall';
  const m = h.match(/^([dteb])-(.+)$/);
  const tab = m ? { d: 'codex', t: 'codex', e: 'ages', b: 'tables' }[m[1]] : h;
  const html = m ? views[m[1]](m[2]) : (views[h] || views.hall)();
  const top = S.scrollTop;
  S.innerHTML = html;
  S.scrollTop = keepScroll ? top : 0;
  document.querySelectorAll('.tabs a').forEach(a => a.classList.toggle('on', a.dataset.tab === tab));
  if (h === 'search') { const q = document.getElementById('q'); q.focus(); q.addEventListener('input', () => runSearch(q.value)); runSearch(q.value); }
  if (h === 'forge' && window.TelcharForgeMount) window.TelcharForgeMount(S);
}
window.addEventListener('hashchange', () => { hist.push(location.hash); route(false); });
S.addEventListener('click', ev => {
  const b = ev.target.closest('[data-back],[data-mark],[data-master],[data-step],[data-reset]');
  if (!b) return;
  if (b.dataset.back !== undefined) { history.length > 1 ? history.back() : (location.hash = 'hall'); return; }
  if (b.dataset.mark) toggle(P.marked, b.dataset.mark);
  if (b.dataset.master) toggle(P.mastered, b.dataset.master);
  if (b.dataset.step) toggle(P.steps, b.dataset.step);
  if (b.dataset.reset) { [...P.steps].filter(s => s.startsWith(b.dataset.reset + '#')).forEach(s => P.steps.delete(s)); save(); }
  route(true);
});

fetch('codex.json').then(r => r.json()).then(data => {
  C = data;
  C.eras.sort((a, b) => a.start - b.start);
  const bi = document.getElementById('buildinfo');
  if (bi && C.build) bi.innerHTML = `<b>${esc(C.build.cycle)}</b><br>${esc(C.build.note)}<br>${C.techniques.length} techniques · ${C.eras.length} ages · ${C.tables.length} tables`;
  route(false);
}).catch(() => { S.innerHTML = '<p class="empty">The codex could not be loaded. Reload the page to try again.</p>'; });
}
