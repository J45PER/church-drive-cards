"""Writes training_parameters.yaml. usage: make_config.py WORK STEPS [hardneg]"""
import os, sys, yaml
work, steps = sys.argv[1], int(sys.argv[2])
hardneg = len(sys.argv) > 3 and sys.argv[3] == "hardneg"
neg = lambda d, w, trunc="random", pen=1.0: {"features_dir": d, "sampling_weight": w, "penalty_weight": pen,
      "truth": False, "truncation_strategy": trunc, "type": "mmap"}
data = os.path.join(work, "data/negative_datasets") + "/"
cfg = {"window_step_ms": 10, "train_dir": os.path.join(work, "trained_models/wakeword")}
cfg["features"] = [
    {"features_dir": os.path.join(work, "generated_augmented_features"), "sampling_weight": 2.0,
     "penalty_weight": 1.0, "truth": True, "truncation_strategy": "truncate_start", "type": "mmap"},
    neg(data + "speech", 10.0), neg(data + "dinner_party", 10.0), neg(data + "no_speech", 5.0),
    neg(data + "dinner_party_eval_small", 0.0, "split"),
]
if hardneg:
    cfg["features"].insert(1, neg(os.path.join(work, "hard_negative_features"), 3.0, "truncate_start", 1.0))
# Two phases: a long first phase, then a lower learning rate with a heavier penalty on false accepts.
cfg["training_steps"] = [int(steps * 0.7), int(steps * 0.3)]
cfg["positive_class_weight"] = [1, 1]
cfg["negative_class_weight"] = [20, 30]
cfg["learning_rates"] = [0.001, 0.0005]
cfg["batch_size"] = 128
cfg["time_mask_max_size"] = [0, 5]; cfg["time_mask_count"] = [0, 2]
cfg["freq_mask_max_size"] = [0, 3]; cfg["freq_mask_count"] = [0, 2]
cfg["eval_step_interval"] = 500
cfg["clip_duration_ms"] = 1500
cfg["target_minimization"] = 0.9
cfg["minimization_metric"] = None
cfg["maximization_metric"] = "average_viable_recall"
yaml.dump(cfg, open(os.path.join(work, "training_parameters.yaml"), "w"))
print("wrote config", steps, "hardneg" if hardneg else "")
