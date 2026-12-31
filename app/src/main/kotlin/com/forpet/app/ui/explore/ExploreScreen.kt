package com.forpet.app.ui.explore

import com.forpet.app.ui.components.*
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.activity.compose.BackHandler
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import com.forpet.app.data.fixtures.HyderabadDirectory
import com.forpet.app.data.model.DirectoryCategory
import com.forpet.app.data.model.DirectoryPlace
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.location.LocationHelper
import com.forpet.app.data.model.DeviceCoordinates
import com.forpet.app.data.model.ProviderSort
import com.forpet.app.data.model.ServiceType
import com.forpet.app.ui.ExploreUiState
import com.forpet.app.ui.ForpetAppState
import com.forpet.app.ui.ForpetViewModel
import com.forpet.app.ui.components.ErrorRetryCard
import com.forpet.app.ui.components.ForpetEmptyState
import com.forpet.app.ui.components.ForpetLogo
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTopBar
import com.forpet.app.ui.components.ProviderCard
import com.forpet.app.ui.components.ShimmerProviderCard
import com.forpet.app.ui.components.StreetBannerIllustration
import com.forpet.app.ui.filterProviders
import com.forpet.app.ui.theme.ForpetElevation
import com.forpet.app.ui.theme.ForpetRadius
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors

