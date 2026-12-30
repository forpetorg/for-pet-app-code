package com.forpet.app

import com.forpet.app.data.model.Booking
import com.forpet.app.data.model.BookingStatus
import com.forpet.app.ui.components.newlyConfirmed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConfirmationMotionTest {
    private val visit = Booking(id = "visit", status = BookingStatus.CONFIRMED)

    @Test fun celebrateOnlyAfterApprovalOfTheSameRequest() {
        assertEquals(visit, newlyConfirmed(listOf(visit), mapOf("visit" to BookingStatus.WAITING)))
        assertNull(newlyConfirmed(listOf(visit), mapOf("another" to BookingStatus.WAITING)))
    }

    @Test fun skipHistoryAndRepeatedSnapshots() {
        assertNull(newlyConfirmed(listOf(visit), emptyMap()))
        assertNull(newlyConfirmed(listOf(visit), mapOf("visit" to BookingStatus.CONFIRMED)))
    }

    @Test fun neverCelebratePendingOrUnsuccessfulRequests() {
        for (status in BookingStatus.entries.filterNot { it == BookingStatus.CONFIRMED }) {
            assertNull(newlyConfirmed(listOf(visit.copy(status = status)), mapOf("visit" to BookingStatus.WAITING)))
        }
    }
}
