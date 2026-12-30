package com.forpet.app

import com.forpet.app.ui.components.*
import androidx.compose.ui.Alignment
import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.forpet.app.core.notifications.ForpetMessagingService
import com.forpet.app.core.notifications.ForpetNotificationHelper
import com.forpet.app.core.config.AnnouncementBanner
import com.forpet.app.core.config.ForceUpdateScreen
import com.forpet.app.core.config.MaintenanceScreen
import com.forpet.app.core.config.OptionalUpdateBanner
import com.forpet.app.core.config.PlayUpdateHelper
import com.forpet.app.core.config.RemoteConfigManager
import com.forpet.app.data.model.ThemePreference
import com.forpet.app.ui.ForpetViewModel
import com.forpet.app.ui.account.AccountScreen
import com.forpet.app.ui.account.AdminReviewScreen
import com.forpet.app.ui.account.BrandScreen
import com.forpet.app.ui.account.CommunityScreen
import com.forpet.app.ui.account.ListingManagerScreen
import com.forpet.app.ui.account.PetsScreen
import com.forpet.app.ui.account.PrivacyScreen
import com.forpet.app.ui.auth.AuthScreen
import com.forpet.app.ui.auth.ProfileSetupScreen
import com.forpet.app.ui.bookings.BookingsScreen
import com.forpet.app.ui.components.ForpetBottomBar
import com.forpet.app.ui.components.ForpetTab
import com.forpet.app.ui.components.EmailVerificationPromptDialog
import com.forpet.app.ui.components.NotificationPermissionPromptDialog
import com.forpet.app.ui.directory.NearbyDirectoryScreen
import com.forpet.app.ui.explore.ExploreScreen
import com.forpet.app.ui.onboarding.WalkthroughScreen
import com.forpet.app.ui.provider.ProviderDetailScreen
import com.forpet.app.ui.theme.ForpetTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface ForpetRoute {
    data object Explore : ForpetRoute
    data object Bookings : ForpetRoute
    data object Account : ForpetRoute
    data object NearbyDirectory : ForpetRoute
    data object SavedProviders : ForpetRoute
    data class ProviderDetail(val providerId: String, val openSheet: Boolean = false) : ForpetRoute
    data object Auth : ForpetRoute
    data object ProfileOnboarding : ForpetRoute
    data object EditProfile : ForpetRoute
    data object Pets : ForpetRoute
    data object ManageListing : ForpetRoute
    data object Privacy : ForpetRoute
    data object Brand : ForpetRoute
    data object Community : ForpetRoute
    data object AdminReview : ForpetRoute
}

data class NotificationNavRequest(
    val tab: String? = null,
    val bookingId: String? = null,
    val channelId: String? = null,
)

class MainActivity : ComponentActivity() {
    private var playUpdateHelper: PlayUpdateHelper? = null
    private val pendingNotificationNav = mutableStateOf<NotificationNavRequest?>(null)

