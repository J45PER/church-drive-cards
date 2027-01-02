package com.churchdrive.app

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ui.SkipStyle
import com.churchdrive.app.ui.Timeline
import com.churchdrive.app.ui.TvApp
import com.churchdrive.app.ui.TvKey
import com.churchdrive.app.ui.TvMode
import com.churchdrive.app.ui.tvAppIsCurrent
import com.churchdrive.app.ui.canDictate
import com.churchdrive.app.ui.canType
import com.churchdrive.app.ui.TvPad
import com.churchdrive.app.ha.Registry
import com.churchdrive.app.ui.faceOf
import com.churchdrive.app.ui.inputLabel
import com.churchdrive.app.ui.mediaOf
import com.churchdrive.app.ui.onStreamer
import com.churchdrive.app.ui.tvUnits
import com.churchdrive.app.ui.withXboxSource
import com.churchdrive.app.ui.tvLit
import com.churchdrive.app.ui.streamerActive
import com.churchdrive.app.ui.tvSourceTiles
import com.churchdrive.app.ui.showNumbers
import com.churchdrive.app.ui.sideKeys
import com.churchdrive.app.ui.skipStyle
import com.churchdrive.app.ui.timelineOf
import com.churchdrive.app.ui.tvApps
import com.churchdrive.app.ui.NO_DEVICE
import com.churchdrive.app.ui.tvOffTiles
import com.churchdrive.app.ui.TvInputSetup
import com.churchdrive.app.ui.TvSetup
import com.churchdrive.app.ui.NO_STREAMER
import com.churchdrive.app.ui.inputNameForDevice
import com.churchdrive.app.ui.tvDevice
import com.churchdrive.app.ui.tvInstalledApps
import com.churchdrive.app.ui.tvAppDef
import com.churchdrive.app.ui.tvDevicesMatching
import com.churchdrive.app.ui.unitMode
import com.churchdrive.app.ui.tvLiftFor
import com.churchdrive.app.ui.tvSourceIcon
import com.churchdrive.app.ui.typedChange
import com.churchdrive.app.ui.volumeSteps
import com.churchdrive.app.ui.webosButton
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvLogicTest {
    private fun tv(state: String = "on", vararg attrs: Pair<String, Any>, id: String = "media_player.tv", name: String = "TV") =
        EntityState(id, state, JSONObject().put("friendly_name", name).apply { attrs.forEach { put(it.first, it.second) } })

    @Test fun sideKeysFollowTheDevice() {
        assertEquals(listOf(TvKey.Info, TvKey.Search, TvKey.Menu, TvKey.Settings), sideKeys(TvMode.Streamer))
        assertEquals(listOf(TvKey.View, null, TvKey.Menu, null), sideKeys(TvMode.Xbox))
        assertEquals(listOf(TvKey.Info, TvKey.Subtitles, TvKey.Menu, TvKey.Settings), sideKeys(TvMode.Lg))
    }

    @Test fun skipKeysFollowTheApp() {
        assertEquals(SkipStyle.Seconds, skipStyle(TvMode.Streamer, "com.google.android.youtube.tv"))
        assertEquals(SkipStyle.Seconds, skipStyle(TvMode.Streamer, "Netflix"))
        assertEquals(SkipStyle.Rewind, skipStyle(TvMode.Streamer, "ITVX"))
        assertEquals(SkipStyle.Rewind, skipStyle(TvMode.Lg, "HDMI 1"))
        assertEquals(SkipStyle.None, skipStyle(TvMode.Tv, "YouTube"))
        assertEquals(SkipStyle.None, skipStyle(TvMode.Xbox, null))
    }

    @Test fun numbersAreForTvChannelsOnly() {
        assertTrue(showNumbers(TvMode.Tv, tv()))
        assertFalse(showNumbers(TvMode.Streamer, tv()))
        assertTrue(showNumbers(TvMode.Lg, tv(attrs = arrayOf("source" to "Live TV"))))
        assertFalse(showNumbers(TvMode.Lg, tv(attrs = arrayOf("source" to "HDMI 1"))))
    }

    @Test fun typingNeedsAnAndroidTv() {
        assertTrue(canType(TvPad.Remote("remote.x"), TvMode.Streamer))
        assertFalse(canType(TvPad.Webos, TvMode.Lg))
        assertFalse(canDictate(TvPad.Remote("remote.x"), TvMode.Xbox))
        assertTrue(canDictate(TvPad.Remote("remote.x"), TvMode.Tv))
    }

    @Test fun theTimelineIsOnlyShownWhenThereIsAPosition() {
        assertEquals(Timeline.Live, timelineOf(tv(), TvMode.Tv))
        assertEquals(Timeline.None, timelineOf(tv(), TvMode.Streamer))
        assertEquals(Timeline.Position, timelineOf(tv(attrs = arrayOf("media_duration" to 600.0, "media_position" to 30.0)), TvMode.Streamer))
        assertEquals(Timeline.None, timelineOf(tv(attrs = arrayOf("media_duration" to 600.0, "media_position" to 30.0)), TvMode.Xbox))
    }

    @Test fun volumeStepsWalkTowardsTheTarget() {
        assertEquals(true to 5, volumeSteps(0.30, 0.40))
        assertEquals(false to 10, volumeSteps(0.50, 0.30))
        assertEquals(true to 0, volumeSteps(0.50, 0.505))
    }

    @Test fun lgButtonsAreTranslated() {
        assertEquals("ENTER", webosButton("DPAD_CENTER"))
        assertEquals("CC", webosButton("CAPTIONS"))
        assertEquals("5", webosButton("5"))
        assertNull(webosButton("SEARCH"))
    }

    @Test fun typedTextIsSentAsAChange() {
        assertEquals(0 to "llo", typedChange("he", "hello"))
        assertEquals(2 to "ar", typedChange("hello", "helar"))
        assertEquals(1 to "", typedChange("ab", "a"))
    }

    @Test fun anLgOffersOnlyTheAppsItHas() {
        val lg = tv(attrs = arrayOf("source_list" to JSONArray(listOf("HDMI 1", "Netflix", "Prime Video", "YouTube"))))
        assertEquals(listOf("YouTube", "Netflix", "Prime Video"), tvApps(lg, TvMode.Lg).map { it.name })
        assertEquals(4, tvApps(tv(), TvMode.Streamer).size)
    }

    @Test fun inputsGetTheirOwnIcons() {
        assertEquals("cd:hdmi", tvSourceIcon("HDMI 3"))
        assertEquals("cd:google-tv", tvSourceIcon("Google TV"))
        assertEquals("cd:fire-stick", tvSourceIcon("Fire Stick"))
        assertEquals("si:xbox", tvSourceIcon("Xbox"))
        assertEquals("cd:television-play", tvSourceIcon("Live TV"))
    }

    @Test fun theLiftBelongsToTheTvThatSharesItsRoom() {
        val lift = tv("closed", id = "cover.master_bedroom_tv_lift", name = "Master bedroom TV lift")
        val entities = mapOf(lift.entityId to lift)
        assertEquals(lift, tvLiftFor(tv(name = "Master bedroom TV"), entities))
        assertNull(tvLiftFor(tv(name = "Living Room TV"), entities))
    }

    private val registry = Registry(emptyMap(), emptyMap(), entityPlatform = mapOf("media_player.hisense" to "vidaa", "media_player.google_tv" to "androidtv_remote", "media_player.lg" to "webostv", "media_player.cast" to "cast"))

    @Test fun aStreamerJoinsTheTvOfTheSameName() {
        val hisense = tv("on", "device_class" to "tv", "source" to "HDMI2", id = "media_player.hisense", name = "Master Bedroom TV")
        val google = tv("on", id = "media_player.google_tv", name = "Master bedroom TV")
        val lg = tv("on", id = "media_player.lg", name = "Living Room TV")
        val units = tvUnits(listOf(google, lg, hisense), registry)
        assertEquals(2, units.size)
        assertEquals("media_player.lg", units[0].tv.entityId)
        assertEquals("media_player.hisense", units[1].tv.entityId)
        assertEquals("media_player.google_tv", units[1].streamer?.entityId)
    }

    @Test fun aStreamerWithNoTvStandsAlone() {
        val google = tv("on", id = "media_player.google_tv", name = "Den TV")
        val units = tvUnits(listOf(google), registry)
        assertEquals(1, units.size)
        assertNull(units[0].streamer)
    }

    @Test fun aStreamerInUseBeatsATvThatSaysOffOrTheWrongInput() {
        fun unit(tvState: String, source: String, app: String, labels: JSONObject = JSONObject()): com.churchdrive.app.ui.TvUnit {
            val google = tv("on", "app_name" to app, id = "media_player.google_tv", name = "Master bedroom TV")
            val hisense = tv(tvState, "device_class" to "tv", "source" to source, "custom_labels" to labels, id = "media_player.hisense", name = "Master Bedroom TV")
            return tvUnits(listOf(google, hisense), registry)[0]
        }
        // The Hisense says Off, the streamer has YouTube open: the TV is on and the streamer is on screen.
        assertTrue(tvLit(unit("off", "HDMI2", "com.google.android.youtube.tv")))
        assertTrue(onStreamer(unit("off", "HDMI2", "com.google.android.youtube.tv")))
        // It woke on the channel input for a couple of minutes: still the streamer.
        assertTrue(onStreamer(unit("on", "TV", "com.google.android.youtube.tv")))
        // The streamer at its home screen proves nothing.
        assertFalse(streamerActive(unit("off", "HDMI2", "com.google.android.apps.tv.launcherx")))
        assertFalse(tvLit(unit("off", "HDMI2", "com.google.android.apps.tv.launcherx")))
        assertFalse(onStreamer(unit("on", "TV", "com.google.android.apps.tv.launcherx")))
        // The TV plainly on the Xbox stays on the Xbox.
        assertFalse(onStreamer(unit("on", "HDMI1", "com.google.android.youtube.tv", JSONObject().put("HDMI1", "Xbox"))))
    }

    @Test fun theStreamerIsOnScreenOnItsInputNotTheXbox() {
        val google = tv("on", id = "media_player.google_tv", name = "Master bedroom TV")
        fun unit(source: String, labels: JSONObject = JSONObject()) = tvUnits(listOf(google, tv("on", "device_class" to "tv", "source" to source, "custom_labels" to labels, id = "media_player.hisense", name = "Master Bedroom TV")), registry)[0]
        assertTrue(onStreamer(unit("HDMI2")))
        assertFalse(onStreamer(unit("HDMI1", JSONObject().put("HDMI1", "Xbox"))))
        assertTrue(onStreamer(unit("HDMI3", JSONObject().put("HDMI3", "Google TV"))))
        assertFalse(onStreamer(unit("TV")))
        assertEquals("media_player.hisense", faceOf(unit("TV")).entityId)
        assertEquals("media_player.google_tv", faceOf(unit("HDMI2")).entityId)
    }

    @Test fun anInputIsKnownByTheNameSetOnTheTv() {
        val t = tv("on", "custom_labels" to JSONObject().put("HDMI2", "Master bedroom"))
        assertEquals("Master bedroom", inputLabel(t, "HDMI2"))
        assertEquals("HDMI1", inputLabel(t, "HDMI1"))
    }

    @Test fun whatIsPlayingComesFromTheCastPlayerWhileItHasSomething() {
        val hisense = tv("on", "device_class" to "tv", "source" to "HDMI2", id = "media_player.hisense", name = "Master Bedroom TV")
        val google = tv("on", id = "media_player.google_tv", name = "Master bedroom TV")
        fun cast(state: String) = tv(state, "media_title" to "A video", "media_position" to 10.0, "media_duration" to 100.0, id = "media_player.cast", name = "Master bedroom TV")
        fun unit(c: EntityState) = tvUnits(listOf(google, hisense), registry, mapOf(c.entityId to c))[0]
        assertEquals("media_player.cast", mediaOf(unit(cast("playing"))).entityId)
        assertEquals("media_player.cast", mediaOf(unit(cast("paused"))).entityId)
        assertEquals("media_player.google_tv", mediaOf(unit(cast("idle"))).entityId)
    }

    @Test fun sourceTilesLeaveOutAvAndTvOpensTheVidaaHome() {
        val t = tv("on", "source_list" to JSONArray(listOf("AV", "HDMI1", "HDMI2", "HDMI3", "TV", "VIDAA tv", "YouTube")))
        val tiles = tvSourceTiles(t, listOf("AV", "HDMI1", "HDMI2", "HDMI3", "TV"))
        assertEquals(listOf("HDMI1", "HDMI2", "HDMI3", "TV"), tiles.map { it.label })
        assertEquals("VIDAA tv", tiles.last().source)
        assertTrue("TV" in tiles.last().current)
        val plain = tvSourceTiles(tv("on"), listOf("HDMI1", "TV"))
        assertEquals("TV", plain.last().source)
    }

    private val hisenseTv = tv("on", "device_class" to "tv", "source" to "HDMI1", "source_list" to JSONArray(listOf("AV", "HDMI1", "HDMI2", "HDMI3", "TV")), id = "media_player.hisense", name = "Master Bedroom TV")
    private val googleTv = tv("on", id = "media_player.google_tv", name = "Master bedroom TV")

    @Test fun aSetupNameAndIconReplaceTheTvsOwn() {
        val setup = TvSetup(inputs = mapOf("HDMI1" to TvInputSetup(name = "Xbox", icon = "si:xbox"), "AV" to TvInputSetup(hidden = false, name = "Old box")))
        val tiles = tvSourceTiles(hisenseTv, listOf("AV", "HDMI1", "HDMI2"), setup)
        assertEquals(listOf("Old box", "Xbox", "HDMI2"), tiles.map { it.label })
        assertEquals("si:xbox", tiles[1].icon)
    }

    @Test fun anInputSetToHiddenLeavesTheTiles() {
        val setup = TvSetup(inputs = mapOf("HDMI3" to TvInputSetup(hidden = true)))
        assertEquals(listOf("HDMI1", "HDMI2"), tvSourceTiles(hisenseTv, listOf("HDMI1", "HDMI2", "HDMI3"), setup).map { it.label })
    }

    @Test fun theDeviceOnAnInputDecidesWhatIsOnScreen() {
        val xbox = TvSetup(inputs = mapOf("HDMI1" to TvInputSetup(device = "Xbox")))
        assertFalse(onStreamer(tvUnits(listOf(googleTv, hisenseTv), registry, emptyMap(), mapOf("media_player.hisense" to xbox))[0]))
        assertEquals(TvMode.Xbox, unitMode(tvUnits(listOf(googleTv, hisenseTv), registry, emptyMap(), mapOf("media_player.hisense" to xbox))[0], registry))
        val streamer = TvSetup(inputs = mapOf("HDMI1" to TvInputSetup(device = "Google TV Streamer")))
        assertTrue(onStreamer(tvUnits(listOf(googleTv, hisenseTv), registry, emptyMap(), mapOf("media_player.hisense" to streamer))[0]))
    }

    @Test fun aChosenStreamerBeatsTheNameAndNoneLeavesItAlone() {
        val other = tv("on", id = "media_player.other_streamer", name = "Somewhere else")
        val chosen = tvUnits(listOf(googleTv, other, hisenseTv), registry, mapOf(other.entityId to other), mapOf("media_player.hisense" to TvSetup(streamer = "media_player.other_streamer")))
        assertEquals("media_player.other_streamer", chosen.first { it.tv.entityId == "media_player.hisense" }.streamer?.entityId)
        val none = tvUnits(listOf(googleTv, hisenseTv), registry, emptyMap(), mapOf("media_player.hisense" to TvSetup(streamer = NO_STREAMER)))
        assertNull(none.first { it.tv.entityId == "media_player.hisense" }.streamer)
        assertEquals(2, none.size)
    }

    @Test fun theQuickAppsAreTheOnesPickedElseTheUsualFour() {
        assertEquals(listOf("BBC iPlayer", "Plex"), tvApps(tv(), TvMode.Streamer, TvSetup(apps = listOf("bbciplayer", "plex"))).map { it.name })
        assertEquals(4, tvApps(tv(), TvMode.Streamer, TvSetup()).size)
    }

    @Test fun devicesAreFoundByTypingAndNameTheInputOnlyWhenItIsPlain() {
        assertEquals(listOf("Sky Q", "Sky Glass"), tvDevicesMatching("sky").map { it.name })
        assertTrue(tvDevice("xbox")!!.name == "Xbox" && !tvDevice("Xbox")!!.streamer && tvDevice("Roku")!!.streamer)
        val xbox = tvDevice("Xbox")!!
        assertEquals("Xbox", inputNameForDevice("HDMI1", "HDMI1", xbox))
        assertEquals("Lounge box", inputNameForDevice("Lounge box", "HDMI1", xbox))
    }

    @Test fun theAppsToPickFromAreWhatTheTvSaysIsInstalled() {
        val lg = tv("off", "source_list" to org.json.JSONArray(listOf("HDMI 1", "Live TV", "Apps", "Home Dashboard", "Netflix", "Explore Freeview Play", "Tubi: Free Movies & TV", "BBC Sounds")))
        val names = tvInstalledApps(lg).map { it.name }
        assertEquals(listOf("BBC Sounds", "Explore Freeview Play", "Netflix", "Tubi: Free Movies & TV"), names)
        // An app the catalogue knows by name keeps its key; one it does not is kept by the TV's own name, with the nearest logo.
        assertEquals("netflix", tvInstalledApps(lg).first { it.name == "Netflix" }.key)
        val freeview = tvInstalledApps(lg).first { it.name.startsWith("Explore") }
        assertEquals("src:Explore Freeview Play", freeview.key)
        assertEquals(tvAppDef("freeview")!!.icon, freeview.icon)
        // A saved TV-named app is opened on an LG by that name; a TV that lists no apps gives an empty list (the usual list is used).
        assertEquals(listOf("Explore Freeview Play"), tvApps(lg, TvMode.Lg, TvSetup(apps = listOf("src:Explore Freeview Play"))).map { it.name })
        assertTrue(tvInstalledApps(tv()).isEmpty())
    }

    @Test fun anXboxRemoteIsFoundByItsConsoleName() {
        fun remote(id: String, name: String) = id to EntityState(id, "on", org.json.JSONObject().put("friendly_name", name))
        val withXsx = mapOf(remote("remote.google_tv_streamer", "Master bedroom TV"), remote("remote.hayleys_bedroom_xitol_j45per_xsx", "XITOL-J45PER-XSX"))
        assertEquals("remote.hayleys_bedroom_xitol_j45per_xsx", com.churchdrive.app.ui.xboxRemote(withXsx))
        assertEquals("remote.xbox_one", com.churchdrive.app.ui.xboxRemote(mapOf(remote("remote.xbox_one", "Xbox One"))))
        assertNull(com.churchdrive.app.ui.xboxRemote(mapOf(remote("remote.google_tv_streamer", "Master bedroom TV"))))
    }

    @Test fun noQuickAppsShowWhileTheTvIsOnTheXbox() {
        val tv = EntityState("media_player.tv", "on", org.json.JSONObject())
        assertEquals(true, tvApps(tv, TvMode.Tv).isNotEmpty())
        assertEquals(true, tvApps(tv, TvMode.Streamer).isNotEmpty())
        assertEquals(true, tvApps(tv, TvMode.Xbox).isEmpty())
    }

    @Test fun anOffTvListsItsInputsAndStartsTheDeviceOnEachWhenItHasOne() {
        val setup = TvSetup(inputs = mapOf(
            "HDMI1" to TvInputSetup(name = "Xbox", device = "Xbox"),
            "HDMI2" to TvInputSetup(name = "Google TV", device = "Google TV Streamer"),
            "HDMI3" to TvInputSetup(),
            "HDMI4" to TvInputSetup(device = "Xbox", hidden = true),
            "AV" to TvInputSetup(device = NO_DEVICE),
        ))
        val tiles = tvOffTiles(setup, "media_player.google_tv", "remote.xsx")
        assertEquals(listOf("Xbox", "Google TV", "HDMI3", "AV"), tiles.map { it.label })
        assertEquals("remote" to "remote.xsx", tiles[0].domain to tiles[0].entityId)
        assertEquals("media_player" to "media_player.google_tv", tiles[1].domain to tiles[1].entityId)
        assertEquals("HDMI2", tiles[1].input)
        // An input with nothing to start still shows: the TV is turned on and the input picked.
        assertEquals("" to "", tiles[2].domain to tiles[2].entityId)
        // No Xbox in Home Assistant, or no streamer joined: the tile stays and just turns the TV on to that input.
        assertEquals("", tvOffTiles(setup, "media_player.google_tv", null)[0].entityId)
        assertEquals("", tvOffTiles(setup, null, "remote.xsx")[1].entityId)
        assertEquals(true, tvOffTiles(null, "media_player.google_tv", "remote.xsx").isEmpty())
    }

    @Test fun anOffTvOffersWhatTheHouseSawItOfferWhileItWasOn() {
        // A Hisense: the inputs and its own names for them (HDMI1 is "XBOX"), with apps in the same list.
        val setup = TvSetup(seen = listOf("TV", "HDMI1", "HDMI2", "Netflix", "YouTube"), seenLabels = mapOf("HDMI1" to "XBOX", "HDMI2" to "Master bedroom"))
        val tiles = tvOffTiles(setup, "media_player.google_tv", "remote.xsx")
        assertEquals(listOf("TV", "XBOX", "Master bedroom"), tiles.map { it.label })
        // Its name says what is on an input: the Xbox is started by its remote, the others turn the TV on to that input.
        assertEquals("remote" to "remote.xsx", tiles[1].domain to tiles[1].entityId)
        assertEquals("HDMI1", tiles[1].input)
        assertEquals("", tiles[0].entityId)
        assertEquals("", tiles[2].entityId)
        // What a person set up on an input wins, and a hidden one is left out.
        val edited = setup.copy(inputs = mapOf("HDMI2" to TvInputSetup(name = "Google TV", device = "Google TV Streamer"), "TV" to TvInputSetup(hidden = true)))
        val again = tvOffTiles(edited, "media_player.google_tv", "remote.xsx")
        assertEquals(listOf("XBOX", "Google TV"), again.map { it.label })
        assertEquals("media_player.google_tv", again[1].entityId)
    }

    @Test fun theTvTileIsCurrentWhileTheTvRunsOneOfItsOwnApps() {
        fun tv(source: String) = EntityState("media_player.tv", "on", org.json.JSONObject().put("source", source).put("source_list", org.json.JSONArray(listOf("AV", "HDMI1", "HDMI2", "HDMI3", "TV", "Netflix", "YouTube", "VIDAA tv"))))
        val inputs = listOf("AV", "HDMI1", "HDMI2", "HDMI3", "TV")
        fun selected(source: String) = tvSourceTiles(tv(source), inputs).filter { it.isCurrent(source, inputs) }.map { it.label }
        assertEquals(listOf("TV"), selected("YouTube"))
        assertEquals(listOf("TV"), selected("TV"))
        assertEquals(listOf("HDMI3"), selected("HDMI3"))
    }

    @Test fun anLgAppIsCurrentByItsSourceNameEvenWhenTheAppIdIsAPackage() {
        val lg = EntityState("media_player.lg", "playing", org.json.JSONObject().put("app_id", "bbc.iplayer.3.0").put("source", "BBC iPlayer"))
        assertEquals(true, tvAppIsCurrent(TvApp("BBC iPlayer", "si:bbciplayer", "uk.co.bbc.iplayer"), lg))
        assertEquals(false, tvAppIsCurrent(TvApp("YouTube", "si:youtube", "com.google.android.youtube.tv"), lg))
        val android = EntityState("media_player.gtv", "playing", org.json.JSONObject().put("app_id", "com.netflix.ninja"))
        assertEquals(true, tvAppIsCurrent(TvApp("Netflix", "si:netflix", "com.netflix.ninja"), android))
    }

    @Test fun aTvStuckOnPlainTvShowsTheXboxWhenTheXboxIsOn() {
        val labels = JSONObject().put("HDMI1", "XBOX")
        val plain = tv("on", "device_class" to "tv", "source" to "TV", "custom_labels" to labels, id = "media_player.hisense", name = "Master Bedroom TV")
        val xboxOn = EntityState("remote.bedroom_xsx", "on", JSONObject().put("friendly_name", "Master Bedroom Xbox"))
        val entities = mapOf(xboxOn.entityId to xboxOn)
        assertEquals("HDMI1", withXboxSource(plain, null, entities).str("source"))
        // The setup's own Xbox input beats the TV's labels.
        assertEquals("HDMI3", withXboxSource(plain, TvSetup(inputs = mapOf("HDMI3" to TvInputSetup(device = "Xbox"))), entities).str("source"))
        // The Xbox off, or the TV on a real HDMI input, or the TV off: trusted as reported.
        assertEquals("TV", withXboxSource(plain, null, mapOf(xboxOn.entityId to xboxOn.copy(state = "off"))).str("source"))
        assertEquals("HDMI2", withXboxSource(tv("on", "source" to "HDMI2", "custom_labels" to labels), null, entities).str("source"))
        assertEquals("TV", withXboxSource(tv("off", "source" to "TV", "custom_labels" to labels), null, entities).str("source"))
        // No input is known to be the Xbox's: nothing to guess.
        assertEquals("TV", withXboxSource(tv("on", "source" to "TV"), null, entities).str("source"))
    }
}
