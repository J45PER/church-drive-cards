#!/usr/bin/env python3
"""Writes ui.yaml, the panel's screens (454 x 320, the visible part of an EU NSPanel). Edit this and run it; don't edit ui.yaml."""
import pathlib
import re

HERE = pathlib.Path(__file__).resolve().parent
W, H = 454, 320
EDGE = 394  # the Home page's cards end here; the page buttons and counter are to the right, under the settings button
INK, SOFT, BRASS, FILL, ON = "0xF2F0EB", "0xA8A49B", "0xB8975A", "0xB8975A", "0xB8975A"  # one brass for everything
CARD = "0xFFFFFE"  # a white wash, so the pattern shows through (see OPA)
OPA = "14%"  # low enough for the pattern, solid enough to read
LIGHT = "0x9FA8DA"  # the panels theme colour (indigo), light enough to read
INDIGO = 0x3F51B5  # what a panel wears until its room has a colour
ICONS = {  # file -> sizes used
    "thermometer": [20, 26, 28], "thermostat": [20, 26], "fire": [14, 30], "pause": [14, 30], "leaf": [14], "close": [20, 24], "bulb": [26, 28], "bulb-off": [26], "power": [22], "message-alert": [26], "sliders": [14, 22], "ring": [28], "chevron": [14, 20], "chevron-up": [20], "clock": [24], "update": [28], "wifi-4": [24],
    "palette": [14], "device-network": [24], "device-server": [24], "homeassistant": [24], "eero": [24], "aqara": [24], "hue": [24], "airer": [28], "stop": [18], "sun": [22], "sun-half": [22], "bulb-lit": [22], "bolt": [22], "flower": [22], "moon": [22, 24, 30], "shield-moon": [22],
    "weather-cloudy": [22, 56], "weather-partly-cloudy": [22, 56], "weather-rainy": [22, 56], "weather-sunny": [22, 56], "weather-night": [22, 56], "clive-satellites": [28],
}
SCENE_PALETTE = ("palette", 22)
SCENES = [("Bright", "sun"), ("Cool bright", "sun"), ("Dimmed", "sun-half"), ("Concentrate", "bulb-lit"), ("Energise", "bolt"), ("Relax", "flower"),
          ("Late glow", "moon"), ("Moonlight", "shield-moon"), ("Cyber Fidelity", "palette")]
ICONS["palette"].append(22)


def iid(name, size):
    return f"i_{name.replace('-', '_')}_{size}"


def img(name, size, colour=INK, extra=""):
    return f"image: {{src: {iid(name, size)}, image_recolor: {colour}, image_recolor_opa: cover{extra}}}"


def label(text, font, colour=INK, extra=""):
    return f'label: {{text: "{text}", text_font: {font}, text_color: {colour}{extra}}}'


def box(x, y, w, h, colour=CARD, radius=16, extra="", children=(), click="false"):
    head = [f"obj:", f"    x: {x}", f"    y: {y}", f"    width: {w}", f"    height: {h}", f"    bg_color: {colour}", f"    radius: {radius}",
            *([f"    bg_opa: {OPA}"] if colour == CARD else []), "    border_width: 0", "    pad_all: 0", "    scrollable: false", f"    clickable: {click}"]
    if extra:
        head += ["    " + e for e in extra.split("\n")]
    if children:
        head.append("    widgets:")
        head += ["      - " + c.replace("\n", "\n        ") for c in children]
    return "\n".join(head)


def button(x, y, w, h, on_click, children, colour=CARD, radius=16, ident=None):
    lines = ["button:", f"    x: {x}", f"    y: {y}", f"    width: {w}", f"    height: {h}", f"    bg_color: {colour}", f"    radius: {radius}",
             "    shadow_width: 0", "    border_width: 0", "    pad_all: 0"]
    if colour == CARD:
        lines.append(f"    bg_opa: {OPA}")
    if ident:
        lines.insert(1, f"    id: {ident}")
    lines.append("    on_click:")
    lines += ["      " + a for a in on_click.split("\n")]
    lines.append("    widgets:")
    lines += ["      - " + c.replace("\n", "\n        ") for c in children]
    return "\n".join(lines)


