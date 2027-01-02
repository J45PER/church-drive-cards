package com.churchdrive.app.ui

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry
import org.json.JSONObject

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
class TvUnit(val tv: EntityState, val streamer: EntityState? = null, val cast: EntityState? = null, val setup: TvSetup? = null, val assistant: List<EntityState>? = null)

private val STREAMER_PLATFORMS = setOf("androidtv_remote")
private fun sameName(a: EntityState, b: EntityState) = a.friendlyName.trim().equals(b.friendlyName.trim(), ignoreCase = true)

/** The TVs as screens: a Google TV or Android TV with the same name as a TV joins that TV's card, else it stands alone. */
fun tvUnits(players: List<EntityState>, registry: Registry, entities: Map<String, EntityState> = emptyMap(), setups: Map<String, TvSetup> = emptyMap(), assistant: Map<String, List<EntityState>> = emptyMap()): List<TvUnit> {
    // The Google TV's built-in Cast player (same name) says what is playing, how far, and is the one that pauses and seeks.
    fun castOf(p: EntityState) = entities.values.firstOrNull { it.entityId.startsWith("media_player.") && registry.platformOf(it.entityId) == "cast" && sameName(it, p) }
    val tvs = tvPlayers(players, registry)
    val streamers = tvs.filter { registry.platformOf(it.entityId) in STREAMER_PLATFORMS }
    val screens = tvs.filter { registry.platformOf(it.entityId) !in STREAMER_PLATFORMS }
    // A streamer a person has joined to a TV (in the Admin app's setup) wins over joining by name; "none" leaves it unjoined.
    fun chosen(p: EntityState) = setups[p.entityId]?.streamer.orEmpty()
    val taken = screens.map { chosen(it) }.filter { it.isNotBlank() && it != NO_STREAMER }.toSet()
    return tvs.mapNotNull { p ->
        if (p in streamers) (if (p.entityId in taken || screens.any { sameName(it, p) && chosen(it).isBlank() }) null else TvUnit(p, null, castOf(p), setups[p.entityId]))
        else {
            val c = chosen(p)
            val s = when {
                c == NO_STREAMER -> null
                c.isNotBlank() -> entities[c] ?: players.firstOrNull { it.entityId == c }
                else -> streamers.firstOrNull { sameName(it, p) }
            }
            TvUnit(withXboxSource(p, setups[p.entityId], entities), s, castOf(p), setups[p.entityId], assistant[p.entityId])
        }
    }
}

private val OFF_STATES = setOf("off", "unavailable", "unknown")

/** What a TV calls one of its inputs (set on the TV: "Xbox", "Google TV"), else the input's own name. */
fun inputLabel(player: EntityState, source: String, setup: TvSetup? = null): String =
    setup?.inputs?.get(source)?.name?.takeIf { it.isNotBlank() } ?: player.attributes.optJSONObject("custom_labels")?.optString(source)?.takeIf { it.isNotBlank() } ?: source

private val STREAMER_IDLE_APPS = setOf("launcher", "setupwraith", "tvlauncher", "screensaver", "backdrop")

/** Whether the streamer is plainly in use: playing, paused or buffering (itself or its Cast player), or awake with an app open that is not its home screen. The TV's own reports lag (it can say Off, or the wrong input, for minutes), the streamer's do not. */
fun streamerActive(unit: TvUnit): Boolean {
    val s = unit.streamer ?: return false
    if (s.state in OFF_STATES) return false
    val playing = setOf("playing", "paused", "buffering")
    if (s.state in playing || unit.cast?.state in playing) return true
    val app = s.str("app_name").orEmpty().lowercase()
    return app.isNotBlank() && STREAMER_IDLE_APPS.none { it in app }
}

/** Whether the TV is on: it says so, or the streamer is in use (the TV can say Off while it is showing the streamer). */
fun tvLit(unit: TvUnit): Boolean = unit.tv.state !in OFF_STATES || streamerActive(unit)

/** Whether the streamer is what the TV is showing: its input is named for it, or the TV is on an HDMI input that is not the Xbox. */
fun onStreamer(unit: TvUnit): Boolean {
    val s = unit.streamer ?: return false
    if (s.state in OFF_STATES) return false
    val source = unit.tv.str("source").orEmpty()
    // The streamer in use beats a TV that says Off, or is still on the channel input it woke on, unless the TV is plainly on the Xbox.
    if (streamerActive(unit) && (unit.tv.state in OFF_STATES || !HDMI.containsMatchIn(source)) && "xbox" !in inputLabel(unit.tv, source, unit.setup).lowercase()) return true
    if (unit.tv.state in OFF_STATES) return false
    val label = inputLabel(unit.tv, source, unit.setup).lowercase()
    // A device the person has said is on this input decides it: a streamer is on screen, anything else (an Xbox, a Sky box) is not.
    val device = unit.setup?.inputs?.get(source)?.device.orEmpty()
    return when {
        device.isNotBlank() && !device.equals(NO_DEVICE, ignoreCase = true) -> tvDevice(device)?.streamer ?: false
        "xbox" in label -> false
        "google" in label || "chromecast" in label -> true
        else -> HDMI.containsMatchIn(source)
    }
}

