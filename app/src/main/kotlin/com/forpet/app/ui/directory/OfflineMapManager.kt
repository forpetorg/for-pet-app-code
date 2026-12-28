package com.forpet.app.ui.directory

import android.content.Context
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.cachemanager.CacheManager
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.views.MapView
import java.io.File
import java.util.Locale

data class OfflineMapPack(
    val id: String,
    val title: String,
    val subtitle: String,
    val bounds: BoundingBox,
    val minZoom: Int,
    val maxZoom: Int,
    val approxSizeLabel: String,
)

object OfflineMapManager {
    private const val PREFS_NAME = "forpet_offline_maps"
    private const val KEY_DOWNLOADED_PACKS = "downloaded_packs"

    /**
     * Free Humanitarian OpenStreetMap street tiles (zero API key required).
     * Clean, high-contrast road & hospital styling that supports polite offline caching
     * without throwing TileSourcePolicyException inside CacheManager.
     */
    val forpetTileSource: OnlineTileSourceBase = XYTileSource(
        "ForpetStreetHOT",
        0,
        19,
        256,
        ".png",
        arrayOf(
            "https://a.tile.openstreetmap.fr/hot/",
            "https://b.tile.openstreetmap.fr/hot/",
            "https://c.tile.openstreetmap.fr/hot/",
        ),
        "© OpenStreetMap contributors, Tiles style by Humanitarian OpenStreetMap Team",
        TileSourcePolicy(
            2,
            TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL or
                TileSourcePolicy.FLAG_USER_AGENT_NORMALIZED,
        ),
    )

    val packs: List<OfflineMapPack> = listOf(
        OfflineMapPack(
            id = "kukatpally",
            title = "Kukatpally & Nearby",
            subtitle = "KPHB, Pragathi Nagar, Nizampet, Bachupally & Miyapur (zoom 12–15)",
            bounds = BoundingBox(17.560, 78.440, 17.460, 78.345),
            minZoom = 12,
            maxZoom = 15,
            approxSizeLabel = "~3–5 MB",
        ),
        OfflineMapPack(
            id = "hyderabad",
            title = "Greater Hyderabad",
            subtitle = "Kukatpally, Madhapur, Jubilee/Banjara Hills, Secunderabad (zoom 11–14)",
            bounds = BoundingBox(17.560, 78.555, 17.345, 78.320),
            minZoom = 11,
            maxZoom = 14,
            approxSizeLabel = "~5–8 MB",
        ),
    )

    fun getDownloadedPackIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_DOWNLOADED_PACKS, emptySet())?.toSet() ?: emptySet()
    }

    fun markPackDownloaded(context: Context, packId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_DOWNLOADED_PACKS, emptySet()) ?: emptySet()) + packId
        prefs.edit().putStringSet(KEY_DOWNLOADED_PACKS, updated).apply()
    }

    fun clearAllOfflineData(context: Context) {
        val cacheDir = Configuration.getInstance().osmdroidTileCache
        if (cacheDir != null && cacheDir.exists()) {
            cacheDir.deleteRecursively()
            cacheDir.mkdirs()
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_DOWNLOADED_PACKS)
            .apply()
    }

    fun getCacheSizeLabel(): String {
        val bytes = directorySizeBytes(Configuration.getInstance().osmdroidTileCache)
        if (bytes < 1024L) return "0 MB"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb < 0.1) "< 0.1 MB" else String.format(Locale.US, "%.1f MB", mb)
    }

    private fun directorySizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun startDownload(
        mapView: MapView,
        pack: OfflineMapPack,
        onProgress: (completed: Int, total: Int) -> Unit,
        onFinished: (success: Boolean, errors: Int) -> Unit,
    ): CacheManager? {
        return runCatching {
            val manager = CacheManager(mapView)
            var maxTiles = manager.possibleTilesInArea(pack.bounds, pack.minZoom, pack.maxZoom).coerceAtLeast(1)
            val callback = object : CacheManager.CacheManagerCallback {
                override fun onTaskComplete() {
                    onFinished(true, 0)
                }

                override fun onTaskFailed(errors: Int) {
                    onFinished(errors < maxTiles / 2, errors)
                }

                override fun updateProgress(
                    progress: Int,
                    currentZoomLevel: Int,
                    zoomMin: Int,
                    zoomMax: Int,
                ) {
                    if (progress > maxTiles) maxTiles = progress
                    onProgress(progress, maxTiles)
                }

                override fun downloadStarted() {
                    onProgress(0, maxTiles)
                }

                override fun setPossibleTilesInArea(total: Int) {
                    if (total > 0) {
                        maxTiles = total
                        onProgress(0, total)
                    }
                }
            }
            manager.downloadAreaAsyncNoUI(
                mapView.context,
                pack.bounds,
                pack.minZoom,
                pack.maxZoom,
                callback,
            )
            manager
        }.getOrElse {
            onFinished(false, 1)
            null
        }
    }
}