def slider(n, y):
    """A room's light slider, 0 to 100 in fives (20 steps); Home Assistant says how many there are, what they're called and where they go."""
    return "\n".join([
        "slider:", f"    id: slider{n}", "    hidden: true", "    x: 8", f"    y: {y}", f"    width: {EDGE - 66}", "    height: 50", "    min_value: 0", "    max_value: 20",
        f"    bg_color: {CARD}", f"    bg_opa: {OPA}", "    radius: 16", "    pad_all: 0",
        f"    indicator: {{bg_color: {ON}, radius: 16}}",  # the same brass as the power button when it's on
        "    knob: {bg_opa: transp, shadow_width: 0, border_width: 0, pad_all: 0}",
        "    on_value:", f"      - script.execute: {{id: slider_moved, n: {n}}}",
        "    on_release:", f"      - script.execute: {{id: slider_set, n: {n}}}",
        "    widgets:",
        f'      - label: {{id: name{n}, text: "", align: left_mid, x: 18, text_font: f16b, text_color: {INK}}}',
        f'      - label: {{id: value{n}, text: "Off", align: right_mid, x: -18, text_font: f16, text_color: {SOFT}}}',
    ])


def power(n, y):
    """The slider's on and off button: amber while its lights are on."""
    return "\n".join([
        "button:", f"    id: power{n}", "    hidden: true", f"    x: {EDGE - 50}", f"    y: {y}", "    width: 50", "    height: 50", f"    bg_color: {CARD}", f"    bg_opa: {OPA}",
        "    radius: 16", "    shadow_width: 0", "    border_width: 0", "    pad_all: 0", "    on_click:", f"      - script.execute: {{id: slider_power, n: {n}}}",
        "    widgets:", "      - " + img("power", 22, INK, f", id: power_icon{n}, align: center"),
    ])


def pill(x, w, children):
    return box(x, 8, w, 36, CARD, 18, children=children)


def knock(ident, icon, x, visible):
    """A white circle with the state's icon knocked out of it."""
    return box(x, 6, 24, 24, "0xDADAD8", 12, extra=f"id: {ident}\nhidden: {'false' if visible else 'true'}",
               children=[img(icon, 14, "0x0E0F0F", ", align: center")])


def home():
    widgets = [
        label("--:--", "f28", INK, ', id: clock_small, x: 10, y: 6'),
        label("", "f12", SOFT, ', id: date_small, x: 10, y: 38'),
        pill(98, 72, [img("weather-partly-cloudy", 22, INK, ", id: weather_small, align: left_mid, x: 8"),
                      label("--", "f16b", INK, ", id: outside_small, align: right_mid, x: -8")]),
        pill(176, 94, [img("thermometer", 20, INK, ", align: left_mid, x: 6"), label("--", "f16b", INK, ", id: inside_small, align: right_mid, x: -8")]),
        pill(276, 120, [img("thermostat", 20, INK, ", align: left_mid, x: 8"), label("--", "f16b", INK, ", id: target_small, align: left_mid, x: 34"),
                        knock("state_heat", "fire", 90, False), knock("state_idle", "pause", 90, True), knock("state_eco", "leaf", 90, False)]),
        button(402, 4, 44, 44, "- script.execute: open_settings", [img("sliders", 22, INK, ", align: center")], radius=14),
        box(8, 54, W - 16, 1, BRASS, 0, extra="bg_opa: 35%"),
        *[slider(n, 62 + 56 * n) for n in range(4)],
        *[power(n, 62 + 56 * n) for n in range(4)],
        airer_card(),
        *[heat_card(n) for n in range(2)],
        *[device_row(n) for n in range(4)],
        *[page_dot(n) for n in range(7)],
        page_arrow("page_up", "chevron-up", -1, 62),
        page_arrow("page_down", "chevron", 1, 230),
        airer_pick(),
        airer_ask(),
    ]
    return widgets


