package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VoiceAiProcessor
import com.example.ai.VoiceJobPostingExtraction
import com.example.ai.VoiceJobSearchResult
import com.example.data.CloudProfileRepository
import com.example.data.DemoSession
import com.example.data.DraftVoiceProfile
import com.example.data.JobListing
import com.example.data.LocalDemoStore
import com.example.data.RegistrationStep
import com.example.data.StoredLocalJob
import com.example.data.StoredLocalProfile
import com.example.data.UserRole
import com.example.data.VoiceProfile
import com.example.localization.AppLanguage
import com.example.localization.VoiceWorkStrings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "VoiceWorkViewModel"

enum class VoiceWorkScreen {
    WELCOME,
    MOBILE_LOGIN,
    REGISTRATION,
    CONFIRMATION,
    SAVED_PROFILES,
    VOICE_JOB_SEARCH,
    POST_JOB
}

sealed interface ProfilesUiState {
    data object Loading : ProfilesUiState
    data class Success(val profiles: List<VoiceProfile>) : ProfilesUiState
    data class Error(val message: String) : ProfilesUiState
}

data class VoiceWorkUiState(
    val currentScreen: VoiceWorkScreen = VoiceWorkScreen.WELCOME,
    val detectedLanguage: AppLanguage = AppLanguage.HINDI,
    val languageDetectedByVoice: Boolean = false,
    val activeSession: DemoSession? = null,
    val selectedRole: UserRole = UserRole.WORKER,
    val currentStep: RegistrationStep = RegistrationStep.NAME,
    val editingSingleStepFromConfirm: Boolean = false,
    val draftProfile: DraftVoiceProfile = DraftVoiceProfile(),
    val isProcessingAi: Boolean = false,
    val isTranscribingAudio: Boolean = false,
    val isSavingProfile: Boolean = false,
    val isSyncingCloud: Boolean = false,
    val lastSpokenTranscript: String = "",
    val recognizedSpeechText: String = "",
    val currentStepInputText: String = "",
    val stepSuccessMessage: String? = null,
    val assistantMessage: String = "",
    val lastJobSearchQuery: String = "",
    val jobSearchResult: VoiceJobSearchResult? = null,
    val jobPostingVoiceDraft: VoiceJobPostingExtraction? = null,
    val errorMessage: String? = null,
    val isPermissionError: Boolean = false,
    val statusBanner: String? = null,
    val savedSuccessBanner: Boolean = false,
    val showVoiceFallbackInput: Boolean = false
)

