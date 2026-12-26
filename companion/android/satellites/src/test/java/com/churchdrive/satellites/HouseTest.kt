package com.churchdrive.satellites

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HouseTest {
    private fun device(id: String, area: String?) = Device(DeviceKind.Satellite, id, id, area, true, null, null, null, null, null, null, "")

    private val house = House(
        areas = listOf(HouseArea("kitchen", "Kitchen", null, null), HouseArea("cloakroom", "Cloakroom", null, "Ground Floor"), HouseArea("garden", "Garden", null, null)),
        floors = listOf(HouseFloor("Ground Floor", "cd:floor-0", setOf("kitchen")), HouseFloor("Middle Floor", "cd:floor-1", setOf("middle")), HouseFloor("Top Floor", "cd:floor-2", setOf("office"))),
    )

    @Test fun groupsByTheLightingPagesFloorsInItsOrder() {
        val groups = Devices.byFloor(listOf(device("c", "office"), device("a", "kitchen"), device("b", "cloakroom")), house)
        assertEquals(listOf("Ground Floor", "Top Floor"), groups.map { it.title })
        // A room the Lighting page doesn't list goes on the floor Home Assistant has it on.
        assertEquals(listOf("a", "b"), groups[0].devices.map { it.id })
    }

    @Test fun aDeviceWithNoFloorComesLast() {
        val groups = Devices.byFloor(listOf(device("g", "garden"), device("n", null), device("a", "kitchen")), house)
        assertEquals(listOf("Ground Floor", "Elsewhere"), groups.map { it.title })
        assertEquals(listOf("g", "n"), groups[1].devices.map { it.id })
    }

    @Test fun readsTheHousesDevices() {
        val list = HaDevice.parse(JSONObject("""{"devices":[{"kind":"room","id":"clive_panel","name":"Office panel","area_id":"office","online":true,"version":"1.0.0","signal":-61,"ip":null,"uptime":90,"temperature":null,"update":{"entity_id":"update.p","available":true,"latest":"1.1.0"},"restart":"button.p"},{"kind":"toaster","id":"x"}]}"""))!!
        val d = list.single()
        assertEquals(-61, d.signal)
        assertNull(d.ip)
        assertNull(d.temperature)
        assertEquals("update.p", d.update!!.entity)
        assertEquals("button.p", d.restart)
        assertNull(HaDevice.parse(null))
    }

    @Test fun readsTheRoomsAndTheirFloors() {
        val areas = House.areas(
            JSONArray("""[{"area_id":"office","name":"Office","icon":null,"floor_id":"top"}]"""),
            JSONArray("""[{"floor_id":"top","name":"Top Floor"}]"""),
        )!!
        assertEquals(HouseArea("office", "Office", null, "Top Floor"), areas.single())
        assertNull(House.areas(null, null))
    }
}
