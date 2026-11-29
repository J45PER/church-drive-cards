package com.churchdrive.app.ui

import org.json.JSONArray
import org.json.JSONObject

/** The most colours a scene made in the app can have; the house accepts nine. */
const val MAX_SCENE_COLOURS = 5

/** A scene being made or changed: [key] is null for a new one, [colours] are `#rrggbb`, [brightness] is a percentage (1 to 100). */
data class SceneDraft(
    val key: String?, val name: String, val colours: List<String>, val brightness: Int, val animated: Boolean,
    /** The scene's icon (`cd:moon`), or null for the default; [ink] is "auto" (white or black to suit the colours), "white" or "black". */
    val icon: String? = null, val ink: String = "auto",
)

fun newSceneDraft(): SceneDraft = SceneDraft(null, "", listOf("#5b8cfd", "#b36bff"), 60, false)

/** The draft for changing [scene] (one made in the app). */
fun draftOf(scene: LibraryScene): SceneDraft =
    SceneDraft(scene.key, scene.name, scene.hex.map { "#%06x".format(it and 0xFFFFFF) }.ifEmpty { listOf("#ffd9a0") }.take(MAX_SCENE_COLOURS), scene.brightnessPct ?: 60, scene.dynamic, scene.lookIcon ?: scene.icon, scene.ink ?: "auto")

/** Why [draft] can't be saved yet, or null. */
fun sceneProblem(draft: SceneDraft): String? = when {
    draft.name.isBlank() -> "Give the scene a name."
    draft.colours.isEmpty() -> "Choose at least one colour."
    else -> null
}

fun SceneDraft.withColour(index: Int, hex: String): SceneDraft = copy(colours = colours.mapIndexed { i, c -> if (i == index) hex else c })

fun SceneDraft.withAdded(hex: String): SceneDraft = if (colours.size >= MAX_SCENE_COLOURS) this else copy(colours = colours + hex)

fun SceneDraft.withoutColour(index: Int): SceneDraft = if (colours.size <= 1) this else copy(colours = colours.filterIndexed { i, _ -> i != index })

/** The brightness steps a scene moves through: 1%, 5%, then tens up to 100%. */
val SCENE_BRIGHTNESS_STEPS = listOf(1, 5, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100)

fun SceneDraft.stepBrightness(direction: Int): SceneDraft {
    val at = SCENE_BRIGHTNESS_STEPS.indexOfFirst { it >= brightness }.let { if (it < 0) SCENE_BRIGHTNESS_STEPS.lastIndex else it }
    return copy(brightness = SCENE_BRIGHTNESS_STEPS[(at + direction).coerceIn(0, SCENE_BRIGHTNESS_STEPS.lastIndex)])
}

/** The body of `church_drive/scene/save`. */
fun sceneSaveBody(draft: SceneDraft): JSONObject = JSONObject().put(
    "scene",
    JSONObject()
        .also { if (draft.key != null) it.put("key", draft.key) }
        .put("name", draft.name.trim().take(32))
        .put("kind", "colour")
        .put("brightness", draft.brightness)
        .put("colors", JSONArray(draft.colours))
        .put("dynamic", draft.animated)
        .also { o -> draft.icon?.let { o.put("icon", it) }; if (draft.ink != "auto") o.put("ink", draft.ink) },
)

/** The icons offered in a scene's icon grid (the first twelve show at once; the rest are under "More icons"). All are in the app's own icon set. */
val SCENE_ICONS = listOf(
    "cd:moon", "cd:shield-moon", "cd:palette", "cd:bulb-lit", "cd:sun", "cd:weather-sunset",
    "cd:fire", "cd:leaf", "cd:bolt", "cd:snowflake", "cd:animation-play", "cd:sliders",
    "cd:bulb", "cd:sun-half", "cd:weather-night-partly-cloudy", "cd:weather-partly-cloudy", "cd:weather-cloudy", "cd:weather-snowy",
    "cd:weather-sunny-alert", "cd:thermometer", "cd:home", "cd:home-away", "cd:fan", "cd:clock",
    "cd:calendar-clock", "cd:television-play", "cd:flower", "cd:snowflake-alert", "cd:cloud", "cd:shield", "cd:shield-home", "cd:lock",
)

/** The icon colours: automatic picks white or black to suit the scene's colours. */
val SCENE_INKS = listOf("auto" to "Automatic", "white" to "White", "black" to "Black")

/** Whether the icon is dark (true) or white (false) for a draft or look: its own choice, else by the colours (`#rrggbb`). */
fun darkInkFor(ink: String, colours: List<String>): Boolean = when (ink) {
    "black" -> true
    "white" -> false
    else -> SceneLooks.darkInkOn(colours.mapNotNull { hexToArgb(it) })
}
