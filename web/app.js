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
const MITH = () => getComputedStyle(document.documentElement).getPropertyValue('--mith').trim() || '#5FE3D6';
const FC = { get mith() { return MITH(); }, ember:'#FF9A3D', gold:'#E8C46A', silver:'#D9E2EA', rose:'#F08BA0', muted:'#8A97A6', faint:'#5A6675', line:'#2F4357', panel:'#16202B',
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
const acc = d => d ? d.accent : MITH();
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
      <p class="muted small" style="margin:0">Every technique of metal and stone, from the first hammered gold to today. Learn it at the bench.</p></div>
      <div class="plate" style="--accent:var(--ember)"><div class="row">${ring(m / n)}<div><div class="eb" style="--accent:var(--ember)">Mastery</div>
      <h3 style="font-size:19px">${m} / ${C.techniques.length} techniques</h3><div class="lab">${P.marked.size} marked · ${C.eras.length} ages</div></div></div></div>
      ${(C.fixes || []).length ? `<a class="plate" style="--accent:var(--rose)" href="#fix"><div class="row"><div class="hex" style="--accent:var(--rose);width:44px;height:44px;font-size:18px">?!</div>
      <div class="grow"><h3>Something went wrong?</h3><div class="lab">Fix it: ${C.fixes.length} common problems, what causes them and how to fix them</div></div></div></a>` : ''}
      ${(C.paths || []).length ? `<div class="sec"><div class="eb">Guided curriculum</div><h2>Learning paths</h2></div>` + C.paths.map(p => {
        const done = p.steps.filter(id => P.mastered.has(id)).length, next = tech(p.steps.find(id => !P.mastered.has(id)));
        const full = done === p.steps.length;
        return `<a class="plate ${full ? 'foiled' : ''}" style="--accent:${full ? '#E8C46A' : p.accent}" href="#p-${p.id}"><div class="row"><div class="hex ${full ? 'shine' : ''}" style="--accent:${full ? '#E8C46A' : p.accent};width:44px;height:44px;font-size:13px">${esc(p.glyph)}</div>
          <div class="grow"><h3>${esc(p.name)}</h3><div class="lab" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${next ? 'Next: ' + esc(next.title) : 'Path complete'}</div></div>
          <span class="lab" style="color:${p.accent};font-size:13px">${done}/${p.steps.length}</span></div><div class="bar"><i style="width:${done / p.steps.length * 100}%"></i></div></a>`; }).join('') : ''}
      <div class="sec"><div class="eb">Choose a craft</div><h2>Disciplines</h2></div>
      <div class="hscroll">${C.disciplines.map(d => { const l = techsFor(d.id);
        return `<a class="plate" style="--accent:${d.accent}" href="#d-${d.id}"><div class="hex" style="--accent:${d.accent}">${esc(d.glyph)}</div>
        <h3 style="margin-top:10px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(d.name)}</h3><div class="lab">${l.filter(t => P.mastered.has(t.id)).length} / ${l.length} learned</div></a>`; }).join('')}</div>
      ${today ? `<div class="sec"><div class="eb" style="--accent:var(--gold)">Daily technique</div><h2>Today at the bench</h2></div>${techRow(today)}` : ''}
      ${marked.length ? `<div class="sec"><div class="eb" style="--accent:var(--rose)">Your queue</div><h2>Marked to study</h2></div>${marked.map(techRow).join('')}` : ''}`;
  },
  fix() {
    const groups = [...new Set(C.fixes.map(f => f.group))];
    return header('Fix it', 'What went wrong, why, and what to do', '#FF7A9A', true) +
      `<p class="muted small" style="padding:0 20px">Find what you can see on the bench. Tap it for the cause and the fix, then open the guide.</p>` +
      `<div style="padding:0 20px 4px">${groups.map((g, i) => `<button class="chip" data-jump="fg-${i}" style="background:none;cursor:pointer">${esc(g)} · ${C.fixes.filter(f => f.group === g).length}</button>`).join('')}</div>` +
      groups.map((g, i) => `<div class="sec" id="fg-${i}"><div class="eb" style="--accent:var(--rose)">${esc(g)}</div></div>` +
        C.fixes.filter(f => f.group === g).map(f => fixCard(f)).join('')).join('');
  },
  codex() {
    return header('The Codex', `${C.techniques.length} techniques · ${C.disciplines.length} disciplines`, MITH(), false, `<a class="icon" href="#search" aria-label="Search">${ICON.search}</a>`) +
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
    const stepFigs = new Set([...t.steps.map(s => s.f).filter(x => x != null), ...(t.pf || [])]);
    const freeFigs = (t.figs || []).filter((_, i) => !stepFigs.has(i));
    return header(t.title, d?.name || 'Technique', a, true, `<span class="togs">
        <button class="icon ${P.marked.has(t.id) ? 'on' : ''}" style="--c:var(--rose);color:${P.marked.has(t.id) ? 'var(--rose)' : 'var(--muted)'}" data-mark="${t.id}" aria-label="Mark to study">${P.marked.has(t.id) ? ICON.markOn : ICON.mark}</button>
        <button class="icon" style="color:${P.mastered.has(t.id) ? 'var(--mith)' : 'var(--muted)'}" data-master="${t.id}" aria-label="Mastered">${ICON.ok}</button></span>`) +
      `<div class="pad" style="--accent:${a}"><div>${pips(t.level)} <span class="lab" style="color:var(--ember);margin-left:8px">${LEVELS[t.level]}</span> <span class="lab" style="margin-left:10px">⏱ ${esc(t.time)}</span></div>
      <p style="margin:12px 0 0">${esc(t.summary)}</p></div>` +
      (t.why ? list('Why it works', [t.why], MITH(), '◆') : '') +
      (CHALLENGE && CHALLENGE.id === t.id && CHALLENGE.until > Date.now() ? `<div class="syswin daily"><div class="sys-h"><span>20-minute challenge</span></div><div>${esc(CHALLENGE.text)}</div>${timerBtns()}</div>` : '') +
      `<div class="firststep"><b>Just do this:</b> ${esc(firstStep(t))}${CHALLENGE && CHALLENGE.id === t.id && CHALLENGE.until > Date.now() ? '' : timerBtns()}</div>` +
      (t.photos?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">At the bench: real photos</div></div><div class="benchph" style="--accent:${a}">${t.photos.map(p => `<figure><a href="${esc(p.src)}" target="_blank" rel="noopener"><img src="${esc(p.src)}" alt="${esc(p.cap)}" loading="lazy"></a><figcaption>${esc(p.cap)}<span>Photo: ${esc(p.credit)} · ${esc(p.lic)} · <a href="${esc(p.url)}" target="_blank" rel="noopener">source</a></span></figcaption></figure>`).join('')}</div><p class="lab" style="margin:6px 20px 0">Real photographs under free licences, from Wikimedia Commons and museum open-access collections.</p>` : '') +
      (freeFigs.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Visual guide</div></div><div class="figs">${freeFigs.map(figSvg).join('')}</div>` : '') +
      (t.heat?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Heat map</div></div><div class="figs">${heatSvg(t.heat)}</div>` : '') +
      (t.specs?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Specifications</div></div><div class="specs" style="--accent:${a}">${t.specs.map(([k, v]) => `<div class="spec"><div class="lab">${esc(k)}</div><b>${esc(v)}</b></div>`).join('')}</div>` : '') +
      ((t.prereqs || []).map(tech).filter(Boolean).length ? `<div class="sec" style="--accent:${a}"><div class="eb">Learn these first</div></div>${t.prereqs.map(tech).filter(Boolean).map(techRow).join('')}` : '') + (C.tree ? (() => { const left = goalRoute([t.id]).filter(id => !P.mastered.has(id)).length;
        return `<button class="goalbtn" data-gototree="${t.id}">★ ${left ? `Set as goal: ${left} skill${left > 1 ? 's' : ''} to get here` : 'Mastered, along with everything it builds on'}</button>`; })() : '') +
      (t.tools?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Tools</div></div><div class="tags">${t.tools.map(x => `<span class="tag" style="--c:var(--silver)">${esc(x)}</span>`).join('')}</div>` : '') +
      (t.materials?.length ? `<div class="sec" style="--accent:${a}"><div class="eb">Materials</div></div><div class="tags">${t.materials.map(x => `<span class="tag" style="--c:var(--gold)">${esc(x)}</span>`).join('')}</div>` : '') +
      (t.steps?.length ? `<div class="sec row" style="--accent:${a}"><div class="eb grow">Bench procedure</div><button class="lab" data-reset="${t.id}" style="background:none;border:0;cursor:pointer;min-height:32px">${done}/${t.steps.length}${done ? ' ↺' : ''}</button></div>` +
        t.steps.map((s, i) => { const on = P.steps.has(`${t.id}#${i}`);
          return `<button class="step ${on ? 'done' : ''}" style="--accent:${a}" data-step="${t.id}#${i}"><span class="n">${on ? '✓' : String(i + 1).padStart(2, '0')}</span><span class="grow"><h3>${esc(s.t)}</h3><p>${esc(s.d)}</p>${s.f != null && t.figs?.[s.f] ? figSvg(t.figs[s.f]) : ''}</span></button>`; }).join('') : '') +
      list('Practice exercises', t.practice, MITH(), '▸') + list('Check your work', t.checks, '#D9E2EA', '✓') +
      list('Common failures', t.pitfalls, '#FF9A3D', '✕') + ((t.pf || []).filter(i => t.figs?.[i]).length ? `<div class="figs">${t.pf.filter(i => t.figs?.[i]).map(i => figSvg(t.figs[i])).join('')}</div>` : '') + list("Master's notes", t.tips, '#E8C46A', '✦') + list('Variations', t.variations, '#D9E2EA', '≈') + list('Safety', t.safety, '#F08BA0', '!') + fixesFor(t) + watchBox(t, a) +
      `<div class="sec" style="--accent:${a}"><div class="eb">My photos</div></div><div id="myphotos" data-pid="${t.id}" class="myphotos"></div>` +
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
      pl('Iconic pieces & makers', e.iconic, MITH(), '▸') +
      (ts.length ? `<div class="sec" style="--accent:var(--gold)"><div class="eb">Techniques of this age</div></div>${ts.map(techRow).join('')}` : '');
  },
  search() {
    return header('Search the Codex', 'Techniques and ages', MITH(), true) +
      `<input class="field" id="q" type="search" placeholder="e.g. bezel, granulation, 18k solder" autocomplete="off" value="${esc(lastQ)}"><div id="results"></div>`;
  }
};


