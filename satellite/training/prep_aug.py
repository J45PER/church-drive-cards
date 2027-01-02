import io, os, sys, glob, zipfile, numpy as np, soundfile as sf, scipy.io.wavfile as wf
from scipy.signal import resample_poly
from math import gcd
root = sys.argv[1]
def to16k(x, sr):
    if x.ndim > 1: x = x.mean(axis=1)
    if sr != 16000:
        g = gcd(16000, sr); x = resample_poly(x, 16000 // g, sr // g)
    return (np.clip(x, -1, 1) * 32767).astype(np.int16)
# AudioSet
import pyarrow.parquet as pq
os.makedirs(f"{root}/audioset_16k", exist_ok=True)
pf = pq.ParquetFile(f"{root}/audioset00.parquet")
n = 0
for batch in pf.iter_batches(batch_size=32, columns=["video_id", "audio"]):
    for vid, a in zip(batch.column("video_id").to_pylist(), batch.column("audio").to_pylist()):
        try:
            x, sr = sf.read(io.BytesIO(a["bytes"]), dtype="float32")
            wf.write(f"{root}/audioset_16k/{vid}.wav", 16000, to16k(x, sr)); n += 1
        except Exception as e:
            print("skip", vid, e)
print("audioset clips", n, flush=True)
# FMA
os.makedirs(f"{root}/fma_16k", exist_ok=True)
with zipfile.ZipFile(f"{root}/fma_xs.zip") as z:
    names = [i for i in z.namelist() if i.endswith(".mp3")]
    m = 0
    for nm in names:
        try:
            x, sr = sf.read(io.BytesIO(z.read(nm)), dtype="float32")
            wf.write(f"{root}/fma_16k/{os.path.basename(nm)[:-4]}.wav", 16000, to16k(x, sr)); m += 1
        except Exception as e:
            print("skip", nm, e)
print("fma clips", m, flush=True)
