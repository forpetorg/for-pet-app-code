package com.forpet.app.core.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.notifications.ForpetNotificationHelper
import com.forpet.app.data.model.Pet
import java.time.LocalDate
import java.time.LocalTime

/**
 * Schedules lightweight local vaccination & deworming reminders via AlarmManager
 * (no SCHEDULE_EXACT_ALARM permission required) and stores optional deworming due dates
 * locally so existing Firestore pet documents and rules remain 100% compatible.
 */
object PetReminderHelper {
    private const val PREFS_NAME = "forpet_pet_reminders"
    private const val EXTRA_TITLE = "title"
    private const val EXTRA_BODY = "body"
    private const val EXTRA_NOTIF_ID = "notif_id"

    fun getDewormingDueDate(context: Context, petId: String): String {
        if (petId.isBlank()) return ""
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("deworm_$petId", "")
            .orEmpty()
    }

    fun setDewormingDueDate(context: Context, petId: String, dueDate: String) {
        if (petId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        val clean = dueDate.trim()
        if (clean.isEmpty()) {
            prefs.remove("deworm_$petId")
        } else {
            prefs.putString("deworm_$petId", clean)
        }
        prefs.apply()
    }

    fun scheduleForPet(
        context: Context,
        pet: Pet,
        dewormingDueDate: String = getDewormingDueDate(context, pet.id),
    ): Int {
        if (pet.id.isBlank()) return 0
        cancelForPet(context, pet.id)
        var scheduled = 0
        val vacLabel = pet.lastVaccineName.ifBlank { "vaccination" }
        scheduled += scheduleDueDateAlarms(
            context = context,
            keyPrefix = "vac_${pet.id}",
            dueDateStr = pet.vaccineDueDate,
            title7d = "${pet.name}'s $vacLabel is due in 7 days",
            body7d = "Book a quick vet visit on forpet before ${pet.vaccineDueDate}.",
            titleDue = "${pet.name}'s $vacLabel is due today",
            bodyDue = "Open forpet to view nearby vets and update ${pet.name}'s health record.",
        )
        scheduled += scheduleDueDateAlarms(
            context = context,
            keyPrefix = "deworm_${pet.id}",
            dueDateStr = dewormingDueDate,
            title7d = "${pet.name}'s deworming is due in 7 days",
            body7d = "Scheduled for $dewormingDueDate. Keep ${pet.name} protected.",
            titleDue = "${pet.name}'s deworming is due today",
            bodyDue = "Tap to open ${pet.name}'s health card in forpet.",
        )
        return scheduled
    }

    fun cancelAllForPets(context: Context, petIds: Collection<String>) {
        petIds.forEach { cancelForPet(context, it) }
    }

    fun clearAllLocalData(context: Context, petIds: Collection<String>) {
        cancelAllForPets(context, petIds)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun cancelForPet(context: Context, petId: String) {
        if (petId.isBlank()) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        for (suffix in listOf("vac_${petId}_7d", "vac_${petId}_due", "deworm_${petId}_7d", "deworm_${petId}_due")) {
            val reqCode = requestCodeFor(suffix)
            val intent = Intent(context, PetReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    internal fun computeTriggerMillis(dueDateStr: String, daysBefore: Long, nowMillis: Long): Long? {
        val clean = dueDateStr.trim()
        if (clean.isEmpty()) return null
        val date = runCatching { LocalDate.parse(clean) }.getOrNull() ?: return null
        val triggerDate = date.minusDays(daysBefore)
        val triggerMillis = triggerDate.atTime(LocalTime.of(9, 0))
            .atZone(Formatters.HYDERABAD_ZONE)
            .toInstant()
            .toEpochMilli()
        return triggerMillis.takeIf { it > nowMillis + 60_000L }
    }

    private fun scheduleDueDateAlarms(
        context: Context,
        keyPrefix: String,
        dueDateStr: String,
        title7d: String,
        body7d: String,
        titleDue: String,
        bodyDue: String,
    ): Int {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return 0
        val now = System.currentTimeMillis()
        var count = 0

        val sevenDayMillis = computeTriggerMillis(dueDateStr, 7L, now)
        if (sevenDayMillis != null) {
            scheduleSingleAlarm(context, am, "${keyPrefix}_7d", sevenDayMillis, title7d, body7d)
            count++
        }
        val dueMillis = computeTriggerMillis(dueDateStr, 0L, now)
        if (dueMillis != null) {
            scheduleSingleAlarm(context, am, "${keyPrefix}_due", dueMillis, titleDue, bodyDue)
            count++
        }
        return count
    }

    private fun scheduleSingleAlarm(
        context: Context,
        am: AlarmManager,
        key: String,
        triggerAtMillis: Long,
        title: String,
        body: String,
    ) {
        val reqCode = requestCodeFor(key)
        val intent = Intent(context, PetReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIF_ID, reqCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
    }

    private fun requestCodeFor(key: String): Int {
        val h = key.hashCode() and 0x7FFFFFFF
        return if (h == 0) 1 else h
    }

    internal const val KEY_TITLE = EXTRA_TITLE
    internal const val KEY_BODY = EXTRA_BODY
    internal const val KEY_NOTIF_ID = EXTRA_NOTIF_ID
}

class PetReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(PetReminderHelper.KEY_TITLE).orEmpty().ifBlank { return }
        val body = intent.getStringExtra(PetReminderHelper.KEY_BODY).orEmpty()
        val id = intent.getIntExtra(PetReminderHelper.KEY_NOTIF_ID, 0).takeIf { it > 0 }
        ForpetNotificationHelper.showNotification(
            context = context,
            channelId = ForpetNotificationHelper.CHANNEL_REMINDERS,
            title = title,
            body = body,
            notificationId = id,
        )
    }
}

/**
 * Reschedules all saved pet vaccination and deworming reminders after a device reboot
 * (AlarmManager alarms are cleared on restart).
 */
class PetReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val cachedPets = com.forpet.app.core.cache.OfflinePetCache.load(context).pets
        for (pet in cachedPets) {
            PetReminderHelper.scheduleForPet(context, pet)
        }
    }
}
