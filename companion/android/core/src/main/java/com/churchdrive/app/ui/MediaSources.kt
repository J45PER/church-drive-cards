package com.churchdrive.app.ui

import org.json.JSONObject

/**
 * Which of a media player's sources are inputs (HDMI 1, Live TV) and which are apps. A TV lists them all together; the name says
 * for most inputs, and a source the TV has renamed (an HDMI input called "Apple TV") is moved by a press and hold, kept in the house
 * (`church_drive/media_sources`) so every phone agrees. Mirrors `media_sources_logic.py`.
 */
data class SourceMoves(val inputs: Set<String> = emptySet(), val apps: Set<String> = emptySet()) {
    /** This source moved to the inputs or to the apps (a source is in at most one of the two). */
    fun with(source: String, toInputs: Boolean): SourceMoves =
        if (toInputs) SourceMoves(inputs + source, apps - source) else SourceMoves(inputs - source, apps + source)
}

private val inputName = Regex(
    """(?:\bhdmi\b|\bhdmi\s*\d|^live\s*tv$|^tv$|\bantenna\b|\baerial\b|\btuner\b|^av\s*\d?$|\bcomponent\b|\bcomposite\b|\busb\s*\d?$|\baux\b|line[\s-]*in|\boptical\b)""",
    RegexOption.IGNORE_CASE,
)

/** True when the name alone says it is an input. */
fun looksLikeInput(name: String): Boolean = inputName.containsMatchIn(name)

/** The inputs and then the apps of a source list, each in the player's own order. */
fun splitSources(sources: List<String>, moves: SourceMoves = SourceMoves()): Pair<List<String>, List<String>> =
    sources.partition { it in moves.inputs || (it !in moves.apps && looksLikeInput(it)) }

/** One player's moves out of the house's answer ({media_player: {inputs: [], apps: []}}). */
fun sourceMovesOf(answer: JSONObject?, entityId: String): SourceMoves {
    val o = answer?.optJSONObject(entityId) ?: return SourceMoves()
    fun names(key: String) = o.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty().toSet()
    return SourceMoves(names("inputs"), names("apps"))
}
