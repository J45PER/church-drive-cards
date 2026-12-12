package com.churchdrive.app.ui

import org.json.JSONArray
import org.json.JSONObject

/** One thing to buy. [status] is "open", "bought" or "unavailable". */
data class ShoppingItem(
    val id: String,
    val text: String,
    val status: String,
    /** How many (1 unless said), a short note ("semi-skimmed") and the aisle it is sorted into; empty for a step. */
    val qty: Int = 1,
    val note: String = "",
    val cat: String = "",
    /** How many are in one pack (a multipack of 8 cans is 8); 1 when it is not a multipack. [qty] is how many packs (or items) to buy. */
    val pack: Int = 1,
    /** Shopping mode: how many are in the trolley so far, and (on a part-bought item) how many were wanted in all; 0 when none. */
    val got: Int = 0,
    val orig: Int = 0,
    /** The unavailable part of a part-bought item on a trip (so Found it can join it back); empty otherwise. */
    val twinOf: String = "",
    /** Whether the house knows the pack size ("known"), Clive is not sure of it ("unsure"), or it was never asked (empty). */
    val psize: String = "",
    /** Why it is on the list, shown under its name: "frequent" (Frequently purchased), "last" (From last shop), "missed" (Not available last time), or empty. */
    val label: String = "",
    /** The snapped photo this item came from (Snap to Shop), when it was added from a product photo: scanning its barcode links the photo to it. */
    val photo: String = "",
    /** When this was bought in place of something that was not available: what that was. */
    val instead: String = "",
    /** A step's own reminders (a steps list with a place or time per step): where, and when ("YYYY-MM-DD HH:MM"); none when not set. */
    val place: ShoppingPlace? = null,
    val at: String = "",
) {
    /** The words under the name for [label], or "" for an ordinary item. */
    val labelText: String get() = when (label) { "frequent" -> "Frequently purchased"; "last" -> "From last shop"; "missed" -> "Not available last time"; else -> "" }

    /** "Milk x2" style label of the quantity, or "" for one. */
    val qtyLabel: String get() = if (qty > 1) "x$qty" else ""

    /** "Pack of 8", or "" when it is not a multipack. */
    val packLabel: String get() = if (pack > 1) "Pack of $pack" else ""
}

/** The last finished shop: when it was (an ISO time) and what was bought. */
data class LastShop(val at: String, val items: List<LastShopItem>)
data class LastShopItem(val text: String, val cat: String, val qty: Int)

/** A shopping list: one task on each person's to-do list, with these items inside. */
data class ShoppingList(
    val id: String,
    val name: String,
    val people: List<String>,
    val date: String,
    val time: String,
    val places: List<ShoppingPlace>,
    val done: Boolean,
    val items: List<ShoppingItem>,
    /** "shopping" (the default), "steps" (a checklist that works the same way with different words) or "project" (a longer checklist with its own page). */
    val kind: String = "shopping",
    /** The shopping list that is always there, shared by everyone and never finished (the others are trips). */
    val main: Boolean = false,
    /** A steps list or project done in order (the next step leads) or in any order (a step is only suggested). A list the house made before this was added reads as in order. */
    val ordered: Boolean = true,
    /** A steps list where each step has its own place and time (instead of one place for the whole list). */
    val perStep: Boolean = false,
    /** The ids of later steps whose time has passed while an earlier step is not done (the app asks whether to change the reminders). */
    val overdue: List<String> = emptyList(),
) {
    val open: Int get() = items.count { it.status == "open" }
    /** The step to do now: the first one still open, whatever the order (for an unordered list it is only a suggestion). */
    val next: ShoppingItem? get() = items.firstOrNull { it.status == "open" }
    val isSteps: Boolean get() = kind == "steps"
    val isProject: Boolean get() = kind == "project"
    val title: String get() = name.ifBlank { if (isProject) "Project" else if (isSteps) "Steps" else "Shopping" }
}

/** The line under a steps list or project's name on its button: what is next (in order), how many are left (any order), or that it is done. */
fun checklistLine(list: ShoppingList): String {
    val open = list.items.count { it.status == "open" }
    return when {
        list.items.isEmpty() -> "No steps yet"
        open == 0 -> "All done"
        list.ordered -> "Next: ${list.next?.text.orEmpty()}"
        else -> "Any order · $open left"
    }
}

/** Somewhere a list will be bought, found with a Google Maps search (any shop anywhere), kept with its coordinates. */
data class ShoppingPlace(val name: String, val address: String, val lat: Double, val lon: Double) {
    fun toJson(): JSONObject = JSONObject().put("name", name).put("address", address).put("lat", lat).put("lon", lon)
}

fun parsePlace(o: JSONObject): ShoppingPlace? =
    if (o.has("lat") && o.has("lon")) ShoppingPlace(o.optString("name"), o.optString("address"), o.optDouble("lat"), o.optDouble("lon")) else null

