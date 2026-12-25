package com.churchdrive.todo

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** The days (England) the Today button on the Calendar page is dressed up for. */
enum class SpecialDay(val label: String) {
    Christmas("Christmas"), NewYear("New Year"), Easter("Easter"), Halloween("Halloween"), Bonfire("Bonfire Night"), Remembrance("Remembrance Sunday"),
    Valentines("Valentine's Day"), MothersDay("Mother's Day"), FathersDay("Father's Day"), Pancake("Pancake Day"), StGeorge("St George's Day"),
}

/** Easter Sunday of a year (the Gregorian "computus" of Meeus, Jones and Butcher). */
fun easterSunday(year: Int): LocalDate {
    val a = year % 19
    val b = year / 100
    val c = year % 100
    val d = b / 4
    val e = b % 4
    val f = (b + 8) / 25
    val g = (b - f + 1) / 3
    val h = (19 * a + b - d - g + 15) % 30
    val i = c / 4
    val k = c % 4
    val l = (32 + 2 * e + 2 * i - h - k) % 7
    val m = (a + 11 * h + 22 * l) / 451
    val month = (h + l - 7 * m + 114) / 31
    val day = (h + l - 7 * m + 114) % 31 + 1
    return LocalDate.of(year, month, day)
}

/**
 * The special day [date] is, if any: Christmas Eve and Day, New Year's Eve and Day, the Saturday and Sunday of Easter (Jamie, 2026-12-25: "the day itself plus the eve"),
 * and just the day for the rest. Mother's Day is the fourth Sunday of Lent (three weeks before Easter), Pancake Day is Shrove Tuesday (47 days before Easter),
 * Father's Day the third Sunday of June, Remembrance Sunday the second Sunday of November.
 */
fun specialDayOn(date: LocalDate): SpecialDay? {
    val md = date.monthValue * 100 + date.dayOfMonth
    val easter = easterSunday(date.year)
    return when {
        md == 1224 || md == 1225 -> SpecialDay.Christmas
        md == 1231 || md == 101 -> SpecialDay.NewYear
        date == easter || date == easter.minusDays(1) -> SpecialDay.Easter
        date == easter.minusDays(47) -> SpecialDay.Pancake
        date == easter.minusDays(21) -> SpecialDay.MothersDay
        md == 214 -> SpecialDay.Valentines
        md == 423 -> SpecialDay.StGeorge
        md == 1031 -> SpecialDay.Halloween
        md == 1105 -> SpecialDay.Bonfire
        date == date.withMonth(6).with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.SUNDAY)) -> SpecialDay.FathersDay
        date == date.withMonth(11).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.SUNDAY)) -> SpecialDay.Remembrance
        else -> null
    }
}
