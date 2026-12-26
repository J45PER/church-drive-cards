#!/usr/bin/env python3
"""Writes ui.yaml, the panel's screens (454 x 320, the visible part of an EU NSPanel). Edit this and run it; don't edit ui.yaml."""
import pathlib

HERE = pathlib.Path(__file__).resolve().parent
W, H = 454, 320
INK, SOFT, BRASS, FILL, ON = "0xF2F0EB", "0xA8A49B", "0xB8975A", "0x6E5C36", "0xF2C464"
CARD = "0x262B29"  # the 8% white wash over the panel's ground, as a solid colour
ICONS = {  # file -> sizes used
    "thermometer": [20, 26], "thermostat": [20, 26], "fire": [14], "pause": [14], "leaf": [14], "close": [24], "bulb": [26], "bulb-off": [26],
    "palette": [14], "airer": [28], "stop": [18], "sun": [22], "sun-half": [22], "bulb-lit": [22], "bolt": [22], "flower": [22], "moon": [22], "shield-moon": [22],
    "weather-cloudy": [22, 56], "weather-partly-cloudy": [22, 56], "weather-rainy": [22, 56], "weather-sunny": [22, 56], "weather-night": [22, 56], "clive-satellites": [34],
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
            "    border_width: 0", "    pad_all: 0", "    scrollable: false", f"    clickable: {click}"]
    if extra:
        head += ["    " + e for e in extra.split("\n")]
    if children:
        head.append("    widgets:")
        head += ["      - " + c.replace("\n", "\n        ") for c in children]
    return "\n".join(head)


def button(x, y, w, h, on_click, children, colour=CARD, radius=16, ident=None):
    lines = ["button:", f"    x: {x}", f"    y: {y}", f"    width: {w}", f"    height: {h}", f"    bg_color: {colour}", f"    radius: {radius}",
             "    shadow_width: 0", "    border_width: 0", "    pad_all: 0"]
    if ident:
        lines.insert(1, f"    id: {ident}")
    lines.append("    on_click:")
    lines += ["      " + a for a in on_click.split("\n")]
    lines.append("    widgets:")
    lines += ["      - " + c.replace("\n", "\n        ") for c in children]
    return "\n".join(lines)


