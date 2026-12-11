import importlib.util
import pathlib
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("tracks_logic", base / "tracks_logic.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)
build, latest_from_releases = m.build, m.latest_from_releases


class LatestFromReleases(unittest.TestCase):
    def test_picks_the_newest_apps_release_and_ignores_the_rest(self):
        rels = [{"tag_name": "v1.2.0"}, {"tag_name": "apps-v1.2.2"}, {"tag_name": "apps-v1.10.0"}, {"tag_name": "apps-v1.9.9"}, {"tag_name": "companion-android-latest"}]
        self.assertEqual(latest_from_releases(rels), "1.10.0")

    def test_drafts_are_ignored(self):
        self.assertEqual(latest_from_releases([{"tag_name": "apps-v2.0.0", "draft": True}, {"tag_name": "apps-v1.0.0"}]), "1.0.0")

    def test_nothing_usable_is_none(self):
        for bad in (None, {}, "x", [], [{"tag_name": "v1.0.0"}], [None, 3, {"tag_name": "apps-vx"}]):
            self.assertIsNone(latest_from_releases(bad))


class Build(unittest.TestCase):
    TRACKS = '{"apps": "1.2.2"}'
    COMPAT = '{"format": 1, "min_apps": "1.0.0"}'

    def apps(self, *a):
        return build(*a)["tracks"]["apps"]

    def test_shape_and_frozen_format(self):
        out = build(self.TRACKS, self.COMPAT, "1.3.0")
        self.assertEqual(out["format"], 1)
        self.assertEqual(out["tracks"]["apps"], {"latest": "1.3.0", "min": "1.0.0", "url": "https://github.com/J45PER/church-drive-cards/releases/tag/apps-v1.3.0"})

    def test_the_shipped_version_is_a_floor(self):
        self.assertEqual(self.apps(self.TRACKS, self.COMPAT, "1.0.0")["latest"], "1.2.2")
        self.assertEqual(self.apps(self.TRACKS, self.COMPAT, None)["latest"], "1.2.2")

    def test_a_newer_release_than_shipped_wins(self):
        self.assertEqual(self.apps(self.TRACKS, self.COMPAT, "1.2.3")["latest"], "1.2.3")

    def test_panels_and_devices_are_listed_with_their_own_minimum(self):
        tracks = build(self.TRACKS, '{"min_apps": "1.0.0", "min_panels": "0.3.0", "min_devices": "2.1.0"}', None)["tracks"]
        self.assertEqual(tracks["panels"], {"latest": None, "min": "0.3.0", "url": None})
        self.assertEqual(tracks["devices"], {"latest": None, "min": "2.1.0", "url": None})

    def test_no_minimum_set_means_nothing_is_too_old(self):
        tracks = build(self.TRACKS, self.COMPAT, None)["tracks"]
        self.assertEqual(tracks["panels"], {"latest": None, "min": None, "url": None})
        self.assertIsNone(tracks["devices"]["min"])

    def test_unreadable_input_fails_open(self):
        out = self.apps("", "oops", "bad")
        self.assertEqual(out, {"latest": None, "min": None, "url": None})
        self.assertIsNone(self.apps(self.TRACKS, "{}", None)["min"])


if __name__ == "__main__":
    unittest.main()
