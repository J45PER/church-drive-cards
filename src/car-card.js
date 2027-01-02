// Car Card: a card for each car (folded to start with), from the car's own
// integration (Vauxhall/Peugeot/… via Stellantis Vehicles, VW group via VW Group
// Connect), wherever it's charging. Whose car is whose is set in Manager ›
// People (kept by the Church Drive integration): with "Only my cars" on, each
// person sees just theirs (a car nobody has is everyone's), and the card hides
// itself for someone with none.
//
// Some cars (Stellantis) only send new figures when something happens, so a
// charging car can show the same % for hours: past 20 minutes the card says
// when the figures are from, and Refresh presses the car's own wake-up button
// (asks it to send them now).

import { createFormEditor } from './form-editor.js';
import { iconHtml, hydrateIcons, iconLabel } from './icons.js';
import { batteryColour, levelColour, CAR_ITEMS, carItems, carView, carShortName, commandPhase, PHASE_WORDS } from './car-view.js';
import { clive } from './clive-colours.js';
import { SUFFIX, LABEL } from './suffix.js';
import { octopusCar } from './car-octopus.js';
import logos from '../design/clive/logos.json';
import { kitNum, kitEsc } from './card-kit.js';

// Octopus's Intelligent device (a car it controls, such as the ID.5) is a car too: it gives the battery % and its charging plan,
// but not the plug, range or place, so those come from the Zappi when this car is the Primary one on it (see car-octopus.js).
export const CAR_PLATFORMS = ['stellantis_vehicles', 'vag_connect', 'volkswagencarnet', 'volkswagen_we_connect_id', 'octopus_energy'];
const CAR_TEAL = 'var(--car-color, ' + clive('car') + ')'; // follows the live Car palette
const CAR_GROUND = 'color-mix(in srgb, ' + CAR_TEAL + ' 24%, #10181c)'; // the apps' car card ground

// Every car: { device, name, ids } (one per device with a battery %).
export function carDevices(hass) {
  if (!hass) return [];
  const devs = {};
  Object.values(hass.entities || {}).forEach((e) => {
    if (!CAR_PLATFORMS.includes(e.platform) || !e.device_id || e.hidden) return;
    (devs[e.device_id] = devs[e.device_id] || []).push(e.entity_id);
  });
  return Object.entries(devs)
    .map(([device, ids]) => {
      const d = (hass.devices || {})[device] || {};
      return { device, name: d.name_by_user || d.name || 'Car', ids };
    })
    .filter((c) => carEntities(hass, c.ids).battery);
}

const STALE_MS = 20 * 60000;

// When a car's figures are from: the integration's own "Last updated" time if
// it gives one (Stellantis: when the car last sent them), else the state's.
export function carAsOf(st) {
  if (!st) return null;
  const a = st.attributes || {};
  const raw = a['Last updated'] || a.last_updated || a.updated_at || a.last_update || st.last_changed;
  const t = Date.parse(raw);
  return Number.isFinite(t) ? t : null;
}

// "20:41", or "Sat 20:41" when it's not today.
export function carTime(t, now = Date.now()) {
  const d = new Date(t);
  const hm = d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' });
  return new Date(now).toDateString() === d.toDateString() ? hm : `${d.toLocaleDateString([], { weekday: 'short' })} ${hm}`;
}

// "25m ago", "23h ago", "2d ago".
export function carAgo(t, now = Date.now()) {
  const m = Math.max(0, Math.round((now - t) / 60000));
  if (m < 60) return `${m}m ago`;
  if (m < 1440) return `${Math.floor(m / 60)}h ago`;
  return `${Math.floor(m / 1440)}d ago`;
}

// A car's entities, from its entity ids.
export function carEntities(hass, ids) {
  const st = (id) => (id && hass.states[id]) || null;
  const pick = (dom, re, skip) => ids.find((id) => id.startsWith(`${dom}.`) && re.test(id) && !(skip && skip.test(id)) && st(id)) || '';
  return {
    battery:
      ids.find((id) => id.startsWith('sensor.') && st(id) && st(id).attributes.device_class === 'battery' && st(id).attributes.unit_of_measurement === '%' && !/_(service|12v|aux|soh|key)/i.test(id)) || '',
    range: pick('sensor', /(electric_|battery_)?range$/, /fuel|combustion|total/),
    fuel: pick('sensor', /_fuel(_level)?$/),
    fuelRange: pick('sensor', /fuel_range$|combustion_range$/),
    plugged: pick('binary_sensor', /plug/, /lock/),
    charging: pick('binary_sensor', /charging$/),
    end: pick('sensor', /charging_end|charge_end|charging_time_left|remaining_charging/),
    tracker: pick('device_tracker', /./),
    wake: pick('button', /wake_?up$/),
    dispatch: pick('binary_sensor', /intelligent_dispatching$/),
  };
}

