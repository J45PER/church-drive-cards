package com.churchdrive.app

import com.churchdrive.app.ui.LibraryScene
import com.churchdrive.app.ui.sceneSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class SceneManagerTest {
    private fun scene(custom: Boolean, pct: Int?, dynamic: Boolean = false) =
        LibraryScene("k", "Late glow", listOf(0xFFFF8A2B.toInt()), null, null, null, dynamic, custom, pct)

    @Test
    fun theLineUnderASceneShowsItsDefaultBrightness() {
        assertEquals("25%", sceneSummary(scene(true, 25)))
        assertEquals("100% · Animated", sceneSummary(scene(true, 100, true)))
        assertEquals("56% · Built in", sceneSummary(scene(false, 56)))
        assertEquals("Built in", sceneSummary(scene(false, null)))
    }
}