private val HDMI = Regex("hdmi", RegexOption.IGNORE_CASE)

/**
 * A TV that says it is on plain "TV" while its Xbox is on. The Xbox wakes the TV and switches it to its input by HDMI-CEC, but some TVs (the Hisense) never report the new input,
 * so the TV is shown as on the Xbox's input. A TV that reports an HDMI input is trusted as it is; so is one with no input known to be the Xbox's (named for it in the setup or on the TV).
 */
fun withXboxSource(tv: EntityState, setup: TvSetup?, entities: Map<String, EntityState>): EntityState {
    if (tv.state in OFF_STATES) return tv
    val source = tv.str("source").orEmpty()
    if (HDMI.containsMatchIn(source)) return tv
    val xbox = xboxRemote(entities)?.let { entities[it] } ?: return tv
    if (xbox.state != "on") return tv
    val fromSetup = setup?.inputs?.entries?.firstOrNull { !it.value.hidden && it.value.device.equals("Xbox", ignoreCase = true) }?.key
    val labels = tv.attributes.optJSONObject("custom_labels")
    val fromTv = labels?.keys()?.asSequence()?.firstOrNull { "xbox" in labels.optString(it).lowercase() }
    val input = fromSetup ?: fromTv ?: return tv
    return tv.copy(attributes = JSONObject(tv.attributes.toString()).put("source", input))
}

/** The device the buttons talk to: the streamer when it is on screen, else the TV. */
fun faceOf(unit: TvUnit): EntityState = if (onStreamer(unit)) unit.streamer!! else unit.tv

/** What is playing, for the line, the timeline, pause and seek: the Cast player while it has something, else the device on screen. */
fun mediaOf(unit: TvUnit): EntityState =
    unit.cast?.takeIf { onStreamer(unit) && it.state in setOf("playing", "paused", "buffering") } ?: faceOf(unit)

fun unitMode(unit: TvUnit, registry: Registry): TvMode = if (onStreamer(unit)) TvMode.Streamer else tvMode(unit.tv, registry, unit.setup)

fun tvPadFor(player: EntityState, registry: Registry): TvPad? {
    if (registry.platformOf(player.entityId) == "webostv") return TvPad.Webos
    return registry.siblings(player.entityId).firstOrNull { it.startsWith("remote.") }?.let { TvPad.Remote(it) }
}

private val INPUT = Regex("""hdmi|live\s*tv|^tv$|antenna|aerial|tuner|\bav\b""", RegexOption.IGNORE_CASE)

