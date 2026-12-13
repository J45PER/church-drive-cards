package com.churchdrive.app

import com.churchdrive.app.ui.LiveRules
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class LiveRulesTest {
    private val asset = File("../core/src/main/assets/clive-rules.json").readText()

    @Test
    fun theBuiltInCopyAndTheCompiledDefaultsAgree() {
        val before = listOf(LiveRules.kinds, LiveRules.models, LiveRules.batteryLow, LiveRules.filterCritical, LiveRules.carPlatforms, LiveRules.redAtShare, LiveRules.lightness)
        LiveRules.use(JSONObject(asset))
        assertEquals(before, listOf(LiveRules.kinds, LiveRules.models, LiveRules.batteryLow, LiveRules.filterCritical, LiveRules.carPlatforms, LiveRules.redAtShare, LiveRules.lightness))
    }

    @Test
    fun aFileMissingAFieldKeepsThatValue() {
        LiveRules.use(JSONObject("""{"device_health":{"battery":{"low":50}}}"""))
        assertEquals(50, LiveRules.batteryLow)
        assertEquals(20, LiveRules.batteryCritical)
        LiveRules.use(JSONObject(asset))
        assertEquals(40, LiveRules.batteryLow)
    }

    @Test
    fun aNewModelRuleNeedsNoAppRelease() {
        LiveRules.use(JSONObject("""{"device_icons":{"models":[{"model_has":"hue go","icon":"phu:go"},{"model_has":"hue play","icon":"phu:play"}]}}"""))
        assertEquals("phu:play", com.churchdrive.app.ui.modelIcon("Hue Play bar"))
        LiveRules.use(JSONObject(asset))
        assertEquals(null, com.churchdrive.app.ui.modelIcon("Hue Play bar"))
    }
}