/** The Google Maps link that starts directions to [p], for a browser if no maps app takes it. */
fun mapsWebUrl(p: ShoppingPlace): String = "https://www.google.com/maps/dir/?api=1&destination=${p.lat},${p.lon}"

/** The link the Google Maps app opens straight into turn-by-turn navigation. */
fun navigationUri(p: ShoppingPlace): String = "google.navigation:q=${p.lat},${p.lon}"

/** A product the house chose an aisle for: it goes there on every list. [key] names it for Forget. */
data class RememberedAisle(val key: String, val text: String, val cat: String)

/** Something Clive suggests adding: an item usually bought that is due again, its aisle and why. */
data class ShoppingSuggestion(val text: String, val cat: String, val reason: String)

/** Clive's offer to make a trip of the usual weekly shop: the day, time and shop he has learned. */
data class ShoppingOffer(val name: String, val date: String, val time: String, val place: String, val day: String)

/** Someone in a shop right now, and how many items are left on the main list. */
data class ShoppingNow(val person: String, val place: String, val left: Int)

/** A remembered substitute: [text] was bought when [original] was not available. */
data class ShoppingSwap(val original: String, val text: String, val qty: Int = 1)

/** Everything `church_drive/shopping` returns. [mine] is the signed-in person's first name, [missed] what wasn't available last time. */
data class ShoppingState(
    val lists: List<ShoppingList>,
    val mine: String,
    val missed: List<String>,
    val people: List<String>,
    /** How many of each [missed] item were missing (only those above one). */
    val missedQty: Map<String, Int> = emptyMap(),
    /** The aisles in shop order, what Clive suggests and who is shopping now. */
    val categories: List<String> = emptyList(),
    /** The aisles the house chose (without the catch-all "Unsorted"), and the products it chose an aisle for. */
    val aisles: List<String> = emptyList(),
    val remembered: List<RememberedAisle> = emptyList(),
    val suggestions: List<ShoppingSuggestion> = emptyList(),
    val now: ShoppingNow? = null,
    val offer: ShoppingOffer? = null,
    /** What the last finished shop bought, kept until the next shop is finished; null when there is none. */
    val lastShop: LastShop? = null,
    /** What was bought instead last time, for items now in [missed]: one tap puts it on the list. */
    val swaps: List<ShoppingSwap> = emptyList(),
) {
    val main: ShoppingList? get() = lists.firstOrNull { it.main }
    /** The named trips (every shopping list but the main one), soonest first. */
    val trips: List<ShoppingList> get() = lists.filter { it.kind == "shopping" && !it.main && !it.done }.sortedWith(compareBy<ShoppingList>({ it.date.isEmpty() }, { it.date }))
}

private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }.filter { it.isNotEmpty() }
private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

fun parseShoppingList(o: JSONObject): ShoppingList = ShoppingList(
    id = o.optString("id"),
    name = o.optString("name"),
    people = o.optJSONArray("people").strings(),
    date = o.optString("date"),
    time = o.optString("time"),
    places = o.optJSONArray("places").objects().mapNotNull { parsePlace(it) },
    done = o.optBoolean("done"),
    items = o.optJSONArray("items").objects().map {
        ShoppingItem(it.optString("id"), it.optString("text"), it.optString("status", "open"), it.optInt("qty", 1).coerceAtLeast(1), it.optString("note"), it.optString("cat"), it.optInt("pack", 1).coerceAtLeast(1), it.optInt("got", 0).coerceAtLeast(0), it.optInt("orig", 0).coerceAtLeast(0), it.optString("twin_of"), it.optString("psize"), it.optString("label"), it.optString("photo"), it.optString("instead"), it.optJSONObject("place")?.let { p -> parsePlace(p) }, it.optString("at"))
    },
    kind = when (o.optString("kind")) { "steps" -> "steps"; "project" -> "project"; else -> "shopping" },
    main = o.optBoolean("main"),
    ordered = o.optBoolean("ordered", true),
    perStep = o.optBoolean("per_step"),
    overdue = o.optJSONArray("overdue").strings(),
)

