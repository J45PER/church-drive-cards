"""The update list served to apps, panels and devices (`church_drive/tracks`, and `GET /api/church_drive/tracks`).

The newest version of each app is read from the repository's `<app>-v` releases (and the old shared `apps-v` ones) about every 6 hours and kept; tracks.json (shipped with the
integration) is the floor, so a failed read changes nothing. See tracks_logic.py and docs/RELEASE-TRACKS.md.
"""

from __future__ import annotations

import logging
import time
from pathlib import Path
from typing import Any

from aiohttp import web
from homeassistant.components.http import HomeAssistantView
from homeassistant.core import HomeAssistant
from homeassistant.helpers.aiohttp_client import async_get_clientsession

from .tracks_logic import REPO, build, latest_by_app, latest_ha_tag

_LOGGER = logging.getLogger(__name__)
REFRESH_S = 6 * 3600
RETRY_S = 15 * 60  # after a failed read
_STATE = "church_drive_tracks"


async def _github_latest(hass: HomeAssistant) -> dict[str, str | None]:
    """The newest release of each app GitHub knows, cached for REFRESH_S (RETRY_S after a failure). An empty answer when it can't be read."""
    state = hass.data.setdefault(_STATE, {"at": 0.0, "wait": 0, "latest": {}})
    if time.monotonic() - state["at"] < state["wait"]:
        return state["latest"]
    state["at"] = time.monotonic()
    try:
        resp = await async_get_clientsession(hass).get(
            f"https://api.github.com/repos/{REPO}/releases?per_page=100", headers={"Accept": "application/vnd.github+json"}, timeout=10)
        if resp.status != 200:
            raise ValueError(f"GitHub answered {resp.status}")
        found = latest_by_app(await resp.json())
        # keep what an earlier read found for an app this read could not see
        state["latest"] = {k: found.get(k) or (state["latest"] or {}).get(k) for k in found}
        state["wait"] = REFRESH_S
    except Exception as err:  # noqa: BLE001 - the shipped list is the fallback; never fail the caller
        _LOGGER.debug("Couldn't read the apps releases: %s", err)
        state["wait"] = RETRY_S
    return state["latest"]


async def async_latest_ha_tag(hass: HomeAssistant) -> str | None:
    """The newest Home Assistant release tag GitHub reports right now (not cached), or None when it can't be read."""
    try:
        resp = await async_get_clientsession(hass).get(
            f"https://api.github.com/repos/{REPO}/releases?per_page=30", headers={"Accept": "application/vnd.github+json"}, timeout=10)
        if resp.status != 200:
            raise ValueError(f"GitHub answered {resp.status}")
        return latest_ha_tag(await resp.json())
    except Exception as err:  # noqa: BLE001 - the caller falls back to the Marketplace's own answer
        _LOGGER.debug("Couldn't read the newest release: %s", err)
        return None


def _read_shipped() -> tuple[str, str]:
    base = Path(__file__).parent
    out = []
    for name in ("tracks.json", "compat.json"):
        try:
            out.append((base / name).read_text())
        except OSError:
            out.append("")
    return out[0], out[1]


async def async_tracks(hass: HomeAssistant) -> dict[str, Any]:
    """The update list, always (unreadable parts are null)."""
    tracks_text, compat_text = await hass.async_add_executor_job(_read_shipped)
    return build(tracks_text, compat_text, await _github_latest(hass))


class TracksView(HomeAssistantView):
    """The same list over HTTP, for panels and devices that have no websocket. Needs a Home Assistant token."""

    url = "/api/church_drive/tracks"
    name = "api:church_drive:tracks"
    requires_auth = True

    async def get(self, request: web.Request) -> web.Response:
        return self.json(await async_tracks(request.app["hass"]))
