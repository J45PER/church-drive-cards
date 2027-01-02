// What a car card shows (pure, so it's tested without a browser). The items and
// their ids match car_view_logic.py in the integration, which keeps the choice.

export const CAR_ITEMS = {
  range: 'Battery and range',
  status: 'Status',
  fuel: 'Fuel and range',
  precon: 'Preconditioning',
  remote: 'Lock, lights and horn',
  unlock: 'Slide to unlock',
  doors: 'Doors, boot and alarm',
  trip: 'Last trip',
  v12: '12 V battery',
  target: 'Charge target',
  ready: 'Ready-by time',
};

const FOLDED = ['range', 'status', 'fuel', 'precon'];

// The items this car can show, by the entities it has.
export function carItems(car) {
  const ids = car.ids || {};
  const has = {
    range: true,
    status: true,
    fuel: car.hasFuel || car.fuel != null,
    precon: !!(ids.preconStart || ids.preconStop),
    remote: !!(ids.lock || ids.lights || ids.horn),
    unlock: !!ids.unlock,
    doors: !!(ids.doors || ids.boot || ids.alarm),
    trip: !!ids.trip || !!car.trip,
    v12: !!ids.v12 || car.v12 != null,
    target: !!ids.target,
    ready: !!ids.ready,
  };
  return Object.keys(CAR_ITEMS).filter((id) => has[id]);
}

// { collapsed, expanded } as sets: the person's kept choice, else the usual.
export function carView(car, kept) {
  const all = carItems(car);
  const pick = (list, usual) => new Set(all.filter((id) => (Array.isArray(list) ? list : usual).includes(id)));
  return { collapsed: pick(kept && kept.collapsed, FOLDED), expanded: pick(kept && kept.expanded, all) };
}

// "Volkswagen ID.5 (Electric Vehicle)" is "VW ID.5".
export function carShortName(name) {
  return String(name || 'Car')
    .replace(/\s*\([^)]*\)/g, '')
    .replace(/^Volkswagen /i, 'VW ')
    .trim();
}

const STOPS = ['#E5534B', '#E8A33B', '#E6C93A', '#4CC38A', '#5B8CFF'];

// The apps' level colour (levelFade): red empty, then amber, yellow, green, blue full.
export function levelColour(pc) {
  const x = Math.max(0, Math.min(100, pc));
  const i = Math.min(3, Math.floor(x / 25));
  const t = (x - i * 25) / 25;
  const part = (c, k) => parseInt(c.slice(1 + k * 2, 3 + k * 2), 16);
  return `#${[0, 1, 2].map((k) => Math.round(part(STOPS[i], k) + (part(STOPS[i + 1], k) - part(STOPS[i], k)) * t).toString(16).padStart(2, '0')).join('')}`.toUpperCase();
}

// A battery stays green from 75% up (batteryFade).
export function batteryColour(pc) {
  return pc >= 75 ? '#4CC38A' : levelColour(pc);
}
