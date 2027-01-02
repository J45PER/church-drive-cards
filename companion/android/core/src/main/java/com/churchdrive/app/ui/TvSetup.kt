package com.churchdrive.app.ui

import com.churchdrive.app.ha.EntityState

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

// What each TV is set up as: set in the Admin app (Devices, TVs & speakers) and kept in the house (`church_drive/tv_setup/get` and `/set`, from Home Assistant 1.57.0),
// so the Media card and the remote in every app read the same names, icons, devices and quick apps. Nothing here draws; it is pure so it is tested.

/** One input's setup: the name and icon to show, the device that is on it, and whether it is hidden. Blank means "as the TV says". */
data class TvInputSetup(val name: String = "", val icon: String = "", val device: String = "", val hidden: Boolean = false) {
    fun toJson(): JSONObject = JSONObject().put("name", name).put("icon", icon).put("device", device).put("hidden", hidden)
}

/** A TV's setup: the streamer joined to it (blank = by name, [NO_STREAMER] = none), each input by the TV's own name for it, and the quick apps by key. */
/** What the house saw a TV offer while it was on ([seen]: its source names, [seenLabels]: its own name for each): a TV forgets them the moment it is off, so an off TV's tiles come from here. */
data class TvSetup(val streamer: String = "", val inputs: Map<String, TvInputSetup> = emptyMap(), val apps: List<String> = emptyList(), val seen: List<String> = emptyList(), val seenLabels: Map<String, String> = emptyMap()) {
    fun toJson(): JSONObject = JSONObject().put("streamer", streamer)
        .put("inputs", JSONObject().also { o -> inputs.forEach { (k, v) -> o.put(k, v.toJson()) } })
        .put("apps", JSONArray(apps))

    companion object {
        fun parse(o: JSONObject?): TvSetup {
            if (o == null) return TvSetup()
            val ins = o.optJSONObject("inputs")
            val inputs = ins?.keys()?.asSequence()?.associateWith { k ->
                ins.optJSONObject(k).let { i -> TvInputSetup(i?.optString("name").orEmpty(), i?.optString("icon").orEmpty(), i?.optString("device").orEmpty(), i?.optBoolean("hidden") ?: false) }
            }.orEmpty()
            val list = o.optJSONArray("apps")
            val seen = o.optJSONObject("seen")
            val seenList = seen?.optJSONArray("sources")
            val labels = seen?.optJSONObject("labels")
            return TvSetup(
                o.optString("streamer"), inputs, (0 until (list?.length() ?: 0)).map { list!!.optString(it) }.filter { it.isNotBlank() },
                (0 until (seenList?.length() ?: 0)).map { seenList!!.optString(it) }.filter { it.isNotBlank() },
                labels?.keys()?.asSequence()?.associateWith { labels.optString(it) }.orEmpty(),
            )
        }

        fun parseAll(o: JSONObject?): Map<String, TvSetup> {
            val tvs = o?.optJSONObject("tvs") ?: return emptyMap()
            return tvs.keys().asSequence().associateWith { parse(tvs.optJSONObject(it)) }
        }
    }
}

/** What a TV's streamer is set to when a person says it has none (a blank value means "join by name"). */
const val NO_STREAMER = "none"

/** What an input says when nothing is on it. */
const val NO_DEVICE = "Nothing connected"

/** A kind of device that can be on an input: its group in the list, its name, its icon, and whether it is a streamer (then the TV's remote is the streamer's while it is on screen). */
class TvDevice(val group: String, val name: String, val icon: String, val streamer: Boolean = false)

