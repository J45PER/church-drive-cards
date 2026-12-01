"""The heated airer: a heated airer on a smart plug that runs for a chosen time, by hand or by a daily start, and keeps itself safe (rules in airer_logic.py).

Kept in .storage/church_drive.heated_airer: the settings, the run in progress, when the last one ended (for the cool-down) and the
evening question. A timer every few seconds does the work, so a restart in the middle of a run loses nothing and an airer left on is
always switched off by its longest-run limit. Every protection trip is a notification for the admins and a pop-up in the apps.
"""

from __future__ import annotations

import logging
import time
from datetime import datetime, timedelta
from typing import Any, Callable

from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers.event import async_track_time_interval
from homeassistant.helpers.storage import Store

from .airer_logic import (
    COOLDOWN_S, COOLDOWN_WINDOW_S, DURATIONS, LATE_ANSWER_S, MAX_RUN_S, ask_time_for, check_not_heating, check_overpower, clean_settings, cooldown_left,
    default_settings, needs_cooldown, next_occurrence, question_due, run_end, words_duration,
)

_LOGGER = logging.getLogger(__name__)

STORE_VERSION = 1
EVENT_CHANGED = "church_drive_airer_changed"
SWITCH = "switch.heated_airer_plug"
POWER = "sensor.heated_airer_plug_power"
CURRENT = "sensor.heated_airer_plug_current"
VOLTAGE = "sensor.heated_airer_plug_voltage"
ENERGY = "sensor.heated_airer_plug_summation_delivered"
ASK_TAG = "church-drive-airer-ask"
TICK_S = 5
BAD = ("unavailable", "unknown", None)


def _num(state: Any) -> float | None:
    try:
        return float(state.state) if state is not None and state.state not in BAD else None
    except (TypeError, ValueError):
        return None


def _iso_ts(value: Any) -> float | None:
    try:
        return datetime.fromisoformat(str(value)).timestamp()
    except (TypeError, ValueError):
        return None


