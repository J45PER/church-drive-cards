package com.churchdrive.app.ui

import java.time.LocalDateTime

/**
 * Timers and alarms asked for in words ("set a timer for 10 minutes", "alarm for 7am on weekdays", "cancel the timer"), understood on the phone itself
 * so they work with no connection to the house. The same rules as the house's `clock_logic.py`: a change to one is a change to the other.
 */
sealed interface ClockRequest {
    data class Timer(val seconds: Int, val name: String) : ClockRequest
    data class Alarm(val hour: Int, val minute: Int, val ap: String, val days: List<Int>, val name: String) : ClockRequest
    data class Cancel(val what: String, val name: String, val all: Boolean) : ClockRequest
    /** Asking what is set: "how long is left?" ([left], about a timer) or "what alarms do I have?" ([what] is "timer", "alarm" or "both"). Answered with a card; the house's parser does not know it. */
    data class Query(val what: String, val name: String, val left: Boolean) : ClockRequest
}

object ClockText {
    const val MAX_SECONDS = 24 * 3600

    private val words = mapOf(
        "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "fifteen" to 15, "twenty" to 20, "thirty" to 30, "forty" to 40, "forty five" to 45, "fifty" to 50, "sixty" to 60, "ninety" to 90,
    )
    private val num = "\\d+(?:\\.\\d+)?|" + words.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    private const val unit = "hours?|hrs?|minutes?|mins?|seconds?|secs?"
    private val part = "(?:(?:$num)\\s*(?:$unit)\\b|half an hour|a quarter of an hour|quarter of an hour|an hour and a half)"
    private val duration = "$part(?:\\s*(?:and|,)?\\s*$part)*"
    private val notATimer = Regex("\\b(?:heating|thermostat|fan|light|lights|blind|blinds|plug|purifier|airer|lamp|charger|hot water)\\b", RegexOption.IGNORE_CASE)
    private const val polite = "(?:please\\s+|hey\\s+|clive\\s+|okay\\s+|ok\\s+|can you\\s+|could you\\s+|would you\\s+)*"
    private val dayNames = mapOf("mon" to 0, "tue" to 1, "wed" to 2, "thu" to 3, "fri" to 4, "sat" to 5, "sun" to 6)

    fun parseDuration(text: String): Int? {
        var t = text.lowercase().replace(",", " ").split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
        var total = 0.0
        if ("an hour and a half" in t) { total += 5400; t = t.replace("an hour and a half", " ") }
        for ((phrase, secs) in listOf("a quarter of an hour" to 900, "quarter of an hour" to 900, "half an hour" to 1800)) {
            if (phrase in t) { total += secs; t = t.replace(phrase, " ") }
        }
        for (m in Regex("($num)\\s*($unit)\\b").findAll(t)) {
            val n = m.groupValues[1].toDoubleOrNull() ?: (words[m.groupValues[1]] ?: 0).toDouble()
            val u = m.groupValues[2]
            total += n * (if (u.startsWith("h")) 3600 else if (u.startsWith("m")) 60 else 1)
        }
        return if (total > 0) total.toInt() else null
    }

    fun sayDuration(seconds: Int): String {
        val h = seconds / 3600
        val m = seconds % 3600 / 60
        val s = seconds % 60
        val parts = mutableListOf<String>()
        if (h > 0) parts += "$h hour${if (h != 1) "s" else ""}"
        if (m > 0) parts += "$m minute${if (m != 1) "s" else ""}"
        if (s > 0 && h == 0) parts += "$s second${if (s != 1) "s" else ""}"
        return parts.joinToString(" ").ifEmpty { "0 seconds" }
    }

    private fun cleanName(raw: String): String =
        raw.replace(Regex("\\b(?:a|an|the|my|me|please|new)\\b", RegexOption.IGNORE_CASE), " ").trim().split(Regex("\\s+")).joinToString(" ").trim(' ', ',', '.').take(40)