/** The remote's mode: an LG is its own; a source that is a TV channel or HDMI input is Tv; Xbox by name; anything else is a streamer. */
fun tvMode(player: EntityState, registry: Registry, setup: TvSetup? = null): TvMode {
    if (registry.platformOf(player.entityId) == "webostv") return TvMode.Lg
    val source = player.str("source").orEmpty()
    return when {
        setup?.inputs?.get(source)?.device.equals("Xbox", ignoreCase = true) -> TvMode.Xbox
        "xbox" in source.lowercase() || "xbox" in inputLabel(player, source, setup).lowercase() -> TvMode.Xbox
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

/** Whether [app] is the one open: its name or package in what the TV calls the app, or in its source (an LG gives the package as `app_id` ("bbc.iplayer.3.0") and the name as its source ("BBC iPlayer")). */
fun tvAppIsCurrent(app: TvApp, player: EntityState): Boolean {
    fun flat(s: String?) = s.orEmpty().lowercase().filter { it.isLetterOrDigit() }
    val name = flat(app.name)
    val said = listOf(player.str("app_name"), player.str("app_id"), player.str("source")).map { flat(it) }.filter { it.isNotEmpty() }
    return said.any { name in it } || (app.pkg.isNotBlank() && player.str("app_id") == app.pkg)
}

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
fun tvLine(player: EntityState, mode: TvMode, setup: TvSetup? = null): String = when {
    player.state in setOf("off", "unavailable", "unknown") -> presetLabel(player.state)
    mode == TvMode.Tv -> player.str("source")?.let { "On ${inputLabel(player, it, setup)}" } ?: "Watching TV"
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

/** The quick-launch apps this TV has: an LG only those in its source list, an Android TV all of them, none while the TV is on the Xbox. */
fun tvApps(player: EntityState, mode: TvMode, setup: TvSetup? = null): List<TvApp> {
    // On the Xbox the TV's apps are not what runs, so none are shown (the Xbox has its own keys in the remote).
    if (mode == TvMode.Xbox) return emptyList()
    // The four a person picked in the Admin app's setup, else the usual four.
    val own = setup?.apps.orEmpty().mapNotNull { k -> tvAppDef(k)?.let { TvApp(it.name, it.icon, it.pkg) } }
    val wanted = own.ifEmpty { DEFAULT_TV_APPS }
    if (mode != TvMode.Lg) return wanted
    val list = player.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
    return wanted.filter { app -> list.any { it.equals(app.name, ignoreCase = true) || it.replace(" ", "").equals(app.name.replace(" ", ""), ignoreCase = true) } }
}

/** One source tile: what it says, the source it selects, and the names that make it the current one. */
class TvSourceTile(val label: String, val source: String, val current: Set<String>, val icon: String = "", val smartHome: Boolean = false) {
    /** Whether this is the TV's current source: its own input, or (for the TV's smart home tile) any of the TV's own apps, which the TV reports as the source by name. */
    fun isCurrent(source: String?, inputs: List<String>): Boolean =
        source != null && (source in current || (smartHome && source.isNotBlank() && inputs.none { it.equals(source, ignoreCase = true) }))
}

/** The input tiles: AV is left out, and TV opens the VIDAA home page (the TV's "VIDAA tv" entry) where it has one. */
fun tvSourceTiles(player: EntityState, inputs: List<String>, setup: TvSetup? = null): List<TvSourceTile> {
    val all = player.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
    // An input the person has set up is shown or hidden as they said; one they have not touched keeps the rule (AV is left out).
    return inputs.filter { s -> setup?.inputs?.get(s)?.let { !it.hidden } ?: !s.trim().equals("AV", ignoreCase = true) }.map { s ->
        val mine = setup?.inputs?.get(s)
        val icon = mine?.icon.orEmpty().ifBlank { mine?.device?.takeIf { it.isNotBlank() && !it.equals(NO_DEVICE, ignoreCase = true) }?.let { tvDevice(it)?.icon }.orEmpty() }
        val home = if (s.trim().equals("TV", ignoreCase = true)) all.firstOrNull { it.trim().equals("VIDAA tv", ignoreCase = true) } else null
        if (home != null) TvSourceTile(mine?.name?.takeIf { it.isNotBlank() } ?: "TV", home, setOf(s, home), icon, smartHome = true) else TvSourceTile(inputLabel(player, s, setup), s, setOf(s), icon)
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

/** An Xbox the house knows: a `remote.` named for it. The Xbox integration names a console after its own gamertag-style name (XSX, XSS, "Xbox One"), so "xbox", "xsx" and "xss" all count. */
private val XBOX_NAME = Regex("xbox|(^|[^a-z0-9])xs[sx]([^a-z0-9]|$)|_xs[sx]$")
fun xboxRemote(entities: Map<String, EntityState>): String? =
    entities.values.firstOrNull { it.entityId.startsWith("remote.") && (XBOX_NAME.containsMatchIn(it.entityId) || XBOX_NAME.containsMatchIn(it.friendlyName.lowercase())) }?.entityId


/** An input of a TV that is off: what it says, which of the TV's inputs it is, and what powers it on ([entityId] blank: nothing linked, the TV itself is turned on and the input picked). */
class TvOffTile(val label: String, val input: String, val icon: String, val domain: String, val entityId: String)

/**
 * The inputs a TV that is off offers (decided 2027-01-02). A TV forgets its inputs while it is off, so these are the ones the house saw it offer while it was on (plus any set up by a
 * person); hidden ones are left out. Each starts what is on it: an Xbox by its `remote.`, a streamer by its player (a person's link, or its name saying so), and any other input by
 * turning the TV on and picking it.
 */
fun tvOffTiles(setup: TvSetup?, streamerId: String?, xbox: String?): List<TvOffTile> {
    setup ?: return emptyList()
    val keys = (splitSources(setup.seen).first + setup.inputs.keys).distinct()
    return keys.mapNotNull { key ->
        val mine = setup.inputs[key]
        if (mine?.hidden == true) return@mapNotNull null
        val label = mine?.name?.takeIf { it.isNotBlank() } ?: setup.seenLabels[key]?.takeIf { it.isNotBlank() } ?: key
        val said = mine?.device?.takeIf { it.isNotBlank() && !it.equals(NO_DEVICE, ignoreCase = true) } ?: when {
            "xbox" in label.lowercase() -> "Xbox"
            Regex("""google tv|chromecast|streamer""", RegexOption.IGNORE_CASE).containsMatchIn(label) -> "Google TV Streamer"
            else -> ""
        }
        val def = tvDevice(said)
        val (domain, entity) = when {
            said.equals("Xbox", ignoreCase = true) && xbox != null -> "remote" to xbox
            def?.streamer == true && streamerId != null -> "media_player" to streamerId
            else -> "" to ""
        }
        TvOffTile(label, key, mine?.icon?.ifBlank { def?.icon.orEmpty() } ?: def?.icon.orEmpty(), domain, entity)
    }
}