let lastQ = '';
function fixCard(f, open) {
  return `<details class="fixit"${open ? ' open' : ''}><summary>${esc(f.sym)}</summary>
    <p><b>Why:</b> ${esc(f.why)}</p><p><b>Fix:</b> ${esc(f.fix)}</p>
    <div>${f.ids.map(tech).filter(Boolean).map(t => `<a class="chip" href="#t-${t.id}">${esc(t.title)}</a>`).join('')}</div></details>`;
}
function runSearch(q) {
  lastQ = q;
  const terms = q.toLowerCase().split(/\s+/).filter(Boolean), out = document.getElementById('results');
  if (!out) return;
  if (!terms.length) { out.innerHTML = ''; return; }
  const hit = (...f) => { const h = f.join(' ').toLowerCase(); return terms.every(x => h.includes(x)); };
  const ts = C.techniques.filter(t => hit(t.title, t.summary, (t.tools || []).join(), (t.materials || []).join(), t.steps.map(s => s.t + ' ' + s.d).join(' '), (t.specs || []).flat().join(' ')))
    .sort((a, b) => hit(b.title) - hit(a.title));
  const es = C.eras.filter(e => hit(e.name, e.summary, e.region, (e.hallmarks || []).join(), (e.iconic || []).join()));
  const fs = (C.fixes || []).filter(f => hit(f.group, f.sym, f.why, f.fix));
  out.innerHTML = (fs.length ? `<div class="sec" style="--accent:var(--rose)"><div class="eb" style="--accent:var(--rose)">Fix it · ${fs.length}</div></div>${fs.map(f => fixCard(f, fs.length === 1)).join('')}` : '') +
    (!ts.length && !es.length && !fs.length ? `<p class="empty">Nothing in the codex matches “${esc(q)}”.</p>` : '') +
    (ts.length ? `<div class="sec"><div class="eb">Techniques · ${ts.length}</div></div>${ts.map(techRow).join('')}` : '') +
    (es.length ? `<div class="sec" style="--accent:var(--gold)"><div class="eb">Ages · ${es.length}</div></div>${es.map(e => `<a class="plate" style="--accent:var(--gold)" href="#e-${e.id}"><div class="lab" style="color:var(--gold)">${esc(e.period)}</div><h3>${esc(e.name)}</h3></a>`).join('')}` : '');
}

