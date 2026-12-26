#!/usr/bin/env bash
# A screenshot of the setup, home and scenes screens from the simulator. Needs xvfb, imagemagick and libsdl2-dev; run `esphome compile sim.yaml` first.
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=${1:?where to put the pictures}
mkdir -p "$OUT"
PROG=$(ls .esphome/build/panel-sim/.pioenvs/panel-sim/program)
xvfb-run -a -s "-screen 0 454x320x24" bash -c "
  $PROG > $OUT/run.log 2>&1 &
  PID=\$!
  sleep 2; import -window root $OUT/setup.png
  sleep 3; import -window root $OUT/home.png
  sleep 3; import -window root $OUT/scenes.png
  kill \$PID
"
