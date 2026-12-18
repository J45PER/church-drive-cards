import importlib.util
import pathlib
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("brand_icons_logic", base / "brand_icons_logic.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)

LOADER = 'var CHUNKS = ["cbi-0.js?v=aa","cbi-1.js?v=bb"];\nvar MANIFEST = {"bulb":0,"vac":1,"vac-dock":1};\nfunction x(){}\n'
CHUNKS = {0: 'export default {"bulb":[0,0,24,24,"M1 1"]}', 1: 'export default {"vac":[0,0,24,24,"M2 2"],"vac-dock":[0,0,32,32,"M3 3"]}'}


class Pack(unittest.TestCase):
    def test_loader(self):
        self.assertEqual(m.parse_manifest(LOADER), {"bulb": 0, "vac": 1, "vac-dock": 1})
        self.assertEqual(m.parse_chunk_files(LOADER), ["cbi-0.js", "cbi-1.js"])
        self.assertEqual(m.parse_manifest("var icons = {}"), {})

    def test_chunk_with_the_trailing_comma_the_real_files_have(self):
        text = 'export default {\n  "a":[0,0,24,24,"M1 1"],\n  "b":[0,0,24,24,"M2 2"],\n};\n'
        self.assertEqual(sorted(m.parse_chunk(text)), ["a", "b"])

    def test_names_lists_every_icon_without_drawings(self):
        manifest = {"bulb": 0, "vac": 1, "vac-dock": 1}
        self.assertEqual(m.names(manifest), {"total": 3, "names": ["phu:bulb", "phu:vac", "phu:vac-dock"]})
        self.assertEqual(m.names(manifest, "VAC")["names"], ["phu:vac", "phu:vac-dock"])
        self.assertEqual(m.names({}), {"total": 0, "names": []})

    def test_page_of_exactly_the_names_asked_for(self):
        read = lambda n: CHUNKS.get(n)
        got = m.page({"bulb": 0, "vac": 1, "vac-dock": 1}, read, only=["phu:vac-dock", "bulb", "nope"])
        self.assertEqual([i["name"] for i in got["icons"]], ["phu:bulb", "phu:vac-dock"])
        self.assertEqual(got["total"], 2)

    def test_chunk(self):
        self.assertEqual(m.parse_chunk(CHUNKS[1])["vac-dock"], [0, 0, 32, 32, "M3 3"])
        self.assertEqual(m.parse_chunk("nonsense"), {})

    def test_page_searches_sorts_and_reads_only_needed_chunks(self):
        asked = []
        def read(n):
            asked.append(n)
            return CHUNKS.get(n)
        out = m.page(m.parse_manifest(LOADER), read, "vac")
        self.assertEqual((out["total"], [i["name"] for i in out["icons"]]), (2, ["phu:vac", "phu:vac-dock"]))
        self.assertEqual(out["icons"][1]["box"], [0, 0, 32, 32])
        self.assertEqual(asked, [1])
        self.assertEqual(m.page(m.parse_manifest(LOADER), read, "", 1, 1)["icons"][0]["name"], "phu:vac")
        self.assertEqual(m.page({"a": 0}, lambda n: None)["icons"], [])

    def test_limit_is_capped(self):
        big = {f"i{n:03}": 0 for n in range(300)}
        self.assertEqual(len(m.page(big, lambda n: "export default {}", "", 0, 9999)["icons"]), 0)
        self.assertEqual(m.page(big, lambda n: None, "", 0, 9999)["total"], 300)


if __name__ == "__main__":
    unittest.main()