def airer_card():
    """The airer: tonight's switch, how long, and Start, Stop or Cancel."""
    half = (EDGE - 8 - 20 - 8) // 2
    return box(8, 174, EDGE - 8, 108, CARD, 16, extra="id: airer_card\nhidden: true", children=[
        img("airer", 28, SOFT, ", id: airer_icon, x: 16, y: 14"),
        label("Airer", "f16b", INK, ", x: 54, y: 8"),
        label("Off", "f12", SOFT, ", id: airer_line, x: 54, y: 30"),
        label("Tonight", "f12", SOFT, ", x: 266, y: 21"),
        button(318, 8, 50, 40, "- script.execute: airer_tonight", [
            box(2, 6, 46, 28, "0x55544F", 14, extra="id: tonight_track"),
            box(6, 10, 20, 20, "0xF2F0EB", 10, extra="id: tonight_knob"),
        ], colour="0x000000", ident="tonight_btn") .replace("    bg_color: 0x000000\n", "    bg_opa: transp\n"),
        button(10, 56, half, 44, "- lvgl.widget.show: airer_durations", [
            label("2 hours", "f14b", INK, ", id: airer_length, align: center, x: -10"),
            img("chevron", 14, BRASS, ", align: center, x: 34"),
        ], radius=14),
        button(18 + half, 56, half, 44, "- script.execute: airer_go", [
            label("Start", "f14b", INK, ", id: airer_go_text, align: center"),
        ], radius=14, ident="airer_go_btn"),
    ])


def heat_card(n):
    """A thermostat: what it reads, the temperature it's set to, and Heat, Eco and Off."""
    w = (EDGE - 8 - 20 - 16) // 3
    modes = [button(10 + i * (w + 8), 56, w, 44, f'- script.execute: {{id: heat_tap, n: {n}, what: "{what}"}}',
                    [label(text, "f14b", INK, f", id: heat{n}_{what}_text, align: center")], radius=14, ident=f"heat{n}_{what}")
             for i, (text, what) in enumerate((("Heat", "heat"), ("Eco", "eco"), ("Off", "off")))]
    steps = [button(x, 8, 44, 40, f'- script.execute: {{id: heat_tap, n: {n}, what: "{what}"}}', [label(text, "f22b", INK, ", align: center")], radius=12)
             for x, text, what in ((222, "−", "down"), (318, "+", "up"))]
    return box(8, 62, EDGE - 8, 108, CARD, 16, extra=f"id: heat{n}\nhidden: true", children=[
        img("thermostat", 26, SOFT, ", x: 16, y: 14"),
        label("", "f16b", INK, f", id: heat{n}_name, x: 54, y: 8"),
        label("", "f12", SOFT, f", id: heat{n}_line, x: 54, y: 30"),
        steps[0],
        label("--", "f16b", INK, f", id: heat{n}_set, align: top_mid, x: 103, y: 19"),
        steps[1],
        *modes,
    ])


def device_row(n):
    """A device's health on one line: its icon and name, one detail, and whether it answers."""
    return box(8, 62, EDGE - 8, 50, CARD, 16, extra=f"id: dev{n}\nhidden: true", children=[
        img("device-server", 24, SOFT, f", id: dev{n}_icon, align: left_mid, x: 16"),
        label("", "f16b", INK, f", id: dev{n}_name, align: left_mid, x: 52"),
        label("", "f12", SOFT, f", id: dev{n}_detail, align: right_mid, x: -92"),
        label("", "f14b", INK, f", id: dev{n}_state, align: right_mid, x: -32"),
        box(EDGE - 8 - 24, 20, 10, 10, "0x7BC98F", 5, extra=f"id: dev{n}_dot"),
    ])


def page_dot(n):
    """The page counter down the right edge, as on the watch: the page you're on is the long one."""
    return box(420, 170, 8, 8, "0xFFFFFF", 4, extra=f"id: dot{n}\nhidden: true")


def page_arrow(ident, icon, by, y):
    """A page button, one row high, level with the top or bottom row, for when a swipe lands on a slider or a button.
    The page script greys it out where there is no page that way."""
    return button(402, y, 44, 50, f"- script.execute: {{id: turn_page, by: {by}}}", [img(icon, 20, INK, ", align: center")],
                  ident=ident).replace("    shadow_width: 0\n", "    hidden: true\n    shadow_width: 0\n")


def chosen(x, y, w, h, text, ident, on_click):
    """A button in a popup or a row of choices; the chosen one is brass."""
    return button(x, y, w, h, on_click, [label(text, "f14b", INK, f", id: {ident}_text, align: center")], colour="0x262927", radius=12, ident=ident)


def popup(ident, x, y, w, choices):
    h = len(choices) * 44 + 4
    return box(x, y, w, h, "0x262927", 16, extra=f"id: {ident}\nhidden: true\nshadow_width: 18\nshadow_color: 0x000000\nshadow_opa: 55%",
               children=[chosen(4, 4 + n * 44, w - 8, 40, text, f"{ident}{n}", action) for n, (text, action) in enumerate(choices)])


