package com.churchdrive.todo

import org.json.JSONArray
import org.json.JSONObject

/** A shopping list Snap can put an item on. */
data class SnapList(val id: String, val name: String)

/** One item read from a photo of a list or a receipt. [listId] is where the house would put it; [ask] says it is unsure ("choose") or wants a new list ("make"). */
data class SnapFound(val name: String, val size: String, val listId: String?, val ask: String?, val newName: String, val onList: Boolean)

/** What the house said about a snap (see docs/SNAP-TO-SHOP.md). */
sealed interface SnapOutcome {
    /** Put on a list. [itemIds] are the new items (for Undo); [already] means it was on the list before. */
    data class Added(val item: String, val listId: String, val listName: String, val itemIds: List<String>, val already: Boolean, val ean: String, val lists: List<SnapList>, val pack: Int = 1) : SnapOutcome

    /** Clive isn't sure which list: the person picks. [suggested] is his guess, if any. */
    data class Choose(val item: String, val ean: String, val suggested: String, val lists: List<SnapList>) : SnapOutcome

    /** It fits a list that doesn't exist yet: Clive asks once, then makes it. */
    data class Make(val item: String, val ean: String, val newName: String, val lists: List<SnapList>) : SnapOutcome

    /** A barcode nobody online knows: the person says what it is. */
    data class Unknown(val ean: String) : SnapOutcome

    /** The items found on a list or receipt photo, for the person to tick. */
    data class Found(val items: List<SnapFound>, val lists: List<SnapList>) : SnapOutcome

    data class Failed(val message: String) : SnapOutcome
}

private fun lists(a: JSONArray?): List<SnapList> =
    (0 until (a?.length() ?: 0)).mapNotNull { a?.optJSONObject(it) }.map { SnapList(it.optString("id"), it.optString("name")) }

/** Reads the house's answer to a snap. [why] is used when there was no answer at all. */
fun parseSnap(raw: Any?, why: String): SnapOutcome {
    val o = raw as? JSONObject ?: return SnapOutcome.Failed(why)
    val ls = lists(o.optJSONArray("lists"))
    return when (o.optString("status")) {
        "added" -> SnapOutcome.Added(
            o.optString("item"), o.optString("list"), o.optString("list_name"),
            (0 until (o.optJSONArray("item_ids")?.length() ?: 0)).map { o.getJSONArray("item_ids").getString(it) },
            (o.optJSONArray("already")?.length() ?: 0) > 0, o.optString("ean"), ls, o.optInt("pack", 1),
        )
        "ask" -> if (o.optString("ask") == "make") SnapOutcome.Make(o.optString("item"), o.optString("ean"), o.optString("new_name"), ls)
        else SnapOutcome.Choose(o.optString("item"), o.optString("ean"), o.optString("suggested"), ls)
        "unknown" -> SnapOutcome.Unknown(o.optString("ean"))
        "found" -> SnapOutcome.Found(
            (0 until (o.optJSONArray("items")?.length() ?: 0)).mapNotNull { o.getJSONArray("items").optJSONObject(it) }.map {
                SnapFound(it.optString("name"), it.optString("size"), it.optString("list").ifEmpty { null }, it.optString("ask").ifEmpty { null }, it.optString("new_name"), it.optBoolean("on_list"))
            },
            ls,
        )
        "unreadable" -> SnapOutcome.Failed("Couldn't read that. Try again closer, in better light.")
        "invalid" -> SnapOutcome.Failed("That isn't a barcode Clive can read.")
        else -> SnapOutcome.Failed(why)
    }
}
