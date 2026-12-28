package com.forpet.app

import com.forpet.app.core.format.Formatters
import com.forpet.app.data.model.DeviceCoordinates
import com.forpet.app.data.model.ProviderSort
import com.forpet.app.data.model.ProviderSummary
import com.forpet.app.data.model.ServiceType
import com.forpet.app.ui.filterProviders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreFilterTests {

    private val banjaraCoords = DeviceCoordinates(lat = 17.4156, lng = 78.4347)
    private val kukatpallyCoords = DeviceCoordinates(lat = 17.4948, lng = 78.3996)

    @Test
    fun filterProviders_nearestWithRealCoordinates_sortsByExactDistanceWithNullsLast() {
        val providers = listOf(
            // Known area, far from Banjara Hills (~9.5 km)
            ProviderSummary(
                id = "kukatpally-area",
                businessName = "Kukatpally Care",
                area = "Kukatpally",
                serviceType = ServiceType.GROOMING,
            ),
            // Unknown area & no coords -> should sort last via nullsLast()
            ProviderSummary(
                id = "unknown-zeta",
                businessName = "Zeta Unknown",
                area = "Remote Outskirts",
                serviceType = ServiceType.GROOMING,
            ),
            // Unknown area & no coords -> alphabetical tie-break before Zeta Unknown
            ProviderSummary(
                id = "unknown-alpha",
                businessName = "Alpha Unknown",
                area = "Nowhere Zone",
                serviceType = ServiceType.GROOMING,
            ),
            // Explicit lat/lng right next to Banjara Hills (~0.2 km) even though area text says Miyapur
            ProviderSummary(
                id = "exact-banjara",
                businessName = "Exact Pin Groomers",
                area = "Miyapur",
                lat = 17.4165,
                lng = 78.4355,
                serviceType = ServiceType.GROOMING,
            ),
            // Known area fallback (Jubilee Hills ~3.4 km from Banjara Hills)
            ProviderSummary(
                id = "jubilee-area",
                businessName = "Jubilee Paws",
                area = "Jubilee Hills",
                serviceType = ServiceType.GROOMING,
            ),
        )

        val sorted = filterProviders(
            providers = providers,
            query = "",
            serviceType = null,
            sort = ProviderSort.NEAREST,
            userLocation = banjaraCoords,
        )

        assertEquals(
            listOf(
                "exact-banjara",
                "jubilee-area",
                "kukatpally-area",
                "unknown-alpha",
                "unknown-zeta",
            ),
            sorted.map { it.id },
        )
    }

    @Test
    fun filterProviders_nearestWithNullLocation_fallsBackToHyderabadAreaLookup() {
        val providers = listOf(
            ProviderSummary(
                id = "banjara",
                businessName = "Banjara Grooming",
                area = "Banjara Hills",
                lat = 17.4156,
                lng = 78.4347,
            ),
            ProviderSummary(
                id = "kukatpally",
                businessName = "Kukatpally Grooming",
                area = "Kukatpally",
            ),
            ProviderSummary(
                id = "unknown",
                businessName = "Outer Grooming",
                area = "Far Away",
            ),
            ProviderSummary(
                id = "madhapur",
                businessName = "Madhapur Grooming",
                area = "Madhapur",
            ),
        )

        val sorted = filterProviders(
            providers = providers,
            query = "",
            serviceType = null,
            sort = ProviderSort.NEAREST,
            userLocation = null,
        )

        assertEquals(listOf("kukatpally", "madhapur", "banjara", "unknown"), sorted.map { it.id })
        val distances = sorted.map { Formatters.approxHyderabadDistanceKm(it.area) }
        assertTrue(distances == distances.sorted())
    }

    @Test
    fun filterProviders_nearestCombinesWithQueryServiceAndSavedFilters() {
        val providers = listOf(
            ProviderSummary(
                id = "p1",
                businessName = "Paws KPHB",
                area = "KPHB",
                serviceType = ServiceType.VET,
                lat = 17.4950,
                lng = 78.4000,
            ),
            ProviderSummary(
                id = "p2",
                businessName = "Paws Banjara",
                area = "Banjara Hills",
                serviceType = ServiceType.VET,
                lat = 17.4156,
                lng = 78.4347,
            ),
            ProviderSummary(
                id = "p3",
                businessName = "Paws Walkers",
                area = "Kukatpally",
                serviceType = ServiceType.WALKING,
                lat = 17.4948,
                lng = 78.3996,
            ),
        )

        val vetNearKukatpally = filterProviders(
            providers = providers,
            query = "paws",
            serviceType = ServiceType.VET,
            sort = ProviderSort.NEAREST,
            savedOnly = setOf("p1", "p2", "p3"),
            userLocation = kukatpallyCoords,
        )

        assertEquals(listOf("p1", "p2"), vetNearKukatpally.map { it.id })
    }
}
