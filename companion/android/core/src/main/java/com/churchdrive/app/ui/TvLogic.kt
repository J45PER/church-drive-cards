package com.churchdrive.app.ui

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry

// What a TV card and its remote offer, worked out from what the TV says (pure, so it is tested). Nothing here draws.
// Rule for all of it: a button shows only when the TV can do it, so a missing integration or key leaves a gap, never a dead button.

/** How a TV is driven: an LG webOS TV by its own buttons, an Android TV or Google TV (and a Hisense) by a `remote.`, an Xbox by its own `remote.`. */
sealed class TvPad {
    object Webos : TvPad()
    data class Remote(val entity: String) : TvPad()
}

/** What the TV is showing, which decides the remote's keys. */
enum class TvMode { Streamer, Tv, Xbox, Lg }

/** A key in the numbered slots beside the direction pad. */
enum class TvKey(val icon: String, val label: String) {
    Info("cd:info", "Info"), Search("cd:search", "Search"), Menu("cd:menu", "Menu"), Settings("cd:cog", "Settings"),
    Subtitles("cd:subtitles", "Subtitles"), View("cd:view", "View"),
}

enum class SkipStyle { Seconds, Rewind, None }

/** Players that are TVs: a TV by its class, or by the integration that drives it (a Google TV Streamer says nothing of its class). */
fun isTv(player: EntityState, registry: Registry): Boolean =
    player.str("device_class") == "tv" || registry.platformOf(player.entityId) in setOf("webostv", "vidaa", "androidtv_remote", "braviatv", "samsungtv", "philips_js")

/** The players that are TVs, in the order the media list gives them. */
fun tvPlayers(players: List<EntityState>, registry: Registry): List<EntityState> = players.filter { isTv(it, registry) }

/** One screen: the TV itself and the streamer on one of its inputs, which the house knows as two devices with the same name. */
class TvUnit(val tv: EntityState, val streamer: EntityState? = null, val cast: EntityState? = null)

private val STREAMER_PLATFORMS = setOf("androidtv_remote")
private fun sameName(a: EntityState, b: EntityState) = a.friendlyName.trim().equals(b.friendlyName.trim(), ignoreCase = true)

/** The TVs as screens: a Google TV or Android TV with the same name as a TV joins that TV's card, else it stands alone. */
fun tvUnits(players: List<EntityState>, registry: Registry, entities: Map<String, EntityState> = emptyMap()): List<TvUnit> {
    // The Google TV's built-in Cast player (same name) says what is playing, how far, and is the one that pauses and seeks.
    fun castOf(p: EntityState) = entities.values.firstOrNull { it.entityId.startsWith("media_player.") && registry.platformOf(it.entityId) == "cast" && sameName(it, p) }
    val tvs = tvPlayers(players, registry)
    val streamers = tvs.filter { registry.platformOf(it.entityId) in STREAMER_PLATFORMS }
    val screens = tvs.filter { registry.platformOf(it.entityId) !in STREAMER_PLATFORMS }
    return tvs.mapNotNull { p ->
        if (p in streamers) (if (screens.any { sameName(it, p) }) null else TvUnit(p, null, castOf(p)))
        else TvUnit(p, streamers.firstOrNull { sameName(it, p) }, castOf(p))
    }
}

private val OFF_STATES = setOf("off", "unavailable", "unknown")

/** What a TV calls one of its inputs (set on the TV: "Xbox", "Google TV"), else the input's own name. */
fun inputLabel(player: EntityState, source: String): String =
    player.attributes.optJSONObject("custom_labels")?.optString(source)?.takeIf { it.isNotBlank() } ?: source

/** Whether the streamer is what the TV is showing: its input is named for it, or the TV is on an HDMI input that is not the Xbox. */
fun onStreamer(unit: TvUnit): Boolean {
    val s = unit.streamer ?: return false
    if (s.state in OFF_STATES || unit.tv.state in OFF_STATES) return false
    val source = unit.tv.str("source").orEmpty()
    val label = inputLabel(unit.tv, source).lowercase()
    return when {
        "xbox" in label -> false
        "google" in label || "chromecast" in label -> true
        else -> HDMI.containsMatchIn(source)
    }
}

private val HDMI = Regex("hdmi", RegexOption.IGNORE_CASE)

/** The device the buttons talk to: the streamer when it is on screen, else the TV. */
fun faceOf(unit: TvUnit): EntityState = if (onStreamer(unit)) unit.streamer!! else unit.tv

/** What is playing, for the line, the timeline, pause and seek: the Cast player while it has something, else the device on screen. */
fun mediaOf(unit: TvUnit): EntityState =
    unit.cast?.takeIf { onStreamer(unit) && it.state in setOf("playing", "paused", "buffering") } ?: faceOf(unit)

fun unitMode(unit: TvUnit, registry: Registry): TvMode = if (onStreamer(unit)) TvMode.Streamer else tvMode(unit.tv, registry)

