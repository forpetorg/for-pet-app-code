package com.forpet.app

import com.forpet.app.core.cache.OfflinePetCache
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.reminders.PetReminderHelper
import com.forpet.app.core.review.PlayReviewPromptHelper
import com.forpet.app.core.share.ShareCardHelper
import com.forpet.app.data.firebase.BackendClient
import com.forpet.app.data.model.Pet
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicInteger

class GrowthFeaturesTest {

    @Test
    fun backendWarmUp_deduplicatesConcurrentCalls() = runTest {
        BackendClient.resetWarmUpCooldownForTests()
        val calls = AtomicInteger(0)
        val jobs = listOf(
            async {
                BackendClient.warmUp(baseUrlOverride = "https://example.test") {
                    calls.incrementAndGet()
                    delay(150)
                    true
                }
            },
            async {
                BackendClient.warmUp(baseUrlOverride = "https://example.test") {
                    calls.incrementAndGet()
                    delay(150)
                    true
                }
            },
        )
        jobs.awaitAll()
        assertEquals(1, calls.get())
    }

    @Test
    fun reminderTriggerMillis_schedulesSevenDaysBeforeAndOnDueDate() {
        val now = LocalDate.of(2026, 12, 30)
            .atTime(LocalTime.of(8, 0))
            .atZone(Formatters.HYDERABAD_ZONE)
            .toInstant()
            .toEpochMilli()

        val sevenBefore = PetReminderHelper.computeTriggerMillis("2027-01-15", 7L, now)
        val onDue = PetReminderHelper.computeTriggerMillis("2027-01-15", 0L, now)
        assertNotNull(sevenBefore)
        assertNotNull(onDue)
        assertTrue(sevenBefore!! < onDue!!)

        assertNull(PetReminderHelper.computeTriggerMillis("2026-12-20", 0L, now))
        assertNull(PetReminderHelper.computeTriggerMillis("invalid-date", 0L, now))
        assertNull(PetReminderHelper.computeTriggerMillis("", 7L, now))
    }

    @Test
    fun shareCardHelper_buildsCleanQrPayloadAndSafeFilenames() {
        val pet = Pet(
            id = "p1",
            name = "Milo / Jr!",
            type = "Dog",
            breed = "Indie",
            age = "2 yrs",
            allergies = "Chicken",
            microchipNumber = "IN-12345",
            lastVaccineName = "Rabies",
            vaccineDueDate = "2027-05-01",
            emergencyVetName = "Akshaya Pet Clinic",
            emergencyVetPhone = "+91 77997 46969",
        )
        val payload = ShareCardHelper.buildPetQrPayload(pet, "Charan", "+91 98765 43210")
        assertTrue(payload.contains("FORPET ID TAG"))
        assertTrue(payload.contains("Milo / Jr!"))
        assertTrue(payload.contains("Allergies: Chicken"))
        assertTrue(payload.contains("Microchip: IN-12345"))
        assertTrue(payload.contains("Rabies due 2027-05-01"))
        assertEquals("milo_jr", ShareCardHelper.sanitize("Milo / Jr!"))
        assertEquals("pet", ShareCardHelper.sanitize("   "))
    }

    @Test
    fun playReviewPrompt_respectsThresholdCooldownAndRatedFlag() {
        val day = 24L * 60L * 60L * 1000L
        val now = 100L * day

        assertFalse(PlayReviewPromptHelper.shouldShowPrompt(positiveCount = 1, hasRated = false, lastPromptAtMillis = 0L, nowMillis = now))
        assertTrue(PlayReviewPromptHelper.shouldShowPrompt(positiveCount = 2, hasRated = false, lastPromptAtMillis = 0L, nowMillis = now))
        assertFalse(PlayReviewPromptHelper.shouldShowPrompt(positiveCount = 5, hasRated = true, lastPromptAtMillis = 0L, nowMillis = now))
        assertFalse(PlayReviewPromptHelper.shouldShowPrompt(positiveCount = 3, hasRated = false, lastPromptAtMillis = now - 5L * day, nowMillis = now))
        assertTrue(PlayReviewPromptHelper.shouldShowPrompt(positiveCount = 3, hasRated = false, lastPromptAtMillis = now - 31L * day, nowMillis = now))
    }
}
