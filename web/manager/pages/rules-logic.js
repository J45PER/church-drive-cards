// The read-only "Rules and entities" page in Settings: what the apps follow, as Home Assistant serves it (`church_drive/design`, inline.rules and inline.entities).
// Pure helpers, so the page's words, order and colours are tested without a browser (test/rules-page.test.mjs).

const CLASS_WORDS = {
  smoke: 'smoke alarm', carbon_monoxide: 'carbon monoxide alarm', door: 'door', garage_door: 'garage door', opening: 'opening', window: 'window', motion: 'motion sensor',
  occupancy: 'occupancy sensor', presence: 'presence sensor', moisture: 'moisture sensor', temperature: 'temperature sensor', humidity: 'humidity sensor', power: 'power sensor', energy: 'energy sensor',
};
const list = (items) => (items.length > 1 ? `${items.slice(0, -1).join(', ')} or ${items[items.length - 1]}` : items[0] || '');

/** What one kind rule says in words ("A door, garage door or opening"). */
export function kindWords(rule) {
  const classes = (rule.classes || []).map((c) => CLASS_WORDS[c] || String(c).replace(/_/g, ' '));
  if (rule.domain === 'switch' && rule.and_has) return 'A switch that also measures power or energy, and has no battery';
  if (classes.length) return `A ${list(classes)}`;
  return { camera: 'A camera', lock: 'A lock', cover: 'A blind, curtain or cover', fan: 'A fan' }[rule.domain] || `A ${String(rule.domain).replace(/_/g, ' ')}`;
}

/** The icon rules in the order the apps try them: [{words, note?, icon}]. */
export function iconRows(deviceIcons) {
  if (!deviceIcons) return [];
  const rows = [];
  for (const m of deviceIcons.models || []) rows.push({ words: `A ${m.model_has.replace(/\b\w/g, (c) => c.toUpperCase())} lamp`, note: 'Matched by its model name and shown with its own brand icon', icon: m.icon });
  if (deviceIcons.filter_icon) rows.push({ words: 'A device with a filter reading', note: 'An air purifier, not a bulb', icon: deviceIcons.filter_icon });
  for (const k of deviceIcons.kinds || []) rows.push({ words: kindWords(k), icon: k.icon });
  if (deviceIcons.plain_light_icon) rows.push({ words: 'A plain light with no battery', icon: deviceIcons.plain_light_icon });
  if (deviceIcons.battery_icon) rows.push({ words: 'Anything else with a battery', icon: deviceIcons.battery_icon });
  return rows;
}

/** How bad a reading is, 0 (fine) to 1 (worst), as the apps work it out (HealthRamp.levelSeverity). */
export const severityAt = (ramp, percent) => Math.max(0, Math.min(1, (ramp.fine_from_percent - percent) / (ramp.fine_from_percent - ramp.worst_at_percent)));

/** The colour of a reading on the green to red scale (HealthRamp.colour: hue 120 down to 0). */
export function colourAt(ramp, percent) {
  const hue = 120 * (1 - severityAt(ramp, percent)), s = ramp.saturation, l = ramp.lightness;
  const a = s * Math.min(l, 1 - l), f = (n) => { const k = (n + hue / 30) % 12; return l - a * Math.max(-1, Math.min(k - 3, 9 - k, 1)); };
  return '#' + [f(0), f(8), f(4)].map((v) => Math.round(v * 255).toString(16).padStart(2, '0')).join('');
}

/** The colours along a battery or filter bar, from 100% down to 0%. */
export const scaleColours = (ramp) => Array.from({ length: 21 }, (_, i) => colourAt(ramp, 100 - i * 5));

/** The roles on the Entities card, in groups, with what each is called. Any role the apps add later lands under "Other". */
export const ENTITY_GROUPS = [
  ['Gregg, the vacuum', [['vacuum', 'Vacuum'], ['vacuum_battery', 'Battery'], ['vacuum_suction', 'Suction level'], ['vacuum_intensity', 'Cleaning intensity'], ['vacuum_mop', 'Mop intensity']]],
  ['Car charger (Zappi)', [['zappi_mode', 'Charge mode'], ['zappi_power', 'Charging power'], ['zappi_status', 'Status'], ['zappi_plug', 'Plug status'], ['zappi_session', 'Added this session'], ['zappi_locked', 'Locked'],
    ['zappi_smart_enabled', 'Smart charge on'], ['zappi_smart_state', 'Smart charge state'], ['zappi_charge_later_script', 'Charge later'], ['zappi_car_yes_script', 'Car: yes'], ['zappi_car_no_script', 'Car: no'],
    ['zappi_car_role', 'Which car'], ['zappi_car_confirmed', 'Car confirmed']]],
  ['To-do lists', [['list_shared', 'Shared priorities'], ['list_house', 'From the house'], ['list_cleaning', 'Cleaning'], ['list_shopping', 'Shopping']]],
  ['Climate', [['climate_main', 'Downstairs thermostat'], ['climate_quality', 'Home climate quality'], ['climate_pause_script', 'Pause control'], ['climate_pause_minutes', 'Pause minutes']]],
  ['Overnight heating', [['overnight_mode', 'Mode'], ['overnight_start', 'Starts'], ['overnight_end', 'Ends']]],
  ['The house', [['away_lights_active', 'Away lights running'], ['house_pin_hash', 'House PIN (stored hashed)'], ['house_pin_reminder', 'House PIN reminder (stored encrypted)']]],
];
/** Roles whose state is a secret (a hash or encrypted text): shown as found or missing, never with their value. */
export const SECRET_ROLES = new Set(['house_pin_hash', 'house_pin_reminder']);

/** The entity rows by group: for each role, the entity id, whether it exists in the house now, and its state (left out for a secret). [states] maps entity id to its state object. */
export function entityGroups(ids, states) {
  const known = new Set(ENTITY_GROUPS.flatMap(([, rows]) => rows.map(([role]) => role)));
  const groups = ENTITY_GROUPS.map(([title, rows]) => [title, rows.filter(([role]) => ids[role]).map(([role, label]) => [role, label])]);
  const other = Object.keys(ids || {}).filter((r) => !known.has(r)).map((r) => [r, r.replace(/_/g, ' ')]);
  if (other.length) groups.push(['Other', other]);
  return groups.filter(([, rows]) => rows.length).map(([title, rows]) => ({
    title,
    rows: rows.map(([role, label]) => {
      const id = ids[role], s = states?.[id];
      const found = !!s && s.state !== 'unavailable' && s.state !== 'unknown' ? 'found' : (s ? 'not answering' : 'missing');
      return { role, label, id, status: found, value: !s || SECRET_ROLES.has(role) ? '' : String(s.state) };
    }),
  }));
}

/** A one-line summary of the Entities card: "All 32 found" or "30 found, 2 missing". */
export function entitySummary(groups) {
  const rows = groups.flatMap((g) => g.rows), found = rows.filter((r) => r.status === 'found').length, missing = rows.filter((r) => r.status === 'missing').length, quiet = rows.length - found - missing;
  if (found === rows.length) return `All ${rows.length} found`;
  return [`${found} found`, missing ? `${missing} missing` : '', quiet ? `${quiet} not answering` : ''].filter(Boolean).join(', ');
}