    private val updateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { /* Play Core handles IMMEDIATE/FLEXIBLE UI internally */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNotificationIntent(intent)
        enableEdgeToEdge()
        val helper = PlayUpdateHelper(this, updateLauncher).also { it.register() }
        playUpdateHelper = helper
        setContent {
            ForpetApp(
                playUpdateHelper = helper,
                initialNotificationNav = pendingNotificationNav.value,
                onNotificationNavConsumed = { pendingNotificationNav.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val pushType = intent.getStringExtra("type")?.takeIf { it.isNotBlank() }
        val bookingId = intent.getStringExtra(ForpetNotificationHelper.EXTRA_BOOKING_ID)
            ?.takeIf { it.isNotBlank() }
            ?: intent.getStringExtra("bookingId")?.takeIf { it.isNotBlank() }
        val channelId = intent.getStringExtra(ForpetNotificationHelper.EXTRA_CHANNEL_ID)
            ?.takeIf { it.isNotBlank() }
            ?: intent.getStringExtra("channelId")?.takeIf { it.isNotBlank() }
        val explicitTab = intent.getStringExtra(ForpetNotificationHelper.EXTRA_NAVIGATE_TAB)
            ?.takeIf { it.isNotBlank() }
        val resolvedTab = explicitTab ?: when {
            pushType == "provider_review" -> "manage_listing"
            channelId == ForpetNotificationHelper.CHANNEL_BOOKINGS ||
                channelId == ForpetNotificationHelper.CHANNEL_CHAT ||
                bookingId != null -> ForpetNotificationHelper.TAB_BOOKINGS
            else -> null
        }
        if (resolvedTab != null || bookingId != null || channelId != null) {
            pendingNotificationNav.value = NotificationNavRequest(
                tab = resolvedTab,
                bookingId = bookingId,
                channelId = channelId,
            )
            // Remove consumed extras so activity recreation/rotation never replays the old notification.
            intent.removeExtra(ForpetNotificationHelper.EXTRA_BOOKING_ID)
            intent.removeExtra("bookingId")
            intent.removeExtra(ForpetNotificationHelper.EXTRA_CHANNEL_ID)
            intent.removeExtra("channelId")
            intent.removeExtra(ForpetNotificationHelper.EXTRA_NAVIGATE_TAB)
            intent.removeExtra("type")
        }
    }

    override fun onResume() {
        super.onResume()
        playUpdateHelper?.resumeIfInProgress()
    }

    override fun onDestroy() {
        playUpdateHelper?.unregister()
        super.onDestroy()
    }
}

@Composable
fun ForpetApp(
    viewModel: ForpetViewModel = viewModel(),
    playUpdateHelper: PlayUpdateHelper? = null,
    initialNotificationNav: NotificationNavRequest? = null,
    onNotificationNavConsumed: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val remoteConfig by RemoteConfigManager.config.collectAsStateWithLifecycle()
    val flexibleDownloaded = playUpdateHelper?.flexibleDownloaded?.collectAsStateWithLifecycle()?.value ?: false
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var dismissedUpdateCode by rememberSaveable { mutableLongStateOf(0L) }
    var dismissedAnnouncement by rememberSaveable { mutableStateOf("") }
    var showNotifPromptDialog by rememberSaveable { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.markNotificationPrompted()
        if (granted) {
            ForpetNotificationHelper.ensureChannels(context)
        }
    }

    fun maybePromptNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            state.notificationPromptLoaded &&
            !state.hasPromptedNotifications &&
            !ForpetNotificationHelper.hasPermission(context)
        ) {
            showNotifPromptDialog = true
        }
    }

    val currentVersionCode = BuildConfig.VERSION_CODE.toLong()
    val forceUpdate = remoteConfig.requiresForceUpdate(currentVersionCode)
    val optionalUpdate = remoteConfig.hasOptionalUpdate(currentVersionCode)

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(state.authUser?.uid, state.hasPromptedNotifications) {
        val uid = state.authUser?.uid
        if (uid != null && ForpetNotificationHelper.hasPermission(context)) {
            ForpetMessagingService.syncCurrentToken(uid)
        }
    }

    LaunchedEffect(forceUpdate, optionalUpdate) {
        if (forceUpdate || optionalUpdate) {
            playUpdateHelper?.checkAndPrompt(forceUpdate = forceUpdate)
        }
    }

    val darkTheme = when (state.themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val backStack = remember { mutableStateListOf<ForpetRoute>(ForpetRoute.Explore) }
    var postAuthReturnRoute by remember { mutableStateOf<ForpetRoute?>(null) }

    LaunchedEffect(
        initialNotificationNav,
        state.isSignedIn,
        state.ownerBookings,
        state.providerRequests,
        state.ownerBookingsLoaded,
        state.providerRequestsLoaded,
    ) {
        val nav = initialNotificationNav ?: return@LaunchedEffect
        val targetBookingId = nav.bookingId
        if (!targetBookingId.isNullOrBlank()) {
            if (!state.isSignedIn) {
                delay(450L)
                if (!state.isSignedIn) {
                    backStack.clear()
                    backStack.add(ForpetRoute.Bookings)
                    onNotificationNavConsumed()
                }
                return@LaunchedEffect
            }
            val isOwnerMatch = state.ownerBookings.any { it.id == targetBookingId }
            val isProviderMatch = state.providerRequests.any { it.id == targetBookingId }
            when {
                isOwnerMatch -> {
                    viewModel.setPendingBookingNavigation(targetBookingId, null)
                    backStack.clear()
                    backStack.add(ForpetRoute.Bookings)
                    onNotificationNavConsumed()
                }
                isProviderMatch -> {
                    viewModel.setPendingBookingNavigation(targetBookingId, 3)
                    backStack.clear()
                    backStack.add(ForpetRoute.Explore)
                    backStack.add(ForpetRoute.ManageListing)
                    onNotificationNavConsumed()
                }
                state.ownerBookingsLoaded && state.providerRequestsLoaded -> {
                    viewModel.setPendingBookingNavigation(targetBookingId, null)
                    backStack.clear()
                    backStack.add(ForpetRoute.Bookings)
                    onNotificationNavConsumed()
                }
            }
        } else if (nav.tab == "manage_listing") {
            viewModel.setPendingBookingNavigation(null, 0)
            backStack.clear()
            backStack.add(ForpetRoute.Explore)
            backStack.add(ForpetRoute.ManageListing)
            onNotificationNavConsumed()
        } else if (
            nav.tab == ForpetNotificationHelper.TAB_BOOKINGS ||
            nav.channelId == ForpetNotificationHelper.CHANNEL_BOOKINGS ||
            nav.channelId == ForpetNotificationHelper.CHANNEL_CHAT
        ) {
            backStack.clear()
            backStack.add(ForpetRoute.Bookings)
            onNotificationNavConsumed()
        } else {
            onNotificationNavConsumed()
        }
    }

    val current = backStack.lastOrNull() ?: ForpetRoute.Explore
    val selectedTab: ForpetTab? = when (current) {
        ForpetRoute.Explore -> ForpetTab.EXPLORE
        ForpetRoute.Bookings -> ForpetTab.BOOKINGS
        ForpetRoute.Account -> ForpetTab.ACCOUNT
        else -> null
    }

    fun navigate(route: ForpetRoute) {
        backStack.add(route)
    }

    fun switchTab(tab: ForpetTab) {
        val target = when (tab) {
            ForpetTab.EXPLORE -> ForpetRoute.Explore
            ForpetTab.BOOKINGS -> ForpetRoute.Bookings
            ForpetTab.ACCOUNT -> ForpetRoute.Account
        }
        backStack.clear()
        backStack.add(target)
    }

    fun goBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        } else {
            switchTab(ForpetTab.EXPLORE)
        }
    }

