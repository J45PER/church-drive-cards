package com.churchdrive.app

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ui.SkipStyle
import com.churchdrive.app.ui.Timeline
import com.churchdrive.app.ui.TvKey
import com.churchdrive.app.ui.TvMode
import com.churchdrive.app.ui.canDictate
import com.churchdrive.app.ui.canType
import com.churchdrive.app.ui.TvPad
import com.churchdrive.app.ui.showNumbers
import com.churchdrive.app.ui.sideKeys
import com.churchdrive.app.ui.skipStyle
import com.churchdrive.app.ui.timelineOf
import com.churchdrive.app.ui.tvApps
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
}
