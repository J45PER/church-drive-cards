// The Manager on the site: the sections of the house's Manager dashboard (People, Notifications, Camera links...), built on the integration's
// `church_drive/*` commands the apps use. Home Assistant checks every change is by an administrator.
import { alarmLights, watchSettings } from './alarm-watch.js';
import { approvalsSettings } from './approvals.js';
import { canTick, kindGoesTo, kindGroups, linksOf, modeLabel, name, presenceWord, presetLabel, triggerChoices, validIconName, zoneRows } from './manager-logic.js';

import { chips, h, soft } from './dom.js';
import { toneVars } from '../ui.js';
import { iconNames, iconLibrary, loadIcons } from '../icons.js';
import { OWN_LOGOS } from './own-logos.js';
import { OWN_BADGES, OWN_BASES, noticeIconSvg, parseSpec, specText } from './notice-icon.js';
import { DEFAULT_SLOTS, SLOT_CATALOG, getSlots, resetSlots, setSlots } from './home-slots.js';
const esc = (t) => String(t ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
export { chips, h };

export const BUILT = new Set(['custom:alarm-lights-card', 'custom:watch-settings-card', 'custom:approvals-settings-card', 'custom:notifications-card', 'custom:people-manager-card', 'custom:people-card', 'custom:zone-map-card', 'custom:camera-links-card',
  'custom:icon-styles-card', 'entities', 'heading', 'markdown', 'custom:device-health-card']);

/** The sections of the Manager dashboard: every Section Panel, with its cards (a stack's cards taken out of it). */
export function managerSections(config) {
  const found = [];
  const walk = (n) => { if (Array.isArray(n)) n.forEach(walk); else if (n && typeof n === 'object') { if (n.type === 'custom:section-panel-card') found.push(n); else Object.values(n).forEach(walk); } };
  walk(config?.views);
  const cards = (list) => (Array.isArray(list) ? list : []).flatMap((c) => (['vertical-stack', 'horizontal-stack', 'grid'].includes(c?.type) ? cards(c.cards) : c?.type ? [c] : []));
  return found.map((p) => ({ title: p.title || '', icon: p.icon || null, color: p.color || null, cards: cards(p.cards) })).filter((s) => s.title);
}
export const builtHere = (s) => s.cards.every((c) => BUILT.has(c.type));


async function loadSections(ctx) {
  const config = await ctx.ha.call('lovelace/config', { url_path: 'dashboard-manager' });
  return managerSections(config);
}
async function states(ctx) { return Object.fromEntries((await ctx.ha.call('get_states')).map((e) => [e.entity_id, e])); }

/** How the Manager's sections are grouped on the site (by title); anything new lands under "More". */
export const SETTING_GROUPS = [
  ['People', 'cd:people', ['People', "Who's home"]],
  ['Alerts and cameras', 'cd:bell', ['Notifications', 'Approvals', 'Camera links', 'Alarm lights']],
  ['Places and devices', 'cd:home', ['Locations', 'Watch']],
  ['Tasks', 'cd:checklist', ['To-do settings', 'Automatic to-dos']],
  ['Looks', 'cd:palette', ['Icons']],
];
/** The groups with their sections found in [sections] (Device Health is its own page, so it is left out). */
export function groupSections(sections) {
  const left = sections.filter((s) => s.title !== 'Device Health');
  const used = new Set();
  const groups = SETTING_GROUPS.map(([name, icon, titles]) => ({ name, icon, sections: titles.map((t) => left.find((s) => s.title === t)).filter(Boolean) })).filter((g) => g.sections.length);
  groups.forEach((g) => g.sections.forEach((s) => used.add(s.title)));
  const more = left.filter((s) => !used.has(s.title));
  if (more.length) groups.push({ name: 'More', icon: 'cd:sliders', sections: more });
  return groups;
}

/** Settings: a list of groups down the left (a row of choices on a phone) and the chosen section beside it, one at a time. */
export async function renderManager(el, ctx, helpers, title) {
  el.replaceChildren(h('p', { class: 'note' }, 'Reading the settings from the house…'));
  let sections;
  try { sections = await loadSections(ctx); } catch (e) { el.replaceChildren(h('p', { class: 'err', role: 'alert' }, `Could not read the settings: ${e.message}`)); return; }
  const groups = [...groupSections(sections), { name: 'This website', sections: [{ title: 'Home page', icon: 'cd:home', cards: [{ type: 'church:home-page' }] }] }];
  // Who can use each TV and speaker sits with Locations and Watch.
  const places = groups.find((g) => g.name === 'Places and devices'); const devs = { title: 'Devices', icon: 'cd:television-play', cards: [{ type: 'church:device-access' }] };
  if (places) places.sections.unshift(devs); else groups.splice(groups.length - 1, 0, { name: 'Places and devices', sections: [devs] });
  // Who can turn the heating off sits with the people.
  const heat = { title: 'Heating', icon: 'cd:thermostat', cards: [{ type: 'church:heating-off' }] };
  const folk = groups.find((g) => g.name === 'People'); if (folk) folk.sections.push(heat); else groups.splice(0, 0, { name: 'People', icon: 'cd:people', sections: [heat] });
  const all = groups.flatMap((g) => g.sections);
  const current = all.find((s) => s.title === title) || all[0];
  // The sections are the dock's second bar (as on Design and Clive); the page is the chosen section.
  ctx.setSub?.(`<nav class="subdock" aria-label="Settings sections">${all.map((x) => `<a class="si2${x === current ? ' on' : ''}" href="#manager/${encodeURIComponent(x.title)}">${esc(x.title)}</a>`).join('')}</nav>`);
  const pane = h('div', { class: 'set-pane stack' });
  el.replaceChildren(h('div', { class: 'settings' }, h('div', { class: 'stack' }, h('p', { class: 'sub' }, 'The same settings as the Manager in the Church Drive app and Clive Admin. Changes here are made straight away, as they are there.'), pane)));
  if (!current) { pane.replaceChildren(h('p', { class: 'note' }, 'There are no settings sections in the Manager yet.')); return; }
  for (const card of current.cards) {
    const slot = h('div', { class: 'stack', style: 'gap:12px' }); pane.append(slot);
    const draw = CARDS[card.type];
    if (!draw) { slot.append(card_(h('p', { class: 'title' }, 'Not on the site yet'), soft('This part is in the Church Drive app and Clive Admin for now.'))); continue; }
    try { await draw(slot, ctx, card, helpers); } catch (e) { slot.replaceChildren(h('p', { class: 'err', role: 'alert' }, `${presetLabel(card.type.split(':').pop())} could not load: ${e.message}`)); }
  }
}

const card_ = (...kids) => h('article', { class: 'card plain' }, ...kids);
/** A person's card in their own palette (person_jamie and so on), as the apps draw them; the neutral palette for anyone without one. */
// The one device that says where a person is: a drop-down of their Church Drive app phones (the Home Assistant app is never used, and is not shown).
const mainDevice = (p, send) => {
  const own = (p.phones || []).filter((ph) => ph.own_app);
  if (!own.length) return soft(`No Church Drive app yet. A phone joins by itself when ${p.first} signs in to the Church Drive app.`);
  return h('select', { class: 'field', 'aria-label': `Main device for ${p.first}`, onchange: (e) => e.target.value && send('church_drive/people/main_phone', { person: p.entity_id, service: e.target.value, on: true }) },
    [p.main ? null : h('option', { value: '', selected: true }, 'Choose the main device'), ...own.map((ph) => h('option', { value: ph.service, selected: ph.service === p.main }, ph.name))]);
};

const personCard = (ctx, p, ...kids) => h('article', { class: 'tcard glow', style: toneVars(ctx, `person_${String(p.first || p.name || '').toLowerCase().replace(/[^a-z0-9]+/g, '_')}`) }, ...kids);
const group = (titleText, ...kids) => card_(h('h3', { class: 'title' }, titleText), ...kids);

/** Draws a card from a command's answer, and again after each change it sends. */
async function live(slot, ctx, command, build, extra = {}) {
  const load = async () => build(await ctx.ha.call(command, extra), send, load);
  const send = async (type, params) => { try { await ctx.ha.call(type, params); } catch (e) { slot.prepend(h('p', { class: 'err', role: 'alert' }, e.message)); return; } slot.replaceChildren(...await load()); };
  slot.replaceChildren(...await load());
}

// ---- Notifications, People

/** What is being changed in the Notification icons table, kept while the card redraws: kind -> {base, badge, off}. */
const iconDrafts = new Map();
const noticeLib = () => ({ icons: iconLibrary().icons, octopus: OWN_LOGOS.octopusenergy });

/** Every notification kind with the icon it carries; a change is saved with its button and goes out with the next notice. */
function noticeIconsGroup(kinds, send) {
  const lib = noticeLib(); const names = iconNames().map((n) => n.slice(3));
  const opt = (v, label, cur) => h('option', { value: v, selected: v === cur }, label);
  return group('Notification icons', soft('The picture each notification carries in the app. Save sends it: the next notification of that kind uses it. An icon can have a badge bottom-right, or the off slash.'),
    h('div', { class: 'matrix-wrap' }, h('table', { class: 'matrix' }, h('thead', {}, h('tr', {}, h('th', { scope: 'col' }, 'Notification'), h('th', { scope: 'col' }, 'Icon'), h('th', { scope: 'col' }, 'Base'), h('th', { scope: 'col' }, 'Badge'), h('th', { scope: 'col' }, 'Off'), h('th', { scope: 'col' }, ''))),
      h('tbody', {}, kinds.filter((k) => k.icon !== undefined).map((kind) => {
        const saved = parseSpec(kind.icon) || { base: '', badge: null, off: false };
        const draft = iconDrafts.get(kind.key) || saved; const spec = specText(draft);
        const preview = h('span', { class: 'nicon' }); preview.innerHTML = noticeIconSvg(spec, lib, 32);
        const set = (patch) => { const next = { ...draft, ...patch }; if (next.badge) next.off = false; iconDrafts.set(kind.key, next); const sp = specText(next); preview.innerHTML = noticeIconSvg(sp, lib, 32); saveBtn.disabled = sp === specText(saved); };
        const saveBtn = h('button', { class: 'btn', type: 'button', disabled: spec === specText(saved), onclick: async () => { iconDrafts.delete(kind.key); await send('church_drive/people/icon', { kind: kind.key, icon: specText(draft) }); } }, 'Save');
        return h('tr', {}, h('th', { scope: 'row' }, h('span', { class: 'row-title' }, kind.name), kind.icon_follows && !kind.icon_chosen ? h('span', { class: 'sub' }, 'Follows the notice') : null),
          h('td', {}, preview),
          h('td', {}, h('select', { class: 'field', 'aria-label': `${kind.name} icon`, onchange: (e) => set({ base: e.target.value }) }, [...OWN_BASES, ...names].map((n) => opt(n, n, draft.base)))),
          h('td', {}, h('select', { class: 'field', 'aria-label': `${kind.name} badge`, onchange: (e) => set({ badge: e.target.value || null }) }, [opt('', 'No badge', draft.badge || ''), ...[...OWN_BADGES, ...names].map((n) => opt(n, n, draft.badge || ''))])),
          h('td', {}, h('input', { type: 'checkbox', 'aria-label': `${kind.name} off slash`, checked: !!draft.off, disabled: !!draft.badge, onchange: (e) => set({ off: e.target.checked }) })),
          h('td', {}, saveBtn, ' ', kind.icon_chosen ? h('button', { class: 'btn quiet', type: 'button', onclick: async () => { iconDrafts.delete(kind.key); await send('church_drive/people/icon', { kind: kind.key, icon: '' }); } }, 'Built-in') : null));
      })))));
}

const CARDS = {
  // Who sees the Off button on a thermostat Clive looks after (administrators always do), and why people changed it by hand.
  'church:heating-off': async (slot, ctx) => {
    const draw = async () => {
      let d;
      try { d = await ctx.ha.call('church_drive/heating_guard'); } catch (e) { slot.replaceChildren(group('Heating', h('p', { class: 'err', role: 'alert' }, `Could not read it: ${e.message}`))); return; }
      const set = async (person, allowed) => { try { await ctx.ha.call('church_drive/heating_guard/set_off', { person, allowed }); } catch (e) { slot.prepend(h('p', { class: 'err', role: 'alert' }, e.message)); return; } draw(); };
      const people = d.people || [], others = people.filter((p) => !p.admin);
      const words = { too_cold: 'too cold', too_hot: 'too hot', just_checking: 'just checking' };
      const when = (ts) => new Date(ts * 1000).toLocaleString('en-GB', { weekday: 'short', hour: '2-digit', minute: '2-digit' });
      slot.replaceChildren(
        group('Who can turn the heating off', soft('Administrators always can. Anyone else can be switched off here: their Off button is hidden in the app and on the dashboard, and changing the target or the mode asks them first. This is for people who turn the heating off at night by mistake.'),
          others.length ? others.map((p) => h('div', { class: 'kind' }, h('p', { class: 'row-title' }, p.name || p.person, h('span', { class: 'sub' }, p.can_turn_off ? '' : ' · Off button hidden')),
            chips([['Can turn heating off', p.can_turn_off, () => set(p.person, !p.can_turn_off)]]))) : soft('There is nobody but administrators yet.')),
        group('Why it was changed by hand', soft('What people said when they were asked. Just checking means they changed nothing.'),
          (d.log || []).length ? (d.log || []).slice(0, 12).map((l) => h('p', { class: 'row-title' }, `${l.who || 'Someone'} · ${l.zone} · ${words[l.reason] || l.reason}`, h('span', { class: 'sub' }, ` · ${when(l.ts)}`))) : soft('Nobody has been asked yet.')));
    };
    await draw();
  },

  // Who can use each TV and speaker: administrators always, and the people it is given to. A TV or speaker nobody has been given to is for administrators only.
  'church:device-access': async (slot, ctx) => {
    const draw = async () => {
      const st = await states(ctx), sensor = st['sensor.church_drive_people'], people = sensor?.attributes?.people || [], map = sensor?.attributes?.access || {};
      const admins = people.filter((p) => p.admin), others = people.filter((p) => !p.admin);
      const players = Object.values(st).filter((e) => e.entity_id.startsWith('media_player.')).sort((a, b) => name(a).localeCompare(name(b)));
      const give = async (entity, list) => { try { await ctx.ha.call('church_drive/people/access', { key: entity, people: list }); } catch (e) { slot.prepend(h('p', { class: 'err', role: 'alert' }, e.message)); return; } draw(); };
      slot.replaceChildren(group('TVs and speakers', soft(`Administrators see every TV and speaker${admins.length ? ` (${admins.map((p) => p.first || p.name).join(', ')})` : ''}. Anyone else sees only the ones given to them; one nobody has been given to is for administrators only, in the apps, on the dashboards and when asking Clive.`),
        players.length ? players.map((e) => {
          const given = (map[e.entity_id] || []).filter((id) => !admins.some((a) => a.entity_id === id));
          return h('div', { class: 'kind' }, h('p', { class: 'row-title' }, name(e), h('span', { class: 'sub' }, given.length ? '' : ' · Only administrators')),
            others.length ? chips(others.map((p) => [p.first || p.name, given.includes(p.entity_id), () => give(e.entity_id, given.includes(p.entity_id) ? given.filter((id) => id !== p.entity_id) : [...given, p.entity_id])])) : soft('There is nobody but administrators yet.'));
        }) : soft('No TVs or speakers found in the house.')));
    };
    await draw();
  },

  // The four status tiles at the top of Home: pick what each shows (kept in this browser).
  'church:home-page': async (slot) => {
    const draw = () => {
      const now = getSlots();
      const opts = (cur) => ['Control panel', 'Clive'].map((g) => h('optgroup', { label: g }, SLOT_CATALOG.filter((c) => c.group === g).map((c) => h('option', { value: c.id, selected: c.id === cur }, c.label))));
      slot.replaceChildren(group('Home page', soft('Choose what the four status tiles at the top of Home show. Each reads from the house. The choice is kept in this browser.'),
        h('div', { class: 'grid' }, now.map((id, i) => h('label', { class: 'kind' }, h('span', { class: 'row-title' }, `Tile ${i + 1}`),
          h('select', { class: 'field', 'aria-label': `Tile ${i + 1}`, onchange: (e) => { const next = [...now]; next[i] = e.target.value; setSlots(next); draw(); } }, opts(id))))),
        h('div', { class: 'chips' }, h('button', { class: 'btn quiet', type: 'button', disabled: now.join() === DEFAULT_SLOTS.join(), onclick: () => { resetSlots(); draw(); } }, 'Back to the usual four'))));
    };
    draw();
  },

  'custom:notifications-card': (slot, ctx) => live(slot, ctx, 'church_drive/people', async (d, send) => {
    await loadIcons();
    const people = d.people || [];
    const cell = (on, click, label, disabled) => h('button', { type: 'button', class: 'cell', 'aria-pressed': String(on), 'aria-label': label, disabled, onclick: click }, on ? '✓' : '');
    const head = h('tr', {}, h('th', { scope: 'col' }, ''), h('th', { scope: 'col' }, 'Everyone'), people.map((p) => h('th', { scope: 'col' }, p.first || p.name)));
    const tables = kindGroups(d.kinds).map(([g, kinds]) => group(g, h('div', { class: 'matrix-wrap' }, h('table', { class: 'matrix' }, h('thead', {}, head.cloneNode(true)),
      h('tbody', {}, kinds.map((kind) => {
        const everyone = !!kind.all;
        return h('tr', {}, h('th', { scope: 'row' }, h('span', { class: 'row-title' }, kind.name + (kind.critical ? ' ⚠' : '')), kind.note ? h('span', { class: 'sub' }, kind.note) : null),
          kind.available === false ? h('td', { colspan: people.length + 1, class: 'sub' }, 'Waiting for its devices to be set up')
            : [h('td', {}, cell(everyone, () => send('church_drive/people/assign', { kind: kind.key, on: !everyone }), `${kind.name} to everyone`)),
              ...people.map((p) => h('td', {}, canTick(kind, p) ? cell(kindGoesTo(kind, p.entity_id), () => send('church_drive/people/assign', { kind: kind.key, person: p.entity_id, on: !kindGoesTo(kind, p.entity_id) }), `${kind.name} to ${p.first || p.name}`, everyone) : h('span', { class: 'sub' }, '–')))]);
      }))))));
    return [...tables, noticeIconsGroup(d.kinds || [], send)];
  }),

  'custom:people-manager-card': async (slot, ctx) => {
    const st = await states(ctx);
    const zones = Object.values(st).filter((e) => e.entity_id.startsWith('zone.') && e.entity_id !== 'zone.home').sort((a, b) => name(a).localeCompare(name(b)));
    const editing = {};
    await live(slot, ctx, 'church_drive/people', (d, send, reload) => {
      const people = d.people || []; const kinds = d.kinds || [];
      const out = people.map((p) => {
        const id = p.entity_id; const places = (p.places || []).map((x) => [x.zone, x.name]);
        const kindChips = (list) => chips(list.filter((k) => k.available !== false && canTick(k, p)).map((k) => [k.name, kindGoesTo(k, id), () => send('church_drive/people/assign', { kind: k.key, person: id, on: !kindGoesTo(k, id) })]));
        const todoGroups = new Set(['To-dos', 'House jobs']);
        const alerts = kinds.filter((k) => !(k.group === 'People' && String(k.key).startsWith('arrivals:')) && !todoGroups.has(k.group));
        const arrivals = kinds.find((k) => k.key === `arrivals:${id}`); const others = people.filter((o) => o.entity_id !== id);
        const draft = editing[id];
        return personCard(ctx, p,
          h('div', { class: 'row' }, h('h3', { class: 'title', style: 'margin:0;flex:1' }, p.name), h('span', { class: 'tag' }, presenceWord(p.home, p.place, p.zone))),
          h('p', { class: 'label' }, 'Main device (where they are)'),
          mainDevice(p, send),
          h('p', { class: 'label' }, 'Places'),
          !draft ? [places.length ? places.map(([z, n]) => h('p', {}, `${name(st[z]) || z} · ${n}`)) : soft(`Home is automatic. Add the places ${p.first} goes to.`),
            chips([['Edit places', false, () => { editing[id] = places; reload().then((n) => slot.replaceChildren(...n)); }]])]
            : [draft.map(([z, n], i) => h('div', { class: 'row' }, h('label', { style: 'flex:1' }, name(st[z]) || z,
              h('input', { class: 'field', value: n, 'aria-label': `${name(st[z]) || z}, called`, oninput: (e) => { draft[i][1] = e.target.value; } })),
              h('button', { class: 'btn quiet', type: 'button', 'aria-label': 'Take this place out', onclick: () => { draft.splice(i, 1); reload().then((x) => slot.replaceChildren(...x)); } }, '−'))),
              zones.filter((z) => !draft.some(([zz]) => zz === z.entity_id)).length ? [h('p', { class: 'label' }, 'Add a place'), chips(zones.filter((z) => !draft.some(([zz]) => zz === z.entity_id)).map((z) => [name(z), false, () => { draft.push([z.entity_id, name(z)]); reload().then((x) => slot.replaceChildren(...x)); }]))] : null,
              chips([['Save', true, () => { const list = draft.map(([zone, n]) => ({ zone, name: n.trim() })); delete editing[id]; send('church_drive/people/places', { person: id, places: list }); }],
                ['Cancel', false, () => { delete editing[id]; reload().then((x) => slot.replaceChildren(...x)); }]])],
          kindGroups(alerts).map(([g, list]) => [h('p', { class: 'label' }, g === 'Alerts' ? 'Alerts' : `Alerts · ${g}`), kindChips(list)]),
          kinds.some((k) => todoGroups.has(k.group)) ? [h('p', { class: 'label' }, 'To-dos'), kindChips(kinds.filter((k) => todoGroups.has(k.group)))] : null,
          arrivals && others.length ? [h('p', { class: 'label' }, `Told when ${p.first} gets home or leaves`),
            chips(others.map((o) => [o.first || o.name, kindGoesTo(arrivals, o.entity_id), () => send('church_drive/people/assign', { kind: `arrivals:${id}`, person: o.entity_id, on: !kindGoesTo(arrivals, o.entity_id) })]))] : null,
          h('p', { class: 'sub' }, 'Cars and pictures are changed in the Church Drive app and in Home Assistant for now.'));
      });
      return [h('div', { class: 'grid' }, out)];
    });
  },

  'custom:people-card': async (slot, ctx) => {
    const st = await states(ctx);
    const people = Object.values(st).filter((e) => e.entity_id.startsWith('person.')).sort((a, b) => name(a).localeCompare(name(b)));
    slot.replaceChildren(card_(people.length ? people.map((p) => h('div', { class: 'row' }, h('span', { style: 'flex:1' }, name(p)), h('span', { class: 'tag' }, presenceWord(p.state)))) : soft('No people yet.')));
  },

  'custom:zone-map-card': async (slot, ctx) => {
    const rows = zoneRows(await states(ctx));
    slot.replaceChildren(card_(rows.length ? rows.map((z) => h('div', { class: 'kind' }, h('p', { class: 'row-title' }, z.name),
      soft([z.radius != null ? `${z.radius} m across` : null, z.people.length ? z.people.join(', ') : null].filter(Boolean).join(' · ') || ' '))) : soft('No zones yet.'),
    h('a', { class: 'btn quiet', href: `${ctx.house}/config/zone`, target: '_blank', rel: 'noopener' }, 'Edit zones on the map in Home Assistant')));
  },

  // ---- Camera links

  'custom:camera-links-card': async (slot, ctx) => {
    const st = await states(ctx); let mode = null;
    await live(slot, ctx, 'church_drive/camera/links', (d, send, reload) => {
      const cameras = (d.cameras || []).map((c) => [c.base, c.name]); const modes = d.modes || ['disarmed', 'home', 'away'];
      mode = modes.includes(mode) ? mode : (modes.includes(d.mode) ? d.mode : modes[0]);
      const set = (trigger, cams, secs) => send('church_drive/camera/links/set', cams ? { mode, trigger, cams, secs } : { mode, trigger });
      const links = linksOf(d.links, mode); const free = triggerChoices(st, new Set(links.map((l) => l.trigger)));
      const cooldown = d.cooldown ?? 120;
      return [
        group('Alarm mode', chips(modes.map((m) => [modeLabel(m) + (m === d.mode ? ' (now)' : ''), m === mode, () => { mode = m; reload().then((x) => slot.replaceChildren(...x)); }])), soft(`Choose what records in ${modeLabel(mode)}.`)),
        ...links.map((l) => group(name(st[l.trigger]) || l.trigger,
          chips(cameras.map(([base, n]) => [n, l.cams.includes(base), () => set(l.trigger, l.cams.includes(base) ? l.cams.filter((c) => c !== base) : [...l.cams, base], l.secs)])),
          h('div', { class: 'row' }, h('span', { style: 'flex:1' }, 'Records for'), h('button', { class: 'btn quiet', type: 'button', 'aria-label': 'Shorter', onclick: () => set(l.trigger, l.cams, Math.max(5, l.secs - 5)) }, '−'),
            h('span', {}, `${l.secs} s`), h('button', { class: 'btn quiet', type: 'button', 'aria-label': 'Longer', onclick: () => set(l.trigger, l.cams, Math.min(120, l.secs + 5)) }, '+')),
          chips([[`Take out of ${modeLabel(mode)}`, false, () => set(l.trigger)]]))),
        free.length && cameras.length ? group('Add a trigger', chips(free.slice(0, 40).map((e) => [name(e), false, () => set(e.entity_id, [cameras[0][0]], 30)]))) : null,
        group('Wait between recordings', soft("A camera won't record again for this long"), h('div', { class: 'row' }, h('span', { style: 'flex:1' }, `${cooldown} s`),
          h('button', { class: 'btn quiet', type: 'button', 'aria-label': 'Shorter', onclick: () => send('church_drive/camera/settings', { cooldown: Math.max(30, cooldown - 30) }) }, '−'),
          h('button', { class: 'btn quiet', type: 'button', 'aria-label': 'Longer', onclick: () => send('church_drive/camera/settings', { cooldown: Math.min(3600, cooldown + 30) }) }, '+'))),
      ].filter(Boolean);
    });
  },

  // ---- Icons

  'custom:icon-styles-card': async (slot, ctx) => {
    let open = null, text = '';
    await live(slot, ctx, 'church_drive/icons', (d, send, reload) => {
      const icons = d.icons || {}; const defaults = d.defaults || {}; const names = d.groups || {};
      const redraw = () => reload().then((x) => slot.replaceChildren(...x));
      return Object.entries(icons).map(([g, slots]) => group(names[g] || presetLabel(g), Object.entries(slots).map(([key, icon]) => {
        const isOpen = open && open[0] === g && open[1] === key;
        return h('div', { class: 'kind' }, h('div', { class: 'row' }, h('div', { style: 'flex:1' }, h('p', { class: 'row-title' }, presetLabel(key)), h('p', { class: 'sub' }, icon)),
          h('button', { class: 'btn quiet', type: 'button', onclick: () => { open = isOpen ? null : [g, key]; text = icon; redraw(); } }, isOpen ? 'Close' : 'Change')),
          isOpen ? [h('input', { class: 'field', value: text, placeholder: 'Icon, like mdi:fan', 'aria-label': 'Icon, like mdi:fan', oninput: (e) => { text = e.target.value; e.target.setAttribute('aria-invalid', String(!validIconName(text))); } }),
            chips([['Save', true, () => { if (validIconName(text)) { open = null; send('church_drive/icons/set', { group: g, key, icon: text.trim() }); } }],
              ['Built-in', false, () => { open = null; send('church_drive/icons/set', { group: g, key }); }]]), soft(`Built-in is ${defaults[g]?.[key] ?? ''}`)] : null);
      })));
    });
  },

  // ---- Settings, headings, text

  entities: async (slot, ctx, card) => {
    const st = await states(ctx);
    const rows = (card.entities || []).map((x) => (typeof x === 'string' ? { entity: x } : x));
    const call = async (domain, service, entity_id, data) => { try { await ctx.ha.call('call_service', { domain, service, service_data: data, target: { entity_id } }); } catch (e) { slot.prepend(h('p', { class: 'err', role: 'alert' }, e.message)); } };
    slot.replaceChildren(card_(rows.map((r) => {
      const e = st[r.entity]; if (!e) return null; const label = r.name || name(e); const id = e.entity_id;
      let control;
      if (id.startsWith('input_select.') || id.startsWith('select.')) control = h('select', { class: 'field', 'aria-label': label, onchange: (ev) => call(id.split('.')[0], 'select_option', id, { option: ev.target.value }) }, (e.attributes.options || []).map((o) => h('option', { selected: o === e.state }, o)));
      else if (id.startsWith('input_number.')) control = h('input', { class: 'field', type: 'number', min: e.attributes.min, max: e.attributes.max, step: e.attributes.step || 1, value: e.state, 'aria-label': label, onchange: (ev) => call('input_number', 'set_value', id, { value: Number(ev.target.value) }) });
      else if (id.startsWith('input_datetime.') && e.attributes.has_time && !e.attributes.has_date) control = h('input', { class: 'field', type: 'time', value: String(e.state).slice(0, 5), 'aria-label': label, onchange: (ev) => call('input_datetime', 'set_datetime', id, { time: `${ev.target.value}:00` }) });
      else if (id.startsWith('input_boolean.') || id.startsWith('switch.')) control = chips([[e.state === 'on' ? 'On' : 'Off', e.state === 'on', () => call(id.split('.')[0], 'toggle', id).then(() => { e.state = e.state === 'on' ? 'off' : 'on'; CARDS.entities(slot, ctx, card); })]]);
      else control = h('span', {}, `${e.state}${e.attributes.unit_of_measurement ? ` ${e.attributes.unit_of_measurement}` : ''}`);
      return h('div', { class: 'row setting' }, h('span', { style: 'flex:1' }, label), control);
    })));
  },

  'custom:alarm-lights-card': alarmLights,
  'custom:watch-settings-card': watchSettings,
  'custom:approvals-settings-card': approvalsSettings,

  heading: async (slot, ctx, card) => { slot.replaceChildren(h('h3', { class: 'head-sub' }, card.heading || card.title || '')); },
  markdown: async (slot, ctx, card) => { slot.replaceChildren(h('p', { class: 'note' }, String(card.content || '').replace(/\*\*|__|`/g, ''))); },

  'custom:device-health-card': async (slot, ctx, card, helpers) => {
    slot.replaceChildren(card_(h('p', { class: 'title' }, 'Watched devices'), soft('Batteries, filters and devices that stopped answering.')));
  },
};

export const renderManagerSection = (el, ctx, helpers, title) => renderManager(el, ctx, helpers, title);
