package com.forpet.app.ui.directory

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.forpet.app.data.model.DirectoryCategory
import com.forpet.app.data.model.DirectoryPlace
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.roundToInt

private const val SRC_PLACES = "forpet-places-src"
private const val SRC_ROUTE = "forpet-route-src"
private const val SRC_USER = "forpet-user-src"

private const val LAYER_ROUTE_CASING = "forpet-route-casing"
private const val LAYER_ROUTE_CORE = "forpet-route-core"
private const val LAYER_USER_HALO = "forpet-user-halo"
private const val LAYER_USER_DOT = "forpet-user-dot"
private const val LAYER_CLUSTER_CIRCLE = "forpet-cluster-circle"
private const val LAYER_CLUSTER_COUNT = "forpet-cluster-count"
private const val LAYER_PLACE_PIN = "forpet-place-pin"
private const val LAYER_PLACE_LABEL = "forpet-place-label"

/**
 * 60fps GPU-accelerated MapLibre Native vector map with OpenFreeMap styles,
 * clustered GeoJSON sources, high-contrast labeled pins, double-layered OSRM routing,
 * and smooth camera framing. Zero API key, zero watermark.
 */
@Composable
internal fun MapLibreDirectoryMap(
    places: List<DirectoryPlace>,
    userLocation: LatLng?,
    selectedPlace: DirectoryPlace?,
    routePoints: List<LatLng>,
    isRoadRoute: Boolean,
    mapStyle: MapStyleOption,
    recenterTrigger: Int,
    modifier: Modifier = Modifier,
    reloadTrigger: Int = 0,
    onSelectPlace: (DirectoryPlace) -> Unit,
    onCameraMoved: (center: LatLng, zoom: Double) -> Unit = { _, _ -> },
    onMapLoadIssueChange: (String?) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val placesById = remember(places) { places.associateBy { it.id } }

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var mapLoadGeneration by remember { mutableIntStateOf(0) }
    var mapFullyLoaded by remember { mutableStateOf(false) }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }

    // Forward full Android lifecycle to MapLibre MapView (required for GL/Vulkan surface).
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Initialize MapLibreMap once.
    LaunchedEffect(mapView) {
        mapView.addOnDidFinishLoadingMapListener {
            mapFullyLoaded = true
            onMapLoadIssueChange(null)
        }
        mapView.addOnDidFinishRenderingMapListener { fully ->
            if (fully) {
                mapFullyLoaded = true
                onMapLoadIssueChange(null)
            }
        }
        mapView.addOnDidFailLoadingMapListener {
            if (!mapFullyLoaded) {
                val hint = if (hasActiveNetwork(context)) {
                    "Map tiles couldn't load. Check connection/VPN or use Offline Map."
                } else {
                    "No internet connection. Download an Offline Map to browse offline."
                }
                onMapLoadIssueChange(hint)
            }
        }
        mapView.getMapAsync { map ->
            map.uiSettings.apply {
                isCompassEnabled = false
                isRotateGesturesEnabled = true
                isTiltGesturesEnabled = true
                isAttributionEnabled = true
                isLogoEnabled = false
            }
            map.cameraPosition = CameraPosition.Builder()
                .target(OfflineMapManager.HYDERABAD_CENTER)
                .zoom(13.2)
                .build()
            map.addOnCameraIdleListener {
                val target = map.cameraPosition.target
                if (target != null) {
                    onCameraMoved(target, map.cameraPosition.zoom)
                }
            }
            map.addOnMapClickListener { latLng ->
                val screenPt = map.projection.toScreenLocation(latLng)
                // 1) Tap on an unclustered place pin or its label -> select it
                val placeFeatures = map.queryRenderedFeatures(screenPt, LAYER_PLACE_PIN, LAYER_PLACE_LABEL)
                val tappedId = placeFeatures.firstOrNull()?.getStringProperty("id")
                if (!tappedId.isNullOrBlank()) {
                    placesById[tappedId]?.let {
                        onSelectPlace(it)
                        return@addOnMapClickListener true
                    }
                }
                // 2) Tap on a cluster -> zoom in smoothly
                val clusterFeatures = map.queryRenderedFeatures(screenPt, LAYER_CLUSTER_CIRCLE)
                val clusterGeom = clusterFeatures.firstOrNull()?.geometry() as? Point
                if (clusterGeom != null) {
                    val target = LatLng(clusterGeom.latitude(), clusterGeom.longitude())
                    val nextZoom = (map.cameraPosition.zoom + 2.0).coerceAtMost(16.5)
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(target, nextZoom), 400)
                    return@addOnMapClickListener true
                }
                false
            }
            mapRef = map
        }
    }

    // Load or switch vector style, install all overlay layers, and detect offline/timeout stalls.
    LaunchedEffect(mapRef, mapStyle, reloadTrigger) {
        val map = mapRef ?: return@LaunchedEffect
        loadedStyle = null
        mapFullyLoaded = false
        val gen = mapLoadGeneration + 1
        mapLoadGeneration = gen

        if (!hasActiveNetwork(context)) {
            onMapLoadIssueChange("No internet connection. Download an Offline Map or tap Retry.")
        } else {
            onMapLoadIssueChange(null)
        }

        map.setStyle(Style.Builder().fromUri(mapStyle.styleUrl)) { style ->
            if (mapLoadGeneration == gen) {
                installForpetLayers(context, style, isDark = mapStyle == MapStyleOption.DARK)
                loadedStyle = style
            }
        }

        delay(10_000L)
        if (mapLoadGeneration == gen && !mapFullyLoaded) {
            onMapLoadIssueChange(
                if (hasActiveNetwork(context)) {
                    "Map tiles are slow or timing out. Check connection/VPN or try Offline Map."
                } else {
                    "No internet connection. Download an Offline Map or tap Retry."
                },
            )
        }
    }

    // Keep GeoJSON sources synced with places, route, and GPS dot.
    LaunchedEffect(loadedStyle, places, selectedPlace, routePoints, isRoadRoute, userLocation) {
        val style = loadedStyle ?: return@LaunchedEffect
        updatePlacesSource(style, places, selectedPlace)
        updateRouteSource(style, if (isRoadRoute) routePoints else emptyList())
        updateUserSource(style, userLocation)
    }

    // Smart camera framing (keeps destination & route visible above the bottom sheet).
    val placesKey = remember(places) {
        places.joinToString("|") { "${it.id}:${(it.lat * 1000).roundToInt()}:${(it.lng * 1000).roundToInt()}" }
    }
    var framedFirstGpsFix by remember { mutableStateOf(false) }
    val hasUserFix = userLocation != null
    LaunchedEffect(mapRef, selectedPlace, placesKey, recenterTrigger, hasUserFix) {
        val map = mapRef ?: return@LaunchedEffect
        val isFirstFixTrigger = hasUserFix && !framedFirstGpsFix
        if (isFirstFixTrigger) {
            framedFirstGpsFix = true
        }
        val density = context.resources.displayMetrics.density
        val padSide = (48 * density).roundToInt()
        val padTop = (150 * density).roundToInt()
        val padBottom = (270 * density).roundToInt()
        val dest = selectedPlace?.let { LatLng(it.lat, it.lng) }
        val origin = userLocation
        when {
            dest != null && origin != null -> {
                val bounds = LatLngBounds.Builder().include(origin).include(dest).build()
                map.animateCamera(
                    CameraUpdateFactory.newLatLngBounds(bounds, padSide, padTop, padSide, padBottom),
                    500,
                )
            }
            dest != null -> {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(dest, 15.8), 450)
            }
            places.isNotEmpty() -> {
                // Frame tightly around the top 5 nearest results (plus user dot) so the map zooms
                // into the user's neighborhood instead of zooming out across all of Hyderabad.
                val nearest = if (origin != null) {
                    places.sortedBy {
                        val dLat = it.lat - origin.latitude
                        val dLng = it.lng - origin.longitude
                        dLat * dLat + dLng * dLng
                    }.take(5)
                } else {
                    places.take(5)
                }
                val builder = LatLngBounds.Builder()
                nearest.forEach { builder.include(LatLng(it.lat, it.lng)) }
                origin?.let { builder.include(it) }
                runCatching {
                    map.animateCamera(
                        CameraUpdateFactory.newLatLngBounds(builder.build(), padSide, padTop, padSide, padBottom),
                        500,
                    )
                }
            }
            origin != null -> {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(origin, 14.5), 450)
            }
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
    )
}

