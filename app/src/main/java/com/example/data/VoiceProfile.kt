package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val key: String) {
    WORKER("worker"),
    EMPLOYER("employer");

    companion object {
        fun fromKey(raw: String?): UserRole =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: WORKER
    }
}

enum class RegistrationStep(val index: Int) {
    NAME(0),
    VILLAGE(1),
    PHONE(2),
    SKILLS(3),
    AVAILABILITY(4);

    fun next(): RegistrationStep? = entries.getOrNull(index + 1)
    fun previous(): RegistrationStep? = entries.getOrNull(index - 1)
}

@Keep
@IgnoreExtraProperties
data class VoiceProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = UserRole.WORKER.key,
    val languageCode: String = "hi",
    val fullName: String = "",
    val village: String = "",
    val phoneNumber: String = "",
    val skills: String = "",
    val availability: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedRole(): UserRole = UserRole.fromKey(role)
}

@Keep
@IgnoreExtraProperties
data class JobListing(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val employerName: String = "",
    val village: String = "",
    val dailyWage: String = "",
    val contactPhone: String = "",
    val description: String = "",
    val languageCode: String = "hi",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DemoSession(
    val fullName: String,
    val phoneNumber: String,
    val village: String,
    val role: UserRole
)

data class DraftVoiceProfile(
    val role: UserRole = UserRole.WORKER,
    val fullName: String = "",
    val village: String = "",
    val phoneNumber: String = "",
    val skills: String = "",
    val availability: String = ""
) {
    fun valueFor(step: RegistrationStep): String = when (step) {
        RegistrationStep.NAME -> fullName
        RegistrationStep.VILLAGE -> village
        RegistrationStep.PHONE -> phoneNumber
        RegistrationStep.SKILLS -> skills
        RegistrationStep.AVAILABILITY -> availability
    }

    fun withValue(step: RegistrationStep, value: String): DraftVoiceProfile = when (step) {
        RegistrationStep.NAME -> copy(fullName = value.trim())
        RegistrationStep.VILLAGE -> copy(village = value.trim())
        RegistrationStep.PHONE -> copy(phoneNumber = value.trim())
        RegistrationStep.SKILLS -> copy(skills = value.trim())
        RegistrationStep.AVAILABILITY -> copy(availability = value.trim())
    }

    fun isComplete(): Boolean =
        fullName.isNotBlank() &&
            village.isNotBlank() &&
            phoneNumber.isNotBlank() &&
            skills.isNotBlank() &&
            availability.isNotBlank()
}
