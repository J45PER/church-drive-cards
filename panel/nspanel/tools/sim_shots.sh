#!/usr/bin/env bash
# A screenshot of the starting-up, setup, home, scenes and updating screens from the simulator. Needs xvfb, imagemagick and libsdl2-dev; run `esphome compile sim.yaml` first.
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=${1:?where to put the pictures}
mkdir -p "$OUT"
PROG=$(ls .esphome/build/panel-sim/.pioenvs/panel-sim/program)
xvfb-run -a -s "-screen 0 454x320x24" bash -c "
  $PROG > $OUT/run.log 2>&1 &
  PID=\$!
  sleep 1.6; import -window root $OUT/boot.png
  sleep 3.9; import -window root $OUT/setup.png
  sleep 3; import -window root $OUT/home.png
  sleep 2; import -window root $OUT/page2.png
  sleep 2; import -window root $OUT/page3.png
  sleep 2.5; import -window root $OUT/scenes.png
  sleep 3; import -window root $OUT/settings.png
  sleep 3; import -window root $OUT/notifications.png
  sleep 3; import -window root $OUT/quick.png
  sleep 3; import -window root $OUT/confirm.png
  sleep 3; import -window root $OUT/durations.png
  sleep 4; import -window root $OUT/updating.png
  kill \$PID
"