    fun finishAuthFlow() {
        val returnTo = postAuthReturnRoute
        postAuthReturnRoute = null
        if (returnTo != null) {
            backStack.clear()
            backStack.add(ForpetRoute.Explore)
            if (returnTo is ForpetRoute.ProviderDetail) {
                viewModel.openProvider(returnTo.providerId)
            }
            backStack.add(returnTo)
        } else {
            switchTab(ForpetTab.ACCOUNT)
        }
    }

    BackHandler(enabled = backStack.size > 1) {
        goBack()
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, state.textSizePreference) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * state.textSizePreference.scale,
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        ForpetTheme(darkTheme = darkTheme) {
        if (remoteConfig.maintenanceMode) {
            MaintenanceScreen(
                message = remoteConfig.maintenanceMessage,
                onRetry = RemoteConfigManager::fetchAndActivate,
            )
            return@ForpetTheme
        }

        if (forceUpdate) {
            ForceUpdateScreen(
                latestVersionName = remoteConfig.latestVersionName,
                message = remoteConfig.updateMessage,
                isDownloaded = flexibleDownloaded,
                onUpdate = {
                    val helper = playUpdateHelper
                    if (helper != null) {
                        helper.checkAndPrompt(
                            forceUpdate = true,
                            onUnavailable = { PlayUpdateHelper.openPlayStore(context) },
                        )
                    } else {
                        PlayUpdateHelper.openPlayStore(context)
                    }
                },
                onRestart = {
                    playUpdateHelper?.completeFlexibleUpdate()
                },
            )
            return@ForpetTheme
        }

        var launching by rememberSaveable {
            mutableStateOf(initialNotificationNav == null && android.animation.ValueAnimator.areAnimatorsEnabled())
        }
        if (launching) {
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(770)
                launching = false
            }
        }
        if (launching || !state.walkthroughLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) { PawTrail(logo = true) }
            return@ForpetTheme
        }

        LaunchedEffect(state.notificationPromptLoaded, state.hasPromptedNotifications) {
            if (state.notificationPromptLoaded && !state.hasPromptedNotifications) {
                maybePromptNotifications()
            }
        }

        if (showNotifPromptDialog) {
            NotificationPermissionPromptDialog(
                onAllow = {
                    showNotifPromptDialog = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.markNotificationPrompted()
                    }
                },
                onDismiss = {
                    showNotifPromptDialog = false
                    viewModel.markNotificationPrompted()
                },
            )
        }

        if (!state.hasSeenWalkthrough) {
            WalkthroughScreen(
                onFinish = {
                    viewModel.completeWalkthrough()
                    maybePromptNotifications()
                },
            )
            return@ForpetTheme
        }

        if (!state.isSignedIn) {
            var showPrivacyFromAuth by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .imePadding(),
            ) {
                if (showPrivacyFromAuth) {
                    PrivacyScreen(onBack = { showPrivacyFromAuth = false })
                } else {
                    AuthScreen(
                        isBusy = state.isBusy,
                        serverError = state.authError,
                        serverInfo = state.authInfo,
                        onClearError = viewModel::clearAuthError,
                        onCancelPending = viewModel::cancelPendingAuth,
                        onOpenPrivacy = { showPrivacyFromAuth = true },
                        onBack = { viewModel.cancelPendingAuth() },
                        onSignInEmail = { email, pw ->
                            viewModel.signInWithEmail(email, pw) { needsProfile ->
                                if (needsProfile) {
                                    navigate(ForpetRoute.ProfileOnboarding)
                                } else {
                                    finishAuthFlow()
                                }
                            }
                        },
                        onSignUpEmail = { email, pw ->
                            viewModel.signUpWithEmail(email, pw) {
                                navigate(ForpetRoute.ProfileOnboarding)
                            }
                        },
                        onForgotPassword = viewModel::sendPasswordReset,
                        onSignInGoogle = { ctx ->
                            viewModel.signInWithGoogle(ctx) { needsProfile ->
                                if (needsProfile) {
                                    navigate(ForpetRoute.ProfileOnboarding)
                                } else {
                                    finishAuthFlow()
                                }
                            }
                        },
                    )
                }
            }
            return@ForpetTheme
        }

        val totalPendingBadge = state.pendingRequestsCount + state.ownerBookings.count { it.status.id == "waiting" }

        if (state.showVerifyEmailPrompt) {
            EmailVerificationPromptDialog(
                email = state.authUser?.email.orEmpty(),
                onResend = viewModel::resendVerificationEmail,
                onCheckAgain = viewModel::refreshEmailVerification,
                onDismiss = viewModel::dismissVerifyEmailPrompt,
            )
        }

        Scaffold(
            modifier = Modifier.imePadding(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (selectedTab != null) {
                    ForpetBottomBar(
                        selectedTab = selectedTab,
                        pendingRequestsCount = totalPendingBadge,
                        onSelect = ::switchTab,
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (flexibleDownloaded || (optionalUpdate && dismissedUpdateCode != remoteConfig.latestVersionCode)) {
                    OptionalUpdateBanner(
                        latestVersionName = remoteConfig.latestVersionName,
                        message = remoteConfig.updateMessage,
                        isDownloaded = flexibleDownloaded,
                        onUpdate = {
                            val helper = playUpdateHelper
                            if (helper != null) {
                                helper.checkAndPrompt(
                                    forceUpdate = false,
                                    onUnavailable = { PlayUpdateHelper.openPlayStore(context) },
                                )
                            } else {
                                PlayUpdateHelper.openPlayStore(context)
                            }
                        },
                        onRestart = { playUpdateHelper?.completeFlexibleUpdate() },
                        onDismiss = { dismissedUpdateCode = remoteConfig.latestVersionCode },
                    )
                }
                if (remoteConfig.announcementText.isNotBlank() && dismissedAnnouncement != remoteConfig.announcementText) {
                    AnnouncementBanner(
                        text = remoteConfig.announcementText,
                        onDismiss = { dismissedAnnouncement = remoteConfig.announcementText },
                    )
                }
                MotionRoutes(current, state.ownerBookings, state.authUser?.uid, Modifier.weight(1f)) { route ->
                when (route) {
                    ForpetRoute.Explore -> ExploreScreen(
                        state = state,
                        onSearchChange = viewModel::setSearchQuery,
                        onSearchSubmit = viewModel::addRecentSearch,
                        onClearRecentSearches = viewModel::clearRecentSearches,
                        onFilterChange = viewModel::setServiceFilter,
                        onSortChange = viewModel::setSort,
                        onToggleSaved = viewModel::toggleSavedProvider,
                        onRefresh = { viewModel.loadProviders(isRefresh = true) },
                        onOpenNearby = { navigate(ForpetRoute.NearbyDirectory) },
                        onOpenProvider = { id ->
                            viewModel.openProvider(id)
                            navigate(ForpetRoute.ProviderDetail(id))
                        },
                    )

                    ForpetRoute.SavedProviders -> ExploreScreen(
                        state = state,
                        savedOnly = true,
                        onBack = ::goBack,
                        onSearchChange = viewModel::setSearchQuery,
                        onFilterChange = viewModel::setServiceFilter,
                        onToggleSaved = viewModel::toggleSavedProvider,
                        onRefresh = { viewModel.loadProviders(isRefresh = true) },
                        onOpenNearby = { navigate(ForpetRoute.NearbyDirectory) },
                        onOpenProvider = { id ->
                            viewModel.openProvider(id)
                            navigate(ForpetRoute.ProviderDetail(id))
                        },
                    )

                    ForpetRoute.NearbyDirectory -> NearbyDirectoryScreen(onBack = ::goBack)

                    is ForpetRoute.ProviderDetail -> ProviderDetailScreen(
                        state = state,
                        providerId = route.providerId,
                        openBookingSheetInitially = route.openSheet,
                        onBack = ::goBack,
                        onRetry = { viewModel.openProvider(route.providerId) },
                        onToggleSaved = viewModel::toggleSavedProvider,
                        onRequireSignIn = {
                            postAuthReturnRoute = ForpetRoute.ProviderDetail(route.providerId, openSheet = true)
                            navigate(ForpetRoute.Auth)
                        },
                        onRequirePhone = {
                            postAuthReturnRoute = ForpetRoute.ProviderDetail(route.providerId, openSheet = true)
                            navigate(ForpetRoute.ProfileOnboarding)
                        },
                        onCreatePetInline = { pet, onSavedId ->
                            viewModel.savePetWithId(pet, onSavedId)
                        },
                        onManageOwnListing = { navigate(ForpetRoute.ManageListing) },
                        onGoToBookings = { switchTab(ForpetTab.BOOKINGS) },
                        onSubmitBooking = { provUid, svcId, slotId, petId, note, expectedPrice, expectedDuration, onSent ->
                            viewModel.createBookingRequest(
                                providerUid = provUid,
                                serviceId = svcId,
                                slotId = slotId,
                                petId = petId,
                                note = note,
                                expectedPriceInr = expectedPrice,
                                expectedDurationMinutes = expectedDuration,
                                onSuccess = onSent,
                            )
                        },
                    )

                    ForpetRoute.Bookings -> BookingsScreen(
                        state = state,
                        onSignIn = {
                            postAuthReturnRoute = ForpetRoute.Bookings
                            navigate(ForpetRoute.Auth)
                        },
                        onCancelBooking = { bookingId -> viewModel.cancelBooking(bookingId) },
                        onFindSimilar = { type ->
                            viewModel.setServiceFilter(type)
                            viewModel.setSearchQuery("")
                            switchTab(ForpetTab.EXPLORE)
                        },
                        onRebook = { providerId ->
                            viewModel.openProvider(providerId)
                            navigate(ForpetRoute.ProviderDetail(providerId))
                        },
                        onManageProviderRequests = {
                            viewModel.setPendingBookingNavigation(null, 3)
                            navigate(ForpetRoute.ManageListing)
                        },
                        onSubmitReview = viewModel::submitReview,
                        onOpenChat = viewModel::openBookingChat,
                        onSendMessage = viewModel::sendBookingMessage,
                    )

                    ForpetRoute.Account -> AccountScreen(
                        state = state,
                        onSignIn = {
                            postAuthReturnRoute = null
                            navigate(ForpetRoute.Auth)
                        },
                        onEditProfile = { navigate(ForpetRoute.EditProfile) },
                        onManagePets = { navigate(ForpetRoute.Pets) },
                        onManageListing = { navigate(ForpetRoute.ManageListing) },
                        onOpenSaved = {
                            viewModel.setSearchQuery("")
                            viewModel.setServiceFilter(null)
                            navigate(ForpetRoute.SavedProviders)
                        },
                        onOpenCommunity = { navigate(ForpetRoute.Community) },
                        onOpenAdminReview = { navigate(ForpetRoute.AdminReview) },
                        onResendVerification = viewModel::resendVerificationEmail,
                        onCheckVerification = viewModel::refreshEmailVerification,
                        onOpenPrivacy = { navigate(ForpetRoute.Privacy) },
                        onOpenBrand = { navigate(ForpetRoute.Brand) },
                        onThemeChange = viewModel::setThemePreference,
                        onTextSizeChange = viewModel::setTextSizePreference,
                        onNotificationPrefsChange = viewModel::updateNotificationPreferences,
                        onSendTestNotification = viewModel::sendTestNotification,
                        onSignOut = { viewModel.signOut { switchTab(ForpetTab.EXPLORE) } },
                        onDeleteAccount = { viewModel.deleteAccount { switchTab(ForpetTab.EXPLORE) } },
                    )

                    ForpetRoute.Auth -> AuthScreen(
                        isBusy = state.isBusy,
                        serverError = state.authError,
                        serverInfo = state.authInfo,
                        onClearError = viewModel::clearAuthError,
                        onCancelPending = viewModel::cancelPendingAuth,
                        onOpenPrivacy = { navigate(ForpetRoute.Privacy) },
                        onBack = {
                            viewModel.cancelPendingAuth()
                            postAuthReturnRoute = null
                            goBack()
                        },
                        onSignInEmail = { email, pw ->
                            viewModel.signInWithEmail(email, pw) { needsProfile ->
                                if (needsProfile) {
                                    navigate(ForpetRoute.ProfileOnboarding)
                                } else {
                                    finishAuthFlow()
                                }
                            }
                        },
                        onSignUpEmail = { email, pw ->
                            viewModel.signUpWithEmail(email, pw) {
                                navigate(ForpetRoute.ProfileOnboarding)
                            }
                        },
                        onForgotPassword = viewModel::sendPasswordReset,
                        onSignInGoogle = { ctx ->
                            viewModel.signInWithGoogle(ctx) { needsProfile ->
                                if (needsProfile) {
                                    navigate(ForpetRoute.ProfileOnboarding)
                                } else {
                                    finishAuthFlow()
                                }
                            }
                        },
                    )

                    ForpetRoute.ProfileOnboarding -> ProfileSetupScreen(
                        title = "Complete your profile",
                        initialName = state.profile?.name.orEmpty(),
                        initialPhone = state.profile?.phone.orEmpty(),
                        isOnboarding = true,
                        isBusy = state.isBusy,
                        serverError = state.profileError,
                        onClearError = viewModel::clearProfileError,
                        onBack = {
                            viewModel.clearProfileError()
                            finishAuthFlow()
                        },
                        onSkip = {
                            viewModel.clearProfileError()
                            finishAuthFlow()
                            maybePromptNotifications()
                        },
                        onSave = { name, phone ->
                            viewModel.updateProfile(name, phone) {
                                finishAuthFlow()
                                maybePromptNotifications()
                            }
                        },
                    )

                    ForpetRoute.EditProfile -> ProfileSetupScreen(
                        title = "Edit profile",
                        initialName = state.profile?.name.orEmpty(),
                        initialPhone = state.profile?.phone.orEmpty(),
                        isOnboarding = false,
                        isBusy = state.isBusy,
                        serverError = state.profileError,
                        onClearError = viewModel::clearProfileError,
                        onBack = {
                            viewModel.clearProfileError()
                            goBack()
                        },
                        onSave = { name, phone ->
                            viewModel.updateProfile(name, phone) { goBack() }
                        },
                    )

                    ForpetRoute.Pets -> PetsScreen(
                        state = state,
                        onBack = ::goBack,
                        onSavePet = viewModel::savePet,
                        onDeletePet = viewModel::deletePet,
                    )

                    ForpetRoute.ManageListing -> ListingManagerScreen(
                        state = state,
                        onBack = ::goBack,
                        onSaveListing = { name, desc, area, type, policy, checklist ->
                            viewModel.saveListing(
                                businessName = name,
                                description = desc,
                                area = area,
                                serviceType = type,
                                cancellationPolicy = policy,
                                preVisitChecklist = checklist,
                            )
                        },
                        onSaveService = viewModel::saveService,
                        onDeleteService = viewModel::deleteService,
                        onAddOpenTime = viewModel::addOpenTime,
                        onGenerateWeeklyTemplate = viewModel::generateWeeklyTemplateSlots,
                        onRemoveOpenTime = viewModel::removeOpenTime,
                        onConfirmBooking = viewModel::confirmBooking,
                        onDeclineBooking = { bookingId -> viewModel.declineBooking(bookingId) },
                        onCompleteBooking = viewModel::completeBooking,
                        onOpenChat = viewModel::openBookingChat,
                        onSendMessage = viewModel::sendBookingMessage,
                        onSaveServiceReport = viewModel::saveServiceReport,
                        onLoadCustomerNote = viewModel::loadCustomerNote,
                        onSaveCustomerNote = viewModel::saveCustomerNote,
                    )

                    ForpetRoute.Community -> CommunityScreen(
                        state = state,
                        onBack = ::goBack,
                        onRequireSignIn = { navigate(ForpetRoute.Auth) },
                        onPostLostPet = { petName, petType, area, desc, phone, onSuccess ->
                            viewModel.postLostPet(
                                petName = petName,
                                petType = petType,
                                area = area,
                                description = desc,
                                contactPhone = phone,
                                onSuccess = onSuccess,
                            )
                        },
                        onMarkFound = viewModel::markLostPetFound,
                        onPostAdoption = viewModel::postAdoption,
                        onSubmitTicket = viewModel::submitSupportTicket,
                    )

                    ForpetRoute.Privacy -> PrivacyScreen(onBack = ::goBack)
                    ForpetRoute.Brand -> BrandScreen(onBack = ::goBack)
                    ForpetRoute.AdminReview -> AdminReviewScreen(
                        state = state,
                        onBack = ::goBack,
                        onRefresh = viewModel::loadAdminProviders,
                        onLoadProofs = viewModel::loadAdminProofs,
                        onApprove = { uid ->
                            viewModel.reviewProvider(uid, com.forpet.app.data.model.ProviderApprovalStatus.APPROVED)
                        },
                        onReject = { uid, reason ->
                            viewModel.reviewProvider(uid, com.forpet.app.data.model.ProviderApprovalStatus.REJECTED, reason)
                        },
                    )
                }
            }
            }
        }
    }
    }
}
