package com.forpet.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.forpet.app.core.notifications.NotificationPreferences
import com.forpet.app.data.model.TextSizePreference
import com.forpet.app.data.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.forpetDataStore by preferencesDataStore(name = "forpet_prefs")

class ThemeRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_preference")
    private val textSizeKey = stringPreferencesKey("text_size_preference")
    private val guestSavedSetKey = stringSetPreferencesKey("guest_saved_providers_set")
    private val walkthroughKey = booleanPreferencesKey("has_seen_walkthrough")
    private val recentSearchesKey = stringPreferencesKey("recent_searches")
    private val notifEnabledKey = booleanPreferencesKey("notif_enabled")
    private val notifBookingsKey = booleanPreferencesKey("notif_bookings")
    private val notifChatKey = booleanPreferencesKey("notif_chat")
    private val notifRemindersKey = booleanPreferencesKey("notif_reminders")
    private val promptedNotificationsKey = booleanPreferencesKey("has_prompted_notifications")

    val themePreference: Flow<ThemePreference> = context.forpetDataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    suspend fun setThemePreference(pref: ThemePreference) {
        context.forpetDataStore.edit { it[themeKey] = pref.name }
    }

    val textSizePreference: Flow<TextSizePreference> = context.forpetDataStore.data.map { prefs ->
        val raw = prefs[textSizeKey]
        TextSizePreference.entries.firstOrNull { it.name == raw } ?: TextSizePreference.NORMAL
    }

    suspend fun setTextSizePreference(pref: TextSizePreference) {
        context.forpetDataStore.edit { it[textSizeKey] = pref.name }
    }

    val guestSavedProviderIds: Flow<Set<String>> = context.forpetDataStore.data.map { prefs ->
        prefs[guestSavedSetKey] ?: emptySet()
    }

    suspend fun clearGuestSavedProviders() {
        context.forpetDataStore.edit { prefs -> prefs.remove(guestSavedSetKey) }
    }

    suspend fun toggleGuestSavedProvider(providerId: String) {
        context.forpetDataStore.edit { prefs ->
            val current = (prefs[guestSavedSetKey] ?: emptySet()).toMutableSet()
            if (!current.add(providerId)) {
                current.remove(providerId)
            }
            prefs[guestSavedSetKey] = current
        }
    }

    val hasSeenWalkthrough: Flow<Boolean> = context.forpetDataStore.data.map { prefs ->
        prefs[walkthroughKey] ?: false
    }

    suspend fun setHasSeenWalkthrough(seen: Boolean = true) {
        context.forpetDataStore.edit { it[walkthroughKey] = seen }
    }

    val recentSearches: Flow<List<String>> = context.forpetDataStore.data.map { prefs ->
        prefs[recentSearchesKey]
            ?.split('\u001F')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        context.forpetDataStore.edit { prefs ->
            val current = prefs[recentSearchesKey]
                ?.split('\u001F')
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
                ?: emptyList()
            val updated = (listOf(clean) + current).take(6)
            prefs[recentSearchesKey] = updated.joinToString("\u001F")
        }
    }

    suspend fun clearRecentSearches() {
        context.forpetDataStore.edit { it.remove(recentSearchesKey) }
    }

    val notificationPreferences: Flow<NotificationPreferences> = context.forpetDataStore.data.map { prefs ->
        NotificationPreferences(
            enabled = prefs[notifEnabledKey] ?: true,
            bookingUpdates = prefs[notifBookingsKey] ?: true,
            chatMessages = prefs[notifChatKey] ?: true,
            reminders = prefs[notifRemindersKey] ?: true,
        )
    }

    suspend fun setNotificationPreferences(pref: NotificationPreferences) {
        context.forpetDataStore.edit {
            it[notifEnabledKey] = pref.enabled
            it[notifBookingsKey] = pref.bookingUpdates
            it[notifChatKey] = pref.chatMessages
            it[notifRemindersKey] = pref.reminders
        }
    }

    val hasPromptedNotifications: Flow<Boolean> = context.forpetDataStore.data.map { prefs ->
        prefs[promptedNotificationsKey] ?: false
    }

    suspend fun setHasPromptedNotifications(prompted: Boolean = true) {
        context.forpetDataStore.edit { it[promptedNotificationsKey] = prompted }
    }
}
