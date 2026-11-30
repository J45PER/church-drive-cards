package com.churchdrive.app

import com.churchdrive.app.ui.AirerWords
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.airerTone
import com.churchdrive.app.ui.parseAirer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AirerTest {
    private val running = """{"available":true,"plug":true,"state":"on","settings":{"minutes":120,"daily":true,"time":"00:30","ask":"21:00","cheap":true,"limit":1500,"not_heating":true,"dropout":true},
      "run":{"remaining":4320,"minutes":120,"by":"manual","why":"cheap","fraction":0.6},"cooldown":null,
      "next":{"day":"tonight","time":"00:30","minutes":120,"answered":null,"skipped":false},"ask":null,
      "cheap":{"known":true,"on":true,"start":null,"end":"2026-12-01T05:30:00+00:00","rate_p":4.99},
      "power":{"w":1180.0,"a":5.1,"v":231.0,"kwh":null},"trip":null}"""

    @Test fun aRunningAirerIsRead() {
        val s = parseAirer(JSONObject(running))!!
        assertEquals("on", s.state)
        assertEquals(4320, s.run!!.remaining)
        assertEquals(0.6f, s.run!!.fraction, 0.001f)
        assertEquals(1500, s.limit)
        assertEquals(1180.0, s.watts!!, 0.0)
        assertNull(s.kwh)
        assertTrue(s.cheap.on == true)
        assertEquals(4.99, s.cheap.ratePence!!, 0.0)
        assertEquals("tonight", s.next!!.day)
        assertNull(s.next!!.answered)
    }

    @Test fun theEveningQuestionAndATripAreRead() {
        val j = JSONObject(running).put("ask", JSONObject("""{"for":"x","time":"00:30","minutes":[60,120,180]}""")).put("trip", JSONObject("""{"kind":"overpower","title":"Switched off","text":"It drew 1700 W."}"""))
        val s = parseAirer(j)!!
        assertEquals(listOf(60, 120, 180), s.pending!!.minutes)
        assertEquals("overpower", s.trip!!.kind)
    }

    @Test fun nothingFromTheHouseIsNothing() {
        assertNull(parseAirer(null))
        assertNull(parseAirer(JSONObject("{}")))
    }

    @Test fun theColourFollowsTheState() {
        assertEquals(Tone.Heating, airerTone("on"))
        assertEquals(Tone.Night, airerTone("cooling"))
        assertEquals(Tone.Cooling, airerTone("off"))
        assertEquals(Tone.Cooling, airerTone("unavailable"))
    }

    @Test fun theWords() {
        assertEquals("2 h", AirerWords.hours(120))
        assertEquals("90 min", AirerWords.hours(90))
        assertEquals("1 h 12 min", AirerWords.left(4320))
        assertEquals("24 min", AirerWords.left(1440))
        assertEquals("40 s", AirerWords.left(40))
        assertEquals("26.57p", AirerWords.pence(26.57))
        assertEquals("7p", AirerWords.pence(7.0))
        assertEquals("00:30", AirerWords.clock("2026-12-01T00:30:00+00:00"))
        assertNull(AirerWords.clock(null))
        assertFalse(AirerWords.pence(null).isEmpty())
        assertNotNull(AirerWords.clock("2026-12-01T05:30:00+00:00"))
    }
}
