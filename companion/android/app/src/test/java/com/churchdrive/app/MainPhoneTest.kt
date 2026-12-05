package com.churchdrive.app

import com.churchdrive.app.ui.mainPhoneState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainPhoneTest {
    private fun answer(me: String, vararg phones: Triple<String, Boolean, Boolean>): JSONObject {
        val list = phones.joinToString(",") { """{"service":"${it.first}","own_app":true,"tracks":${it.second}}""" + "" }
        return JSONObject("""{"me":"$me","people":[{"entity_id":"person.jamie","phones":[$list,{"service":"ha_app","own_app":false,"tracks":false}]}]}""")
    }

    @Test fun thePhoneThatAloneTracksIsTheMainOne() {
        val a = answer("person.jamie", Triple("pixel", true, true), Triple("tablet", false, true))
        assertEquals(true, mainPhoneState(a, "pixel"))
        assertEquals(false, mainPhoneState(a, "tablet"))
    }

    @Test fun twoTrackingPhonesMeansNeitherIsTheMainOne() {
        val a = answer("person.jamie", Triple("pixel", true, true), Triple("tablet", true, true))
        assertEquals(false, mainPhoneState(a, "pixel"))
    }

    @Test fun nothingToChooseWithOnePhoneOrAnUnknownOne() {
        assertNull(mainPhoneState(answer("person.jamie", Triple("pixel", true, true)), "pixel"))
        assertNull(mainPhoneState(answer("person.jamie", Triple("pixel", true, true), Triple("tablet", true, true)), "other"))
        assertNull(mainPhoneState(answer("", Triple("pixel", true, true), Triple("tablet", true, true)), "pixel"))
        assertNull(mainPhoneState(null, "pixel"))
    }
}
