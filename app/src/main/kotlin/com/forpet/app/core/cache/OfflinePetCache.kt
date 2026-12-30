package com.forpet.app.core.cache

import android.content.Context
import com.forpet.app.data.model.Pet
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight on-device cache of the user's pets and emergency contact details so
 * emergency vet phone numbers, allergies, microchip IDs, and QR tags remain accessible
 * offline or while the backend is waking up.
 */
object OfflinePetCache {
    private const val PREFS_NAME = "forpet_offline_pet_cache"
    private const val KEY_PETS_JSON = "pets_json"
    private const val KEY_OWNER_NAME = "owner_name"
    private const val KEY_OWNER_PHONE = "owner_phone"
    private const val KEY_UPDATED_AT = "updated_at_ms"

    data class Snapshot(
        val pets: List<Pet>,
        val ownerName: String,
        val ownerPhone: String,
        val updatedAtMillis: Long,
    )

    fun save(context: Context, pets: List<Pet>, ownerName: String, ownerPhone: String) {
        val arr = JSONArray()
        for (pet in pets) {
            arr.put(petToJson(pet))
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PETS_JSON, arr.toString())
            .putString(KEY_OWNER_NAME, ownerName)
            .putString(KEY_OWNER_PHONE, ownerPhone)
            .putLong(KEY_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun load(context: Context): Snapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PETS_JSON, null).orEmpty()
        val pets = if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching { parsePetsJson(raw) }.getOrDefault(emptyList())
        }
        return Snapshot(
            pets = pets,
            ownerName = prefs.getString(KEY_OWNER_NAME, "").orEmpty(),
            ownerPhone = prefs.getString(KEY_OWNER_PHONE, "").orEmpty(),
            updatedAtMillis = prefs.getLong(KEY_UPDATED_AT, 0L),
        )
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    internal fun petToJson(pet: Pet): JSONObject = JSONObject().apply {
        put("id", pet.id)
        put("name", pet.name)
        put("type", pet.type)
        put("breed", pet.breed)
        put("age", pet.age)
        put("notes", pet.notes)
        put("weightKg", pet.weightKg)
        put("allergies", pet.allergies)
        put("microchipNumber", pet.microchipNumber)
        put("behaviorTags", JSONArray(pet.behaviorTags))
        put("emergencyVetName", pet.emergencyVetName)
        put("emergencyVetPhone", pet.emergencyVetPhone)
        put("lastVaccineName", pet.lastVaccineName)
        put("vaccineDueDate", pet.vaccineDueDate)
        // Skip base64 photoDataUrl in SharedPreferences to keep offline cache tiny and fast.
    }

    internal fun parsePetsJson(raw: String): List<Pet> {
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tagsArr = obj.optJSONArray("behaviorTags")
                val tags = buildList {
                    if (tagsArr != null) {
                        for (j in 0 until tagsArr.length()) {
                            tagsArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                add(
                    Pet(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        type = obj.optString("type"),
                        breed = obj.optString("breed"),
                        age = obj.optString("age"),
                        notes = obj.optString("notes"),
                        weightKg = obj.optString("weightKg"),
                        allergies = obj.optString("allergies"),
                        microchipNumber = obj.optString("microchipNumber"),
                        behaviorTags = tags,
                        emergencyVetName = obj.optString("emergencyVetName"),
                        emergencyVetPhone = obj.optString("emergencyVetPhone"),
                        lastVaccineName = obj.optString("lastVaccineName"),
                        vaccineDueDate = obj.optString("vaccineDueDate"),
                    ),
                )
            }
        }
    }
}