// The makers' badges the apps show (Vauxhall from the served logos; Volkswagen's from Simple Icons, which the apps carry).
const BADGES = { vauxhall: logos.own.vauxhall, volkswagen: 'M12 0C5.36 0 0 5.36 0 12S5.36 24 12 24 24 18.64 24 12 18.64 0 12 0M12 1.41C13.2 1.41 14.36 1.63 15.43 2L12.13 9.13C12.09 9.17 12.09 9.26 12 9.26S11.91 9.17 11.87 9.13L8.57 2C9.64 1.63 10.8 1.42 12 1.42M6.9 2.74L10.72 10.97C10.8 11.14 10.89 11.19 11 11.19H13C13.12 11.19 13.2 11.14 13.29 10.97L17.06 2.74C18.64 3.64 20 4.93 20.96 6.47L15.6 16.84C15.56 16.93 15.5 16.97 15.47 16.97C15.39 16.97 15.39 16.89 15.34 16.84L13.29 12.3C13.2 12.13 13.12 12.09 13 12.09H11C10.89 12.09 10.8 12.13 10.71 12.3L8.66 16.84C8.61 16.89 8.62 16.97 8.53 16.97C8.44 16.97 8.44 16.89 8.4 16.84L3 6.47C3.94 4.93 5.32 3.64 6.9 2.74M2.06 8.53L8.23 20.53C8.31 20.7 8.4 20.83 8.62 20.83C8.83 20.83 8.91 20.7 9 20.53L11.87 14.14C11.91 14.06 11.96 14 12 14C12.09 14 12.09 14.1 12.13 14.14L15.04 20.53C15.13 20.7 15.21 20.83 15.43 20.83C15.64 20.83 15.73 20.7 15.81 20.53L22 8.53C22.37 9.6 22.59 10.76 22.59 12C22.54 17.79 17.79 22.59 12 22.59C6.21 22.59 1.46 17.79 1.46 12C1.46 10.8 1.67 9.65 2.06 8.53Z' };

function badge(make) {
  const first = String(make || '').trim().split(' ')[0].toLowerCase();
  const path = BADGES[logos.car_makes[first] ? logos.car_makes[first].toLowerCase() : first];
  return path ? `<svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path fill-rule="evenodd" d="${path}"/></svg>` : iconHtml('cd:car', { size: '22px' });
}

const DEMO_CARS = [
  { device: 'demo-hybrid', name: 'Hybrid', make: 'car', battery: 85, range: '16 mi', fuel: 80, fuelRange: '348 mi', plugged: false, charging: false, end: '', where: 'Home', doorsOpen: '', boot: false, precon: false, trip: '5.2 mi', v12: 15, ids: { precon: 'demo', preconStart: 'demo', preconStop: 'demo', lock: 'demo', unlock: 'demo', lights: 'demo', horn: 'demo' } },
  { device: 'demo-electric', name: 'Electric car', make: 'car', battery: 62, plugged: true, charging: false, end: '', where: '', target: 80, ready: '06:00', ids: { target: 'demo', ready: 'demo' } },
];

// The rest of what a car can say and do, from its entity ids.
export function carExtras(hass, ids) {
  const has = (id) => !!hass.states[id];
  const end = (dom, re, skip) => ids.find((id) => id.startsWith(`${dom}.`) && re.test(id) && !(skip && skip.test(id)) && has(id)) || '';
  return {
    doors: end('binary_sensor', /_doors$/),
    driver: end('binary_sensor', /_driver_door$/),
    passenger: end('binary_sensor', /_passenger_door$/),
    rearLeft: end('binary_sensor', /_rear_left_door$/),
    rearRight: end('binary_sensor', /_rear_right_door$/),
    boot: end('binary_sensor', /_(trunk|boot)$/),
    command: end('sensor', /_command_status$/),
    precon: end('binary_sensor', /_preconditioning$/),
    preconStart: end('button', /_preconditioning_start$/),
    preconStop: end('button', /_preconditioning_stop$/),
    lock: end('button', /_doors_lock$/),
    unlock: end('button', /_doors_unlock$/),
    lights: end('button', /_lights$/),
    horn: end('button', /_horn$/),
    trip: end('sensor', /_last_trip$/),
    v12: end('sensor', /_service_battery$/),
    target: end('number', /_intelligent_charge_target$/),
    ready: end('select', /_intelligent_target_time$/),
  };
}

