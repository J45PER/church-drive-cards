"""The websocket contract: nothing an older or newer app relies on may be removed or changed (tools/ws_contract.py)."""

import importlib.util
import json
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("ws_contract", ROOT / "tools" / "ws_contract.py")
c = importlib.util.module_from_spec(spec)
spec.loader.exec_module(c)


class ContractTest(unittest.TestCase):
    def test_the_code_still_honours_the_committed_contract(self):
        committed = json.loads((ROOT / "contract" / "ws_commands.json").read_text())
        bad = c.problems(committed, c.current())
        self.assertEqual(bad, [], "A websocket command or field an app relies on changed. Add a new command or an optional field instead, and keep the old one.")

    def test_a_new_command_is_not_a_problem(self):
        committed = json.loads((ROOT / "contract" / "ws_commands.json").read_text())
        now = c.current()
        now["church_drive/brand_new"] = {"required": ["x"], "optional": []}
        self.assertEqual(c.problems(committed, now), [])

    def test_removing_or_renaming_is_caught(self):
        committed = {"church_drive/a": {"required": ["x"], "optional": ["y"]}}
        self.assertTrue(c.problems(committed, {}))
        self.assertTrue(c.problems(committed, {"church_drive/a": {"required": [], "optional": ["y"]}}))  # required made optional
        self.assertTrue(c.problems(committed, {"church_drive/a": {"required": ["x"], "optional": []}}))  # optional removed
        self.assertTrue(c.problems(committed, {"church_drive/a": {"required": ["x", "z"], "optional": ["y"]}}))  # new required field
        self.assertEqual(c.problems(committed, {"church_drive/a": {"required": ["x"], "optional": ["y", "z"]}}), [])  # new optional field is fine

    def test_the_new_compat_command_is_in_the_contract(self):
        committed = json.loads((ROOT / "contract" / "ws_commands.json").read_text())
        self.assertIn("church_drive/compat", committed)
        self.assertIn("church_drive/panel/pair", committed)
