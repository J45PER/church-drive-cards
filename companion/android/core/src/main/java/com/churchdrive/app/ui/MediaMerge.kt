package com.churchdrive.app.ui

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry

/**
 * Music Assistant adds a player for every device it can see, so each TV and the Xbox turned up twice, and TVs' built-in receivers (all called "Bedroom") as players of their own
 * (decided 2027-01-02). The Media page now leaves out a player that is in no room, and folds a Music Assistant copy into the real device it is a copy of: one in the same room and
 * of the same kind (an Xbox, a TV). What is left over, speakers only Music Assistant knows, goes in the Speakers card. Nothing is changed in Home Assistant.
 */
enum class PlayerKind { Xbox, Tv, Speaker }

const val MUSIC_ASSISTANT = "music_assistant"

private val TV_WORDS = Regex("""\btv\b|television|webos|roku|renderer|smarttv|bravia|vidaa|hisense|samsung|\blg\b""", RegexOption.IGNORE_CASE)

/** The kind of a real player (from its own integration). */
fun realKind(player: EntityState, registry: Registry): PlayerKind = when {
    registry.platformOf(player.entityId) == "xbox" -> PlayerKind.Xbox
    isTv(player, registry) || registry.platformOf(player.entityId) in setOf("cast", "androidtv_remote", "webostv", "vidaa") -> PlayerKind.Tv
    else -> PlayerKind.Speaker
}

/** The kind a Music Assistant player says it is, from its name and its device's model ("Xbox One", "Renderer", a TV's model): Music Assistant calls a TV's receiver "Bedroom". */
fun copyKind(player: EntityState, registry: Registry): PlayerKind {
    val said = player.friendlyName + " " + registry.modelOfEntity(player.entityId).orEmpty() + " " + player.str("icon").orEmpty()
    return when {
        said.contains("xbox", ignoreCase = true) -> PlayerKind.Xbox
        TV_WORDS.containsMatchIn(said) || said.contains("mdi:television") -> PlayerKind.Tv
        else -> PlayerKind.Speaker
    }
}

/** The players the Media page shows, and the Music Assistant copies folded into each real device (by the real player's entity). */
class TidyPlayers(val shown: List<EntityState>, val copies: Map<String, List<EntityState>>)

/**
 * Leaves out players with no room (the ones the card's settings name are kept: an administrator chose them), and folds each Music Assistant copy into the real player of the same
 * kind in its room. With several real players of that kind in the room, the first one (a TV over its streamer) takes it.
 */
fun tidyPlayers(players: List<EntityState>, named: Set<String>, registry: Registry): TidyPlayers {
    val inRoom = players.filter { it.entityId in named || registry.areaOf(it.entityId) != null }
    fun isCopy(p: EntityState) = registry.platformOf(p.entityId) == MUSIC_ASSISTANT
    val real = inRoom.filter { !isCopy(it) }
    val copies = mutableMapOf<String, MutableList<EntityState>>()
    val folded = mutableSetOf<String>()
    inRoom.filter { isCopy(it) && it.entityId !in named }.forEach { copy ->
        val kind = copyKind(copy, registry)
        if (kind == PlayerKind.Speaker) return@forEach
        val room = registry.areaOf(copy.entityId)
        val fits = real.filter { realKind(it, registry) == kind && registry.areaOf(it.entityId) == room }
        // A TV's own card over its streamer's or cast half (those join the TV's card).
        val target = fits.firstOrNull { registry.platformOf(it.entityId) !in setOf("androidtv_remote", "cast") } ?: fits.firstOrNull() ?: return@forEach
        copies.getOrPut(target.entityId) { mutableListOf() } += copy
        folded += copy.entityId
    }
    return TidyPlayers(inRoom.filter { it.entityId !in folded }, copies)
}

/** What a real device says when one of its Music Assistant copies is playing (null when none is). */
fun assistantLine(copies: List<EntityState>?): String? = copies?.firstOrNull { it.state in PLAYING }?.let { "Playing \u00b7 Music Assistant" }