const known = (st) => (st && !['unknown', 'unavailable', ''].includes(st.state) ? st : null);

export const CarCardEditor = createFormEditor({
  schema: (config) => [
    { name: 'title', selector: { text: {} } },
    ...(config.demo
      ? []
      : [
          { name: 'only_mine', selector: { boolean: {} }, default: true },
          {
            name: 'cars',
            selector: {
              object: {
                multiple: true,
                label_field: 'name',
                fields: {
                  device: { label: 'Car', required: true, selector: { device: { filter: CAR_PLATFORMS.map((integration) => ({ integration })) } } },
                  name: { label: 'Name (optional)', selector: { text: {} } },
                },
              },
            },
          },
        ]),
    { name: 'demo', selector: { boolean: {} } },
  ],
  labels: {
    title: 'Title (optional)',
    only_mine: 'Only show the signed-in person their own cars',
    cars: 'Cars to show (empty for every car)',
    demo: 'Show pretend cars (for Design Presets)',
  },
  helpers: {
    cars: "Cars come from their own integrations (Stellantis Vehicles for Vauxhall, VW Group Connect for VW). Whose car is whose is set in Manager › People.",
  },
});

export class CarCard extends HTMLElement {
  setConfig(config) {
    this.config = config || {};
    this._sig = null;
  }

  set hass(hass) {
    this._hass = hass;
    this._render();
  }

  // The signed-in person's entity id.
  _me() {
    const u = this._hass && this._hass.user;
    if (!u) return '';
    return Object.keys(this._hass.states).find((x) => x.startsWith('person.') && this._hass.states[x].attributes.user_id === u.id) || '';
  }

  _cars() {
    const c = this.config;
    if (c.demo) return DEMO_CARS;
    const hass = this._hass;
    const all = carDevices(hass);
    // Owners from the Church Drive people sensor ({ people: [{ entity_id, cars }] }).
    const ppl = (hass.states['sensor.church_drive_people'] || { attributes: {} }).attributes.people || [];
    const owners = (dev) => ppl.filter((p) => (p.cars || []).includes(dev)).map((p) => p.entity_id);
    const list = Array.isArray(c.cars) && c.cars.length
      ? c.cars
          .map((x) => {
            const d = all.find((y) => y.device === x.device);
            return d ? { ...d, name: x.name || carShortName(d.name), make: d.name, people: x.people && x.people.length ? x.people : owners(d.device) } : null;
          })
          .filter(Boolean)
      : all.map((d) => ({ ...d, name: carShortName(d.name), make: d.name, people: owners(d.device) }));
    const me = this._me();
    const mine = c.only_mine !== false ? list.filter((x) => !x.people.length || x.people.includes(me)) : list;
    return mine.map((x) => this._read(x));
  }

  // One car's figures.
  _read(x) {
    const hass = this._hass;
    const st = (id) => (id && hass.states[id]) || null;
    const on = (id) => (known(st(id)) ? st(id).state === 'on' : null);
    const miles = (id) => {
      const s = known(st(id));
      return s && kitNum(s) != null ? `${Math.round(kitNum(s))} ${s.attributes.unit_of_measurement || ''}`.trim() : '';
    };
    const e = carEntities(hass, x.ids);
    const m = carExtras(hass, x.ids);
    const t = st(e.tracker);
    const where = !known(t) ? '' : t.state === 'home' ? 'Home' : t.state === 'not_home' ? 'Away' : t.state;
    const oct = octopusCar(hass, e);
    const charging = oct ? oct.charging : on(e.charging) === true;
    let endText = '';
    const end = known(st(e.end));
    if (charging && end) {
      const when = new Date(end.state);
      endText = isNaN(when) ? `${end.state}${end.attributes.unit_of_measurement ? ` ${end.attributes.unit_of_measurement}` : ''} left` : `Full by ${when.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })}`;
    }
    const doorName = [['driver', 'Driver'], ['passenger', 'Passenger'], ['rearLeft', 'Rear left'], ['rearRight', 'Rear right']].find(([k]) => on(m[k]));
    const doorsOpen = doorName ? `${doorName[1]} door open` : on(m.doors) ? 'Door open' : on(m.doors) === false ? '' : null;
    // The last trip in the same unit as the range.
    const trip = known(st(m.trip));
    let tripText = '';
    if (trip && kitNum(trip) != null) {
      const unit = trip.attributes.unit_of_measurement || '';
      const toMiles = unit === 'km' && / mi$/.test(miles(e.range) || miles(e.fuelRange));
      tripText = toMiles ? `${(kitNum(trip) / 1.609344).toFixed(1)} mi` : `${Number(kitNum(trip).toFixed(1))} ${unit}`.trim();
    }
    return {
      device: x.device,
      name: x.name,
      make: x.make,
      battery: kitNum(known(st(e.battery))),
      range: miles(e.range),
      fuel: kitNum(known(st(e.fuel))),
      fuelRange: miles(e.fuelRange),
      hasFuel: !!e.fuel,
      plugged: oct ? oct.plugged : on(e.plugged) === true,
      charging,
      end: endText,
      where,
      doorsOpen,
      boot: on(m.boot),
      command: known(st(m.command)) ? { state: st(m.command).state, changed: Date.parse(st(m.command).last_changed) } : null,
      precon: on(m.precon),
      trip: tripText,
      v12: kitNum(known(st(m.v12))),
      target: kitNum(known(st(m.target))),
      ready: known(st(m.ready)) ? st(m.ready).state.slice(0, 5) : '',
      readyOptions: (st(m.ready) && st(m.ready).attributes.options) || [],
      asOf: carAsOf(st(e.battery)),
      wake: e.wake && st(e.wake) && st(e.wake).state !== 'unavailable' ? e.wake : '',
      ids: m,
      usable: (id) => !!id && !!st(id) && st(id).state !== 'unavailable',
    };
  }

