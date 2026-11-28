import importlib.util
import pathlib
import unittest

spec = importlib.util.spec_from_file_location(
    "approvals_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "approvals_logic.py"
)
al = importlib.util.module_from_spec(spec)
spec.loader.exec_module(al)

IAN = {"entity_id": "person.ian", "first": "Ian", "admin": False, "home": "not_home"}
JAMIE = {"entity_id": "person.jamie", "first": "Jamie", "admin": True, "home": "home"}


class Rule(unittest.TestCase):
    def test_kinds_by_entity(self):
        self.assertEqual(al.kind_of("climate.upstairs"), "heating")
        self.assertEqual(al.kind_of("fan.hayleys_bedroom_air_purifier"), "fans")
        self.assertEqual(al.kind_of("light.garden"), "lights")
        self.assertEqual(al.kind_of("lock.front"), "doors")
        self.assertEqual(al.kind_of("media_player.tv"), "other")

    def test_defaults_are_heating_and_fans_only(self):
        s = al.default_settings()
        self.assertEqual([k for k, v in s["kinds"].items() if v], ["heating", "fans"])
        self.assertEqual(s["minutes"], 30)

    def test_needs_approval_only_away_non_admin_with_an_admin_home(self):
        s = al.default_settings()
        self.assertTrue(al.needs_approval(s, ["climate.upstairs"], IAN, True))
        self.assertFalse(al.needs_approval(s, ["climate.upstairs"], IAN, False))  # nobody to approve
        self.assertFalse(al.needs_approval(s, ["climate.upstairs"], {**IAN, "home": "home"}, True))  # they are home
        self.assertFalse(al.needs_approval(s, ["climate.upstairs"], JAMIE, True))  # an admin
        self.assertFalse(al.needs_approval(s, ["light.garden"], IAN, True))  # lights are off by default
        self.assertFalse(al.needs_approval(s, ["climate.upstairs"], None, True))  # nobody behind the call
        self.assertFalse(al.needs_approval(s, [], IAN, True))

    def test_a_kind_can_be_switched_on(self):
        s = al.clean_settings({"kinds": {"lights": True}})
        self.assertTrue(al.needs_approval(s, ["light.garden"], IAN, True))

    def test_settings_are_cleaned(self):
        s = al.clean_settings({"kinds": {"heating": False, "nonsense": True}, "minutes": 1})
        self.assertFalse(s["kinds"]["heating"])
        self.assertNotIn("nonsense", s["kinds"])
        self.assertEqual(s["minutes"], 5)
        self.assertEqual(al.clean_settings({"minutes": 9999})["minutes"], 240)
        kept = al.clean_settings({"minutes": "x"}, {"kinds": {"fans": False}, "minutes": 45})
        self.assertEqual(kept["minutes"], 45)
        self.assertFalse(kept["kinds"]["fans"])


class Words(unittest.TestCase):
    def test_plain_descriptions(self):
        self.assertEqual(al.describe("Upstairs heating", "climate", "set_temperature", {"temperature": 23.0}), "Upstairs heating to 23°")
        self.assertEqual(al.describe("Upstairs heating", "climate", "set_temperature", {"temperature": 19.5}), "Upstairs heating to 19.5°")
        self.assertEqual(al.describe("Upstairs", "climate", "set_preset_mode", {"preset_mode": "eco"}), "Upstairs to Eco")
        self.assertEqual(al.describe("Purifier", "fan", "set_preset_mode", {"preset_mode": "turbo"}), "Purifier to Turbo")
        self.assertEqual(al.describe("Bedroom fan", "fan", "set_percentage", {"percentage": 66}), "Bedroom fan to 66%")
        self.assertEqual(al.describe("Bedroom fan", "fan", "turn_off", {}), "Bedroom fan off")


class Lifecycle(unittest.TestCase):
    def make(self, rid=1, now=1000.0, minutes=30, entity="climate.upstairs"):
        return al.new_request(rid, IAN, [entity], ["Upstairs heating"], "climate", "set_temperature", {"temperature": 23}, now, minutes)

    def test_new_request_waits_and_expires_after_the_time(self):
        r = self.make()
        self.assertEqual(r["status"], "pending")
        self.assertEqual(r["expires"], 1000.0 + 1800)
        self.assertEqual(al.expire_due([r], 1000.0 + 1799), [])
        self.assertEqual(al.expire_due([r], 1000.0 + 1800), [r])
        self.assertEqual(r["status"], "expired")
        self.assertEqual(al.expire_due([r], 5000.0), [])  # only once

    def test_a_new_request_replaces_the_same_one(self):
        a = self.make(1)
        al.replace_same([a], "person.ian", ["climate.upstairs"])
        self.assertEqual(a["status"], "cancelled")
        b = self.make(2, entity="climate.downstairs")
        al.replace_same([b], "person.ian", ["climate.upstairs"])
        self.assertEqual(b["status"], "pending")

    def test_who_sees_what(self):
        a = self.make(1)
        done = self.make(2)
        done["status"] = "approved"
        cancelled = self.make(3)
        cancelled["status"] = "cancelled"
        other = dict(self.make(4), person="person.hayley")
        everything = [a, done, cancelled, other]
        self.assertEqual([r["id"] for r in al.visible_to(everything, None, True)], [1, 4])  # an admin: those waiting
        self.assertEqual([r["id"] for r in al.visible_to(everything, "person.ian", False)], [1, 2])  # a person: their own
        self.assertEqual(al.visible_to(everything, None, False), [])

    def test_answered_requests_are_dropped_after_ten_minutes(self):
        old = self.make(1)
        old["status"], old["answered"] = "approved", 1000.0
        fresh = self.make(2)
        fresh["status"], fresh["answered"] = "denied", 1500.0
        waiting = self.make(3)
        kept = al.tidy([old, fresh, waiting], 1000.0 + 700)
        self.assertEqual([r["id"] for r in kept], [2, 3])

    def test_public_has_no_call(self):
        self.assertNotIn("data", al.public(self.make()))
        self.assertNotIn("service", al.public(self.make()))


if __name__ == "__main__":
    unittest.main()