    private fun daysOf(text: String): List<Int> {
        val t = text.lowercase()
        if (Regex("\\bweekdays?\\b|\\bmonday to friday\\b").containsMatchIn(t)) return listOf(0, 1, 2, 3, 4)
        if (Regex("\\bweekends?\\b").containsMatchIn(t)) return listOf(5, 6)
        if (Regex("\\bevery ?day\\b|\\bdaily\\b|\\beach day\\b|\\bevery morning\\b").containsMatchIn(t)) return (0..6).toList()
        return Regex("\\b(mon|tues?|wed(?:nes)?|thu(?:rs)?|fri|sat(?:ur)?|sun)(?:day)?s?\\b").findAll(t).mapNotNull { dayNames[it.groupValues[1].take(3)] }.toSortedSet().toList()
    }

    /** The hour, minute and am/pm said in [text] ("7am", "7:30", "6.45 pm", "half past 7"), or null. */
    private fun timeIn(text: String): Triple<Int, Int, String>? {
        val t = text.lowercase()
        Regex("\\bhalf past (\\d{1,2})\\b").find(t)?.let { return Triple(it.groupValues[1].toInt() % 24, 30, "") }
        Regex("\\bquarter (past|to) (\\d{1,2})\\b").find(t)?.let {
            val h = it.groupValues[2].toInt()
            return if (it.groupValues[1] == "past") Triple(h % 24, 15, "") else Triple((h - 1 + 24) % 24, 45, "")
        }
        val m = Regex("\\b(\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?(?:\\s*o'?clock)?").find(t) ?: return null
        val hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        if (hour > 24 || minute > 59) return null
        return Triple(hour, minute, m.groupValues[3].replace(".", ""))
    }

    /** The soonest moment that fits: with am or pm said that one; without, either (so "alarm for 7" at 8pm is the next 7, at 7 in the morning). */
    fun nextTime(hour: Int, minute: Int, ap: String, now: LocalDateTime, days: List<Int>): LocalDateTime? {
        val hours = when {
            ap == "am" -> listOf(hour % 12)
            ap == "pm" -> listOf(hour % 12 + 12)
            hour == 0 || hour > 12 -> listOf(hour % 24)
            else -> listOf(hour % 12, hour % 12 + 12)
        }
        var best: LocalDateTime? = null
        for (h in hours) {
            for (add in 0L..7L) {
                val day = now.toLocalDate().plusDays(add)
                val at = day.atTime(h, minute)
                if (!at.isAfter(now) || (days.isNotEmpty() && (day.dayOfWeek.value - 1) !in days)) continue
                if (best == null || at.isBefore(best)) best = at
                break
            }
        }
        return best
    }

    fun parse(text: String): ClockRequest? {
        // A recogniser can run two sentences together ("Minute timer. Set a one minute timer."): the whole is tried, then each sentence from the last.
        parseOne(text)?.let { return it }
        val parts = text.trim().split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
        if (parts.size < 2) return null
        return parts.asReversed().firstNotNullOfOrNull { parseOne(it) }
    }

