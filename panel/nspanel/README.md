# Clive Panel: SONOFF NSPanel (EU)

First firmware, still wired to the office's entities (`ha.yaml`): taking the room from the setup in Clive Satellites is still to build. **Not yet built for the real panel or flashed**: the screens and Home Assistant links compile and run in ESPHome's simulator (2026.12.2).

Works: idle screen (tap to wake), Home with the Main lights and Desk sliders and the airer's Stop, the scenes grid, the right button (press: all lights; hold: scenes).
Not yet: the left button, notifications, quick settings, settings, starting the airer, the background pattern, night dim, and reading the settings made in Clive Satellites.

## Before you start

- The screen is drawn with [nspanel-terminal](https://github.com/ptaru/nspanel-terminal) (MIT), someone else's experimental firmware for the NSPanel's display, tested by its author on ESPHome 2026.10. It replaces the Sonoff screen software.
- It needs an ESP32 of revision 3.0 or newer. The flashing tool prints the revision when it connects.
- Flash on the bench with a **3.3 V** USB-to-serial adapter. **Never connect serial while the panel is on mains.**
- Back up the Sonoff firmware first: `esptool.py --port COM3 read_flash 0x0 0x400000 nspanel-stock.bin`. This saves the processor only, not the screen software.

## Steps

1. In the ESPHome Device Builder, create a device and open its YAML.
2. Add the `packages:` block from `device.example.yaml`. Keep the Wi-Fi, API key and update password the Builder wrote.
3. Download [terminal-eu.tft v0.8.0](https://github.com/ptaru/nspanel-terminal/raw/v0.8.0/firmware/terminal-eu.tft) into Home Assistant's `config/www` folder.
4. Install over serial.
5. Add the device in Home Assistant, then on its ESPHome **Configure** screen allow it to perform Home Assistant actions.
6. Run the device's `upload_tft` action once. Keep the power on until the screen comes back.
7. Test on the bench, then wire it in (an electrician's job if you're not sure). Later installs go over Wi-Fi.

## Files

`device.example.yaml` your device file; `nspanel.yaml` the hardware; `ha.yaml` the office's entities; `ui.yaml` the screens (written by `tools/gen.py`); `scripts.yaml` what they show; `sim.yaml` with `tools/sim_shots.sh` runs them on a computer.
