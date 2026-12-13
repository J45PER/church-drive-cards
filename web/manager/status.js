// What the line to Home Assistant is doing, as the status capsule in the navigation bar says it (capsule.js draws it; the apps have the same rules in
// LinkRefresh.kt and the design reference is design/clive/link-pill-site.html): Connecting, Refreshing, No connection (after six seconds down),
// Home Assistant restarting, Home Assistant updating (a planned update, as the apps say it), and "Up to date" after a refresh the person asked for by
// pressing the Manager icon. A feature can also show a short message of its own with flash(): Applying, Applied, Needs you, Issue reported, Update available.
//
// This file is rules, words and the controller that keeps the state; it draws nothing itself, so it can be tested without a page
// (test/manager-status.test.mjs). The page gives it a view with mount().

export { Anim, FOSE } from './motion.js';

// ---- Rules (the same as pillKind and LinkRefresh in the apps) ----

/** How long the line may be down before "Connecting" turns into "No connection" (a short blip is not worth a warning). */
export const NO_CONNECTION_AFTER_MS = 6000;
/** The WebSocket close codes Home Assistant uses when it shuts down (going away), restarts, or asks to try again later. */
export const RESTART_CLOSE_CODES = [1001, 1012, 1013];
export const isRestartClose = (code) => RESTART_CLOSE_CODES.includes(code);

/** Which pill the line calls for: 'none', 'connecting', 'updating' (shown as Refreshing), 'noconnection', 'restarting' or 'haupdating'. [offlineFor] is how long it has been down, in ms.
 *  Home Assistant updating (a planned update, `sensor.church_drive_update` says "planned") is the same rule as the apps (pillKind in LinkStatus.kt): it says so while the house is
 *  down or while the update has been announced and the line has not yet dropped, and once the line has dropped and come back it says restarting until the page is loaded. */
export function pillKind(s, offlineFor) {
  if (s.connection === 'AuthFailed') return 'none';
  if (s.updatePlanned && s.updateDropped) return 'restarting';
  if (s.updatePlanned) return 'haupdating';
  if (s.restarting && (s.connection !== 'Connected' || !s.statesLoaded)) return 'restarting';
  if (s.connection !== 'Connected') return offlineFor >= NO_CONNECTION_AFTER_MS ? 'noconnection' : 'connecting';
  if (!s.statesLoaded || s.refreshing) return 'updating';
  return 'none';
}
const FACE_OF = { none: 'hidden', connecting: 'connecting', updating: 'updating', noconnection: 'noconn', restarting: 'restart', haupdating: 'haupdating' };
export const faceOf = (kind) => FACE_OF[kind] || 'hidden';

/**
 * The face to show: hidden (nothing to say), connecting, updating (Refreshing), done, noconn, restart or haupdating. [phase] is the refresh the person asked for (0 none,
 * 1 refreshing, 2 done): it shows Updating, then Up to date; a line that is down while it runs keeps saying so.
 */
export function chooseFace(link, offlineFor, phase) {
  const kind = pillKind(link, offlineFor);
  if (phase === 2) return 'done';
  if (phase === 1) return kind === 'none' || kind === 'updating' ? 'updating' : faceOf(kind);
  return faceOf(kind);
}

// ---- Words ----

