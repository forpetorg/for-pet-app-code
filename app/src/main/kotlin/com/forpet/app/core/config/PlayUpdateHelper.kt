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
                            if (!startFlow(info, AppUpdateType.IMMEDIATE)) {
                                onUnavailable?.invoke()
                            }
                        }
                        info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                            info.isUpdateTypeAllowed(preferredType) -> {
                            if (!startFlow(info, preferredType)) {
                                onUnavailable?.invoke()
                            }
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
        runCatching {
            appUpdateManager.completeUpdate()
                .addOnFailureListener { err ->
                    Log.w(TAG, "Could not complete flexible update: ${err.message}")
                    _flexibleDownloaded.value = false
                    android.widget.Toast.makeText(
                        context,
                        "Could not install the update. Please try again or update from Play Store.",
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                }
        }.onFailure { err ->
            Log.w(TAG, "Could not complete flexible update: ${err.message}")
            _flexibleDownloaded.value = false
        }
    }

    private fun startFlow(
        info: com.google.android.play.core.appupdate.AppUpdateInfo,
        updateType: Int,
    ): Boolean {
        return runCatching {
            appUpdateManager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(updateType).build(),
            )
        }.onFailure { err ->
            Log.w(TAG, "Could not start in-app update flow: ${err.message}")
        }.getOrDefault(false)
    }

    companion object {
        private const val TAG = "ForpetPlayUpdate"

        fun openPlayStore(context: Context) {
            val pkg = BuildConfig.APPLICATION_ID
            val webUrl = "https://play.google.com/store/apps/details?id=$pkg"
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: ActivityNotFoundException) {
                val openedWeb = runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.isSuccess
                if (!openedWeb) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Play Store link", webUrl))
                    android.widget.Toast.makeText(
                        context,
                        "No Play Store or browser found. Update link copied to clipboard.",
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }
}
