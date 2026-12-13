// Modules and impact: the independent parts with the version each is on now, and what a change to each reaches (modules-logic.js).
import { esc } from '../ui.js';
import { MODULES, IMPACT, IMPACT_WORDS } from './modules-logic.js';
import { readVersions, trackVersions, prettyVersion } from './versions.js';

export function renderModules(el, ctx) {
  const draw = (v = {}) => {
    const card = (m) => `<article class="card mod"><div class="nh"><h3>${esc(m.name)}</h3><span class="pill info">${esc(m.key ? (m.key === 'manager' ? prettyVersion(v[m.key]) : v[m.key]) || '–' : m.version)}</span></div>${m.lines.map((l) => `<div class="sub">${esc(l)}</div>`).join('')}</article>`;
    el.innerHTML = `<div class="stack"><p class="lead">What each part is, and what a change reaches. The more that sits in the green rows, the fewer app updates you ever need.</p>
      <div class="modgrid">${MODULES.map(card).join('')}</div>
      <article class="card plain"><h3>If you change…</h3><p class="sub">Green changes go live in Home Assistant and the apps pick them up themselves. Amber ones need that app's own update.</p>
      ${IMPACT.map(([what, where, reach, kind]) => `<div class="nrow mrow"><div class="w"><b>${esc(what)}</b><br><span class="sub">${esc(where)} · ${esc(reach)}</span></div><span class="pill ${IMPACT_WORDS[kind][1]}">${IMPACT_WORDS[kind][0]}</span></div>`).join('')}</article></div>`;
  };
  draw();
  readVersions(ctx).then((rows) => { const t = trackVersions(rows); if (el.isConnected) draw({ ha: t.ha, manager: rows.find((r) => r.track === 'manager')?.version, ...t.byApp }); }).catch(() => {});
}