fun tvPadFor(player: EntityState, registry: Registry): TvPad? {
    if (registry.platformOf(player.entityId) == "webostv") return TvPad.Webos
    return registry.siblings(player.entityId).firstOrNull { it.startsWith("remote.") }?.let { TvPad.Remote(it) }
}

private val INPUT = Regex("""hdmi|live\s*tv|^tv$|antenna|aerial|tuner|\bav\b""", RegexOption.IGNORE_CASE)

/** The remote's mode: an LG is its own; a source that is a TV channel or HDMI input is Tv; Xbox by name; anything else is a streamer. */
fun tvMode(player: EntityState, registry: Registry): TvMode {
    if (registry.platformOf(player.entityId) == "webostv") return TvMode.Lg
    val source = player.str("source").orEmpty()
    return when {
        "xbox" in source.lowercase() || "xbox" in inputLabel(player, source).lowercase() -> TvMode.Xbox
        source.isNotBlank() && INPUT.containsMatchIn(source) -> TvMode.Tv
        else -> TvMode.Streamer
    }
}

/** The four free side keys: slots 2, 3, 5 and 6 (1 is Back and 4 is Home); null leaves an empty slot. */
fun sideKeys(mode: TvMode): List<TvKey?> = when (mode) {
    TvMode.Xbox -> listOf(TvKey.View, null, TvKey.Menu, null)
    TvMode.Lg -> listOf(TvKey.Info, TvKey.Subtitles, TvKey.Menu, TvKey.Settings)
    else -> listOf(TvKey.Info, TvKey.Search, TvKey.Menu, TvKey.Settings)
}

private val SECONDS_APPS = listOf("youtube", "netflix", "prime", "amazon", "disney", "spotify")
private val REWIND_APPS = listOf("itv", "now", "sky", "iplayer", "channel4", "my5", "freeview")

/** Skip keys follow the app that is playing: 10 seconds for the streaming apps, rewind and fast-forward for the TV channels' apps, none on a TV channel, HDMI or Xbox. */
fun skipStyle(mode: TvMode, app: String?): SkipStyle {
    if (mode == TvMode.Xbox || mode == TvMode.Tv) return SkipStyle.None
    if (mode == TvMode.Lg) return SkipStyle.Rewind
    val a = app.orEmpty().lowercase()
    return when {
        a.isBlank() -> SkipStyle.Seconds
        SECONDS_APPS.any { it in a } -> SkipStyle.Seconds
        REWIND_APPS.any { it in a } -> SkipStyle.Rewind
        else -> SkipStyle.Seconds
    }
}

/** The app that is open: what the TV calls the app, else the source (an LG names the app as its source). */
fun tvApp(player: EntityState): String? =
    (player.str("app_name") ?: player.str("app_id") ?: player.str("source"))?.takeIf { it.isNotBlank() }

/** Colours (red, green, yellow, blue) and the number pad belong to a TV channel: on a Google TV app they would do nothing. */
fun showNumbers(mode: TvMode, player: EntityState): Boolean = mode == TvMode.Tv || (mode == TvMode.Lg && player.str("source").orEmpty().contains("live", ignoreCase = true))

/** The keyboard works where the TV takes typed text (an Android TV or an Xbox); the microphone only on an Android TV. */
fun canType(pad: TvPad?, mode: TvMode): Boolean = pad is TvPad.Remote && mode != TvMode.Lg
fun canDictate(pad: TvPad?, mode: TvMode): Boolean = pad is TvPad.Remote && (mode == TvMode.Streamer || mode == TvMode.Tv)

/** The timeline needs a TV that says where it is: a Cast player's position and length. A TV channel or HDMI source says "Live". */
fun timelineOf(player: EntityState, mode: TvMode): Timeline = when {
    mode == TvMode.Tv -> Timeline.Live
    mode == TvMode.Xbox || mode == TvMode.Lg -> Timeline.None
    (player.num("media_duration") ?: 0.0) > 0 && player.num("media_position") != null -> Timeline.Position
    else -> Timeline.None
}

enum class Timeline { Position, Live, None }

/** What is said under the name at the top of the remote and on the card. */
fun tvLine(player: EntityState, mode: TvMode): String = when {
    player.state in setOf("off", "unavailable", "unknown") -> presetLabel(player.state)
    mode == TvMode.Tv -> player.str("source")?.let { "On ${inputLabel(player, it)}" } ?: "Watching TV"
    mode == TvMode.Xbox -> "On Xbox"
    else -> {
        val app = appLabel(tvApp(player))
        if (player.state == "playing") listOf("Playing", app.takeIf { it.isNotBlank() }).filterNotNull().joinToString(" · ")
        else if (app.isNotBlank()) app else "On"
    }
}

/** A step volume: the keys to press (`up` true or false, how many) to move from [level] to [target], a step being about [perStep] of the scale. */
fun volumeSteps(level: Double, target: Double, perStep: Double = 0.02): Pair<Boolean, Int> {
    val n = Math.round(Math.abs(target - level) / perStep).toInt()
    return (target >= level) to n
}