  // What this person's card for a car shows: their kept choice, else the usual.
  _view(car) {
    const people = this._hass.states['sensor.church_drive_people'];
    const kept = people && people.attributes.car_views && people.attributes.car_views[this._me()];
    return carView(car, (this._chosen && this._chosen[car.device]) || (kept && kept[car.device]));
  }

  // Where this car's last press of [act] has got to (see commandPhase), or null.
  _phase(x, act) {
    const p = this._sent && this._sent[x.device];
    if (!p || p.act !== act) return null;
    return commandPhase(x.command && x.command.state, x.command ? x.command.changed : 0, p.at, Date.now());
  }

  // Press a button of the car and follow it to its answer.
  _send(x, act, id) {
    if (this.config.demo || !id) return;
    this._sent = { ...(this._sent || {}), [x.device]: { act, at: Date.now() } };
    this._call('button', 'press', id);
    this._sig = null;
    this._render();
    this._tick();
  }

  // Redraw while a press is being followed, as "No answer" and the clearing need no change from the house.
  _tick() {
    clearTimeout(this._timer);
    this._timer = setTimeout(() => {
      this._sig = null;
      this._render();
      const now = Date.now();
      if (Object.values(this._sent || {}).some((p) => now - p.at < 70000)) this._tick();
    }, 1000);
  }

  _open(car) {
    try {
      return localStorage.getItem(`cd-car-open:${car.device}`) === '1';
    } catch (err) {
      return !!(this._openMemory || {})[car.device];
    }
  }

  _toggle(car) {
    const open = !this._open(car);
    try {
      localStorage.setItem(`cd-car-open:${car.device}`, open ? '1' : '0');
    } catch (err) {
      this._openMemory = { ...(this._openMemory || {}), [car.device]: open };
    }
    this._sig = null;
    this._render();
  }

  _render() {
    if (!this._hass || this._dragging) return;
    const c = this.config;
    const cars = this._cars();
    this._last = cars;
    // Nobody's cars here for this person: hide (except while editing the dashboard).
    const empty = !cars.length;
    this.style.display = empty && !this.editMode ? 'none' : '';
    const shown = cars.map((x) => ({ car: x, view: this._view(x), open: this._open(x) }));
    // The minute too, so "Car last reported 20:41" appears once the figures pass 20 minutes old.
    const phases = cars.map((x) => ['precon', 'lock', 'lights', 'horn', 'unlock'].map((a) => this._phase(x, a)));
    const sig = JSON.stringify([shown.map((s) => [s.car, [...s.view.collapsed], [...s.view.expanded], s.open]), phases, this._asking, Math.floor(Date.now() / 60000)]);
    if (sig === this._sig) return;
    this._sig = sig;
    if (!this._list) this._build();
    this._list.innerHTML = empty
      ? `<ha-card class="cc-card"><div class="cc-none">No cars to show here. Cars come from their own integrations, and are given to people in Manager › People.</div></ha-card>`
      : shown.map((s, i) => this._card(s.car, s.open ? s.view.expanded : s.view.collapsed, s.open, i)).join('');
    hydrateIcons(this);
  }

