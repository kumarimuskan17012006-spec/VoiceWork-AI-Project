package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface CloudProfileRepository {
    fun observeProfiles(userId: String): Flow<List<VoiceProfile>>
    suspend fun saveProfile(
        userId: String,
        draft: DraftVoiceProfile,
        languageCode: String
    ): Result<String>
    suspend fun deleteProfile(userId: String, profileId: String): Result<Unit>
    fun observeJobs(userId: String): Flow<List<JobListing>>
    suspend fun saveJob(
        userId: String,
        title: String,
        employerName: String,
        village: String,
        dailyWage: String,
        contactPhone: String,
        description: String,
        languageCode: String
    ): Result<String>
    suspend fun deleteJob(userId: String, jobId: String): Result<Unit>
}

class VoiceProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : CloudProfileRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google Cloud Sync sign-in is required before accessing Firestore.")

    override fun observeProfiles(userId: String): Flow<List<VoiceProfile>> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == userId) { "Signed-in user mismatch while observing profiles." }
        val path = "users/$userId/profiles"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("profiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VoiceProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveProfile(
        userId: String,
        draft: DraftVoiceProfile,
        languageCode: String
    ): Result<String> {
        var docPath = "users/$userId/profiles"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == userId) { "Signed-in user changed; refusing cross-user write." }

            val cleanName = draft.fullName.trim().take(100)
            val cleanVillage = draft.village.trim().take(120)
            val cleanPhone = draft.phoneNumber.trim().take(24)
            val cleanSkills = draft.skills.trim().ifBlank { "सामान्य काम" }.take(250)
            val cleanAvailability = draft.availability.trim().ifBlank { "तुरंत उपलब्ध" }.take(120)
            val cleanLang = languageCode.trim().lowercase().ifBlank { "hi" }.take(10)

            require(cleanName.isNotEmpty()) { "Name is required." }
            require(cleanVillage.isNotEmpty()) { "Village or location is required." }
            require(cleanPhone.length >= 4) { "Phone number must be at least 4 characters." }

            val docRef = db.collection("users")
                .document(userId)
                .collection("profiles")
                .document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to userId,
                "role" to draft.role.key,
                "languageCode" to cleanLang,
                "fullName" to cleanName,
                "village" to cleanVillage,
                "phoneNumber" to cleanPhone,
                "skills" to cleanSkills,
                "availability" to cleanAvailability,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteProfile(userId: String, profileId: String): Result<Unit> {
        val docPath = "users/$userId/profiles/$profileId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(profileId.isNotBlank()) { "Profile ID must not be blank." }
            db.collection("users")
                .document(userId)
                .collection("profiles")
                .document(profileId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override fun observeJobs(userId: String): Flow<List<JobListing>> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == userId) { "Signed-in user mismatch while observing jobs." }
        val path = "users/$userId/jobs"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("jobs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        JobListing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveJob(
        userId: String,
        title: String,
        employerName: String,
        village: String,
        dailyWage: String,
        contactPhone: String,
        description: String,
        languageCode: String
    ): Result<String> {
        var docPath = "users/$userId/jobs"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == userId) { "Signed-in user changed; refusing cross-user job write." }

            val cleanTitle = title.trim().take(120)
            val cleanEmployer = employerName.trim().take(100)
            val cleanVillage = village.trim().take(120)
            val cleanWage = dailyWage.trim().ifBlank { "₹600/दिन" }.take(60)
            val cleanPhone = contactPhone.trim().take(24)
            val cleanDesc = description.trim().ifBlank { cleanTitle }.take(300)
            val cleanLang = languageCode.trim().lowercase().ifBlank { "hi" }.take(10)

            require(cleanTitle.isNotEmpty()) { "Job title is required." }
            require(cleanEmployer.isNotEmpty()) { "Employer name is required." }
            require(cleanVillage.isNotEmpty()) { "Village is required." }
            require(cleanPhone.length >= 4) { "Contact phone must be at least 4 characters." }

            val docRef = db.collection("users")
                .document(userId)
                .collection("jobs")
                .document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to userId,
                "title" to cleanTitle,
                "employerName" to cleanEmployer,
                "village" to cleanVillage,
                "dailyWage" to cleanWage,
                "contactPhone" to cleanPhone,
                "description" to cleanDesc,
                "languageCode" to cleanLang,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteJob(userId: String, jobId: String): Result<Unit> {
        val docPath = "users/$userId/jobs/$jobId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(jobId.isNotBlank()) { "Job ID must not be blank." }
            db.collection("users")
                .document(userId)
                .collection("jobs")
                .document(jobId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
