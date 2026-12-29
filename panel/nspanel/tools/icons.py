#!/usr/bin/env python3
"""Writes the panel's icons as white SVG files from the house's own set (the panel tints them)."""
import json
import pathlib

HERE = pathlib.Path(__file__).resolve().parent
ICONS = json.loads((HERE / "../../../custom_components/church_drive/frontend/clive/icons.json").resolve().read_text())["icons"]
NAMES = ["airer", "bulb", "bulb-off", "bolt", "close", "flower", "fire", "leaf", "moon", "palette", "pause", "power", "cog", "ring", "message-alert", "sliders", "chevron", "clock", "update", "wifi-4", "shield-moon", "stop", "sun", "sun-half",
         "bulb-lit", "thermometer", "thermostat", "weather-cloudy", "weather-partly-cloudy", "weather-rainy", "weather-sunny", "weather-night"]

out = HERE.parent / "icons"
for name in NAMES:
    icon = ICONS.get(f"cd:{name}")
    if icon is None:
        print("missing", name)
        continue
    body = icon["p"].replace("currentColor", "#ffffff")
    (out / f"{name}.svg").write_text(
        f'<svg xmlns="http://www.w3.org/2000/svg" width="200" height="200" viewBox="0 0 200 200" fill="#ffffff" fill-rule="evenodd" color="#ffffff">{body}</svg>\n')