// ---- Skill tree: a hexagon grid from the core skills out to each discipline's masterwork ----
const TREE = { vb: null, sel: null, view: store.get('treeView', 'map'), goal: store.get('goal', null), project: store.get('goalProject', null) };
if (typeof TREE.goal === 'string') TREE.goal = [TREE.goal];
/** Every skill the goal builds on, prerequisites first, ending with the goal itself. */
function goalRoute(goal) {
  const out = [], seen = new Set();
  const visit = id => { if (seen.has(id)) return; seen.add(id); const n = nodeOf(id); (n ? n.req : []).forEach(visit); out.push(id); };
  (goal || []).filter(nodeOf).forEach(visit);
  return out;
}
const setGoal = (ids, project = null) => { TREE.goal = ids && ids.length ? ids : null; TREE.project = TREE.goal ? project : null; store.set('goal', TREE.goal); store.set('goalProject', TREE.project); };
const isGoal = id => !!TREE.goal && TREE.goal.includes(id);
const SQ3 = Math.sqrt(3);
const SHORT = { silver: 'SILVER', gold: 'GOLD', setting: 'SETTING', filigree: 'FILIGREE', enamel: 'ENAMEL', surface: 'SURFACE', casting: 'CASTING', finishing: 'FINISHING', lapidary: 'LAPIDARY' };
const hxy = n => [SQ3 * (n.q + n.r / 2), 1.5 * n.r];
const nodeOf = id => C.tree.nodes.find(n => n.id === id);
function skillState(id) {
  if (P.mastered.has(id)) return 'done';
  const n = nodeOf(id);
  return !n || n.req.every(r => P.mastered.has(r)) ? 'ready' : 'locked';
}
function rankInfo() {
  const T = C.tree, all = T.nodes.length, got = T.nodes.filter(n => P.mastered.has(n.id)).length;
  const core = T.core.filter(id => P.mastered.has(id)).length;
  const perDisc = C.disciplines.map(d => T.nodes.filter(n => !T.core.includes(n.id) && tech(n.id)?.discipline === d.id && P.mastered.has(n.id)).length);
  const caps = T.capstones.filter(id => P.mastered.has(id)).length;
  // Each rule gives progress from 0 to 1.
  const prog = rule => rule.split('+').map(part => {
    const [k, v] = part.split(':');
    if (k === 'start') return 1;
    if (k === 'core') return core / T.core.length;
    if (k === 'each') return perDisc.reduce((s, c) => s + Math.min(c, +v), 0) / (+v * perDisc.length);
    if (k === 'share') return Math.min(1, got / Math.ceil(all * +v));
    if (k === 'capstones') return caps / T.capstones.length;
    return 0;
  }).reduce((a, b) => Math.min(a, b), 1);
  let i = 0;
  while (i + 1 < T.ranks.length && prog(T.ranks[i + 1].rule) >= 1) i++;
  const next = T.ranks[i + 1];
  return { rank: T.ranks[i], level: i, next, nextProg: next ? prog(next.rule) : 1, got, all, core, caps };
}
function treeColor(id) {
  if (C.tree.core.includes(id)) return MITH();
  return acc(disc(tech(id)?.discipline));
}
function wrap(title, max = 11) {
  const words = title.split(':')[0].replace(/\(.*?\)/g, '').split(/\s+/).filter(Boolean), lines = [''];
  for (const w of words) { const l = lines.at(-1); if (l && (l + ' ' + w).length > max) { if (lines.length === 3) break; lines.push(w); } else lines[lines.length - 1] = l ? l + ' ' + w : w; }
  return lines;
}
function treeSvg() {
  const T = C.tree, pos = Object.fromEntries(T.nodes.map(n => [n.id, hxy(n)]));
  const S1 = 0.9, f3 = v => v.toFixed(3);
  const hex = (x, y, s) => [0, 1, 2, 3, 4, 5].map(k => { const a = Math.PI / 180 * (60 * k - 90); return `${f3(x + s * Math.cos(a))},${f3(y + s * Math.sin(a))}`; }).join(' ');
  const col = id => treeColor(id);
  const maxR = Math.max(...T.modules.map(m => m.reach)) + 1;
  // Soft coloured wedge behind each discipline, and faint rings marking distance from the core.
  const wedge = m => { const d = disc(m.discipline), r0 = 4.3, r1 = maxR, a0 = m.a0 * Math.PI / 180, a1 = (m.a0 + m.span) * Math.PI / 180, big = m.span > 180 ? 1 : 0;
    const P = (r, a) => `${f3(r * Math.cos(a))} ${f3(r * Math.sin(a))}`;
    return `<path d="M ${P(r0, a0)} L ${P(r1, a0)} A ${r1} ${r1} 0 ${big} 1 ${P(r1, a1)} L ${P(r0, a1)} A ${r0} ${r0} 0 ${big} 0 ${P(r0, a0)} Z" fill="url(#wg-${m.discipline})"/>
      <line x1="${P(r0, a0).split(' ')[0]}" y1="${P(r0, a0).split(' ')[1]}" x2="${P(r1, a0).split(' ')[0]}" y2="${P(r1, a0).split(' ')[1]}" stroke="${d.accent}" stroke-opacity="0.12" stroke-width="0.03"/>`; };
  const grads = T.modules.map(m => { const d = disc(m.discipline);
    return `<radialGradient id="wg-${m.discipline}" cx="0" cy="0" r="${maxR}" gradientUnits="userSpaceOnUse"><stop offset="0.3" stop-color="${d.accent}" stop-opacity="0"/><stop offset="1" stop-color="${d.accent}" stop-opacity="0.13"/></radialGradient>`; }).join('');
  const rings = [4.3, 7.5, 10.7, 13.9, 17.1].filter(r => r < maxR).map((r, i) => `<circle r="${r}" fill="none" stroke="${MITH()}" stroke-opacity="${i ? 0.07 : 0.3}" stroke-width="${i ? 0.03 : 0.05}" stroke-dasharray="${i ? '0.08 0.22' : '0.3 0.12'}"/>`).join('');
  // Curved links: one into each skill from its main prerequisite; the selected skill shows all of its own.
  const curve = (a, b) => { const [x1, y1] = pos[a], [x2, y2] = pos[b], mx = (x1 + x2) / 2, my = (y1 + y2) / 2, k = 0.18;
    return `M${f3(x1)} ${f3(y1)} Q${f3(mx - (y2 - y1) * k)} ${f3(my + (x2 - x1) * k)} ${f3(x2)} ${f3(y2)}`; };
  const link = (r, id, hi) => { const on = P.mastered.has(r);
    if (hi) return `<path d="${curve(r, id)}" fill="none" stroke="#FFFFFF" stroke-opacity="0.85" stroke-width="0.07" stroke-linecap="round"${on ? '' : ' stroke-dasharray="0.14 0.1"'}/>`;
    return on ? `<path d="${curve(r, id)}" fill="none" stroke="${col(id)}" stroke-opacity="0.9" stroke-width="0.06" stroke-linecap="round" filter="url(#glow)"/>`
      : `<path d="${curve(r, id)}" fill="none" stroke="${col(id)}" stroke-opacity="0.16" stroke-width="0.045"/>`; };
  const selN = TREE.sel && nodeOf(TREE.sel);
  const near = (a, b, lim) => Math.hypot(pos[a][0] - pos[b][0], pos[a][1] - pos[b][1]) < lim;
  const routeIds = goalRoute(TREE.goal), onRoute = new Set(routeIds);
  const todo = routeIds.filter(id => !P.mastered.has(id)), stepNo = Object.fromEntries(todo.map((id, i) => [id, i + 1]));
  const goldLink = (r, id) => `<path d="${curve(r, id)}" fill="none" stroke="#E8C46A" stroke-opacity="${P.mastered.has(r) ? 0.95 : 0.75}" stroke-width="0.07" stroke-linecap="round" filter="url(#glow)"${P.mastered.has(r) ? '' : ' stroke-dasharray="0.16 0.1"'}/>`;
  const routeEdges = routeIds.flatMap(id => nodeOf(id).req.filter(r => onRoute.has(r)).map(r => goldLink(r, id))).join('');
  const edges = `<g${TREE.goal ? ' opacity="0.35"' : ''}>` + T.nodes.filter(n => n.up && (T.core.includes(n.up) ? near(n.up, n.id, 2.2) : near(n.up, n.id, 4.5))).map(n => link(n.up, n.id, false)).join('') + '</g>'
    + routeEdges + (selN && !TREE.goal ? selN.req.map(r => link(r, selN.id, true)).join('') : '');
  const labels = T.modules.map(m => { const d = disc(m.discipline);
    return `<g class="mlab"><polygon points="${hex(m.x, m.y - 0.75, 0.42)}" fill="${d.accent}22" stroke="${d.accent}" stroke-width="0.04"/>
      <text x="${m.x}" y="${f3(m.y - 0.66)}" text-anchor="middle" fill="${d.accent}" font-family="Chakra Petch" font-weight="600" font-size="0.3">${esc(d.glyph)}</text>
      <text x="${m.x}" y="${f3(m.y + 0.12)}" text-anchor="middle" fill="${d.accent}" font-family="Chakra Petch" font-weight="600" font-size="0.5" letter-spacing="0.08">${esc(SHORT[d.id] || d.name)}</text></g>`; }).join('');
  const cells = T.nodes.map(n => { const [x, y] = pos[n.id], t = tech(n.id), st = skillState(n.id), c = col(n.id), cap = T.capstones.includes(n.id), sel = TREE.sel === n.id;
    const lines = wrap(t.title), fs = 0.19, txt = st === 'done' ? '#07090D' : st === 'ready' ? '#FFFFFF' : '#6F7B8A';
    const body = st === 'done'
      ? `<polygon points="${hex(x, y, S1)}" fill="url(#mg-${n.id})" stroke="${c}" stroke-width="0.04" filter="url(#glow)"/><polygon points="${hex(x, y, S1 - 0.09)}" fill="none" stroke="#FFFFFF" stroke-opacity="0.45" stroke-width="0.025"/>`
      : st === 'ready'
      ? `<polygon class="halo" points="${hex(x, y, S1 + 0.05)}" fill="none" stroke="${c}" stroke-width="0.12" filter="url(#glow)"/><polygon points="${hex(x, y, S1)}" fill="url(#rg)" stroke="${c}" stroke-width="0.05"/>`
      : `<polygon points="${hex(x, y, S1)}" fill="url(#lg)" stroke="${c}" stroke-opacity="0.28" stroke-width="0.035"/>`;
    const grad = st === 'done' ? `<linearGradient id="mg-${n.id}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFFFFF" stop-opacity="1"/><stop offset="0.18" stop-color="${c}"/><stop offset="1" stop-color="${c}" stop-opacity="0.75"/></linearGradient>` : '';
    const capMark = cap ? `<polygon points="${hex(x, y, S1 + 0.16)}" fill="none" stroke="#E8C46A" stroke-width="0.05" stroke-opacity="${st === 'locked' ? 0.5 : 1}"/>
      <path d="M${f3(x)} ${f3(y - S1 - 0.38)} l0.09 0.2 0.21 0.02 -0.16 0.14 0.05 0.21 -0.19 -0.11 -0.19 0.11 0.05 -0.21 -0.16 -0.14 0.21 -0.02z" fill="#E8C46A"/>` : '';
    const ring = sel ? `<polygon points="${hex(x, y, S1 + 0.12)}" fill="none" stroke="#FFFFFF" stroke-width="0.07"/>` : '';
    const dot = `<circle class="dot" cx="${x}" cy="${y}" r="0.14" fill="${st === 'done' ? '#07090D' : c}" opacity="${st === 'locked' ? 0.35 : 0.9}"/>`;
    const text = `<g class="tt">${lines.map((l, i) => `<text x="${x}" y="${f3(y + (i - (lines.length - 1) / 2) * fs * 1.22 + fs * 0.35)}" text-anchor="middle" font-size="${fs}" font-weight="${st === 'locked' ? 400 : 500}" fill="${txt}" font-family="IBM Plex Sans">${esc(l)}</text>`).join('')}</g>`;
    const off = TREE.goal && !onRoute.has(n.id);
    const goalHere = isGoal(n.id), no = stepNo[n.id];
    const routeMark = onRoute.has(n.id) && !goalHere && no ? `<polygon points="${hex(x, y, S1 + 0.1)}" fill="none" stroke="#E8C46A" stroke-width="0.06" stroke-dasharray="0.18 0.1"/>` : '';
    const goalMark = goalHere ? `<polygon points="${hex(x, y, S1 + 0.2)}" fill="none" stroke="#E8C46A" stroke-width="0.09" filter="url(#glow)"/>` : '';
    const badge = no ? `<g class="nb"><circle cx="${f3(x + 0.62)}" cy="${f3(y - 0.56)}" r="0.22" fill="#E8C46A"/><text x="${f3(x + 0.62)}" y="${f3(y - 0.49)}" text-anchor="middle" font-size="0.2" font-weight="700" fill="#07090D" font-family="IBM Plex Mono">${goalHere ? '★' : no}</text></g>` : '';
    return `<g data-node="${n.id}" class="tn ${st}"${off ? ' opacity="0.3"' : ''}>${grad}${capMark}${goalMark}${body}${routeMark}${ring}${dot}${text}${badge}</g>`; }).join('');
  const ext = Math.max(...T.nodes.map(n => Math.hypot(...hxy(n)))) + 4;
  TREE.full = { x: -ext, y: -ext, w: 2 * ext, h: 2 * ext };
  if (!TREE.vb) TREE.vb = { x: -6.5, y: -6.5, w: 13, h: 13 };
  const v = TREE.vb;
  const stars = Array.from({ length: 140 }, (_, i) => { const a = i * 2.399963, r = ext * Math.sqrt((i * 0.618034) % 1);
    return `<circle cx="${f3(r * Math.cos(a))}" cy="${f3(r * Math.sin(a))}" r="${f3(0.02 + (i % 5) * 0.008)}" fill="#D9E2EA" opacity="${f3(0.15 + (i % 7) * 0.05)}"/>`; }).join('');
  return `<svg id="treesvg" class="${v.w > 20 ? 'far' : ''}" viewBox="${v.x} ${v.y} ${v.w} ${v.h}" preserveAspectRatio="xMidYMid meet">
    <defs>
      <filter id="glow" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="0.12" result="b"/><feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge></filter>
      <linearGradient id="rg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2A3A4A"/><stop offset="1" stop-color="#121B24"/></linearGradient>
      <linearGradient id="lg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#141D27"/><stop offset="1" stop-color="#0A0F15"/></linearGradient>
      <radialGradient id="coreglow"><stop offset="0" stop-color="${MITH()}" stop-opacity="0.22"/><stop offset="1" stop-color="${MITH()}" stop-opacity="0"/></radialGradient>
      ${grads}
    </defs>
    ${stars}${T.modules.map(wedge).join('')}<circle r="4.6" fill="url(#coreglow)"/>${rings}${edges}${cells}${labels}</svg>`;
}
function treeCard(id) {
  const t = tech(id); if (!t) return '';
  const st = skillState(id), n = nodeOf(id), col = treeColor(id), d = disc(t.discipline);
  const missing = n.req.filter(r => !P.mastered.has(r)).map(tech).filter(Boolean);
  const word = { done: 'Mastered', ready: 'Ready to learn', locked: 'Locked' }[st];
  return `<div class="plate" style="--accent:${col}"><div class="lab" style="color:${col}">${C.tree.core.includes(id) ? 'Core skill' : esc(d?.name)}${C.tree.capstones.includes(id) ? ' · Masterwork' : ''} · ${word}</div>
    <h3>${esc(t.title)}</h3><div class="muted small">${esc(t.summary)}</div>
    ${missing.length ? `<div class="lab" style="margin-top:10px">Master first:</div>${missing.map(m => `<a class="chip" href="#" data-treesel="${m.id}">${esc(m.title)}</a>`).join(' ')}` : ''}
    <div class="row" style="margin-top:12px;gap:8px"><a class="btn" href="#t-${t.id}">Open the guide</a>
    <button class="btn ghost" data-master="${t.id}">${st === 'done' ? 'Unmark mastered' : 'Mark mastered'}</button>
    <button class="btn ghost" style="--accent:var(--gold)" data-goal="${isGoal(t.id) && TREE.goal.length === 1 ? '' : t.id}">${isGoal(t.id) && TREE.goal.length === 1 ? 'Clear goal' : 'Set as goal'}</button></div></div>`;
}
function goalBanner() {
  const projects = C.tree.projects || [];
  if (!TREE.goal) return `<div class="syswin quest"><div class="sys-h"><span>Quest board</span></div>
    <div class="muted small">Choose a quest. The grid lights up every skill it needs, in order. You can also tap any skill and take it on as a quest.</div>
    <div class="projrow">${projects.map((p, i) => `<a class="chip" href="#" data-project="${i}">${esc(p.name)}</a>`).join('')}</div></div>`;
  const names = TREE.project || TREE.goal.map(tech).filter(Boolean).map(t => t.title).join(' + ');
  const r = goalRoute(TREE.goal), todo = r.filter(id => !P.mastered.has(id)), next = todo.map(tech).find(t => skillState(t.id) === 'ready');
  const done = r.length - todo.length;
  return `<div class="syswin quest"><div class="sys-h"><span>${todo.length ? 'Quest' : 'Quest complete'}</span></div>
    <div class="row"><div class="grow"><div class="lab">Forge</div><h3 class="sys-name">${esc(names)}</h3></div><button class="btn ghost" style="--accent:var(--gold)" data-goal="">Abandon</button></div>
    <div class="exp"><span>Objectives</span><span>${done} / ${r.length}</span></div><div class="bar sysbar gold"><i style="width:${done / r.length * 100}%"></i></div>
    ${next ? `<div class="lab" style="margin-top:10px">Next objective</div><a class="chip" href="#" data-treesel="${next.id}">▸ ${esc(next.title)}</a>` : todo.length ? '' : '<div class="muted small" style="margin-top:8px">Every skill on this route is mastered, including the goal itself.</div>'}</div>`;
}
views.tree = function () {
  const R = rankInfo(), T = C.tree;
  const ABBR = { silver: 'SIL', gold: 'GLD', setting: 'SET', filigree: 'FIL', enamel: 'ENM', surface: 'SRF', casting: 'CST', finishing: 'FIN', lapidary: 'LAP' };
  const stats = C.disciplines.map(d => `<div class="stat"><span style="color:${d.accent}">${ABBR[d.id] || d.glyph}</span><b>${T.nodes.filter(n => !T.core.includes(n.id) && tech(n.id)?.discipline === d.id && P.mastered.has(n.id)).length}</b></div>`).join('');
  const rankBox = `<div class="syswin"><div class="sys-h"><span>Status</span></div>
    <div class="row" style="gap:14px"><div class="rankhex tilt"><b>${esc(R.rank.letter || '')}</b><i>rank</i><span class="foil"></span></div>
      <div class="grow"><div class="lab">Smith · Lv. ${R.got}</div><h3 class="sys-name">${esc(R.rank.name)}</h3>${TITLE ? `<div class="titletag">“${esc(TITLE)}”</div>` : ''}
      <div class="lab" style="color:var(--muted)">${R.got} / ${R.all} skills · core ${R.core}/${T.core.length} · masterworks ${R.caps}/${T.capstones.length}</div></div></div>
    <div class="stats">${stats}</div>
    <div class="forgerow"><span>EXP <b>${exp().toLocaleString()}</b></span><span>⚒ <b>${benchDays()}</b> days at the bench</span><a href="#ach">Achievements <b>${ACHV.size}/${ACH.length}</b></a></div>
    ${weekStrip()}
    ${R.next ? `<div class="exp"><span>EXP to Rank ${esc(R.next.letter || '')} · ${esc(R.next.name)}</span><span>${Math.round(R.nextProg * 100)}%</span></div><div class="bar sysbar"><i style="width:${R.nextProg * 100}%"></i></div><div class="muted small" style="margin-top:6px">${esc(R.next.blurb)}</div>` : '<div class="muted small" style="margin-top:10px">Every skill on the grid is mastered. There is nothing left to forge but your own masterpieces.</div>'}</div>`;
  const toggleBar = `<div class="seg"><button data-treeview="map" class="${TREE.view === 'map' ? 'on' : ''}">Map</button><button data-treeview="list" class="${TREE.view === 'list' ? 'on' : ''}">Next skills</button></div>`;
  let body;
  if (TREE.view === 'map') {
    if (!TREE.sel) TREE.sel = T.nodes.map(n => n.id).find(id => skillState(id) === 'ready') || T.core[0];
    body = `<div class="treefind"><input id="treeq" type="search" placeholder="Find a skill on the map" value="${esc(TREE.q || '')}" autocomplete="off"><div id="treehits"></div></div><div class="treemap" id="treemap">${treeSvg()}<div class="embers">${Array.from({ length: 16 }, (_, i) => `<i style="left:${(i * 37) % 100}%;animation-delay:${(i * 0.7) % 6}s;animation-duration:${5 + (i % 5)}s"></i>`).join('')}</div><div class="treectl"><button data-zoom="in" aria-label="Zoom in">+</button><button data-zoom="out" aria-label="Zoom out">−</button><button data-zoom="fit" aria-label="Show whole grid">⤢</button><button data-zoom="core" aria-label="Back to the centre">◎</button></div></div>
      <div class="lab" style="margin:6px 16px 0;color:var(--faint)">Drag to move, pinch or scroll to zoom, tap a hexagon to see it.</div>${treeCard(TREE.sel)}`;
  } else {
    const groups = [{ name: 'Core skills', accent: MITH(), ids: T.core }, ...C.disciplines.map(d => ({ name: d.name, accent: d.accent, ids: T.nodes.map(n => n.id).filter(id => !T.core.includes(id) && tech(id)?.discipline === d.id) }))];
    const todo = goalRoute(TREE.goal).filter(id => !P.mastered.has(id)).map(tech);
    body = (todo.length ? `<div class="sec" style="--accent:var(--gold)"><div class="eb">In order, prerequisites first</div><h2>Your route</h2></div>`
      + todo.map((t, i) => `<div class="routestep"><span class="no">${i + 1}</span>${techRow(t)}</div>`).join('') : '')
      + groups.map(g => { const done = g.ids.filter(id => P.mastered.has(id)).length, ready = g.ids.filter(id => skillState(id) === 'ready').map(tech).sort((a, b) => a.level - b.level);
      return `<div class="sec" style="--accent:${g.accent}"><div class="eb">${done} / ${g.ids.length} mastered · ${ready.length} ready</div><h2>${esc(g.name)}</h2></div>
        <div class="bar" style="margin:0 16px 8px"><i style="width:${done / g.ids.length * 100}%;background:${g.accent}"></i></div>
        ${ready.slice(0, 4).map(techRow).join('') || `<p class="muted small" style="margin:0 16px 8px">${done === g.ids.length ? 'Every skill here is mastered.' : 'Master the core skills first to open this.'}</p>`}`; }).join('');
  }
  return header('Skill tree', 'From novice to master artisan', '#FF9A3D', false) + rankBox + dailyBox() + toggleBar + goalBanner() + body;
};
function treeHits() {
  const out = document.getElementById('treehits'); if (!out) return;
  const q = (TREE.q || '').toLowerCase().trim();
  out.innerHTML = q ? C.tree.nodes.map(n => tech(n.id)).filter(t => t && t.title.toLowerCase().includes(q)).slice(0, 6)
    .map(t => `<a class="chip" href="#" data-treesel="${t.id}">${esc(t.title)}</a>`).join('') || '<span class="muted small">No skill matches.</span>' : '';
}
function treeWire() {
  const q = document.getElementById('treeq');
  if (q) { q.addEventListener('input', () => { TREE.q = q.value; treeHits(); }); treeHits(); }
  const box = document.getElementById('treemap'); if (!box) return;
  const svg = document.getElementById('treesvg');
  const apply = () => { const v = TREE.vb; svg.setAttribute('viewBox', `${v.x} ${v.y} ${v.w} ${v.h}`); svg.classList.toggle('far', v.w > 20); };
  const zoomAt = (f, cx, cy) => { const v = TREE.vb, w = Math.min(TREE.full.w * 1.2, Math.max(3, v.w * f)), k = w / v.w;
    v.x = cx - (cx - v.x) * k; v.y = cy - (cy - v.y) * k; v.w = w; v.h = w; apply(); };
  const toUnits = (px, py) => { const r = svg.getBoundingClientRect(), s = TREE.vb.w / Math.min(r.width, r.height);
    return [TREE.vb.x + TREE.vb.w / 2 + (px - r.left - r.width / 2) * s, TREE.vb.y + TREE.vb.h / 2 + (py - r.top - r.height / 2) * s]; };
  const pts = new Map(); let moved = 0, pinch = 0;
  svg.addEventListener('pointerdown', e => { svg.setPointerCapture(e.pointerId); pts.set(e.pointerId, [e.clientX, e.clientY]); moved = 0; });
  svg.addEventListener('pointermove', e => {
    if (!pts.has(e.pointerId)) return;
    const [px, py] = pts.get(e.pointerId), r = svg.getBoundingClientRect(), s = TREE.vb.w / Math.min(r.width, r.height);
    if (pts.size === 1) { TREE.vb.x -= (e.clientX - px) * s; TREE.vb.y -= (e.clientY - py) * s; moved += Math.abs(e.clientX - px) + Math.abs(e.clientY - py); apply(); }
    pts.set(e.pointerId, [e.clientX, e.clientY]);
    if (pts.size === 2) { const [a, b] = [...pts.values()], d = Math.hypot(a[0] - b[0], a[1] - b[1]);
      if (pinch) { const [cx, cy] = toUnits((a[0] + b[0]) / 2, (a[1] + b[1]) / 2); zoomAt(pinch / d, cx, cy); } pinch = d; moved = 99; }
  });
  const up = e => { pts.delete(e.pointerId); if (pts.size < 2) pinch = 0;
    if (e.type === 'pointerup' && moved < 6) { const g = document.elementFromPoint(e.clientX, e.clientY)?.closest('[data-node]'); if (g) { TREE.sel = g.dataset.node; route(true); } } };
  svg.addEventListener('pointerup', up); svg.addEventListener('pointercancel', up);
  svg.addEventListener('wheel', e => { e.preventDefault(); const [cx, cy] = toUnits(e.clientX, e.clientY); zoomAt(e.deltaY > 0 ? 1.15 : 1 / 1.15, cx, cy); }, { passive: false });
  box.addEventListener('click', e => { const b = e.target.closest('[data-zoom]'); if (!b) return; const v = TREE.vb, c = [v.x + v.w / 2, v.y + v.h / 2];
    if (b.dataset.zoom === 'in') zoomAt(1 / 1.4, ...c); if (b.dataset.zoom === 'out') zoomAt(1.4, ...c);
    if (b.dataset.zoom === 'fit') { Object.assign(TREE.vb, TREE.full); apply(); } if (b.dataset.zoom === 'core') { Object.assign(TREE.vb, { x: -6.5, y: -6.5, w: 13, h: 13 }); apply(); } });
}

