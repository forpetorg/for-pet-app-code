package com.forpet.app

import android.app.Application
import com.forpet.app.core.config.RemoteConfigManager
import com.forpet.app.core.notifications.ForpetNotificationHelper
import com.forpet.app.data.firebase.FirebaseClient
import org.maplibre.android.MapLibre

class ForpetApplication : Application() {
    override fun onCreate() {
        // Prefer IPv4 so Firebase Auth/Firestore don't hang on Wi-Fi routers with broken IPv6 routing.
        System.setProperty("java.net.preferIPv4Stack", "true")
        System.setProperty("java.net.preferIPv6Addresses", "false")
        super.onCreate()
        // Initialize MapLibre Native GPU vector map renderer (zero API key required).
        MapLibre.getInstance(this)
        FirebaseClient.configure()
        RemoteConfigManager.initialize()
        ForpetNotificationHelper.ensureChannels(this)
    }
}
