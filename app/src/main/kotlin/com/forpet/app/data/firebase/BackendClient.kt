package com.forpet.app.data.firebase

import com.forpet.app.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Dual-mode backend caller:
 * - When BuildConfig.BACKEND_BASE_URL is non-empty (e.g. free Render Express server),
 *   posts authenticated JSON requests with the user's Firebase ID token to `<base>/api/<name>`.
 * - Otherwise, calls Firebase Cloud Functions v2 directly (Blaze / Local Emulator).
 */
object BackendClient {
    @Volatile
    private var lastWarmUpAtMillis: Long = 0L
    private val warmUpMutex = Mutex()
    private const val WARM_UP_COOLDOWN_MS: Long = 10L * 60L * 1000L // At most once per 10 min

    val usesExternalServer: Boolean
        get() = BuildConfig.BACKEND_BASE_URL.isNotBlank()

    /**
     * Silent, throttled on-intent warm-up ping (`GET /health`) so Render Free wakes up while
     * the user is browsing a provider page instead of waiting when they tap Book.
     * Uses a non-blocking mutex so concurrent callers share a single in-flight request.
     */
    suspend fun warmUp(
        baseUrlOverride: String? = null,
        pinger: suspend (String) -> Boolean = ::pingHealth,
    ) {
        val baseUrl = (baseUrlOverride ?: BuildConfig.BACKEND_BASE_URL).trim().trimEnd('/')
        if (baseUrl.isEmpty()) return
        if (!warmUpMutex.tryLock()) return
        try {
            val now = System.currentTimeMillis()
            if (now - lastWarmUpAtMillis < WARM_UP_COOLDOWN_MS) return
            val ok = withContext(Dispatchers.IO) {
                runCatching { pinger(baseUrl) }.getOrDefault(false)
            }
            if (ok) {
                lastWarmUpAtMillis = System.currentTimeMillis()
            }
        } finally {
            warmUpMutex.unlock()
        }
    }

    internal fun resetWarmUpCooldownForTests() {
        lastWarmUpAtMillis = 0L
    }

    private fun pingHealth(baseUrl: String): Boolean {
        val conn = (URL("$baseUrl/health").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 45_000
        }
        return try {
            conn.responseCode in 200..299
        } finally {
            conn.disconnect()
        }
    }

    suspend fun call(
        name: String,
        payload: Map<String, Any> = emptyMap(),
        auth: FirebaseAuth = FirebaseClient.auth,
        functions: FirebaseFunctions = FirebaseClient.functions,
    ): Map<String, Any?> {
        val baseUrl = BuildConfig.BACKEND_BASE_URL.trim().trimEnd('/')
        if (baseUrl.isEmpty()) {
            val functionName = if (name == "admin/reviewProvider") "adminReviewProvider" else name
            val res = functions.getHttpsCallable(functionName).call(payload).await()
            @Suppress("UNCHECKED_CAST")
            return (res.getData() as? Map<String, Any?>) ?: emptyMap()
        }

        val user = auth.currentUser ?: error("Please sign in to continue.")
        val idToken = user.getIdToken(false).await().token
            ?: error("Could not verify your sign-in session.")

        return withContext(Dispatchers.IO) {
            val url = URL("$baseUrl/api/$name")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 25_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer $idToken")
            }

            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(JSONObject(payload).toString())
                }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val bodyText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = if (bodyText.isNotBlank()) {
                    runCatching { JSONObject(bodyText) }.getOrNull()
                } else {
                    null
                }

                if (code !in 200..299) {
                    val errMsg = json?.optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() }
                        ?: if (code in 500..599) {
                            "Server is temporarily unavailable ($code). Please try again shortly."
                        } else {
                            "Request failed ($code). Please try again."
                        }
                    error(errMsg)
                }

                if (json == null && bodyText.isNotBlank()) {
                    error("Unexpected response from server. Please try again.")
                }

                val dataObj = json?.optJSONObject("data") ?: JSONObject()
                jsonObjectToMap(dataObj)
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> = buildMap {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            put(k, jsonValueToKotlin(obj.opt(k)))
        }
    }

    private fun jsonValueToKotlin(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> jsonObjectToMap(value)
        is org.json.JSONArray -> buildList(value.length()) {
            for (i in 0 until value.length()) {
                add(jsonValueToKotlin(value.opt(i)))
            }
        }
        else -> value
    }
}