data class SpokenCue(
    val text: String,
    val language: AppLanguage
)

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceWorkViewModel(
    private val repository: CloudProfileRepository,
    private val localStore: LocalDemoStore,
    private val geminiProcessor: VoiceAiProcessor
) : ViewModel() {

    private val _cloudUserId = MutableStateFlow<String?>(null)
    val cloudUserId: StateFlow<String?> = _cloudUserId.asStateFlow()

    private val _localProfiles = MutableStateFlow<List<StoredLocalProfile>>(localStore.loadLocalProfiles())
    private val _localJobs = MutableStateFlow<List<StoredLocalJob>>(localStore.loadLocalJobs())

    private val _uiState = MutableStateFlow(
        VoiceWorkUiState(
            activeSession = localStore.loadSession(),
            selectedRole = localStore.loadSession()?.role ?: UserRole.WORKER
        )
    )
    val uiState: StateFlow<VoiceWorkUiState> = _uiState.asStateFlow()

    private val _spokenCues = MutableSharedFlow<SpokenCue>(extraBufferCapacity = 4)
    val spokenCues: SharedFlow<SpokenCue> = _spokenCues.asSharedFlow()

    // Firestore streams are strictly gated behind a non-blank authenticated cloud UID
    private val cloudProfilesFlow = _cloudUserId.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) {
            flowOf<Result<List<VoiceProfile>>>(Result.success(emptyList()))
        } else {
            repository.observeProfiles(uid)
                .map { Result.success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing cloud profiles", rootError)
                    emit(Result.failure(rootError))
                }
        }
    }

    private val cloudJobsFlow = _cloudUserId.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) {
            flowOf<List<JobListing>>(emptyList())
        } else {
            repository.observeJobs(uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing cloud jobs", firestoreError ?: error)
                    emit(emptyList())
                }
        }
    }

    // Unified profile list: merges Firestore cloud profiles with unsynced local demo profiles
    val savedProfilesState: StateFlow<ProfilesUiState> = combine(
        cloudProfilesFlow,
        _localProfiles
    ) { cloudResult, localEntries ->
        cloudResult.fold(
            onSuccess = { cloudList ->
                val unsyncedLocal = localEntries.filterNot { it.syncedToCloud }.map { it.profile }
                val merged = (cloudList + unsyncedLocal).sortedByDescending { it.createdAt?.seconds ?: 0L }
                ProfilesUiState.Success(merged)
            },
            onFailure = { error ->
                val localOnly = localEntries.map { it.profile }
                if (localOnly.isNotEmpty()) {
                    ProfilesUiState.Success(localOnly)
                } else {
                    ProfilesUiState.Error(error.message ?: "Failed to load profiles.")
                }
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ProfilesUiState.Success(_localProfiles.value.map { it.profile })
    )

    val allJobs: StateFlow<List<JobListing>> = combine(
        cloudJobsFlow,
        _localJobs
    ) { cloudList, localEntries ->
        val unsyncedLocal = localEntries.filterNot { it.syncedToCloud }.map { it.job }
        (cloudList + unsyncedLocal).sortedByDescending { it.createdAt?.seconds ?: 0L }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = _localJobs.value.map { it.job }
    )

    fun onCloudUserChanged(uid: String?) {
        val previous = _cloudUserId.value
        _cloudUserId.value = uid
        if (!uid.isNullOrBlank() && uid != previous) {
            syncLocalRecordsToCloud(uid)
        }
    }

    private fun syncLocalRecordsToCloud(uid: String) {
        viewModelScope.launch {
            val pendingProfiles = _localProfiles.value.filterNot { it.syncedToCloud }
            val pendingJobs = _localJobs.value.filterNot { it.syncedToCloud }
            if (pendingProfiles.isEmpty() && pendingJobs.isEmpty()) return@launch

            _uiState.update { it.copy(isSyncingCloud = true) }
            pendingProfiles.forEach { entry ->
                val p = entry.profile
                val res = repository.saveProfile(
                    userId = uid,
                    draft = DraftVoiceProfile(
                        role = p.resolvedRole(),
                        fullName = p.fullName,
                        village = p.village,
                        phoneNumber = p.phoneNumber,
                        skills = p.skills,
                        availability = p.availability
                    ),
                    languageCode = p.languageCode
                )
                if (res.isSuccess) {
                    localStore.markProfileSynced(entry.localId)
                }
            }
            pendingJobs.forEach { entry ->
                val j = entry.job
                val res = repository.saveJob(
                    userId = uid,
                    title = j.title,
                    employerName = j.employerName,
                    village = j.village,
                    dailyWage = j.dailyWage,
                    contactPhone = j.contactPhone,
                    description = j.description,
                    languageCode = j.languageCode
                )
                if (res.isSuccess) {
                    localStore.markJobSynced(entry.localId)
                }
            }
            _localProfiles.value = localStore.loadLocalProfiles()
            _localJobs.value = localStore.loadLocalJobs()
            _uiState.update { it.copy(isSyncingCloud = false) }
        }
    }

    fun selectLanguage(language: AppLanguage) {
        _uiState.update {
            it.copy(
                detectedLanguage = language,
                errorMessage = null
            )
        }
    }

    fun speakText(text: String) {
        val lang = _uiState.value.detectedLanguage
        _spokenCues.tryEmit(SpokenCue(text, lang))
    }

    fun speakWelcomeGreeting() {
        val lang = _uiState.value.detectedLanguage
        val copy = VoiceWorkStrings.forLanguage(lang)
        _spokenCues.tryEmit(SpokenCue(copy.welcomeVoiceGreeting, lang))
    }

    fun openMobileLogin(role: UserRole) {
        _uiState.update {
            it.copy(
                currentScreen = VoiceWorkScreen.MOBILE_LOGIN,
                selectedRole = role,
                errorMessage = null,
                statusBanner = null
            )
        }
    }

    fun updateSelectedRole(role: UserRole) {
        _uiState.update { it.copy(selectedRole = role) }
    }

    fun submitMobileDemoRegistration(
        role: UserRole,
        fullName: String,
        phoneNumber: String,
        village: String,
        skills: String
    ) {
        val state = _uiState.value
        if (state.isSavingProfile) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true, errorMessage = null) }
            val lang = state.detectedLanguage
            val defaultSkills = skills.ifBlank {
                when (lang) {
                    AppLanguage.BHOJPURI -> if (role == UserRole.WORKER) "सामान्य काम" else "कामगार चाहीं"
                    AppLanguage.ENGLISH -> if (role == UserRole.WORKER) "General Work" else "Hiring Workers"
                    AppLanguage.HINDI -> if (role == UserRole.WORKER) "सामान्य काम" else "कामगार चाहिए"
                }
            }
            val defaultAvailability = when (lang) {
                AppLanguage.BHOJPURI -> "तुरंत तैयार बानी"
                AppLanguage.ENGLISH -> "Available immediately"
                AppLanguage.HINDI -> "तुरंत उपलब्ध"
            }

            val draft = DraftVoiceProfile(
                role = role,
                fullName = fullName,
                village = village,
                phoneNumber = phoneNumber,
                skills = defaultSkills,
                availability = defaultAvailability
            )
            val session = DemoSession(
                fullName = fullName,
                phoneNumber = phoneNumber,
                village = village,
                role = role
            )
            localStore.saveSession(session)

            val uid = _cloudUserId.value
            val synced = if (!uid.isNullOrBlank()) {
                repository.saveProfile(uid, draft, lang.code).isSuccess
            } else {
                false
            }
            localStore.addLocalProfile(draft, lang.code, syncedToCloud = synced)
            _localProfiles.value = localStore.loadLocalProfiles()

            val copy = VoiceWorkStrings.forLanguage(lang)
            _uiState.update {
                it.copy(
                    isSavingProfile = false,
                    activeSession = session,
                    selectedRole = role,
                    currentScreen = VoiceWorkScreen.SAVED_PROFILES,
                    savedSuccessBanner = true,
                    errorMessage = null
                )
            }
            _spokenCues.tryEmit(SpokenCue(copy.profileSavedBanner, lang))
        }
    }

    fun clearDemoSession() {
        localStore.clearSession()
        _uiState.update { it.copy(activeSession = null) }
    }

    fun startVoiceRegistration(role: UserRole) {
        val lang = _uiState.value.detectedLanguage
        val copy = VoiceWorkStrings.forLanguage(lang)
        val firstQuestion = copy.stepQuestion(RegistrationStep.NAME, role)
        _uiState.update {
            it.copy(
                currentScreen = VoiceWorkScreen.REGISTRATION,
                selectedRole = role,
                currentStep = RegistrationStep.NAME,
                editingSingleStepFromConfirm = false,
                draftProfile = DraftVoiceProfile(role = role),
                lastSpokenTranscript = "",
                recognizedSpeechText = "",
                currentStepInputText = "",
                stepSuccessMessage = null,
                assistantMessage = firstQuestion,
                errorMessage = null,
                savedSuccessBanner = false,
                showVoiceFallbackInput = false
            )
        }
        _spokenCues.tryEmit(SpokenCue(firstQuestion, lang))
    }

    fun updateCurrentStepInputText(value: String) {
        _uiState.update {
            it.copy(
                currentStepInputText = value.take(160),
                errorMessage = null
            )
        }
    }

    fun openVoiceJobSearch() {
        val lang = _uiState.value.detectedLanguage
        val copy = VoiceWorkStrings.forLanguage(lang)
        _uiState.update {
            it.copy(
                currentScreen = VoiceWorkScreen.VOICE_JOB_SEARCH,
                errorMessage = null,
                showVoiceFallbackInput = false
            )
        }
        _spokenCues.tryEmit(SpokenCue(copy.jobSearchPrompt, lang))
    }

    fun openPostJob() {
        _uiState.update {
            it.copy(
                currentScreen = VoiceWorkScreen.POST_JOB,
                errorMessage = null
            )
        }
    }

    fun submitEmployerJob(
        title: String,
        employerName: String,
        village: String,
        dailyWage: String,
        contactPhone: String,
        description: String
    ) {
        val state = _uiState.value
        if (state.isSavingProfile) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true, errorMessage = null) }
            val lang = state.detectedLanguage
            val uid = _cloudUserId.value
            val synced = if (!uid.isNullOrBlank()) {
                repository.saveJob(
                    userId = uid,
                    title = title,
                    employerName = employerName,
                    village = village,
                    dailyWage = dailyWage,
                    contactPhone = contactPhone,
                    description = description,
                    languageCode = lang.code
                ).isSuccess
            } else {
                false
            }
            localStore.addLocalJob(
                title = title,
                employerName = employerName,
                village = village,
                dailyWage = dailyWage,
                contactPhone = contactPhone,
                description = description,
                languageCode = lang.code,
                syncedToCloud = synced
            )
            _localJobs.value = localStore.loadLocalJobs()

            val copy = VoiceWorkStrings.forLanguage(lang)
            _uiState.update {
                it.copy(
                    isSavingProfile = false,
                    currentScreen = VoiceWorkScreen.VOICE_JOB_SEARCH,
                    statusBanner = copy.jobPostedSuccess,
                    errorMessage = null
                )
            }
            _spokenCues.tryEmit(SpokenCue(copy.jobPostedSuccess, lang))
        }
    }

    fun openSavedProfiles() {
        _uiState.update {
            it.copy(
                currentScreen = VoiceWorkScreen.SAVED_PROFILES,
                errorMessage = null
            )
        }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        return when (state.currentScreen) {
            VoiceWorkScreen.WELCOME -> false
            VoiceWorkScreen.MOBILE_LOGIN,
            VoiceWorkScreen.VOICE_JOB_SEARCH,
            VoiceWorkScreen.POST_JOB -> {
                _uiState.update {
                    it.copy(currentScreen = VoiceWorkScreen.WELCOME, errorMessage = null)
                }
                true
            }
            VoiceWorkScreen.REGISTRATION -> {
                if (state.editingSingleStepFromConfirm) {
                    _uiState.update {
                        it.copy(
                            currentScreen = VoiceWorkScreen.CONFIRMATION,
                            editingSingleStepFromConfirm = false,
                            errorMessage = null
                        )
                    }
                } else {
                    val prev = state.currentStep.previous()
                    if (prev != null) {
                        val copy = VoiceWorkStrings.forLanguage(state.detectedLanguage)
                        val q = copy.stepQuestion(prev, state.selectedRole)
                        _uiState.update {
                            it.copy(
                                currentStep = prev,
                                currentStepInputText = it.draftProfile.valueFor(prev),
                                stepSuccessMessage = null,
                                assistantMessage = q,
                                errorMessage = null
                            )
                        }
                        _spokenCues.tryEmit(SpokenCue(q, state.detectedLanguage))
                    } else {
                        _uiState.update {
                            it.copy(currentScreen = VoiceWorkScreen.WELCOME, errorMessage = null)
                        }
                    }
                }
                true
            }
            VoiceWorkScreen.CONFIRMATION -> {
                val copy = VoiceWorkStrings.forLanguage(state.detectedLanguage)
                val q = copy.stepQuestion(RegistrationStep.AVAILABILITY, state.selectedRole)
                _uiState.update {
                    it.copy(
                        currentScreen = VoiceWorkScreen.REGISTRATION,
                        currentStep = RegistrationStep.AVAILABILITY,
                        editingSingleStepFromConfirm = false,
                        assistantMessage = q,
                        errorMessage = null
                    )
                }
                true
            }
            VoiceWorkScreen.SAVED_PROFILES -> {
                _uiState.update {
                    it.copy(
                        currentScreen = VoiceWorkScreen.WELCOME,
                        savedSuccessBanner = false,
                        errorMessage = null
                    )
                }
                true
            }
        }
    }

    fun replayCurrentQuestion() {
        val state = _uiState.value
        val copy = VoiceWorkStrings.forLanguage(state.detectedLanguage)
        val question = copy.stepQuestion(state.currentStep, state.selectedRole)
        _spokenCues.tryEmit(SpokenCue(question, state.detectedLanguage))
    }

    fun toggleFallbackInput(show: Boolean) {
        _uiState.update { it.copy(showVoiceFallbackInput = show, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, isPermissionError = false) }
    }

    fun clearRecognizedSpeech() {
        _uiState.update {
            it.copy(
                recognizedSpeechText = "",
                lastSpokenTranscript = "",
                errorMessage = null,
                isPermissionError = false
            )
        }
    }

    fun onVoiceError(
        message: String,
        offerFallback: Boolean,
        isPermissionError: Boolean = false
    ) {
        _uiState.update {
            it.copy(
                errorMessage = message,
                isPermissionError = isPermissionError,
                isTranscribingAudio = false,
                showVoiceFallbackInput = false // Keep error visible inline alongside manual text fallback instead of covering screen
            )
        }
    }

    private fun buildTranscriptionContextHint(state: VoiceWorkUiState): String {
        val copy = VoiceWorkStrings.forLanguage(state.detectedLanguage)
        return when (state.currentScreen) {
            VoiceWorkScreen.REGISTRATION -> {
                val question = copy.stepQuestion(state.currentStep, state.selectedRole)
                when (state.currentStep) {
                    RegistrationStep.NAME ->
                        "User is answering: '$question' (Full Name). Expect a Hindi (hi-IN), Hinglish, Bhojpuri, or English personal name (1 to 4 words)."
                    RegistrationStep.VILLAGE ->
                        "User is answering: '$question' (Village, town, district, or city in India)."
                    RegistrationStep.PHONE ->
                        "User is answering: '$question' (10-digit Indian mobile number spoken in Hindi, Bhojpuri, or English)."
                    RegistrationStep.SKILLS ->
                        "User is answering: '$question' (Indian job category or trade skill like राजमिस्त्री, मजदूरी, बिजली मिस्त्री, प्लंबर, ड्राइवर, Electrician)."
                    RegistrationStep.AVAILABILITY ->
                        "User is answering: '$question' (Work experience and availability to start work)."
                }
            }
            VoiceWorkScreen.VOICE_JOB_SEARCH ->
                "Worker is searching for a local job in Hindi (hi-IN), Bhojpuri, Hinglish, or English (skill + city/village)."
            VoiceWorkScreen.POST_JOB ->
                "Employer is dictating local job posting details (job category, village/city, daily wage, phone number)."
            else ->
                "User is speaking on VoiceWork AI home screen in Hindi (hi-IN), Bhojpuri, Hinglish, or English."
        }
    }

    fun transcribeAndProcessAudio(
        wavBytes: ByteArray,
        onTranscribed: (String) -> Unit = {},
        onTranscriptionError: (String) -> Unit = {}
    ) {
        val state = _uiState.value
        if (state.isTranscribingAudio || state.isProcessingAi) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTranscribingAudio = true,
                    errorMessage = null,
                    isPermissionError = false
                )
            }
            val contextHint = buildTranscriptionContextHint(state)
            val result = geminiProcessor.transcribeAudioWav(
                wavBytes = wavBytes,
                preferredLanguage = state.detectedLanguage,
                contextHint = contextHint
            )
            result.fold(
                onSuccess = { transcription ->
                    val cleanText = transcription.transcript.trim()
                    // Preserve Hindi/Bhojpuri UI when a user speaks a short English/Hinglish personal name on the NAME step
                    val resolvedLang = if (
                        state.currentScreen == VoiceWorkScreen.REGISTRATION &&
                        state.currentStep == RegistrationStep.NAME &&
                        state.detectedLanguage != AppLanguage.ENGLISH &&
                        transcription.detectedLanguage == AppLanguage.ENGLISH &&
                        !cleanText.contains("my name is", ignoreCase = true) &&
                        !cleanText.contains("english", ignoreCase = true)
                    ) {
                        state.detectedLanguage
                    } else {
                        transcription.detectedLanguage
                    }
                    _uiState.update {
                        it.copy(
                            isTranscribingAudio = false,
                            detectedLanguage = resolvedLang,
                            languageDetectedByVoice = true,
                            recognizedSpeechText = cleanText,
                            lastSpokenTranscript = cleanText,
                            currentStepInputText = if (it.currentScreen == VoiceWorkScreen.REGISTRATION) cleanText else it.currentStepInputText,
                            errorMessage = null
                        )
                    }
                    onTranscribed(cleanText)
                    processSpokenUtterance(cleanText)
                },
                onFailure = { error ->
                    val message = error.localizedMessage
                        ?: "Could not transcribe voice recording. Please try speaking again."
                    _uiState.update {
                        it.copy(
                            isTranscribingAudio = false,
                            errorMessage = message,
                            showVoiceFallbackInput = false
                        )
                    }
                    onTranscriptionError(message)
                }
            )
        }
    }

    fun processSpokenUtterance(transcript: String) {
        val cleaned = transcript.trim()
        if (cleaned.isEmpty()) return

        val state = _uiState.value
        if (state.isProcessingAi) return

        _uiState.update {
            it.copy(
                recognizedSpeechText = cleaned,
                lastSpokenTranscript = cleaned,
                currentStepInputText = if (it.currentScreen == VoiceWorkScreen.REGISTRATION) cleaned else it.currentStepInputText,
                errorMessage = null,
                isPermissionError = false
            )
        }

        when (state.currentScreen) {
            VoiceWorkScreen.WELCOME -> handleWelcomeUtterance(cleaned)
            VoiceWorkScreen.REGISTRATION -> handleRegistrationUtterance(cleaned)
            VoiceWorkScreen.VOICE_JOB_SEARCH -> handleJobSearchUtterance(cleaned)
            VoiceWorkScreen.POST_JOB -> handleJobPostingUtterance(cleaned)
            else -> Unit
        }
    }

    fun handleJobPostingUtterance(spokenText: String) {
        val cleaned = spokenText.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update {
                it.copy(
                    isProcessingAi = true,
                    recognizedSpeechText = cleaned,
                    lastSpokenTranscript = cleaned,
                    errorMessage = null,
                    isPermissionError = false
                )
            }
            val result = geminiProcessor.parseJobPostingUtterance(cleaned, state.detectedLanguage)
            result.fold(
                onSuccess = { extracted ->
                    _uiState.update {
                        it.copy(
                            isProcessingAi = false,
                            detectedLanguage = extracted.detectedLanguage,
                            languageDetectedByVoice = true,
                            jobPostingVoiceDraft = extracted,
                            errorMessage = null
                        )
                    }
                    if (extracted.spokenReply.isNotBlank()) {
                        _spokenCues.tryEmit(SpokenCue(extracted.spokenReply, extracted.detectedLanguage))
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isProcessingAi = false,
                            errorMessage = error.localizedMessage ?: "Failed to parse job posting voice input."
                        )
                    }
                }
            )
        }
    }

    private fun handleWelcomeUtterance(transcript: String) {
        viewModelScope.launch {
            val currentLang = _uiState.value.detectedLanguage
            _uiState.update {
                it.copy(
                    isProcessingAi = true,
                    lastSpokenTranscript = transcript,
                    errorMessage = null,
                    showVoiceFallbackInput = false
                )
            }

            val result = geminiProcessor.detectWelcomeUtterance(transcript, currentLang)
            result.fold(
                onSuccess = { intent ->
                    val detectedLang = intent.detectedLanguage
                    if (intent.wantsJobSearch) {
                        _uiState.update {
                            it.copy(
                                currentScreen = VoiceWorkScreen.VOICE_JOB_SEARCH,
                                detectedLanguage = detectedLang,
                                languageDetectedByVoice = true,
                                isProcessingAi = false
                            )
                        }
                        handleJobSearchUtterance(transcript)
                        return@fold
                    }

                    val role = intent.detectedRole ?: _uiState.value.selectedRole
                    val copy = VoiceWorkStrings.forLanguage(detectedLang)

                    val hasName = !intent.extractedName.isNullOrBlank()
                    val startStep = if (hasName) RegistrationStep.VILLAGE else RegistrationStep.NAME
                    val draft = DraftVoiceProfile(
                        role = role,
                        fullName = intent.extractedName.orEmpty()
                    )
                    val nextQuestion = copy.stepQuestion(startStep, role)
                    val combinedVoice = if (intent.spokenReply.isNotBlank()) {
                        "${intent.spokenReply} $nextQuestion"
                    } else {
                        nextQuestion
                    }

                    _uiState.update {
                        it.copy(
                            currentScreen = VoiceWorkScreen.REGISTRATION,
                            detectedLanguage = detectedLang,
                            languageDetectedByVoice = true,
                            selectedRole = role,
                            currentStep = startStep,
                            editingSingleStepFromConfirm = false,
                            draftProfile = draft,
                            isProcessingAi = false,
                            assistantMessage = combinedVoice,
                            errorMessage = null
                        )
                    }
                    _spokenCues.tryEmit(SpokenCue(combinedVoice, detectedLang))
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isProcessingAi = false,
                            errorMessage = error.localizedMessage
                                ?: "Could not understand your voice. Please try again."
                        )
                    }
                }
            )
        }
    }

    private fun handleRegistrationUtterance(transcript: String) {
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update {
                it.copy(
                    isProcessingAi = true,
                    lastSpokenTranscript = transcript,
                    errorMessage = null,
                    showVoiceFallbackInput = false
                )
            }

            val result = geminiProcessor.processRegistrationUtterance(
                spokenText = transcript,
                step = state.currentStep,
                role = state.selectedRole,
                currentLanguage = state.detectedLanguage
            )

            result.fold(
                onSuccess = { extraction ->
                    val newLang = extraction.detectedLanguage
                    val copy = VoiceWorkStrings.forLanguage(newLang)

                    if (extraction.languageSwitchOnly || !extraction.answerValid) {
                        val currentQuestion = copy.stepQuestion(state.currentStep, state.selectedRole)
                        val reply = if (extraction.spokenReply.isNotBlank()) {
                            "${extraction.spokenReply} $currentQuestion"
                        } else {
                            currentQuestion
                        }
                        _uiState.update {
                            it.copy(
                                detectedLanguage = newLang,
                                languageDetectedByVoice = true,
                                isProcessingAi = false,
                                assistantMessage = reply,
                                errorMessage = null
                            )
                        }
                        _spokenCues.tryEmit(SpokenCue(reply, newLang))
                        return@fold
                    }

                    val updatedDraft = state.draftProfile.withValue(
                        state.currentStep,
                        extraction.extractedValue
                    )
                    val capturedSuccessText = "✓ ${copy.stepLabel(state.currentStep)}: ${extraction.extractedValue}"

                    if (state.editingSingleStepFromConfirm && updatedDraft.isComplete()) {
                        val confirmCue = when (newLang) {
                            AppLanguage.BHOJPURI -> "${extraction.spokenReply} कृपया आपन जानकारी जाँचीं आ सेव करीं।"
                            AppLanguage.ENGLISH -> "${extraction.spokenReply} Please review and save your profile."
                            AppLanguage.HINDI -> "${extraction.spokenReply} कृपया अपनी जानकारी जांचें और सेव करें।"
                        }
                        _uiState.update {
                            it.copy(
                                detectedLanguage = newLang,
                                languageDetectedByVoice = true,
                                draftProfile = updatedDraft,
                                currentStepInputText = extraction.extractedValue,
                                stepSuccessMessage = capturedSuccessText,
                                editingSingleStepFromConfirm = false,
                                currentScreen = VoiceWorkScreen.CONFIRMATION,
                                isProcessingAi = false,
                                assistantMessage = confirmCue,
                                errorMessage = null
                            )
                        }
                        _spokenCues.tryEmit(SpokenCue(confirmCue, newLang))
                        return@fold
                    }

                    val nextStep = state.currentStep.next()
                    if (nextStep != null) {
                        val baseNextQuestion = copy.stepQuestion(nextStep, state.selectedRole)
                        // Explicitly carry the recognized name forward into the next AI conversation step
                        val personalizedNextQuestion = if (
                            state.currentStep == RegistrationStep.NAME &&
                            updatedDraft.fullName.isNotBlank()
                        ) {
                            when (newLang) {
                                AppLanguage.BHOJPURI -> "${updatedDraft.fullName} जी, $baseNextQuestion"
                                AppLanguage.ENGLISH -> "${updatedDraft.fullName}, $baseNextQuestion"
                                AppLanguage.HINDI -> "${updatedDraft.fullName} जी, $baseNextQuestion"
                            }
                        } else {
                            baseNextQuestion
                        }
                        val combined = if (extraction.spokenReply.isNotBlank()) {
                            "${extraction.spokenReply} $personalizedNextQuestion"
                        } else {
                            personalizedNextQuestion
                        }
                        _uiState.update {
                            it.copy(
                                detectedLanguage = newLang,
                                languageDetectedByVoice = true,
                                draftProfile = updatedDraft,
                                currentStep = nextStep,
                                currentStepInputText = updatedDraft.valueFor(nextStep),
                                stepSuccessMessage = capturedSuccessText,
                                isProcessingAi = false,
                                assistantMessage = combined,
                                errorMessage = null
                            )
                        }
                        _spokenCues.tryEmit(SpokenCue(combined, newLang))
                    } else {
                        val summaryPrompt = when (newLang) {
                            AppLanguage.BHOJPURI -> "${extraction.spokenReply} बढ़िया! रउआ सब जानकारी तैयार बा। जाँचीं आ सेव बटन दबाईं।"
                            AppLanguage.ENGLISH -> "${extraction.spokenReply} Great! All details are ready. Review and tap Confirm & Save."
                            AppLanguage.HINDI -> "${extraction.spokenReply} बढ़िया! आपकी सभी जानकारी तैयार है। जांचें और सेव बटन दबाएं।"
                        }
                        _uiState.update {
                            it.copy(
                                detectedLanguage = newLang,
                                languageDetectedByVoice = true,
                                draftProfile = updatedDraft,
                                currentStepInputText = extraction.extractedValue,
                                stepSuccessMessage = capturedSuccessText,
                                currentScreen = VoiceWorkScreen.CONFIRMATION,
                                isProcessingAi = false,
                                assistantMessage = summaryPrompt,
                                errorMessage = null
                            )
                        }
                        _spokenCues.tryEmit(SpokenCue(summaryPrompt, newLang))
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isProcessingAi = false,
                            currentStepInputText = transcript,
                            errorMessage = error.localizedMessage
                                ?: "AI could not process your response. Please try again."
                        )
                    }
                }
            )
        }
    }

    fun handleJobSearchUtterance(query: String) {
        val cleanedQuery = query.trim()
        if (cleanedQuery.isEmpty()) return
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update {
                it.copy(
                    isProcessingAi = true,
                    recognizedSpeechText = cleanedQuery,
                    lastSpokenTranscript = cleanedQuery,
                    lastJobSearchQuery = cleanedQuery,
                    errorMessage = null,
                    isPermissionError = false,
                    showVoiceFallbackInput = false
                )
            }

            val availableJobs = (allJobs.value + _localJobs.value.map { it.job })
                .distinctBy { it.id }

            val result = geminiProcessor.searchJobsByVoice(
                spokenQuery = cleanedQuery,
                availableJobs = availableJobs,
                currentLanguage = state.detectedLanguage
            )
            result.fold(
                onSuccess = { searchRes ->
                    _uiState.update {
                        it.copy(
                            detectedLanguage = searchRes.detectedLanguage,
                            languageDetectedByVoice = true,
                            jobSearchResult = searchRes,
                            isProcessingAi = false,
                            errorMessage = null
                        )
                    }
                    if (searchRes.spokenSummary.isNotBlank()) {
                        _spokenCues.tryEmit(SpokenCue(searchRes.spokenSummary, searchRes.detectedLanguage))
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isProcessingAi = false,
                            errorMessage = error.localizedMessage ?: "Job search failed. Please try again."
                        )
                    }
                }
            )
        }
    }

    fun editStepFromConfirmation(step: RegistrationStep) {
        val state = _uiState.value
        val copy = VoiceWorkStrings.forLanguage(state.detectedLanguage)
        val question = copy.stepQuestion(step, state.selectedRole)
        _uiState.update {
            it.copy(
                currentScreen = VoiceWorkScreen.REGISTRATION,
                currentStep = step,
                currentStepInputText = state.draftProfile.valueFor(step),
                stepSuccessMessage = null,
                editingSingleStepFromConfirm = true,
                assistantMessage = question,
                lastSpokenTranscript = "",
                errorMessage = null
            )
        }
        _spokenCues.tryEmit(SpokenCue(question, state.detectedLanguage))
    }

    fun speakDraftSummary() {
        val state = _uiState.value
        val d = state.draftProfile
        val lang = state.detectedLanguage
        val summary = buildSpokenSummary(
            language = lang,
            role = d.role,
            name = d.fullName,
            village = d.village,
            phone = d.phoneNumber,
            skills = d.skills,
            availability = d.availability
        )
        _spokenCues.tryEmit(SpokenCue(summary, lang))
    }

    fun speakSavedProfile(profile: VoiceProfile) {
        val lang = AppLanguage.fromCode(profile.languageCode)
        val summary = buildSpokenSummary(
            language = lang,
            role = profile.resolvedRole(),
            name = profile.fullName,
            village = profile.village,
            phone = profile.phoneNumber,
            skills = profile.skills,
            availability = profile.availability
        )
        _spokenCues.tryEmit(SpokenCue(summary, lang))
    }

    fun confirmAndSaveProfile() {
        val state = _uiState.value
        if (state.isSavingProfile) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true, errorMessage = null) }
            val draft = state.draftProfile
            val lang = state.detectedLanguage

            val session = DemoSession(
                fullName = draft.fullName,
                phoneNumber = draft.phoneNumber,
                village = draft.village,
                role = draft.role
            )
            localStore.saveSession(session)

            val uid = _cloudUserId.value
            val synced = if (!uid.isNullOrBlank()) {
                val res = repository.saveProfile(uid, draft, lang.code)
                if (res.isFailure) {
                    Log.w(TAG, "Cloud save failed, keeping locally until synced", res.exceptionOrNull())
                }
                res.isSuccess
            } else {
                false
            }
            localStore.addLocalProfile(draft, lang.code, syncedToCloud = synced)
            _localProfiles.value = localStore.loadLocalProfiles()

            val copy = VoiceWorkStrings.forLanguage(lang)
            _uiState.update {
                it.copy(
                    isSavingProfile = false,
                    activeSession = session,
                    currentScreen = VoiceWorkScreen.SAVED_PROFILES,
                    savedSuccessBanner = true,
                    errorMessage = null
                )
            }
            _spokenCues.tryEmit(SpokenCue(copy.profileSavedBanner, lang))
        }
    }

    fun deleteSavedProfile(profileId: String) {
        viewModelScope.launch {
            if (profileId.startsWith("local_")) {
                localStore.deleteLocalProfile(profileId)
                _localProfiles.value = localStore.loadLocalProfiles()
                return@launch
            }
            val uid = _cloudUserId.value ?: return@launch
            val result = repository.deleteProfile(uid, profileId)
            result.onFailure { error ->
                _uiState.update {
                    it.copy(errorMessage = error.localizedMessage ?: "Failed to delete profile.")
                }
            }
        }
    }

    private fun buildSpokenSummary(
        language: AppLanguage,
        role: UserRole,
        name: String,
        village: String,
        phone: String,
        skills: String,
        availability: String
    ): String {
        val copy = VoiceWorkStrings.forLanguage(language)
        return when (language) {
            AppLanguage.BHOJPURI ->
                "प्रोफ़ाइल जानकारी: ${copy.roleDisplay(role)}। नाम $name। गाँव $village। मोबाइल नंबर $phone। काम के हुनर $skills। उपलब्धता $availability।"
            AppLanguage.HINDI ->
                "प्रोफ़ाइल विवरण: ${copy.roleDisplay(role)}। नाम $name। गाँव या शहर $village। फ़ोन नंबर $phone। काम का हुनर $skills। उपलब्धता $availability।"
            AppLanguage.ENGLISH ->
                "Profile details: ${copy.roleDisplay(role)}. Name: $name. Village: $village. Phone number: $phone. Skills: $skills. Availability: $availability."
        }
    }
}
