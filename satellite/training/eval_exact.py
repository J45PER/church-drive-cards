"""Exact recall / false accepts per hour at each cutoff for the quantised streaming model, plus the near-miss phrases."""
import os, sys, runpy
import numpy as np
from numpy.lib.stride_tricks import sliding_window_view
import microwakeword.test as t
from microwakeword.test import Model, compute_false_accepts_per_hour

def run(config, folder, ap, data_set="testing", ambient_set="testing_ambient", tflite_model_name=None, **kw):
    stride = config["stride"]; ign = 25
    model = Model(os.path.join(config["train_dir"], folder, tflite_model_name), stride=stride)
    amb, _, _ = ap.get_data(ambient_set, batch_size=config["batch_size"], features_length=config["spectrogram_length"], truncation_strategy="none")
    raw_amb = [model.predict_spectrogram(s) for s in amb]
    hours = sum(len(x) for x in raw_amb) * stride * (config["window_step_ms"]/1000) / 3600
    fp, gt, _ = ap.get_data(data_set, batch_size=config["batch_size"], features_length=config["spectrogram_length"], truncation_strategy="none")
    raw_pos, raw_neg = [], []
    for i in range(len(fp)):
        p = model.predict_spectrogram(fp[i])
        (raw_pos if gt[i] else raw_neg).append(p)
    cutoffs = np.round(np.arange(0.5, 1.0, 0.01), 2)
    print(f"ambient test audio: {hours:.2f} h; positive test clips: {len(raw_pos)}; near-miss test clips: {len(raw_neg)}")
    for w in (3, 5):
        mv = lambda p, skip=0: sliding_window_view(p[skip:], w).mean(axis=-1)
        faph = compute_false_accepts_per_hour([mv(p) for p in raw_amb], cutoffs, ign, stride=stride, step_s=config["window_step_ms"]/1000)
        pmax = np.array([mv(p, ign).max() for p in raw_pos]); nmax = np.array([mv(p, ign).max() for p in raw_neg])
        print(f"--- sliding window {w} ---\ncutoff  recall  false_accepts/h  near-miss_clips_firing")
        for c, f in zip(cutoffs, faph):
            if c >= 0.85: print(f"{c:.2f}   {np.mean(pmax > c):6.3f}   {f:6.3f}          {np.mean(nmax > c):6.3f}")
t.tflite_streaming_model_roc = run
sys.argv = ["model_train_eval"] + sys.argv[1:]
runpy.run_module("microwakeword.model_train_eval", run_name="__main__")
