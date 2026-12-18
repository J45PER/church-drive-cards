package com.churchdrive.app.ui

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** One rule for what a device is, from its entities: the first rule that matches gives the icon. */
data class KindRule(
    val domain: String,
    val classes: Set<String>,
    val icon: String,
    /** Also needs an entity of this domain (and one of these classes, when given). */
    val andHasDomain: String? = null,
    val andHasClasses: Set<String> = emptySet(),
    /** Does not apply when an entity of this domain has this text in its id. */
    val unlessDomain: String? = null,
    val unlessContains: String? = null,
)

/** The built-in order, used until a copy is loaded (and in tests). Kept in step with `design/clive/rules.json` by test/rules_agree_test.py. */
private val DEFAULT_KINDS = listOf(
    KindRule("binary_sensor", setOf("smoke"), "cd:smoke-detector"),
    KindRule("binary_sensor", setOf("carbon_monoxide"), "cd:co"),
    KindRule("binary_sensor", setOf("door", "garage_door", "opening"), "cd:door"),
    KindRule("binary_sensor", setOf("window"), "cd:window"),
    KindRule("binary_sensor", setOf("motion", "occupancy", "presence"), "cd:motion-sensor"),
    KindRule("binary_sensor", setOf("moisture"), "cd:water-medium"),
    KindRule("camera", emptySet(), "mdi:cctv"),
    KindRule("lock", emptySet(), "cd:lock"),
    KindRule("cover", emptySet(), "cd:blind-open"),
    KindRule("fan", emptySet(), "cd:fan"),
    KindRule("switch", emptySet(), "cd:plug", "sensor", setOf("power", "energy"), "sensor", "battery"),
    KindRule("sensor", setOf("temperature"), "cd:thermometer"),
    KindRule("sensor", setOf("humidity"), "cd:humidity"),
)

/**
 * The rules the apps follow that Home Assistant serves (`design/clive/rules.json`): which icon a device gets, and the Device health numbers and labels.
 * So a new rule is a Home Assistant release and needs no new app. Order of use: the compiled-in copy below (and the same file in the assets, which a test
 * keeps in step), then the last copy Home Assistant sent, kept on the phone, so nothing changes offline or while the house restarts, then any new one the
 * house sends (it comes in the `church_drive/design` answer as `inline.rules`, only when its revision changed). A field the file does not have keeps its
 * built-in value, so a file from an older house is safe.
 */
object LiveRules {
    private const val PREFS = "church_drive_live_rules"
    private const val KEY = "rules"
    private const val REVISION = "revision"
    private const val ASSET = "clive-rules.json"

    @Volatile var models: List<Pair<String, String>> = listOf("hue go" to "phu:go"); private set
    @Volatile var brandPrefix = "phu:"; private set
    /** The icon names an entity can carry in Home Assistant's registry for the apps to show (the Manager sets them): the brand icons and Church Drive's own. */
    @Volatile var entityIconPrefixes: List<String> = listOf("phu:", "cd:"); private set
    @Volatile var filterIcon = "cd:air-purifier"; private set
    @Volatile var kinds: List<KindRule> = DEFAULT_KINDS; private set
    @Volatile var plainLightIcon = "cd:bulb"; private set
    @Volatile var batteryIcon = "cd:battery-100"; private set
    @Volatile var batteryLow = 40; private set
    @Volatile var batteryCritical = 20; private set
    @Volatile var filterLow = 30; private set
    @Volatile var filterCritical = 10; private set
    @Volatile var hideLabel = "hide_from_device_health"; private set
    @Volatile var confirmedOffLabel = "ignore_in_to_dos"; private set
    @Volatile var leftOutPlatforms: Set<String> = setOf("mobile_app"); private set
    @Volatile var carPlatforms: Set<String> = setOf("stellantis_vehicles", "vag_connect", "volkswagencarnet", "volkswagen_we_connect_id", "octopus_energy"); private set
    @Volatile var redAtShare = 0.5f; private set
    @Volatile var fineFromPercent = 80; private set
    @Volatile var worstAtPercent = 15; private set
    @Volatile var warnSeverity = 0.45f; private set
    @Volatile var saturation = 0.70f; private set
    @Volatile var lightness = 0.62f; private set
    // The overall health score (rules.json, device_health.score).
    @Volatile var scoreWeights: Map<String, Int> = mapOf("battery" to 4, "filter" to 3, "signal" to 2, "heard" to 1); private set
    @Volatile var scoreCapAboveLowest = 20; private set
    @Volatile var scoreStaleCap = 50; private set
    @Volatile var heardFullHours = 6; private set
    @Volatile var heardHalfHours = 72; private set
    @Volatile var heardZeroHours = 336; private set
    @Volatile var noReadingsFine = 100; private set
    @Volatile var noReadingsWarn = 60; private set
    @Volatile var noReadingsBad = 20; private set
    @Volatile var dbmNothing = -95; private set
    @Volatile var dbmFull = -50; private set
    @Volatile var linkQualityMax = 255; private set

    @Volatile private var loaded = false

    private fun strings(a: JSONArray?): Set<String> = a?.let { (0 until it.length()).map { i -> it.optString(i) }.filter { s -> s.isNotEmpty() }.toSet() }.orEmpty()

