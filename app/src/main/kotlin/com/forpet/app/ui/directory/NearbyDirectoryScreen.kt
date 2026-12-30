package com.forpet.app.ui.directory

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.forpet.app.data.fixtures.HyderabadDirectory
import com.forpet.app.data.model.DirectoryAreaGroup
import com.forpet.app.data.model.DirectoryCategory
import com.forpet.app.data.model.DirectoryPlace
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.StatusPill
import com.forpet.app.ui.theme.ForpetElevation
import com.forpet.app.ui.theme.ForpetRadius
import com.forpet.app.ui.theme.LocalForpetColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.offline.OfflineRegion
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class QuickSearchChip(
    val label: String,
    val query: String,
    val icon: ImageVector,
    val accentColor: Color,
    val matchCategory: DirectoryCategory,
) {
    EMERGENCY("24/7 Emergency", "24/7 emergency vet", Icons.Outlined.LocalHospital, Color(0xFFD32F2F), DirectoryCategory.EMERGENCY_24_7),
    VET("Vet Clinic", "vet hospital", Icons.Outlined.Pets, Color(0xFF005A5B), DirectoryCategory.VET_HOSPITAL),
    STORE("Pet Store", "pet shop", Icons.Outlined.ShoppingBag, Color(0xFF6A4C93), DirectoryCategory.PET_STORE),
    GROOMING("Grooming", "pet grooming", Icons.Outlined.ContentCut, Color(0xFF9E622A), DirectoryCategory.GROOMING_BOARDING),
    PARK("Dog Park", "dog park", Icons.Outlined.Park, Color(0xFF2E7D32), DirectoryCategory.PARK_TRAINING),
}

private data class RouteInfo(
    val points: List<LatLng>,
    val distanceKm: Double,
    val durationMinutes: Int,
    val isRoadRoute: Boolean,
)

