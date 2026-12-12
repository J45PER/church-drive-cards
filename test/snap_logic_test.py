import importlib.util
import pathlib
import unittest
from datetime import datetime, timedelta

spec = importlib.util.spec_from_file_location(
    "snap_logic", pathlib.Path(__file__).parent.parent / "custom_components" / "church_drive" / "snap_logic.py"
)
sn = importlib.util.module_from_spec(spec)
spec.loader.exec_module(sn)

LISTS = [{"id": "main", "name": "Shopping"}, {"id": "g1", "name": "Gifts"}]


class Barcodes(unittest.TestCase):
    def test_valid_ean13_and_8(self):
        self.assertEqual(sn.valid_ean("5000169000007"), "5000169000007")
        self.assertEqual(sn.valid_ean("5000 1690 00007"), "5000169000007")
        self.assertEqual(sn.valid_ean("96385074"), "96385074")

    def test_bad_check_digit_or_length(self):
        self.assertIsNone(sn.valid_ean("5000169000001"))
        self.assertIsNone(sn.valid_ean("12345"))
        self.assertIsNone(sn.valid_ean(""))
        self.assertIsNone(sn.valid_ean(None))

    def test_upc_a_and_gtin14_share_the_ean_key(self):
        self.assertEqual(sn.valid_ean("036000291452"), "0036000291452")
        self.assertEqual(sn.valid_ean("00036000291452"), "0036000291452")


class Naming(unittest.TestCase):
    def test_item_text_does_not_repeat_the_brand(self):
        self.assertEqual(sn.item_text("Hovis Soft White Bread", "Hovis"), "Hovis Soft White Bread")
        self.assertEqual(sn.item_text("Soft White Bread", "Hovis"), "Hovis Soft White Bread")
        self.assertEqual(sn.item_text("  oat   milk "), "oat milk")

    def test_parse_off(self):
        p = {"status": 1, "product": {"product_name": "Baked Beans", "brands": "Heinz, Other", "quantity": "415 g"}}
        self.assertEqual(sn.parse_off(p), {"name": "Baked Beans", "brand": "Heinz", "size": "415 g"})
        self.assertIsNone(sn.parse_off({"status": 0}))
        self.assertIsNone(sn.parse_off({"status": 1, "product": {"product_name": ""}}))
        self.assertIsNone(sn.parse_off("nope"))


class Cache(unittest.TestCase):
    def test_put_and_a_correction_sticks(self):
        e = sn.make_entry("5000169000007", "Beans", "Heinz", "415 g", "off", "2026-12-06")
        c = sn.cache_put({}, e)
        c = sn.cache_fix(c, "5000169000007", "Heinz Baked Beans", today="2026-12-07")
        self.assertTrue(c["5000169000007"]["fixed"])
        again = sn.cache_put(c, sn.make_entry("5000169000007", "Wrong name", "", "", "off", "2026-12-08"))
        self.assertEqual(again["5000169000007"]["name"], "Heinz Baked Beans")

    def test_refresh_keeps_the_usual_list(self):
        c = sn.cache_put({}, sn.make_entry("5000169000007", "Beans", "", "", "off", "2026-12-06"))
        c = sn.remember_list(c, "5000169000007", "Gifts")
        c = sn.cache_put(c, sn.make_entry("5000169000007", "Beans", "", "", "off", "2026-12-09"))
        self.assertEqual(c["5000169000007"]["list"], "Gifts")

    def test_full_cache_drops_the_oldest(self):
        old = sn.MAX_CACHE
        sn.MAX_CACHE = 2
        try:
            c = {}
            for i, d in enumerate(("2026-01-01", "2026-02-01", "2026-03-01")):
                c = sn.cache_put(c, sn.make_entry(f"{i:08d}", f"Item {i}", "", "", "off", d))
            self.assertEqual(sorted(c), ["00000001", "00000002"])
        finally:
            sn.MAX_CACHE = old

    def test_fix_ignores_an_empty_name(self):
        c = {"x": {"name": "A"}}
        self.assertEqual(sn.cache_fix(c, "x", "  "), c)


