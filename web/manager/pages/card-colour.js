// What colour each card has in the apps today, read from the card review's `current` note (cards-data.js), as something the Look page can use:
//   fixed   one palette (`palette`)                     status  moves through palettes with its state or mode (`states`, a label saying why)
//   multi   more than one palette (`palettes`)          own     its own colours, not from a palette (`label` says what)
// Nothing here is ever sent to the house: it only decides what the page shows and what "Keep as it is" means, so a card's colour is changed only when a person picks one.

const STATUS = ['ok', 'warn', 'bad'];
const ALARM = ['alarm_home', 'alarm_away', 'alarm_off', 'arming_home', 'arming_away'];
const WEATHER = ['sunny', 'partly_cloudy', 'cloudy', 'rain', 'snow', 'storm', 'night', 'fog', 'wind', 'hail'];

// Notes that are not a plain palette name (or "<palette> (glow)").
const SPECIAL = {
  'status colours': { mode: 'status', states: STATUS, why: 'Green when fine, amber when it needs attention, red when wrong' },
  'alarm states': { mode: 'status', states: ALARM, why: 'Follows the alarm: Armed Home, Armed Away, Disarmed, Arming' },
  'own per zone kind': { mode: 'status', states: STATUS, why: 'Each kind of zone has its own colour, and status colours take over when something is wrong' },
  'own per person': { mode: 'status', states: ['person_jamie', 'person_hayley', 'person_ian', 'person_diane'], why: 'Each person has their own colour' },
  'sunny (glow)': { mode: 'status', states: WEATHER, why: 'Follows the weather', base: 'sunny' },
  'coral (shopping set)': { mode: 'fixed', palette: 'shopping' },
  'energy / gas': { mode: 'multi', palettes: ['energy', 'gas'] },
  'per page': { mode: 'own', label: 'Takes the colour of the page it is on' },
  'follows source': { mode: 'own', label: 'Follows the card it mirrors' },
  'page colour (HA name)': { mode: 'own', label: 'Uses the page colour from Home Assistant' },
  'own scene looks': { mode: 'own', label: 'Scene looks keep their own colours' },
  'own chip colours': { mode: 'own', label: 'Its chips keep their own colours' },
  'own turquoise': { mode: 'own', label: 'Its own turquoise' },
  own: { mode: 'own', label: 'Its own colours' },
  'generic blue': { mode: 'own', label: 'A general blue' },
  amber: { mode: 'own', label: 'Amber' },
  'tertiary / secondary': { mode: 'own', label: 'The app\'s general tones' },
  'by kind (general tones)': { mode: 'own', label: 'The general tones, by kind' },
};

// Cards whose colours are known from the card's own code, by id. A state is {key, label, soft}: the palette it takes, what it is called, and whether it is the softer (idle) tint.
const BY_ID = {
  climate: { mode: 'status', base: 'heating', gradient: false, why: 'Off, Eco and Heat; Eco and Heat are softer when the thermostat is idle',
    states: [{ key: 'neutral', label: 'Off' }, { key: 'eco', label: 'Eco' }, { key: 'eco', label: 'Eco idle', soft: true }, { key: 'heating', label: 'Heat' }, { key: 'heating', label: 'Heat idle', soft: true }] },
  'air-purifier': { mode: 'status', base: 'quality_good', gradient: true, why: 'Blends from green through yellow, amber and orange to red with the PM2.5 air quality; Sleep is purple; grey when off',
    states: [{ key: 'quality_good', label: 'Good' }, { key: 'quality_fair', label: 'Fair' }, { key: 'quality_poor', label: 'Poor' }, { key: 'bad', label: 'Very poor' }, { key: 'alarm', label: 'Sleep' }, { key: 'neutral', label: 'Off' }] },
  fan: { mode: 'status', base: 'air', why: 'Air blue when running, purple in Sleep, grey when off',
    states: [{ key: 'air', label: 'Running' }, { key: 'alarm', label: 'Sleep' }, { key: 'neutral', label: 'Off' }] },
  'purifier-schedule': { mode: 'multi', palettes: ['alarm', 'quality_good'], why: 'A purple header (Sleep) with green day and save buttons' },
  'climate-zone': { mode: 'status', base: 'humidity', gradient: true, why: 'Each room\'s colour follows its humidity: pale lilac when dry, the Humidity colour when comfortable, deep violet when damp; grey when off',
    states: [{ key: 'humidity', label: 'Dry', soft: true }, { key: 'humidity', label: 'Comfortable' }, { key: 'humidity', label: 'Damp' }, { key: 'neutral', label: 'Off' }] },
  'house-tasks': { mode: 'status', base: 'todo_house', why: 'To-do from the house colour while tasks wait, green when all are sorted',
    states: [{ key: 'todo_house', label: 'To sort' }, { key: 'ok', label: 'All sorted' }] },
  'light-control': { mode: 'status', base: 'lights', why: 'Lights colour when on, and each light shows its own colour; grey when off',
    states: [{ key: 'lights', label: 'On' }, { key: 'neutral', label: 'Off' }] },
  'security-zone': { mode: 'status', base: 'alarm', why: 'The zone\'s own colour, amber when a door is open, red on tamper, green when a door is closed, grey when off',
    states: [{ key: 'alarm', label: 'Quiet' }, { key: 'warn', label: 'Door open' }, { key: 'bad', label: 'Tamper' }, { key: 'ok', label: 'Door closed' }, { key: 'neutral', label: 'Off' }] },
};

/** The colour states a status card moves through, as {key, label, soft} (a plain list of palette keys becomes labels from [palettes]). */
export function stateChips(card, palettes = {}) {
  const c = cardColour(card, palettes);
  return (c.states || []).map((s) => (typeof s === 'string' ? { key: s, label: palettes[s]?.name || s } : s));
}

/** The colour setup of a card ([card] is an entry of CARDS, [palettes] the house's palettes by key). */
export function cardColour(card, palettes = {}) {
  if (BY_ID[card.id]) return { ...BY_ID[card.id], note: String(card.current || '') };
  const note = String(card.current || '').trim();
  if (SPECIAL[note]) return { ...SPECIAL[note], note };
  const key = note.replace(/ \(glow\)$/, '');
  if (palettes[key] || /^[a-z_]+$/.test(key) && key !== 'own') return { mode: 'fixed', palette: key, note };
  return { mode: 'own', label: note || 'Its own colours', note };
}

/** The palette the picker starts on: the card's saved pick, else the palette the apps use now (for a fixed card), else nothing (it keeps what it has). */
export function startingPalette(card, picks = {}, palettes = {}) {
  const saved = picks[card.id]?.palette;
  if (saved) return saved;
  const c = cardColour(card, palettes);
  return c.mode === 'fixed' && palettes[c.palette] ? c.palette : '';
}

/** The first line under a card's name: what it is in the apps now. */
export function colourLine(card, palettes = {}) {
  const c = cardColour(card, palettes), name = (k) => palettes[k]?.name || k;
  if (c.mode === 'fixed') return `In the apps now: ${name(c.palette)}`;
  if (c.mode === 'multi') return `In the apps now: ${c.palettes.map(name).join(' and ')}`;
  if (c.mode === 'status') return `Changes with status: ${c.why}`;
  return c.label;
}

/** Cards the page counts as "without a colour theme": a fixed or multi card whose palette the house does not have (rare), and none of the status or own-colour cards. */
export const needsTheme = (card, picks = {}, palettes = {}) => !startingPalette(card, picks, palettes) && ['fixed', 'multi'].includes(cardColour(card, palettes).mode);
