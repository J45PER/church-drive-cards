// Writes the two files Home Assistant serves for Clive's icons and cards:
//   custom_components/church_drive/frontend/clive/icons.json   (from design/clive/house-icons.json)
//   custom_components/church_drive/frontend/clive/cards.json   (from design/clive/cards.json)
//   custom_components/church_drive/frontend/clive/rules.json   (from design/clive/rules.json: device-icon and Device health rules)
//   custom_components/church_drive/frontend/clive/entities.json (from design/clive/entities.json: the entities the apps look for, by role)
//   custom_components/church_drive/frontend/clive/backgrounds.json  (from design/clive/backgrounds.json: the page designs of the Background setting, made by tools/gen-backgrounds.mjs)
//   custom_components/church_drive/frontend/clive/logos.json  (from design/clive/logos.json: our own logos and which make a model name belongs to)
// and the apps' built-in copy of the assistant's data (done-card motions, misheard names):
//   companion/android/core/src/main/assets/clive-assistant.json
//   companion/android/core/src/main/assets/clive-rules.json  (the same rules, the apps' fallback)
//   companion/android/core/src/main/assets/avatars.json  (the premade avatars of design/clive/avatars.json, made by tools/gen-avatars.mjs)
//   companion/android/core/src/main/assets/own-logos.json  (the `own` logos of logos.json, the apps' fallback)
// Served at /church_drive/clive/icons.json and /church_drive/clive/cards.json (the integration already serves that folder).
// `node tools/export-clive-assets.mjs --check` fails if the served files are out of date (CI), without writing.
import { readFileSync, writeFileSync, mkdirSync, existsSync } from 'node:fs';

const OUT = 'custom_components/church_drive/frontend/clive';
const { version } = JSON.parse(readFileSync('package.json', 'utf8'));
const check = process.argv.includes('--check');

const house = JSON.parse(readFileSync('design/clive/house-icons.json', 'utf8'));
const cards = JSON.parse(readFileSync('design/clive/cards.json', 'utf8'));

// An icon that is only a dotted placeholder box has not been drawn yet: listed as pending, not served.
const icons = {}, pending = [];
for (const [code, v] of Object.entries(house.icons)) {
  if (v.p.includes('stroke-dasharray')) { pending.push(code); continue; }
  icons[code] = { n: v.n, s: v.s, p: v.p };
}
const namespaces = {};
for (const code of Object.keys(icons)) {
  const ns = code.includes(':') ? code.split(':')[0] : code.split('_')[0].split(' ')[0];
  namespaces[ns] = (namespaces[ns] || 0) + 1;
}

// The Church Drive icons sheet's organisation (design/clive/icon-sections.json): the groups of the library in order (each icon keeps its sheet section in `sheet`), the pairs of identical drawings, each icon's detail line, the names of the icons still to draw and the notification icons. Only ever added to the served file.
const sheet = JSON.parse(readFileSync('design/clive/icon-sections.json', 'utf8'));
for (const [code, d] of Object.entries(sheet.details || {})) if (icons[code]) icons[code].d = d;
const iconsOut = { version: 1, app: version, grid: house.grid, source: house.source, namespaces, count: Object.keys(icons).length, pending, groups: sheet.groups, aliases: sheet.aliases, sheet: sheet.sheet, names: sheet.names, extra: sheet.extra, notes: Object.fromEntries(Object.entries(sheet.details || {}).filter(([code]) => !icons[code])), icons };
const cardsOut = { version: 1, app: version, ...cards };
// The rules carry no app version, so a release that leaves the rules alone leaves the file (and the design revision) alone.
const rulesText = JSON.stringify(JSON.parse(readFileSync('design/clive/rules.json', 'utf8')), null, 1);

// The apps' built-in copy of what the house serves for the assistant (used until the house has answered, and with a house that has no answer).
const APP_ASSET = 'companion/android/core/src/main/assets/clive-assistant.json';
const assistantOut = { motions: cards.done_motions.rules, heard: cards.heard.corrections };
const entitiesText = JSON.stringify(JSON.parse(readFileSync('design/clive/entities.json', 'utf8')), null, 1);
const RULES_ASSET = 'companion/android/core/src/main/assets/clive-rules.json';
const logos = JSON.parse(readFileSync('design/clive/logos.json', 'utf8'));
const logosText = JSON.stringify(logos);
const backgroundsText = readFileSync('design/clive/backgrounds.json', 'utf8').trimEnd();
const AVATARS_ASSET = 'companion/android/core/src/main/assets/avatars.json';
const avatarsText = readFileSync('design/clive/avatars.json', 'utf8').trimEnd();
const LOGOS_ASSET = 'companion/android/core/src/main/assets/own-logos.json';
const files = { 'icons.json': JSON.stringify(iconsOut), 'cards.json': JSON.stringify(cardsOut, null, 1), 'rules.json': rulesText, 'entities.json': entitiesText, 'logos.json': logosText, 'backgrounds.json': backgroundsText, [LOGOS_ASSET]: JSON.stringify(logos.own), [AVATARS_ASSET]: avatarsText, [RULES_ASSET]: rulesText, [APP_ASSET]: JSON.stringify(assistantOut, null, 1) };
let stale = false;
for (const [name, text] of Object.entries(files)) {
  const path = name.includes('/') ? name : `${OUT}/${name}`;
  if (check) {
    if (!existsSync(path) || readFileSync(path, 'utf8') !== text + '\n') { console.error(`${path} is out of date: run node tools/export-clive-assets.mjs`); stale = true; }
  } else {
    mkdirSync(OUT, { recursive: true });
    writeFileSync(path, text + '\n');
    console.log(`${path}: ${(text.length / 1024).toFixed(0)} KB`);
  }
}
if (check && stale) process.exit(1);
if (!check) console.log(`${iconsOut.count} icons served, ${pending.length} still to draw (${Object.entries(namespaces).map(([k, v]) => `${k} ${v}`).join(', ')})`);