/** Game-style system messages: a toast for each mastered skill, and a full screen for a rank up or a finished quest. */
function sysAlert(id, before) {
  const after = rankInfo(), t = tech(id);
  const toast = document.createElement('div');
  toast.className = 'systoast';
  toast.innerHTML = `<div class="sys-h"><span>System</span></div><div><b>Skill mastered</b> · ${esc(t?.title)}</div><div class="lab">Lv. ${before.got} → Lv. ${after.got}</div>`;
  document.getElementById('phone').appendChild(toast);
  setTimeout(() => toast.classList.add('out'), 2600); setTimeout(() => toast.remove(), 3200);
  const questDone = TREE.goal && goalRoute(TREE.goal).every(x => P.mastered.has(x));
  if (questDone && TREE.goal.includes(id)) { QUESTS_DONE++; store.set('questsDone', QUESTS_DONE); }
  if (after.level > before.level || (questDone && TREE.goal.includes(id))) {
    const o = document.createElement('div');
    o.className = 'rankup';
    o.innerHTML = after.level > before.level
      ? `<div class="rk-flash"></div><div class="rk-label">Rank up</div><div class="rk-card tilt"><div class="rk-letter">${esc(after.rank.letter || '')}</div><span class="foil"></span></div><div class="rk-name">${esc(after.rank.name)}</div><div class="rk-sub">${after.next ? `Next: Rank ${esc(after.next.letter || '')} · ${esc(after.next.name)}` : 'The grid is complete.'}</div><div class="rk-tap">Tap to continue</div>`
      : `<div class="rk-flash"></div><div class="rk-label">Quest complete</div><div class="rk-letter" style="font-size:64px">★</div><div class="rk-name">${esc(TREE.project || t?.title)}</div><div class="rk-sub">Every skill on the route is mastered.</div><div class="rk-tap">Tap to continue</div>`;
    o.addEventListener('click', () => o.remove());
    document.getElementById('phone').appendChild(o);
    tiltWire(o);
  }
}


/* ---------- Loot, challenges, the forge timer, first steps and welcome-back ---------- */
const TITLES = ['Spark-touched', 'Ember Novice', 'Flamebearer', 'Wire-whisperer', 'Saw-singer', 'Solder Seer', 'Keeper of the Pickle', 'Anvil-born',
  'Gem-warden', 'Hammer of Dawn', 'Bezel Knight', 'Filigree Weaver', 'Enamel Alchemist', 'Grain-caller', 'Lord of the Crucible', 'Burnisher of Stars',
  'Mithril Hand', 'Forge-sworn', 'The Unquenched', 'Master of the Hidden Seat'];
const LOOT = store.get('loot', []);           // titles won, in order
let TITLE = store.get('title', null);         // equipped title
/** Mastering a skill sometimes drops a title: always for a masterwork, otherwise about one skill in four. */
function rollLoot(id) {
  let h = 11; for (const c of id) h = (h * 33 + c.charCodeAt(0)) >>> 0;
  const isCap = C.tree.capstones.includes(id);
  if (!isCap && h % 4) return;
  const left = TITLES.filter(t => !LOOT.includes(t)); if (!left.length) return;
  const title = left[h % left.length]; LOOT.push(title); TITLE = title;
  store.set('loot', LOOT); store.set('title', TITLE);
  sysToast(`Loot drop · ${isCap ? 'Legendary' : 'Rare'} title`, `“${title}” · equipped`);
}
let CHALLENGE = store.get('challenge', null);   // { id, text, until }
function rollForge() {
  const ready = C.tree.nodes.map(n => n.id).filter(id => skillState(id) === 'ready');
  const id = ready[Math.floor(Math.random() * ready.length)] || C.tree.core[0], t = tech(id);
  const text = t.practice?.length ? t.practice[Math.floor(Math.random() * t.practice.length)] : `Work through the first three steps of ${t.title}.`;
  CHALLENGE = { id, text, until: Date.now() + 20 * 60000 }; store.set('challenge', CHALLENGE);
  location.hash = 't-' + id;
}
const SESSIONS = store.get('sessions', []);    // finished forge-timer sessions (minutes)
let TIMER = null;                               // { end, mins, iv }
function startTimer(mins) {
  if (TIMER) clearInterval(TIMER.iv);
  TIMER = { end: Date.now() + mins * 60000, mins, start: Date.now() };
  TIMER.iv = setInterval(tickTimer, 1000); tickTimer();
}
function stopTimer(done) {
  if (!TIMER) return; clearInterval(TIMER.iv);
  if (done) { SESSIONS.push(TIMER.mins); store.set('sessions', SESSIONS); sysToast(`Forge session complete · ${TIMER.mins} min`, `+${TIMER.mins} EXP. Rest your hands and eyes for a minute.`); logEvent('t'); }
  TIMER = null; document.getElementById('forgetimer')?.remove();
}
function tickTimer() {
  let el = document.getElementById('forgetimer');
  if (!el) { el = document.createElement('div'); el.id = 'forgetimer'; document.getElementById('phone').appendChild(el); }
  const left = Math.max(0, TIMER.end - Date.now()), frac = 1 - left / (TIMER.mins * 60000);
  const mm = Math.floor(left / 60000), ss = Math.floor(left / 1000) % 60;
  el.innerHTML = `<div class="ft-embers" style="--heat:${frac.toFixed(3)}">${Array.from({ length: 5 + Math.floor(frac * 20) }, (_, i) => `<i style="left:${(i * 41) % 100}%;animation-delay:${(i * 0.37) % 3}s"></i>`).join('')}</div>
    <span class="ft-l">Forge lit</span><b>${mm}:${String(ss).padStart(2, '0')}</b><button data-timerstop aria-label="Stop timer">✕</button>`;
  if (!left) stopTimer(true);
}
const timerBtns = () => `<div class="timerbtns"><span class="lab">Forge timer</span>${[10, 20, 25].map(m => `<button class="chip" data-timer="${m}">${m} min</button>`).join('')}</div>`;
/** One tiny action that gets you to the bench, built from the guide's own tool and material lists. */
function firstStep(t) {
  const tool = (t.tools || [])[0], mat = (t.materials || [])[0];
  const lc = x => x ? x.charAt(0).toLowerCase() + x.slice(1) : '';
  return tool || mat ? `Put ${[tool, mat].filter(Boolean).map(lc).join(' and ')} on the bench, then read step 1. That's all.` : 'Read step 1. That’s all.';
}
/** Days since the smith last did anything, ignoring today. */
function daysAway() {
  const days = Object.keys(LOG).filter(k => (LOG[k].s || LOG[k].m || LOG[k].t) && k !== dayKey()).sort();
  if (!days.length) return 0;
  const last = new Date(days[days.length - 1] + 'T12:00:00');
  return Math.floor((Date.now() - last) / 86400000);
}
function lastStepped() {
  const days = Object.keys(LOG).filter(k => LOG[k].ids?.length && k !== dayKey()).sort();
  return days.length ? LOG[days[days.length - 1]].ids.slice(-1)[0] : null;
}

