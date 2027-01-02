package com.churchdrive.app

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry
import com.churchdrive.app.ui.assistantLine
import com.churchdrive.app.ui.tidyPlayers
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Music Assistant's copies of the house's TVs and Xbox are folded into them, and a player in no room is left out (the house as it was on 2027-01-02). */
class MediaMergeTest {
    private fun player(id: String, name: String, state: String = "idle", vararg attrs: Pair<String, Any>) =
        EntityState(id, state, JSONObject().put("friendly_name", name).apply { attrs.forEach { put(it.first, it.second) } })

    private val vidaa = player("media_player.bedroom_tv", "Master Bedroom TV", "on", "device_class" to "tv")
    private val lg = player("media_player.living_room_tv", "Living Room TV", "playing", "device_class" to "tv")
    private val xbox = player("media_player.xsx", "Master Bedroom Xbox", "on")
    private val maLg = player("media_player.ma_lg", "[LG] webOS TV UQ81006LB")
    private val maXbox = player("media_player.ma_xbox", "XBOX", "playing")
    private val maBedroom = player("media_player.ma_bedroom", "Bedroom")
    private val maBedroomNoRoom = player("media_player.ma_bedroom_2", "Bedroom")
    private val maRoku = player("media_player.ma_roku", "32in SHARP Roku TV", "unavailable")
    private val maKitchen = player("media_player.ma_kitchen", "Kitchen speaker", "idle")

    private val registry = Registry(
        entityDevice = mapOf("media_player.bedroom_tv" to "d_tv", "media_player.living_room_tv" to "d_lg", "media_player.xsx" to "d_xbox", "media_player.ma_lg" to "d_malg",
            "media_player.ma_xbox" to "d_maxbox", "media_player.ma_bedroom" to "d_mabed", "media_player.ma_bedroom_2" to "d_mabed2", "media_player.ma_roku" to "d_roku", "media_player.ma_kitchen" to "d_kit"),
        deviceNames = emptyMap(),
        deviceArea = mapOf("d_tv" to "bedroom", "d_lg" to "living", "d_xbox" to "bedroom", "d_malg" to "living", "d_maxbox" to "bedroom", "d_mabed" to "bedroom", "d_kit" to "kitchen"),
        entityPlatform = mapOf("media_player.bedroom_tv" to "vidaa", "media_player.living_room_tv" to "webostv", "media_player.xsx" to "xbox", "media_player.ma_lg" to "music_assistant",
            "media_player.ma_xbox" to "music_assistant", "media_player.ma_bedroom" to "music_assistant", "media_player.ma_bedroom_2" to "music_assistant", "media_player.ma_roku" to "music_assistant",
            "media_player.ma_kitchen" to "music_assistant"),
        deviceModel = mapOf("d_malg" to "60UQ81006LB", "d_maxbox" to "Xbox One", "d_mabed" to "Renderer", "d_mabed2" to "Renderer", "d_roku" to "K807X", "d_kit" to "Speaker"),
    )

    private val all = listOf(vidaa, lg, xbox, maLg, maXbox, maBedroom, maBedroomNoRoom, maRoku, maKitchen)

    @Test fun copiesFoldIntoTheirDeviceAndRoomlessPlayersAreLeftOut() {
        val tidy = tidyPlayers(all, emptySet(), registry)
        assertEquals(listOf("media_player.bedroom_tv", "media_player.living_room_tv", "media_player.xsx", "media_player.ma_kitchen"), tidy.shown.map { it.entityId })
        assertEquals(listOf("media_player.ma_bedroom"), tidy.copies["media_player.bedroom_tv"]?.map { it.entityId })
        assertEquals(listOf("media_player.ma_lg"), tidy.copies["media_player.living_room_tv"]?.map { it.entityId })
        assertEquals(listOf("media_player.ma_xbox"), tidy.copies["media_player.xsx"]?.map { it.entityId })
    }

    @Test fun aDeviceSaysWhenItsCopyIsPlaying() {
        val tidy = tidyPlayers(all, emptySet(), registry)
        assertEquals("Playing \u00b7 Music Assistant", assistantLine(tidy.copies["media_player.xsx"]))
        assertNull(assistantLine(tidy.copies["media_player.living_room_tv"]))
        assertNull(assistantLine(null))
    }

    @Test fun aPlayerTheCardNamesIsKeptEvenWithNoRoom() {
        val tidy = tidyPlayers(all, setOf("media_player.ma_roku"), registry)
        assertEquals(true, tidy.shown.any { it.entityId == "media_player.ma_roku" })
    }

    @Test fun aSpeakerOnlyMusicAssistantKnowsStays() {
        assertEquals(true, tidyPlayers(listOf(maKitchen), emptySet(), registry).shown.any { it.entityId == "media_player.ma_kitchen" })
    }
}