    /** Uses every field [o] has (the `rules.json` shape); a field it lacks keeps its value. */
    fun use(o: JSONObject) {
        o.optJSONObject("device_icons")?.let { d ->
            d.optJSONArray("models")?.let { a ->
                models = (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { m -> m.optString("model_has").lowercase().takeIf { it.isNotEmpty() }?.let { k -> m.optString("icon").takeIf { it.isNotEmpty() }?.let { v -> k to v } } } }
            }
            d.optString("own_brand_icon_prefix").takeIf { it.isNotEmpty() }?.let { brandPrefix = it }
            d.optJSONArray("entity_icon_prefixes")?.let { a -> val list = (0 until a.length()).map { i -> a.optString(i) }.filter { it.isNotEmpty() }; if (list.isNotEmpty()) entityIconPrefixes = list }
            d.optString("filter_icon").takeIf { it.isNotEmpty() }?.let { filterIcon = it }
            d.optString("plain_light_icon").takeIf { it.isNotEmpty() }?.let { plainLightIcon = it }
            d.optString("battery_icon").takeIf { it.isNotEmpty() }?.let { batteryIcon = it }
            d.optJSONArray("kinds")?.let { a ->
                val list = (0 until a.length()).mapNotNull { i ->
                    val k = a.optJSONObject(i) ?: return@mapNotNull null
                    val domain = k.optString("domain").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    val icon = k.optString("icon").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    val and = k.optJSONObject("and_has")
                    val unless = k.optJSONObject("unless_entity_id_has")
                    KindRule(domain, strings(k.optJSONArray("classes")), icon, and?.optString("domain")?.takeIf { it.isNotEmpty() }, strings(and?.optJSONArray("classes")),
                        unless?.optString("domain")?.takeIf { it.isNotEmpty() }, unless?.optString("contains")?.takeIf { it.isNotEmpty() })
                }
                if (list.isNotEmpty()) kinds = list
            }
        }
        o.optJSONObject("device_health")?.let { h ->
            h.optJSONObject("battery")?.let { batteryLow = it.optInt("low", batteryLow); batteryCritical = it.optInt("critical", batteryCritical) }
            h.optJSONObject("filter")?.let { filterLow = it.optInt("low", filterLow); filterCritical = it.optInt("critical", filterCritical) }
            h.optString("hide_label").takeIf { it.isNotEmpty() }?.let { hideLabel = it }
            h.optString("confirmed_off_label").takeIf { it.isNotEmpty() }?.let { confirmedOffLabel = it }
            h.optJSONArray("left_out_platforms")?.let { leftOutPlatforms = strings(it) }
            h.optJSONArray("car_platforms")?.let { carPlatforms = strings(it) }
            h.optJSONObject("ramp")?.let { r ->
                redAtShare = r.optDouble("red_at_share", redAtShare.toDouble()).toFloat()
                fineFromPercent = r.optInt("fine_from_percent", fineFromPercent)
                worstAtPercent = r.optInt("worst_at_percent", worstAtPercent)
                warnSeverity = r.optDouble("warn_severity", warnSeverity.toDouble()).toFloat()
                saturation = r.optDouble("saturation", saturation.toDouble()).toFloat()
                lightness = r.optDouble("lightness", lightness.toDouble()).toFloat()
            }
            h.optJSONObject("score")?.let { sc ->
                sc.optJSONObject("weights")?.let { w -> scoreWeights = scoreWeights.keys.associateWith { k -> w.optInt(k, scoreWeights.getValue(k)) } }
                scoreCapAboveLowest = sc.optInt("cap_above_lowest", scoreCapAboveLowest)
                scoreStaleCap = sc.optInt("stale_cap", scoreStaleCap)
                sc.optJSONObject("heard_hours")?.let { heardFullHours = it.optInt("full", heardFullHours); heardHalfHours = it.optInt("half", heardHalfHours); heardZeroHours = it.optInt("zero", heardZeroHours) }
                sc.optJSONObject("no_readings")?.let { noReadingsFine = it.optInt("fine", noReadingsFine); noReadingsWarn = it.optInt("warn", noReadingsWarn); noReadingsBad = it.optInt("bad", noReadingsBad) }
                sc.optJSONObject("signal")?.let { dbmNothing = it.optInt("dbm_nothing", dbmNothing); dbmFull = it.optInt("dbm_full", dbmFull); linkQualityMax = it.optInt("linkquality_max", linkQualityMax) }
            }
        }
    }

    /** The built-in copy from the assets, then the last one the house sent over it. Called once at start-up. */
    fun load(context: Context) {
        com.churchdrive.app.ha.DesignHook.listen("rules") { design, baseUrl, token ->
            update(context.applicationContext, design)
            LiveIcons.update(context.applicationContext, design, baseUrl, token)
            LiveLogos.update(context.applicationContext, design, baseUrl, token)
            LiveBackgrounds.update(context.applicationContext, design, baseUrl, token)
        }
        LiveIcons.load(context)
        com.churchdrive.app.ha.LiveEntities.load(context)
        if (loaded) return
        loaded = true
        runCatching { use(JSONObject(context.assets.open(ASSET).bufferedReader().use { it.readText() })) }
        runCatching { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)?.let { use(JSONObject(it)) } }
    }

    /** The design revision of the rules kept on the phone, to tell the house's answer is new. */
    fun keptRevision(context: Context): String? = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(REVISION, null)

    /**
     * Uses what the house said ([design] is its `church_drive/design` answer) and keeps it, when its revision is not the one already kept. A house without
     * `inline.rules` (older than 1.17.0) changes nothing.
     */
    fun update(context: Context, design: JSONObject) {
        val rules = design.optJSONObject("inline")?.optJSONObject("rules") ?: return
        val revision = design.optString("revision").takeIf { it.isNotEmpty() && it != "null" }
        load(context)
        if (revision != null && revision == keptRevision(context)) return
        runCatching { use(rules) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, rules.toString()).apply { if (revision != null) putString(REVISION, revision) }.apply()
    }
}
