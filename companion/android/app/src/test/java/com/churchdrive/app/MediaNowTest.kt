package com.churchdrive.app

import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ui.appLabel
import com.churchdrive.app.ui.clockText
import com.churchdrive.app.ui.computerIds
import com.churchdrive.app.ui.computerLine
import com.churchdrive.app.ui.mediaPlayers
import com.churchdrive.app.ui.mediaPositionSeconds
import com.churchdrive.app.ui.nowSubtitle
import com.churchdrive.app.ui.nowTitle
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaNowTest {
    private fun e(id: String, state: String, vararg attrs: Pair<String, Any>, changed: String? = null) =
        EntityState(id, state, JSONObject().also { o -> attrs.forEach { o.put(it.first, it.second) } }, changed)

    @Test
    fun appPackagesAreNamedForPeople() {
        assertEquals("YouTube", appLabel("com.google.android.youtube.tv"))
        assertEquals("Netflix", appLabel("com.netflix.ninja"))
        assertEquals("BBC iPlayer", appLabel("uk.co.bbc.iplayer"))
        assertEquals("Spotify", appLabel("Spotify"))
        assertEquals("Mything", appLabel("com.example.mything"))
        assertEquals("", appLabel(null))
    }

    @Test
    fun aGoogleTvThatOnlyNamesTheAppHeadlinesTheApp() {
        val tv = e("media_player.tv", "on", "app_id" to "com.google.android.youtube.tv", "app_name" to "com.google.android.youtube.tv", "friendly_name" to "Master bedroom TV")
        assertEquals("YouTube", nowTitle(tv))
        assertEquals("Open on Master bedroom TV", nowSubtitle(tv))
    }

    @Test
    fun aPlayerThatGivesATitleHeadlinesTheTitleAndNamesTheAppUnderIt() {
        val cast = e("media_player.tv", "playing", "media_title" to "Cake Week", "media_series_title" to "Bake Off", "app_name" to "YouTube")
        assertEquals("Cake Week", nowTitle(cast))
        assertEquals("Bake Off · YouTube", nowSubtitle(cast))
    }

    @Test
    fun thePositionMovesOnWhilePlayingAndStaysWhenPaused() {
        val at = "2026-12-20T01:00:00+00:00"
        val start = java.time.OffsetDateTime.parse(at).toInstant().toEpochMilli()
        val playing = e("media_player.a", "playing", "media_position" to 100, "media_duration" to 600, "media_position_updated_at" to at)
        val paused = e("media_player.a", "paused", "media_position" to 100, "media_duration" to 600, "media_position_updated_at" to at)
        assertEquals(130.0, mediaPositionSeconds(playing, start + 30_000)!!, 0.01)
        assertEquals(100.0, mediaPositionSeconds(paused, start + 30_000)!!, 0.01)
        assertEquals(600.0, mediaPositionSeconds(playing, start + 9_000_000)!!, 0.01)
        assertNull(mediaPositionSeconds(e("media_player.a", "playing"), start))
    }

    @Test
    fun clockTextShowsMinutesAndHours() {
        assertEquals("0:09", clockText(9.0))
        assertEquals("7:05", clockText(425.0))
        assertEquals("1:02:09", clockText(3729.0))
    }

    @Test
    fun aComputerIsLeftOutOfMediaAndListedAsAPersonalDevice() {
        val people = e("sensor.church_drive_people", "4", "computers" to JSONArray().put("media_player.xitol_j45per_rb"))
        val all = listOf(
            people, e("media_player.tv", "on", "friendly_name" to "Master bedroom TV"), e("media_player.xitol_j45per_rb", "unavailable", "friendly_name" to "XITOL-J45PER-RB"),
        ).associateBy { it.entityId }
        assertEquals(setOf("media_player.xitol_j45per_rb"), computerIds(all))
        assertEquals(listOf("media_player.tv"), mediaPlayers(JSONObject(), all).map { it.entityId })
    }

    @Test
    fun aComputersLineSaysOnlineOrWhenItWasLastSeen() {
        val now = java.time.OffsetDateTime.parse("2026-12-20T02:00:00+00:00").toInstant().toEpochMilli()
        assertEquals("Online · Battery 80%", computerLine(e("media_player.p", "idle"), 80, now))
        assertEquals("Offline · last seen 2 h ago", computerLine(e("media_player.p", "unavailable", changed = "2026-12-20T00:00:00+00:00"), null, now))
        assertTrue(computerLine(null, null, now).isNotBlank())
    }
}
