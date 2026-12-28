package com.forpet.app.core.config

import android.util.Log
import com.forpet.app.BuildConfig
import com.forpet.app.R
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppRemoteConfig(
    val minVersionCode: Long = 1L,
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "",
    val updateMessage: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = DEFAULT_MAINTENANCE_MESSAGE,
    val announcementText: String = "",
    val bookingEnabled: Boolean = true,
) {
    fun requiresForceUpdate(currentVersionCode: Long): Boolean =
        minVersionCode > currentVersionCode

    fun hasOptionalUpdate(currentVersionCode: Long): Boolean =
        !requiresForceUpdate(currentVersionCode) && latestVersionCode > currentVersionCode

    companion object {
        const val DEFAULT_MAINTENANCE_MESSAGE =
            "forpet is under quick maintenance. Please check back in a few minutes."
    }
}

/**
 * CDN-cached Firebase Remote Config wrapper for instant server-side control
 * (force updates, soft update prompts, maintenance mode, announcements, and feature flags)
 * without waking Render Free or consuming Firestore read quotas.
 */
object RemoteConfigManager {
    private const val TAG = "ForpetRemoteConfig"

    private const val KEY_MIN_VERSION_CODE = "min_version_code"
    private const val KEY_LATEST_VERSION_CODE = "latest_version_code"
    private const val KEY_LATEST_VERSION_NAME = "latest_version_name"
    private const val KEY_UPDATE_MESSAGE = "update_message"
    private const val KEY_MAINTENANCE_MODE = "maintenance_mode"
    private const val KEY_MAINTENANCE_MESSAGE = "maintenance_message"
    private const val KEY_ANNOUNCEMENT_TEXT = "announcement_text"
    private const val KEY_BOOKING_ENABLED = "booking_enabled"

    private val WATCHED_KEYS = setOf(
        KEY_MIN_VERSION_CODE,
        KEY_LATEST_VERSION_CODE,
        KEY_LATEST_VERSION_NAME,
        KEY_UPDATE_MESSAGE,
        KEY_MAINTENANCE_MODE,
        KEY_MAINTENANCE_MESSAGE,
        KEY_ANNOUNCEMENT_TEXT,
        KEY_BOOKING_ENABLED,
    )

    private val _config = MutableStateFlow(AppRemoteConfig())
    val config: StateFlow<AppRemoteConfig> = _config.asStateFlow()

    @Volatile
    private var initialized = false

    fun initialize() {
        if (initialized) return
        runCatching {
            val rc = Firebase.remoteConfig
            val settings = remoteConfigSettings {
                minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 0L else 3600L
            }
            rc.setConfigSettingsAsync(settings)
            rc.setDefaultsAsync(R.xml.remote_config_defaults).addOnCompleteListener {
                publish(rc)
                fetchAndActivate()
            }
            rc.addOnConfigUpdateListener(object : ConfigUpdateListener {
                override fun onUpdate(configUpdate: ConfigUpdate) {
                    if (configUpdate.updatedKeys.any { it in WATCHED_KEYS }) {
                        rc.activate().addOnCompleteListener {
                            publish(rc)
                        }
                    }
                }

                override fun onError(error: FirebaseRemoteConfigException) {
                    Log.w(TAG, "Realtime config listener error: ${error.code}", error)
                }
            })
        }.onSuccess {
            // #195: Only mark initialized after setup actually succeeds so transient failures can retry.
            initialized = true
        }.onFailure { err ->
            Log.w(TAG, "Remote Config initialization skipped: ${err.message}")
        }
    }

    fun fetchAndActivate() {
        runCatching {
            val rc = Firebase.remoteConfig
            rc.fetchAndActivate().addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "Remote Config updated=${task.result}")
                } else {
                    Log.w(TAG, "Remote Config fetch failed: ${task.exception?.message}")
                }
                publish(rc)
            }
        }.onFailure { err ->
            Log.w(TAG, "Remote Config fetch skipped: ${err.message}")
        }
    }

    private fun publish(rc: FirebaseRemoteConfig) {
        val maintenanceMsg = rc.getString(KEY_MAINTENANCE_MESSAGE).trim()
            .ifEmpty { AppRemoteConfig.DEFAULT_MAINTENANCE_MESSAGE }
        _config.value = AppRemoteConfig(
            minVersionCode = rc.getLong(KEY_MIN_VERSION_CODE).coerceAtLeast(1L),
            latestVersionCode = rc.getLong(KEY_LATEST_VERSION_CODE).coerceAtLeast(1L),
            latestVersionName = rc.getString(KEY_LATEST_VERSION_NAME).trim(),
            updateMessage = rc.getString(KEY_UPDATE_MESSAGE).trim(),
            maintenanceMode = rc.getBoolean(KEY_MAINTENANCE_MODE),
            maintenanceMessage = maintenanceMsg,
            announcementText = rc.getString(KEY_ANNOUNCEMENT_TEXT).trim(),
            bookingEnabled = rc.getBoolean(KEY_BOOKING_ENABLED),
        )
    }
}
