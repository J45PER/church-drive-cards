"""The apps' built-in Compat.MIN_INTEGRATION must be the min_integration in every app's version.properties (the file the CI check and the Manager read)."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ANDROID = ROOT / "companion" / "android"


class CompatMinIntegration(unittest.TestCase):
    def test_the_apps_constant_matches_every_version_file(self):
        const = re.search(r'MIN_INTEGRATION\s*=\s*"([^"]+)"', (ANDROID / "core/src/main/java/com/churchdrive/app/Compat.kt").read_text()).group(1)
        files = [ANDROID / "version.properties", *(ANDROID / a / "version.properties" for a in ("todo", "satellites", "admin"))]
        for f in files:
            found = re.search(r"^min_integration=(.*)$", f.read_text(), re.M).group(1).strip()
            self.assertEqual(found, const, f"{f.relative_to(ROOT)} min_integration differs from Compat.MIN_INTEGRATION")


if __name__ == "__main__":
    unittest.main()