class Found(unittest.TestCase):
    def test_clean_found_tidies_and_dedupes(self):
        data = {"items": [
            {"name": "Milk", "confidence": 0.9}, {"name": "milk"}, {"name": ""}, "junk",
            {"name": "Bin bags", "confidence": 5, "list": "Shopping"},
        ]}
        out = sn.clean_found(data, "list")
        self.assertEqual([i["name"] for i in out], ["Bin bags", "Milk"])
        self.assertEqual(out[0]["confidence"], 1.0)

    def test_auto_mode_keeps_everything_it_read(self):
        data = {"items": [{"name": "Milk", "confidence": 0.9}, {"name": "Eggs", "confidence": 0.8}]}
        self.assertEqual([i["name"] for i in sn.clean_found(data, "auto")], ["Milk", "Eggs"])
        self.assertEqual(len(sn.clean_found(data, "product")), 1)
        self.assertIn("auto", sn.MODES)

    def test_product_mode_keeps_the_most_likely_one(self):
        out = sn.clean_found({"items": [{"name": "A", "confidence": 0.3}, {"name": "B", "confidence": 0.8}]}, "product")
        self.assertEqual([i["name"] for i in out], ["B"])

    def test_not_a_list(self):
        self.assertEqual(sn.clean_found("nothing", "list"), [])
        self.assertEqual(sn.clean_found(None, "list"), [])


class Route(unittest.TestCase):
    def test_no_suggestion_is_groceries(self):
        self.assertEqual(sn.route({"name": "Milk"}, LISTS, "main"), {"list": "main"})

    def test_sure_grocery(self):
        self.assertEqual(sn.route({"list": "Groceries", "list_confidence": 0.9}, LISTS, "main"), {"list": "main"})

    def test_unsure_grocery_asks(self):
        self.assertEqual(sn.route({"list": "Groceries", "list_confidence": 0.3}, LISTS, "main"), {"ask": "choose"})

    def test_existing_list_when_sure(self):
        self.assertEqual(sn.route({"list": "gifts", "list_confidence": 0.9}, LISTS, "main"), {"list": "g1"})

    def test_unsure_other_list_asks_which(self):
        self.assertEqual(sn.route({"list": "Gifts", "list_confidence": 0.4}, LISTS, "main"), {"ask": "choose"})

    def test_missing_list_asks_to_make_it(self):
        self.assertEqual(
            sn.route({"list": "Clothes", "list_confidence": 0.85}, LISTS, "main"), {"ask": "make", "new_name": "Clothes"}
        )

    def test_the_usual_list_wins(self):
        self.assertEqual(sn.route({"list": "Shopping", "list_confidence": 0.9}, LISTS, "main", usual="Gifts"), {"list": "g1"})

    def test_a_usual_list_that_is_gone_falls_back(self):
        self.assertEqual(sn.route({"name": "x"}, LISTS, "main", usual="Deleted"), {"list": "main"})


class Photos(unittest.TestCase):
    def test_name_round_trip(self):
        now = datetime(2026, 12, 6, 12, 0, 0)
        n = sn.photo_name(now, "ABCDEF123456XYZ")
        self.assertEqual(sn.photo_stamp(n), now)

    def test_only_old_snap_photos_expire(self):
        now = datetime(2026, 12, 14, 12, 0, 0)
        old = sn.photo_name(now - timedelta(days=8), "a1")
        fresh = sn.photo_name(now - timedelta(days=6), "b2")
        self.assertEqual(sn.expired_photos([old, fresh, "holiday.jpg", "snap-bad-1.jpg"], now), [old])

    def test_keep_time_is_one_of_the_choices(self):
        now = datetime(2026, 12, 14, 12, 0, 0)
        three = sn.photo_name(now - timedelta(days=4), "c3")
        self.assertEqual(sn.expired_photos([three], now, sn.keep_for(3)), [three])
        self.assertEqual(sn.expired_photos([three], now, sn.keep_for(14)), [])
        self.assertEqual(sn.keep_for(5), timedelta(days=7))
        self.assertEqual(sn.keep_for("x"), timedelta(days=7))