def airer_pick():
    return popup("airer_durations", 18, 90, 211, [(text, f"- script.execute: {{id: airer_minutes, minutes: {m}}}") for text, m in (("1 hour", 60), ("2 hours", 120), ("3 hours", 180))])


def airer_ask():
    """Starting outside the cheap rate asks first, as the app does."""
    return box(0, 0, W, H - 29, "0x1B1D1C", 0, extra="id: airer_confirm\nhidden: true", click="true", children=[
        label("It isn't the cheap rate", "f22b", INK, ", align: top_mid, y: 62"),
        label("", "f16", SOFT, ", id: confirm_text, align: top_mid, y: 108"),
        button(40, 170, 180, 56, "- lvgl.widget.hide: airer_confirm", [label("Cancel", "f16b", INK, ", align: center")], colour="0x262927", radius=16),
        button(234, 170, 180, 56, "- script.execute: airer_start_now", [label("Start now", "f16b", "0x0E0F0F", ", align: center")], colour=ON, radius=16),
    ])


def sheet(title, widgets, extra=()):
    """A full page over Home: its name, a close button and whatever it holds."""
    return [label(title, "f22b", INK, ", x: 12, y: 14"), *extra,
            button(402, 6, 44, 44, "- lvgl.page.show: home_page", [img("close", 20, INK, ", align: center")], colour="0x262927", radius=14),
            *widgets]


def bright_bar(ident, y, h):
    return "\n".join([
        "slider:", f"    id: {ident}", "    x: 8", f"    y: {y}", f"    width: {W - 16}", f"    height: {h}", "    min_value: 2", "    max_value: 20",
        f"    bg_color: {CARD}", f"    bg_opa: {OPA}", "    radius: 16", "    pad_all: 0",
        f"    indicator: {{bg_color: {FILL}, radius: 16}}",
        "    knob: {bg_opa: transp, shadow_width: 0, border_width: 0, pad_all: 0}",
        "    on_value:", f"      - lambda: 'const int p = lv_slider_get_value(id({ident})) * 5; lv_label_set_text_fmt(id({ident}_value), \"%d%%\", p); id(split_text)->execute({4 if ident == "bright_set" else 5});'",
        "    on_release:", f"      - script.execute: {{id: set_bright, percent: !lambda 'return lv_slider_get_value(id({ident})) * 5;'}}",
        "    widgets:",
        f'      - label: {{id: {ident}_name, text: "Screen brightness", align: left_mid, x: 18, text_font: f16b, text_color: {INK}}}',
        f'      - label: {{id: {ident}_value, text: "80%", align: right_mid, x: -18, text_font: f16, text_color: {INK}}}',
    ])


def row(y, icon, children, ident_icon=""):
    return box(8, y, W - 16, 52, CARD, 16, children=[img(icon, 24, BRASS, ", align: left_mid, x: 14" + ident_icon), *children])


def switch(x, y, ident, on_click):
    return button(x, y, 50, 40, on_click, [
        box(2, 6, 46, 28, "0x55544F", 14, extra=f"id: {ident}_track"),
        box(6, 10, 20, 20, "0xF2F0EB", 10, extra=f"id: {ident}_knob"),
    ], colour="0x000000").replace("    bg_color: 0x000000\n", "    bg_opa: transp\n")


def settings():
    idle = row(114, "clock", [
        label("Idle screen after", "f14b", INK, ", align: left_mid, x: 48"),
        *[chosen(238 + n * 66, 6, 62, 40, text, f"idle{n}", f"- script.execute: {{id: set_idle, seconds: {s}}}") for n, (text, s) in enumerate((("30 s", 30), ("1 min", 60), ("5 min", 300)))],
    ])
    night = row(172, "moon", [
        label("Night dim", "f14b", INK, ", align: left_mid, x: 48"),
        chosen(176, 6, 80, 40, "22:00", "night_from_btn", "- lvgl.widget.show: night_froms"),
        label("to", "f12", SOFT, ", x: 264, y: 18"),
        chosen(284, 6, 80, 40, "07:00", "night_to_btn", "- lvgl.widget.show: night_tos"),
        switch(378, 6, "night", "- script.execute: night_flip"),
    ])
    about = row(230, "wifi-4", [
        label("", "f14b", INK, ", id: about_name, x: 48, y: 8"),
        label("Version ${version}", "f12", SOFT, ", id: about_line, x: 48, y: 30"),
        button(312, 6, 120, 40, "- script.execute: restart_tap", [label("Restart", "f14b", INK, ", id: restart_btn_text, align: center")],
               colour="0x55544F", radius=12, ident="restart_btn"),
    ])
    froms = popup("night_froms", 184, 40, 92, [(f"{h}:00", f"- script.execute: {{id: set_night_from, at: \"{h}:00\"}}") for h in (21, 22, 23)])
    tos = popup("night_tos", 292, 40, 92, [(f"0{h}:00", f"- script.execute: {{id: set_night_to, at: \"0{h}:00\"}}") for h in (6, 7, 8)])
    return sheet("Settings", [bright_bar("bright_set", 56, 52), idle, night, about, froms, tos])