@Composable
fun NearbyDirectoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val semantic = LocalForpetColors.current

    // Search-first state: map starts clean with NO preloaded pins.
    var searchQuery by remember { mutableStateOf("") }
    var activeChip by remember { mutableStateOf<QuickSearchChip?>(null) }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<Pair<DirectoryPlace, Double>>>(emptyList()) }
    var selectedPlace by remember { mutableStateOf<DirectoryPlace?>(null) }

    // Live GPS state
    var userLocation by remember { mutableStateOf<LatLng?>(null) }
    var hasLocationPermission by remember { mutableStateOf(hasAnyLocationPermission(context)) }
    var isLocating by remember { mutableStateOf(false) }
    var recenterTrigger by remember { mutableIntStateOf(0) }

    // Route state (fetched only after user selects a specific shop/service)
    var routeInfo by remember { mutableStateOf<RouteInfo?>(null) }
    var routeLoading by remember { mutableStateOf(false) }

    // Vector map style + offline map state
    var mapStyle by remember { mutableStateOf(OfflineMapManager.getSelectedStyle(context)) }
    var mapReloadTrigger by remember { mutableIntStateOf(0) }
    var mapLoadIssue by remember { mutableStateOf<String?>(null) }
    var showStylePicker by remember { mutableStateOf(false) }
    var cameraCenter by remember { mutableStateOf<LatLng?>(null) }
    var searchCenterOverride by remember { mutableStateOf<LatLng?>(null) }
    var showOfflineDialog by remember { mutableStateOf(false) }
    var downloadedPacks by remember { mutableStateOf(OfflineMapManager.getDownloadedPackIds(context)) }
    var cacheSizeLabel by remember { mutableStateOf(OfflineMapManager.getCacheSizeLabel(context)) }
    var activeDownloadPackId by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf(0 to 1) }
    var downloadStatusMessage by remember { mutableStateOf<String?>(null) }
    var activeOfflineRegion by remember { mutableStateOf<OfflineRegion?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) isLocating = true
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        } else {
            isLocating = true
        }
    }

    DisposableEffect(hasLocationPermission, context) {
        if (!hasLocationPermission) return@DisposableEffect onDispose {}
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var bestFix: Location? = null
        fun acceptIfBetter(candidate: Location) {
            val prev = bestFix
            val isFresh = System.currentTimeMillis() - candidate.time <= 120_000L
            val prevIsStale = prev == null || (System.currentTimeMillis() - prev.time > 60_000L)
            val isMoreAccurate = prev == null || candidate.accuracy <= prev.accuracy || prevIsStale
            if (isFresh && isMoreAccurate) {
                bestFix = candidate
                userLocation = LatLng(candidate.latitude, candidate.longitude)
                isLocating = false
            }
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                acceptIfBetter(location)
            }

            @Deprecated("Deprecated in API 29")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        registerLocationUpdates(lm, listener) { initial ->
            if (initial != null) {
                bestFix = initial
                userLocation = LatLng(initial.latitude, initial.longitude)
                isLocating = false
            }
        }
        onDispose { runCatching { lm.removeUpdates(listener) } }
    }

    val referencePoint = searchCenterOverride ?: userLocation ?: OfflineMapManager.HYDERABAD_CENTER
    val effectiveQuery = searchQuery.trim()
    val hasActiveSearch = effectiveQuery.isNotEmpty() || activeChip != null
    val canSearchThisArea = hasActiveSearch &&
        selectedPlace == null &&
        cameraCenter != null &&
        distanceKmBetween(cameraCenter!!, referencePoint) > 0.6

    // Debounced low-latency search: instant local matches (0ms) + live Photon OSM search biased to GPS.
    LaunchedEffect(effectiveQuery, activeChip, referencePoint.latitude, referencePoint.longitude) {
        if (!hasActiveSearch) {
            searchResults = emptyList()
            selectedPlace = null
            routeInfo = null
            isSearching = false
            return@LaunchedEffect
        }

        // 1. Instant local matches so results appear with zero lag.
        val localMatches = matchLocalPlaces(effectiveQuery, activeChip, referencePoint)
        searchResults = localMatches

        // 2. Live low-latency Photon search around the user's GPS location.
        val remoteQuery = activeChip?.query ?: effectiveQuery
        if (remoteQuery.length < 2) {
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(220L)
        val liveMatches = fetchPhotonPlaces(remoteQuery, referencePoint, activeChip?.matchCategory)
        val merged = mergeAndRankPlaces(localMatches, liveMatches, referencePoint)
        searchResults = merged
        isSearching = false
    }

    // Fetch exact road route only after the user explicitly selects a shop/candidate.
    // Never draw a misleading straight line across buildings if routing fails.
    LaunchedEffect(userLocation, selectedPlace?.id) {
        val origin = userLocation
        val dest = selectedPlace
        routeInfo = null
        if (origin == null || dest == null) {
            routeLoading = false
            return@LaunchedEffect
        }
        routeLoading = true
        routeInfo = fetchOsrmRoute(origin, LatLng(dest.lat, dest.lng))
        routeLoading = false
    }

    // Only show pins on the map when the user has searched (no preloaded clutter!).
    val mapPlaces = remember(hasActiveSearch, searchResults, selectedPlace) {
        when {
            !hasActiveSearch -> emptyList()
            selectedPlace != null -> listOfNotNull(selectedPlace)
            else -> searchResults.map { it.first }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        MapLibreDirectoryMap(
            places = mapPlaces,
            userLocation = userLocation,
            selectedPlace = selectedPlace,
            routePoints = routeInfo?.points.orEmpty(),
            isRoadRoute = routeInfo?.isRoadRoute == true,
            mapStyle = mapStyle,
            recenterTrigger = recenterTrigger,
            reloadTrigger = mapReloadTrigger,
            onSelectPlace = { place ->
                keyboard?.hide()
                showStylePicker = false
                selectedPlace = place
            },
            onCameraMoved = { center, _ ->
                cameraCenter = center
            },
            onMapLoadIssueChange = { issue ->
                mapLoadIssue = issue
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Top floating Google Maps-style search bar + quick service chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(6.dp, RoundedCornerShape(28.dp)),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.border.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            if (selectedPlace != null) {
                                selectedPlace = null
                                routeInfo = null
                            } else {
                                onBack()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty() && activeChip == null) {
                            Text(
                                text = "Search shop, service, or area...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                activeChip = null
                                selectedPlace = null
                                routeInfo = null
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboard?.hide()
                                    selectedPlace = null
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else if (searchQuery.isNotEmpty() || activeChip != null) {
                        IconButton(
                            onClick = {
                                searchQuery = ""
                                activeChip = null
                                selectedPlace = null
                                routeInfo = null
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            cacheSizeLabel = OfflineMapManager.getCacheSizeLabel(context)
                            downloadedPacks = OfflineMapManager.getDownloadedPackIds(context)
                            showOfflineDialog = true
                        },
                    ) {
                        Icon(
                            imageVector = if (downloadedPacks.isNotEmpty()) Icons.Outlined.CheckCircle
                            else Icons.Outlined.CloudDownload,
                            contentDescription = "Offline maps",
                            tint = if (downloadedPacks.isNotEmpty()) semantic.success
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Quick search chips (trigger a live search instead of preloading everything)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickSearchChip.entries.forEach { chip ->
                    val isSelected = activeChip == chip
                    Surface(
                        modifier = Modifier
                            .shadow(if (isSelected) 4.dp else 2.dp, RoundedCornerShape(20.dp))
                            .clickable {
                                keyboard?.hide()
                                if (isSelected) {
                                    activeChip = null
                                    selectedPlace = null
                                    routeInfo = null
                                } else {
                                    searchQuery = ""
                                    activeChip = chip
                                    selectedPlace = null
                                    routeInfo = null
                                }
                            },
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) chip.accentColor else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) chip.accentColor else semantic.border.copy(alpha = 0.6f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = chip.icon,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else chip.accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = chip.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Non-blocking banner when map tiles fail or time out (offline / VPN / weak signal)
            androidx.compose.animation.AnimatedVisibility(
                visible = mapLoadIssue != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(4.dp, RoundedCornerShape(14.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = mapLoadIssue.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable {
                                    mapLoadIssue = null
                                    mapReloadTrigger += 1
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                        Text(
                            text = "Offline",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .clickable {
                                    cacheSizeLabel = OfflineMapManager.getCacheSizeLabel(context)
                                    downloadedPacks = OfflineMapManager.getDownloadedPackIds(context)
                                    showOfflineDialog = true
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Google Maps-style floating "Search this area" pill + top-right Layers FAB
            Box(modifier = Modifier.fillMaxWidth()) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = canSearchThisArea,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.border.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .shadow(6.dp, CircleShape)
                            .clickable {
                                searchCenterOverride = cameraCenter
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Search this area",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SmallFloatingActionButton(
                        onClick = { showStylePicker = !showStylePicker },
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(6.dp, CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Layers,
                            contentDescription = "Map style",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    AnimatedVisibility(visible = showStylePicker, enter = fadeIn(), exit = fadeOut()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, semantic.border.copy(alpha = 0.7f)),
                            modifier = Modifier.shadow(6.dp, RoundedCornerShape(16.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                MapStyleOption.entries.forEach { option ->
                                    val isSelected = option == mapStyle
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        modifier = Modifier.clickable {
                                            mapStyle = option
                                            OfflineMapManager.setSelectedStyle(context, option)
                                            showStylePicker = false
                                        },
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom overlay: Recenter button + Search prompt / Ranked candidates list / Selected destination card
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                SmallFloatingActionButton(
                    onClick = {
                        if (!hasLocationPermission) {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        } else {
                            isLocating = userLocation == null
                            recenterTrigger++
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = if (userLocation != null) Color(0xFF1A73E8) else MaterialTheme.colorScheme.onSurface,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(48.dp)
                        .shadow(6.dp, CircleShape),
                ) {
                    if (isLocating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF1A73E8),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MyLocation,
                            contentDescription = "My location",
                        )
                    }
                }
            }

            // State 1: Clean map prompt (no search yet)
            AnimatedVisibility(visible = !hasActiveSearch, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.border.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(6.dp, RoundedCornerShape(20.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = "Search to find nearby shops & services",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (userLocation != null) "Live GPS ready · sorted nearest first"
                                else "Type a shop, service, or tap a chip above",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // State 2: Results list (user searched, hasn't selected a candidate yet)
            AnimatedVisibility(visible = hasActiveSearch && selectedPlace == null, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.padding(vertical = 10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    isSearching && searchResults.isEmpty() -> "Searching nearby..."
                                    searchResults.isEmpty() -> "Our service is not available there yet"
                                    else -> "${searchResults.size} nearby results (nearest first)"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (searchResults.isNotEmpty()) {
                                Text(
                                    text = "Tap one",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        if (searchResults.isEmpty() && !isSearching) {
                            Text(
                                text = "No providers are available at this location right now. Try another area or check back soon.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 250.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                            ) {
                                itemsIndexed(searchResults, key = { _, pair -> pair.first.id }) { index, (place, km) ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = semantic.border.copy(alpha = 0.4f),
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                keyboard?.hide()
                                                selectedPlace = place
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (index == 0) MaterialTheme.colorScheme.primary else semantic.soft,
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.LocationOn,
                                                    contentDescription = null,
                                                    tint = if (index == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = place.name,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (index == 0) {
                                                    Text(
                                                        text = "Nearest",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                        ),
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = place.address.ifBlank { place.area },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = formatDistanceKm(km),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // State 3: Selected shop/service card with exact address, route ETA & Google Maps handoff
            selectedPlace?.let { place ->
                val isRoad = routeInfo?.isRoadRoute == true
                val km = routeInfo?.distanceKm ?: distanceKmBetween(referencePoint, LatLng(place.lat, place.lng))
                val etaMin = routeInfo?.durationMinutes ?: estimateDriveMinutes(km)
                val isNearest = searchResults.firstOrNull()?.first?.id == place.id
                PlaceDetailCard(
                    place = place,
                    isBestOption = isNearest,
                    distanceKm = km,
                    durationMinutes = etaMin,
                    hasGps = userLocation != null,
                    isRoadRoute = isRoad,
                    routeLoading = routeLoading,
                    onBackToResults = {
                        selectedPlace = null
                        routeInfo = null
                    },
                    onCall = { openPhoneOrMapsSearch(context, place) },
                    onDirections = { openTurnByTurnNavigation(context, userLocation, place) },
                )
            }
        }

        if (showOfflineDialog) {
            OfflineMapsDialog(
                downloadedPackIds = downloadedPacks,
                cacheSizeLabel = cacheSizeLabel,
                activePackId = activeDownloadPackId,
                progress = downloadProgress,
                statusMessage = downloadStatusMessage,
                onDownloadPack = { pack ->
                    downloadStatusMessage = null
                    activeDownloadPackId = pack.id
                    downloadProgress = 0 to 1
                    activeOfflineRegion = OfflineMapManager.startDownload(
                        context = context,
                        pack = pack,
                        style = mapStyle,
                        onProgress = { completed, total -> downloadProgress = completed to total },
                        onFinished = { success, errorMessage ->
                            activeOfflineRegion = null
                            activeDownloadPackId = null
                            if (success) {
                                downloadedPacks = OfflineMapManager.getDownloadedPackIds(context)
                                downloadStatusMessage = "${pack.title} vector map is ready offline!"
                            } else {
                                downloadStatusMessage = errorMessage?.takeIf { it.isNotBlank() }
                                    ?: "Download failed. Check internet and retry."
                            }
                            cacheSizeLabel = OfflineMapManager.getCacheSizeLabel(context)
                        },
                    )
                },
                onCancelDownload = {
                    activeOfflineRegion?.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    activeOfflineRegion = null
                    activeDownloadPackId = null
                    downloadStatusMessage = "Download cancelled."
                    cacheSizeLabel = OfflineMapManager.getCacheSizeLabel(context)
                },
                onClearCache = {
                    activeOfflineRegion?.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    activeOfflineRegion = null
                    activeDownloadPackId = null
                    OfflineMapManager.clearAllOfflineData(context) {
                        downloadedPacks = emptySet()
                        cacheSizeLabel = OfflineMapManager.getCacheSizeLabel(context)
                        downloadStatusMessage = "Offline vector cache cleared."
                    }
                },
                onDismiss = { showOfflineDialog = false },
            )
        }
    }
}

@Composable
private fun OfflineMapsDialog(
    downloadedPackIds: Set<String>,
    cacheSizeLabel: String,
    activePackId: String?,
    progress: Pair<Int, Int>,
    statusMessage: String?,
    onDownloadPack: (OfflineMapPack) -> Unit,
    onCancelDownload: () -> Unit,
    onClearCache: () -> Unit,
    onDismiss: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Offline maps",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Saved on phone: $cacheSizeLabel. Downloaded tiles, saved places & straight-line GPS distance work without internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OfflineMapManager.packs.forEach { pack ->
                    val isDone = pack.id in downloadedPackIds
                    val isDownloading = activePackId == pack.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = semantic.soft,
                        border = BorderStroke(1.dp, semantic.border.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = pack.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (isDone) "Ready" else pack.approxSizeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isDone) semantic.success else MaterialTheme.colorScheme.secondary,
                                )
                            }
                            Text(
                                text = pack.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (isDownloading) {
                                val total = progress.second.coerceAtLeast(1)
                                val frac = (progress.first.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                val pct = (frac * 100).roundToInt()
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Downloading $pct% (${progress.first}/$total)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    TextButton(onClick = onCancelDownload) {
                                        Text("Cancel", color = semantic.danger)
                                    }
                                }
                            } else {
                                ForpetSecondaryButton(
                                    text = if (isDone) "Re-download" else "Download offline",
                                    icon = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.CloudDownload,
                                    enabled = activePackId == null,
                                    onClick = { onDownloadPack(pack) },
                                )
                            }
                        }
                    }
                }
                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (downloadedPackIds.isNotEmpty() || cacheSizeLabel != "0 MB") {
                    TextButton(onClick = onClearCache, enabled = activePackId == null) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = semantic.danger,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear offline map cache", color = semantic.danger)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = MaterialTheme.colorScheme.primary)
            }
        },
    )
}

@Composable
private fun PlaceDetailCard(
    place: DirectoryPlace,
    isBestOption: Boolean,
    distanceKm: Double,
    durationMinutes: Int,
    hasGps: Boolean,
    isRoadRoute: Boolean,
    routeLoading: Boolean,
    onBackToResults: () -> Unit,
    onCall: () -> Unit,
    onDirections: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    val distLabel = formatDistanceKm(distanceKm)
    val prefix = if (hasGps && isRoadRoute) "" else "~"
    val suffix = when {
        routeLoading -> "Calculating route..."
        hasGps && isRoadRoute -> "$durationMinutes min · $distLabel road"
        else -> "$prefix$durationMinutes min · $prefix$distLabel direct"
    }

    ForpetCard(modifier = Modifier.shadow(ForpetElevation.high, RoundedCornerShape(ForpetRadius.md))) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isBestOption) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primary) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.AutoAwesome,
                                null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "NEAREST",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
                if (place.is24Hours) {
                    StatusPill(text = "Listed 24/7 · call to confirm", fg = semantic.error, bg = semantic.errorContainer)
                } else {
                    val safeLabel = if (place.category == DirectoryCategory.EMERGENCY_24_7) {
                        DirectoryCategory.VET_HOSPITAL.label
                    } else {
                        place.category.label
                    }
                    StatusPill(text = safeLabel, fg = MaterialTheme.colorScheme.primary, bg = semantic.soft)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = suffix,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Text(
                text = place.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp).size(15.dp),
                )
                Text(
                    text = if (place.address.isNotBlank() && place.address.contains(place.area, ignoreCase = true)) {
                        place.address
                    } else {
                        listOf(place.area, place.address).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            place.hoursNote?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            Text(
                text = "Approximate locality pin · verify exact location in Google Maps",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ForpetSecondaryButton(
                    text = if (place.phone != null) "Call" else "Find Phone",
                    icon = Icons.Outlined.Phone,
                    onClick = onCall,
                    modifier = Modifier.weight(1f),
                )
                ForpetPrimaryButton(
                    text = "Google Maps",
                    icon = Icons.Outlined.Navigation,
                    onClick = onDirections,
                    modifier = Modifier.weight(1.3f),
                )
            }

            TextButton(onClick = onBackToResults, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(
                    text = "See all nearby results",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun matchLocalPlaces(
    query: String,
    chip: QuickSearchChip?,
    origin: LatLng,
): List<Pair<DirectoryPlace, Double>> {
    val q = query.lowercase(Locale.ROOT)
    return HyderabadDirectory.places
        .filter { p ->
            when {
                chip != null -> when (chip) {
                    QuickSearchChip.EMERGENCY -> p.category == DirectoryCategory.EMERGENCY_24_7 || p.is24Hours
                    QuickSearchChip.VET -> p.category == DirectoryCategory.VET_HOSPITAL || p.category == DirectoryCategory.EMERGENCY_24_7
                    QuickSearchChip.STORE -> p.category == DirectoryCategory.PET_STORE
                    QuickSearchChip.GROOMING -> p.category == DirectoryCategory.GROOMING_BOARDING
                    QuickSearchChip.PARK -> p.category == DirectoryCategory.PARK_TRAINING
                }
                else -> p.name.lowercase(Locale.ROOT).contains(q) ||
                    p.area.lowercase(Locale.ROOT).contains(q) ||
                    p.address.lowercase(Locale.ROOT).contains(q) ||
                    p.category.label.lowercase(Locale.ROOT).contains(q)
            }
        }
        .map { it to distanceKmBetween(origin, LatLng(it.lat, it.lng)) }
        .filter { (_, km) -> km <= 40.0 }
        .sortedBy { it.second }
}

private suspend fun fetchPhotonPlaces(
    query: String,
    origin: LatLng,
    fallbackCategory: DirectoryCategory?,
): List<Pair<DirectoryPlace, Double>> = withContext(Dispatchers.IO) {
    runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val urlStr = "https://photon.komoot.io/api/?q=$encoded" +
            "&lat=${origin.latitude}&lon=${origin.longitude}&limit=12&lang=en"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4_000
            readTimeout = 4_000
            setRequestProperty("User-Agent", "forpet/1.0 (com.forpet.app)")
        }
        if (conn.responseCode != 200) return@withContext emptyList()
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val features = JSONObject(body).optJSONArray("features") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until features.length()) {
                val entry = runCatching {
                    val feat = features.getJSONObject(i)
                    val geom = feat.optJSONObject("geometry") ?: return@runCatching null
                    val coords = geom.optJSONArray("coordinates") ?: return@runCatching null
                    if (coords.length() < 2) return@runCatching null
                    val lng = coords.getDouble(0)
                    val lat = coords.getDouble(1)
                    if (!lat.isFinite() || !lng.isFinite() || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
                        return@runCatching null
                    }
                    val props = feat.optJSONObject("properties") ?: return@runCatching null
                    val name = props.optString("name").ifBlank { return@runCatching null }
                    val area = props.optString("district")
                        .ifBlank { props.optString("suburb") }
                        .ifBlank { props.optString("city") }
                        .ifBlank { "Nearby" }
                    val street = listOf(
                        props.optString("housenumber"),
                        props.optString("street"),
                        props.optString("city"),
                    ).filter { it.isNotBlank() }.joinToString(", ")
                    val osmVal = props.optString("osm_value").lowercase(Locale.ROOT)
                    val nameLower = name.lowercase(Locale.ROOT)
                    // Filter out obvious non-pet false positives from OSM substring matching (e.g. "Pettol Pump").
                    val isNoise = nameLower.contains("petrol") ||
                        nameLower.contains("pettol") ||
                        nameLower.contains("pump") ||
                        nameLower.contains("diesel") ||
                        nameLower.contains("fuel") ||
                        nameLower.contains("petty") ||
                        nameLower.contains("petals") ||
                        nameLower.contains("petroleum")
                    if (isNoise) return@runCatching null

                    val openingHours = props.optString("opening_hours").trim().lowercase(Locale.ROOT)
                    val isVerified24Hours = openingHours == "24/7"
                    val hasAnimalContext = osmVal.contains("vet") ||
                        osmVal.contains("pet") ||
                        osmVal.contains("animal") ||
                        nameLower.contains("vet") ||
                        nameLower.contains("pet") ||
                        nameLower.contains("animal") ||
                        nameLower.contains("paw") ||
                        nameLower.contains("dog") ||
                        nameLower.contains("cat")

                    val category = when {
                        isVerified24Hours && hasAnimalContext -> DirectoryCategory.EMERGENCY_24_7
                        osmVal.contains("vet") || ((osmVal.contains("hospital") || osmVal.contains("clinic")) && hasAnimalContext) ->
                            DirectoryCategory.VET_HOSPITAL
                        osmVal.contains("pet") || osmVal.contains("shop") -> DirectoryCategory.PET_STORE
                        osmVal.contains("park") || osmVal.contains("garden") -> DirectoryCategory.PARK_TRAINING
                        fallbackCategory != null && fallbackCategory != DirectoryCategory.EMERGENCY_24_7 -> fallbackCategory
                        else -> DirectoryCategory.GROOMING_BOARDING
                    }

                    val place = DirectoryPlace(
                        id = "osm-${props.optLong("osm_id", i.toLong())}-$name",
                        name = name,
                        area = area,
                        address = street.ifBlank { area },
                        category = category,
                        areaGroup = DirectoryAreaGroup.ALL,
                        lat = lat,
                        lng = lng,
                        is24Hours = isVerified24Hours,
                    )
                    val km = distanceKmBetween(origin, LatLng(lat, lng))
                    // Keep live results reasonably local (within 40 km of user).
                    if (km <= 40.0) place to km else null
                }.getOrNull()
                if (entry != null) add(entry)
            }
        }
    }.getOrDefault(emptyList())
}

private fun mergeAndRankPlaces(
    local: List<Pair<DirectoryPlace, Double>>,
    live: List<Pair<DirectoryPlace, Double>>,
    origin: LatLng,
): List<Pair<DirectoryPlace, Double>> {
    val combined = mutableListOf<Pair<DirectoryPlace, Double>>()
    val seenKeys = mutableSetOf<String>()
    (local + live).forEach { (place, _) ->
        val normName = place.name.trim().lowercase(Locale.ROOT)
        val latBucket = (place.lat * 1000).roundToInt()
        val lngBucket = (place.lng * 1000).roundToInt()
        val dedupeKey = "$normName|$latBucket|$lngBucket"
        if (seenKeys.add(place.id) && seenKeys.add(dedupeKey)) {
            combined.add(place to distanceKmBetween(origin, LatLng(place.lat, place.lng)))
        }
    }
    return combined.sortedBy { it.second }.take(20)
}

private fun createClusterBadgeBitmap(density: Float, count: Int): Bitmap {
    val bgColor = when {
        count >= 10 -> 0xFFD32F2F.toInt()
        count >= 5 -> 0xFF6A4C93.toInt()
        else -> 0xFF005A5B.toInt()
    }
    val sizeDp = when {
        count >= 10 -> 48f
        count >= 5 -> 42f
        else -> 38f
    }
    val size = (sizeDp * density).roundToInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    canvas.drawCircle(cx, cy, cx - 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (bgColor and 0x00FFFFFF) or 0x33000000 })
    canvas.drawCircle(cx, cy, cx - 5f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    canvas.drawCircle(cx, cy, cx - 7.5f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = 14f * density
    }
    canvas.drawText(count.toString(), cx, cy - (textPaint.descent() + textPaint.ascent()) / 2f, textPaint)
    return bmp
}

private fun createTeardropPinBitmap(
    context: Context,
    fillColor: Int,
    glyph: String,
    isSelected: Boolean,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val widthDp = if (isSelected) 46f else 34f
    val heightDp = if (isSelected) 58f else 44f
    val w = (widthDp * density).roundToInt()
    val h = (heightDp * density).roundToInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = w / 2f
    val radius = (if (isSelected) 16f else 11.5f) * density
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
    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; style = Paint.Style.STROKE; strokeWidth = (if (isSelected) 3f else 2.2f) * density })
    canvas.drawCircle(cx, cy, radius * 0.62f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = (if (isSelected) 15f else 11f) * density
    }
    canvas.drawText(glyph, cx, cy - (textPaint.descent() + textPaint.ascent()) / 2f, textPaint)
    return bmp
}

private fun createBlueUserDotBitmap(context: Context): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (44f * density).roundToInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    canvas.drawCircle(cx, cy, 18f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x331A73E8 })
    canvas.drawCircle(cx, cy, 10f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    canvas.drawCircle(cx, cy, 7.5f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1A73E8.toInt() })
    return bmp
}

private fun hasAnyLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

@SuppressLint("MissingPermission")
private fun registerLocationUpdates(
    lm: LocationManager,
    listener: LocationListener,
    onInitial: (Location?) -> Unit,
) {
    runCatching {
        val now = System.currentTimeMillis()
        val providers = buildList {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }
        val lastBest = providers.mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.filter { loc ->
            // Ignore stale cached locations older than 10 minutes.
            (now - loc.time) <= 10 * 60_000L
        }.minByOrNull { it.accuracy }
        onInitial(lastBest)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
            lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)
        ) {
            lm.requestLocationUpdates(LocationManager.FUSED_PROVIDER, 3_000L, 5f, listener)
        }
        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 3_000L, 5f, listener)
        }
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5_000L, 15f, listener)
        }
    }
}

private fun distanceKmBetween(a: LatLng, b: LatLng): Double {
    val results = FloatArray(1)
    Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, results)
    return results[0] / 1000.0
}

private fun estimateDriveMinutes(distanceKm: Double): Int = maxOf(2, (distanceKm / 22.0 * 60.0).roundToInt())

private fun formatDistanceKm(km: Double): String =
    if (km < 1.0) "${(km * 1000).roundToInt()} m"
    else String.format(Locale.US, "%.1f km", km)

private suspend fun fetchOsrmRoute(origin: LatLng, dest: LatLng): RouteInfo? =
    withContext(Dispatchers.IO) {
        val coords = "${origin.longitude},${origin.latitude};${dest.longitude},${dest.latitude}"
        val endpoints = listOf(
            "https://router.project-osrm.org/route/v1/driving/$coords?overview=full&geometries=geojson",
            "https://routing.openstreetmap.de/routed-car/route/v1/driving/$coords?overview=full&geometries=geojson",
        )
        for (urlStr in endpoints) {
            val result = runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6_000
                    readTimeout = 6_000
                    setRequestProperty("User-Agent", "forpet/1.0 (com.forpet.app)")
                    setRequestProperty("Accept", "application/json")
                }
                if (conn.responseCode != 200) {
                    val host = runCatching { URL(urlStr).host }.getOrDefault("routing")
                    android.util.Log.w("ForpetRoute", "HTTP ${conn.responseCode} from $host")
                    return@runCatching null
                }
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                if (json.optString("code") != "Ok") return@runCatching null
                val route = json.getJSONArray("routes").getJSONObject(0)
                val coordsArr = route.getJSONObject("geometry").getJSONArray("coordinates")
                val pts = buildList {
                    for (i in 0 until coordsArr.length()) {
                        val pair = coordsArr.getJSONArray(i)
                        add(LatLng(pair.getDouble(1), pair.getDouble(0)))
                    }
                }
                if (pts.size < 2) return@runCatching null
                val info = RouteInfo(
                    points = pts,
                    distanceKm = route.getDouble("distance") / 1000.0,
                    durationMinutes = maxOf(1, (route.getDouble("duration") / 60.0).roundToInt()),
                    isRoadRoute = true,
                )
                android.util.Log.d("ForpetRoute", "Loaded road route: ${info.points.size} pts, ${info.distanceKm} km, ${info.durationMinutes} min")
                info
            }.onFailure { err ->
                val host = runCatching { URL(urlStr).host }.getOrDefault("routing")
                android.util.Log.w("ForpetRoute", "Failed $host: ${err.message}")
            }.getOrNull()
            if (result != null) return@withContext result
        }
        null
    }

private fun copyAddressFallback(context: Context, place: DirectoryPlace, reason: String) {
    val label = buildString {
        append(place.name)
        if (place.area.isNotBlank()) {
            append(", ")
            append(place.area)
        }
        append(" (${place.lat}, ${place.lng})")
    }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Address", label))
    Toast.makeText(context, "$reason. Address copied.", Toast.LENGTH_LONG).show()
}

private fun openPhoneOrMapsSearch(context: Context, place: DirectoryPlace) {
    if (!place.phone.isNullOrBlank()) {
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(place.phone)}")))
        } catch (_: ActivityNotFoundException) {
            copyAddressFallback(context, place, "No phone app available")
        }
    } else {
        val q = Uri.encode("${place.name}, ${place.area}")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$q")))
        } catch (_: ActivityNotFoundException) {
            copyAddressFallback(context, place, "No maps or browser app available")
        }
    }
}

private fun openTurnByTurnNavigation(context: Context, origin: LatLng?, place: DirectoryPlace) {
    // Built-in Hyderabad directory entries use approximate locality pins, so route by
    // verified name + address query instead of sending the user to an approximate coordinate.
    val isApproxFixturePin = place.id.startsWith("dir-")
    val destinationQuery = if (isApproxFixturePin) {
        "${place.name}, ${place.address.ifBlank { place.area }}"
    } else {
        "${place.lat},${place.lng}"
    }
    val encodedDest = if (isApproxFixturePin) Uri.encode(destinationQuery) else destinationQuery
    val navUri = Uri.parse("google.navigation:q=$encodedDest&mode=d")
    val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
    }
    if (navIntent.resolveActivity(context.packageManager) != null) {
        try {
            context.startActivity(navIntent)
            return
        } catch (_: ActivityNotFoundException) {
            // Fall through to browser maps intent
        }
    }
    val originParam = origin?.let { "&origin=${it.latitude},${it.longitude}" }.orEmpty()
    try {
        context.startActivity(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/dir/?api=1$originParam&destination=$encodedDest&travelmode=driving"),
            ),
        )
    } catch (_: ActivityNotFoundException) {
        copyAddressFallback(context, place, "No maps or browser app available")
    }
}
