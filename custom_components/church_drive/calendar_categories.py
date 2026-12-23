"""Categories for the calendar items that are not tasks (no Home Assistant in here, so they can be tested alone).

An item that is not a task (marked "not a task", or on a calendar with tasks switched off) wears a category: Payday, Birthday, Visit,
Holiday and so on, each with an icon of the house's own set. Clive guesses one from the title; a person can change it, and Clive
remembers the change for the whole house, so every app guesses better next time. A title he cannot place is an "Event".

What Clive has learned is {"titles": {title: category}, "words": {word: {category: n}}}. A title someone has set before is always
that category again; a word is learned only when it is not already a keyword of a category, so one change ("Dinner at Gran's" is a Visit
because of "gran's") never drags "Gran's birthday" away from Birthday. A learned word beats a keyword once it has been taught twice.
"""

from __future__ import annotations

import re
from typing import Any

DEFAULT = "event"

# (key, name, the house icon, the words that give it away). The order is the order they are offered in. More are added to the end: the apps
# draw any category the house sends, using the icon name given, so a new one needs no app release.
CATEGORIES: tuple[tuple[str, str, str, tuple[str, ...]], ...] = (
    ("payday", "Payday", "cd:pound", ("payday", "pay day", "salary", "wages")),
    ("birthday", "Birthday", "cd:gift", ("birthday", "bday", "b'day", "birthdays")),
    ("anniversary", "Anniversary", "cd:heart-sparkle", ("anniversary",)),
    ("visit", "Visit", "cd:pin-person", ("visit", "visiting", "visitors", "coming round", "pop round", "popping round", "come round", "staying", "stay over", "sleepover")),
    ("holiday", "Holiday", "cd:plane", ("holiday", "holidays", "vacation", "annual leave", "days off", "day off")),
    ("appointment", "Appointment", "cd:calendar-clock", ("appointment", "appt", "interview", "consultation", "booking")),
    ("bills", "Bills", "cd:receipt", ("bill", "bills", "rent", "mortgage", "council tax", "direct debit", "invoice", "subscription", "tv licence", "licence")),
    ("school", "School", "cd:book", ("school", "parents' evening", "parents evening", "nursery", "term", "inset", "nativity", "sports day", "assembly", "homework", "exam", "exams", "college", "university", "half term")),
    ("work", "Work", "cd:briefcase", ("work", "shift", "shifts", "office", "conference", "training", "deadline", "payroll")),
    ("travel", "Travel", "cd:pin", ("flight", "train", "airport", "taxi", "journey", "ferry", "coach", "travel", "trip", "drive to", "pick up from", "drop off")),
    ("bins", "Bins", "cd:wheelie-bin", ("bin", "bins", "recycling", "recycle", "garden waste", "bin day", "refuse")),
    ("medical", "Medical", "cd:medical", ("doctor", "dentist", "dental", "gp", "hospital", "optician", "nurse", "physio", "vaccine", "vaccination", "jab", "clinic", "medical", "scan", "blood test", "checkup", "check-up", "surgery", "prescription")),
    ("event", "Event", "cd:calendar", ()),
    ("meeting", "Meeting", "cd:group", ("meeting", "meet", "workshop", "standup", "stand-up", "review", "1:1", "committee")),
    ("call", "Call", "cd:phone", ("call", "phone", "ring", "zoom", "facetime", "skype", "video call")),
    ("exercise", "Exercise", "cd:dumbbell", ("gym", "run", "running", "jog", "swim", "swimming", "yoga", "pilates", "workout", "exercise", "parkrun", "cycle", "cycling", "spin", "walk", "hike", "fitness")),
    ("shopping", "Shopping", "cd:cart", ("shopping", "shop", "tesco", "asda", "sainsbury", "sainsburys", "aldi", "lidl", "morrisons", "waitrose", "groceries", "supermarket", "food shop")),
    ("car", "Car", "cd:car", ("mot", "car service", "tyres", "tyre", "garage", "car", "vehicle", "car wash", "road tax", "car tax")),
    ("pet", "Pet and vet", "cd:paw", ("vet", "groomer", "dog", "cat", "pet", "kennel", "worming", "puppy", "kitten")),
    ("repairs", "Repairs", "cd:home-repair", ("repair", "repairs", "fix", "plumber", "electrician", "boiler", "engineer", "builder", "handyman", "maintenance", "gas safety", "roofer", "decorator")),
    ("music", "Music", "cd:music-note", ("concert", "gig", "choir", "band", "piano", "guitar", "rehearsal", "music", "orchestra", "festival", "singing", "drums")),
    ("film", "Film and TV", "cd:television-play", ("film", "movie", "cinema", "netflix", "film night", "movie night", "theatre", "panto")),
    ("meal", "Meal", "cd:fork-knife", ("dinner", "lunch", "breakfast", "brunch", "restaurant", "takeaway", "meal", "bbq", "barbecue", "pub", "supper", "dine", "cafe")),
    ("delivery", "Delivery", "cd:parcel", ("delivery", "deliveries", "parcel", "courier", "amazon", "dpd", "evri", "hermes", "royal mail", "package", "postman")),
    ("garden", "Garden", "cd:room-garden", ("garden", "gardening", "gardener", "lawn", "mow", "mowing", "weed", "weeding", "hedge", "allotment", "plant", "planting", "prune", "pruning", "compost", "bulbs", "greenhouse", "patio", "decking")),
    ("catchup", "Catch-up", "cd:cup-of-tea", ("catch up", "catch-up", "catchup", "coffee", "tea", "cuppa", "brew", "natter", "chat", "coffee morning")),
)

