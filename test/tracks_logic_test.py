import importlib.util
import pathlib
import unittest

base = pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive"
spec = importlib.util.spec_from_file_location("tracks_logic", base / "tracks_logic.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)
build, latest_from_releases, latest_by_app = m.build, m.latest_from_releases, m.latest_by_app


class LatestFromReleases(unittest.TestCase):
    def test_picks_the_newest_apps_release_and_ignores_the_rest(self):
        rels = [{"tag_name": "v1.2.0"}, {"tag_name": "apps-v1.2.2"}, {"tag_name": "apps-v1.10.0"}, {"tag_name": "apps-v1.9.9"}, {"tag_name": "companion-android-latest"}]
        self.assertEqual(latest_from_releases(rels), "1.10.0")

    def test_drafts_are_ignored(self):
        self.assertEqual(latest_from_releases([{"tag_name": "apps-v2.0.0", "draft": True}, {"tag_name": "apps-v1.0.0"}]), "1.0.0")

    def test_nothing_usable_is_none(self):
        for bad in (None, {}, "x", [], [{"tag_name": "v1.0.0"}], [None, 3, {"tag_name": "apps-vx"}]):
            self.assertIsNone(latest_from_releases(bad))


class LatestByApp(unittest.TestCase):
    def test_each_app_has_its_own_newest_release_and_the_old_shared_one_is_kept_apart(self):
        rels = [{"tag_name": "tasks-v1.14.0"}, {"tag_name": "tasks-v1.9.0"}, {"tag_name": "clive-v1.13.4"}, {"tag_name": "apps-v1.13.3"}, {"tag_name": "v1.12.1"}, {"tag_name": "admin-v2.0.0", "draft": True}]
        self.assertEqual(latest_by_app(rels), {"clive": "1.13.4", "tasks": "1.14.0", "satellites": None, "admin": None, "apps": "1.13.3"})

    def test_nothing_usable_is_all_none(self):
        self.assertEqual(set(latest_by_app(None).values()), {None})


class PerApp(unittest.TestCase):
    TRACKS = '{"apps": "1.13.4", "by_app": {"clive": "1.13.4", "tasks": "1.13.4", "satellites": "1.13.4", "admin": "1.13.4"}}'
    COMPAT = '{"min_apps": "1.0.0", "min_by_app": {"todo": "1.2.0"}}'

    def test_each_app_is_listed_beside_the_old_apps_entry(self):
        t = build(self.TRACKS, self.COMPAT, {"tasks": "1.14.0", "clive": "1.13.4", "apps": "1.13.0"})["tracks"]
        self.assertEqual(t["tasks"]["latest"], "1.14.0")
        self.assertEqual(t["tasks"]["url"], "https://github.com/J45PER/church-drive-cards/releases/tag/tasks-v1.14.0")
        self.assertEqual(t["admin"]["latest"], "1.13.4")  # the shipped floor
        self.assertEqual(t["apps"], t["clive"])  # the phone app, as it always was
        self.assertEqual(t["clive"]["min"], "1.0.0")
        self.assertEqual(t["tasks"]["min"], "1.2.0")  # compat.json's min_by_app calls it "todo"

    def test_an_app_with_no_release_of_its_own_uses_the_old_shared_one_when_newer(self):
        t = build('{"apps": "1.0.0"}', self.COMPAT, {"apps": "1.2.0"})["tracks"]
        self.assertEqual(t["satellites"], {"latest": "1.2.0", "min": None, "url": "https://github.com/J45PER/church-drive-cards/releases/tag/apps-v1.2.0"})

    def test_unreadable_tracks_still_lists_every_app(self):
        t = build("oops", "oops", {})["tracks"]
        for k in ("clive", "tasks", "satellites", "admin"):
            self.assertEqual(t[k], {"latest": None, "min": None, "url": None})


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


class LatestHaTag(unittest.TestCase):
    def test_the_highest_plain_release_wins_and_apps_and_drafts_are_ignored(self):
        releases = [
            {"tag_name": "v1.13.1"}, {"tag_name": "v1.14.0"}, {"tag_name": "v1.9.0"},
            {"tag_name": "apps-v1.15.0"}, {"tag_name": "clive-v1.15.0", "prerelease": True},
            {"tag_name": "v1.99.0", "draft": True}, {"tag_name": "v1.98.0", "prerelease": True}, {"tag_name": "todo-latest"},
        ]
        self.assertEqual("v1.14.0", m.latest_ha_tag(releases))

    def test_nothing_readable_gives_none(self):
        self.assertIsNone(m.latest_ha_tag(None))
        self.assertIsNone(m.latest_ha_tag([{"tag_name": "apps-v1.0.0"}]))


if __name__ == "__main__":
    unittest.main()


class CliveHimself(unittest.TestCase):
    def test_his_version_and_stage_are_served(self):
        self.assertEqual(build('{"clive": {"version": "0.1.0", "stage": "Beta"}}', "{}")["clive"], {"version": "0.1.0", "stage": "beta"})

    def test_missing_or_unreadable_is_null_never_an_error(self):
        for bad in ("oops", "{}", '{"clive": 3}', '{"clive": {"version": "x", "stage": "nope"}}'):
            self.assertEqual(build(bad, "{}")["clive"], {"version": None, "stage": None})
