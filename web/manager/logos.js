// The marks beside each part on Home: the four apps, Home Assistant, this website and Clive, each as a single-colour (the page's text colour) mark in a neutral rounded
// tile. The apps' and Home Assistant's come from the served icon set; the two shields (Clive Admin's and this website's) and Clive's own mark are drawn here.
import { icon } from './icons.js';
import { LOGO_PATH, LOGO_VIEWBOX, MANAGER_LOGO_PATH, MANAGER_LOGO_VIEWBOX } from './logo.js';

/** A shield mark in one colour (the page's text colour, white on dark): the shield with its cut-out. */
const shield = (path, viewBox, size) => `<svg viewBox="${viewBox}" width="${size}" height="${size}" fill="currentColor" aria-hidden="true"><path fill-rule="evenodd" d="${path}"/></svg>`;
const CLIVE_MARK = 'M-49.3,-4.7 a30,30 0 0 1 30,-30 h16 a30,30 0 0 1 30,30 v16 a30,30 0 0 1 -30,30 h-16 a30,30 0 0 1 -30,-30 Z M-26.7,-49.3 h16 a30,30 0 0 1 30,30 v16 a30,30 0 0 1 -30,30 h-16 a30,30 0 0 1 -30,-30 v-16 a30,30 0 0 1 30,-30 Z';

/** The mark of a part: 'phone', 'tasks', 'satellites', 'admin', 'ha', 'manager' or 'clive'. [size] is the glyph size in px. */
export function logo(kind, size = 26) {
  const tile = (inner) => `<span class="lg">${inner}</span>`;
  switch (kind) {
    case 'phone': return tile(icon('cd_logo_church_drive', size));
    case 'tasks': return tile(icon('cd_logo_todo', size));
    case 'satellites': return tile(icon('cd_logo_satellites', size));
    case 'ha': return tile(icon('si:homeassistant', size));
    case 'admin': return tile(shield(LOGO_PATH, LOGO_VIEWBOX, size));
    case 'manager': return tile(shield(MANAGER_LOGO_PATH, MANAGER_LOGO_VIEWBOX, size));
    case 'clive': return tile(`<svg viewBox="-52 -52 104 104" width="${size}" height="${size}" fill="currentColor" aria-hidden="true"><path fill-rule="evenodd" d="${CLIVE_MARK}"/></svg>`);
    default: return tile('');
  }
}
