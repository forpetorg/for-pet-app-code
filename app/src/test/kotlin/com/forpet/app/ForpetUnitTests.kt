package com.forpet.app

import com.forpet.app.core.config.AppRemoteConfig
import com.forpet.app.core.format.Formatters
import com.forpet.app.data.fixtures.HyderabadDirectory
import com.forpet.app.data.model.Booking
import com.forpet.app.data.model.BookingStatus
import com.forpet.app.data.model.DeviceCoordinates
import com.forpet.app.data.model.DirectoryAreaGroup
import com.forpet.app.data.model.LostPetAlert
import com.forpet.app.data.model.Pet
import com.forpet.app.data.model.ProviderApprovalStatus
import com.forpet.app.data.model.ProviderSnapshot
import com.forpet.app.data.model.ProviderSummary
import com.forpet.app.data.model.ProviderSort
import com.forpet.app.data.model.ServiceSnapshot
import com.forpet.app.data.model.ServiceType
import com.forpet.app.data.model.SyncState
import com.forpet.app.data.model.VaccineStatus
import com.forpet.app.data.model.VerificationIdType
import com.forpet.app.ui.bookings.sortBookingsForTab
import com.forpet.app.ui.filterProviders
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForpetUnitTests {

    @Test
    fun formatInr_usesIndianGroupingWithoutDecimals() {
        assertEquals("₹699", Formatters.formatInr(699))
        assertEquals("₹1,200", Formatters.formatInr(1200))
        assertEquals("₹1,00,000", Formatters.formatInr(100000))
    }

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("30 min", Formatters.formatDuration(30))
        assertEquals("1 hr", Formatters.formatDuration(60))
        assertEquals("1 hr 30 min", Formatters.formatDuration(90))
        assertEquals("2 hrs", Formatters.formatDuration(120))
    }

    @Test
    fun phoneValidation_acceptsIndianFormatsAndRejectsInvalidPlusPlacement() {
        assertTrue(Formatters.isValidPhone("+91 98765 43210"))
        assertTrue(Formatters.isValidPhone("9876543210"))
        assertFalse(Formatters.isValidPhone("123"))
        assertFalse(Formatters.isValidPhone("abc9999999"))
        assertFalse(Formatters.isValidPhone("98+76543210"))
        assertFalse(Formatters.isValidPhone("9876+++++"))
        assertFalse(Formatters.isValidPhone("++919876543210"))
        assertFalse(Formatters.isValidPhone("+91+9876543210"))
    }

    @Test
    fun sortBookingsForTab_upcomingAscendingAndPastDescending() {
        val sample = listOf(
            Booking(id = "u-late", status = BookingStatus.WAITING, providerSnapshot = ProviderSnapshot(slotStartAtMillis = 3000L)),
            Booking(id = "u-soon", status = BookingStatus.CONFIRMED, providerSnapshot = ProviderSnapshot(slotStartAtMillis = 1000L)),
            Booking(id = "p-old", status = BookingStatus.COMPLETED, providerSnapshot = ProviderSnapshot(slotStartAtMillis = 500L)),
            Booking(id = "p-new", status = BookingStatus.CANCELLED, providerSnapshot = ProviderSnapshot(slotStartAtMillis = 2000L)),
        )
        assertEquals(listOf("u-soon", "u-late"), sortBookingsForTab(sample, upcoming = true).map { it.id })
        assertEquals(listOf("p-new", "p-old"), sortBookingsForTab(sample, upcoming = false).map { it.id })
    }

    private fun sampleProviders(): List<ProviderSummary> = listOf(
        ProviderSummary(id = "p-groom", businessName = "Deccan Paws", area = "Banjara Hills", serviceType = ServiceType.GROOMING, startingPriceInr = 500, averageRating = 4.6, reviewCount = 12),
        ProviderSummary(id = "p-walk", businessName = "Kukatpally Walkers", area = "Kukatpally", serviceType = ServiceType.WALKING, startingPriceInr = 300, averageRating = 4.5, reviewCount = 8),
        ProviderSummary(id = "p-board", businessName = "Happy Tails Boarding", area = "Madhapur", serviceType = ServiceType.BOARDING, startingPriceInr = 800, averageRating = 4.2, reviewCount = 5),
        ProviderSummary(id = "p-vet", businessName = "City Vet Clinic", area = "Jubilee Hills", serviceType = ServiceType.VET, startingPriceInr = 450, averageRating = 4.9, reviewCount = 34),
    )

    @Test
    fun hyderabadDirectory_containsKukatpallyAndValidCoordinates() {
        val kukatpally = HyderabadDirectory.places.filter { it.areaGroup == DirectoryAreaGroup.KUKATPALLY }
        assertTrue("Expected strong Kukatpally coverage", kukatpally.size >= 12)
        assertTrue("Expected at least 30 total places", HyderabadDirectory.places.size >= 30)
        HyderabadDirectory.places.forEach { place ->
            assertTrue(place.lat in 17.30..17.65)
            assertTrue(place.lng in 78.20..78.65)
        }
    }

    @Test
    fun filterProviders_supportsQueryServiceTypeAndSavedFilter() {
        val all = sampleProviders()
        assertEquals(1, filterProviders(all, "", ServiceType.VET).size)
        assertEquals(1, filterProviders(all, "deccan", null).size)
        assertEquals(2, filterProviders(all, "", null, savedOnly = setOf("p-vet", "p-walk")).size)
        assertEquals(0, filterProviders(all, "deccan", ServiceType.VET).size)

        val lowToHigh = filterProviders(all, "", null, sort = ProviderSort.PRICE_LOW)
        assertEquals("p-walk", lowToHigh.first().id) // ₹300
        assertEquals("p-board", lowToHigh.last().id) // ₹800

        val highToLow = filterProviders(all, "", null, sort = ProviderSort.PRICE_HIGH)
        assertEquals("p-board", highToLow.first().id)

        val topRated = filterProviders(all, "", null, sort = ProviderSort.TOP_RATED)
        assertEquals("p-vet", topRated.first().id) // 4.9 (34)
    }

    @Test
    fun vaccineStatus_classifiesOverdueDueSoonAndUpToDate() {
        val today = LocalDate.of(2026, 12, 23)
        assertEquals(VaccineStatus.NONE, Formatters.vaccineStatus("", today))
        assertEquals(VaccineStatus.OVERDUE, Formatters.vaccineStatus("2026-12-01", today))
        assertEquals(VaccineStatus.DUE_SOON, Formatters.vaccineStatus("2027-01-10", today))
        assertEquals(VaccineStatus.UP_TO_DATE, Formatters.vaccineStatus("2027-06-01", today))
    }

    @Test
    fun buildReceiptText_includesRupeeTotalAndOfflinePaymentNote() {
        val b = Booking(
            id = "bk-123",
            status = BookingStatus.COMPLETED,
            ownerNote = "Ring twice",
            serviceSnapshot = ServiceSnapshot("s1", "Bath & Brush", 60, 699),
            providerSnapshot = ProviderSnapshot(
                businessName = "Deccan Paws",
                area = "Banjara Hills",
                serviceType = ServiceType.GROOMING,
                slotDateKey = "2026-12-26",
                slotTimeLabel = "10:00 AM",
                slotStartAtMillis = 100L,
            ),
        )
        val receipt = Formatters.buildReceiptText(b)
        assertTrue(receipt.contains("bk-123"))
        assertTrue(receipt.contains("₹699"))
        assertTrue(receipt.contains("payment not verified by forpet"))
        assertTrue(receipt.contains(Formatters.formatDateHeader("2026-12-26")))
        assertFalse(receipt.contains("Ring twice"))

        val receiptWithNote = Formatters.buildReceiptText(b, includePrivateNote = true)
        assertTrue(receiptWithNote.contains("Ring twice"))
    }

    @Test
    fun formatDateHeaderAndShortDay_labelsTodayAndTomorrow() {
        val today = LocalDate.of(2026, 12, 23)
        assertEquals("Today", Formatters.formatDateHeader("2026-12-23", today))
        assertEquals("Tomorrow", Formatters.formatDateHeader("2026-12-24", today))
        assertEquals("Today" to "23", Formatters.formatShortDay("2026-12-23", today))
        assertEquals("Tmrw" to "24", Formatters.formatShortDay("2026-12-24", today))
    }

    @Test
    fun formatTimeRange_displaysStartAndEndTime() {
        val zone = java.time.ZoneId.of("Asia/Kolkata")
        val startMillis = java.time.ZonedDateTime.of(2026, 12, 26, 10, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals("10:00 – 11:00 AM", Formatters.formatTimeRange(startMillis, "10:00 AM", 60, zone))
    }

    @Test
    fun filterProviders_nearestSortsKukatpallyFirst() {
        val nearest = filterProviders(sampleProviders(), "", null, sort = ProviderSort.NEAREST)
        val firstDist = Formatters.approxHyderabadDistanceKm(nearest.first().area)
        val lastDist = Formatters.approxHyderabadDistanceKm(nearest.last().area)
        assertTrue(firstDist <= lastDist)
    }

    @Test
    fun appRemoteConfig_computesForceAndOptionalUpdateFlags() {
        val upToDate = AppRemoteConfig(minVersionCode = 1L, latestVersionCode = 1L)
        assertFalse(upToDate.requiresForceUpdate(1L))
        assertFalse(upToDate.hasOptionalUpdate(1L))

        val optional = AppRemoteConfig(minVersionCode = 1L, latestVersionCode = 2L)
        assertFalse(optional.requiresForceUpdate(1L))
        assertTrue(optional.hasOptionalUpdate(1L))

        val forced = AppRemoteConfig(minVersionCode = 3L, latestVersionCode = 4L)
        assertTrue(forced.requiresForceUpdate(2L))
        assertFalse(forced.hasOptionalUpdate(2L))
        assertFalse(forced.requiresForceUpdate(3L))
        assertTrue(forced.hasOptionalUpdate(3L))
    }

    @Test
    fun haversineAndProviderDistance_computesRealDistanceAndAreaFallback() {
        assertEquals(0.0, Formatters.haversineDistanceKm(17.4948, 78.3996, 17.4948, 78.3996), 0.0001)
        val kukatpally = DeviceCoordinates(17.4948, 78.3996)
        val banjara = DeviceCoordinates(17.4156, 78.4347)
        val dist = Formatters.haversineDistanceKm(kukatpally.lat, kukatpally.lng, banjara.lat, banjara.lng)
        assertTrue("Expected ~9.5 km between Kukatpally and Banjara Hills, got $dist", dist in 8.0..11.5)

        val exactProvider = ProviderSummary(id = "p1", area = "Banjara Hills", lat = 17.4950, lng = 78.4000)
        val exactDist = Formatters.providerDistanceKm(exactProvider, kukatpally)
        assertNotNull(exactDist)
        assertTrue("Explicit coordinates should override area fallback", exactDist!! < 0.5)

        val areaOnlyProvider = ProviderSummary(id = "p2", area = "Gachibowli")
        val areaDist = Formatters.providerDistanceKm(areaOnlyProvider, kukatpally)
        assertNotNull(areaDist)
        assertTrue(areaDist!! in 6.0..10.0)

        val unknownProvider = ProviderSummary(id = "p3", area = "Unknown Suburb")
        assertNull(Formatters.providerDistanceKm(unknownProvider, kukatpally))
        assertNull(Formatters.providerDistanceKm(exactProvider, null))
    }

    @Test
    fun formatDistanceKm_formatsMetersAndKilometersCleanly() {
        assertNull(Formatters.formatDistanceKm(null))
        assertNull(Formatters.formatDistanceKm(-1.0))
        assertNull(Formatters.formatDistanceKm(Double.NaN))
        assertEquals("< 100 m", Formatters.formatDistanceKm(0.05))
        assertEquals("450 m", Formatters.formatDistanceKm(0.45))
        assertEquals("2.4 km", Formatters.formatDistanceKm(2.38))
        assertEquals("13 km", Formatters.formatDistanceKm(12.6))
    }

    @Test
    fun isBookingPhoneVisible_enforcesConfirmedNotHiddenAndUnexpired() {
        val now = 1_700_000_000_000L
        assertTrue(
            Formatters.isBookingPhoneVisible(
                Booking(status = BookingStatus.CONFIRMED, ownerPhoneExpiresAtMillis = now + 60_000L),
                now,
            ),
        )
        assertFalse(
            Formatters.isBookingPhoneVisible(
                Booking(status = BookingStatus.CONFIRMED, ownerPhoneExpiresAtMillis = null),
                now,
            ),
        )
        assertFalse(
            Formatters.isBookingPhoneVisible(
                Booking(status = BookingStatus.WAITING, ownerPhoneExpiresAtMillis = now + 60_000L),
                now,
            ),
        )
        assertFalse(
            Formatters.isBookingPhoneVisible(
                Booking(status = BookingStatus.COMPLETED, ownerPhoneExpiresAtMillis = now + 60_000L),
                now,
            ),
        )
        assertFalse(
            Formatters.isBookingPhoneVisible(
                Booking(
                    status = BookingStatus.CONFIRMED,
                    ownerPhoneHidden = true,
                    ownerPhoneExpiresAtMillis = now + 60_000L,
                ),
                now,
            ),
        )
        assertFalse(
            Formatters.isBookingPhoneVisible(
                Booking(status = BookingStatus.CONFIRMED, ownerPhoneExpiresAtMillis = now - 1L),
                now,
            ),
        )
    }

    @Test
    fun modelsAndSyncState_defaultsAndEnumParsingAreSafe() {
        assertEquals(ProviderApprovalStatus.PENDING, ProviderApprovalStatus.fromId(null))
        assertEquals(ProviderApprovalStatus.PENDING, ProviderApprovalStatus.fromId("unknown"))
        assertEquals(ProviderApprovalStatus.APPROVED, ProviderApprovalStatus.fromId("approved"))
        assertEquals(ProviderApprovalStatus.REJECTED, ProviderApprovalStatus.fromId("rejected"))

        assertEquals(VerificationIdType.GOVT_ID, VerificationIdType.fromId(null))
        assertEquals(VerificationIdType.PAN, VerificationIdType.fromId("pan"))
        assertEquals(VerificationIdType.GST, VerificationIdType.fromId("gst"))
        assertEquals(VerificationIdType.BUSINESS_REG, VerificationIdType.fromId("business_reg"))

        val pet = Pet(name = "Bruno")
        assertEquals("", pet.photoDataUrl)
        val alert = LostPetAlert(petName = "Milo")
        assertEquals("", alert.photoDataUrl)
        val booking = Booking()
        assertFalse(booking.ownerPhoneHidden)
        assertTrue(booking.blockedSlotIds.isEmpty())
        assertNull(booking.ownerPhoneExpiresAtMillis)

        val err = SyncState.Error("Permission denied", isPermissionOrAuth = true)
        assertTrue(err.isPermissionOrAuth)
        val ready: SyncState<List<String>> = SyncState.Ready(listOf("ok"))
        assertEquals(listOf("ok"), (ready as SyncState.Ready).data)
    }

    @Test
    fun supportedCities_resolvesDefaultAndNearestCity() {
        assertEquals("hyderabad", com.forpet.app.core.config.SupportedCities.byId(null).id)
        assertEquals("hyderabad", com.forpet.app.core.config.SupportedCities.byId("unknown").id)
        assertEquals("bengaluru", com.forpet.app.core.config.SupportedCities.byId("BENGALURU").id)
        assertEquals(
            "mumbai",
            com.forpet.app.core.config.SupportedCities.nearestCity(19.08, 72.88).id,
        )
    }
}
