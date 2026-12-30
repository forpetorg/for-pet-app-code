package com.forpet.app.core.config

import com.forpet.app.core.format.Formatters

/**
 * Centralized supported city definitions so map centers, defaults, and filters are not
 * hard-wired solely to Hyderabad.
 */
data class SupportedCity(
    val id: String,
    val name: String,
    val state: String,
    val centerLat: Double,
    val centerLng: Double,
    val defaultRadiusKm: Double = 25.0,
)

object SupportedCities {
    val HYDERABAD = SupportedCity(
        id = "hyderabad",
        name = "Hyderabad",
        state = "Telangana",
        centerLat = 17.4483,
        centerLng = 78.3915,
    )
    val BENGALURU = SupportedCity(
        id = "bengaluru",
        name = "Bengaluru",
        state = "Karnataka",
        centerLat = 12.9716,
        centerLng = 77.5946,
    )
    val MUMBAI = SupportedCity(
        id = "mumbai",
        name = "Mumbai",
        state = "Maharashtra",
        centerLat = 19.0760,
        centerLng = 72.8777,
    )
    val PUNE = SupportedCity(
        id = "pune",
        name = "Pune",
        state = "Maharashtra",
        centerLat = 18.5204,
        centerLng = 73.8567,
    )
    val DELHI_NCR = SupportedCity(
        id = "delhi_ncr",
        name = "Delhi NCR",
        state = "Delhi",
        centerLat = 28.6139,
        centerLng = 77.2090,
    )

    val all: List<SupportedCity> = listOf(HYDERABAD, BENGALURU, MUMBAI, PUNE, DELHI_NCR)

    fun byId(id: String?): SupportedCity =
        all.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: HYDERABAD

    fun nearestCity(lat: Double, lng: Double): SupportedCity =
        all.minByOrNull { Formatters.haversineDistanceKm(lat, lng, it.centerLat, it.centerLng) }
            ?: HYDERABAD
}
