package com.churchdrive.app.ui

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// The bin schedule: which bins go out on which days. The house keeps it (bins.py); these are the pieces the apps read and edit.

/** One kind of bin and the colour the council gives it. */
data class BinKind(val key: String, val name: String, val label: String, val colour: String, val tint: Color)

/** The four bins, in the order they are listed everywhere. */
val BIN_KINDS = listOf(
    BinKind("general", "General", "General Waste", "Black", Color(0xFF1A1D21)),
    BinKind("recycling", "Recycling", "Recycling Bin", "Burgundy", Color(0xFF8E2C48)),
    BinKind("garden", "Garden", "Garden Waste", "Green", Color(0xFF43A047)),
    BinKind("food", "Food caddy", "Food Caddy", "Brown", Color(0xFF8D6E63)),
)

fun binKind(key: String): BinKind? = BIN_KINDS.firstOrNull { it.key == key }

/** A day the bins go out and which ones ([date] is ISO, yyyy-mm-dd). */
data class BinDay(val date: String, val bins: List<String>)

/** What the house holds: the coming days, the hour of the evening reminder, and the address number the council's dates are looked up by. */
data class BinSchedule(val days: List<BinDay>, val hour: Int, val uprn: String, val today: String)

fun parseBinDays(a: JSONArray?): List<BinDay> =
    (0 until (a?.length() ?: 0)).mapNotNull { a?.optJSONObject(it) }.mapNotNull { o ->
        val bins = (0 until (o.optJSONArray("bins")?.length() ?: 0)).map { o.getJSONArray("bins").optString(it) }.filter { binKind(it) != null }
        if (o.optString("date").length < 10 || bins.isEmpty()) null else BinDay(o.optString("date").take(10), BIN_KINDS.map { it.key }.filter { it in bins })
    }.sortedBy { it.date }

/** The house's answer to `church_drive/bins`, or null when there was none. */
fun parseBinSchedule(raw: Any?): BinSchedule? {
    val o = raw as? JSONObject ?: return null
    return BinSchedule(parseBinDays(o.optJSONArray("collections")), o.optInt("hour", 19), o.optString("uprn"), o.optString("today"))
}

fun binDaysJson(days: List<BinDay>): JSONArray {
    val a = JSONArray()
    days.forEach { d -> a.put(JSONObject().put("date", d.date).put("bins", JSONArray(d.bins))) }
    return a
}

/** "Today", "Tomorrow", then the weekday and date ("Thu 17 Dec"). */
fun binDayLabel(date: String, today: LocalDate = LocalDate.now()): String {
    val day = runCatching { LocalDate.parse(date.take(10)) }.getOrNull() ?: return date
    return when (day) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK))
    }
}

/** The days from [today] on (today's included). */
fun binDaysFrom(days: List<BinDay>, today: LocalDate = LocalDate.now()): List<BinDay> = days.filter { it.date >= today.toString() }

/** A day with one bin put out or taken back; with none left it is gone. */
fun toggleBin(days: List<BinDay>, date: String, key: String): List<BinDay> = days.mapNotNull { d ->
    if (d.date != date) d else {
        val bins = if (key in d.bins) d.bins - key else d.bins + key
        if (bins.isEmpty()) null else d.copy(bins = BIN_KINDS.map { it.key }.filter { it in bins })
    }
}

/** A day moved to another date and given other bins (Thursday 24th collected on the 23rd because of Christmas). A day already on the new date gets the bins joined; with no bins the day is simply gone. */
fun changeBinDay(days: List<BinDay>, from: String, to: String, bins: List<String>): List<BinDay> {
    val rest = days.filter { it.date != from }
    return if (bins.isEmpty()) rest else addBinDay(rest, to, bins)
}

/** A day added with its bins; a day already there gets the bins joined. */
fun addBinDay(days: List<BinDay>, date: String, bins: List<String>): List<BinDay> {
    val keep = days.filter { it.date != date }
    val joined = (days.firstOrNull { it.date == date }?.bins.orEmpty() + bins).distinct()
    return (keep + BinDay(date, BIN_KINDS.map { it.key }.filter { it in joined })).sortedBy { it.date }
}

/** "General Waste (Black)", "General Waste (Black) and Food Caddy (Brown)": what goes out, by type with its colour beside it. */
fun binLabels(keys: List<String>): String {
    val c = BIN_KINDS.filter { it.key in keys }.map { "${it.label} (${it.colour})" }
    return if (c.size <= 1) c.joinToString("") else c.dropLast(1).joinToString(", ") + " and " + c.last()
}

/** The reminder hour as people say it: 19 is "7pm". */
fun hourLabel(hour: Int): String = when {
    hour == 0 -> "midnight"
    hour < 12 -> "${hour}am"
    hour == 12 -> "midday"
    else -> "${hour - 12}pm"
}
