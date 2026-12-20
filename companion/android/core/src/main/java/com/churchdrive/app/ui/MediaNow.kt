package com.churchdrive.app.ui

import com.churchdrive.app.ha.EntityState

// What a TV or speaker is playing, in words and numbers, for the Media panel (pure, so it is tested). A Google TV only says which app is open
// (`com.google.android.youtube.tv`); a Cast device or a speaker also gives a title, artwork and a position.

private val APP_NAMES = listOf(
    "youtube" to "YouTube", "netflix" to "Netflix", "disney" to "Disney+", "primevideo" to "Prime Video", "amazon" to "Prime Video",
    "iplayer" to "BBC iPlayer", "spotify" to "Spotify", "plex" to "Plex", "itvx" to "ITVX", "itv" to "ITVX", "channel4" to "Channel 4",
    "my5" to "My5", "twitch" to "Twitch", "apple" to "Apple TV", "launcher" to "Home", "settings" to "Settings", "chromecast" to "Cast",
)

/** An app's name for people: a known package (`com.google.android.youtube.tv`) by its brand, an unknown one by its last word, a plain name as it is. */
fun appLabel(raw: String?): String {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return ""
    if ('.' !in text) return text
    val lower = text.lowercase()
    APP_NAMES.firstOrNull { (key, _) -> key in lower }?.let { return it.second }
    return lower.substringAfterLast('.').ifBlank { lower }.replace('_', ' ').replace('-', ' ').replaceFirstChar { it.uppercase() }
}

/** The headline: the title when the player gives one, else the app that is open, else the state. */
fun nowTitle(player: EntityState): String =
    player.str("media_title")?.takeIf { it.isNotBlank() }
        ?: appLabel(player.str("app_name") ?: player.str("app_id")).takeIf { it.isNotBlank() }
        ?: presetLabel(player.state)

/** The line under it: who or what it is from, and the app (left out when the headline already is the app). */
fun nowSubtitle(player: EntityState): String {
    val app = appLabel(player.str("app_name") ?: player.str("app_id"))
    val from = listOf("media_artist", "media_series_title", "media_channel", "media_album_name").firstNotNullOfOrNull { k -> player.str(k)?.takeIf { it.isNotBlank() } }
    val hasTitle = !player.str("media_title").isNullOrBlank()
    return listOfNotNull(from, app.takeIf { it.isNotBlank() && (hasTitle || from != null) }).joinToString(" · ")
        .ifBlank { if (hasTitle) "" else if (app.isNotBlank()) "Open on ${player.friendlyName}" else "" }
}

/** Seconds into what is playing, moving on while it plays (the position was true at `media_position_updated_at`), or null when no position is given. */
fun mediaPositionSeconds(player: EntityState, nowMs: Long): Double? {
    val pos = player.num("media_position") ?: return null
    val duration = player.num("media_duration")
    val at = parseMillis(player.str("media_position_updated_at"))
    val moved = if (player.state == "playing" && at != null) (nowMs - at) / 1000.0 else 0.0
    val now = (pos + moved).coerceAtLeast(0.0)
    return if (duration != null && duration > 0) now.coerceAtMost(duration) else now
}

/** `7:05` or `1:02:09`. */
fun clockText(seconds: Double): String {
    val s = seconds.toLong().coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val r = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, r) else "%d:%02d".format(m, r)
}

/** The entities an administrator marked as personal devices / computers (the house's `sensor.church_drive_people` says which). */
fun computerIds(entities: Map<String, EntityState>): Set<String> {
    val list = entities["sensor.church_drive_people"]?.attributes?.optJSONArray("computers") ?: return emptySet()
    return (0 until list.length()).map { list.optString(it) }.filter { it.isNotBlank() }.toSet()
}
