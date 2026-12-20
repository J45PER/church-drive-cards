package com.churchdrive.app

import com.churchdrive.app.ui.SourceMoves
import com.churchdrive.app.ui.looksLikeInput
import com.churchdrive.app.ui.sourceMovesOf
import com.churchdrive.app.ui.splitSources
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSourcesTest {
    private val tv = listOf("5", "Apple TV", "BBC iPlayer", "HDMI 1", "HDMI 3", "Live TV", "Netflix")

    @Test fun inputsAreFoundByName() {
        val (inputs, apps) = splitSources(tv)
        assertEquals(listOf("HDMI 1", "HDMI 3", "Live TV"), inputs)
        assertTrue("Apple TV" in apps)
    }

    @Test fun appsWithTvInTheNameStayApps() {
        assertFalse(looksLikeInput("Tubi: Free Movies & TV"))
        assertFalse(looksLikeInput("LG Movies & TV"))
        assertTrue(looksLikeInput("TV"))
        assertTrue(looksLikeInput("Antenna TV"))
    }

    @Test fun aMovedSourceStaysMovedWhateverItsName() {
        val (inputs, apps) = splitSources(tv, SourceMoves().with("Apple TV", true).with("HDMI 3", false))
        assertTrue("Apple TV" in inputs)
        assertFalse("HDMI 3" in inputs)
        assertTrue("HDMI 3" in apps)
    }

    @Test fun movesAreReadFromTheHouseAnswer() {
        val answer = JSONObject("""{"media_player.tv":{"inputs":["Apple TV"],"apps":["HDMI 3"]}}""")
        val moves = sourceMovesOf(answer, "media_player.tv")
        assertEquals(setOf("Apple TV"), moves.inputs)
        assertEquals(SourceMoves(), sourceMovesOf(answer, "media_player.other"))
    }
}
