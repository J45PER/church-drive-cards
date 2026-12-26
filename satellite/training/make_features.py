"""Augments the synthetic clips and writes microWakeWord feature sets.
usage: make_features.py WORK KIND   (KIND = wake | hardneg)"""
import os, sys
from mmap_ninja.ragged import RaggedMmap
from microwakeword.audio.augmentation import Augmentation
from microwakeword.audio.clips import Clips
from microwakeword.audio.spectrograms import SpectrogramGeneration

work, kind = sys.argv[1], sys.argv[2]
os.chdir(work)
AUG = os.path.join(work, "aug")  # absolute: audiomentations does not follow relative symlinks
pattern = {"wake": "pos_*/*.wav", "hardneg": "neg_*/*.wav"}[kind]
out_root = {"wake": "generated_augmented_features", "hardneg": "hard_negative_features"}[kind]
clips = Clips(input_directory="gen", file_pattern=pattern, max_clip_duration_s=None,
              remove_silence=False, random_split_seed=10, split_count=0.1)
augmenter = Augmentation(
    augmentation_duration_s=3.2,
    augmentation_probabilities={
        "SevenBandParametricEQ": 0.1, "TanhDistortion": 0.1, "PitchShift": 0.1,
        "BandStopFilter": 0.1, "AddColorNoise": 0.1, "AddBackgroundNoise": 0.75,
        "Gain": 1.0, "RIR": 0.5},
    impulse_paths=[AUG + "/mit_rirs"],
    background_paths=[AUG + "/fma_16k", AUG + "/audioset_16k"],
    background_min_snr_db=-5, background_max_snr_db=10,
    min_jitter_s=0.195, max_jitter_s=0.205)
os.makedirs(out_root, exist_ok=True)
for split in ["training", "validation", "testing"]:
    out_dir = os.path.join(out_root, split); os.makedirs(out_dir, exist_ok=True)
    split_name, repetition = "train", 2
    spec = SpectrogramGeneration(clips=clips, augmenter=augmenter, slide_frames=10, step_ms=10)
    if split == "validation":
        split_name, repetition = "validation", 1
    elif split == "testing":
        split_name, repetition = "test", 1
        spec = SpectrogramGeneration(clips=clips, augmenter=augmenter, slide_frames=1, step_ms=10)
    RaggedMmap.from_generator(out_dir=os.path.join(out_dir, "wakeword_mmap"),
        sample_generator=spec.spectrogram_generator(split=split_name, repeat=repetition),
        batch_size=100, verbose=True)
print("features done", kind)
