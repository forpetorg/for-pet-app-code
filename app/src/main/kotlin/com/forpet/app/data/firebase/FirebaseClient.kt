package com.forpet.app.data.firebase

import com.forpet.app.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.functions

object FirebaseClient {
    @Volatile
    private var configured = false

    fun configure() {
        if (configured) return
        synchronized(this) {
            if (configured) return
            if (BuildConfig.USE_FIREBASE_EMULATOR) {
                val host = BuildConfig.FIREBASE_EMULATOR_HOST
                Firebase.auth.useEmulator(host, BuildConfig.AUTH_EMULATOR_PORT)
                Firebase.firestore.useEmulator(host, BuildConfig.FIRESTORE_EMULATOR_PORT)
                Firebase.functions.useEmulator(host, BuildConfig.FUNCTIONS_EMULATOR_PORT)
            }
            // Explicit offline disk cache so saved bookings, pets, and profiles work offline.
            runCatching {
                Firebase.firestore.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                }
            }
            configured = true
        }
    }

    val auth: FirebaseAuth
        get() {
            configure()
            return Firebase.auth
        }

    val firestore: FirebaseFirestore
        get() {
            configure()
            return Firebase.firestore
        }

    val functions: FirebaseFunctions
        get() {
            configure()
            return Firebase.functions
        }
}