    private fun parseOne(text: String): ClockRequest? {
        val low = text.replace('\u2019', '\'').trim().split(Regex("\\s+")).joinToString(" ").lowercase().trimEnd(' ', '.', '!', '?').replace(Regex("(?<=\\w)-(?=\\w)"), " ")
        if (low.isEmpty() || low.length > 140) return null
        Regex("^$polite(?:cancel|stop|delete|remove|clear|turn off|switch off)\\s+(?:all\\s+(?:of\\s+)?)?(?:my\\s+|the\\s+|that\\s+)?(?:(.+?)\\s+)?(timer|alarm)s?(?:\\s+please)?$").find(low)?.let {
            val name = cleanName(it.groupValues[1])
            return ClockRequest.Cancel(it.groupValues[2], if (name == "all") "" else name, Regex("\\ball\\b").containsMatchIn(low))
        }
        // Asking, not setting.
        Regex("^$polite(?:how long|how much time)(?:'s|\\s+is|\\s+have i got|\\s+do i have)?\\s+(?:left|remaining)(?:\\s+(?:on|for|of)\\s+(?:my\\s+|the\\s+)?(?:(.+?)\\s+)?timer)?(?:\\s+please)?$").find(low)?.let {
            val name = cleanName(it.groupValues[1])
            return ClockRequest.Query("timer", name, true)
        }
        val things = "(timers and alarms|alarms and timers|timers|alarms|timer|alarm)"
        val asked = Regex("^$polite(?:what|which)\\s+$things\\s+(?:do i have|have i got|are (?:set|running|on|there)|did i set|i have)(?:\\s+(?:set|running))?(?:\\s+please)?$").find(low)
            ?: Regex("^$polite(?:do i have|have i got)\\s+any\\s+$things(?:\\s+(?:set|running))?(?:\\s+please)?$").find(low)
            ?: Regex("^$polite(?:list|show|check|read out|tell me)\\s+(?:me\\s+)?(?:all\\s+)?(?:of\\s+)?(?:my\\s+|the\\s+)?$things(?:\\s+please)?$").find(low)
        asked?.let { m ->
            val w = m.groupValues[1]
            return ClockRequest.Query(if (" and " in w) "both" else if (w.startsWith("timer")) "timer" else "alarm", "", false)
        }
        if (notATimer.containsMatchIn(low) && "timer" in low) return null
        Regex("^$polite(?:set|start|make|create|put on|put)\\s+(?:me\\s+)?(?:a\\s+|an\\s+)?(?:(.*?)\\s*)?timer(?:\\s+(?:for|of))?\\s+($duration)(?:\\s+(?:called|named|for)\\s+(.+))?(?:\\s+please)?$").find(low)?.let {
            val secs = parseDuration(it.groupValues[2])
            if (secs != null) return ClockRequest.Timer(minOf(secs, MAX_SECONDS), cleanName(it.groupValues[1].ifEmpty { it.groupValues[3] }))
        }
        Regex("^$polite(?:a\\s+)?timer\\s+(?:(?:for|of)\\s+)?($duration)(?:\\s+please)?$").find(low)?.let {
            val secs = parseDuration(it.groupValues[1])
            if (secs != null) return ClockRequest.Timer(minOf(secs, MAX_SECONDS), "")
        }
        Regex("^$polite(?:(?:set|start|make|create)\\s+(?:me\\s+)?)?(?:a\\s+|an\\s+)?($duration)\\s+(?:(.*?)\\s*)?timer(?:\\s+please)?$").find(low)?.let {
            val secs = parseDuration(it.groupValues[1])
            if (secs != null) return ClockRequest.Timer(minOf(secs, MAX_SECONDS), cleanName(it.groupValues[2]))
        }
        val alarm = Regex("^$polite(?:set|start|make|create)\\s+(?:me\\s+)?(?:an?\\s+)?(?:(.*?)\\s*)?alarm\\s+(?:for|at)\\s+(.+)$").find(low)
        val wake = Regex("^${polite}wake me(?: up)?\\s+(?:at|for)\\s+(.+)$").find(low)
        if (alarm != null || wake != null) {
            val rest = alarm?.groupValues?.get(2) ?: wake!!.groupValues[1]
            val (h, m, ap) = timeIn(rest) ?: return null
            return ClockRequest.Alarm(h, m, ap, daysOf(rest), cleanName(alarm?.groupValues?.get(1).orEmpty()))
        }
        return null
    }

    /**
     * The timer or alarm request when Home Assistant's own handler answered what was [said] and could not do it. With the house's speech-to-text
     * (after "Hey Clive") the sentence goes straight to the house, whose built-in timers refuse a phone ("timers are not supported on this device")
     * before Clive sees it. Null for any other event, and when the house did it (then it has already made the item, and this phone copies it).
     */
    fun refusedByHouse(event: org.json.JSONObject, said: String): ClockRequest? {
        if (event.optString("type") != "intent-end") return null
        val data = event.optJSONObject("data") ?: return null
        if (!data.optBoolean("processed_locally")) return null
        if (data.optJSONObject("intent_output")?.optJSONObject("response")?.optString("response_type") != "error") return null
        return parse(said)
    }

    /** What the list calls it: "Timer", "Pasta timer", "Alarm", "Weekday alarm". */
    fun title(kind: String, name: String): String {
        val word = if (kind == "timer") "timer" else "alarm"
        if (name.isBlank()) return word.replaceFirstChar { it.uppercase() }
        val cap = name.replaceFirstChar { it.uppercase() }
        return if (word in name.lowercase()) cap else "$cap $word"
    }
}
