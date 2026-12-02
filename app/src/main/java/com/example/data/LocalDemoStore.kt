package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val PREFS_NAME = "voicework_demo_store"
private const val KEY_SESSION = "active_demo_session"
private const val KEY_LOCAL_PROFILES = "local_profiles"
private const val KEY_LOCAL_JOBS = "local_jobs"
private const val TAG = "LocalDemoStore"

data class StoredLocalProfile(
    val localId: String,
    val profile: VoiceProfile,
    val syncedToCloud: Boolean = false
)

data class StoredLocalJob(
    val localId: String,
    val job: JobListing,
    val syncedToCloud: Boolean = false
)

/**
 * Local on-device store allowing workers and employers to register via mobile number or voice
 * immediately without requiring a Gmail account or paid SMS OTP.
 * Records can be synced securely to Firebase Firestore whenever Google Cloud Sync is connected.
 */
class LocalDemoStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSession(): DemoSession? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            DemoSession(
                fullName = obj.optString("fullName"),
                phoneNumber = obj.optString("phoneNumber"),
                village = obj.optString("village"),
                role = UserRole.fromKey(obj.optString("role"))
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse stored session", e)
            null
        }
    }

    fun saveSession(session: DemoSession) {
        val obj = JSONObject().apply {
            put("fullName", session.fullName)
            put("phoneNumber", session.phoneNumber)
            put("village", session.village)
            put("role", session.role.key)
        }
        prefs.edit().putString(KEY_SESSION, obj.toString()).apply()
    }

    fun clearSession() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    fun loadLocalProfiles(): List<StoredLocalProfile> {
        val raw = prefs.getString(KEY_LOCAL_PROFILES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val localId = obj.optString("localId", UUID.randomUUID().toString())
                val createdSec = obj.optLong("createdSec", System.currentTimeMillis() / 1000L)
                StoredLocalProfile(
                    localId = localId,
                    syncedToCloud = obj.optBoolean("syncedToCloud", false),
                    profile = VoiceProfile(
                        id = localId,
                        userId = obj.optString("userId", "local_demo"),
                        role = obj.optString("role", UserRole.WORKER.key),
                        languageCode = obj.optString("languageCode", "hi"),
                        fullName = obj.optString("fullName"),
                        village = obj.optString("village"),
                        phoneNumber = obj.optString("phoneNumber"),
                        skills = obj.optString("skills"),
                        availability = obj.optString("availability"),
                        createdAt = Timestamp(createdSec, 0),
                        updatedAt = Timestamp(createdSec, 0)
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse local profiles", e)
            emptyList()
        }
    }

    fun addLocalProfile(draft: DraftVoiceProfile, languageCode: String, syncedToCloud: Boolean): StoredLocalProfile {
        val nowSec = System.currentTimeMillis() / 1000L
        val localId = "local_${UUID.randomUUID().toString().take(12)}"
        val entry = StoredLocalProfile(
            localId = localId,
            syncedToCloud = syncedToCloud,
            profile = VoiceProfile(
                id = localId,
                userId = "local_demo",
                role = draft.role.key,
                languageCode = languageCode,
                fullName = draft.fullName.trim(),
                village = draft.village.trim(),
                phoneNumber = draft.phoneNumber.trim(),
                skills = draft.skills.trim(),
                availability = draft.availability.trim(),
                createdAt = Timestamp(nowSec, 0),
                updatedAt = Timestamp(nowSec, 0)
            )
        )
        val updated = listOf(entry) + loadLocalProfiles()
        persistProfiles(updated)
        return entry
    }

    fun markProfileSynced(localId: String) {
        val updated = loadLocalProfiles().map {
            if (it.localId == localId) it.copy(syncedToCloud = true) else it
        }
        persistProfiles(updated)
    }

    fun deleteLocalProfile(localId: String) {
        val updated = loadLocalProfiles().filterNot { it.localId == localId }
        persistProfiles(updated)
    }

    private fun persistProfiles(items: List<StoredLocalProfile>) {
        val arr = JSONArray()
        items.forEach { item ->
            val p = item.profile
            arr.put(
                JSONObject().apply {
                    put("localId", item.localId)
                    put("syncedToCloud", item.syncedToCloud)
                    put("userId", p.userId)
                    put("role", p.role)
                    put("languageCode", p.languageCode)
                    put("fullName", p.fullName)
                    put("village", p.village)
                    put("phoneNumber", p.phoneNumber)
                    put("skills", p.skills)
                    put("availability", p.availability)
                    put("createdSec", p.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                }
            )
        }
        prefs.edit().putString(KEY_LOCAL_PROFILES, arr.toString()).apply()
    }

    fun loadLocalJobs(): List<StoredLocalJob> {
        val raw = prefs.getString(KEY_LOCAL_JOBS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val localId = obj.optString("localId", UUID.randomUUID().toString())
                val createdSec = obj.optLong("createdSec", System.currentTimeMillis() / 1000L)
                StoredLocalJob(
                    localId = localId,
                    syncedToCloud = obj.optBoolean("syncedToCloud", false),
                    job = JobListing(
                        id = localId,
                        userId = obj.optString("userId", "local_demo"),
                        title = obj.optString("title"),
                        employerName = obj.optString("employerName"),
                        village = obj.optString("village"),
                        dailyWage = obj.optString("dailyWage"),
                        contactPhone = obj.optString("contactPhone"),
                        description = obj.optString("description"),
                        languageCode = obj.optString("languageCode", "hi"),
                        createdAt = Timestamp(createdSec, 0),
                        updatedAt = Timestamp(createdSec, 0)
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse local jobs", e)
            emptyList()
        }
    }

    fun addLocalJob(
        title: String,
        employerName: String,
        village: String,
        dailyWage: String,
        contactPhone: String,
        description: String,
        languageCode: String,
        syncedToCloud: Boolean
    ): StoredLocalJob {
        val nowSec = System.currentTimeMillis() / 1000L
        val localId = "job_${UUID.randomUUID().toString().take(12)}"
        val entry = StoredLocalJob(
            localId = localId,
            syncedToCloud = syncedToCloud,
            job = JobListing(
                id = localId,
                userId = "local_demo",
                title = title.trim(),
                employerName = employerName.trim(),
                village = village.trim(),
                dailyWage = dailyWage.trim(),
                contactPhone = contactPhone.trim(),
                description = description.trim(),
                languageCode = languageCode,
                createdAt = Timestamp(nowSec, 0),
                updatedAt = Timestamp(nowSec, 0)
            )
        )
        val updated = listOf(entry) + loadLocalJobs()
        persistJobs(updated)
        return entry
    }

    fun markJobSynced(localId: String) {
        val updated = loadLocalJobs().map {
            if (it.localId == localId) it.copy(syncedToCloud = true) else it
        }
        persistJobs(updated)
    }

    fun deleteLocalJob(localId: String) {
        val updated = loadLocalJobs().filterNot { it.localId == localId }
        persistJobs(updated)
    }

    private fun persistJobs(items: List<StoredLocalJob>) {
        val arr = JSONArray()
        items.forEach { item ->
            val j = item.job
            arr.put(
                JSONObject().apply {
                    put("localId", item.localId)
                    put("syncedToCloud", item.syncedToCloud)
                    put("userId", j.userId)
                    put("title", j.title)
                    put("employerName", j.employerName)
                    put("village", j.village)
                    put("dailyWage", j.dailyWage)
                    put("contactPhone", j.contactPhone)
                    put("description", j.description)
                    put("languageCode", j.languageCode)
                    put("createdSec", j.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                }
            )
        }
        prefs.edit().putString(KEY_LOCAL_JOBS, arr.toString()).apply()
    }
}