def note(n):
    return box(8, 56 + n * 72, W - 16, 64, "0x262927", 16, extra=f"id: note{n}\nhidden: true", children=[
        button(0, 0, 300, 64, f"- script.execute: {{id: note_dismiss, n: {n}}}", [
            img("ring", 28, INK, f", id: note_icon{n}, align: left_mid, x: 14"),
            label("", "f16b", INK, f", id: note_title{n}, x: 56, y: 13"),
            label("", "f12", "0xD6D3CC", f", id: note_sub{n}, x: 56, y: 36"),
        ], colour="0x000000").replace("    bg_color: 0x000000\n", "    bg_opa: transp\n"),
        button(324, 10, 104, 44, f"- script.execute: {{id: note_act, n: {n}}}", [label("", "f14b", INK, f", id: note_do{n}, align: center")], radius=12, ident=f"note_btn{n}"),
    ])


def update_ask():
    """New panel software waits for a yes here (or the button in Clive Satellites)."""
    return box(0, 0, W, H - 29, "0x1B1D1C", 0, extra="id: update_confirm\nhidden: true", click="true", children=[
        label("Update this panel?", "f22b", INK, ", align: top_mid, y: 62"),
        label("It restarts when done. Keep the power on.", "f16", SOFT, ", align: top_mid, y: 108"),
        button(40, 170, 180, 56, "- lvgl.widget.hide: update_confirm", [label("Cancel", "f16b", INK, ", align: center")], colour="0x262927", radius=16),
        button(234, 170, 180, 56, "- lvgl.widget.hide: update_confirm\n- script.execute: install_update", [label("Update now", "f16b", "0x0E0F0F", ", align: center")], colour=ON, radius=16),
    ])


def notes():
    clear = button(296, 6, 98, 44, "- script.execute: notes_clear", [label("Clear all", "f14b", INK, ", align: center")], colour="0x262927", radius=14, ident="notes_clear_btn")
    return sheet("Notifications", [*[note(n) for n in range(3)], label("All clear", "f16", SOFT, ", id: all_clear, align: top_mid, y: 150"), update_ask()], extra=[clear])


def tile(n, icon, name, on_click):
    w = (W - 32) // 3
    return button(8 + n * (w + 8), 128, w, 156, on_click, [
        img(icon, 30, INK, f", id: tile{n}_icon, align: center, y: -34"),
        label(name, "f14b", INK, f", id: tile{n}_name, align: center, y: 10"),
        label("Off", "f12", SOFT, f", id: tile{n}_sub, align: center, y: 32"),
    ], colour="0x262927", ident=f"tile{n}")


def quick():
    return sheet("Quick settings", [bright_bar("bright_quick", 56, 64), tile(0, "moon", "Night dim", "- script.execute: night_now_flip"),
                                    tile(1, "pause", "Do not disturb", "- script.execute: dnd_flip"), tile(2, "fire", "Heating boost", "- script.execute: boost_flip")])


