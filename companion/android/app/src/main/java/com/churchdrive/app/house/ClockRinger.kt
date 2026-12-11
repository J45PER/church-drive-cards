package com.churchdrive.app.house

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import com.churchdrive.app.R
import com.churchdrive.app.ui.ClockRequest
import com.churchdrive.app.ui.ClockText
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * This phone's own timers and alarms, rung by the phone itself so they still go off if Home Assistant is down. The house keeps the shared list
 * (what Clive was asked for, and where each one is set); the phone copies its own into Android's alarm clock ([AlarmManager.setAlarmClock], exact, and
 * it needs no extra permission) and keeps what it needs to ring and to repeat in its own storage, so a restart of the phone or the app loses nothing.
 * The house is told which ones are armed here, and rings only those that are not (a phone that was off the network when one was set).
 */
object ClockRinger {
    private const val PREFS = "clock_ring"
    private const val CHANNEL = "clock"
    const val EXTRA_ID = "clock_id"

    /**
     * One timer or alarm on this phone: [id], the [title] to show, [at] when it rings next (epoch ms), [ends] a timer's end as local time text (for
     * the house), [duration] seconds, and for an alarm its [time] ("07:00") and [days] (0 = Monday, none = once). [synced] is true once the house has it.
     */
    data class Armed(
        val id: String, val title: String, val kind: String, val name: String, val at: Long, val ends: String, val duration: Int,
        val time: String, val days: List<Int>, val synced: Boolean,
    )

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Goes up whenever what this phone has set changes, so a screen showing it redraws. */
    var version by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    /** What this phone has set right now (read from its own storage: no house needed). */
    fun local(context: Context): List<Armed> = load(context).values.sortedBy { it.at }

    private fun load(context: Context): MutableMap<String, Armed> {
        val out = linkedMapOf<String, Armed>()
        val raw = prefs(context).getString("items", null) ?: return out
        runCatching {
            val list = JSONArray(raw)
            for (i in 0 until list.length()) {
                val o = list.getJSONObject(i)
                val days = o.optJSONArray("days")?.let { a -> (0 until a.length()).map { a.getInt(it) } }.orEmpty()
                out[o.getString("id")] = Armed(
                    o.getString("id"), o.optString("title"), o.optString("kind"), o.optString("name"), o.optLong("at"), o.optString("ends"),
                    o.optInt("duration"), o.optString("time"), days, o.optBoolean("synced"),
                )
            }
        }
        return out
    }

    private fun save(context: Context, items: Map<String, Armed>) {
        val list = JSONArray()
        items.values.forEach { a ->
            list.put(
                JSONObject().put("id", a.id).put("title", a.title).put("kind", a.kind).put("name", a.name).put("at", a.at).put("ends", a.ends)
                    .put("duration", a.duration).put("time", a.time).put("days", JSONArray(a.days)).put("synced", a.synced),
            )
        }
        prefs(context).edit().putString("items", list.toString()).apply()
        version++
    }

    /** What this phone has set and has not yet told the house about cancelling (kept until the house has heard). */
    private fun cancelQueue(context: Context): MutableSet<String> = prefs(context).getStringSet("cancel", emptySet())!!.toMutableSet()
    private fun saveCancelQueue(context: Context, ids: Set<String>) = prefs(context).edit().putStringSet("cancel", ids).apply()

