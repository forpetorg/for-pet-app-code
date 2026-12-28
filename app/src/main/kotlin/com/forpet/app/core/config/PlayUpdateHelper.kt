package com.forpet.app.core.config

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.forpet.app.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Wrapper around official Google Play In-App Updates (`app-update-ktx`).
 * Gracefully no-ops on sideloaded/debug APKs that were not installed via Google Play.
 */
class PlayUpdateHelper(
    private val context: Context,
    private val launcher: ActivityResultLauncher<IntentSenderRequest>,
) {
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context)

    private val _flexibleDownloaded = MutableStateFlow(false)
    val flexibleDownloaded: StateFlow<Boolean> = _flexibleDownloaded.asStateFlow()

    private val installStateListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) {
            _flexibleDownloaded.value = true
        }
    }

    fun register() {
        runCatching { appUpdateManager.registerListener(installStateListener) }
            .onFailure { Log.w(TAG, "Failed to register update listener: ${it.message}") }
    }

    fun unregister() {
        runCatching { appUpdateManager.unregisterListener(installStateListener) }
            .onFailure { Log.w(TAG, "Failed to unregister update listener: ${it.message}") }
    }

    fun checkAndPrompt(forceUpdate: Boolean, onUnavailable: (() -> Unit)? = null) {
        val preferredType = if (forceUpdate) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE
        runCatching {
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener { info ->
                    when {
                        info.installStatus() == InstallStatus.DOWNLOADED -> {
                            _flexibleDownloaded.value = true
                        }
                        info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                            startFlow(info, AppUpdateType.IMMEDIATE)
                        }
                        info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                            info.isUpdateTypeAllowed(preferredType) -> {
                            startFlow(info, preferredType)
                        }
                        else -> onUnavailable?.invoke()
                    }
                }
                .addOnFailureListener { err ->
                    Log.d(TAG, "Play In-App Update unavailable (normal for sideloaded APKs): ${err.message}")
                    onUnavailable?.invoke()
                }
        }.onFailure {
            onUnavailable?.invoke()
        }
    }

    fun resumeIfInProgress() {
        runCatching {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    _flexibleDownloaded.value = true
                } else if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                    startFlow(info, AppUpdateType.IMMEDIATE)
                }
            }.addOnFailureListener { err ->
                Log.d(TAG, "Play update resume check unavailable: ${err.message}")
            }
        }.onFailure { err ->
            Log.w(TAG, "Play update resume check failed: ${err.message}")
        }
    }

    fun completeFlexibleUpdate() {
        runCatching { appUpdateManager.completeUpdate() }
            .onFailure { Log.w(TAG, "Could not complete flexible update: ${it.message}") }
    }

    private fun startFlow(
        info: com.google.android.play.core.appupdate.AppUpdateInfo,
        updateType: Int,
    ) {
        runCatching {
            appUpdateManager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(updateType).build(),
            )
        }.onFailure { err ->
            Log.w(TAG, "Could not start in-app update flow: ${err.message}")
        }
    }

    companion object {
        private const val TAG = "ForpetPlayUpdate"

        fun openPlayStore(context: Context) {
            val pkg = BuildConfig.APPLICATION_ID
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: ActivityNotFoundException) {
                runCatching {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/apps/details?id=$pkg"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
    }
}
