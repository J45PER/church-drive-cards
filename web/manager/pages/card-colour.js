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

/** The colour setup of a card ([card] is an entry of CARDS, [palettes] the house's palettes by key). */
export function cardColour(card, palettes = {}) {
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