/** A length of time as "7 s" or "1 min 12 s". */
export function duration(ms) {
  const t = Math.max(0, Math.floor(ms / 1000));
  return t < 60 ? `${t} s` : `${Math.floor(t / 60)} min ${t % 60} s`;
}
/** A time of day as "12:04:11". */
export function wallClock(ms) { return new Date(ms).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit', second: '2-digit' }); }

/**
 * The two lines of the capsule for a face: a title and the detail. Only what the site really knows: the address, the page, the tries, when the line
 * was last up, what Home Assistant says about itself. [short] is for a phone, where "Home Assistant restarting" is "Restarting".
 */
export function capsuleText(face, i, short = false) {
  const retry = i.retryIn > 0 ? `${Math.ceil(i.retryIn / 1000)} s` : '';
  switch (face) {
    case 'connecting': return ['Connecting', `Attempt ${Math.max(1, i.attempt)}${retry ? ` · next try in ${retry}` : ` · reaching ${i.host}`}`];
    case 'updating': return ['Refreshing', `Reloading ${i.page}`];
    case 'done': return ['Up to date', `${i.page} updated ${i.updatedAt ? wallClock(i.updatedAt) : 'just now'}`];
    case 'noconn': return ['No connection', `${i.lostAt ? `Last up ${wallClock(i.lostAt)}` : 'Can’t reach the house'}${retry ? ` · retry in ${retry}` : ' · retrying'}`];
    case 'restart': return [short ? 'Restarting' : 'Home Assistant restarting',
      !i.connected ? `Said so${i.restartedAt ? ` at ${wallClock(i.restartedAt)}` : ''}${i.restartedAt ? ` · ${duration(i.now - i.restartedAt)}` : ''}`
        : i.haState && i.haState !== 'RUNNING' ? 'Starting up' : `Loading ${i.page}`];
    case 'haupdating': return [short ? 'HA updating' : 'Home Assistant updating', `Planned${i.plannedAt ? ` at ${wallClock(i.plannedAt)}` : ''}${i.plannedAt ? ` · ${duration(i.now - i.plannedAt)}` : ''}`];
    // The messages a feature shows with flash(): its own title and detail, or these.
    case 'applying': return [i.title || 'Applying', i.detail || 'Sending to Home Assistant'];
    case 'applied': return [i.title || 'Applied', i.detail || 'The change is live'];
    case 'needs': return [i.title || 'Needs you', i.detail || ''];
    case 'issue': return [i.title || 'New issue reported', i.detail || ''];
    case 'avail': return [i.title || 'Update available', i.detail || ''];
  }
  return ['', ''];
}

/** The faces a feature can show with flash(), with how long each stays by default (0 is until it is cleared or replaced). */
export const FLASH_FACES = { applying: 0, applied: 2500, needs: 0, issue: 5000, avail: 8000 };

// ---- The controller ----

/**
 * Keeps the line's state and drives a view. opts: host() the house's name, page() the current page's title. The page calls mount(view) once the
 * capsule is on screen (a view has frame(now, face, lines), quiet and el), and the rest as the line changes.
 */
export function createStatus(opts) {
  const link = { connection: 'Connected', statesLoaded: true, refreshing: false, restarting: false, updatePlanned: false, updateDropped: false };
  const world = { attempt: 0, retryAt: 0, lostAt: 0, restartedAt: 0, plannedAt: 0, updatedAt: 0, version: '', latency: 0, haState: '', flash: null };
  let since = 0, phase = 0, phaseT = 0, view = null, raf = 0, restartTimer = 0, lastDraw = 0, face = 'rest';
  const clock = () => performance.now();
  const narrow = () => !!globalThis.matchMedia && globalThis.matchMedia('(max-width: 899px)').matches;

  function info() {
    return { now: Date.now(), host: opts.host(), page: opts.page(), attempt: world.attempt, retryIn: world.retryAt ? Math.max(0, world.retryAt - Date.now()) : 0, lostAt: world.lostAt,
      restartedAt: world.restartedAt, plannedAt: world.plannedAt, updatedAt: world.updatedAt, version: world.version, latency: world.latency, haState: world.haState, connected: link.connection === 'Connected',
      title: world.flash?.title, detail: world.flash?.detail };
  }
  function step(now) {
    raf = 0;
    if (!view || !view.el.isConnected) { view = null; return; }                // the page was redrawn (signed out): nothing to draw
    // LaunchedEffect(phase): refreshing lasts at least 0.9 s, then until the house has answered; "Up to date" stays 1.3 s.
    if (phase === 1 && now - phaseT >= 900) {
      const waiting = link.refreshing || link.connection !== 'Connected' || !link.statesLoaded;
      if (!waiting || now - phaseT >= 12900) { phase = link.connection === 'Connected' ? 2 : 0; phaseT = now; }
    } else if (phase === 2 && now - phaseT >= 1300) { phase = 0; phaseT = now; }
    const offline = link.connection === 'Connected' ? 0 : Math.floor((now - since) / 1000) * 1000;
    if (world.flash && world.flash.until && now >= world.flash.until) world.flash = null;
    // What the line says comes first; a feature's own message (flash) shows when the line has nothing to say.
    let f = chooseFace(link, offline, phase);
    if (f === 'hidden' && world.flash) f = world.flash.face;
    const shown = f === 'hidden' ? 'rest' : f;
    // At rest the cloud only drifts, so it is drawn about fifteen times a second; anything moving is drawn every frame.
    if (shown === 'rest' && shown === face && view.quiet && now - lastDraw < 66) { kick(); return; }
    face = shown; lastDraw = now;
    view.frame(now, shown, shown === 'rest' ? ['', ''] : capsuleText(shown, info(), narrow()));
    kick();
  }
  function kick() { if (view && !raf) raf = requestAnimationFrame(step); }
  function set(patch) {
    const wasUp = link.connection === 'Connected';
    Object.assign(link, patch);
    if (wasUp !== (link.connection === 'Connected')) since = clock();
    // The line dropped after an update was announced: the house is installing it, so on its way back the capsule says restarting.
    if (wasUp && link.connection !== 'Connected' && link.updatePlanned) link.updateDropped = true;
    kick();
  }

  return {
    /** The capsule is on screen: draw it from now on. */
    mount(v) { view = v; kick(); },
    /** Trying to reach the house: [attempt] counts from 1. */
    connecting(attempt) { world.attempt = attempt; world.retryAt = 0; set({ connection: 'Connecting' }); },
    /** The line is down and the next try is [retryIn] ms away. */
    waiting(attempt, retryIn) { world.attempt = attempt; world.retryAt = Date.now() + retryIn; set({ connection: 'Disconnected' }); },
    /** The line is up. [facts] is what Home Assistant said about itself: { version, state, latency }. */
    connected(facts = {}) {
      world.attempt = 0; world.retryAt = 0;
      if (facts.version) world.version = facts.version;
      if (facts.latency) world.latency = facts.latency;
      world.haState = facts.state || '';
      set({ connection: 'Connected', statesLoaded: false });
    },
    /** The line dropped; [code] is the WebSocket close code, which says whether Home Assistant is restarting. */
    lost(code) { world.lostAt = Date.now(); if (isRestartClose(code)) this.restarting(true); set({ connection: 'Disconnected' }); },
    /** Home Assistant said it is restarting (or is still starting up). It lets go by itself after five minutes. */
    restarting(on) {
      clearTimeout(restartTimer);
      if (on) { if (!link.restarting) world.restartedAt = Date.now(); restartTimer = setTimeout(() => set({ restarting: false }), 300000); }
      set({ restarting: on });
    },
    /** The page's data is in (or has been asked for again). */
    loading() { set({ statesLoaded: false }); },
    loaded() { world.updatedAt = Date.now(); set({ statesLoaded: true, restarting: false, ...(link.updateDropped ? { updatePlanned: false, updateDropped: false } : {}) }); },
    /** Home Assistant announced an update (`sensor.church_drive_update` says "planned"), or no longer says so. */
    updatePlanned(on) { if (on && !link.updatePlanned) world.plannedAt = Date.now(); set({ updatePlanned: !!on, ...(on ? {} : { updateDropped: false }) }); },
    /** A feature's own message: [face] is one of FLASH_FACES, [opts] its title and detail (or the face's own words) and ms (how long, or 0 for until it is cleared). */
    flash(face, opts = {}) {
      if (!(face in FLASH_FACES)) return;
      const ms = opts.ms ?? FLASH_FACES[face];
      world.flash = { face, title: opts.title, detail: opts.detail, until: ms > 0 ? performance.now() + ms : 0 };
      kick();
    },
    /** Takes the feature's message away ([face] only when it is that one is showing). */
    clearFlash(face) { if (!face || world.flash?.face === face) { world.flash = null; kick(); } },
    /** A refresh the person asked for, by pressing the Manager icon: the page reloads, then refreshed() is called. */
    refreshing() { phase = 1; phaseT = clock(); set({ refreshing: true }); },
    refreshed() { world.updatedAt = Date.now(); set({ refreshing: false }); },
    /** Sign-in screens and the like: nothing to say. */
    hide() { clearTimeout(restartTimer); phase = 0; world.flash = null; Object.assign(link, { connection: 'Connected', statesLoaded: true, refreshing: false, restarting: false, updatePlanned: false, updateDropped: false }); kick(); },
    /** What the capsule is showing now: rest, connecting, updating, done, noconn or restart. */
    face() { return face; },
  };
}
