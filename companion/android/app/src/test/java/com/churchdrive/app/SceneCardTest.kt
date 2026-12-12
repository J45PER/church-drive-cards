package com.churchdrive.app

import com.churchdrive.app.ui.AssistantCard
import com.churchdrive.app.ui.DoneMotion
import com.churchdrive.app.ui.RichDone
import com.churchdrive.app.ui.RichMotion
import com.churchdrive.app.ui.SceneCards
import com.churchdrive.app.ui.SceneMotion
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneCardTest {
    @Test fun aSceneCardIsADoneCardWithASceneKey() {
        assertTrue(SceneCards.isScene(AssistantCard("done", JSONObject("""{"name":"Cyber Fidelity","scene_key":"cyber_fidelity"}"""))))
        assertFalse(SceneCards.isScene(AssistantCard("done", JSONObject("""{"name":"Bright"}"""))))
        assertFalse(SceneCards.isScene(AssistantCard("weather", JSONObject("""{"scene_key":"x"}"""))))
    }

    @Test fun theSceneMotionRunsInTheSignedOffOrder() {
        assertEquals(SceneMotion.MORPH_MS + SceneMotion.POP_AT + SceneMotion.POP_MS, SceneMotion.TOTAL_MS)
        val morphed = SceneMotion.MORPH_MS.toFloat()
        assertEquals(0f, SceneMotion.shrink(morphed), 0f)          // the bulb has arrived but not started to shrink
        assertEquals(1f, SceneMotion.shrink(morphed + SceneMotion.SHRINK_AT + SceneMotion.SHRINK_MS), 0f)
        // The rays and the badge only pop in once the shrink has finished.
        assertEquals(0f, SceneMotion.pop(morphed + SceneMotion.POP_AT - 1f), 0f)
        assertTrue(SceneMotion.SHRINK_AT + SceneMotion.SHRINK_MS <= SceneMotion.POP_AT)
        assertEquals(1f, SceneMotion.pop(SceneMotion.TOTAL_MS.toFloat()), 0f)
    }

    @Test fun theLightsAndPadlockAreFoundByTheirIcons() {
        assertEquals(RichDone.LightOn, RichDone.of(DoneMotion.Swap("cd:bulb-off", "cd:bulb-lit", 1100)))
        assertEquals(RichDone.LightOff, RichDone.of(DoneMotion.Swap("cd:bulb-lit", "cd:bulb-off", 900)))
        assertEquals(RichDone.Lock, RichDone.of(DoneMotion.Swap("cd:lock-open", "cd:lock", 1100)))
        assertEquals(RichDone.Unlock, RichDone.of(DoneMotion.Swap("cd:lock", "cd:lock-open", 1100)))
        assertNull(RichDone.of(DoneMotion.Swap("cd:fan", "cd:fan-off", 450)))
    }

    @Test fun theMovesStartAndEndWhereTheIconsDo() {
        assertEquals(0f, RichMotion.lightOn(0f).rays, 0.001f); assertEquals(1f, RichMotion.lightOn(1f).rays, 0.001f)
        assertEquals(1f, RichMotion.lightOn(0f).hole, 0.001f); assertEquals(0f, RichMotion.lightOn(1f).hole, 0.001f)
        assertEquals(1f, RichMotion.lightOff(0f).rays, 0.001f); assertEquals(0f, RichMotion.lightOff(1f).rays, 0.001f)
        assertEquals(RichMotion.LIFT, RichMotion.lockLift(0f), 0.001f)   // open: the shackle is lifted
        assertEquals(0f, RichMotion.lockLift(1f), 0.001f)               // shut: it sits down on the base
    }
}
