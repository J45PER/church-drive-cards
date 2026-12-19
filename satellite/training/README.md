# Training the "Hey Clive" wake word

This folder is how `satellite/models/hey_clive.tflite` was made, so it can be made again (a new phrasing, more samples, a better cutoff). It is the [microWakeWord](https://github.com/OHF-Voice/micro-wake-word) recipe (the project `kahrnevar/microWakeWord` moved there): synthetic "hey clive" clips from Piper, mixed with noise and room echo, trained against ready-made negative speech and background features, quantised to an int8 streaming TensorFlow Lite model for ESPHome's `micro_wake_word`.

The model is for the satellites only (`satellite/clive-round.yaml`). The phone, tablet and watch apps keep using the `hey_clive` openWakeWord model on Home Assistant. This model is a separate one trained for the same phrase.

## What was made

| | |
|---|---|
| Model | `satellite/models/hey_clive.tflite` (62 KB, 26,049 parameters, int8 in, uint8 out, streaming) and its manifest `hey_clive.json` |
| Architecture | microWakeWord MixedNet, `--pointwise_filters 64,64,64,64 --mixconv_kernel_sizes [5],[7,11],[9,15],[23] --first_conv_filters 32 --first_conv_kernel_size 5 --stride 3` (the notebook default) |
| Chosen setting | `probability_cutoff` **0.98**, `sliding_window_size` **5** |
| Training | 20,000 steps, batch 128, two phases (14,000 at learning rate 0.001, negative class weight 20; then 6,000 at 0.0005, weight 30, with light SpecAugment), best weights chosen by average recall at up to 2 false accepts per hour |
| Run time on 4 CPU cores, no GPU | downloads about 10 min, clips about 15 min (12,000 "hey clive" in 10 min), features about 5 min, **18 min** to train, 4 min to quantise and test: under an hour in all |

## Results

Measured on the trainer's own test sets with the quantised streaming model, the same one that is shipped (`eval_exact.py`):

- **False accepts:** 5.33 hours of real recorded dinner-party audio (CHiME-6 and DiPCO: several people talking over each other, cutlery, kitchen noise), held out from training.
- **Recall:** 1,200 held-out synthetic "hey clive" clips, mixed with noise at -5 to +10 dB signal-to-noise and with room echo.
- **Near misses:** 300 held-out synthetic clips of similar phrases ("clive", "hey olive", "hey live", "hey give", "hey cliff", "hey clyde", "hey chive" and others).

| Window | Cutoff | Recall | False accepts per hour | Near misses that fire |
|---|---|---|---|---|
| 5 | 0.99 | 81.7% | 0.38 | 2.3% |
| **5** | **0.98 (chosen)** | **84.3%** | **0.56** | **3.3%** |
| 5 | 0.97 | 85.8% | 0.75 | 3.3% |
| 5 | 0.95 | 87.2% | 0.75 | 4.3% |
| 5 | 0.90 | 89.8% | 1.13 | 5.7% |
| 3 | 0.98 | 87.6% | 0.56 | 4.0% |
| 3 | 0.99 | 85.4% | 0.38 | 2.7% |

(`eval_exact.py` prints the whole table.) Windows of 10 or more frames lose far too much recall (at 10, 0.96 gives 57% recall at 0.19 per hour); 7 is worse than 5 at the same false-accept rate.

**Why 0.98 with a window of 5.** The kitchen and lounge are noisy and Clive's wake-up is more annoying when it fires by mistake than when it needs a second try, so the cutoff favours fewer false accepts over recall. Window 3 is a little better on paper at the same false-accept rate, but a 3-frame average (30 ms) is more easily set off by one spike, and the quantised model on the real chip can differ slightly from the one tested here, so 5 (the published models' value) is the safer pick.

**How much to trust these numbers: not very much yet.**

- The recall clips are synthetic and from the same Piper voice model as the training clips. Real people at real distances, with real accents, are not tested. The noise range is harsh (-5 dB means the noise is louder than the voice), so real recall in a quiet room should be better, but a real voice the generator never produced could be worse. Say "Hey Clive" on a real device at a few distances to find out.
- The false-accept audio is real but is speech-heavy dinner-party recording. A house with the TV on all day may differ, in either direction. 0.56 per hour on that audio is about one stray wake-up every two hours of busy conversation; a normal day may well be quieter than that, but that is not measured.
- The augmentation used only 500 AudioSet clips and 210 music clips as background noise (one part of each dataset), not the full sets the recipe recommends. More background variety is the first thing to try if real use shows problems.
- It has been **run only in the TensorFlow Lite test harness, not on an ESP32 or in ESPHome**. The manifest's `tensor_arena_size` (30000) is a safe guess based on the published models with the same architecture; if the log says the model failed to load, raise it.

## Retraining

Needs Linux with Python 3.11, about 60 GB free disk and 15 GB of RAM (a GPU is not needed: the whole thing took under an hour on 4 CPU cores). Hosts used: github.com, huggingface.co, pypi.org, download.pytorch.org.