  _card(x, items, open, i) {
    const has = (id) => items.has(id);
    const missing = '<em class="cc-na">Data not available</em>';
    const pill = !has('status') ? null : x.charging ? ['Charging', '#4DD0E1'] : x.doorsOpen ? [x.doorsOpen, '#FDD663'] : x.plugged ? ['Plugged in', '#9FA8DA'] : x.where ? [x.where, x.where === 'Home' ? '#81C995' : '#9AA0A6'] : null;
    const level = (label, pc, extra, colour) =>
      `<div class="cc-lvl"><div class="cc-t"><span>${kitEsc(label)}</span><span>${kitEsc(pc == null ? '' : extra)}</span><b${pc == null ? '' : ` style="color:${colour}"`}>${pc == null ? '–' : `${Math.round(pc)}%`}</b></div>
        <div class="cc-bar"><i style="width:${Math.max(0, Math.min(100, pc || 0))}%; background:${pc == null ? 'none' : colour}"></i></div>${pc == null ? missing : ''}</div>`;
    const line = (icon, label, value, warn) => `<div class="cc-line${warn ? ' cc-warn' : ''}">${iconHtml(icon, { size: '20px' })}<span class="cc-l">${label}</span><b>${value || missing}</b></div>`;
    // A pressed button says where the car has got to with it.
    const btn = (act, icon, label, id, cls = '') => {
      const phase = this._phase(x, act);
      return `<button type="button" class="cc-btn ${cls}${phase ? ` cc-on cc-${phase}` : ''}" data-act="${act}" data-car="${i}"${phase === 'sending' || (x.usable && !x.usable(id)) ? ' disabled' : ''}>${iconHtml(icon, { size: cls.includes('cc-tile') ? '24px' : '20px' })}<span aria-live="polite">${phase ? PHASE_WORDS[phase] : label}</span></button>`;
    };
    let h = `<div class="cc-head"><span class="cc-circ">${badge(x.make)}</span><h3>${kitEsc(x.name)}</h3>${
      pill ? `<span class="cc-pill" style="--p:${pill[1]}">${kitEsc(pill[0])}</span>` : ''
    }<button type="button" class="cc-fold" data-act="fold" data-car="${i}" aria-expanded="${open}" aria-label="${open ? 'Collapse' : 'Expand'} ${kitEsc(x.name)}">${iconHtml(open ? 'cd:chevron-up' : 'cd:chevron', { size: '18px' })}</button></div>`;
    if (has('range')) h += level(`Battery${x.end ? ` · ${x.end}` : ''}`, x.battery, x.range || '', x.battery == null ? '' : batteryColour(x.battery));
    if (has('fuel')) h += level('Fuel', x.fuel, x.fuelRange || '', x.fuel == null ? '' : levelColour(x.fuel));
    if (has('precon')) h += `<div class="cc-row">${btn('precon', 'cd:air-conditioner-heat-sun', x.precon ? 'Preconditioning · tap to stop' : 'Start preconditioning', x.precon ? x.ids.preconStop : x.ids.preconStart, x.precon ? 'cc-on' : '')}</div>`;
    if (has('remote')) h += `<div class="cc-row">${btn('lock', 'cd:lock', 'Lock', x.ids.lock, 'cc-tile')}${btn('lights', 'cd:bulb-lit', 'Lights', x.ids.lights, 'cc-tile')}${btn('horn', 'cd:volume-max', 'Horn', x.ids.horn, 'cc-tile')}</div>`;
    if (has('unlock')) h += `<div class="cc-slide"><span aria-live="polite">${this._phase(x, 'unlock') ? PHASE_WORDS[this._phase(x, 'unlock')] : 'Slide to unlock'}</span><button type="button" class="cc-knob" data-car="${i}" aria-label="Slide to unlock ${kitEsc(x.name)}">${iconHtml('cd:lock-open', { size: '20px' })}</button></div>`;
    if (has('target'))
      h += `<div class="cc-line"><span class="cc-l">Charge target</span><button type="button" class="cc-btn cc-step" data-act="down" data-car="${i}" aria-label="Lower the charge target">−</button><b class="cc-val">${x.target == null ? '–' : `${Math.round(x.target)}%`}</b><button type="button" class="cc-btn cc-step" data-act="up" data-car="${i}" aria-label="Raise the charge target">+</button></div>`;
    if (has('ready'))
      h += `<div class="cc-line"><span class="cc-l">Ready by</span><label class="cc-btn cc-time">${iconHtml('cd:clock', { size: '18px' })}<select data-car="${i}" aria-label="Ready by">${x.ready ? '' : '<option selected>–</option>'}${(x.readyOptions || [x.ready]).map((o) => `<option${o === x.ready ? ' selected' : ''}>${kitEsc(o)}</option>`).join('')}</select></label></div>`;
    if (has('doors'))
      h += `<div class="cc-sec">Security</div>${line(x.doorsOpen ? 'cd:door-open' : 'cd:door', 'Doors', x.doorsOpen == null ? '' : x.doorsOpen ? kitEsc(x.doorsOpen.replace(' door open', ' open')) : 'All closed', !!x.doorsOpen)}${line('cd:car', 'Boot', x.boot == null ? '' : x.boot ? 'Open' : 'Closed', x.boot)}`;
    if (has('trip') || has('v12'))
      h += `<div class="cc-sec">Upkeep and trips</div>${has('trip') ? line('cd:history', 'Last trip', kitEsc(x.trip)) : ''}${has('v12') ? line('cd:battery-low', '12 V battery', x.v12 == null ? '' : `${Math.round(x.v12)}%`, x.v12 != null && x.v12 < 50) : ''}`;
    // Old figures (only matters while it's plugged in and should be changing).
    if ((x.plugged || x.charging) && x.asOf && Date.now() - x.asOf > STALE_MS) {
      const asking = this._asking && this._asking[x.wake] && Date.now() - this._asking[x.wake] < 3 * 60000;
      h += `<div class="cc-old">${iconHtml('cd:clock-alert', { size: '16px' })}<span class="cc-l">Car last reported ${kitEsc(carTime(x.asOf))} · ${kitEsc(carAgo(x.asOf))}</span>${
        x.wake ? `<button type="button" class="cc-btn" data-act="wake" data-car="${i}"${asking ? ' disabled' : ''}>${iconLabel('cd:sync', asking ? 'Asking the car…' : 'Refresh')}</button>` : ''
      }</div>`;
    }
    return `<ha-card class="cc-card" data-car="${i}">${h}</ha-card>`;
  }