private val QuickSuggestions = listOf("Kukatpally", "Grooming", "Banjara Hills", "Vet", "Boarding", "KPHB")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: ForpetAppState,
    savedOnly: Boolean = false,
    onBack: (() -> Unit)? = null,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onFilterChange: (ServiceType?) -> Unit,
    onSortChange: (ProviderSort) -> Unit = {},
    onToggleSaved: (String) -> Unit = {},
    onRefresh: () -> Unit,
    onOpenNearby: () -> Unit,
    onOpenProvider: (String) -> Unit,
    onRefreshLocation: (() -> Unit)? = null,
    onUpdateUserLocation: ((DeviceCoordinates?, String?) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModelStoreOwner = LocalViewModelStoreOwner.current
    val forpetViewModel: ForpetViewModel? = viewModelStoreOwner?.let { viewModel(it) }
    val refreshLocationAction: () -> Unit = onRefreshLocation ?: {
        forpetViewModel?.refreshUserLocation(context)
    }
    val updateUserLocationAction: (DeviceCoordinates?, String?) -> Unit = onUpdateUserLocation ?: { coords, reason ->
        forpetViewModel?.updateUserLocation(coords, reason)
    }

    val semantic = LocalForpetColors.current
    var searchFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    BackHandler(enabled = searchFocused) { focusManager.clearFocus() }
    val pull = rememberPullToRefreshState()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var hasRequestedLocationThisSession by rememberSaveable { mutableStateOf(false) }
    var hasDeniedLocationInSession by rememberSaveable { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            LocationHelper.hasLocationPermission(context)
        if (granted) {
            hasDeniedLocationInSession = false
            refreshLocationAction()
        } else {
            hasDeniedLocationInSession = true
            updateUserLocationAction(
                null,
                "Location permission denied — sorting by default area order.",
            )
        }
    }

    fun requestOrRefreshLocation(forcePrompt: Boolean) {
        if (LocationHelper.hasLocationPermission(context)) {
            refreshLocationAction()
        } else if (forcePrompt || !hasRequestedLocationThisSession) {
            hasRequestedLocationThisSession = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        } else if (state.locationFallbackReason == null) {
            updateUserLocationAction(
                null,
                "Location permission off — sorting by default area order.",
            )
        }
    }

    fun enableLocationFromBanner() {
        if (LocationHelper.hasLocationPermission(context)) {
            refreshLocationAction()
            return
        }
        val activity = context.findActivity()
        val canShowRationale = activity != null && (
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) ||
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        if (hasDeniedLocationInSession && !canShowRationale && activity != null) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            }
        } else {
            hasRequestedLocationThisSession = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    LaunchedEffect(state.selectedSort) {
        if (!savedOnly && state.selectedSort == ProviderSort.NEAREST && state.userLocation == null) {
            requestOrRefreshLocation(forcePrompt = false)
        }
    }

    DisposableEffect(lifecycleOwner, state.selectedSort, state.userLocation, savedOnly) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                !savedOnly &&
                state.selectedSort == ProviderSort.NEAREST &&
                state.userLocation == null &&
                LocationHelper.hasLocationPermission(context)
            ) {
                refreshLocationAction()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isRefreshing = when (val es = state.exploreState) {
        is ExploreUiState.Loaded -> es.isRefreshing
        is ExploreUiState.Error -> es.isRefreshing
        ExploreUiState.Loading -> false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (savedOnly) {
            ForpetTopBar(title = "Saved providers", onBack = onBack)
        }

        // Keep the text field mounted while the rest of the header collapses.
        Surface(
            color = MaterialTheme.colorScheme.background,
            shadowElevation = ForpetElevation.low,
            modifier = Modifier.fillMaxWidth().animateContentSize(tween(220)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ForpetSpacing.sm, bottom = ForpetSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                if (!savedOnly && !searchFocused) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ForpetSpacing.lg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ForpetLogo(markSize = 32.dp, fontSize = 26.sp)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { requestOrRefreshLocation(forcePrompt = true) }
                                .padding(horizontal = ForpetSpacing.sm, vertical = ForpetSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (state.userLocation != null) "Near you" else "All areas",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                // Search bar + Sort menu button row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ForpetSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                ) {
                    if (searchFocused) {
                        IconButton(onClick = { focusManager.clearFocus() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Exit search")
                        }
                    }
                    SearchBarInput(
                        query = state.searchQuery,
                        onQueryChange = onSearchChange,
                        onFocusChanged = { searchFocused = it },
                        onSubmit = {
                            if (state.searchQuery.isNotBlank()) onSearchSubmit(state.searchQuery)
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (!savedOnly && !searchFocused) {
                        Box {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = if (state.selectedSort == ProviderSort.RECOMMENDED) {
                                    semantic.input
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                border = BorderStroke(1.dp, semantic.border),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable { sortMenuExpanded = true },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = ForpetSpacing.md),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Sort,
                                        contentDescription = "Sort providers",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = when (state.selectedSort) {
                                            ProviderSort.RECOMMENDED -> "Sort"
                                            else -> state.selectedSort.label
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                            ) {
                                ProviderSort.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                fontWeight = if (option == state.selectedSort) FontWeight.Bold else FontWeight.Normal,
                                                color = if (option == state.selectedSort) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        },
                                        onClick = {
                                            val alreadyNearest = state.selectedSort == ProviderSort.NEAREST
                                            onSortChange(option)
                                            sortMenuExpanded = false
                                            if (option == ProviderSort.NEAREST && alreadyNearest) {
                                                requestOrRefreshLocation(forcePrompt = true)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Recent searches & word suggestions when focused or typing
                if (!savedOnly && searchFocused) {
                    val suggestions = QuickSuggestions.filter {
                        state.searchQuery.isBlank() || it.contains(state.searchQuery, ignoreCase = true)
                    }
                    if (state.recentSearches.isNotEmpty() || suggestions.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                            if (state.recentSearches.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = ForpetSpacing.lg),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Recent searches",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(
                                        onClick = onClearRecentSearches,
                                        contentPadding = PaddingValues(horizontal = ForpetSpacing.sm, vertical = 0.dp),
                                    ) {
                                        Text("Clear", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = ForpetSpacing.lg),
                                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                            ) {
                                state.recentSearches.forEach { term ->
                                    SuggestionChipPill(
                                        text = term,
                                        icon = Icons.Outlined.History,
                                        onClick = {
                                            onSearchChange(term)
                                            onSearchSubmit(term)
                                            focusManager.clearFocus()
                                        },
                                    )
                                }
                                suggestions.forEach { term ->
                                    if (state.recentSearches.none { it.equals(term, ignoreCase = true) }) {
                                        SuggestionChipPill(
                                            text = term,
                                            icon = null,
                                            onClick = {
                                                val matchedService = ServiceType.entries.firstOrNull {
                                                    it.label.equals(term, ignoreCase = true) ||
                                                        it.id.equals(term, ignoreCase = true)
                                                }
                                                if (matchedService != null) {
                                                    onSearchChange("")
                                                    onFilterChange(matchedService)
                                                } else {
                                                    onSearchChange(term)
                                                    onSearchSubmit(term)
                                                }
                                                focusManager.clearFocus()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Give the keyboard and live results room on compact displays.
                if (!searchFocused) Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = ForpetSpacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                ) {
                    CategoryTile(
                        label = "All",
                        icon = Icons.Outlined.GridView,
                        tintIndex = 1,
                        selected = state.selectedServiceFilter == null,
                        onClick = { onFilterChange(null) },
                    )
                    ServiceType.entries.forEach { type ->
                        CategoryTile(
                            label = type.label,
                            icon = type.icon,
                            tintIndex = type.tintIndex,
                            selected = state.selectedServiceFilter == type,
                            onClick = {
                                onFilterChange(if (state.selectedServiceFilter == type) null else type)
                            },
                        )
                    }
                }
            }
        }

        val showLocationFallbackBanner =
            !savedOnly && state.selectedSort == ProviderSort.NEAREST && state.userLocation == null

        // Scrollable body
        PullToRefreshBox(
            state = pull,
            indicator = {
                if (isRefreshing || pull.distanceFraction > 0f) {
                    Surface(Modifier.align(Alignment.TopCenter).offset {
                        IntOffset(0, if (isRefreshing) 0 else ((pull.distanceFraction.coerceAtMost(1f) - 1f) * 78.dp.toPx()).toInt())
                    }, shape = androidx.compose.foundation.shape.CircleShape, shadowElevation = 3.dp) {
                        Puppy(Modifier.size(78.dp), if (isRefreshing) PupPose.Jump else PupPose.Stretch) {
                            pull.distanceFraction
                        }
                    }
                }
            },
            isRefreshing = isRefreshing,
            onRefresh = {
                if (!savedOnly && state.selectedSort == ProviderSort.NEAREST && LocationHelper.hasLocationPermission(context)) {
                    refreshLocationAction()
                }
                onRefresh()
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            when (val es = state.exploreState) {
                ExploreUiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(ForpetSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                    ) {
                        if (!savedOnly && !searchFocused) NearbyBanner(onOpenNearby = onOpenNearby)
                        if (showLocationFallbackBanner) {
                            LocationFallbackBanner(
                                reason = state.locationFallbackReason,
                                hasPermission = LocationHelper.hasLocationPermission(context),
                                onEnableLocation = ::enableLocationFromBanner,
                            )
                        }
                        PuppyLoader()
                        repeat(2) { ShimmerProviderCard() }
                    }
                }

                is ExploreUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(ForpetSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                    ) {
                        if (!savedOnly && !searchFocused) NearbyBanner(onOpenNearby = onOpenNearby)
                        if (showLocationFallbackBanner) {
                            LocationFallbackBanner(
                                reason = state.locationFallbackReason,
                                hasPermission = LocationHelper.hasLocationPermission(context),
                                onEnableLocation = ::enableLocationFromBanner,
                            )
                        }
                        ErrorRetryCard(
                            title = "Couldn't load providers",
                            message = es.message,
                            onRetry = onRefresh,
                        )
                    }
                }

                is ExploreUiState.Loaded -> {
                    val filtered = filterProviders(
                        providers = es.providers,
                        query = state.searchQuery,
                        serviceType = state.selectedServiceFilter,
                        sort = state.selectedSort,
                        savedOnly = if (savedOnly) state.savedProviderIds else null,
                        userLocation = state.userLocation,
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val twoColumns = maxWidth >= 600.dp

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(ForpetSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                        ) {
                            if (!savedOnly && !searchFocused) {
                                item(key = "welcome") {
                                    WelcomeBanner(state.profile?.name, state.pets.firstOrNull()?.name, onOpenNearby)
                                }
                            }
                            if (showLocationFallbackBanner) {
                                item {
                                    LocationFallbackBanner(
                                        reason = state.locationFallbackReason,
                                        hasPermission = LocationHelper.hasLocationPermission(context),
                                        onEnableLocation = ::enableLocationFromBanner,
                                    )
                                }
                            }

                            val directoryFallback = if (savedOnly) {
                                emptyList()
                            } else {
                                filterDirectoryFallback(
                                    query = state.searchQuery,
                                    serviceFilter = state.selectedServiceFilter,
                                    userLocation = state.userLocation,
                                )
                            }

                            if (filtered.isNotEmpty()) {
                                item(key = "bookable-providers-header") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Bookable providers (${filtered.size})",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onBackground,
                                            )
                                            Text(
                                                text = "Booking allowed — request can be sent, service is not guaranteed until confirmed.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        StatusPill(
                                            text = "Booking allowed",
                                            fg = semantic.confirmedFg,
                                            bg = semantic.confirmedBg,
                                        )
                                    }
                                }
                                if (twoColumns) {
                                    val rows = filtered.chunked(2)
                                    items(rows, key = { it.joinToString("-") { p -> p.id } }) { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                                        ) {
                                            pair.forEach { provider ->
                                                ProviderCard(
                                                    provider = provider,
                                                    isSaved = provider.id in state.savedProviderIds,
                                                    onToggleSaved = { onToggleSaved(provider.id) },
                                                    onClick = { onOpenProvider(provider.id) },
                                                    distanceKm = Formatters.providerDistanceKm(provider, state.userLocation),
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (pair.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                } else {
                                    items(filtered, key = { it.id }) { provider ->
                                        ProviderCard(
                                            provider = provider,
                                            isSaved = provider.id in state.savedProviderIds,
                                            onToggleSaved = { onToggleSaved(provider.id) },
                                            onClick = { onOpenProvider(provider.id) },
                                            distanceKm = Formatters.providerDistanceKm(provider, state.userLocation),
                                        )
                                    }
                                }
                            }

                            if (directoryFallback.isNotEmpty()) {
                                item(key = "directory-fallback-header") {
                                    ForpetCard {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = if (filtered.isEmpty()) {
                                                    "Bookable providers are onboarding soon"
                                                } else {
                                                    "More nearby clinics, stores & groomers"
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = if (directoryFallback.size > 12) {
                                                    "Showing 12 of ${directoryFallback.size} nearby Hyderabad clinics, stores & groomers (call or directions — not booked in-app)."
                                                } else {
                                                    "Showing ${directoryFallback.size} nearby Hyderabad clinics, stores & groomers (call or directions — not booked in-app)."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                ForpetPrimaryButton(
                                                    text = "Open Map",
                                                    icon = Icons.Outlined.Map,
                                                    onClick = onOpenNearby,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                ForpetSecondaryButton(
                                                    text = "Refresh",
                                                    onClick = onRefresh,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                                items(directoryFallback.take(12), key = { "dir-${it.id}" }) { place ->
                                    val km = state.userLocation?.let {
                                        Formatters.haversineDistanceKm(it.lat, it.lng, place.lat, place.lng)
                                    }
                                    DirectoryFallbackCard(
                                        place = place,
                                        distanceLabel = Formatters.formatDistanceKm(km),
                                        onCall = { phone -> safeExploreDial(context, phone) },
                                        onDirections = { safeExploreMaps(context, it) },
                                    )
                                }
                            } else if (filtered.isEmpty()) {
                                item {
                                    val hasActiveFilters = state.searchQuery.isNotBlank() || state.selectedServiceFilter != null
                                    val noSavedAtAll = savedOnly && state.savedProviderIds.isEmpty()
                                    val emptyTitle = when {
                                        noSavedAtAll -> "No saved providers yet"
                                        savedOnly && hasActiveFilters -> "No saved providers match this filter"
                                        state.searchQuery.isNotBlank() ->
                                            "No providers in \"${state.searchQuery.trim()}\" yet"
                                        !hasActiveFilters -> "No providers in your area yet"
                                        else -> "No providers match this filter"
                                    }
                                    val emptyMessage = when {
                                        noSavedAtAll -> "Tap the heart on a provider to save it here."
                                        savedOnly && hasActiveFilters -> "Clear your search or filter to see saved providers."
                                        else -> "Try another area or filter."
                                    }
                                    ForpetEmptyState(
                                        icon = if (noSavedAtAll) Icons.Outlined.LocationOn else Icons.Outlined.Search,
                                        title = emptyTitle,
                                        showPuppy = noSavedAtAll || searchFocused,
                                        message = emptyMessage,
                                        tintIndex = if (noSavedAtAll) 4 else 1,
                                        actionLabel = when {
                                            noSavedAtAll -> null
                                            hasActiveFilters -> "Clear filters"
                                            else -> "Refresh"
                                        },
                                        onAction = when {
                                            noSavedAtAll -> null
                                            hasActiveFilters -> {
                                                {
                                                    onSearchChange("")
                                                    onFilterChange(null)
                                                }
                                            }
                                            else -> onRefresh
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(
    label: String,
    icon: ImageVector,
    tintIndex: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    val (tintBg, tintFg) = semantic.categoryTints[tintIndex.mod(semantic.categoryTints.size)]
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, semantic.border),
        modifier = Modifier
            .widthIn(min = 74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = ForpetSpacing.sm, vertical = ForpetSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                        else tintBg,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else tintFg,
                    modifier = Modifier.size(18.dp).selectionPop(selected, tintIndex),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SuggestionChipPill(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = semantic.soft,
        border = BorderStroke(1.dp, semantic.border),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ForpetSpacing.md, vertical = ForpetSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LocationFallbackBanner(
    reason: String?,
    hasPermission: Boolean,
    onEnableLocation: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = semantic.soft,
        border = BorderStroke(1.dp, semantic.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ForpetSpacing.md, vertical = ForpetSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = reason?.takeIf { it.isNotBlank() }
                    ?: "Sorting by default area order. Enable location for exact distances.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onEnableLocation,
                contentPadding = PaddingValues(horizontal = ForpetSpacing.sm, vertical = 0.dp),
            ) {
                Text(
                    text = if (hasPermission) "Retry GPS" else "Enable location",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun WelcomeBanner(owner: String?, pet: String?, onOpenNearby: () -> Unit) {
    val semantic = LocalForpetColors.current
    val first = owner?.trim()?.substringBefore(' ').orEmpty()
    val greeting = when (java.time.LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(ForpetRadius.md)).background(semantic.mint)
        .clickable(onClick = onOpenNearby)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(if (first.isBlank()) greeting else "$greeting, $first",
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(if (pet.isNullOrBlank()) "Find care for your pet" else "How’s $pet today?",
                    style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(Modifier.clip(RoundedCornerShape(14.dp))
                    .heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("24/7 vets & stores nearby", color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Puppy(Modifier.size(96.dp).align(Alignment.Bottom).offset(y = 10.dp))
        }
    }
}

@Composable
private fun NearbyBanner(onOpenNearby: () -> Unit) {
    val semantic = LocalForpetColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 116.dp)
            .clip(RoundedCornerShape(ForpetRadius.md))
            .background(semantic.mint)
            .clickable(onClick = onOpenNearby),
    ) {
        StreetBannerIllustration(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(152.dp)
                .height(112.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
        ) {
            Text(
                text = "Vets & stores nearby",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "24/7 clinics, stores, and dog parks",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(ForpetSpacing.xs))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = "Open nearby directory",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SearchBarInput(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalForpetColors.current
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(ForpetRadius.lg))
            .background(semantic.input)
            .padding(
                start = ForpetSpacing.lg,
                end = ForpetSpacing.xs,
                top = ForpetSpacing.xs,
                bottom = ForpetSpacing.xs,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = "Search providers or area...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { onFocusChanged(it.isFocused) },
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Clear search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun filterDirectoryFallback(
    query: String,
    serviceFilter: ServiceType?,
    userLocation: com.forpet.app.data.model.DeviceCoordinates?,
): List<DirectoryPlace> {
    val q = query.trim().lowercase()
    return HyderabadDirectory.places
        .filter { place ->
            val matchesService = when (serviceFilter) {
                null -> true
                ServiceType.VET -> place.category == DirectoryCategory.VET_HOSPITAL ||
                    place.category == DirectoryCategory.EMERGENCY_24_7
                ServiceType.GROOMING, ServiceType.BOARDING, ServiceType.SITTING ->
                    place.category == DirectoryCategory.GROOMING_BOARDING
                ServiceType.TRAINING, ServiceType.WALKING ->
                    place.category == DirectoryCategory.PARK_TRAINING
            }
            val matchesQuery = q.isEmpty() ||
                place.name.lowercase().contains(q) ||
                place.area.lowercase().contains(q) ||
                place.address.lowercase().contains(q) ||
                place.hoursNote.orEmpty().lowercase().contains(q)
            matchesService && matchesQuery
        }
        .sortedWith(
            compareBy<DirectoryPlace> { if (it.is24Hours) 0 else 1 }
                .thenBy { place ->
                    userLocation?.let { Formatters.haversineDistanceKm(it.lat, it.lng, place.lat, place.lng) }
                        ?: Formatters.approxHyderabadDistanceKm(place.area)
                },
        )
}

@Composable
private fun DirectoryFallbackCard(
    place: DirectoryPlace,
    distanceLabel: String?,
    onCall: (String) -> Unit,
    onDirections: (DirectoryPlace) -> Unit,
) {
    val semantic = LocalForpetColors.current
    ForpetCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (place.is24Hours) {
                    StatusPill("24/7", semantic.declinedFg, semantic.declinedBg)
                } else {
                    StatusPill(place.category.label, semantic.completedFg, semantic.completedBg)
                }
            }
            Text(
                text = listOfNotNull(place.area, distanceLabel).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = place.hoursNote?.takeIf { it.isNotBlank() } ?: place.address,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!place.phone.isNullOrBlank()) {
                    ForpetSecondaryButton(
                        text = "Call",
                        icon = Icons.Outlined.Phone,
                        onClick = { onCall(place.phone) },
                        modifier = Modifier.weight(1f),
                    )
                }
                ForpetPrimaryButton(
                    text = "Directions",
                    icon = Icons.Outlined.LocationOn,
                    onClick = { onDirections(place) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun safeExploreDial(context: Context, phone: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No phone app available to dial $phone.", Toast.LENGTH_LONG).show()
    }
}

private fun safeExploreMaps(context: Context, place: DirectoryPlace) {
    val q = Uri.encode("${place.name}, ${place.area}, Hyderabad")
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$q")),
        )
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No maps or browser app available.", Toast.LENGTH_LONG).show()
    }
}