KEYS = tuple(c[0] for c in CATEGORIES)
NAMES = {c[0]: c[1] for c in CATEGORIES}
ICONS = {c[0]: c[2] for c in CATEGORIES}
# When two categories both fit a title, the more specific one wins: "Vet appointment" is Pet and vet, not an Appointment.
PRIORITY = (
    "payday", "birthday", "anniversary", "bins", "medical", "pet", "school", "bills", "repairs", "garden", "car", "delivery", "shopping", "exercise", "music",
    "film", "meal", "holiday", "travel", "call", "meeting", "work", "catchup", "visit", "appointment", "event",
)
_STOP = frozenset("the and for with from your our their this that you are was were will have has had not but all any one two get got going out off".split())
_TITLES_MAX = 500
_WORDS_MAX = 600


def listing() -> list[dict[str, str]]:
    """The categories as the apps are told about them (key, name, icon), in the order they are offered."""
    return [{"key": k, "name": n, "icon": i} for k, n, i, _ in CATEGORIES]


def _plain(title: Any) -> str:
    text = re.sub(r"^(?:✓|✅)\s*", "", str(title or "").strip().lower())
    return re.sub(r"[^a-z0-9'’:\-\s]", " ", text.replace("’", "'"))


def words_of(title: Any) -> list[str]:
    return re.findall(r"[a-z0-9][a-z0-9'\-:]*", _plain(title))


def norm_title(title: Any) -> str:
    return " ".join(words_of(title))[:120]


def _has(padded: str, token_set: set[str], kw: str) -> bool:
    if " " in kw or "-" in kw or ":" in kw:
        return f" {kw} " in padded
    return kw in token_set or kw + "s" in token_set or (kw.endswith("s") and kw[:-1] in token_set)


def keyword_hits(title: Any) -> dict[str, list[str]]:
    """{category: [the keywords found]} for a title."""
    toks = words_of(title)
    padded = " " + " ".join(toks) + " "
    token_set = set(toks)
    out: dict[str, list[str]] = {}
    for key, _, _, kws in CATEGORIES:
        found = [kw for kw in kws if _has(padded, token_set, kw)]
        if found:
            out[key] = found
    return out