/* ---------- The forge: EXP, daily quests, streaks and achievements ---------- */
const LOG = store.get('log', {});          // per day: s = steps checked, m = skills mastered, d = disciplines opened, ids = skills stepped, q = today's skill quest
const DAILY = new Set(store.get('daily', []));   // days on which all three daily quests were cleared
const ACHV = new Set(store.get('ach', []));      // unlocked achievements
let QUESTS_DONE = store.get('questsDone', 0);
const dayKey = (d = new Date()) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
const dayEntry = () => LOG[dayKey()] || (LOG[dayKey()] = { s: 0, m: 0, d: [], ids: [] });
const seedPick = (arr, seed) => { let h = 7; for (const c of seed) h = (h * 31 + c.charCodeAt(0)) >>> 0; return arr.length ? arr[h % arr.length] : null; };
function logEvent(kind, id) {
  const e = dayEntry(), h = new Date().getHours();
  if (kind === 's') { e.s++; if (!e.ids.includes(id)) e.ids.push(id); }
  if (kind === 'm') e.m++;
  if (kind === 't') e.t = (e.t || 0) + 1;
  if (kind === 'o') { const d = tech(id)?.discipline; if (d && !e.d.includes(d)) e.d.push(d); }
  if (kind !== 'o') { if (h >= 22 || h < 4) e.night = 1; if (h >= 4 && h < 7) e.early = 1; }
  store.set('log', LOG);
  forgeCheck();
}
const activeDays = () => Object.keys(LOG).filter(k => LOG[k].s || LOG[k].m || LOG[k].t);
/** Every day you've done any work. It only ever goes up: no streak to break, nothing to lose. */
const benchDays = () => activeDays().length;
/** This week, Monday to Sunday: worked days glow, today is outlined, nothing is marked as missed. */
function weekStrip() {
  const on = new Set(activeDays()), now = new Date(), mon = new Date(now); mon.setDate(now.getDate() - (now.getDay() + 6) % 7);
  let warm = 0;
  const cells = 'MTWTFSS'.split('').map((l, i) => { const d = new Date(mon); d.setDate(mon.getDate() + i); const k = dayKey(d), lit = on.has(k); if (lit) warm++;
    return `<i class="${lit ? 'lit' : ''} ${k === dayKey() ? 'today' : ''} ${d > now && k !== dayKey() ? 'later' : ''}"><b>${l}</b></i>`; }).join('');
  return `<div class="week"><span class="lab">This week · ${warm ? `${warm} warm day${warm === 1 ? '' : 's'}` : 'the forge is ready when you are'}</span><div class="weekcells">${cells}</div></div>`;
}
const exp = () => P.steps.size * 10 + P.mastered.size * 100 + DAILY.size * 50 + SESSIONS.reduce((a, b) => a + b, 0);
/** Days in a row with some work, where one missed day in between doesn't break it: the forge stays warm for 48 hours. */
function streak() {
  const active = new Set(Object.keys(LOG).filter(k => LOG[k].s || LOG[k].m || LOG[k].t));
  let n = 0, miss = 0;
  for (let d = new Date(), i = 0; i < 400; i++, d.setDate(d.getDate() - 1)) {
    if (active.has(dayKey(d))) { n++; miss = 0; } else if (i === 0) continue; else if (++miss > 1) break;
  }
  return n;
}
function dailyQuests() {
  const k = dayKey(), e = LOG[k] || { s: 0, m: 0, d: [], ids: [] };
  const disc = seedPick(C.disciplines, k + 'disc');
  let skill = e.q;
  if (!skill || !tech(skill)) {
    const ready = C.tree.nodes.map(n => n.id).filter(id => skillState(id) === 'ready');
    skill = seedPick(ready.length ? ready : C.tree.core, k + 'skill');
    if (LOG[k]) { LOG[k].q = skill; store.set('log', LOG); }
  }
  const away = daysAway(), back = away >= 3 ? lastStepped() : null;
  if (back && tech(back)) skill = back;
  return [
    { text: 'Check off 5 steps in any guide', prog: Math.min(e.s, 5), need: 5, go: '' },
    { text: `Open a ${disc.name} guide`, prog: e.d.includes(disc.id) ? 1 : 0, need: 1, go: `d-${disc.id}` },
    { text: back ? `Welcome back! Pick up ${tech(skill)?.title} where you left off` : `Practise ${tech(skill)?.title}: check one of its steps`, prog: e.ids.includes(skill) ? 1 : 0, need: 1, go: `t-${skill}` },
  ];
}
const ACH = [
  ['First spark', 'Check off your first step', '✦', st => st.steps >= 1],
  ['Hammer rhythm', 'Check off 50 steps', '⚒', st => st.steps >= 50],
  ['A thousand blows', 'Check off 500 steps', '⚒', st => st.steps >= 500],
  ['Tempered', 'Master your first skill', '◆', st => st.mastered >= 1],
  ['Foundation stone', 'Master every core skill', '⬢', st => st.core],
  ['Ten in the fire', 'Master 10 skills', '◆', st => st.mastered >= 10],
  ['Fifty forged', 'Master 50 skills', '◆', st => st.mastered >= 50],
  ['All-rounder', 'Master a skill in every discipline', '✺', st => st.allDisc],
  ['Masterwork', 'Master a masterwork skill', '★', st => st.caps >= 1],
  ['Daily clear', 'Clear all three daily quests', '☀', st => st.daily >= 1],
  ['Seven fires', 'Clear the daily quests on 7 days', '☀', st => st.daily >= 7],
  ['Keeping it warm', 'Work at the bench on 3 different days', '🔥', st => st.benchDays >= 3],
  ['Eternal flame', 'Work at the bench on 14 different days', '🔥', st => st.benchDays >= 14],
  ['Night smith', 'Work after 10 PM', '☾', st => st.night],
  ['Dawn hammer', 'Work before 7 AM', '☼', st => st.early],
  ['Quest complete', 'Finish a quest route', '⚑', st => st.quests >= 1],
  ['Stoked', 'Finish a forge timer session', '⏱', st => st.sessions >= 1],
  ['Deep work', 'Finish 10 forge timer sessions', '⏱', st => st.sessions >= 10],
];
function forgeStats() {
  const T = C.tree, days = Object.values(LOG);
  return { steps: P.steps.size, mastered: P.mastered.size, core: T.core.every(id => P.mastered.has(id)), caps: T.capstones.filter(id => P.mastered.has(id)).length,
    allDisc: C.disciplines.every(d => [...P.mastered].some(id => tech(id)?.discipline === d.id)), daily: DAILY.size, streak: streak(), benchDays: benchDays(),
    night: days.some(e => e.night), early: days.some(e => e.early), quests: QUESTS_DONE, sessions: SESSIONS.length };
}
/** After any change: award the daily bonus and any new achievements, with a system message for each. */
function forgeCheck() {
  if (!C?.tree) return;
  const k = dayKey();
  if (!DAILY.has(k) && dailyQuests().every(q => q.prog >= q.need)) { DAILY.add(k); store.set('daily', [...DAILY]); sysToast('Daily quests cleared', '+50 EXP bonus'); }
  const st = forgeStats();
  ACH.forEach(([name, , glyph, test]) => { if (!ACHV.has(name) && test(st)) { ACHV.add(name); store.set('ach', [...ACHV]); sysToast(`Achievement unlocked · ${glyph} ${name}`, ACH.find(a => a[0] === name)[1]); } });
}
let toastY = 0;
function sysToast(title, sub) {
  const t = document.createElement('div');
  t.className = 'systoast'; t.style.top = `${64 + toastY * 84}px`; toastY++;
  t.innerHTML = `<div class="sys-h"><span>System</span></div><div><b>${esc(title)}</b></div><div class="lab">${esc(sub)}</div>`;
  document.getElementById('phone').appendChild(t);
  setTimeout(() => t.classList.add('out'), 3000); setTimeout(() => { t.remove(); toastY = Math.max(0, toastY - 1); }, 3600);
}
function expPop(x, y, text) {
  const ph = document.getElementById('phone').getBoundingClientRect();
  const p = document.createElement('div'); p.className = 'exppop'; p.textContent = text;
  p.style.left = `${x - ph.left}px`; p.style.top = `${y - ph.top}px`;
  document.getElementById('phone').appendChild(p); setTimeout(() => p.remove(), 1100);
}
function dailyBox() {
  const qs = dailyQuests(), cleared = DAILY.has(dayKey());
  return `<div class="syswin daily"><div class="sys-h"><span>Daily quests</span></div>
    ${qs.map(q => `<a class="dq ${q.prog >= q.need ? 'done' : ''}" href="${q.go ? '#' + q.go : '#'}"><i>${q.prog >= q.need ? '✓' : ''}</i><span class="grow">${esc(q.text)}</span><b>${q.prog}/${q.need}</b></a>`).join('')}
    <div class="lab" style="margin-top:8px;color:${cleared ? 'var(--mith)' : 'var(--muted)'}">${cleared ? 'All cleared today · +50 EXP earned' : 'Clear all three for +50 EXP. New quests every day.'}</div>
    <div class="dailyacts"><button class="btn" style="--accent:var(--ember)" data-roll>🎲 Roll the forge</button>${timerBtns()}</div></div>`;
}
views.ach = function () {
  const st = forgeStats();
  // each achievement is a trading card: unlocked ones are holo foils that tilt under your finger, locked ones lie face down
  return header('Achievements', `${ACHV.size} of ${ACH.length} unlocked`, '#E8C46A', true) + `<div class="achgrid">${ACH.map(([name, desc, glyph], i) => {
    const on = ACHV.has(name), no = `${String(i + 1).padStart(2, '0')} / ${ACH.length}`;
    return on
      ? `<div class="ach on" tabindex="0" aria-label="${esc(name)}: ${esc(desc)}"><div class="card"><div class="art"><div class="achhex">${glyph}</div></div><b>${esc(name)}</b><span>${esc(desc)}</span><i class="no">${no}</i><div class="holo"></div><div class="glare"></div></div></div>`
      : `<div class="ach" aria-label="Locked: ${esc(desc)}"><div class="card"><div class="art"><div class="achhex">?</div></div><b>Locked</b><span>${esc(desc)}</span><i class="no">${no}</i></div></div>`; }).join('')}</div>
    <div class="sec" style="--accent:var(--gold)"><div class="eb">Titles won</div></div>
    <div class="projrow" style="margin:0 16px;flex-wrap:wrap">${LOOT.length ? LOOT.map(tl => `<button class="chip ${tl === TITLE ? 'on shine' : ''}" data-title="${esc(tl)}">${tl === TITLE ? '★ ' : ''}${esc(tl)}</button>`).join('') : '<span class="muted small">Master skills to win titles. Masterworks always drop one.</span>'}</div>
    <div class="muted small" style="margin:14px 18px">Days at the bench: ${st.benchDays}. This count only goes up. Rest days are part of the craft: hands and eyes need them.</div>`;
};
/** The same holo tilt for smaller pieces (the rank badge, the rank-up card): follows the pointer, springs back. */
function tiltWire(root) {
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  root.querySelectorAll('.tilt').forEach(el => {
    const zone = el.closest('.rankup') || el;   // on the rank-up screen the whole screen steers the card
    const set = (x, y) => { el.style.setProperty('--rx', `${(0.5 - y) * 24}deg`); el.style.setProperty('--ry', `${(x - 0.5) * 28}deg`); el.style.setProperty('--mx', `${x * 100}%`); el.style.setProperty('--my', `${y * 100}%`); };
    zone.addEventListener('pointermove', e => { const r = zone.getBoundingClientRect(); el.classList.add('live'); set(Math.min(1, Math.max(0, (e.clientX - r.left) / r.width)), Math.min(1, Math.max(0, (e.clientY - r.top) / r.height))); });
    zone.addEventListener('pointerleave', () => { el.classList.remove('live'); set(0.5, 0.5); });
  });
}
/** Tilts a holo card toward the pointer and moves its foil and glare with it; springs back when you let go. */
function holoWire() {
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  S.querySelectorAll('.ach.on').forEach(el => {
    const set = (x, y) => {   // x, y from 0 to 1 across the card
      el.style.setProperty('--rx', `${(0.5 - y) * (still ? 0 : 22)}deg`);
      el.style.setProperty('--ry', `${(x - 0.5) * (still ? 0 : 26)}deg`);
      el.style.setProperty('--mx', `${x * 100}%`); el.style.setProperty('--my', `${y * 100}%`);
      el.style.setProperty('--hyp', Math.min(1, Math.hypot(x - 0.5, y - 0.5) * 2).toFixed(3));
    };
    const move = e => { const r = el.getBoundingClientRect(); set(Math.min(1, Math.max(0, (e.clientX - r.left) / r.width)), Math.min(1, Math.max(0, (e.clientY - r.top) / r.height))); el.classList.add('live'); };
    const rest = () => { el.classList.remove('live'); set(0.5, 0.5); };
    el.addEventListener('pointermove', move);
    el.addEventListener('pointerdown', move);
    el.addEventListener('pointerleave', rest);
    el.addEventListener('pointerup', e => { if (e.pointerType !== 'mouse') rest(); });
    el.addEventListener('pointercancel', rest);
    rest();
  });
}
// ---- Watch: hand-picked videos plus an always-current search
function fixesFor(t) {
  const fs = (C.fixes || []).filter(f => f.ids.includes(t.id));
  return fs.length ? `<div class="sec"><div class="eb" style="--accent:var(--rose)">Fix it</div><h2>If it goes wrong</h2></div>${fs.map(f => fixCard(f)).join('')}` : '';
}
function watchBox(t, a) {
  const q = t.vq || `${t.title} jewellery tutorial`;
  const row = (href, mark, title, by) => `<a class="vid" href="${esc(href)}" target="_blank" rel="noopener"><span class="vm">${mark}</span><span class="grow"><b>${esc(title)}</b>${by ? `<small>${esc(by)}</small>` : ''}</span></a>`;
  return `<div class="sec" style="--accent:${a}"><div class="eb">Watch</div></div><div class="vids">` +
    (t.videos || []).map(v => row(v.url, '▶', v.title, v.by)).join('') +
    row('https://www.youtube.com/results?search_query=' + encodeURIComponent(q), '⌕', `Search YouTube: "${q}"`, 'Opens a search, so you always get current videos') + '</div>';
}