  _build() {
    this.innerHTML = `<style>${CSS}</style><div class="cc-list"></div>`;
    this._list = this.querySelector('.cc-list');
    const car = (el) => this._last[Number(el.dataset.car)];
    let timer = null;
    let from = null;
    let held = false;
    const drop = () => clearTimeout(timer);
    // Press and hold a card: choose what it shows.
    this._list.addEventListener('pointerdown', (ev) => {
      held = false;
      const card = ev.target.closest('.cc-card[data-car]');
      if (!card || ev.button > 0 || ev.target.closest('.cc-slide, .cc-step, .cc-time')) return;
      from = [ev.clientX, ev.clientY];
      timer = setTimeout(() => {
        held = true;
        this._choose(car(card));
      }, 500);
    });
    this._list.addEventListener('pointermove', (ev) => from && Math.hypot(ev.clientX - from[0], ev.clientY - from[1]) > 10 && drop());
    ['pointerup', 'pointercancel', 'pointerleave'].forEach((e) => this._list.addEventListener(e, drop));
    this._list.addEventListener('contextmenu', (ev) => ev.preventDefault());
    this._list.addEventListener('click', (ev) => {
      if (held) {
        held = false;
        return;
      }
      const b = ev.target.closest('[data-act]');
      if (b) this._act(car(b), b.dataset.act);
    });
    this._list.addEventListener('change', (ev) => {
      const sel = ev.target.closest('select[data-car]');
      if (sel) this._call('select', 'select_option', car(sel).ids.ready, { option: car(sel).readyOptions.find((o) => o === sel.value) || sel.value });
    });
    // Slide to unlock: only a drag to the far end sends it.
    this._list.addEventListener('pointerdown', (ev) => {
      const knob = ev.target.closest('.cc-knob');
      if (!knob || ev.button > 0) return;
      const x = car(knob);
      const x0 = ev.clientX;
      const max = knob.parentElement.clientWidth - knob.offsetWidth - 8;
      let dx = 0;
      this._dragging = true;
      knob.setPointerCapture(ev.pointerId);
      const move = (m) => {
        dx = Math.max(0, Math.min(max, m.clientX - x0));
        knob.style.transform = `translateX(${dx}px)`;
      };
      const done = (u) => {
        knob.removeEventListener('pointermove', move);
        knob.removeEventListener('pointerup', done);
        knob.removeEventListener('pointercancel', done);
        knob.style.transform = '';
        this._dragging = false;
        if (u.type === 'pointerup' && dx > max * 0.9) this._send(x, 'unlock', x.ids.unlock);
        this._sig = null;
        this._render();
      };
      knob.addEventListener('pointermove', move);
      knob.addEventListener('pointerup', done);
      knob.addEventListener('pointercancel', done);
    });
  }

  _call(domain, service, id, data = {}) {
    if (this.config.demo || !id) return;
    this._hass.callService(domain, service, { entity_id: id, ...data }).catch(() => {});
  }

