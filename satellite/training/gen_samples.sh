#!/usr/bin/env bash
# Step 2. Synthetic "hey clive" clips (12,000) and near-miss clips (3,000) with the Piper LibriTTS-R generator.
# Needs: WORK (the working folder), the venv active, piper-sample-generator cloned into $WORK (see README.md).
set -euo pipefail
WORK="${WORK:?set WORK to the working folder}"
export PYTHONPATH="$WORK/piper-sample-generator"
cd "$WORK"
M=piper-sample-generator/models/en_US-libritts_r-medium.pt
gen() { # phrase count dir
  python -m piper_sample_generator "$1" --model "$M" --max-samples "$2" --batch-size 16 --max-speakers 600 \
    --noise-scales 0.667 0.8 --noise-scale-ws 0.8 1.0 --length-scales ${3:-0.8 0.9 1.0 1.15 1.3} --output-dir "$4"
}
gen "hey clive"  6000 "0.8 0.9 1.0 1.15 1.3" gen/pos_a
gen "hey clyve"  3000 "0.8 0.9 1.0 1.15 1.3" gen/pos_b
gen "hey, clive" 3000 "0.8 0.9 1.0 1.15 1.3" gen/pos_c
# Near misses: phrases the model must not fire on.
i=0
for p in "clive" "hey olive" "hey live" "hey give" "hey cliff" "hey clyde" "hey alexa clive" "hey chive" "oh clive" "hey, kleenex"; do
  i=$((i+1)); gen "$p" 300 "0.8 1.0 1.2" "gen/neg_$i"
done
