package com.forpet.app.ui.directory

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import org.json.JSONObject
import java.io.File
import java.util.Locale

enum class MapStyleOption(
    val id: String,
    val label: String,
    val styleUrl: String,
) {
    CLEAN("liberty", "Clean", "https://tiles.openfreemap.org/styles/liberty"),
    MINIMAL("positron", "Minimal", "https://tiles.openfreemap.org/styles/positron"),
    DARK("dark", "Dark", "https://tiles.openfreemap.org/styles/dark");

    companion object {
        fun fromId(id: String?): MapStyleOption =
            entries.firstOrNull { it.id == id } ?: CLEAN
    }
}

data class OfflineMapPack(
    val id: String,
    val title: String,
    val subtitle: String,
    val bounds: LatLngBounds,
    val minZoom: Double,
    val maxZoom: Double,
    val approxSizeLabel: String,
)

/**
 * Manages OpenFreeMap vector styles (zero API key, zero watermark) and MapLibre native
 * offline vector tile packs stored inside `mbgl-offline.db`.
 */
object OfflineMapManager {
    private const val PREFS_NAME = "forpet_offline_maps_v2"
    private const val KEY_DOWNLOADED_PACKS = "downloaded_packs"
    private const val KEY_MAP_STYLE = "map_style"

    val packs: List<OfflineMapPack> = listOf(
        OfflineMapPack(
            id = "kukatpally",
            title = "Kukatpally & Nearby",
            subtitle = "KPHB, Pragathi Nagar, Nizampet, Bachupally & Miyapur (vector zoom 11–16)",
            bounds = LatLngBounds.from(17.560, 78.440, 17.460, 78.345),
            minZoom = 11.0,
            maxZoom = 16.0,
            approxSizeLabel = "~6–12 MB",
        ),
        OfflineMapPack(
            id = "hyderabad",
            title = "Greater Hyderabad",
            subtitle = "Kukatpally, Madhapur, Jubilee/Banjara Hills, Secunderabad (vector zoom 10–15)",
            bounds = LatLngBounds.from(17.560, 78.565, 17.345, 78.320),
            minZoom = 10.0,
            maxZoom = 15.0,
            approxSizeLabel = "~12–22 MB",
        ),
    )

    fun getSelectedStyle(context: Context): MapStyleOption {
        val id = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MAP_STYLE, MapStyleOption.CLEAN.id)
        return MapStyleOption.fromId(id)
    }

    fun setSelectedStyle(context: Context, style: MapStyleOption) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_MAP_STYLE, style.id)
            .apply()
    }

    fun getDownloadedPackIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_DOWNLOADED_PACKS, emptySet())?.toSet() ?: emptySet()
    }

    fun markPackDownloaded(context: Context, packId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_DOWNLOADED_PACKS, emptySet()) ?: emptySet()) + packId
        prefs.edit().putStringSet(KEY_DOWNLOADED_PACKS, updated).commit()
    }

    fun clearAllOfflineData(context: Context, onComplete: () -> Unit = {}) {
        val mainHandler = Handler(Looper.getMainLooper())
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val finish: (Boolean) -> Unit = { failed ->
            if (!failed) {
                prefs.edit().remove(KEY_DOWNLOADED_PACKS).commit()
            }
            mainHandler.post(onComplete)
        }
        val offlineManager = OfflineManager.getInstance(context)
        offlineManager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) {
                val regions = offlineRegions ?: emptyArray()
                if (regions.isEmpty()) {
                    finish(false)
                    return
                }
                var remaining = regions.size
                var anyFailed = false
                for (region in regions) {
                    region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                        override fun onDelete() {
                            if (--remaining <= 0) finish(anyFailed)
                        }

                        override fun onError(error: String) {
                            anyFailed = true
                            if (--remaining <= 0) finish(anyFailed)
                        }
                    })
                }
            }

            override fun onError(error: String) {
                finish(true)
            }
        })
    }

    fun getCacheSizeLabel(context: Context): String {
        val dbFile = File(context.filesDir, "mbgl-offline.db")
        val bytes = if (dbFile.exists()) dbFile.length() else 0L
        if (bytes < 1024L) return "0 MB"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb < 0.1) "< 0.1 MB" else String.format(Locale.US, "%.1f MB", mb)
    }

    fun startDownload(
        context: Context,
        pack: OfflineMapPack,
        style: MapStyleOption,
        onProgress: (completed: Int, total: Int) -> Unit,
        onFinished: (success: Boolean, errorMessage: String?) -> Unit,
    ): OfflineRegion? {
        val mainHandler = Handler(Looper.getMainLooper())
        val density = context.resources.displayMetrics.density
        val definition = OfflineTilePyramidRegionDefinition(
            style.styleUrl,
            pack.bounds,
            pack.minZoom,
            pack.maxZoom,
            density,
        )
        val metadata = JSONObject().put("packId", pack.id).toString().toByteArray(Charsets.UTF_8)
        var createdRegion: OfflineRegion? = null

        OfflineManager.getInstance(context).createOfflineRegion(
            definition,
            metadata,
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) {
                    createdRegion = offlineRegion
                    offlineRegion.setObserver(object : OfflineRegion.OfflineRegionObserver {
                        override fun onStatusChanged(status: OfflineRegionStatus) {
                            val completed = status.completedResourceCount.toInt()
                            val required = status.requiredResourceCount.toInt().coerceAtLeast(1)
                            mainHandler.post { onProgress(completed, required) }
                            if (status.isComplete) {
                                offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                markPackDownloaded(context, pack.id)
                                mainHandler.post { onFinished(true, null) }
                            }
                        }

                        override fun onError(error: OfflineRegionError) {
                            offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                            mainHandler.post { onFinished(false, error.message) }
                        }

                        override fun mapboxTileCountLimitExceeded(limit: Long) {
                            offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                            mainHandler.post { onFinished(false, "Offline tile limit exceeded ($limit).") }
                        }
                    })
                    offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                }

                override fun onError(error: String) {
                    mainHandler.post { onFinished(false, error) }
                }
            },
        )
        return createdRegion
    }

    val HYDERABAD_CENTER: LatLng = LatLng(17.4948, 78.3996)
}
