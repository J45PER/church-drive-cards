package com.churchdrive.app

import com.churchdrive.app.ui.TourFacts
import com.churchdrive.app.ui.TourTarget
import com.churchdrive.app.ui.shoppingTourSteps
import com.churchdrive.app.ui.tourNextLabel
import com.churchdrive.app.ui.tourStepDone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingTourTest {
    @Test
    fun anEmptyListSkipsTickingAndSuggestions() {
        val steps = shoppingTourSteps(TourFacts(hasItems = false, hasSuggestions = false))
        assertEquals(listOf(TourTarget.ShoppingTab, TourTarget.AddItem, TourTarget.Camera, TourTarget.CameraDemo, TourTarget.NewTrip), steps.map { it.target })
    }

    @Test
    fun aFullPageHasEveryStepInOrder() {
        val steps = shoppingTourSteps(TourFacts(hasItems = true, hasSuggestions = true))
        assertEquals(listOf(TourTarget.ShoppingTab, TourTarget.AddItem, TourTarget.FirstItem, TourTarget.Suggestions, TourTarget.Camera, TourTarget.CameraDemo, TourTarget.NewTrip), steps.map { it.target })
    }

    @Test
    fun theFirstTwoStepsMoveOnWhenThePersonDoesThem() {
        val steps = shoppingTourSteps(TourFacts(true, false))
        val open = steps[0]
        val add = steps[1]
        assertFalse(tourStepDone(open, onShoppingTab = false, itemsNow = 0, itemsAtStart = 0))
        assertTrue(tourStepDone(open, onShoppingTab = true, itemsNow = 0, itemsAtStart = 0))
        assertFalse(tourStepDone(add, onShoppingTab = true, itemsNow = 2, itemsAtStart = 2))
        assertTrue(tourStepDone(add, onShoppingTab = true, itemsNow = 3, itemsAtStart = 2))
        // The other steps wait for Next.
        assertFalse(tourStepDone(steps[2], onShoppingTab = true, itemsNow = 9, itemsAtStart = 0))
    }

    @Test
    fun onlyTheCameraPictureIsAPretendPage() {
        val steps = shoppingTourSteps(TourFacts(true, true))
        assertEquals(listOf(TourTarget.CameraDemo), steps.filter { it.demo }.map { it.target })
    }

    @Test
    fun theLastStepSaysDone() {
        assertEquals("Next", tourNextLabel(0, 3))
        assertEquals("Done", tourNextLabel(2, 3))
    }
}