def scenes():
    out = []
    cw, ch = (W - 32) // 3, 70
    for n in range(9):
        x, y = 8 + (n % 3) * (cw + 8), 54 + (n // 3) * (ch + 8)
        out.append(button(x, y, cw, ch, "- script.execute: {id: tell_ha, action: scene, card: 0, value: !lambda 'return std::string(lv_label_get_text(id(scene_name%d)));'}\n- script.execute: {id: show_scene, scene: !lambda 'return std::string(lv_label_get_text(id(scene_name%d)));'}\n- lvgl.page.show: home_page" % (n, n),
                          [img("palette", 22, BRASS, f", id: scene_icon{n}, align: center, y: -12"), label("", "f14b", INK, f", id: scene_name{n}, align: center, y: 16")],
                          ident=f"scene{n}"))
    return [label("Scenes", "f22b", INK, ", x: 12, y: 14")] + out


def holder(ident, x, y, size):
    """An empty square that draw.yaml draws into."""
    return f"obj: {{id: {ident}, x: {x}, y: {y}, width: {size}, height: {size}, bg_opa: transp, border_width: 0, pad_all: 0, scrollable: false, clickable: false}}"


def boot():
    """Starting up: the Clive mark turns into the panel's icon (draw.yaml, boot_frame)."""
    return [
        holder("boot_mark", 161, 56, 132),
        label("Clive", "f28b", INK, ", x: 154, y: 200"),
        label("Panel", "f28r", INK, ", id: boot_word, x: 228, y: 200, text_opa: transp"),
        label("NS Dual · ${version}", "f12", SOFT, ", id: boot_version, align: top_mid, y: 248, text_opa: transp"),
        # The loading bar: it carries on moving after the animation, until the cards and readings are in.
        box(127, 282, 200, 4, "0xFFFFFF", 2, extra="bg_opa: 22%"),
        box(127, 282, 1, 4, "0xFFFFFF", 2, extra="id: boot_bar"),
    ]


def updating():
    return [
        holder("update_mark", 175, 62, 104),
        label("Updating", "f22", INK, ", align: top_mid, y: 178"),
        # The same white loading bar as starting up.
        box(127, 223, 200, 4, "0xFFFFFF", 2, extra="id: update_track\nbg_opa: 22%"),
        box(127, 223, 1, 4, "0xFFFFFF", 2, extra="id: update_bar\nhidden: true"),
        label("Keep the power on", "f12", SOFT, ", id: update_text, align: top_mid, y: 243"),
    ]


def setup():
    """First start: the code Clive Satellites scans (or types) to set the panel up."""
    return [
        holder("setup_mark", 123, 15, 22),
        label("Clive Panel", "f18b", INK, ", x: 154, y: 15"),
        box(256, 17, 1, 18, LIGHT, 0, extra="bg_opa: 70%"),
        label("NS Dual", "f18", LIGHT, ", x: 266, y: 15"),
        box(16, 50, W - 32, 1, "0xFFFFFF", 0, extra="bg_opa: 22%"),
        label("Set up this panel with", "f14", SOFT, ", align: top_mid, y: 60"),
        img("clive-satellites", 28, INK, ", x: 122, y: 83"),
        label("Clive", "f16b", INK, ", x: 160, y: 87"),
        label("Satellite Manager", "f16", INK, ", x: 202, y: 87"),
        box(41, 119, 372, 180, "0xFFFFFF", 18),
        holder("qr_holder", 57, 135, 148),
        # Kept, unseen, so the QR code maker is in the firmware; qr_holder is what's shown.
        "qrcode: {id: pair_qr, x: 0, y: 0, size: 21, text: clive, hidden: true}",
        label("Scan the QR code", "f14", "0x000000", ", x: 225, y: 135"),
        label("or enter the pairing number", "f14", "0x000000", ", x: 225, y: 154"),
        label("--- ---", "f46", "0x000000", ", id: pair_code, x: 223, y: 195"),
        label("Version ${version}", "f12", "0x000000", ", id: build_line, x: 225, y: 269"),
        label("Waiting for Wi-Fi", "f12", SOFT, ", id: pair_status, align: top_mid, y: 302"),
    ]


def guide(widgets_right):
    return [
        box(0, H - 29, W, 1, "0xFFFFFF", 0, extra="bg_opa: 20%"),
        box(W // 2, H - 28, 1, 28, "0xFFFFFF", 0, extra="bg_opa: 20%"),
        *widgets_right,
    ]


def listed(widgets, indent):
    pad = " " * indent
    return "\n".join(pad + "- " + w.replace("\n", "\n" + pad + "  ") for w in widgets)


GROUND = """      bg_color: 0x0E0F0F
      pad_all: 0
      scrollable: false"""


# Tide, one of the apps' background patterns (tools/gen-backgrounds.mjs): four wave shapes on a 200 x 412 page, with their strength.
def tide():
    """The shapes as points on the panel, stretched across it the way the signed-off mock-up covered it."""
    text = (HERE / "../../../tools/gen-backgrounds.mjs").resolve().read_text()
    block = text.split("tide: [", 1)[1].split("\n  ],", 1)[0]
    shapes = []
    for d, opacity in re.findall(r"\['([^']+)', ([0-9.]+)\]", block):
        points, at, start = [], (0.0, 0.0), (0.0, 0.0)
        for cmd, rest in re.findall(r"([MLCHVZ])([^MLCHVZ]*)", d):
            n = [float(v) for v in re.findall(r"-?[0-9.]+", rest)]
            if cmd in "ML":
                at = (n[0], n[1])
                start = at if cmd == "M" else start
                points.append(at)
            elif cmd == "H":
                at = (n[0], at[1])
                points.append(at)
            elif cmd == "V":
                at = (at[0], n[0])
                points.append(at)
            elif cmd == "Z":
                at = start
            else:
                for i in range(0, len(n), 6):
                    p = [at, (n[i], n[i + 1]), (n[i + 2], n[i + 3]), (n[i + 4], n[i + 5])]
                    for k in range(1, 13):
                        t = k / 12
                        points.append(tuple((1 - t) ** 3 * p[0][j] + 3 * (1 - t) ** 2 * t * p[1][j] + 3 * (1 - t) * t * t * p[2][j] + t ** 3 * p[3][j] for j in (0, 1)))
                    at = p[3]
        # The wide drawing is the 200 x 412 one stretched to 640 x 360, then covering the screen.
        k = H / 360
        shapes.append(([((x * 640 / 200) * k - (640 * k - W) / 2, y * 360 / 412 * k) for x, y in points], float(opacity)))
    return shapes


def draw():
    """draw.yaml: the pictures the panel makes itself (tools/draw.tpl.yaml), with the pattern's points put in."""
    shapes = tide()
    points = ", ".join(f"{{{x:.0f},{y:.0f}}}" for shape, _ in shapes for x, y in shape)
    ends, total = [], 0
    for shape, _ in shapes:
        total += len(shape)
        ends.append(total)
    text = (HERE / "draw.tpl.yaml").read_text()
    return (text.replace("@POINTS@", points).replace("@ENDS@", ", ".join(map(str, ends))).replace("@COUNT@", str(len(shapes)))
            .replace("@STRENGTH@", ", ".join(f"{o * 0.16:.3f}f" for _, o in shapes)).replace("@INDIGO@", f"0x{INDIGO:06X}"))


def build():
    images = "\n".join(
        f"  - {{file: '${{icons}}/{name}.svg', id: {iid(name, s)}, resize: {s}x{s}, type: GRAYSCALE, transparency: alpha_channel}}"
        for name, sizes in ICONS.items() for s in sorted(set(sizes)))
    # The firmware has to fit its half of 4MB, so the large fonts carry only the characters they show.
    fonts = "\n".join(
        f'  - {{file: "gfonts://Instrument Sans@{weight}", id: {ident}, size: {size}, bpp: 4, ' +
        (f'glyphsets: [], glyphs: "{"".join(dict.fromkeys(only))}"}}' if only else 'glyphsets: [GF_Latin_Kernel], glyphs: "°·↓↑−"}')
        for ident, size, weight, only in [("f12", 12, 400, ""), ("f14b", 14, 600, ""), ("f16", 16, 400, ""), ("f16b", 16, 600, ""),
                                          ("f22", 22, 400, ""), ("f22b", 22, 600, ""), ("f26", 26, 400, "0123456789.-°"),
                                          ("f28", 28, 400, "0123456789:-"), ("f96", 96, 400, "0123456789:-"), ("f36", 36, 400, "0123456789.- °"), ("f14", 14, 400, ""),
                                          ("f18", 18, 400, "NS Dual"), ("f18b", 18, 600, "Clive Panel"), ("f28r", 28, 400, "Panel"), ("f28b", 28, 700, "Clive"),
                                          ("f46", 46, 600, "0123456789P- ")])
    idle = [
        label("--:--", "f96", "0xFFFFFF", ", id: clock_big, align: top_mid, x: -44, y: 46"),
        img("weather-partly-cloudy", 56, "0xFFFFFF", ", id: weather_big, align: top_mid, x: 128, y: 56"),
        label("--", "f36", "0xFFFFFF", ", id: outside_big, align: top_mid, x: 128, y: 114"),
        label("", "f22", "0xFFFFFF", ", id: date_big, align: top_mid, y: 166"),
        box(70, 206, 314, 36, "0x000000", 0, children=[
            img("thermometer", 26, "0xFFFFFF", ", align: left_mid, x: 28"), label("--", "f26", "0xFFFFFF", ", id: inside_big, align: left_mid, x: 60"),
            img("thermostat", 26, "0xFFFFFF", ", align: left_mid, x: 184"), label("--", "f26", "0xFFFFFF", ", id: target_big, align: left_mid, x: 216"),
            knock("big_heat", "fire", 262, False), knock("big_idle", "pause", 262, True), knock("big_eco", "leaf", 262, False),
        ]),
    ]
    # Idle is one large button so the first tap only wakes the screen.
    # The idle screen keeps the guide to the two buttons under it, as on the cards.
    idle += guide([
        img("message-alert", 26, "0xFFFFFF", ", x: 74, y: 293"),
        box(126, H - 25, 22, 22, "0xDADAD8", 11, children=[img("sliders", 14, "0x0E0F0F", ", align: center")]),
        img("bulb-off", 26, "0xFFFFFF", ", id: idle_off_icon, x: 300, y: 293"),
        img("bulb", 26, "0xFFFFFF", ", id: idle_on_icon, x: 300, y: 293, hidden: true"),
        box(352, H - 25, 22, 22, "0xDADAD8", 11, children=[img("palette", 14, "0x0E0F0F", ", align: center")]),
    ])
    wake = button(0, 0, W, H, "- lvgl.page.show: home_page\n- script.execute: {id: apply_brightness, asleep: false}", idle, "0x000000", 0)
    right_home = guide([
        img("message-alert", 26, "0xFFFFFF", ", x: 74, y: 293"),
        box(126, H - 25, 22, 22, "0xDADAD8", 11, children=[img("sliders", 14, "0x0E0F0F", ", align: center")]),
        img("bulb-off", 26, "0xFFFFFF", ", id: all_off_icon, x: 300, y: 293"),
        img("bulb", 26, "0xFFFFFF", ", id: all_on_icon, x: 300, y: 293, hidden: true"),
        box(352, H - 25, 22, 22, "0xDADAD8", 11, children=[img("palette", 14, "0x0E0F0F", ", align: center")]),
    ])
    both_close = guide([img("close", 24, "0xFFFFFF", ", x: 101, y: 294"), img("close", 24, "0xFFFFFF", ", x: 328, y: 294")])
    return f"""# Written by tools/gen.py: edit that, not this.
image:
{images}

font:
{fonts}

lvgl:
  id: panel_ui
  on_idle:
    timeout: !lambda "return id(idle_ms);"
    then:
      - if:
          condition: {{lambda: "return id(paired);"}}
          then:
            - script.execute: {{id: turn_page, by: -99}}
            - lvgl.page.show: idle_page
            - script.execute: {{id: apply_brightness, asleep: true}}
  pages:
    - id: boot_page
      skip: true
{GROUND}
      widgets:
{listed(boot(), 8)}
    - id: idle_page
      bg_color: 0x000000
      pad_all: 0
      scrollable: false
      widgets:
{listed([wake], 8)}
    - id: home_page
{GROUND}
      on_swipe_up:
        - script.execute: {{id: turn_page, by: 1}}
      on_swipe_down:
        - script.execute: {{id: turn_page, by: -1}}
      widgets:
{listed(home() + right_home, 8)}
    - id: scenes_page
      skip: true
{GROUND}
      widgets:
{listed(scenes() + both_close, 8)}
    - id: settings_page
      skip: true
{GROUND}
      widgets:
{listed(settings() + both_close, 8)}
    - id: notes_page
      skip: true
{GROUND}
      widgets:
{listed(notes() + both_close, 8)}
    - id: quick_page
      skip: true
{GROUND}
      widgets:
{listed(quick() + both_close, 8)}
    - id: setup_page
      skip: true
{GROUND}
      widgets:
{listed(setup(), 8)}
    - id: update_page
      skip: true
{GROUND}
      widgets:
{listed(updating(), 8)}
"""


(HERE.parent / "ui.yaml").write_text(build())
(HERE.parent / "draw.yaml").write_text(draw())