private fun hasActiveNetwork(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

private fun installForpetLayers(context: Context, style: Style, isDark: Boolean) {
    // Register crisp category pin images
    val iconSpecs = listOf(
        "pin-emergency" to (0xFFD32F2F.toInt() to "+"),
        "pin-vet" to (0xFF005A5B.toInt() to "V"),
        "pin-store" to (0xFF6A4C93.toInt() to "S"),
        "pin-groom" to (0xFF9E622A.toInt() to "G"),
        "pin-park" to (0xFF2E7D32.toInt() to "P"),
    )
    for ((key, spec) in iconSpecs) {
        style.addImage(key, createVectorPinBitmap(context, spec.first, spec.second, isSelected = false))
        style.addImage("$key-selected", createVectorPinBitmap(context, spec.first, spec.second, isSelected = true))
    }

    // 1) Route source & double-layered Uber/Google-style route line
    style.addSource(GeoJsonSource(SRC_ROUTE, FeatureCollection.fromFeatures(emptyList())))
    style.addLayer(
        LineLayer(LAYER_ROUTE_CASING, SRC_ROUTE).withProperties(
            PropertyFactory.lineColor(if (isDark) "#0F172A" else "#FFFFFF"),
            PropertyFactory.lineWidth(10f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        LineLayer(LAYER_ROUTE_CORE, SRC_ROUTE).withProperties(
            PropertyFactory.lineColor(if (isDark) "#38BDF8" else "#1A73E8"),
            PropertyFactory.lineWidth(6f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )

    // 2) User location blue dot + soft halo
    style.addSource(GeoJsonSource(SRC_USER, FeatureCollection.fromFeatures(emptyList())))
    style.addLayer(
        CircleLayer(LAYER_USER_HALO, SRC_USER).withProperties(
            PropertyFactory.circleRadius(18f),
            PropertyFactory.circleColor("#1A73E8"),
            PropertyFactory.circleOpacity(0.18f),
        ),
    )
    style.addLayer(
        CircleLayer(LAYER_USER_DOT, SRC_USER).withProperties(
            PropertyFactory.circleRadius(7f),
            PropertyFactory.circleColor("#1A73E8"),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2.6f),
        ),
    )

    // 3) Places GeoJSON source (clustering off so <= 20 neighborhood pins show directly with clear names)
    style.addSource(
        GeoJsonSource(
            SRC_PLACES,
            FeatureCollection.fromFeatures(emptyList()),
            GeoJsonOptions().withCluster(false),
        ),
    )

    // Cluster bubbles colored by density (kept ready if clustering is re-enabled at larger scale)
    val pointCount = Expression.toNumber(Expression.get("point_count"))
    style.addLayer(
        CircleLayer(LAYER_CLUSTER_CIRCLE, SRC_PLACES).apply {
            setFilter(Expression.has("point_count"))
            setProperties(
                PropertyFactory.circleColor(
                    Expression.step(
                        pointCount,
                        Expression.color(0xFF005A5B.toInt()),
                        Expression.stop(5, Expression.color(0xFF6A4C93.toInt())),
                        Expression.stop(10, Expression.color(0xFFD32F2F.toInt())),
                    ),
                ),
                PropertyFactory.circleRadius(
                    Expression.step(
                        pointCount,
                        Expression.literal(18f),
                        Expression.stop(5, Expression.literal(21f)),
                        Expression.stop(10, Expression.literal(24f)),
                    ),
                ),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.5f),
            )
        },
    )

    // Cluster count numbers (explicit OpenFreeMap Noto Sans Bold font!)
    style.addLayer(
        SymbolLayer(LAYER_CLUSTER_COUNT, SRC_PLACES).apply {
            setFilter(Expression.has("point_count"))
            setProperties(
                PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                PropertyFactory.textField(Expression.get("point_count_abbreviated")),
                PropertyFactory.textSize(13f),
                PropertyFactory.textColor("#FFFFFF"),
                PropertyFactory.textIgnorePlacement(true),
                PropertyFactory.textAllowOverlap(true),
            )
        },
    )

    // Unclustered teardrop pins
    style.addLayer(
        SymbolLayer(LAYER_PLACE_PIN, SRC_PLACES).apply {
            setFilter(Expression.not(Expression.has("point_count")))
            setProperties(
                PropertyFactory.iconImage(Expression.get("iconKey")),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            )
        },
    )

    // Crisp place name labels with OpenFreeMap's Noto Sans Bold font + auto-placement beside/below pins
    style.addLayer(
        SymbolLayer(LAYER_PLACE_LABEL, SRC_PLACES).apply {
            setFilter(Expression.not(Expression.has("point_count")))
            setProperties(
                PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                PropertyFactory.textField(Expression.get("name")),
                PropertyFactory.textSize(12.5f),
                PropertyFactory.textColor(if (isDark) "#F8FAFC" else "#1F2937"),
                PropertyFactory.textHaloColor(if (isDark) "#0F172A" else "#FFFFFF"),
                PropertyFactory.textHaloWidth(2.2f),
                PropertyFactory.textVariableAnchor(
                    arrayOf(
                        Property.TEXT_ANCHOR_LEFT,
                        Property.TEXT_ANCHOR_RIGHT,
                        Property.TEXT_ANCHOR_TOP,
                        Property.TEXT_ANCHOR_BOTTOM,
                    ),
                ),
                PropertyFactory.textRadialOffset(1.05f),
                PropertyFactory.textMaxWidth(11f),
                PropertyFactory.textOptional(true),
            )
        },
    )
}

private fun updatePlacesSource(
    style: Style,
    places: List<DirectoryPlace>,
    selectedPlace: DirectoryPlace?,
) {
    val src = style.getSourceAs<GeoJsonSource>(SRC_PLACES) ?: return
    val features = places.map { place ->
        val baseKey = when (place.category) {
            DirectoryCategory.EMERGENCY_24_7 -> "pin-emergency"
            DirectoryCategory.VET_HOSPITAL -> "pin-vet"
            DirectoryCategory.PET_STORE -> "pin-store"
            DirectoryCategory.GROOMING_BOARDING -> "pin-groom"
            DirectoryCategory.PARK_TRAINING -> "pin-park"
        }
        val iconKey = if (place.id == selectedPlace?.id) "$baseKey-selected" else baseKey
        Feature.fromGeometry(Point.fromLngLat(place.lng, place.lat)).apply {
            addStringProperty("id", place.id)
            addStringProperty("name", place.name)
            addStringProperty("iconKey", iconKey)
        }
    }
    src.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun updateRouteSource(style: Style, points: List<LatLng>) {
    val src = style.getSourceAs<GeoJsonSource>(SRC_ROUTE) ?: return
    if (points.size < 2) {
        src.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        return
    }
    val line = LineString.fromLngLats(points.map { Point.fromLngLat(it.longitude, it.latitude) })
    src.setGeoJson(Feature.fromGeometry(line))
}

private fun updateUserSource(style: Style, loc: LatLng?) {
    val src = style.getSourceAs<GeoJsonSource>(SRC_USER) ?: return
    if (loc == null) {
        src.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    } else {
        src.setGeoJson(Feature.fromGeometry(Point.fromLngLat(loc.longitude, loc.latitude)))
    }
}

private fun createVectorPinBitmap(
    context: Context,
    fillColor: Int,
    glyph: String,
    isSelected: Boolean,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val widthDp = if (isSelected) 44f else 32f
    val heightDp = if (isSelected) 54f else 40f
    val w = (widthDp * density).roundToInt()
    val h = (heightDp * density).roundToInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = w / 2f
    val radius = (if (isSelected) 15f else 11f) * density
    val cy = radius + 4f * density
    val tipY = h - 3f * density

    canvas.drawOval(
        RectF(cx - radius * 0.45f, tipY - 3f * density, cx + radius * 0.45f, tipY + 2f * density),
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x40000000 },
    )
    val path = Path().apply {
        addCircle(cx, cy, radius, Path.Direction.CW)
        moveTo(cx - radius * 0.85f, cy + radius * 0.45f)
        lineTo(cx, tipY)
        lineTo(cx + radius * 0.85f, cy + radius * 0.45f)
        close()
    }
    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor; style = Paint.Style.FILL })
    canvas.drawPath(
        path,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = (if (isSelected) 2.8f else 2.2f) * density
        },
    )
    canvas.drawCircle(cx, cy, radius * 0.6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = (if (isSelected) 14f else 10.5f) * density
    }
    canvas.drawText(glyph, cx, cy - (textPaint.descent() + textPaint.ascent()) / 2f, textPaint)
    return bmp
}
