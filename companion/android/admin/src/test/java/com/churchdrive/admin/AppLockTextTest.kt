package com.churchdrive.admin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTextTest {
    @Test fun aPhoneThatCanCheckHasNothingToSay() = assertEquals("", AppLockText.unavailable(AppLockText.SUCCESS))

    @Test fun noScreenLockSaysHowToFixIt() = assertTrue(AppLockText.unavailable(AppLockText.NONE_ENROLLED).contains("screen lock"))

    @Test fun everyOtherStatusKeepsItLocked() {
        for (code in listOf(AppLockText.NO_HARDWARE, AppLockText.HW_UNAVAILABLE, -1, 15, 99)) {
            assertTrue("status $code", AppLockText.unavailable(code).isNotEmpty())
        }
    }
}