class HeatedAirer:
    def __init__(self, hass: HomeAssistant, people_getter, clock: Callable[[], float] = time.time, local_now: Callable[[], datetime] | None = None) -> None:
        self.hass = hass
        self._people = people_getter
        self._clock = clock
        if local_now is None:
            from homeassistant.util import dt as dt_util

            local_now = dt_util.now
        self._local_now = local_now
        self._store: Store = Store(hass, STORE_VERSION, "church_drive.heated_airer")
        self._settings: dict[str, Any] = default_settings()
        self._state: dict[str, Any] = {}
        self._over: float | None = None
        self._low: float | None = None
        self._unsub: Any = None

    # ---- life ------------------------------------------------------------

    async def async_load(self) -> None:
        data = await self._store.async_load() or {}
        self._settings = clean_settings(data.get("settings"))
        self._state = {k: data.get(k) for k in ("run", "last_end", "runs", "asked_for", "ask", "waiting", "trip", "dropped") if data.get(k) is not None}

    def async_start(self) -> None:
        self._unsub = async_track_time_interval(self.hass, self._on_tick, timedelta(seconds=TICK_S))

    @callback
    def async_stop(self) -> None:
        if self._unsub:
            self._unsub()
            self._unsub = None

    async def _async_save(self) -> None:
        await self._store.async_save({"settings": self._settings, **self._state})

    def _changed(self) -> None:
        self.hass.bus.async_fire(EVENT_CHANGED, {})

    # ---- what the house reads -------------------------------------------------

    def _plug(self) -> tuple[bool, bool]:
        """(available, on)."""
        s = self.hass.states.get(SWITCH)
        avail = s is not None and s.state not in BAD
        return avail, bool(avail and s.state == "on")

    def _cheap(self) -> dict[str, Any]:
        """The cheap rate (Octopus's off-peak sensor): is it on now, when it ends or next starts, and the price now in pence."""
        sensor = next((s for s in self.hass.states.async_all("binary_sensor")
                       if s.entity_id.startswith("binary_sensor.octopus_energy_electricity_") and s.entity_id.endswith("_off_peak")), None)
        out: dict[str, Any] = {"known": sensor is not None and sensor.state not in BAD, "on": None, "start": None, "end": None, "rate_p": None}
        if not out["known"]:
            return out
        out["on"] = sensor.state == "on"
        a = sensor.attributes
        out["end"] = a.get("current_end") if out["on"] else a.get("next_end")
        out["start"] = None if out["on"] else a.get("next_start")
        rate = next((s for s in self.hass.states.async_all("sensor")
                     if s.entity_id.startswith("sensor.octopus_energy_electricity_") and s.entity_id.endswith("_current_rate")), None)
        value = _num(rate)
        if value is not None:
            out["rate_p"] = round(value * 100, 2) if value < 5 else round(value, 2)
        return out

    def _watts(self) -> float | None:
        return _num(self.hass.states.get(POWER))

    # ---- the rules in action -----------------------------------------------------

    async def _on_tick(self, _now: Any = None) -> None:
        try:
            await self.async_tick()
        except Exception as err:  # noqa: BLE001 - one bad tick must not stop the timer
            _LOGGER.warning("Heated airer check failed: %s", err)

    async def async_tick(self) -> None:
        now = self._clock()
        st, s = self._state, self._settings
        avail, on = self._plug()
        watts = self._watts()
        before = repr(sorted(st.items(), key=lambda kv: kv[0]))
        run = st.get("run")
        # Left on with no run behind it (pressed on the plug, or a restart lost the run): it gets the longest run from now.
        if on and run is None:
            run = st["run"] = {"start": now, "end": now + MAX_RUN_S, "minutes": MAX_RUN_S // 60, "by": "outside", "why": "limit", "cheap_start": False}
        if run:
            if not avail:
                if s["dropout"] and not st.get("dropped"):
                    st["dropped"] = True
                    await self._alert("The heated airer's plug has lost contact", "The plug stopped answering while the airer was on. It will be switched off when it is back.", "dropout")
            else:
                if st.get("dropped"):
                    st["dropped"] = False
                    await self._stop(now, "dropout")
                    await self._alert("The heated airer was switched off", "Its plug is back. It had lost contact while the airer was on, so it has been switched off.", "dropout")
                elif not on:
                    await self._finish(now)  # switched off by hand
                else:
                    cheap = self._cheap()
                    if now >= run["end"] or now - run["start"] >= MAX_RUN_S:
                        await self._stop(now, run.get("why", "done"))
                    elif s["cheap"] and run.get("cheap_start") and cheap["known"] and cheap["on"] is False:
                        await self._stop(now, "cheap")
                    else:
                        trip, self._over = check_overpower(now, watts, s["limit"], self._over)
                        if trip:
                            await self._stop(now, "overpower")
                            await self._alert(
                                "The heated airer was switched off",
                                f"It drew {int(watts or 0)} W, over the {s['limit']} W limit, so the plug was switched off. Check the airer before using it again.", "overpower",
                            )
                        else:
                            alert, self._low = check_not_heating(now, run["start"], watts, self._low)
                            if alert and s["not_heating"] and not run.get("quiet_alerted"):
                                run["quiet_alerted"] = True
                                await self._alert("The heated airer isn't heating", "It is on but drawing almost nothing. Check it is switched on at the airer itself.", "not_heating")
        else:
            self._over = self._low = None
            await self._schedule(now)
        if repr(sorted(st.items(), key=lambda kv: kv[0])) != before:
            await self._async_save()
            self._changed()

    async def _schedule(self, now: float) -> None:
        st, s = self._state, self._settings
        local = self._local_now()
        if s["daily"]:
            start = next_occurrence(local, s["time"])
            if question_due(local, start, s["ask"], st.get("asked_for")):
                st["asked_for"] = start.isoformat()
                st["ask"] = {"for": start.isoformat(), "answer": None, "sent": now}
                await self._notify(
                    "airer_confirm", "Heated airer tonight?",
                    f"The heated airer is set to start at {s['time']}. Tap how long to run it. No answer skips it.", ASK_TAG,
                )
        ask = st.get("ask")
        if ask:
            at = _iso_ts(ask["for"]) or now
            if ask["answer"] is None:
                if now > at + LATE_ANSWER_S:
                    st["ask"] = None
            elif now >= at:
                if ask["answer"]:
                    st["waiting"] = {"minutes": int(ask["answer"]), "by": "schedule", "not_before": at, "expires": at + LATE_ANSWER_S}
                st["ask"] = None
        waiting = st.get("waiting")
        if waiting and now >= (waiting.get("not_before") or 0):
            if waiting.get("expires") and now > waiting["expires"]:
                st["waiting"] = None
            elif cooldown_left(now, st.get("last_end")) == 0:
                cheap = self._cheap()
                if waiting["by"] == "schedule" and s["cheap"] and cheap["known"] and cheap["on"] is False:
                    st["waiting"] = None
                    await self._alert("The heated airer didn't start", "It was set to start, but it isn't the cheap rate and the cheap-rate link is on.", "skipped")
                else:
                    st["waiting"] = None
                    await self._start(now, int(waiting["minutes"]), waiting["by"])

    async def _start(self, now: float, minutes: int, by: str) -> None:
        st, s = self._state, self._settings
        cheap = self._cheap()
        cheap_on = bool(cheap["on"])
        end, why = run_end(now, minutes, s["cheap"], _iso_ts(cheap["end"]) if cheap_on else None)
        # The end time is written down BEFORE the plug goes on, so if Home Assistant dies at that moment the run is still known when it
        # comes back, and the plug is switched off at the right time (not the longest-run limit from the restart).
        st["run"] = {"start": now, "end": end, "minutes": minutes, "by": by, "why": why, "cheap_start": cheap_on}
        st["dropped"] = False
        self._over = self._low = None
        await self._async_save()
        try:
            await self.hass.services.async_call("switch", "turn_on", {"entity_id": SWITCH}, blocking=True)
        except Exception:
            st["run"] = None
            await self._async_save()
            raise

    async def _stop(self, now: float, why: str) -> None:
        try:
            await self.hass.services.async_call("switch", "turn_off", {"entity_id": SWITCH}, blocking=True)
        except Exception as err:  # noqa: BLE001 - the run still ends; the next tick tries the plug again
            _LOGGER.warning("Couldn't switch the heated airer off: %s", err)
        await self._finish(now)

    async def _finish(self, now: float) -> None:
        """A run is over. It only has to cool down if it (with any others in the last two hours) was on for 1 hour 30 minutes or more."""
        st = self._state
        run = st.get("run")
        runs = [r for r in (st.get("runs") or []) if r[1] > now - COOLDOWN_WINDOW_S]
        if run:
            runs.append([run["start"], now])
        st["runs"] = runs
        if needs_cooldown(runs, now):
            st["last_end"] = now
        st["run"] = None
        self._over = self._low = None

    # ---- what people do --------------------------------------------------------------

    async def async_start_run(self, minutes: int | None = None, normal_ok: bool = False, wait_cheap: bool = False) -> dict[str, Any]:
        """Start now for [minutes]. Cooling down, or the normal rate, answer with a reason instead of starting."""
        now = self._clock()
        st, s = self._state, self._settings
        minutes = minutes if minutes in DURATIONS else s["minutes"]
        avail, on = self._plug()
        if st.get("run") or on:
            return {"ok": True, "already": True}
        if not avail:
            raise ValueError("The heated airer's plug isn't answering")
        left = cooldown_left(now, st.get("last_end"))
        if left:
            return {"ok": False, "reason": "cooldown", "seconds": left}
        cheap = self._cheap()
        if wait_cheap:
            at = _iso_ts(cheap["start"])
            if at is None:
                raise ValueError("The next cheap rate isn't known")
            st["waiting"] = {"minutes": minutes, "by": "cheap", "not_before": at, "expires": _iso_ts(cheap["end"]) or at + LATE_ANSWER_S}
            await self._async_save()
            self._changed()
            return {"ok": True, "waiting": True}
        if s["cheap"] and cheap["known"] and cheap["on"] is False and not normal_ok:
            return {"ok": False, "reason": "normal_rate", "rate_p": cheap["rate_p"], "cheap_at": cheap["start"], "minutes": minutes}
        st["waiting"] = None
        await self._start(now, minutes, "manual")
        await self._async_save()
        self._changed()
        return {"ok": True}

    async def async_stop_run(self) -> dict[str, Any]:
        now = self._clock()
        st = self._state
        _avail, on = self._plug()
        st["waiting"] = None
        if st.get("run") or on:
            await self._stop(now, "manual")
        await self._async_save()
        self._changed()
        return {"ok": True}

    async def async_answer(self, minutes: int) -> dict[str, Any]:
        """The evening question: 60, 120 or 180 minutes to start at the set time, or 0 to skip. An answer can be changed until the start."""
        now = self._clock()
        st = self._state
        ask = st.get("ask")
        if ask is None and self._settings["daily"]:
            # Answered before the question was asked (or after it lapsed): this settles the next start, and it is not asked again.
            start = next_occurrence(self._local_now(), self._settings["time"])
            ask = st["ask"] = {"for": start.isoformat(), "answer": None, "sent": now}
            st["asked_for"] = start.isoformat()
        if not ask:
            raise ValueError("There is nothing to answer")
        if minutes and minutes not in DURATIONS:
            raise ValueError("Choose 1, 2 or 3 hours")
        ask["answer"] = int(minutes)
        at = _iso_ts(ask["for"]) or now
        await self._confirm(ask, int(minutes), now, at)
        if minutes and now >= at:
            await self._schedule(now)  # a late answer starts it now
        await self._async_save()
        self._changed()
        return self.status()

    async def _confirm(self, ask: dict[str, Any], minutes: int, now: float, at: float) -> None:
        """Say back what was chosen: when it will start and how long it will run (or that tonight is skipped)."""
        start = datetime.fromisoformat(ask["for"])
        clock = start.strftime("%H:%M")
        if not minutes:
            await self._notify("airer_scheduled", "Heated airer skipped", f"The heated airer won't start at {clock}.", ASK_TAG)
            return
        cheap = self._cheap()
        end_ts, why = run_end(at, minutes, self._settings["cheap"], _iso_ts(cheap["end"]) if cheap["on"] or at > now else None)
        end = datetime.fromtimestamp(end_ts, start.tzinfo).strftime("%H:%M")
        length = words_duration(minutes * 60)
        until = f", stopping at {end} when the cheap rate ends" if why == "cheap" else f", until {end}"
        if now >= at:
            text = f"The heated airer is starting now and will run for {length}{until}."
        else:
            text = f"The heated airer will start at {clock} and run for {length}{until}."
        await self._notify("airer_scheduled", "Heated airer confirmed", text, ASK_TAG)

    async def async_set_settings(self, change: dict[str, Any]) -> dict[str, Any]:
        self._settings = clean_settings(change, self._settings)
        await self._async_save()
        self._changed()
        return self.status()

    async def async_reset_cooldown(self) -> dict[str, Any]:
        """Let it start again now: forget the runs that made it cool down (an administrator's call; the rest period is a safety rule)."""
        self._state["last_end"] = None
        self._state["runs"] = []
        await self._async_save()
        self._changed()
        return self.status()

    async def async_dismiss_trip(self) -> None:
        self._state["trip"] = None
        await self._async_save()
        self._changed()

    # ---- telling people ------------------------------------------------------------------

    async def _alert(self, title: str, message: str, kind: str) -> None:
        self._state["trip"] = {"kind": kind, "title": title, "text": message, "ts": self._clock()}
        await self._notify("airer_alert", title, message, f"church-drive-airer-{kind}")

    async def _notify(self, kind: str, title: str, message: str, tag: str) -> None:
        people = self._people()
        if people is None:
            return
        try:
            await people.async_notify(kind, None, title, message, tag=tag)
        except Exception as err:  # noqa: BLE001 - the state is kept whether or not the notification went
            _LOGGER.warning("Couldn't send the heated airer notification: %s", err)

    # ---- what the apps see ---------------------------------------------------------------------

    def status(self) -> dict[str, Any]:
        now = self._clock()
        st, s = self._state, self._settings
        avail, on = self._plug()
        run = st.get("run")
        left = cooldown_left(now, st.get("last_end"))
        cheap = self._cheap()
        out: dict[str, Any] = {
            "available": self.hass.states.get(SWITCH) is not None, "plug": avail,
            "state": "on" if run else ("cooling" if left else ("off" if avail else "unavailable")),
            "settings": dict(s), "cheap": cheap, "now": now, "trip": st.get("trip"),
            "power": {"w": self._watts(), "a": _num(self.hass.states.get(CURRENT)), "v": _num(self.hass.states.get(VOLTAGE)), "kwh": _num(self.hass.states.get(ENERGY))},
            "run": None, "cooldown": None, "next": None, "ask": None, "waiting": st.get("waiting"),
            "durations": list(DURATIONS), "cooldown_minutes": COOLDOWN_S // 60, "longest_minutes": MAX_RUN_S // 60,
        }
        if run:
            remaining = max(0, run["end"] - now)
            total = max(1, run["end"] - run["start"])
            out["run"] = {"start": run["start"], "end": run["end"], "remaining": int(remaining), "minutes": run["minutes"], "by": run["by"],
                          "why": run.get("why", "done"), "fraction": round(remaining / total, 4), "words": words_duration(remaining)}
        if left:
            out["cooldown"] = {"left": left, "until": (st.get("last_end") or now) + COOLDOWN_S, "fraction": round(left / COOLDOWN_S, 4), "words": words_duration(left)}
        if s["daily"]:
            local = self._local_now()
            start = next_occurrence(local, s["time"])
            ask = st.get("ask")
            answered = ask["answer"] if ask and ask["for"] == start.isoformat() else None
            skipped = ask is None and st.get("asked_for") == start.isoformat()
            day = "today" if start.date() == local.date() else ("tomorrow" if start.date() == (local + timedelta(days=1)).date() else start.strftime("%A"))
            out["next"] = {"at": start.isoformat(), "time": s["time"], "day": "tonight" if (day == "tomorrow" and start.hour < 6) else day,
                           "minutes": s["minutes"], "answered": answered, "skipped": bool(skipped), "ask_at": ask_time_for(start, s["ask"]).isoformat()}
        ask = st.get("ask")
        if ask and ask["answer"] is None:
            out["ask"] = {"for": ask["for"], "time": s["time"], "minutes": list(DURATIONS)}
        return out
