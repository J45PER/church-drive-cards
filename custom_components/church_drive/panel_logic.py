"""Wall panels (the Shelly Wall Display XL running the Entrance card): the rules only; Home Assistant is touched in panels.py.

A panel is an `assist_satellite` in Home Assistant so the house, the Devices page and the panel's own card all read one state
(idle, listening, processing, responding). It is added by an administrator, confirmed from the code the panel shows, and can be reset.

The house PIN is not kept here: Clive Admin hashes it and writes the hash to `input_text.house_pin_hash`. `hash_pin` and `verify_pin` below
are the same format, so the Home Assistant side can check one and the tests pin the format that the app and the panel card both use.
"""

from __future__ import annotations

import base64
import hashlib
import hmac
import re
import secrets
from typing import Any

STATES = ("idle", "listening", "processing", "responding")

PANEL_ID = re.compile(r"^[a-z][a-z0-9_]{0,31}$")

CODE_DIGITS = 6  # characters in a code, its letter included
CODE_PREFIX = "P"
CODE_SECONDS = 10 * 60
MAX_WRONG = 5
LOCK_SECONDS = 5 * 60

PIN_DIGITS = 6
PIN_ITERATIONS = 250_000
PIN_SALT_BYTES = 16
PIN_KEY_BYTES = 32
PIN_PREFIX = "pbkdf2-sha256"
_HASH = re.compile(rf"^{PIN_PREFIX}\$(\d{{1,9}})\$([0-9a-f]{{32}})\$([0-9a-f]{{{PIN_KEY_BYTES * 2}}})$")


def clean_panel_id(raw: Any) -> str | None:
    """A panel's id (it ends up in entity ids): lower case letters, digits and underscores, starting with a letter."""
    value = str(raw or "").strip().lower().replace("-", "_").replace(" ", "_")
    return value if PANEL_ID.match(value) else None


def clean_state(raw: Any) -> str | None:
    """One of the four satellite states, or None."""
    value = str(raw or "").strip().lower()
    return value if value in STATES else None


def new_code() -> str:
    """"P" for panel, then five random digits (leading zeros kept): six characters, and an app can tell what it is from the first."""
    return f"{CODE_PREFIX}{secrets.randbelow(10**(CODE_DIGITS - 1)):0{CODE_DIGITS - 1}d}"


class PairingCode:
    """The code a panel shows: changes every ten minutes and after any reset, and a run of wrong guesses locks it for a while.

    `now` is passed in (seconds) so the rules can be tested without a clock.
    """

    def __init__(self, now: float) -> None:
        self.code = new_code()
        self.issued = now
        self.wrong = 0
        self.locked_until = 0.0

    def rotate(self, now: float) -> str:
        self.code, self.issued, self.wrong, self.locked_until = new_code(), now, 0, 0.0
        return self.code

    def expires(self) -> float:
        return self.issued + CODE_SECONDS

    def expired(self, now: float) -> bool:
        return now >= self.expires()

    def locked(self, now: float) -> bool:
        return now < self.locked_until

    def check(self, guess: Any, now: float) -> str:
        """"ok", "wrong", "expired" or "locked". A right code is used up: the next one is made at once."""
        if self.locked(now):
            return "locked"
        if self.expired(now):
            self.rotate(now)
            return "expired"
        text = str(guess or "").replace(" ", "").upper()
        if len(text) == CODE_DIGITS and text.isascii() and hmac.compare_digest(text.encode(), self.code.encode()):
            self.rotate(now)
            return "ok"
        self.wrong += 1
        if self.wrong >= MAX_WRONG:
            self.locked_until = now + LOCK_SECONDS
            self.code, self.issued = new_code(), now
            self.wrong = 0
        return "wrong"


def valid_pin(pin: Any) -> bool:
    """Exactly six digits."""
    return isinstance(pin, str) and len(pin) == PIN_DIGITS and pin.isascii() and pin.isdigit()


def hash_pin(pin: str, salt: bytes | None = None, iterations: int = PIN_ITERATIONS) -> str:
    """`pbkdf2-sha256$<iterations>$<salt hex>$<hash hex>`: PBKDF2-HMAC-SHA256 of the PIN (UTF-8) with a 16 byte random salt, 32 bytes, lower case hex."""
    salt = salt if salt is not None else secrets.token_bytes(PIN_SALT_BYTES)
    key = hashlib.pbkdf2_hmac("sha256", pin.encode("utf-8"), salt, iterations, PIN_KEY_BYTES)
    return f"{PIN_PREFIX}${iterations}${salt.hex()}${key.hex()}"


def parse_hash(stored: Any) -> tuple[int, bytes, bytes] | None:
    """(iterations, salt, hash) of a stored PIN hash, or None when it is not in the format (empty, unknown, someone's typing)."""
    match = _HASH.match(str(stored or ""))
    if not match:
        return None
    iterations = int(match.group(1))
    return (iterations, bytes.fromhex(match.group(2)), bytes.fromhex(match.group(3))) if iterations > 0 else None


def verify_pin(pin: Any, stored: Any) -> bool:
    """Whether the PIN is the one that made this stored hash (always False for a bad PIN or a hash that is not in the format)."""
    parsed = parse_hash(stored)
    if parsed is None or not valid_pin(pin):
        return False
    iterations, salt, expected = parsed
    return hmac.compare_digest(hashlib.pbkdf2_hmac("sha256", pin.encode("utf-8"), salt, iterations, len(expected)), expected)


def pin_is_set(stored: Any) -> bool:
    return parse_hash(stored) is not None


# The key that locks the house PIN reminder (see pin_key.py): 256 bits, standard base64.
REMINDER_KEY_BYTES = 32


def new_reminder_key() -> str:
    return base64.b64encode(secrets.token_bytes(REMINDER_KEY_BYTES)).decode("ascii")


def valid_reminder_key(value: Any) -> bool:
    if not isinstance(value, str):
        return False
    try:
        return len(base64.b64decode(value, validate=True)) == REMINDER_KEY_BYTES
    except (ValueError, TypeError):
        return False
