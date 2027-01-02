"""What each person's car cards show, chosen by pressing and holding one (pure, so it's tested without Home Assistant)."""

from __future__ import annotations

from typing import Any

# The items a car card can show, in the card's order. Only ever added to: an app that doesn't know one ignores it.
CAR_ITEMS = ("range", "status", "fuel", "precon", "remote", "unlock", "doors", "trip", "v12", "target", "ready")


def clean_items(items: Any) -> list[str]:
    """The known items among [items], in the card's order, once each."""
    chosen = {str(i) for i in items or []}
    return [i for i in CAR_ITEMS if i in chosen]


def person_for_user(people: list[dict[str, Any]], user_id: str | None) -> str | None:
    """The person entity of a Home Assistant user, or None."""
    if not user_id:
        return None
    return next((p["entity_id"] for p in people if p.get("user_id") == user_id), None)


def set_view(views: dict[str, Any], person: str, car: str, collapsed: Any, expanded: Any) -> dict[str, Any]:
    """[views] ({person: {car device: {collapsed, expanded}}}) with one car's choice replaced."""
    mine = dict(views.get(person, {}))
    mine[car] = {"collapsed": clean_items(collapsed), "expanded": clean_items(expanded)}
    return {**views, person: mine}
