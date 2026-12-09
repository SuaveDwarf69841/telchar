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
const FC = { mith:'#5FE3D6', ember:'#FF9A3D', gold:'#E8C46A', silver:'#D9E2EA', rose:'#F08BA0', muted:'#8A97A6', faint:'#5A6675', line:'#2F4357', panel:'#16202B',
  void:'#07090D', ink:'#E8EEF4', flame:'#FF6B3D', steel:'#7F8C99', wood:'#8B6A4A', metal:'#C9D6E3', blue:'#8FA8FF', green:'#B7E36B', red:'#FF6B5B' };
const fc = c => c == null ? 'none' : (FC[c] || (/^#[0-9a-f]{3,8}$/i.test(c) ? c : '#E8EEF4'));
function figSvg(f) {
  const w = f.w || 320, h = f.h || 180;
  const body = (f.items || []).map(o => {
    if (o.t != null) return `<text x="${+o.x}" y="${+o.y}" fill="${fc(o.c || 'ink')}" font-size="${+(o.z || 11)}" text-anchor="${{m:'middle',e:'end'}[o.a] || 'start'}" font-family="IBM Plex Mono,monospace">${esc(o.t)}</text>`;
    const st = o.s !== undefined ? o.s : (o.f !== undefined ? null : 'ink');
    const attrs = `fill="${fc(o.f)}" stroke="${fc(st)}" stroke-width="${+(o.w || 1.5)}" stroke-linecap="round" stroke-linejoin="round"${o.d ? ' stroke-dasharray="4 4"' : ''}${o.o != null ? ` opacity="${+o.o}"` : ''}`;
    if (o.p) return `<path d="${esc(o.p)}" ${attrs}/>`;
    if (o.c) return `<circle cx="${+o.c[0]}" cy="${+o.c[1]}" r="${+o.c[2]}" ${attrs}/>`;
    if (o.r) return `<rect x="${+o.r[0]}" y="${+o.r[1]}" width="${+o.r[2]}" height="${+o.r[3]}" ${attrs}/>`;
    if (o.l) return `<line x1="${+o.l[0]}" y1="${+o.l[1]}" x2="${+o.l[2]}" y2="${+o.l[3]}" ${attrs}/>`;
    return '';
  }).join('');
  return `<figure class="fig"><svg viewBox="0 0 ${w} ${h}" role="img" aria-label="${esc(f.cap)}">${body}</svg>${f.cap ? `<figcaption>${esc(f.cap)}</figcaption>` : ''}</figure>`;
}
function heatSvg(marks) {
  const m = [...marks].sort((a, b) => a[1] - b[1]);
  const maxT = Math.max(1200, (m.at(-1)?.[1] || 0) + 100), W = 340, row = 22, H = m.length * row + 46, bar = H - 24, X = t => 8 + (W - 16) * t / maxT;
  const step = maxT > 1400 ? 500 : 400, tv = []; for (let t = 0; t <= maxT; t += step) tv.push(t);
  const ticks = tv.map(t => `<text x="${X(t)}" y="${bar + 18}" fill="#8A97A6" font-size="10" text-anchor="${t ? (X(t) > W - 30 ? 'end' : 'middle') : 'start'}">${t}°</text>`).join('');
  const pts = m.map(([l, t, c], i) => { const x = X(t), y = 14 + i * row, col = fc(c || 'ember'), label = `${l} · ${t}°C`, tw = label.length * 6.7;
    const right = x + 7 + tw <= W - 4 || (x - 7 - tw < 4 && W - x > x);
    const tx = right ? Math.min(x + 7, W - 4 - tw) : Math.max(x - 7, tw + 4);
    return `<line x1="${x}" y1="${y}" x2="${x}" y2="${bar}" stroke="${col}" stroke-opacity=".6" stroke-dasharray="4 4"/><circle cx="${x}" cy="${y}" r="3" fill="${col}"/>
      <text x="${tx}" y="${y + 4}" fill="${col}" font-size="11" text-anchor="${right ? 'start' : 'end'}">${esc(label)}</text>`; }).join('');
  return `<figure class="fig"><svg viewBox="0 0 ${W} ${H}" font-family="IBM Plex Mono,monospace" role="img" aria-label="Heat scale">
    <defs><linearGradient id="hg"><stop offset="0" stop-color="#1A2230"/><stop offset=".42" stop-color="#3A1410"/><stop offset=".55" stop-color="#8E1F12"/><stop offset=".7" stop-color="#D9481C"/><stop offset=".85" stop-color="#FF9A3D"/><stop offset="1" stop-color="#FFE8B0"/></linearGradient></defs>
    <rect x="8" y="${bar}" width="${W - 16}" height="6" fill="url(#hg)"/>${ticks}${pts}</svg></figure>`;
}
window.TelcharFig = figSvg;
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
      ${(C.paths || []).length ? `<div class="sec"><div class="eb">Guided curriculum</div><h2>Learning paths</h2></div>` + C.paths.map(p => {
        const done = p.steps.filter(id => P.mastered.has(id)).length, next = tech(p.steps.find(id => !P.mastered.has(id)));
        return `<a class="plate" style="--accent:${p.accent}" href="#p-${p.id}"><div class="row"><div class="hex" style="--accent:${p.accent};width:44px;height:44px;font-size:13px">${esc(p.glyph)}</div>
          <div class="grow"><h3>${esc(p.name)}</h3><div class="lab" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${next ? 'Next: ' + esc(next.title) : 'Path complete'}</div></div>
          <span class="lab" style="color:${p.accent};font-size:13px">${done}/${p.steps.length}</span></div><div class="bar"><i style="width:${done / p.steps.length * 100}%"></i></div></a>`; }).join('') : ''}
      <div class="sec"><div class="eb">Choose a craft</div><h2>Disciplines</h2></div>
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
    const stepFigs = new Set(t.steps.map(s => s.f).filter(x => x != null));
    const freeFigs = (t.figs || []).filter((_, i) => !stepFigs.has(i));
    return header(t.title, d?.name || 'Technique', a, true, `<span class="togs">
        <button class="icon ${P.marked.has(t.id) ? 'on' : ''}" style="--c:var(--rose);color:${P.marked.has(t.id) ? 'var(--rose)' : 'var(--muted)'}" data-mark="${t.id}" aria-label="Mark to study">${P.marked.has(t.id) ? ICON.markOn : ICON.mark}</button>
        <button class="icon" style="color:${P.mastered.has(t.id) ? 'var(--mith)' : 'var(--muted)'}" data-master="${t.id}" aria-label="Mastered">${ICON.ok}</button></span>`) +
      `<div class="pad" style="--accent:${a}"><div>${pips(t.level)} <span class="lab" style="color:var(--ember);margin-left:8px">${LEVELS[t.level]}</span> <span class="lab" style="margin-left:10px">⏱ ${esc(t.time)}</span></div>
      <p style="margin:12px 0 0">${esc(t.summary)}</p></div>` +
      (freeFigs.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Visual guide</div></div><div class="figs">${freeFigs.map(figSvg).join('')}</div>` : '') +
      (t.heat?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Heat map</div></div><div class="figs">${heatSvg(t.heat)}</div>` : '') +
      (t.specs?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Specifications</div></div><div class="specs" style="--accent:${a}">${t.specs.map(([k, v]) => `<div class="spec"><div class="lab">${esc(k)}</div><b>${esc(v)}</b></div>`).join('')}</div>` : '') +
      (t.tools?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Tools</div></div><div class="tags">${t.tools.map(x => `<span class="tag" style="--c:var(--silver)">${esc(x)}</span>`).join('')}</div>` : '') +
      (t.materials?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Materials</div></div><div class="tags">${t.materials.map(x => `<span class="tag" style="--c:var(--gold)">${esc(x)}</span>`).join('')}</div>` : '') +
      (t.steps?.length ? `<div class="sec row" style="--accent:${a}"><div class="eb grow">Bench procedure</div><button class="lab" data-reset="${t.id}" style="background:none;border:0;cursor:pointer;min-height:32px">${done}/${t.steps.length}${done ? ' ↺' : ''}</button></div>` +
        t.steps.map((s, i) => { const on = P.steps.has(`${t.id}#${i}`);
          return `<button class="step ${on ? 'done' : ''}" style="--accent:${a}" data-step="${t.id}#${i}"><span class="n">${on ? '✓' : String(i + 1).padStart(2, '0')}</span><span class="grow"><h3>${esc(s.t)}</h3><p>${esc(s.d)}</p>${s.f != null && t.figs?.[s.f] ? figSvg(t.figs[s.f]) : ''}</span></button>`; }).join('') : '') +
      list('Common failures', t.pitfalls, '#FF9A3D', '✕') + list("Master's notes", t.tips, '#E8C46A', '✦') + list('Safety', t.safety, '#F08BA0', '!') +
      (eras.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Seen in the ages</div></div><div class="tags">${eras.map(e => `<a class="tag" style="--c:var(--gold)" href="#e-${e.id}">${esc(e.name)}</a>`).join('')}</div>` : '') +
      (rel.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Related techniques</div></div>${rel.map(techRow).join('')}` : '');
  },
  p(id) {
    const p = (C.paths || []).find(x => x.id === id); if (!p) return views.hall();
    const steps = p.steps.map(tech).filter(Boolean), ni = steps.findIndex(t => !P.mastered.has(t.id));
    return header(p.name, `Learning path · ${steps.filter(t => P.mastered.has(t.id)).length}/${steps.length} mastered`, p.accent, true) +
      `<p class="pad" style="color:rgba(232,238,244,.85)">${esc(p.blurb)}</p>` +
      steps.map((t, i) => { const done = P.mastered.has(t.id), nx = i === ni;
        return `<div class="row" style="align-items:flex-start;gap:0;padding-left:16px"><span class="step" style="all:unset;margin-top:22px;width:28px;height:28px;flex:none;display:grid;place-items:center;font:600 12px var(--mono);
          border:1px solid ${done || nx ? p.accent : 'var(--line)'};background:${done ? p.accent : 'transparent'};color:${done ? 'var(--void)' : nx ? p.accent : 'var(--muted)'}">${done ? '✓' : i + 1}</span>
          <div class="grow">${techRow(t).replace('class="plate"', 'class="plate" style="margin-left:8px"')}${nx ? `<div class="lab" style="color:${p.accent};margin:0 0 6px 24px">▲ Start here</div>` : ''}</div></div>`; }).join('');
  },
  c(id) {
    const c = CALC.find(x => x.id === id); if (!c) return views.tables();
    return header(c.title, 'Bench calculator', '#FF9A3D', true) + `<p class="pad muted small">${esc(c.blurb)}</p><div class="ctl" id="calc" data-calc="${c.id}">${c.form()}</div><div id="calcout" class="readout" style="margin-top:6px"></div><div id="calcnote"></div>`;
  },
  ages() {
    return header('Ages of the Craft', `${C.eras.length} eras · timeline`, '#E8C46A', false) +
      (C.eras.length ? C.eras.map(e => `<div class="tl"><div class="rail"></div><a class="plate" style="--accent:var(--gold)" href="#e-${e.id}">${e.fig ? `<div style="margin-bottom:10px">${figSvg({...e.fig, cap: ''})}</div>` : ''}
        <div class="lab" style="color:var(--gold)">${esc(e.period)}</div><h3 style="font-size:19px">${esc(e.name)}</h3><div class="lab">${esc(e.region)}</div>
        <p class="muted small" style="margin:6px 0 0;display:-webkit-box;-webkit-line-clamp:3;-webkit-box-orient:vertical;overflow:hidden">${esc(e.summary)}</p></a></div>`).join('')
        : '<p class="empty">The chronicle is being written in the next development cycle.</p>');
  },
  e(id) {
    const e = era(id); if (!e) return views.ages();
    const ts = [...new Set([...(e.techniques || []), ...C.techniques.filter(t => (t.eras || []).includes(id)).map(t => t.id)])].map(tech).filter(Boolean);
    const pl = (title, items, c, m) => items?.length ? `<div style="margin-top:20px"><div class="plate" style="--accent:${c}"><div class="eb" style="--accent:${c}">${title}</div><ul class="pts" style="--c:${c}">${items.map(x => `<li data-m="${m}">${esc(x)}</li>`).join('')}</ul></div></div>` : '';
    return header(e.name, e.period, '#E8C46A', true) + `<div class="pad">${e.fig ? figSvg(e.fig) : ''}<div class="lab" style="margin-top:12px">${esc(e.region)}</div><p>${esc(e.summary)}</p></div>` +
      pl('How to recognise it', e.hallmarks, '#E8C46A', '◆') +
      (e.materials?.length ? `<div class="sec" style="--accent:var(--gold)"><div class="eb">Materials</div></div><div class="tags">${e.materials.map(x => `<span class="tag" style="--c:var(--silver)">${esc(x)}</span>`).join('')}</div>` : '') +
      pl('Iconic pieces & makers', e.iconic, '#5FE3D6', '▸') +
      (ts.length ? `<div class="sec" style="--accent:var(--gold)"><div class="eb">Techniques of this age</div></div>${ts.map(techRow).join('')}` : '');
  },
  tables() {
    const groups = {}; C.tables.forEach(t => (groups[t.group] ??= []).push(t));
    return header('Bench Tables', 'Reference data', '#D9E2EA', false) +
      `<div class="sec" style="--accent:var(--ember);padding-top:8px"><div class="eb">Bench calculators</div></div>` +
      CALC.map(c => `<a class="plate" style="--accent:var(--ember)" href="#c-${c.id}"><h3>${esc(c.title)}</h3><div class="lab">${esc(c.blurb)}</div></a>`).join('') +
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

const METALS_W = [['Sterling silver', 10.36], ['Fine silver', 10.49], ['9k yellow', 11.2], ['14k yellow', 13.1], ['18k yellow', 15.5], ['18k rose', 15.1], ['18k white', 15.9], ['22k yellow', 17.8], ['Platinum 950', 21.0], ['Palladium 950', 12.0], ['Copper', 8.96], ['Brass', 8.5], ['Titanium', 4.51]];
const fld = (id, label, v) => `<label><span>${label}</span><input class="field" style="width:100%;margin:0" id="${id}" type="number" step="any" inputmode="decimal" value="${v}"></label>`;
const msel = (id, label, v) => `<label><span>${label}</span><select id="${id}">${METALS_W.map((m, i) => `<option value="${i}" ${i === v ? 'selected' : ''}>${m[0]}</option>`).join('')}</select></label>`;
const out = (l, v) => `<div class="spec" style="grid-column:1/-1"><div class="lab">${esc(l)}</div><b style="font-size:20px;color:var(--ember)">${esc(v)}</b></div>`;
const val = id => { const x = parseFloat(document.getElementById(id)?.value); return isNaN(x) ? null : x; };
const CALC = [
  { id: 'resize', title: 'Ring resizing', blurb: 'How much metal to add or remove to change a ring size.',
    form: () => fld('ca', 'Current US size', 7) + fld('cb', 'Target US size', 8.5) + fld('ct', 'Band thickness mm', 1.6),
    run() { const a = val('ca'), b = val('cb'), t = val('ct') || 0; if (a == null || b == null) return ['', ''];
      const ia = 11.63 + 0.8128 * a, ib = 11.63 + 0.8128 * b, dl = Math.PI * (ib - ia);
      return [out(dl >= 0 ? 'Add to the shank' : 'Remove from the shank', Math.abs(dl).toFixed(2) + ' mm') + out('New blank length (neutral axis)', (Math.PI * (ib + t)).toFixed(1) + ' mm'),
        'Plain bands stretch on a mandrel by up to about one size; beyond that, cut and add or remove metal and solder with hard (or karat-matched) solder. Remove heat-sensitive stones first.']; } },
  { id: 'convert', title: 'Metal weight converter', blurb: 'Same piece, different metal: convert weights, or wax to metal for casting.',
    form: () => fld('cw', 'Weight in grams (or wax grams)', 5) + msel('cm1', 'From', 0) + msel('cm2', 'To', 4),
    run() { const w = val('cw'); if (w == null) return ['', '']; const a = METALS_W[+document.getElementById('cm1').value], b = METALS_W[+document.getElementById('cm2').value];
      return [out(b[0], (w * b[1] / a[1]).toFixed(2) + ' g') + out(`From a wax model of ${w} g`, (w * b[1]).toFixed(2) + ' g + 30–50% for sprues'), 'Wax has a density of about 1.0, so metal weight ≈ wax weight × metal density.']; } },
  { id: 'alloy', title: 'Karat alloy mixer', blurb: 'How much fine gold and alloy to make a target karat.',
    form: () => fld('ck', 'Target karat', 18) + fld('cw2', 'Total weight wanted (g)', 10) + fld('cf', '…or fine gold you have (g)', ''),
    run() { const k = Math.min(24, Math.max(1, val('ck') || 0)), t = val('cw2'), f = val('cf'); if (!val('ck')) return ['', ''];
      const r = f > 0 ? out('Alloy to add', (f * (24 / k - 1)).toFixed(2) + ' g') + out(`Total ${k}k metal`, (f * 24 / k).toFixed(2) + ' g')
        : t != null ? out('Fine gold', (t * k / 24).toFixed(2) + ' g') + out('Alloy (master alloy / Ag + Cu)', (t - t * k / 24).toFixed(2) + ' g') : '';
      return [r, 'Add a few hundredths of a gram extra fine gold so small melting losses never take you below the legal fineness.']; } }
];
function runCalc() {
  const el = document.getElementById('calc'); if (!el) return;
  const [o, n] = CALC.find(c => c.id === el.dataset.calc).run();
  document.getElementById('calcout').innerHTML = o;
  document.getElementById('calcnote').innerHTML = n ? `<div style="margin-top:12px"><div class="plate" style="--accent:var(--ember)"><div class="eb" style="--accent:var(--ember)">Smith's notes</div><p class="small" style="margin:8px 0 0">${esc(n)}</p></div></div>` : '';
}
S.addEventListener('input', e => { if (e.target.closest('#calc')) runCalc(); });
S.addEventListener('change', e => { if (e.target.closest('#calc')) runCalc(); });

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
  const m = h.match(/^([dtebpc])-(.+)$/);
  const tab = m ? { d: 'codex', t: 'codex', e: 'ages', b: 'tables', p: 'hall', c: 'tables' }[m[1]] : h;
  const html = m ? views[m[1]](m[2]) : (views[h] || views.hall)();
  const top = S.scrollTop;
  S.innerHTML = html;
  S.scrollTop = keepScroll ? top : 0;
  document.querySelectorAll('.tabs a').forEach(a => a.classList.toggle('on', a.dataset.tab === tab));
  if (h === 'search') { const q = document.getElementById('q'); q.focus(); q.addEventListener('input', () => runSearch(q.value)); runSearch(q.value); }
  if (h === 'forge' && window.TelcharForgeMount) window.TelcharForgeMount(S);
  if (m && m[1] === 'c') runCalc();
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
