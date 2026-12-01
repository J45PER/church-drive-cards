"""Reading manifest.json inside Home Assistant's event loop logs a "blocking call" warning on every start.

`_version()` reads the file, so it may only be called through `hass.async_add_executor_job(_version)` (once, in async_setup_entry); the result is
passed on from there. This checks the source, because the integration itself can't be imported without Home Assistant.
"""
import pathlib
import re
import unittest

SOURCE = (pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "__init__.py").read_text(encoding="utf-8")


class NoBlockingVersionRead(unittest.TestCase):
    def test_the_version_is_only_read_in_a_worker_thread(self):
        uses = [line.strip() for line in SOURCE.splitlines() if re.search(r"\b_version\b", line) and not line.strip().startswith("def _version")]
        self.assertTrue(uses, "the version is no longer read anywhere")
        for line in uses:
            self.assertIn("async_add_executor_job(_version)", line, f"_version() would block the event loop: {line}")


if __name__ == "__main__":
    unittest.main()