// ---- My photos: kept in this browser only (IndexedDB), shrunk to 1400 px
const PHOTOS = { db: null, mem: {} };
function photoDb() {
  if (PHOTOS.db) return PHOTOS.db;
  PHOTOS.db = new Promise(res => { try { const r = indexedDB.open('telchar-photos', 1); r.onupgradeneeded = () => r.result.createObjectStore('p'); r.onsuccess = () => res(r.result); r.onerror = () => res(null); } catch { res(null); } });
  return PHOTOS.db;
}
async function photosGet(id) { const db = await photoDb(); if (!db) return PHOTOS.mem[id] || []; return new Promise(res => { const q = db.transaction('p').objectStore('p').get(id); q.onsuccess = () => res(q.result || []); q.onerror = () => res([]); }); }
async function photosSet(id, list) { const db = await photoDb(); if (!db) { PHOTOS.mem[id] = list; return; } return new Promise(res => { const tx = db.transaction('p', 'readwrite'); tx.objectStore('p').put(list, id); tx.oncomplete = res; tx.onerror = res; }); }
function shrinkImage(file) {
  return new Promise(res => { const img = new Image(), url = URL.createObjectURL(file);
    img.onload = () => { const k = Math.min(1, 1400 / Math.max(img.width, img.height)), c = document.createElement('canvas'); c.width = Math.round(img.width * k); c.height = Math.round(img.height * k); c.getContext('2d').drawImage(img, 0, 0, c.width, c.height); URL.revokeObjectURL(url); res(c.toDataURL('image/jpeg', 0.85)); };
    img.onerror = () => res(null); img.src = url; });
}
async function photosWire() {
  const box = document.getElementById('myphotos'); if (!box) return;
  const id = box.dataset.pid, list = await photosGet(id);
  box.innerHTML = `<p class="muted">${list.length ? `${list.length} photo${list.length > 1 ? 's' : ''} · tap one to add a note or remove it` : 'Keep a record of your own work here: your first attempt, the fix, the finished piece. Photos stay in this browser.'}</p>` +
    (list.length ? `<div class="phrow">${list.map((p, i) => `<button class="ph" data-ph="${i}"><img src="${p.src}" alt=""><small>${esc(p.note || ' ')}</small></button>`).join('')}</div>` : '') +
    `<div class="tags"><label class="tag" style="--c:var(--ember)">📷 Take a photo<input type="file" accept="image/*" capture="environment" hidden></label><label class="tag" style="--c:var(--ember)">🖼 Add from gallery<input type="file" accept="image/*" multiple hidden></label></div>`;
  box.querySelectorAll('input[type=file]').forEach(inp => inp.addEventListener('change', async () => {
    const cur = await photosGet(id);
    for (const f of inp.files) { const src = await shrinkImage(f); if (src) cur.push({ src, note: '', at: Date.now() }); }
    await photosSet(id, cur); photosWire();
  }));
  box.querySelectorAll('[data-ph]').forEach(b => b.addEventListener('click', () => {
    const i = +b.dataset.ph, p = list[i], o = document.createElement('div'); o.className = 'phview';
    o.innerHTML = `<div class="syswin"><img src="${p.src}" alt=""><textarea placeholder="Note, e.g. first try, solder balled at the left joint">${esc(p.note || '')}</textarea><div class="tags"><button class="tag" data-save style="--c:var(--mith)">Save</button><button class="tag" data-del style="--c:var(--rose)">Delete photo</button><button class="tag" data-close>Close</button></div></div>`;
    document.body.appendChild(o);
    o.addEventListener('click', async e => {
      if (e.target === o || e.target.closest('[data-close]')) o.remove();
      else if (e.target.closest('[data-save]')) { list[i].note = o.querySelector('textarea').value; await photosSet(id, list); o.remove(); photosWire(); }
      else if (e.target.closest('[data-del]')) { list.splice(i, 1); await photosSet(id, list); o.remove(); photosWire(); }
    });
  }));
}

const hist = [];
function route(keepScroll) {
  if (!C) return;
  const h = location.hash.slice(1) || 'hall';
  const m = h.match(/^(d|t|e|p|tr|st|rc)-(.+)$/);
  const tab = m ? { d: 'codex', t: 'codex', e: 'ages', p: 'hall', tr: 'hall', st: 'ages', rc: 'hall' }[m[1]] : ({ troubles: 'hall', styles: 'ages', glossary: 'codex' }[h] || h);
  if (m && m[1] === 't') logEvent('o', m[2]);
  const html = m ? views[m[1]](m[2]) : (views[h] || views.hall)();
  const top = S.scrollTop;
  S.innerHTML = html;
  S.scrollTop = keepScroll ? top : 0;
  document.querySelectorAll('.tabs a').forEach(a => a.classList.toggle('on', a.dataset.tab === tab));
  if (h === 'tree') treeWire();
  if (h === 'ach') holoWire();
  tiltWire(S);
  if (m && m[1] === 't') photosWire();
  if (h === 'search') { const q = document.getElementById('q'); q.focus(); q.addEventListener('input', () => runSearch(q.value)); runSearch(q.value); }
}
window.addEventListener('hashchange', () => { hist.push(location.hash); route(false); });
S.addEventListener('click', ev => {
  const jb = ev.target.closest('[data-jump]');
  if (jb) { const el = document.getElementById(jb.dataset.jump); if (el) S.scrollTop += el.getBoundingClientRect().top - S.getBoundingClientRect().top - 8; return; }
  const b = ev.target.closest('[data-roll],[data-timer],[data-timerstop],[data-title],[data-back],[data-mark],[data-master],[data-step],[data-reset],[data-treeview],[data-treesel],[data-goal],[data-project],[data-gototree]');
  if (!b) return;
  if (b.dataset.treeview) { TREE.view = b.dataset.treeview; store.set('treeView', TREE.view); route(true); return; }
  if (b.dataset.goal !== undefined) { setGoal(b.dataset.goal ? [b.dataset.goal] : null); if (b.dataset.goal) { TREE.sel = b.dataset.goal; Object.assign(TREE.vb || {}, TREE.full || {}); } route(true); return; }
  if (b.dataset.gototree) { setGoal([b.dataset.gototree]); TREE.sel = b.dataset.gototree; TREE.view = 'map'; if (TREE.vb && TREE.full) Object.assign(TREE.vb, TREE.full); location.hash = 'tree'; return; }
  if (b.dataset.project !== undefined) { ev.preventDefault(); const pj = C.tree.projects[+b.dataset.project]; setGoal(pj.goal, pj.name); TREE.sel = pj.goal.at(-1); Object.assign(TREE.vb || {}, TREE.full || {}); route(true); return; }
  if (b.dataset.treesel) { ev.preventDefault(); TREE.sel = b.dataset.treesel; const n = nodeOf(TREE.sel); if (n && TREE.vb) { const [x, y] = hxy(n); TREE.vb.x = x - TREE.vb.w / 2; TREE.vb.y = y - TREE.vb.h / 2; } route(true); return; }
  if (b.dataset.back !== undefined) { history.length > 1 ? history.back() : (location.hash = 'hall'); return; }
  if (b.dataset.mark) toggle(P.marked, b.dataset.mark);
  if (b.dataset.master) { const before = C.tree ? rankInfo() : null, adding = !P.mastered.has(b.dataset.master); toggle(P.mastered, b.dataset.master); if (adding && before) { sysAlert(b.dataset.master, before); logEvent('m', b.dataset.master); rollLoot(b.dataset.master); } }
  if (b.dataset.roll !== undefined) { rollForge(); return; }
  if (b.dataset.timer) { startTimer(+b.dataset.timer); return; }
  if (b.dataset.timerstop !== undefined) { stopTimer(false); return; }
  if (b.dataset.title) { TITLE = b.dataset.title; store.set('title', TITLE); route(true); return; }
  if (b.dataset.step) { const adding = !P.steps.has(b.dataset.step); toggle(P.steps, b.dataset.step); if (adding) { expPop(ev.clientX, ev.clientY, '+10 EXP'); logEvent('s', b.dataset.step.split('#')[0]); } }
  if (b.dataset.reset) { [...P.steps].filter(s => s.startsWith(b.dataset.reset + '#')).forEach(s => P.steps.delete(s)); save(); }
  route(true);
});