    private fun pending(context: Context, id: String): PendingIntent =
        PendingIntent.getBroadcast(context, id.hashCode(), Intent(context, ClockRingReceiver::class.java).putExtra(EXTRA_ID, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun schedule(context: Context, a: Armed) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val show = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        } ?: pending(context, a.id)
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(a.at, show), pending(context, a.id))
    }

    private fun unschedule(context: Context, id: String) {
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending(context, id))
    }

    /** The next time a repeating alarm rings after [after]: [time] on one of [days], in this phone's zone (every day when [days] is empty). */
    fun nextRing(time: String, days: List<Int>, after: LocalDateTime): LocalDateTime? {
        val hour = time.take(2).toIntOrNull() ?: return null
        val minute = time.drop(3).take(2).toIntOrNull() ?: return null
        for (add in 0L..7L) {
            val day = after.toLocalDate().plusDays(add)
            val at = day.atTime(hour, minute)
            if (at.isAfter(after) && (days.isEmpty() || (day.dayOfWeek.value - 1) in days)) return at
        }
        return null
    }

    private fun millis(at: LocalDateTime, zone: ZoneId) = at.atZone(zone).toInstant().toEpochMilli()

    private fun newId() = java.util.UUID.randomUUID().toString().replace("-", "").take(10)

    /**
     * Does what was asked in words, here and now, with no house: sets the timer or alarm in Android's alarm clock, or cancels what this phone has.
     * Returns what to say back. The house hears about it the next time the phone can reach it ([sync]).
     */
    fun handle(context: Context, request: ClockRequest, now: LocalDateTime = LocalDateTime.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val known = load(context)
        val speech: String
        when (request) {
            is ClockRequest.Timer -> {
                val end = now.plusSeconds(request.seconds.toLong())
                val a = Armed(newId(), ClockText.title("timer", request.name), "timer", request.name, millis(end, zone), end.withNano(0).toString().take(19), request.seconds, "", emptyList(), false)
                known[a.id] = a
                schedule(context, a)
                speech = "${if (request.name.isNotBlank()) a.title else "Timer"} set for ${ClockText.sayDuration(request.seconds)}."
            }
            is ClockRequest.Alarm -> {
                val at = ClockText.nextTime(request.hour, request.minute, request.ap, now, request.days) ?: return "Sorry, I couldn't work out that time."
                val time = "%02d:%02d".format(at.hour, at.minute)
                val a = Armed(newId(), ClockText.title("alarm", request.name), "alarm", request.name, millis(at, zone), "", 0, time, request.days, false)
                known[a.id] = a
                schedule(context, a)
                val day = when (at.toLocalDate()) { now.toLocalDate() -> " today"; now.toLocalDate().plusDays(1) -> " tomorrow"; else -> " " + at.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.UK) }
                val rep = when (request.days) { (0..6).toList() -> ", every day"; listOf(0, 1, 2, 3, 4) -> ", on weekdays"; listOf(5, 6) -> ", at weekends"; else -> "" }
                speech = "Alarm set for $time$day$rep."
            }
            is ClockRequest.Cancel -> {
                var mine = known.values.filter { it.kind == request.what }
                if (request.name.isNotBlank()) mine = mine.filter { request.name.lowercase() in it.name.lowercase() }
                if (mine.isEmpty()) return "There is no ${request.what} to cancel here."
                val chosen = if (request.all) mine else mine.take(1)
                val queue = cancelQueue(context)
                chosen.forEach { unschedule(context, it.id); known.remove(it.id); if (it.synced) queue += it.id }
                saveCancelQueue(context, queue)
                speech = if (chosen.size > 1) "Cancelled ${chosen.size} ${request.what}s." else "Cancelled the ${chosen[0].title.lowercase()}."
            }
        }
        save(context, known)
        return speech
    }

    /** Cancels one of this phone's own by id (from the full list); the house is told when it can be. */
    fun cancelId(context: Context, id: String) {
        val known = load(context)
        val a = known.remove(id) ?: return
        unschedule(context, id)
        if (a.synced) saveCancelQueue(context, cancelQueue(context) + id)
        save(context, known)
    }

    /** A minute more on one of this phone's own timers. */
    fun addMinute(context: Context, id: String, zone: ZoneId = ZoneId.systemDefault()) {
        val known = load(context)
        val a = known[id]?.takeIf { it.kind == "timer" } ?: return
        val end = java.time.Instant.ofEpochMilli(a.at).atZone(zone).toLocalDateTime().plusMinutes(1)
        val moved = a.copy(at = millis(end, zone), ends = end.withNano(0).toString().take(19), duration = a.duration + 60, synced = false)
        known[id] = moved
        schedule(context, moved)
        save(context, known)
    }

    /** A new time for one of this phone's own alarms (24-hour [hour] and [minute]): the next one, on its days if it repeats. */
    fun retime(context: Context, id: String, hour: Int, minute: Int, now: LocalDateTime = LocalDateTime.now(), zone: ZoneId = ZoneId.systemDefault()) {
        val known = load(context)
        val a = known[id]?.takeIf { it.kind == "alarm" } ?: return
        val time = "%02d:%02d".format(hour, minute)
        val next = (if (a.days.isEmpty()) now.withHour(hour).withMinute(minute).withSecond(0).withNano(0).let { if (it.isAfter(now)) it else it.plusDays(1) } else nextRing(time, a.days, now)) ?: return
        val moved = a.copy(at = millis(next, zone), time = time, synced = false)
        known[id] = moved
        schedule(context, moved)
        save(context, known)
    }

    /** How this phone talks to the house: send a request (type, body) and be told the answer (null when there is none). */
    fun interface House { fun ask(type: String, body: JSONObject, done: (Any?) -> Unit) }

    /**
     * Brings this phone and the house into line, when the house can be reached: tells it what was cancelled and made here, then copies the house's
     * own items for this phone, drops those that have gone from the house, and says which are armed here. [zone] is the house's zone.
     */
    fun sync(context: Context, house: House, zone: ZoneId) {
        val queue = cancelQueue(context)
        queue.toList().forEach { id -> house.ask("church_drive/clock/cancel", JSONObject().put("id", id)) { _ -> saveCancelQueue(context, cancelQueue(context) - id) } }
        load(context).values.filter { !it.synced }.forEach { a ->
            val body = JSONObject().put("id", a.id).put("kind", a.kind).put("name", a.name).put("ends", a.ends).put("duration", a.duration).put("time", a.time).put("days", JSONArray(a.days))
            house.ask("church_drive/clock/add", body) { r ->
                if (r != null) {
                    val known = load(context)
                    known[a.id]?.let { known[a.id] = it.copy(synced = true); save(context, known) }
                    house.ask("church_drive/clock/armed", JSONObject().put("id", a.id).put("armed", true)) { }
                }
            }
        }
        house.ask("church_drive/clock", JSONObject()) { result -> mirror(context, result, zone, house) }
    }

    private fun mirror(context: Context, result: Any?, zone: ZoneId, house: House) {
        val list = (result as? JSONObject)?.optJSONArray("items") ?: return
        val known = load(context)
        val seen = mutableSetOf<String>()
        for (i in 0 until list.length()) {
            val o = list.optJSONObject(i) ?: continue
            if (!o.optBoolean("mine") || o.optString("device") != "phone") continue
            val id = o.optString("id")
            val next = (if (o.optString("kind") == "timer") o.optString("ends") else o.optString("at")).takeIf { it.isNotBlank() }
                ?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: continue
            val days = o.optJSONArray("days")?.let { a -> (0 until a.length()).map { a.getInt(it) } }.orEmpty()
            val item = Armed(
                id, o.optString("title"), o.optString("kind"), known[id]?.name.orEmpty(), millis(next, zone), o.optString("ends"), o.optInt("duration"),
                o.optString("time"), days, true,
            )
            seen += id
            if (known[id]?.synced == false) continue // changed here and not yet told: the house's older copy must not undo it
            if (known[id]?.copy(name = "") != item.copy(name = "")) {
                known[id] = item
                if (item.at > System.currentTimeMillis()) schedule(context, item)
            }
            house.ask("church_drive/clock/armed", JSONObject().put("id", id).put("armed", true)) { }
        }
        // What the house no longer lists (cancelled elsewhere, or rung and gone) is dropped here too. What was made here and not yet told is kept.
        known.values.filter { it.synced && it.id !in seen }.forEach { unschedule(context, it.id); known.remove(it.id) }
        save(context, known)
    }

    /** Sets every saved alarm again (after the phone has restarted or the app has been updated). One that went off while the phone was off rings now. */
    fun restore(context: Context) {
        val known = load(context)
        val now = System.currentTimeMillis()
        known.values.toList().forEach { a ->
            when {
                a.at > now -> schedule(context, a)
                now - a.at < 10 * 60_000L -> { ring(context, a); finish(context, known, a) }
                else -> finish(context, known, a)
            }
        }
        save(context, known)
    }

    /** After an item has rung (or been missed): a repeating alarm moves to its next time; anything else is gone. */
    private fun finish(context: Context, known: MutableMap<String, Armed>, a: Armed) {
        val next = if (a.kind == "alarm" && a.days.isNotEmpty()) nextRing(a.time, a.days, LocalDateTime.now()) else null
        if (next == null) { known.remove(a.id); return }
        val moved = a.copy(at = millis(next, ZoneId.systemDefault()))
        known[a.id] = moved
        schedule(context, moved)
    }

    fun ring(context: Context, id: String) {
        val known = load(context)
        val a = known[id] ?: return
        ring(context, a)
        finish(context, known, a)
        save(context, known)
    }

    private fun ring(context: Context, a: Armed) {
        if (!Permissions.canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Timers and alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Timers and alarms you asked the assistant for on this phone"
                    setSound(sound, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    enableVibration(true)
                },
            )
        }
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val text = if (a.kind == "timer") "${a.title} is done" else a.time
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(a.title).setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true).setContentIntent(open)
        val tag = "clock-${a.id}"
        runCatching { NotificationManagerCompat.from(context).notify(tag, tag.hashCode(), builder.build()) }
    }
}

/** Android's alarm clock went off for one of this phone's timers or alarms. */
class ClockRingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.getStringExtra(ClockRinger.EXTRA_ID)?.let { runCatching { ClockRinger.ring(context, it) } }
    }
}
