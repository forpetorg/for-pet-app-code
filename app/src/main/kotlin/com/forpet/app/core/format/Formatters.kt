package com.forpet.app.core.format

import com.forpet.app.data.model.Booking
import com.forpet.app.data.model.BookingStatus
import com.forpet.app.data.model.DeviceCoordinates
import com.forpet.app.data.model.ProviderSummary
import com.forpet.app.data.model.VaccineStatus
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object Formatters {
    val HYDERABAD_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
    private val dateKeyParser = DateTimeFormatter.ISO_LOCAL_DATE
    private val dateHeaderFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
    private val time12Formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    fun formatInr(amount: Long): String {
        val negative = amount < 0
        val digits = kotlin.math.abs(amount).toString()
        val formatted = if (digits.length <= 3) {
            digits
        } else {
            val lastThree = digits.takeLast(3)
            val rest = digits.dropLast(3)
            val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
            "$groupedRest,$lastThree"
        }
        return if (negative) "-₹$formatted" else "₹$formatted"
    }

    fun formatDuration(minutes: Int): String = when {
        minutes <= 0 -> "—"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> {
            val hrs = minutes / 60
            if (hrs == 1) "1 hr" else "$hrs hrs"
        }
        else -> "${minutes / 60} hr ${minutes % 60} min"
    }

    fun formatDateHeader(dateKey: String, today: LocalDate = LocalDate.now(HYDERABAD_ZONE)): String {
        return try {
            val date = LocalDate.parse(dateKey, dateKeyParser)
            when (date) {
                today -> "Today"
                today.plusDays(1) -> "Tomorrow"
                else -> date.format(dateHeaderFormatter)
            }
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatShortDay(dateKey: String, today: LocalDate = LocalDate.now(HYDERABAD_ZONE)): Pair<String, String> {
        return try {
            val date = LocalDate.parse(dateKey, dateKeyParser)
            val top = when (date) {
                today -> "Today"
                today.plusDays(1) -> "Tmrw"
                else -> date.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH))
            }
            top to date.dayOfMonth.toString()
        } catch (_: Exception) {
            dateKey.take(3) to dateKey.takeLast(2)
        }
    }

    fun formatTimeRange(
        startAtMillis: Long,
        fallbackLabel: String,
        durationMinutes: Int,
        zoneId: ZoneId = HYDERABAD_ZONE,
    ): String {
        if (startAtMillis <= 0L || durationMinutes <= 0) return fallbackLabel
        return try {
            val start = Instant.ofEpochMilli(startAtMillis).atZone(zoneId).toLocalTime()
            val end = start.plusMinutes(durationMinutes.toLong())
            val startStr = start.format(DateTimeFormatter.ofPattern("h:mm", Locale.ENGLISH))
            val endStr = end.format(time12Formatter).uppercase(Locale.ENGLISH)
            val startAmPm = start.format(DateTimeFormatter.ofPattern("a", Locale.ENGLISH)).uppercase(Locale.ENGLISH)
            val endAmPm = end.format(DateTimeFormatter.ofPattern("a", Locale.ENGLISH)).uppercase(Locale.ENGLISH)
            if (startAmPm == endAmPm) {
                "$startStr – $endStr"
            } else {
                "$startStr $startAmPm – $endStr"
            }
        } catch (_: Exception) {
            fallbackLabel
        }
    }

    /** Approximate distance in km from Kukatpally hub for sorting Hyderabad areas when GPS is unavailable. */
    fun approxHyderabadDistanceKm(area: String): Double {
        val key = area.lowercase(Locale.ENGLISH)
        return when {
            key.contains("kukatpally") || key.contains("kphb") -> 1.2
            key.contains("moosapet") -> 2.6
            key.contains("nizampet") -> 3.4
            key.contains("pragathi") -> 3.8
            key.contains("miyapur") -> 4.9
            key.contains("bachupally") -> 6.1
            key.contains("hitec") || key.contains("madhapur") -> 6.8
            key.contains("kondapur") -> 7.2
            key.contains("gachibowli") -> 9.4
            key.contains("begumpet") -> 9.8
            key.contains("jubilee") -> 10.6
            key.contains("banjara") -> 12.1
            key.contains("secunderabad") -> 13.5
            key.contains("kompally") -> 11.4
            else -> 15.0
        }
    }

    fun haversineDistanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2.0) * sin(dLng / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return earthRadiusKm * c
    }

    fun areaFallbackCoordinates(area: String): DeviceCoordinates? {
        val key = area.lowercase(Locale.ENGLISH)
        return when {
            key.contains("kukatpally") || key.contains("kphb") -> DeviceCoordinates(17.4948, 78.3996)
            key.contains("moosapet") -> DeviceCoordinates(17.4683, 78.4275)
            key.contains("nizampet") -> DeviceCoordinates(17.5150, 78.3820)
            key.contains("pragathi") -> DeviceCoordinates(17.5378, 78.3932)
            key.contains("miyapur") -> DeviceCoordinates(17.4968, 78.3596)
            key.contains("bachupally") -> DeviceCoordinates(17.5329, 78.3629)
            key.contains("hitec") || key.contains("madhapur") -> DeviceCoordinates(17.4483, 78.3915)
            key.contains("kondapur") -> DeviceCoordinates(17.4600, 78.3548)
            key.contains("gachibowli") -> DeviceCoordinates(17.4401, 78.3489)
            key.contains("begumpet") -> DeviceCoordinates(17.4437, 78.4673)
            key.contains("jubilee") -> DeviceCoordinates(17.4319, 78.4071)
            key.contains("banjara") -> DeviceCoordinates(17.4156, 78.4347)
            key.contains("secunderabad") -> DeviceCoordinates(17.4399, 78.4983)
            key.contains("kompally") -> DeviceCoordinates(17.5396, 78.4867)
            key.contains("hyderabad") -> DeviceCoordinates(17.4400, 78.4400)
            else -> null
        }
    }

    fun providerDistanceKm(
        provider: ProviderSummary,
        userLocation: DeviceCoordinates?,
    ): Double? {
        if (userLocation == null) return null
        if (!userLocation.lat.isFinite() || !userLocation.lng.isFinite()) return null
        val target = if (
            provider.lat != null &&
            provider.lng != null &&
            provider.lat.isFinite() &&
            provider.lng.isFinite() &&
            provider.lat in -90.0..90.0 &&
            provider.lng in -180.0..180.0
        ) {
            DeviceCoordinates(provider.lat, provider.lng)
        } else {
            areaFallbackCoordinates(provider.area)
        } ?: return null
        return haversineDistanceKm(userLocation.lat, userLocation.lng, target.lat, target.lng)
    }

    fun formatDistanceKm(distanceKm: Double?): String? {
        if (distanceKm == null || !distanceKm.isFinite() || distanceKm < 0.0) return null
        return when {
            distanceKm < 0.1 -> "< 100 m"
            distanceKm < 1.0 -> "${(distanceKm * 1000.0).roundToInt()} m"
            distanceKm < 10.0 -> String.format(Locale.ENGLISH, "%.1f km", distanceKm)
            else -> "${distanceKm.roundToInt()} km"
        }
    }

    fun isBookingPhoneVisible(
        booking: Booking,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        if (booking.status != BookingStatus.CONFIRMED) return false
        if (booking.ownerPhoneHidden) return false
        val expiresAt = booking.ownerPhoneExpiresAtMillis
        if (expiresAt != null && expiresAt <= nowMillis) return false
        return true
    }

    fun formatTimeLabel(hour: Int, minute: Int): String {
        return LocalTime.of(hour, minute).format(time12Formatter).uppercase(Locale.ENGLISH)
    }

    fun toDateKey(epochMillis: Long, zoneId: ZoneId = HYDERABAD_ZONE): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate().format(dateKeyParser)
    }

    fun normalizePhone(raw: String): String =
        raw.trim().replace(Regex("[\\s\\-()]"), "")

    fun isValidPhone(raw: String): Boolean {
        val normalized = normalizePhone(raw)
        if (normalized.isEmpty()) return false
        val body = if (normalized.startsWith('+')) normalized.drop(1) else normalized
        return body.length in 7..15 && body.all { it.isDigit() }
    }

    fun isValidEmail(raw: String): Boolean {
        val trimmed = raw.trim()
        return Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$").matches(trimmed)
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "FP"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.ENGLISH)
            else -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.ENGLISH)
        }
    }

    fun vaccineStatus(dueDate: String, today: LocalDate = LocalDate.now(HYDERABAD_ZONE)): VaccineStatus {
        val clean = dueDate.trim()
        if (clean.isEmpty()) return VaccineStatus.NONE
        return try {
            val due = LocalDate.parse(clean, dateKeyParser)
            val daysUntil = ChronoUnit.DAYS.between(today, due)
            when {
                daysUntil < 0 -> VaccineStatus.OVERDUE
                daysUntil <= 30 -> VaccineStatus.DUE_SOON
                else -> VaccineStatus.UP_TO_DATE
            }
        } catch (_: Exception) {
            VaccineStatus.NONE
        }
    }

    fun buildReceiptText(booking: Booking, includePrivateNote: Boolean = false): String = buildString {
        appendLine("forpet · Booking Summary")
        appendLine("────────────────────────")
        appendLine("Booking ID: ${booking.id}")
        appendLine("Status: ${booking.status.label}")
        appendLine("Provider: ${booking.providerSnapshot.businessName} (${booking.providerSnapshot.area})")
        appendLine("Service: ${booking.serviceSnapshot.name} (${formatDuration(booking.serviceSnapshot.durationMinutes)})")
        appendLine("Pet: ${booking.petSnapshot.name} (${booking.petSnapshot.type})")
        val rawDateKey = booking.providerSnapshot.slotDateKey
        val dateText = if (rawDateKey.isNotBlank()) {
            formatDateHeader(rawDateKey)
        } else {
            ""
        }
        appendLine("Date & time: $dateText · ${booking.providerSnapshot.slotTimeLabel}")
        appendLine("Quoted amount: ${formatInr(booking.serviceSnapshot.priceInr)} (settled directly with provider; payment not verified by forpet)")
        if (includePrivateNote && booking.ownerNote.isNotBlank()) {
            appendLine("Note: ${booking.ownerNote}")
        }
        appendLine("────────────────────────")
        append("Booked with forpet")
    }
}