def clean_model(raw: Any) -> dict[str, Any]:
    """What Clive has learned, tidied: {"titles": {title: category}, "words": {word: {category: n}}}."""
    out: dict[str, Any] = {"titles": {}, "words": {}}
    if isinstance(raw, dict):
        titles = raw.get("titles")
        if isinstance(titles, dict):
            for t, c in list(titles.items())[-_TITLES_MAX:]:
                if isinstance(t, str) and t and c in KEYS:
                    out["titles"][t[:120]] = c
        words = raw.get("words")
        if isinstance(words, dict):
            for w, counts in list(words.items())[:_WORDS_MAX]:
                if isinstance(w, str) and re.match(r"^[a-z0-9'\-:]{1,30}$", w) and isinstance(counts, dict):
                    kept = {c: min(n, 50) for c, n in counts.items() if c in KEYS and isinstance(n, int) and n > 0}
                    if kept:
                        out["words"][w] = kept
    return out


def learn(model: Any, title: Any, category: str | None) -> dict[str, Any]:
    """A person set this title's category (or cleared it): remember the title, and the words that no category already claims."""
    model = clean_model(model)
    key = norm_title(title)
    if not key:
        return model
    if category not in KEYS:
        model["titles"].pop(key, None)
        return model
    model["titles"].pop(key, None)
    model["titles"][key] = category
    if len(model["titles"]) > _TITLES_MAX:
        for old in list(model["titles"])[: len(model["titles"]) - _TITLES_MAX]:
            model["titles"].pop(old, None)
    claimed = {kw for _, _, _, kws in CATEGORIES for kw in kws}
    for w in words_of(title):
        if len(w) < 3 or w in _STOP or w in claimed or w + "s" in claimed or (w.endswith("s") and w[:-1] in claimed):
            continue
        counts = model["words"].setdefault(w, {})
        counts[category] = min(counts.get(category, 0) + 1, 50)
    if len(model["words"]) > _WORDS_MAX:
        for old in list(model["words"])[: len(model["words"]) - _WORDS_MAX]:
            model["words"].pop(old, None)
    return model


def guess(title: Any, model: Any = None) -> tuple[str, str]:
    """(category, why) Clive gives a title. why is empty when he could not place it (the category is then Event)."""
    model = clean_model(model)
    key = norm_title(title)
    seen = model["titles"].get(key)
    if seen:
        return seen, "a title you have set before"
    hits = keyword_hits(title)
    learned: dict[str, int] = {}
    learned_word: dict[str, str] = {}
    for w in words_of(title):
        for c, n in (model["words"].get(w) or {}).items():
            learned[c] = learned.get(c, 0) + n
            learned_word.setdefault(c, w)
    best_kw = max(hits, key=lambda c: (len(hits[c]), -PRIORITY.index(c) if c in PRIORITY else 0)) if hits else None
    if learned:
        top = max(learned, key=lambda c: (learned[c], -PRIORITY.index(c) if c in PRIORITY else 0))
        # One lesson fills a gap; it takes two to overrule a keyword.
        if best_kw is None or learned[top] >= 2 or top == best_kw:
            return top, f"“{learned_word[top]}”, which you taught him"
    if best_kw:
        return best_kw, f"“{hits[best_kw][0].capitalize()}” in the title"
    return DEFAULT, ""


def category_of(event: dict[str, Any], marks: dict[str, str] | None, model: Any = None) -> tuple[str, str, str]:
    """(category, by, why) for an event: by is "you" (they chose it), "clive" (he guessed) or "none" (he could not place it, so it is an Event)."""
    chosen = (marks or {}).get(event.get("id")) or (marks or {}).get(event.get("series") or "")
    if chosen in KEYS:
        return chosen, "you", "You chose this"
    cat, why = guess(event.get("title", ""), model)
    if why:
        return cat, "clive", why
    return DEFAULT, "none", "Clive wasn't sure, so it's an Event"


def set_mark(marks: dict[str, str], event_id: str, category: str | None) -> dict[str, str]:
    """A copy of the marks with this event set to a category or cleared. Old marks beyond 2000 drop off."""
    out = {k: v for k, v in (marks or {}).items() if v in KEYS}
    if category in KEYS:
        out[event_id] = category
    else:
        out.pop(event_id, None)
    if len(out) > 2000:
        for k in list(out)[: len(out) - 2000]:
            out.pop(k, None)
    return out
