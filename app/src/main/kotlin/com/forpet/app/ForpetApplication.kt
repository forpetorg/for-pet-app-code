package com.forpet.app

import android.app.Application
import com.forpet.app.core.config.RemoteConfigManager
import com.forpet.app.core.notifications.ForpetNotificationHelper
import com.forpet.app.data.firebase.FirebaseClient
import org.osmdroid.config.Configuration

class ForpetApplication : Application() {
    override fun onCreate() {
        // Prefer IPv4 so Firebase Auth/Firestore don't hang on Wi-Fi routers with broken IPv6 routing.
        System.setProperty("java.net.preferIPv4Stack", "true")
        System.setProperty("java.net.preferIPv6Addresses", "false")
        super.onCreate()
        // Required by OpenStreetMap tile servers so tiles load reliably.
        val osmConfig = Configuration.getInstance()
        osmConfig.userAgentValue = "forpet/1.0 (${BuildConfig.APPLICATION_ID})"
        // Keep up to 150 MB of offline map tiles on disk so downloaded packs stay available offline.
        osmConfig.osmdroidBasePath = java.io.File(filesDir, "osmdroid")
        osmConfig.osmdroidTileCache = java.io.File(osmConfig.osmdroidBasePath, "tiles")
        osmConfig.tileFileSystemCacheMaxBytes = 150L * 1024L * 1024L
        osmConfig.tileFileSystemCacheTrimBytes = 120L * 1024L * 1024L
        FirebaseClient.configure()
        RemoteConfigManager.initialize()
        ForpetNotificationHelper.ensureChannels(this)
    }
}