// Telchar web preview: the learning tools from the Android app.
// Recall (spaced repetition), the troubleshooter, the styles atlas and the glossary.
// Shares this file's scope (C, views, store, header, techRow, tech, era, esc, S, route).

// ---- Recall: four-choice cards from specs, heat marks, pitfalls, styles, words and troubles ----
const RC_DAYS = [0, 1, 3, 7, 14, 30, 60];
const RC = store.get('recall', {});                      // card id -> [box, due day]
const rcToday = () => Math.floor((Date.now() - new Date().getTimezoneOffset() * 6e4) / 864e5);
const rcSave = () => store.set('recall', RC);
function rcAnswer(id, ok) {
  const box = ok ? Math.min((RC[id]?.[0] ?? 0) + 1, RC_DAYS.length - 1) : 1;
  RC[id] = [box, rcToday() + RC_DAYS[box]]; rcSave();
}
const fold = s => String(s).normalize('NFD').replace(/\p{M}+/gu, '').toLowerCase();
function seeded(seed) { let h = 2166136261; for (const c of seed) h = Math.imul(h ^ c.charCodeAt(0), 16777619) >>> 0; return () => ((h = Math.imul(h ^ (h >>> 15), 2246822507) >>> 0) / 4294967296); }
function shuffle(arr, rnd) { const a = [...arr]; for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(rnd() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; }
function mkCard(id, tid, kind, prompt, answer, pools, extra = {}) {
  const rnd = seeded(id), wrong = [];
  for (const pool of pools) for (const v of shuffle([...new Set(pool)], rnd)) {
    if (wrong.length === 3) break;
    if (!v || fold(v) === fold(answer) || wrong.some(w => fold(w) === fold(v))) continue;
    wrong.push(v);
  }
  return wrong.length < 3 ? null : { id, tid, kind, prompt, answer, options: shuffle([...wrong, answer], rnd), ...extra };
}
function cardsForTech(t) {
  const out = [], others = C.techniques.filter(o => o.id !== t.id);
  (t.specs || []).forEach(([k, v], i) => { if (!v || v.length > 90) return;
    out.push(mkCard(`${t.id}:s:${i}`, t.id, 'Spec', `${k}?`, v, [others.flatMap(o => (o.specs || []).filter(s => s[0].toLowerCase() === k.toLowerCase()).map(s => s[1])),
      others.filter(o => o.discipline === t.discipline).flatMap(o => (o.specs || []).map(s => s[1])), others.flatMap(o => (o.specs || []).map(s => s[1]))])); });
  (t.heat || []).forEach(([label, temp], i) => {
    const temps = [...new Set(C.techniques.flatMap(o => (o.heat || []).map(h => h[1])))].filter(x => Math.abs(x - temp) >= 30).sort((a, b) => Math.abs(a - temp) - Math.abs(b - temp)).slice(0, 6);
    out.push(mkCard(`${t.id}:h:${i}`, t.id, 'Heat', `At what temperature: ${label}?`, `${temp} °C`, [temps.map(x => `${x} °C`), [temp - 150, temp - 80, temp + 80, temp + 150].filter(x => x > 0).map(x => `${x} °C`)])); });
  (t.pitfalls || []).forEach((p, i) => { if (p.length > 160) return;
    out.push(mkCard(`${t.id}:p:${i}`, t.id, 'Warning', 'Which of these mistakes does this guide warn you about?', p, [C.techniques.filter(o => o.discipline !== t.discipline).flatMap(o => o.pitfalls || []).filter(x => x.length <= 160)])); });
  return out.filter(Boolean);
}
function cardsForStyle(st) {
  const unlike = (C.styles || []).filter(o => o.id !== st.id && o.era !== st.era && !o.techniques.some(x => st.techniques.includes(x))).map(o => o.name);
  const others = (C.styles || []).filter(o => o.id !== st.id).map(o => o.name);
  return st.recognise.map((f, i) => mkCard(`style.${st.id}:r:${i}`, '', 'Identify the style', `Which style shows this? ${f.replace(/\.$/, '')}.`, st.name, [unlike, others], { sid: st.id })).filter(Boolean);
}
const wordCard = w => fold(w.def).includes(fold(w.term)) ? null : mkCard(`word.${w.term}:d`, (w.see || [])[0] || '', 'Bench word', `Which bench word means: ${w.def.replace(/\.$/, '')}?`, w.term, [(C.glossary || []).filter(o => o.term !== w.term).map(o => o.term)]);
const troubleCard = tr => mkCard(`trouble.${tr.id}:c`, (tr.see || [])[0] || '', 'Troubleshoot', `${tr.symptom}. What most often causes it?`, tr.causes[0].c, [(C.troubles || []).filter(o => o.area !== tr.area).map(o => o.causes[0].c)]);
function cardById(id) {
  const src = id.split(':')[0];
  if (src.startsWith('style.')) { const st = (C.styles || []).find(s => s.id === src.slice(6)); return st && cardsForStyle(st).find(c => c.id === id); }
  if (src.startsWith('word.')) { const w = (C.glossary || []).find(g => g.term === src.slice(5)); return w && wordCard(w); }
  if (src.startsWith('trouble.')) { const tr = (C.troubles || []).find(x => x.id === src.slice(8)); return tr && troubleCard(tr); }
  const t = tech(src); return t && cardsForTech(t).find(c => c.id === id);
}
function studied() {
  const ids = new Set([...P.mastered, ...P.marked, ...[...P.steps].map(s => s.split('#')[0])]);
  if (!ids.size && C.paths?.length) C.paths[0].steps.slice(0, 3).forEach(id => ids.add(id));
  return [...ids].filter(tech);
}
function rcSession(scope) {
  const today = rcToday();
  if (tech(scope)) return cardsForTech(tech(scope));
  if (scope === 'styles') { const all = (C.styles || []).flatMap(cardsForStyle);
    return [...all.filter(c => RC[c.id] && RC[c.id][1] <= today), ...shuffle(all.filter(c => !RC[c.id]), seeded('d' + today))].slice(0, 12); }
  const due = Object.entries(RC).filter(([, e]) => e[1] <= today).sort((a, b) => a[1][1] - b[1][1]).map(([id]) => cardById(id)).filter(Boolean);
  const st = new Set(studied());
  const fresh = [...[...st].flatMap(id => cardsForTech(tech(id))),
    ...(C.glossary || []).filter(w => (w.see || []).some(x => st.has(x))).map(wordCard),
    ...(C.troubles || []).filter(tr => (tr.see || []).some(x => st.has(x))).map(troubleCard)].filter(c => c && !RC[c.id]);
  const groups = Object.values(fresh.reduce((g, c) => ((g[c.tid] ||= []).push(c), g), {})), spread = [];
  for (let i = 0; spread.length < fresh.length; i++) groups.forEach(g => g[i] && spread.push(g[i]));
  return [...due, ...spread.slice(0, 8)].slice(0, 20);
}
const RS = { scope: null, queue: [], i: 0, chosen: null, right: 0, seen: new Set(), total: 0 };
window.RS = RS; // the inline "start again" links reset RS.scope, so it must be reachable from onclick
views.rc = scope => {
  if (RS.scope !== scope) Object.assign(RS, { scope, queue: rcSession(scope), i: 0, chosen: null, right: 0, seen: new Set() }, {}), RS.total = RS.queue.length;
  const t = tech(scope), title = t ? t.title : scope === 'styles' ? 'Identify the style' : 'Recall';
  const head = header(title, t ? 'Drill · every card in this guide' : 'Spaced repetition', '#5FE3D6', true);
  const c = RS.queue[RS.i];
  if (!RS.total) return head + `<div class="plate"><div class="eb">All caught up</div><p>Nothing is due. Read, mark or master guides and their cards join your deck.</p></div>`;
  if (!c) { const sc = RS.scope; RS.scope = null;
    return head + `<div class="plate" style="--accent:var(--gold)"><div class="eb" style="--accent:var(--gold)">Session complete</div><h3>${RS.right} of ${RS.total} right first time</h3>
      <p class="muted small">Missed cards come back tomorrow.</p><a class="chip" href="#rc-${esc(sc)}" onclick="RS.scope=null">Go again</a></div>`; }
  const ct = tech(c.tid);
  return head + `<div class="lab pad">Card ${RS.i + 1} of ${RS.queue.length}</div><div class="bar" style="margin:0 16px"><i style="width:${RS.i / RS.queue.length * 100}%"></i></div>
    <div class="plate"><div class="eb">${esc(c.kind)}${ct && c.kind !== 'Bench word' && c.kind !== 'Troubleshoot' ? ' · ' + esc(ct.title) : ''}</div><h3 style="font-size:19px">${esc(c.prompt)}</h3></div>` +
    c.options.map((o, i) => { const st = RS.chosen == null ? '' : o === c.answer ? 'right' : o === RS.chosen ? 'wrong' : 'dim';
      return `<button class="rcopt ${st}" data-rcopt="${i}" ${RS.chosen != null ? 'disabled' : ''}><b>${'ABCD'[i]}</b><span>${esc(o)}</span></button>`; }).join('') +
    (RS.chosen != null ? `<p class="pad" style="color:${RS.chosen === c.answer ? 'var(--mith)' : 'var(--rose)'}">${RS.chosen === c.answer ? 'Right. It sticks harder each time you pull it back out.' : 'Not quite. This card comes round again before you finish.'}</p>
      <div class="tags pad">${ct ? `<a class="chip" href="#t-${ct.id}">Open guide</a>` : ''}${c.sid ? `<a class="chip" href="#st-${c.sid}">Open style</a>` : ''}<button class="chip" data-rcnext>Next ›</button></div>` : '');
};
S.addEventListener('click', ev => {
  const o = ev.target.closest('[data-rcopt]'), n = ev.target.closest('[data-rcnext]');
  if (o && RS.chosen == null) { const c = RS.queue[RS.i]; RS.chosen = c.options[+o.dataset.rcopt]; const ok = RS.chosen === c.answer;
    if (!RS.seen.has(c.id)) { RS.seen.add(c.id); rcAnswer(c.id, ok); if (ok) RS.right++; }
    if (!ok && RS.queue.filter(x => x.id === c.id).length < 2) RS.queue.push(c); route(true); }
  if (n) { RS.chosen = null; RS.i++; route(false); }
});

// ---- Troubleshooter ----
let trQ = '', trArea = '';
const trMatch = (tr, q) => { const w = fold(q).split(/\s+/).filter(Boolean), h = fold([tr.symptom, tr.sign, tr.area, ...tr.causes.flatMap(c => [c.c, c.fix]), ...(tr.prevent || [])].join(' ')); return w.every(x => h.includes(x)); };
views.troubles = () => {
  const areas = [...new Set((C.troubles || []).map(t => t.area))];
  const shown = (C.troubles || []).filter(t => (!trArea || t.area === trArea) && trMatch(t, trQ));
  const groups = shown.reduce((g, t) => ((g[t.area] ||= []).push(t), g), {});
  return header('What went wrong?', `Troubleshooter · ${(C.troubles || []).length} problems`, '#FF9A3D', true) +
    `<input class="field" id="trq" type="search" placeholder="Describe it, e.g. pits, grey, loose, cracked" value="${esc(trQ)}">
    <div class="tags pad">${['', ...areas].map(a => `<button class="tag" style="--c:${a === trArea ? 'var(--ember)' : 'var(--muted)'}" data-trarea="${esc(a)}">${esc(a || 'All')}</button>`).join('')}</div>` +
    (shown.length ? '' : '<p class="empty">Nothing matches. Try one word for what you see.</p>') +
    Object.entries(groups).map(([a, l]) => `<div class="sec" style="--accent:var(--ember)"><div class="eb">${esc(a)} · ${l.length}</div></div>` +
      l.map(t => `<a class="plate" style="--accent:var(--ember)" href="#tr-${t.id}"><h3>${esc(t.symptom)}</h3><div class="muted small">${esc(t.sign)}</div></a>`).join('')).join('');
};
views.tr = id => {
  const t = (C.troubles || []).find(x => x.id === id); if (!t) return views.troubles();
  return header(t.symptom, `Troubleshooter · ${t.area}`, '#FF9A3D', true) +
    `<div class="plate" style="--accent:var(--silver)"><div class="eb" style="--accent:var(--silver)">What you see</div><p>${esc(t.sign)}</p></div>
    <div class="sec" style="--accent:var(--ember)"><div class="eb">Likely causes, most common first</div></div>` +
    t.causes.map((c, i) => `<div class="plate" style="--accent:var(--ember)"><div class="row" style="align-items:flex-start"><h2 style="color:var(--ember);margin:0 12px 0 0">${i + 1}</h2>
      <div class="grow"><p style="margin:0">${esc(c.c)}</p><div class="eb" style="--accent:var(--mith);margin-top:8px">Fix</div><p class="small" style="margin:4px 0 0">${esc(c.fix)}</p></div></div></div>`).join('') +
    (t.prevent?.length ? `<div class="plate" style="--accent:var(--mith)"><div class="eb">Next time</div><ul class="pts" style="--c:var(--mith)">${t.prevent.map(x => `<li data-m="▸">${esc(x)}</li>`).join('')}</ul></div>` : '') +
    `<div class="sec"><div class="eb">Guides that teach the cure</div></div>${(t.see || []).map(tech).filter(Boolean).map(techRow).join('')}`;
};

// ---- Styles atlas ----
const styleRow = s => `<a class="plate" style="--accent:var(--gold)" href="#st-${s.id}"><div class="lab" style="color:var(--gold)">${esc(s.period)} · ${esc(s.region)}</div><h3>${esc(s.name)}</h3>
  <div class="muted small" style="display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden">${esc(s.look)}</div></a>`;
views.styles = () => {
  const order = C.eras.map(e => e.id), list = [...(C.styles || [])].sort((a, b) => order.indexOf(a.era) - order.indexOf(b.era));
  return header('Styles atlas', `${list.length} styles · learn to see them`, '#E8C46A', true) +
    `<a class="plate" style="--accent:var(--mith)" href="#rc-styles" onclick="RS.scope=null"><div class="eb">Train your eye</div><h3>Identify the style ›</h3><div class="lab">Name the style from what you see on the piece</div></a>` +
    list.map(styleRow).join('');
};
views.st = id => {
  const s = (C.styles || []).find(x => x.id === id); if (!s) return views.styles();
  const e = era(s.era);
  return header(s.name, `${s.period} · ${s.region}`, '#E8C46A', true) + `<p class="pad">${esc(s.look)}</p>
    <div class="plate" style="--accent:var(--gold)"><div class="eb" style="--accent:var(--gold)">What to look for</div><ul class="pts" style="--c:var(--gold)">${s.recognise.map(x => `<li data-m="◆">${esc(x)}</li>`).join('')}</ul></div>
    <div class="plate"><div class="eb">Bench note</div><p class="small">${esc(s.note)}</p></div>` +
    (e ? `<a class="plate" style="--accent:var(--gold)" href="#e-${e.id}"><div class="eb" style="--accent:var(--gold)">Age</div><h3>${esc(e.name)} ›</h3></a>` : '') +
    `<div class="sec" style="--accent:var(--gold)"><div class="eb">How it was made</div></div>${s.techniques.map(tech).filter(Boolean).map(techRow).join('')}`;
};

// ---- Glossary ----
let glQ = '';
const termPlate = w => `<div class="plate" style="--accent:var(--silver)"><h3>${esc(w.term)}</h3><p class="small" style="margin:4px 0">${esc(w.def)}</p>
  <div class="tags">${(w.see || []).map(tech).filter(Boolean).map(t => `<a class="tag" style="--c:var(--silver)" href="#t-${t.id}">${esc(t.title)}</a>`).join('')}</div></div>`;
const glSearch = q => { const w = fold(q).split(/\s+/).filter(Boolean); return (C.glossary || []).filter(g => w.every(x => fold(g.term + ' ' + g.def).includes(x))); };
views.glossary = () => header('Glossary', `${(C.glossary || []).length} bench words`, '#D9E2EA', true) +
  `<input class="field" id="glq" type="search" placeholder="Look up a word, e.g. girdle, pickle, sprue" value="${esc(glQ)}"><div id="glres">${glSearch(glQ).map(termPlate).join('')}</div>`;
function termsIn(t) {
  const hay = fold([t.summary, ...t.steps.flatMap(s => [s.t, s.d]), ...(t.specs || []).flat(), ...(t.tools || []), ...(t.materials || []), ...(t.pitfalls || []), ...(t.tips || []), ...(t.safety || []), ...(t.practice || []), ...(t.checks || [])].join('\n'));
  return (C.glossary || []).map(g => { const m = new RegExp(`(?<![\\p{L}\\p{N}])${fold(g.term).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}(?:s|es)?(?![\\p{L}\\p{N}])`, 'u').exec(hay); return m && fold(g.term) !== fold(t.title) ? [m.index, g] : null; })
    .filter(Boolean).sort((a, b) => a[0] - b[0]).map(x => x[1]);
}

// ---- Wire the new screens into the existing ones ----
const plate = (href, accent, eb, title, sub, go) => `<a class="plate" style="--accent:${accent}" href="${href}"${href.startsWith('#rc-') ? ' onclick="RS.scope=null"' : ''}><div class="row"><div class="grow"><div class="eb" style="--accent:${accent}">${eb}</div><h3 style="font-size:19px">${title}</h3><div class="lab">${sub}</div></div><span class="lab" style="color:${accent}">${go}</span></div></a>`;
const _hall = views.hall, _codex = views.codex, _ages = views.ages, _t = views.t, _e = views.e;
views.hall = () => {
  const due = Object.values(RC).filter(e => e[1] <= rcToday()).length;
  const extra = plate('#rc-due', 'var(--mith)', 'Recall · spaced repetition', due ? `${due} card${due > 1 ? 's' : ''} due` : 'Review your deck', `${Object.keys(RC).length} in your deck`, 'Review ›') +
    plate('#troubles', 'var(--ember)', 'Troubleshooter', 'What went wrong?', `${(C.troubles || []).length} bench problems, causes and fixes`, 'Diagnose ›');
  const html = _hall(), at = html.indexOf('<div class="sec">');
  return at < 0 ? html + extra : html.slice(0, at) + extra + html.slice(at);
};
views.codex = () => { const html = _codex(), at = html.indexOf('<a class="plate"');
  const ref = `<div class="sec" style="--accent:var(--silver)"><div class="eb">Reference</div></div><div class="tags pad"><a class="tag" style="--c:var(--silver)" href="#glossary">Glossary · ${(C.glossary || []).length} words</a>
    <a class="tag" style="--c:var(--ember)" href="#troubles">Troubleshooter · ${(C.troubles || []).length}</a><a class="tag" style="--c:var(--gold)" href="#styles">Styles atlas · ${(C.styles || []).length}</a></div>`;
  return at < 0 ? html + ref : html.slice(0, at) + ref + html.slice(at); };
views.ages = () => { const html = _ages(), at = html.indexOf('<div class="tl">');
  const p = plate('#styles', 'var(--gold)', 'Styles atlas', 'Learn to see a style', `${(C.styles || []).length} styles, how to recognise them and how they were made`, 'Open ›');
  return at < 0 ? html + p : html.slice(0, at) + p + html.slice(at); };
views.e = id => { const sts = (C.styles || []).filter(s => s.era === id);
  return _e(id) + (sts.length ? `<div class="sec" style="--accent:var(--gold)"><div class="eb">Styles of this age</div></div>${sts.map(styleRow).join('')}` : ''); };
views.t = id => {
  const t = tech(id), html = _t(id); if (!t) return html;
  const words = termsIn(t), probs = (C.troubles || []).filter(x => (x.see || []).includes(id));
  return html + `<div class="sec"><div class="eb">Drill</div></div><a class="plate" style="--accent:var(--mith)" href="#rc-${id}" onclick="RS.scope=null"><h3>Drill this guide ›</h3><div class="lab">Every spec, temperature and warning as a quiz</div></a>` +
    (probs.length ? `<div class="sec" style="--accent:var(--ember)"><div class="eb">If it goes wrong</div></div><div class="tags pad">${probs.map(p => `<a class="tag" style="--c:var(--ember)" href="#tr-${p.id}">${esc(p.symptom)}</a>`).join('')}</div>` : '') +
    (words.length ? `<div class="sec" style="--accent:var(--silver)"><div class="eb">Words in this guide · tap to define</div></div><div class="tags pad">${words.map(w => `<button class="tag" style="--c:var(--silver)" data-word="${esc(w.term)}">${esc(w.term)}</button>`).join('')}</div><div id="worddef"></div>` : '');
};
S.addEventListener('click', ev => {
  const w = ev.target.closest('[data-word]'), a = ev.target.closest('[data-trarea]');
  if (w) { const g = (C.glossary || []).find(x => x.term === w.dataset.word), box = document.getElementById('worddef'); if (g && box) box.innerHTML = box.dataset.open === g.term ? '' : termPlate(g); if (box) box.dataset.open = box.dataset.open === g.term ? '' : g.term; }
  if (a) { trArea = a.dataset.trarea; route(true); }
});
S.addEventListener('input', ev => {
  if (ev.target.id === 'trq') { trQ = ev.target.value; const pos = ev.target.selectionStart; route(true); const f = document.getElementById('trq'); f.focus(); f.setSelectionRange(pos, pos); }
  if (ev.target.id === 'glq') { glQ = ev.target.value; document.getElementById('glres').innerHTML = glSearch(glQ).map(termPlate).join(''); }
});

// The forge timer bar lives on the phone frame, outside the screen, so its stop button needs its own listener.
document.getElementById('phone').addEventListener('click', ev => { if (ev.target.closest('#forgetimer [data-timerstop]')) stopTimer(false); });
fetch('codex.json').then(r => r.json()).then(data => {
  C = data;
  C.eras.sort((a, b) => a.start - b.start);
  const bi = document.getElementById('buildinfo');
  if (bi && C.build) bi.innerHTML = `<b>${esc(C.build.cycle)}</b><br>${esc(C.build.note)}<br>${C.techniques.length} techniques · ${C.eras.length} ages`;
  route(false);
}).catch(() => { S.innerHTML = '<p class="empty">The codex could not be loaded. Reload the page to try again.</p>'; });
}
