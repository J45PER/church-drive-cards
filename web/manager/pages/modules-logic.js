// Modules and impact (Review): what each independent part is, and what a change to each one reaches. The more changes sit in the "No app update" rows,
// the fewer app updates are ever needed. The list is plain data so a new part or a new kind of change is one line.

/** The parts. [key] ties a part to a version the Versions page reads (ha, clive, tasks, satellites, admin); the others have no version here. */
export const MODULES = [
  { key: 'ha', name: 'Home Assistant integration', lines: ['Cards and dashboards', 'Served data: icons, rules, entities, colours, Clive\'s wording', 'The Manager reads it live'] },
  { key: 'manager', name: 'Manager website', lines: ['This website, with its own version', 'Deploys when it changes; no release'] },
  { key: 'clive', name: 'Clive: phone and watch', lines: ['Reads served data and keeps a copy', 'Its own release'] },
  { key: 'tasks', name: 'Clive Tasks', lines: ['Reads served data and keeps a copy', 'Its own release'] },
  { key: 'satellites', name: 'Clive Satellites app', lines: ['Reads served data and keeps a copy', 'Its own release'] },
  { key: 'admin', name: 'Clive Admin', lines: ['Reads served data and keeps a copy', 'Its own release'] },
  { key: null, name: 'Satellite devices', version: 'firmware', lines: ['The voice satellites', 'Flashed from ESPHome'] },
  { key: null, name: 'Smart Panels', version: 'own repo', lines: ['The wall panel app', 'Not versioned here yet'] },
];

/** What a change reaches. [kind]: 'live' (Home Assistant only: apps pick it up themselves), 'app' (that app's own release), 'own' (a separate release elsewhere). */
export const IMPACT = [
  ['An entity or device icon', 'Home Assistant entity registry', 'Dashboards at once; apps next time they connect', 'live'],
  ['A palette colour', 'Home Assistant (colours)', 'Dashboards, apps, watch, satellites', 'live'],
  ['Which icon a kind of device gets', 'Served rules file', 'Apps (Device health, light lists)', 'live'],
  ['An entity the apps look for, renamed', 'Served entities file', 'Apps, watch', 'live'],
  ['A new or changed icon drawing', 'Served icon set', 'Dashboards, apps', 'live'],
  ['Clive\'s wording, motions, misheard names', 'Served design file', 'Apps, watch', 'live'],
  ['A new screen or a change in how an app behaves', 'The app itself', 'That app only (its own release)', 'app'],
  ['A shared app component (core or link)', 'Shared app code', 'Only the apps that use what changed (each has its own release)', 'app'],
  ['A satellite\'s sound or wake word', 'Satellite firmware (ESPHome)', 'Satellite devices only', 'own'],
  ['The wall panel app', 'Its own repository', 'Smart Panels only', 'own'],
];
export const IMPACT_WORDS = { live: ['No app update', 'ok'], app: ['App update', 'warn'], own: ['Own update', 'info'] };