/** One key on an Android TV remote, or the LG button that stands for it; null when the LG has no such button. */
fun webosButton(androidKey: String): String? = when (androidKey) {
    "DPAD_UP" -> "UP"; "DPAD_DOWN" -> "DOWN"; "DPAD_LEFT" -> "LEFT"; "DPAD_RIGHT" -> "RIGHT"; "DPAD_CENTER" -> "ENTER"
    "BACK" -> "BACK"; "HOME" -> "HOME"; "INFO" -> "INFO"; "MENU" -> "MENU"; "CAPTIONS" -> "CC"
    "PROG_RED" -> "RED"; "PROG_GREEN" -> "GREEN"; "PROG_YELLOW" -> "YELLOW"; "PROG_BLUE" -> "BLUE"
    "CHANNEL_UP" -> "CHANNELUP"; "CHANNEL_DOWN" -> "CHANNELDOWN"
    else -> if (androidKey.length == 1 && androidKey[0].isDigit()) androidKey else null
}

fun androidKey(key: TvKey): String = when (key) {
    TvKey.Info -> "INFO"; TvKey.Search -> "SEARCH"; TvKey.Menu -> "MENU"; TvKey.Settings -> "SETTINGS"; TvKey.Subtitles -> "CAPTIONS"; TvKey.View -> "MENU"
}

/** The text to type to turn [old] into [new] as it is typed: what was added, or how many to delete. */
fun typedChange(old: String, new: String): Pair<Int, String> =
    if (new.startsWith(old)) 0 to new.removePrefix(old)
    else {
        val common = old.commonPrefixWith(new).length
        (old.length - common) to new.substring(common)
    }

/** The apps on a quick-launch row: the first four the person has set, else these. Each is its name, its icon and the Android package that opens it. */
data class TvApp(val name: String, val icon: String, val pkg: String)

val DEFAULT_TV_APPS = listOf(
    TvApp("YouTube", "si:youtube", "com.google.android.youtube.tv"),
    TvApp("Netflix", "si:netflix", "com.netflix.ninja"),
    TvApp("Prime Video", "si:primevideo", "com.amazon.amazonvideo.livingroom"),
    TvApp("Disney+", "ol:disneyplus", "com.disney.disneyplus"),
)

/** The quick-launch apps this TV has: an LG only those in its source list, an Android TV all of them. */
fun tvApps(player: EntityState, mode: TvMode): List<TvApp> {
    if (mode != TvMode.Lg) return DEFAULT_TV_APPS
    val list = player.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
    return DEFAULT_TV_APPS.filter { app -> list.any { it.equals(app.name, ignoreCase = true) || it.replace(" ", "").equals(app.name.replace(" ", ""), ignoreCase = true) } }
}

/** One source tile: what it says, the source it selects, and the names that make it the current one. */
class TvSourceTile(val label: String, val source: String, val current: Set<String>)

/** The input tiles: AV is left out, and TV opens the VIDAA home page (the TV's "VIDAA tv" entry) where it has one. */
fun tvSourceTiles(player: EntityState, inputs: List<String>): List<TvSourceTile> {
    val all = player.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
    return inputs.filterNot { it.trim().equals("AV", ignoreCase = true) }.map { s ->
        val home = if (s.trim().equals("TV", ignoreCase = true)) all.firstOrNull { it.trim().equals("VIDAA tv", ignoreCase = true) } else null
        if (home != null) TvSourceTile("TV", home, setOf(s, home)) else TvSourceTile(inputLabel(player, s), s, setOf(s))
    }
}

/** An icon for an input: its own for HDMI, Google TV, Fire Stick, Xbox; a television for a channel. */
fun tvSourceIcon(name: String): String {
    val n = name.lowercase()
    return when {
        "xbox" in n -> "si:xbox"
        "google tv" in n || "chromecast" in n -> "cd:google-tv"
        "fire" in n || "stick" in n -> "cd:fire-stick"
        "hdmi" in n -> "cd:hdmi"
        else -> "cd:television-play"
    }
}

/** The TV lift (a cover, with Raise, Stop and Lower) that belongs to a TV: named like "Master bedroom TV lift", matched to the TV that starts with "Master bedroom". */
fun tvLiftFor(player: EntityState, entities: Map<String, EntityState>): EntityState? {
    val me = player.friendlyName.lowercase()
    return entities.values.firstOrNull { e ->
        e.entityId.startsWith("cover.") && e.friendlyName.lowercase().let { n ->
            n.contains("tv lift") && me.startsWith(n.substringBefore("tv lift").trim().ifBlank { return@let false })
        }
    }
}

/** An Xbox the house knows: a `remote.` with Xbox in its name. */
fun xboxRemote(entities: Map<String, EntityState>): String? = entities.keys.firstOrNull { it.startsWith("remote.") && "xbox" in it }