val TV_DEVICES: List<TvDevice> = listOf(
    TvDevice("Streamers", "Google TV Streamer", "cd:google-tv", true), TvDevice("Streamers", "Chromecast", "si:googlecast", true),
    TvDevice("Streamers", "Fire TV Stick", "si:amazonfiretv", true), TvDevice("Streamers", "Apple TV", "si:appletv", true), TvDevice("Streamers", "Roku", "si:roku", true),
    TvDevice("Streamers", "NOW box", "si:now", true), TvDevice("Streamers", "Android TV box", "si:android", true), TvDevice("Streamers", "Nvidia Shield", "si:nvidia", true),
    TvDevice("Set-top boxes", "Sky Q", "si:sky"), TvDevice("Set-top boxes", "Sky Glass", "si:sky"), TvDevice("Set-top boxes", "Virgin Media box", "si:virginmedia"),
    TvDevice("Set-top boxes", "BT / EE TV box", "si:bt"), TvDevice("Set-top boxes", "Freeview recorder", "cd:television-play"), TvDevice("Set-top boxes", "Satellite box", "cd:television-play"),
    TvDevice("Games", "Xbox", "si:xbox"), TvDevice("Games", "PlayStation", "si:playstation"), TvDevice("Games", "Nintendo Switch", "si:nintendoswitch"),
    TvDevice("Games", "Steam Deck", "si:steamdeck"), TvDevice("Games", "Games PC", "cd:laptop"),
    TvDevice("Players", "Blu-ray player", "cd:television-play"), TvDevice("Players", "DVD player", "cd:television-play"),
    TvDevice("Players", "Raspberry Pi / Kodi", "si:kodi"), TvDevice("Players", "Plex server", "si:plex"),
    TvDevice("Audio", "Soundbar", "cd:speaker"), TvDevice("Audio", "AV receiver", "cd:speaker"), TvDevice("Audio", "Smart speaker", "cd:smart-speaker"),
    TvDevice("Audio", "Sonos", "si:sonos"), TvDevice("Audio", "Bose", "si:bose"), TvDevice("Audio", "Denon", "si:denon"), TvDevice("Audio", "Yamaha", "si:yamaha"), TvDevice("Audio", "Sony audio", "si:sony"),
    TvDevice("Computers", "Laptop", "cd:laptop"), TvDevice("Computers", "Desktop PC", "cd:laptop"), TvDevice("Computers", "Camera / CCTV", "cd:video"),
    TvDevice("Other", "Other device", "cd:hdmi"),
)

fun tvDevice(name: String): TvDevice? = TV_DEVICES.firstOrNull { it.name.equals(name, ignoreCase = true) }

/** The devices whose name has [query] in it (all of them for a blank query), in the list's order. */
fun tvDevicesMatching(query: String): List<TvDevice> = query.trim().lowercase().let { q -> if (q.isBlank()) TV_DEVICES else TV_DEVICES.filter { q in it.name.lowercase() } }

/** A name for an input once a device is chosen: kept as it is if the person named it, else the device's name (a default "HDMI3" or "TV" is not a name). */
fun inputNameForDevice(current: String, key: String, device: TvDevice): String {
    val plain = current.isBlank() || current.equals(key, ignoreCase = true) || Regex("""hdmi\s*\d|^av$|^tv$|live\s*tv""", RegexOption.IGNORE_CASE).matches(current.trim())
    return if (plain && device.name != "Other device") device.name.replace(" Streamer", "") else current
}

/** One app a quick-launch tile can open: its key (as saved), its name, its icon and the Android package that opens it. Apps with no logo yet use a television. */
class TvAppDef(val key: String, val name: String, val icon: String, val pkg: String)

/** Every app a person can pick for the quick apps. The packages are the ones Android TV uses; an app that does not open from its tile needs its package corrected here. */
val TV_APP_CATALOGUE: List<TvAppDef> = listOf(
    TvAppDef("youtube", "YouTube", "si:youtube", "com.google.android.youtube.tv"), TvAppDef("netflix", "Netflix", "si:netflix", "com.netflix.ninja"),
    TvAppDef("prime-video", "Prime Video", "si:primevideo", "com.amazon.amazonvideo.livingroom"), TvAppDef("disney-plus", "Disney+", "ol:disneyplus", "com.disney.disneyplus"),
    TvAppDef("itvx", "ITVX", "si:itvx", "air.ITVMobilePlayer"), TvAppDef("now", "NOW", "si:now", "com.nowtv.nowtv"), TvAppDef("spotify", "Spotify", "si:spotify", "com.spotify.tv.android"),
    TvAppDef("sky", "Sky", "si:sky", "com.bskyb.skygo"), TvAppDef("bbciplayer", "BBC iPlayer", "si:bbciplayer", "uk.co.bbc.iplayer"), TvAppDef("channel4", "Channel 4", "si:channel4", "com.channel4.ondemand"),
    TvAppDef("my5", "My5", "cd:television-play", "com.my5.android.tv"), TvAppDef("appletv", "Apple TV", "si:appletv", "com.apple.atve.androidtv.appletv"), TvAppDef("plex", "Plex", "si:plex", "com.plexapp.android"),
    TvAppDef("paramountplus", "Paramount+", "si:paramountplus", "com.cbs.ott"), TvAppDef("pluto", "Pluto TV", "cd:television-play", "tv.pluto.android"),
    TvAppDef("freeview", "Freeview Play", "cd:television-play", "com.freeview.play"), TvAppDef("hbomax", "HBO Max", "si:hbomax", "com.wbd.stream"), TvAppDef("dazn", "DAZN", "si:dazn", "com.dazn"),
    TvAppDef("crunchyroll", "Crunchyroll", "si:crunchyroll", "com.crunchyroll.crunchyroid"), TvAppDef("tubi", "Tubi", "si:tubi", "com.tubitv"),
    TvAppDef("mubi", "MUBI", "cd:television-play", "com.mubi.tv"), TvAppDef("rakuten", "Rakuten TV", "cd:television-play", "tv.wuaki.apptv"),
)

