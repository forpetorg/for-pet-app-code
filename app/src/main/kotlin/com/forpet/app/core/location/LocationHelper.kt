package com.forpet.app.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.forpet.app.data.model.DeviceCoordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object LocationHelper {
    private const val MAX_AGE_MS = 10L * 60L * 1000L
    private const val MAX_AGE_NANOS = MAX_AGE_MS * 1_000_000L

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownLocation(context: Context): DeviceCoordinates? {
        if (!hasLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }

        val candidates = providers.mapNotNull { provider ->
            runCatching {
                if (manager.isProviderEnabled(provider)) {
                    manager.getLastKnownLocation(provider)
                } else {
                    null
                }
            }.getOrNull()
        }.filter { isFresh(it) }

        val best = candidates.minWithOrNull(
            compareBy<Location> { it.accuracy }.thenByDescending { it.elapsedRealtimeNanos },
        ) ?: return null

        return best.toDeviceCoordinates()
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(
        context: Context,
        timeoutMs: Long = 8_000L,
    ): DeviceCoordinates? {
        if (!hasLocationPermission(context)) return null
        getLastKnownLocation(context)?.let { return it }

        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val provider = pickActiveProvider(manager) ?: return null

        return withTimeoutOrNull(timeoutMs) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                withContext(Dispatchers.Main.immediate) {
                    suspendCancellableCoroutine { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        try {
                            manager.getCurrentLocation(
                                provider,
                                signal,
                                context.mainExecutor,
                            ) { location ->
                                if (cont.isActive) {
                                    cont.resume(location?.toDeviceCoordinates())
                                }
                            }
                        } catch (_: SecurityException) {
                            if (cont.isActive) cont.resume(null)
                        } catch (_: IllegalArgumentException) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
            } else {
                withContext(Dispatchers.Main.immediate) {
                    suspendCancellableCoroutine { cont ->
                        val listener = object : LocationListener {
                            override fun onLocationChanged(location: Location) {
                                runCatching { manager.removeUpdates(this) }
                                if (cont.isActive) {
                                    cont.resume(location.toDeviceCoordinates())
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onStatusChanged(p: String?, status: Int, extras: Bundle?) {}
                            override fun onProviderEnabled(p: String) {}
                            override fun onProviderDisabled(p: String) {}
                        }
                        cont.invokeOnCancellation {
                            runCatching { manager.removeUpdates(listener) }
                        }
                        try {
                            manager.requestLocationUpdates(
                                provider,
                                0L,
                                0f,
                                listener,
                                Looper.getMainLooper(),
                            )
                        } catch (_: SecurityException) {
                            runCatching { manager.removeUpdates(listener) }
                            if (cont.isActive) cont.resume(null)
                        } catch (_: IllegalArgumentException) {
                            runCatching { manager.removeUpdates(listener) }
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
            }
        }
    }

    private fun pickActiveProvider(manager: LocationManager): String? {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }
        return candidates.firstOrNull { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
    }

    private fun isFresh(location: Location): Boolean {
        val elapsedNanos = location.elapsedRealtimeNanos
        if (elapsedNanos > 0L) {
            val ageNanos = SystemClock.elapsedRealtimeNanos() - elapsedNanos
            return ageNanos in 0L..MAX_AGE_NANOS
        }
        val wallTime = location.time
        if (wallTime > 0L) {
            val ageMs = System.currentTimeMillis() - wallTime
            return ageMs in 0L..MAX_AGE_MS
        }
        return false
    }

    private fun Location.toDeviceCoordinates(): DeviceCoordinates? {
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return DeviceCoordinates(lat = latitude, lng = longitude)
    }
}
