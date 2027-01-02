"""Makes data/negative_datasets/dinner_party_eval_small: the full testing_ambient set and 3 h of validation_ambient."""
import glob, os, shutil, sys
from mmap_ninja.ragged import RaggedMmap
work = sys.argv[1]
src = f"{work}/data/negative_datasets/dinner_party_eval"; dst = f"{work}/data/negative_datasets/dinner_party_eval_small"
shutil.copytree(f"{src}/testing_ambient", f"{dst}/testing_ambient", dirs_exist_ok=True)
p = glob.glob(f"{src}/validation_ambient/*mmap")[0]
os.makedirs(f"{dst}/validation_ambient", exist_ok=True)
m = RaggedMmap(p)
keep = 45 * 60 * 100  # frames at 10 ms
RaggedMmap.from_generator(out_dir=f"{dst}/validation_ambient/{os.path.basename(p)}",
                          sample_generator=(m[i][:keep] for i in range(len(m))), batch_size=1, verbose=False)