/** An app the TV itself lists (a key starting `src:` and its name): it wears the logo of the nearest catalogue app, else a television, and is opened by its name. */
fun tvAppDef(key: String): TvAppDef? =
    if (key.startsWith("src:")) key.removePrefix("src:").let { n -> TvAppDef(key, n, catalogueFor(n)?.icon ?: "cd:television-play", "") }
    else TV_APP_CATALOGUE.firstOrNull { it.key == key }

private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

/** The catalogue app a TV's own name stands for ("Explore Freeview Play" is Freeview Play, "Tubi: Free Movies & TV" is Tubi). */
private fun catalogueFor(name: String): TvAppDef? = TV_APP_CATALOGUE.firstOrNull { c ->
    val n = norm(name); val k = norm(c.name)
    n == k || n == "explore$k" || name.lowercase().startsWith(c.name.lowercase() + ":")
}

private val NOT_APPS = setOf("apps", "homedashboard", "mediaplayer", "amazonott", "livetv", "vidaatv", "webbrowser")

/** The apps a TV says are installed (its source list less inputs and its own menus); empty when it does not list any. */
fun tvInstalledApps(player: EntityState): List<TvAppDef> {
    val list = player.attributes.optJSONArray("source_list")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
    return splitSources(list).second.filter { norm(it) !in NOT_APPS }.distinct().sortedBy { it.lowercase() }
        .map { n -> TV_APP_CATALOGUE.firstOrNull { norm(it.name) == norm(n) } ?: tvAppDef("src:$n")!! }
}

/** The key of the app a [TvApp] is, for setting it as a quick app. */
fun tvAppKey(app: TvApp): String = TV_APP_CATALOGUE.firstOrNull { it.pkg == app.pkg || it.name == app.name }?.key ?: "src:${app.name}"

/** Every TV's setup, as the house has it (read when a page that shows TVs opens, when the app comes back to the front, and when this app saves). */
object TvSetups {
    var all: Map<String, TvSetup> by mutableStateOf(emptyMap())
        private set
    private var asked = false

    fun load(api: HaApi, force: Boolean = false) {
        if (asked && !force) return
        asked = true
        api.request("church_drive/tv_setup/get", JSONObject()) { r -> (r as? JSONObject)?.let { all = TvSetup.parseAll(it) } ?: run { asked = false } }
    }

    /** Saves the fields in [patch] for one TV and takes the house's answer; [done] says whether it worked. */
    fun save(api: HaApi, entityId: String, patch: JSONObject, done: (Boolean) -> Unit = {}) {
        api.request("church_drive/tv_setup/set", JSONObject(patch.toString()).put("entity_id", entityId)) { r ->
            val o = r as? JSONObject
            if (o != null) all = all + (entityId to TvSetup.parse(o))
            done(o != null)
        }
    }
}

/** Every TV's setup, read once from the house (an older house that does not have it answers nothing, and the cards work as before). */
@Composable
fun rememberTvSetups(): Map<String, TvSetup> {
    val api = LocalHaApi.current
    // Another app (the Admin app) can have changed it since: read it again each time this page is shown and each time the app comes back to the front.
    LaunchedEffect(api) { api?.let { TvSetups.load(it, force = true) } }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner, api) {
        val watch = androidx.lifecycle.LifecycleEventObserver { _, event -> if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) api?.let { TvSetups.load(it, force = true) } }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch) }
    }
    return TvSetups.all
}