```bash
export WORK=$HOME/hey-clive-work && mkdir -p $WORK && cd $WORK
uv venv --python 3.11 venv && source venv/bin/activate
git clone https://github.com/OHF-Voice/micro-wake-word && git -C micro-wake-word checkout 4665173cd35f1cff9a61e06fc427f124766c488e
git clone https://github.com/rhasspy/piper-sample-generator && git -C piper-sample-generator checkout 2971426a55072f7d22fec416ca7800df8bd23207
mkdir -p piper-sample-generator/models && wget -O piper-sample-generator/models/en_US-libritts_r-medium.pt \
  https://github.com/rhasspy/piper-sample-generator/releases/download/v2.0.0/en_US-libritts_r-medium.pt
uv pip install torch torchaudio --index-url https://download.pytorch.org/whl/cpu
uv pip install -e ./micro-wake-word -e ./piper-sample-generator "datasets<4" audiomentations tensorboard
#   (requirements-lock.txt lists every version used; datasets must be below 4, which needs soundfile rather than torchcodec)

T=/path/to/church-drive-cards/satellite/training
$T/prep_data.sh          # negatives (speech, dinner party, no speech), noise, room echoes, the trimmed validation set
$T/gen_samples.sh        # 12,000 "hey clive" clips and 3,000 near-miss clips (about 15 min on 4 cores)
python $T/make_features.py $WORK wake        # augment and write the spectrograms (about 4 min, 10 GB)
python $T/make_features.py $WORK hardneg     # same for the near-miss clips (2.4 GB)
python $T/make_config.py $WORK 20000 hardneg # writes training_parameters.yaml
python -m microwakeword.model_train_eval --training_config=training_parameters.yaml --train 1 --restore_checkpoint 1 \
  --test_tf_nonstreaming 0 --test_tflite_nonstreaming 0 --test_tflite_nonstreaming_quantized 0 --test_tflite_streaming 0 \
  --test_tflite_streaming_quantized 1 --use_weights best_weights mixednet --pointwise_filters "64,64,64,64" \
  --repeat_in_block "1, 1, 1, 1" --mixconv_kernel_sizes '[5], [7,11], [9,15], [23]' --residual_connection "0,0,0,0" \
  --first_conv_filters 32 --first_conv_kernel_size 5 --stride 3
# the model is trained_models/wakeword/tflite_stream_state_internal_quant/stream_state_internal_quant.tflite
python $T/eval_exact.py --training_config=training_parameters.yaml --train 0 --restore_checkpoint 1 \
  --test_tf_nonstreaming 0 --test_tflite_nonstreaming 0 --test_tflite_nonstreaming_quantized 0 --test_tflite_streaming 0 \
  --test_tflite_streaming_quantized 1 --use_weights best_weights mixednet --pointwise_filters "64,64,64,64" \
  --repeat_in_block "1, 1, 1, 1" --mixconv_kernel_sizes '[5], [7,11], [9,15], [23]' --residual_connection "0,0,0,0" \
  --first_conv_filters 32 --first_conv_kernel_size 5 --stride 3      # recall and false accepts per hour at every cutoff
```

Copy the new model over `satellite/models/hey_clive.tflite` and put the cutoff and window you pick into `hey_clive.json`.

### Settings, data and seeds

- **Positives:** 6,000 "hey clive", 3,000 "hey clyve" and 3,000 "hey, clive" (the last two give other readings of the name) from the Piper LibriTTS-R generator, `--max-speakers 600` (later speakers sound poor), noise scales 0.667 and 0.8, noise widths 0.8 and 1.0, length scales 0.8 to 1.3 (speaking speed).
- **Near misses** (negatives, 300 each): clive, hey olive, hey live, hey give, hey cliff, hey clyde, hey alexa clive, hey chive, oh clive, hey kleenex. Sampling weight 3.
- **Augmentation:** the recipe's defaults (background noise 75%, room impulse response 50%, gain, EQ, distortion, pitch shift, band stop and colour noise 10% each), noise at -5 to +10 dB, 3.2 s clips, 0.2 s jitter. Clips split 80/10/10 into training, validation and testing with `random_split_seed=10`.
- **Negative data:** the microWakeWord author's ready-made spectrograms (`speech` and `dinner_party` at sampling weight 10 each, `no_speech` at 5), and `dinner_party_eval` for validation and testing only.
- **Seeds:** the trainer takes no seed for the network or the batches, so a retrain gives a slightly different model. Only the clip split is fixed (10). The Piper clips are not seeded either.
- **Memory:** the trainer loads the whole `validation_ambient` set into RAM when it validates (about 9.7 hours expands to far more than 15 GB), so `trim_validation.py` keeps 3 hours of it. The test set is not trimmed.
- **Licence:** the data the notebook points at has mixed licences (the recipe says non-commercial, personal use). This model is for this house.