  _act(x, act) {
    if (act === 'fold') this._toggle(x);
    else if (act === 'precon') this._send(x, act, x.precon ? x.ids.preconStop : x.ids.preconStart);
    else if (act === 'lock' || act === 'lights' || act === 'horn') this._send(x, act, x.ids[act]);
    else if ((act === 'up' || act === 'down') && x.target != null) this._call('number', 'set_value', x.ids.target, { value: Math.max(5, Math.min(100, Math.round(x.target) + (act === 'up' ? 5 : -5))) });
    else if (act === 'wake') this._wake(x.wake);
  }

  // Which items this car's card shows, folded and open.
  _choose(x) {
    const view = this._view(x);
    const over = document.createElement('div');
    over.style.cssText = 'position:fixed; inset:0; z-index:9999; background:rgba(0,0,0,.6); display:flex; align-items:flex-end; justify-content:center;';
    const draw = () => {
      over.innerHTML = `<style>${SHEET_CSS}</style><div class="cc-sheet" role="dialog" aria-label="What ${kitEsc(x.name)} shows"><h4>${kitEsc(x.name)}: what it shows</h4>
        <div class="cc-opt cc-hd"><span>Item</span><span>Collapsed</span><span>Expanded</span></div>${carItems(x)
          .map(
            (id) => `<div class="cc-opt"><span>${CAR_ITEMS[id]}</span>${['collapsed', 'expanded']
              .map((k) => `<button type="button" class="${view[k].has(id) ? 'cc-on' : ''}" data-k="${k}" data-i="${id}" aria-pressed="${view[k].has(id)}">${view[k].has(id) ? 'Shown' : 'Hidden'}</button>`)
              .join('')}</div>`,
          )
          .join('')}<button type="button" class="cc-done cc-on" data-done>Done</button></div>`;
    };
    over.addEventListener('click', (ev) => {
      const b = ev.target.closest('[data-k]');
      if (b) {
        const set = view[b.dataset.k];
        if (set.has(b.dataset.i)) set.delete(b.dataset.i);
        else set.add(b.dataset.i);
        const kept = { collapsed: [...view.collapsed], expanded: [...view.expanded] };
        this._chosen = { ...(this._chosen || {}), [x.device]: kept };
        if (!this.config.demo) this._hass.callService('church_drive', 'car_view', { car: x.device, ...kept }).catch(() => {});
        this._sig = null;
        this._render();
        draw();
      } else if (ev.target === over || ev.target.closest('[data-done]')) over.remove();
    });
    draw();
    document.body.appendChild(over);
    this._sheet = over;
  }

  disconnectedCallback() {
    if (this._sheet) this._sheet.remove();
    clearTimeout(this._timer);
  }

  // Press the car's wake-up button: it sends its figures in about 20 seconds.
  _wake(id) {
    if (this.config.demo || !id) return;
    this._asking = { ...(this._asking || {}), [id]: Date.now() };
    this._hass.callService('button', 'press', { entity_id: id }).catch(() => {});
    this._sig = null;
    this._render();
    // Back to "Refresh" if the car hasn't answered in 3 minutes.
    setTimeout(() => { this._sig = null; this._render(); }, 3 * 60000 + 500);
  }

  getCardSize() {
    return 3;
  }

  getGridOptions() {
    return { columns: 12, min_columns: 6, rows: 'auto' };
  }

  static getConfigElement() {
    return document.createElement(`car-card-editor${SUFFIX}`);
  }

  static getStubConfig() {
    return {};
  }
}