def slider(n, y):
    """A room's light slider; Home Assistant says how many there are, what they're called and where they go."""
    return "\n".join([
        "slider:", f"    id: slider{n}", "    hidden: true", "    x: 8", f"    y: {y}", f"    width: {W - 16}", "    height: 50", "    min_value: 0", "    max_value: 100",
        f"    bg_color: {CARD}", "    bg_opa: cover", "    radius: 16", "    pad_all: 0",
        f"    indicator: {{bg_color: {FILL}, radius: 16}}",
        "    knob: {bg_opa: transp, shadow_width: 0, border_width: 0, pad_all: 0}",
        "    on_release:", f"      - script.execute: {{id: tell_ha, action: level, card: !lambda 'return id(card_of)[{n}];', value: !lambda 'return to_string((int) x);'}}",
        "    widgets:",
        f'      - label: {{id: name{n}, text: "", align: left_mid, x: 18, text_font: f16b, text_color: {INK}}}',
        f'      - label: {{id: value{n}, text: "Off", align: right_mid, x: -18, text_font: f16, text_color: {SOFT}}}',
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
        pill(112, 78, [img("weather-partly-cloudy", 22, INK, ", id: weather_small, align: left_mid, x: 10"),
                       label("--", "f16b", INK, ", id: outside_small, align: right_mid, x: -10")]),
        pill(198, 104, [img("thermometer", 20, INK, ", align: left_mid, x: 8"), label("--", "f16b", INK, ", id: inside_small, align: right_mid, x: -10")]),
        pill(310, 136, [img("thermostat", 20, INK, ", align: left_mid, x: 10"), label("--", "f16b", INK, ", id: target_small, align: left_mid, x: 36"),
                        knock("state_heat", "fire", 104, False), knock("state_idle", "pause", 104, True), knock("state_eco", "leaf", 104, False)]),
        box(8, 54, W - 16, 1, BRASS, 0, extra="bg_opa: 35%"),
        *[slider(n, 62 + 56 * n) for n in range(4)],
        box(8, 174, W - 16, 108, CARD, 16, extra="id: airer_card\nhidden: true", children=[
            img("airer", 28, SOFT, ", id: airer_icon, x: 14, y: 16"),
            label("Airer", "f16b", INK, ", x: 52, y: 12"),
            label("Off", "f12", SOFT, ", id: airer_line, x: 52, y: 34"),
            button(10, 56, W - 36, 44, "- script.execute: {id: tell_ha, action: airer_stop, card: 0, value: ''}", [img("stop", 18, "0x0E0F0F", ", align: center, x: -26"),
                   label("Stop", "f14b", "0x0E0F0F", ", align: center, x: 8")], ON, 14, ident="airer_stop_btn"),
        ]),
    ]
    return widgets


def scenes():
    out = []
    cw, ch = (W - 32) // 3, 70
    for n in range(9):
        x, y = 8 + (n % 3) * (cw + 8), 54 + (n // 3) * (ch + 8)
        out.append(button(x, y, cw, ch, "- script.execute: {id: tell_ha, action: scene, card: 0, value: !lambda 'return std::string(lv_label_get_text(id(scene_name%d)));'}\n- lvgl.page.show: home_page" % n,
                          [img("palette", 22, BRASS, f", id: scene_icon{n}, align: center, y: -12"), label("", "f14b", INK, f", id: scene_name{n}, align: center, y: 16")],
                          ident=f"scene{n}"))
    return [label("Scenes", "f22b", INK, ", x: 12, y: 14")] + out


def setup():
    """First start: the code Clive Satellites scans (or types) to set the panel up."""
    return [
        f"image: {{src: i_clive_wordmark, x: 16, y: 12}}",
        img("clive-satellites", 34, BRASS, ", x: 244, y: 14"),
        label("Satellites", "f22b", BRASS, ", x: 286, y: 18"),
        box(16, 58, W - 32, 1, BRASS, 0, extra="bg_opa: 45%"),
        "\n".join(["qrcode:", "    id: pair_qr", "    x: 16", "    y: 76", "    size: 196", '    text: "clive://pair"',
                   "    dark_color: 0x000000", "    light_color: 0xFFFFFF", "    border_width: 8", "    border_color: 0xFFFFFF"]),
        label("Set up this panel", "f16b", INK, ", x: 244, y: 82"),
        label("Scan the code in", "f14b", SOFT, ", x: 244, y: 114"),
        label("Clive Satellites", "f14b", BRASS, ", x: 244, y: 133"),
        label("or type", "f14b", SOFT, ", x: 244, y: 170"),
        label("------", "f36", INK, ", id: pair_code, x: 244, y: 190"),
        label("Waiting for Wi-Fi", "f12", SOFT, ", id: pair_status, x: 244, y: 262"),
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


GROUND = """      bg_color: 0x0C3A2D
      bg_grad_color: 0x101211
      bg_grad_dir: VER
      pad_all: 0
      scrollable: false"""


# A new panel has no room colour yet (it is chosen while setting it up): brass fading to black.
SETUP_GROUND = GROUND.replace("0x0C3A2D", "0x3D3220").replace("0x101211", "0x000000")


def build():
    images = "\n".join(
        f"  - {{file: '${{icons}}/{name}.svg', id: {iid(name, s)}, resize: {s}x{s}, type: GRAYSCALE, transparency: alpha_channel}}"
        for name, sizes in ICONS.items() for s in sorted(set(sizes)))
    images += "\n  - {file: '${icons}/clive-wordmark.png', id: i_clive_wordmark, type: RGB565, transparency: alpha_channel, resize: 96x40}"
    # The firmware has to fit its half of 4MB, so the large fonts carry only the characters they show.
    fonts = "\n".join(
        f'  - {{file: "gfonts://Instrument Sans@{weight}", id: {ident}, size: {size}, bpp: 4, ' +
        (f'glyphsets: [], glyphs: "{only}"}}' if only else 'glyphsets: [GF_Latin_Kernel], glyphs: "°·"}')
        for ident, size, weight, only in [("f12", 12, 400, ""), ("f14b", 14, 600, ""), ("f16", 16, 400, ""), ("f16b", 16, 600, ""),
                                          ("f22", 22, 400, ""), ("f22b", 22, 600, ""), ("f26", 26, 400, "0123456789.-°"),
                                          ("f28", 28, 400, "0123456789:-"), ("f36", 36, 400, "0123456789.- °"), ("f96", 96, 400, "0123456789:-")])
    idle = [
        label("--:--", "f96", "0xFFFFFF", ", id: clock_big, align: top_mid, x: -44, y: 46"),
        img("weather-partly-cloudy", 56, "0xFFFFFF", ", id: weather_big, align: top_mid, x: 128, y: 56"),
        label("--", "f36", "0xFFFFFF", ", id: outside_big, align: top_mid, x: 128, y: 114"),
        label("", "f22", "0xFFFFFF", ", id: date_big, align: top_mid, y: 166"),
        box(70, 206, 314, 36, "0x000000", 0, children=[
            img("thermometer", 26, "0xFFFFFF", ", align: left_mid, x: 14"), label("--", "f26", "0xFFFFFF", ", id: inside_big, align: left_mid, x: 46"),
            img("thermostat", 26, "0xFFFFFF", ", align: left_mid, x: 170"), label("--", "f26", "0xFFFFFF", ", id: target_big, align: left_mid, x: 202"),
        ]),
    ]
    # Idle is one large button so the first tap only wakes the screen.
    wake = button(0, 0, W, H, "- lvgl.page.show: home_page", idle, "0x000000", 0)
    right_home = guide([
        img("bulb-off", 26, "0xFFFFFF", ", id: all_off_icon, x: 300, y: 293"),
        img("bulb", 26, "0xFFFFFF", ", id: all_on_icon, x: 300, y: 293, hidden: true"),
        box(352, H - 25, 22, 22, "0xDADAD8", 11, children=[img("palette", 14, "0x0E0F0F", ", align: center")]),
    ])
    right_sheet = guide([img("close", 24, "0xFFFFFF", ", x: 328, y: 294")])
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
            - lvgl.page.show: idle_page
  pages:
    - id: idle_page
      bg_color: 0x000000
      pad_all: 0
      scrollable: false
      widgets:
{listed([wake], 8)}
    - id: home_page
{GROUND}
      widgets:
{listed(home() + right_home, 8)}
    - id: scenes_page
      skip: true
{GROUND}
      widgets:
{listed(scenes() + right_sheet, 8)}
    - id: setup_page
      skip: true
{SETUP_GROUND}
      widgets:
{listed(setup(), 8)}
"""


(HERE.parent / "ui.yaml").write_text(build())
