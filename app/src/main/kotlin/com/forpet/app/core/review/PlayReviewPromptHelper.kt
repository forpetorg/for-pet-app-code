package com.forpet.app.core.review

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Tracks positive in-app moments (e.g. exporting a Vet PDF, printable QR sheet, or Care Handover
 * sheet) and surfaces a non-intrusive Play Store review card after enough value is delivered,
 * respecting a 30-day cooldown and permanent dismissal.
 */
object PlayReviewPromptHelper {
    private const val PREFS_NAME = "forpet_review_prompt"
    private const val KEY_POSITIVE_COUNT = "positive_count"
    private const val KEY_LAST_PROMPT_AT = "last_prompt_at_ms"
    private const val KEY_RATED = "has_rated"
    private const val MIN_POSITIVE_EVENTS = 2
    private const val COOLDOWN_MS = 30L * 24L * 60L * 60L * 1000L

    fun recordPositiveMoment(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_RATED, false)) return false
        val newCount = prefs.getInt(KEY_POSITIVE_COUNT, 0) + 1
        prefs.edit().putInt(KEY_POSITIVE_COUNT, newCount).apply()
        return shouldShowPrompt(
            positiveCount = newCount,
            hasRated = false,
            lastPromptAtMillis = prefs.getLong(KEY_LAST_PROMPT_AT, 0L),
            nowMillis = System.currentTimeMillis(),
        )
    }

    fun shouldShow(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return shouldShowPrompt(
            positiveCount = prefs.getInt(KEY_POSITIVE_COUNT, 0),
            hasRated = prefs.getBoolean(KEY_RATED, false),
            lastPromptAtMillis = prefs.getLong(KEY_LAST_PROMPT_AT, 0L),
            nowMillis = System.currentTimeMillis(),
        )
    }

    fun markDismissed(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_PROMPT_AT, System.currentTimeMillis())
            .apply()
    }

    fun markRatedAndOpenStore(context: Context) {
        val pkg = context.packageName
        var opened = false
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
            opened = true
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")),
                )
                opened = true
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "Could not open Play Store on this device.", Toast.LENGTH_LONG).show()
            }
        }
        if (opened) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_RATED, true)
                .putLong(KEY_LAST_PROMPT_AT, System.currentTimeMillis())
                .apply()
        }
    }

    internal fun shouldShowPrompt(
        positiveCount: Int,
        hasRated: Boolean,
        lastPromptAtMillis: Long,
        nowMillis: Long,
    ): Boolean {
        if (hasRated) return false
        if (positiveCount < MIN_POSITIVE_EVENTS) return false
        if (lastPromptAtMillis > 0L && nowMillis - lastPromptAtMillis < COOLDOWN_MS) return false
        return true
    }
}