const CSS = `
  .cc-list { display:flex; flex-direction:column; gap:10px; }
  .cc-card { border:none; border-radius:28px; padding:0 24px 20px; background:${CAR_GROUND}; color:#fff; box-shadow:0 3px 10px rgba(0,0,0,.45); user-select:none; -webkit-user-select:none; -webkit-touch-callout:none; touch-action:pan-y; }
  .cc-none { font-size:.85rem; opacity:.8; padding-top:20px; }
  .cc-head { height:64px; display:flex; align-items:center; gap:10px; }
  .cc-head h3 { margin:0; flex:1; min-width:0; font-size:24px; font-weight:400; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
  .cc-circ { width:40px; height:40px; flex:none; border-radius:50%; display:grid; place-items:center; color:${CAR_TEAL}; background:color-mix(in srgb, ${CAR_TEAL} 18%, transparent); }
  .cc-pill { font-size:12px; font-weight:500; padding:3px 10px; border-radius:999px; white-space:nowrap; color:var(--p); background:color-mix(in srgb, var(--p) 18%, transparent); }
  .cc-fold { width:44px; height:44px; margin-right:-10px; flex:none; border:0; background:none; color:#fff; opacity:.7; display:grid; place-items:center; cursor:pointer; }
  .cc-lvl { margin-bottom:12px; }
  .cc-t { display:flex; align-items:baseline; gap:8px; margin-bottom:6px; font-size:14px; }
  .cc-t span:first-child { flex:1; opacity:.8; }
  .cc-t b { font-size:28px; font-weight:400; min-width:64px; text-align:right; }
  .cc-bar { height:6px; border-radius:3px; overflow:hidden; background:rgba(255,255,255,.25); }
  .cc-bar i { display:block; height:100%; border-radius:3px; }
  .cc-na { font-size:12px; opacity:.6; }
  .cc-row { display:flex; gap:12px; margin-top:8px; }
  .cc-btn { flex:1; height:48px; border:0; border-radius:18px; padding:0 12px; background:rgba(255,255,255,.1); color:#fff; font:inherit; font-size:13px; font-weight:500; display:flex; align-items:center; justify-content:center; gap:8px; cursor:pointer; }
  .cc-btn:disabled { opacity:.4; cursor:default; }
  .cc-btn.cc-sending:disabled, .cc-btn.cc-done, .cc-btn.cc-failed, .cc-btn.cc-silent { opacity:1; }
  .cc-btn.cc-failed, .cc-btn.cc-silent { background:#FDD663; color:#1D4049; }
  .cc-btn.cc-on { background:${CAR_TEAL}; color:#1D4049; }
  .cc-tile { height:72px; flex-direction:column; gap:6px; font-size:12px; }
  .cc-slide { position:relative; height:48px; margin-top:8px; border-radius:18px; background:rgba(255,255,255,.1); display:grid; place-items:center; font-size:13px; font-weight:500; overflow:hidden; }
  .cc-knob { position:absolute; left:4px; top:4px; width:56px; height:40px; border:0; border-radius:14px; background:${CAR_TEAL}; color:#1D4049; display:grid; place-items:center; cursor:grab; touch-action:none; }
  .cc-sec { font-size:13px; opacity:.7; margin:18px 0 6px; }
  .cc-line { display:flex; align-items:center; gap:12px; min-height:48px; font-size:14px; }
  .cc-line > .cc-l { flex:1; }
  .cc-line b { font-weight:500; }
  .cc-warn { color:#FDD663; }
  .cc-step { flex:none; width:48px; font-size:22px; }
  .cc-val { min-width:46px; text-align:center; }
  .cc-time { flex:none; width:166px; }
  .cc-time select { font:inherit; color:inherit; background:transparent; border:0; cursor:pointer; }
  .cc-time option { color:#000; }
  .cc-old { display:flex; align-items:center; gap:10px; margin-top:12px; color:#FDD663; font-size:12px; }
  .cc-old > .cc-l { flex:1; }
  .cc-old .cc-btn { flex:none; }`;

const SHEET_CSS = `
  .cc-sheet { width:420px; max-width:100%; max-height:85vh; overflow:auto; box-sizing:border-box; padding:20px; border-radius:28px 28px 0 0; background:var(--card-background-color, #1E1F23); color:var(--primary-text-color, #fff); font-family:var(--primary-font-family, sans-serif); }
  .cc-sheet h4 { margin:0 0 12px; font-size:20px; font-weight:400; }
  .cc-opt { display:grid; grid-template-columns:1fr 84px 84px; gap:8px; align-items:center; margin-bottom:8px; font-size:14px; }
  .cc-hd { font-size:12px; opacity:.6; text-align:center; }
  .cc-hd span:first-child { text-align:left; }
  .cc-sheet button { height:40px; border:0; border-radius:14px; background:rgba(127,127,127,.18); color:inherit; font:inherit; font-size:13px; cursor:pointer; }
  .cc-sheet button.cc-on { background:${CAR_TEAL}; color:#1D4049; }
  .cc-sheet .cc-done { width:100%; height:48px; margin-top:8px; border-radius:18px; }`;

export function registerCarCard() {
  if (!customElements.get(`car-card-editor${SUFFIX}`)) customElements.define(`car-card-editor${SUFFIX}`, CarCardEditor);
  if (!customElements.get(`car-card${SUFFIX}`)) customElements.define(`car-card${SUFFIX}`, CarCard);
  window.customCards = window.customCards || [];
  window.customCards.push({
    type: `car-card${SUFFIX}`,
    name: `Car Card${LABEL}`,
    description: "A card for each car, from the car's own integration; cars can be given to people",
    preview: true,
    documentationURL: 'https://github.com/J45PER/church-drive-cards#readme',
  });
}
