"""Tests for the wall panel rules (custom_components/church_drive/panel_logic.py)."""

import importlib.util
import pathlib
import unittest

spec = importlib.util.spec_from_file_location("panel_logic", pathlib.Path(__file__).resolve().parent.parent / "custom_components" / "church_drive" / "panel_logic.py")
p = importlib.util.module_from_spec(spec)
spec.loader.exec_module(p)

# The same vector EntrancePin.kt in the panel card and HousePinTest.kt in Clive Admin use (RFC 7914 style: password / salt / 1 iteration).
VECTOR = "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b"


class IdsAndStatesTest(unittest.TestCase):
    def test_panel_id(self):
        self.assertEqual(p.clean_panel_id(" Entrance "), "entrance")
        self.assertEqual(p.clean_panel_id("front-door"), "front_door")
        for bad in ("", None, "1door", "a b!", "x" * 40):
            self.assertIsNone(p.clean_panel_id(bad))

    def test_states(self):
        self.assertEqual([p.clean_state(s) for s in ("Idle", "listening", " processing", "RESPONDING")], ["idle", "listening", "processing", "responding"])
        self.assertIsNone(p.clean_state("thinking"))
        self.assertIsNone(p.clean_state(None))


class PairingCodeTest(unittest.TestCase):
    def test_new_code_is_a_p_and_five_digits(self):
        for _ in range(200):
            c = p.new_code()
            self.assertTrue(len(c) == 6 and c[0] == "P" and c[1:].isdigit())

    def test_typed_in_small_letters_with_a_space(self):
        c = p.PairingCode(1000.0)
        self.assertEqual(c.check(f"{c.code[:3]} {c.code[3:]}".lower(), 1001.0), "ok")

    def test_right_code_is_used_up(self):
        c = p.PairingCode(1000.0)
        first = c.code
        self.assertEqual(c.check(first, 1001.0), "ok")
        self.assertEqual(c.issued, 1001.0)
        # the next code is made at once, so the one just used cannot pair again (unless the new one is the same by chance)
        if c.code != first:
            self.assertEqual(c.check(first, 1002.0), "wrong")

    def test_expiry_rotates(self):
        c = p.PairingCode(0.0)
        old = c.code
        self.assertEqual(c.check(old, p.CODE_SECONDS + 1), "expired")
        self.assertEqual(c.issued, p.CODE_SECONDS + 1)

    def test_wrong_guesses_lock(self):
        c = p.PairingCode(0.0)
        wrong = "000000" if c.code != "000000" else "000001"
        for _ in range(p.MAX_WRONG - 1):
            self.assertEqual(c.check(wrong, 1.0), "wrong")
        self.assertEqual(c.check(wrong, 1.0), "wrong")
        self.assertTrue(c.locked(2.0))
        self.assertEqual(c.check(c.code, 2.0), "locked")
        self.assertFalse(c.locked(1.0 + p.LOCK_SECONDS + 1))

    def test_bad_input_is_wrong(self):
        c = p.PairingCode(0.0)
        for guess in (None, "", "12345", "1234567", "abcdef"):
            self.assertEqual(c.check(guess, 1.0), "wrong")

    def test_rotate_clears_a_lock(self):
        c = p.PairingCode(0.0)
        c.locked_until = 99999.0
        c.rotate(5.0)
        self.assertFalse(c.locked(6.0))


class PinTest(unittest.TestCase):
    def test_vector(self):
        import hashlib
        self.assertEqual(hashlib.pbkdf2_hmac("sha256", b"password", b"salt", 1, 32).hex(), VECTOR)

    def test_exact_format(self):
        salt = bytes(range(16))
        h = p.hash_pin("123456", salt)
        parts = h.split("$")
        self.assertEqual(parts[:3], ["pbkdf2-sha256", "250000", salt.hex()])
        self.assertEqual(len(parts[3]), 64)
        self.assertEqual(h, h.lower())

    def test_fixed_value(self):
        # Pinned so the Kotlin code (Clive Admin and the panel card) can be checked against a known string.
        salt = bytes.fromhex("000102030405060708090a0b0c0d0e0f")
        self.assertEqual(p.hash_pin("123456", salt, 1000), "pbkdf2-sha256$1000$000102030405060708090a0b0c0d0e0f$6e3849111be8d3070634220666e93c55dbfd75e923f34d35716805464c0a7eaf")

    def test_salts_differ(self):
        self.assertNotEqual(p.hash_pin("123456"), p.hash_pin("123456"))

    def test_verify(self):
        h = p.hash_pin("482916", iterations=1000)
        self.assertTrue(p.verify_pin("482916", h))
        self.assertFalse(p.verify_pin("482917", h))
        self.assertFalse(p.verify_pin("48291", h))
        self.assertFalse(p.verify_pin(482916, h))
        self.assertFalse(p.verify_pin("482916", ""))
        self.assertFalse(p.verify_pin("482916", "pbkdf2-sha256$0$00$00"))

    def test_valid_pin(self):
        self.assertTrue(p.valid_pin("000000"))
        for bad in ("12345", "1234567", "12345a", "١٢٣٤٥٦", " 12345", None, 123456):
            self.assertFalse(p.valid_pin(bad), bad)

    def test_parse_and_is_set(self):
        self.assertTrue(p.pin_is_set(p.hash_pin("123456", iterations=10)))
        for bad in (None, "", "unknown", "pbkdf2-sha256$250000$zz$yy", "PBKDF2-SHA256$1$" + "0" * 32 + "$" + "0" * 64):
            self.assertFalse(p.pin_is_set(bad))


class ReminderKeyTest(unittest.TestCase):
    def test_new_keys_are_valid_and_different(self):
        a, b = p.new_reminder_key(), p.new_reminder_key()
        self.assertTrue(p.valid_reminder_key(a))
        self.assertNotEqual(a, b)

    def test_bad_keys_are_refused(self):
        for bad in (None, 5, "", "abc", "!!!!", "QUJD", p.new_reminder_key()[:-4]):
            self.assertFalse(p.valid_reminder_key(bad), bad)


if __name__ == "__main__":
    unittest.main()
