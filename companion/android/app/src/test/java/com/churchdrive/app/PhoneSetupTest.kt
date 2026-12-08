package com.churchdrive.app

import com.churchdrive.app.house.PhoneSetup
import com.churchdrive.app.house.SetupState
import com.churchdrive.app.house.SetupStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneSetupTest {
    private val allGood = SetupState(
        notifyOn = true, canNotify = true, locationOn = true, canLocate = true, precise = true, always = true, batteryFree = true,
    )

    @Test fun aPhoneSetUpProperlyHasNothingMissing() {
        assertTrue(PhoneSetup.missing(allGood).isEmpty())
    }

    @Test fun aSamsungPhoneIsAskedAboutItsSleepingAppsUntilThePersonSaysDone() {
        // Other phones are never asked; a Samsung is, once, and the app cannot see the answer, so it is the person's word.
        assertTrue(PhoneSetup.missing(allGood).isEmpty())
        assertEquals(listOf(SetupStep.SamsungSleep), PhoneSetup.missing(allGood.copy(samsung = true)))
        assertTrue(PhoneSetup.missing(allGood.copy(samsung = true, samsungDone = true)).isEmpty())
        // It comes after the Android battery setting, and the first press opens Samsung's screen, the second is "done".
        assertEquals(listOf(SetupStep.Battery, SetupStep.SamsungSleep), PhoneSetup.missing(allGood.copy(samsung = true, batteryFree = false)))
        assertEquals("Open battery settings", PhoneSetup.button(SetupStep.SamsungSleep, false))
        assertEquals("I've done it", PhoneSetup.button(SetupStep.SamsungSleep, true))
        assertTrue(PhoneSetup.how(SetupStep.SamsungSleep).contains("Sleeping apps"))
    }

    @Test fun eachSettingIsCheckedOnItsOwn() {
        assertEquals(listOf(SetupStep.Notifications), PhoneSetup.missing(allGood.copy(canNotify = false)))
        assertEquals(listOf(SetupStep.Notifications), PhoneSetup.missing(allGood.copy(notifyOn = false)))
        assertEquals(listOf(SetupStep.Location), PhoneSetup.missing(allGood.copy(locationOn = false)))
        assertEquals(listOf(SetupStep.PreciseLocation), PhoneSetup.missing(allGood.copy(precise = false)))
        assertEquals(listOf(SetupStep.AlwaysLocation), PhoneSetup.missing(allGood.copy(always = false)))
        assertEquals(listOf(SetupStep.Battery), PhoneSetup.missing(allGood.copy(batteryFree = false)))
    }

    @Test fun approximateLocationIsNotEnough() {
        // Android 12 lets the person give "approximate": it counts as location, but not as precise.
        val approximate = allGood.copy(precise = false, always = false)
        assertEquals(listOf(SetupStep.PreciseLocation, SetupStep.AlwaysLocation), PhoneSetup.missing(approximate))
    }

    @Test fun aPhoneWithNothingAllowedIsAskedInOrderLocationBeforeItsRefinements() {
        val none = SetupState(false, false, false, false, false, false, false)
        assertEquals(
            listOf(SetupStep.Notifications, SetupStep.Location, SetupStep.PreciseLocation, SetupStep.AlwaysLocation, SetupStep.Battery),
            PhoneSetup.missing(none),
        )
    }

    @Test fun theQuestionOpensOnceForEachVersionThatFindsSomethingMissing() {
        val missing = listOf(SetupStep.Battery)
        assertTrue(PhoneSetup.dialogDue(null, "0.99.0", missing))
        assertTrue(PhoneSetup.dialogDue("0.98.0", "0.99.0", missing))
        assertFalse(PhoneSetup.dialogDue("0.99.0", "0.99.0", missing))
        assertFalse(PhoneSetup.dialogDue(null, "0.99.0", emptyList()))
    }

    @Test fun aRefusedStepGoesToTheAppsSettingsTheSecondTime() {
        assertFalse(PhoneSetup.needsSettings(0))
        assertTrue(PhoneSetup.needsSettings(1))
        assertEquals("Open settings", PhoneSetup.button(SetupStep.PreciseLocation, true))
        assertEquals("Allow precise", PhoneSetup.button(SetupStep.PreciseLocation, false))
    }

    @Test fun everyStepHasWordsAndAUniqueKey() {
        for (step in SetupStep.entries) {
            assertTrue(PhoneSetup.title(step).isNotBlank())
            assertTrue(PhoneSetup.why(step).isNotBlank())
        }
        assertEquals(SetupStep.entries.size, SetupStep.entries.map { it.key }.toSet().size)
    }

    @Test fun theBannerSaysHowManyNeedFixing() {
        assertEquals("This phone is set up", PhoneSetup.summary(emptyList()))
        assertTrue(PhoneSetup.summary(listOf(SetupStep.Battery)).contains("battery"))
        assertTrue(PhoneSetup.summary(listOf(SetupStep.Battery, SetupStep.Location)).startsWith("2 settings"))
    }

    @Test fun theAppStopsAtTheSetupPageWhileAnythingIsMissingUnlessPutOff() {
        val missing = listOf(SetupStep.AlwaysLocation)
        assertTrue(PhoneSetup.gateDue(missing, snoozedUntil = 0L, nowMs = 1000L))
        assertFalse(PhoneSetup.gateDue(missing, snoozedUntil = 5000L, nowMs = 1000L))
        assertTrue(PhoneSetup.gateDue(missing, snoozedUntil = 5000L, nowMs = 5000L))
        assertFalse(PhoneSetup.gateDue(emptyList(), snoozedUntil = 0L, nowMs = 1000L))
    }

    @Test fun itCanBePutOffThreeTimesThenNoMore() {
        assertEquals(3, PhoneSetup.skipsLeft(0))
        assertEquals(1, PhoneSetup.skipsLeft(2))
        assertEquals(0, PhoneSetup.skipsLeft(3))
        assertEquals(0, PhoneSetup.skipsLeft(9))
        assertEquals(3_600_000L, PhoneSetup.SNOOZE_SHORT_MS)
        assertEquals(8 * 3_600_000L, PhoneSetup.SNOOZE_LONG_MS)
    }

    @Test fun everyStepSaysWhatToTapOnAndroidsOwnScreen() {
        SetupStep.values().forEach { assertTrue(PhoneSetup.how(it).isNotBlank()) }
        assertTrue(PhoneSetup.how(SetupStep.AlwaysLocation).contains("Allow all the time"))
        assertTrue(PhoneSetup.how(SetupStep.PreciseLocation).contains("precise"))
    }
}
