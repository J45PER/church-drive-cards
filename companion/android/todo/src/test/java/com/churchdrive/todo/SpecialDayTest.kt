package com.churchdrive.todo

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpecialDayTest {
    private fun on(y: Int, m: Int, d: Int) = specialDayOn(LocalDate.of(y, m, d))

    @Test fun easterSundayIsRight() {
        assertEquals(LocalDate.of(2026, 4, 5), easterSunday(2026))
        assertEquals(LocalDate.of(2027, 3, 28), easterSunday(2027))
        assertEquals(LocalDate.of(2025, 4, 20), easterSunday(2025))
        assertEquals(LocalDate.of(2024, 3, 31), easterSunday(2024))
    }

    @Test fun theDayAndTheEve() {
        assertEquals(SpecialDay.Christmas, on(2026, 12, 24)); assertEquals(SpecialDay.Christmas, on(2026, 12, 25)); assertNull(on(2026, 12, 26))
        assertEquals(SpecialDay.NewYear, on(2026, 12, 31)); assertEquals(SpecialDay.NewYear, on(2027, 1, 1)); assertNull(on(2027, 1, 2))
        assertEquals(SpecialDay.Easter, on(2026, 4, 4)); assertEquals(SpecialDay.Easter, on(2026, 4, 5)); assertNull(on(2026, 4, 6)); assertNull(on(2026, 4, 3))
    }

    @Test fun datesThatMove() {
        assertEquals(SpecialDay.Pancake, on(2026, 2, 17))      // Shrove Tuesday
        assertEquals(SpecialDay.MothersDay, on(2026, 3, 15))    // 4th Sunday of Lent
        assertEquals(SpecialDay.FathersDay, on(2026, 6, 21))    // 3rd Sunday of June
        assertEquals(SpecialDay.Remembrance, on(2026, 11, 8))   // 2nd Sunday of November
        assertNull(on(2026, 6, 14)); assertNull(on(2026, 11, 15))
    }

    @Test fun fixedDates() {
        assertEquals(SpecialDay.Valentines, on(2026, 2, 14)); assertEquals(SpecialDay.StGeorge, on(2026, 4, 23))
        assertEquals(SpecialDay.Halloween, on(2026, 10, 31)); assertEquals(SpecialDay.Bonfire, on(2026, 11, 5))
        assertNull(on(2026, 7, 9))
    }
}