/** The reply of `church_drive/shopping`, or null if it isn't one. */
fun parseShopping(result: Any?): ShoppingState? {
    val o = result as? JSONObject ?: return null
    val lists = o.optJSONArray("lists") ?: return null
    return ShoppingState(
        lists = lists.objects().map { parseShoppingList(it) }.filter { it.id.isNotEmpty() },
        mine = o.optString("mine"),
        missed = o.optJSONArray("missed").objects().map { it.optString("text") }.filter { it.isNotEmpty() },
        missedQty = o.optJSONArray("missed").objects().filter { it.optInt("qty", 1) > 1 }.associate { it.optString("text") to it.optInt("qty", 1) },
        people = o.optJSONArray("people").strings(),
        swaps = o.optJSONArray("swaps").objects().map { ShoppingSwap(it.optString("original"), it.optString("text"), it.optInt("qty", 1).coerceAtLeast(1)) }.filter { it.original.isNotEmpty() && it.text.isNotEmpty() },
        categories = o.optJSONArray("categories").strings(),
        aisles = o.optJSONArray("aisles").strings(),
        remembered = o.optJSONArray("remembered").objects().map { RememberedAisle(it.optString("key"), it.optString("text"), it.optString("cat")) }.filter { it.key.isNotEmpty() },
        suggestions = o.optJSONArray("suggestions").objects().map { ShoppingSuggestion(it.optString("text"), it.optString("cat"), it.optString("reason")) }.filter { it.text.isNotEmpty() },
        offer = o.optJSONObject("offer")?.takeIf { it.optString("date").isNotEmpty() }?.let { ShoppingOffer(it.optString("name"), it.optString("date"), it.optString("time"), it.optString("place"), it.optString("day")) },
        lastShop = o.optJSONObject("last_shop")?.let { l ->
            LastShop(l.optString("at"), l.optJSONArray("items").objects().map { LastShopItem(it.optString("text"), it.optString("cat"), it.optInt("qty", 1).coerceAtLeast(1)) }.filter { it.text.isNotEmpty() })
        }?.takeIf { it.items.isNotEmpty() },
        now = o.optJSONObject("now")?.takeIf { it.optString("person").isNotEmpty() }?.let { ShoppingNow(it.optString("person"), it.optString("place"), it.optInt("left")) },
    )
}

/** The lists still to do, soonest date first and undated last, optionally only those [first] is on. */
fun openLists(state: ShoppingState, first: String? = null): List<ShoppingList> =
    state.lists.filter { it.kind == "shopping" && !it.done && !it.main && (first.isNullOrBlank() || first in it.people) }
        .sortedWith(compareBy<ShoppingList>({ it.date.isEmpty() }, { it.date }))

private val MARKER = Regex("church-drive-shopping:([0-9a-f]{6,32})")

/** The shopping list a to-do task stands for, from the marker in its description, or "". */
fun shoppingIdOf(description: String?): String = MARKER.find(description.orEmpty())?.groupValues?.get(1).orEmpty()

private val STEPS_MARKER = Regex("church-drive-shopping:[0-9a-f]{6,32} steps")

/** Whether a to-do task's description marks a steps list (the marker is followed by " steps"). */
fun isStepsTask(description: String?): Boolean = STEPS_MARKER.containsMatchIn(description.orEmpty())

/** What to show under a shopping or steps task instead of its raw description: how many are left. */
fun shoppingNote(description: String?): String {
    val n = description.orEmpty().lines().count { it.trimStart().startsWith("•") }
    return if (isStepsTask(description)) {
        if (n == 0) "Steps" else "$n to do"
    } else {
        if (n == 0) "Shopping list" else "$n to get"
    }
}

/** The list id at the end of a reminder's link (`/dashboard-mobile/shopping?list=<id>`), or null. */
fun shoppingIdFromLink(url: String?): String? =
    Regex("""[?&]list=([0-9a-f]{6,32})""").find(url.orEmpty())?.groupValues?.get(1)

/** What a person typed into the add box: one item per line, comma or semicolon. */
fun splitItems(text: String): List<String> = text.split('\n', ',', ';').map { it.trim() }.filter { it.isNotEmpty() }

/** One of the lists a batch of shared items could join. */
data class ShoppingOption(val id: String, val name: String, val date: String, val open: Int)

/** For a batch with shopping in it: the lists it could join, the one it would by default ("new" for none) and what wasn't available. */
data class ShoppingChoice(val lists: List<ShoppingOption>, val default: String, val missed: List<String>)

fun parseShoppingChoice(o: JSONObject?): ShoppingChoice? {
    o ?: return null
    return ShoppingChoice(
        lists = o.optJSONArray("lists").objects().map { ShoppingOption(it.optString("id"), it.optString("name"), it.optString("date"), it.optInt("open")) },
        default = o.optString("default", "new").ifEmpty { "new" },
        missed = o.optJSONArray("missed").strings(),
    )
}

/** The words for a list in the "add these to…" choice: "Weekly shop · tomorrow (5)". */
fun optionLabel(o: ShoppingOption): String =
    listOf(o.name, whenText(o.date.ifEmpty { null })).filter { it.isNotBlank() }.joinToString(" · ") + " (${o.open})"

const val NEW_LIST = "New list"

/** The `shopping` part of `church_drive/inbox/confirm`: which list the shared items join, or a new one. */
fun shoppingConfirm(target: String, newName: String): JSONObject =
    JSONObject().put("target", target).also { if (target == "new" && newName.isNotBlank()) it.put("name", newName.trim()) }
