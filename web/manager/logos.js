// The marks beside each part on Home: the four apps, Home Assistant, this website and Clive. The apps' and Home Assistant's come from the served icon set; the two
// shields (Clive Admin's and this website's) and Clive's own mark are drawn here. Each is a mark inside a neutral rounded tile.
import { icon } from './icons.js';
import { LOGO_PATH, LOGO_VIEWBOX, MANAGER_LOGO_PATH, MANAGER_LOGO_VIEWBOX } from './logo.js';

let n = 0;
/** The shield in the house's glow (a purple base with the purple, green and indigo glows over it), as the Admin app draws it. */
function shield(path, viewBox, size) {
  const id = `lg${++n}`;
  return `<svg viewBox="${viewBox}" width="${size}" height="${size}" aria-hidden="true"><defs>
    <radialGradient id="${id}p" gradientUnits="userSpaceOnUse" cx="150" cy="70" r="88"><stop offset="0" stop-color="#AB47BC"/><stop offset="1" stop-color="#AB47BC" stop-opacity="0"/></radialGradient>
    <radialGradient id="${id}g" gradientUnits="userSpaceOnUse" cx="70" cy="170" r="110"><stop offset="0" stop-color="#4FD08A"/><stop offset="1" stop-color="#4FD08A" stop-opacity="0"/></radialGradient>
    <radialGradient id="${id}i" gradientUnits="userSpaceOnUse" cx="40" cy="40" r="130"><stop offset="0" stop-color="#5C6BC0"/><stop offset="1" stop-color="#5C6BC0" stop-opacity="0"/></radialGradient></defs>
    ${['#6A5BC2', `url(#${id}p)`, `url(#${id}g)`, `url(#${id}i)`].map((f) => `<path fill="${f}" fill-rule="evenodd" d="${path}"/>`).join('')}</svg>`;
}
const CLIVE_MARK = 'M-49.3,-4.7 a30,30 0 0 1 30,-30 h16 a30,30 0 0 1 30,30 v16 a30,30 0 0 1 -30,30 h-16 a30,30 0 0 1 -30,-30 Z M-26.7,-49.3 h16 a30,30 0 0 1 30,30 v16 a30,30 0 0 1 -30,30 h-16 a30,30 0 0 1 -30,-30 v-16 a30,30 0 0 1 30,-30 Z';

/** The mark of a part: 'phone', 'tasks', 'satellites', 'admin', 'ha', 'manager' or 'clive'. [size] is the glyph size in px. */
export function logo(kind, size = 30) {
  const tile = (inner, colour = '') => `<span class="lg" style="${colour ? `color:${colour}` : ''}">${inner}</span>`;
  switch (kind) {
    case 'phone': return tile(icon('cd_logo_church_drive', size), '#A99BFF');
    case 'tasks': return tile(icon('cd_logo_todo', size), '#8EA2F7');
    case 'satellites': return tile(icon('cd_logo_satellites', size), '#6CDBDA');
    case 'ha': return tile(icon('si:homeassistant', size), '#18BCF2');
    case 'admin': return tile(shield(LOGO_PATH, LOGO_VIEWBOX, size));
    case 'manager': return tile(shield(MANAGER_LOGO_PATH, MANAGER_LOGO_VIEWBOX, size));
    case 'clive': return tile(`<svg viewBox="-52 -52 104 104" width="${size}" height="${size}" fill="currentColor" aria-hidden="true"><path fill-rule="evenodd" d="${CLIVE_MARK}"/></svg>`, '#BB84F5');
    default: return tile('');
  }
}