class Multipacks(unittest.TestCase):
    def test_a_pack_is_read_from_the_size(self):
        self.assertEqual([sn.parse_pack(q) for q in ("8 x 330 ml", "4x150g", "pack of 6", "24 cans", "330 ml", "500 g", "")], [8, 4, 6, 24, 1, 1, 1])

    def test_a_kind_is_remembered_whatever_its_size_or_word_order_of_the_size(self):
        kinds = sn.learn_kind(sn.learn_kind({}, "Pepsi Max No Sugar 330 ml", 8), "Weetabix", 1)
        self.assertEqual(sn.kind_pack(kinds, "Pepsi Max No Sugar 8 x 330ml cans"), 8)
        self.assertEqual(sn.kind_pack(kinds, "Weetabix 24"), 1)
        self.assertIsNone(sn.kind_pack(kinds, "Coca Cola"))
        self.assertEqual(sn.pack_hints(kinds), "- pepsi max no sugar: pack of 8\n- weetabix: single")

    def test_which_pack_wins(self):
        kinds = {"pepsi max": 8}
        self.assertEqual(sn.resolve_pack(6, True, kinds, "Pepsi Max", 12, 0.9), 6, "set for the barcode")
        self.assertEqual(sn.resolve_pack(4, False, kinds, "Pepsi Max", 12, 0.9), 4, "the size says so")
        self.assertEqual(sn.resolve_pack(1, False, kinds, "Pepsi Max Cherry", 12, 0.9), 8, "learned for the kind")
        self.assertEqual(sn.resolve_pack(1, False, {}, "Fanta", 12, 0.9), 12, "the model is sure")
        self.assertEqual(sn.resolve_pack(1, False, {}, "Fanta", 12, 0.4), 1, "the model is not sure")
        self.assertEqual(sn.resolve_pack(1, False, {}, "Fanta", 12, 0.4, 0.3), 12, "the setting asks for less")

    def test_a_pack_set_by_hand_sticks_to_the_barcode(self):
        cache = sn.cache_put({}, sn.make_entry("5000169000007", "Beans", "", "415 g", "off", "2026-12-06"))
        self.assertEqual(sn.cache_pack(cache, "5000169000007", 4)["5000169000007"]["pack"], 4)
        self.assertTrue(sn.cache_pack(cache, "5000169000007", 4)["5000169000007"]["pack_fixed"])


if __name__ == "__main__":
    unittest.main()


class PhotoForBarcode(unittest.TestCase):
    def test_a_photo_taken_for_an_unknown_barcode_is_remembered_under_it(self):
        e = sn.entry_from_photo("5000157024671", {"name": "Heinz Baked Beans", "size": "4 x 415 g"}, "2026-12-10")
        self.assertEqual((e["ean"], e["name"], e["source"], e["size"], e["pack"]), ("5000157024671", "Heinz Baked Beans", "photo", "4 x 415 g", 4))

    def test_nothing_is_remembered_without_a_real_barcode_or_a_name(self):
        self.assertIsNone(sn.entry_from_photo("", {"name": "Beans"}, "2026-12-10"))
        self.assertIsNone(sn.entry_from_photo("123", {"name": "Beans"}, "2026-12-10"))
        self.assertIsNone(sn.entry_from_photo("5000157024671", {"name": "  "}, "2026-12-10"))
        self.assertIsNone(sn.entry_from_photo("5000157024671", None, "2026-12-10"))


class LinkedPhotos(unittest.TestCase):
    PHOTO = "snap-20261201090000-ab12cd34.jpg"

    def test_a_photo_is_linked_to_a_known_barcode_only(self):
        cache = {"5000000000000": {"ean": "5000000000000", "name": "Yoghurt"}}
        linked = sn.cache_photo(cache, "5000000000000", self.PHOTO)
        self.assertEqual(linked["5000000000000"]["photo"], self.PHOTO)
        self.assertEqual(sn.cache_photo(cache, "9999999999999", self.PHOTO), cache)
        self.assertEqual(sn.cache_photo(cache, "5000000000000", "not-a-snap.jpg"), cache)

    def test_linked_photos_are_listed_so_the_sweep_keeps_them(self):
        cache = sn.cache_photo({"5000000000000": {"ean": "5000000000000", "name": "Y"}, "1": {"name": "Z"}}, "5000000000000", self.PHOTO)
        self.assertEqual(sn.linked_photos(cache), {self.PHOTO})
