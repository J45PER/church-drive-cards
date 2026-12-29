package com.churchdrive.satellites

import com.churchdrive.app.ui.RoomCard
import com.churchdrive.app.ui.RoomOffer
import com.churchdrive.app.ui.RoomPanelsData
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoomPanelsDataTest {
    private val slider = RoomCard("slider", "Desk", listOf("light.a"))
    private val airer = RoomCard("airer")

    @Test
    fun aSliderTakesOneRowAndACardTwo() {
        assertEquals(listOf(listOf(slider, slider, airer)), RoomPanelsData.pages(listOf(slider, slider, airer)))
        assertEquals(listOf(listOf(slider, slider, slider), listOf(airer)), RoomPanelsData.pages(listOf(slider, slider, slider, airer)))
    }

    @Test
    fun movingPastAnEndDoesNothing() {
        assertEquals(listOf(airer, slider), RoomPanelsData.move(listOf(slider, airer), 1, -1))
        assertEquals(listOf(slider, airer), RoomPanelsData.move(listOf(slider, airer), 0, -1))
    }

    @Test
    fun aRoomHasOneToNineScenes() {
        val nine = (1..9).map { "s$it" }
        assertEquals(nine, RoomPanelsData.toggleScene(nine, "more"))
        assertEquals(listOf("a"), RoomPanelsData.toggleScene(listOf("a"), "a"))
        assertEquals(listOf("a", "b"), RoomPanelsData.toggleScene(listOf("a"), "b"))
    }

    @Test
    fun theHouseAnswerIsRead() {
        val list = RoomPanelsData.parse(
            JSONObject(
                """{"panels":[{"panel":"office","name":"Office panel","area":"office","colour":"Teal","items":[{"type":"slider","name":"Desk","lights":["light.a"]},{"type":"airer"}],
                "screen":{"brightness":40},"alerts":{"cold":false},"scenes":["relax"]}],"colours":[{"name":"Teal","hex":"#14B8A6","builtin":true}]}""",
            ),
        )!!
        val p = list.panels.single()
        assertEquals(listOf(slider, airer), p.items)
        assertEquals(40, p.brightness)
        assertEquals(false, p.alerts["cold"])
        val json = RoomPanelsData.cardJson(slider)
        assertEquals(listOf("slider", "Desk", "light.a"), listOf(json.getString("type"), json.getString("name"), json.getJSONArray("lights").getString(0)))
        assertNull(RoomPanelsData.parse(null))
    }

    @Test
    fun addedEntities() {
        assertEquals(listOf(RoomCard("slider", "Desk", listOf("light.a", "light.b")), RoomCard("airer")), RoomPanelsData.added(listOf("light.a", "light.b"), " Desk ", true))
        assertEquals(listOf(RoomCard("slider", "Lights", listOf("light.a"))), RoomPanelsData.added(listOf("light.a"), "", false))
        assertEquals(emptyList<RoomCard>(), RoomPanelsData.added(emptyList(), "x", false))
    }

    @Test
    fun deviceLinesTakeOneRowAndAddEntitiesListsByType() {
        val hub = RoomCard("device", "Hue Bridge", entity = "abc", icon = "hue", group = "Device health")
        val heat = RoomCard("climate", "Upstairs", entity = "climate.upstairs", group = "Climate")
        assertEquals(1, RoomPanelsData.rows(hub))
        assertEquals("phu:hue-only", RoomPanelsData.icon(hub))
        assertEquals(listOf("Lights", "Climate", "Device health"), RoomPanelsData.groups(RoomOffer(listOf("light.a" to "A"), listOf(hub, heat))))
        assertEquals(true, RoomPanelsData.has(listOf(RoomCard("device", entity = "abc")), hub))
        assertEquals(false, RoomPanelsData.has(listOf(slider), heat))
        assertEquals(listOf(heat, hub), RoomPanelsData.added(emptyList(), "", false, listOf(heat, hub)))
        assertEquals("abc", RoomPanelsData.cardJson(hub).getString("entity"))
    }
}
