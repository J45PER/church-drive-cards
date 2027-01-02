#!/usr/bin/env bash
# Step 1. Downloads the data the trainer needs (about 30 GB on disk) into $WORK.
set -euo pipefail
WORK="${WORK:?set WORK to the working folder}"
HERE="$(cd "$(dirname "$0")" && pwd)"
mkdir -p "$WORK/data" "$WORK/aug/mit_rirs" && cd "$WORK"
# Ready-made negative spectrogram features (speech, dinner party, no speech) from the microWakeWord author.
for f in speech no_speech dinner_party dinner_party_eval; do
  wget -q -c -O "data/$f.zip" "https://huggingface.co/datasets/kahrendt/microwakeword/resolve/main/$f.zip"
  mkdir -p data/negative_datasets && unzip -q -o "data/$f.zip" -d data/negative_datasets && rm "data/$f.zip"
done
# Background noise for the augmentation: Free Music Archive (extra small) and one part of AudioSet.
wget -q -O aug/fma_xs.zip https://huggingface.co/datasets/mchl914/fma_xsmall/resolve/main/fma_xs.zip
wget -q -O aug/audioset00.parquet https://huggingface.co/datasets/agkphysics/AudioSet/resolve/main/data/bal_train/00.parquet
python "$HERE/prep_aug.py" aug
# MIT room impulse responses (16 kHz wav files; curl needs -L for the redirect).
curl -s "https://huggingface.co/api/datasets/davidscripka/MIT_environmental_impulse_responses/tree/main/16khz" \
  | python -c "import sys,json;[print(x['path']) for x in json.load(sys.stdin) if x['path'].endswith('.wav')]" > aug/rirs.txt
while read -r p; do
  curl -sL -o "aug/mit_rirs/$(basename "$p")" "https://huggingface.co/datasets/davidscripka/MIT_environmental_impulse_responses/resolve/main/$p"
done < aug/rirs.txt
# The trainer expands the 9.7 h validation_ambient set in RAM (more than 15 GB). Keep the first 45 minutes of each track.
python "$HERE/trim_validation.py" "$WORK"
