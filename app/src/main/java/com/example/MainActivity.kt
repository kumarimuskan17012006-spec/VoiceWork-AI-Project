package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiVoiceProcessor
import com.example.data.LocalDemoStore
import com.example.data.UserRole
import com.example.data.VoiceProfileRepository
import com.example.firebase.configureAppCheck
import com.example.localization.VoiceWorkStrings
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutFromApp
import com.example.ui.components.VoiceFallbackInputSheet
import com.example.ui.screens.MobileLoginScreen
import com.example.ui.screens.PostJobScreen
import com.example.ui.screens.ProfileConfirmationScreen
import com.example.ui.screens.SavedProfilesScreen
import com.example.ui.screens.VoiceJobSearchScreen
import com.example.ui.screens.VoiceRegistrationScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.VoiceWorkTheme
import com.example.voice.VoiceEngine
import com.example.voice.VoiceRecognitionStatus
import com.example.viewmodel.ProfilesUiState
import com.example.viewmodel.VoiceWorkScreen
import com.example.viewmodel.VoiceWorkViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            VoiceWorkTheme {
                VoiceWorkAppHost()
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun VoiceWorkAppHost(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Observe optional Google Cloud Sync auth state — NEVER blocks workers from entering the app
    val currentCloudUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val viewModel: VoiceWorkViewModel = viewModel(
        key = "voicework_main_vm",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                VoiceWorkViewModel(
                    repository = VoiceProfileRepository(db),
                    localStore = LocalDemoStore(app),
                    geminiProcessor = GeminiVoiceProcessor()
                )
            }
        }
    )

    // Silently restore previously authorized cloud session if one exists, without blocking workers
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    LaunchedEffect(currentCloudUser?.uid) {
        viewModel.onCloudUserChanged(currentCloudUser?.uid)
    }

    val voiceEngine = remember(context) { VoiceEngine(context) }
    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.release() }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val profilesState by viewModel.savedProfilesState.collectAsStateWithLifecycle()
    val allJobs by viewModel.allJobs.collectAsStateWithLifecycle()
    val isListening by voiceEngine.isListening.collectAsStateWithLifecycle()
    val isSpeaking by voiceEngine.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by voiceEngine.partialTranscript.collectAsStateWithLifecycle()
    val engineRecognizedText by voiceEngine.recognizedText.collectAsStateWithLifecycle()
    val soundLevel by voiceEngine.soundLevel.collectAsStateWithLifecycle()
    val recordingDurationMs by voiceEngine.recordingDurationMs.collectAsStateWithLifecycle()
    val captureStats by voiceEngine.captureStats.collectAsStateWithLifecycle()
    val voiceStatus by voiceEngine.voiceStatus.collectAsStateWithLifecycle()
    val isInitializingMic = voiceStatus is VoiceRecognitionStatus.Initializing

    LaunchedEffect(viewModel, voiceEngine) {
        viewModel.spokenCues.collect { cue ->
            voiceEngine.speak(cue.text, cue.language)
        }
    }

    val triggerOptionalCloudSync: () -> Unit = {
        if (currentCloudUser != null) {
            // Already connected — allow signing out of cloud sync cleanly if desired
            signOutFromApp(credentialManager, scope)
        } else {
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    viewModel.clearError()
                },
                onAuthError = { msg ->
                    viewModel.onVoiceError(msg, offerFallback = false)
                },
                scope = scope,
                onAuthCancelled = {}
            )
        }
    }

    val openAppMicSettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    val beginListeningAfterPermission: () -> Unit = {
        viewModel.clearError()
        voiceEngine.startListening(
            preferredLanguage = uiState.detectedLanguage,
            onResult = { transcript ->
                viewModel.processSpokenUtterance(transcript)
            },
            onAudioCaptured = { wavBytes, _ ->
                viewModel.transcribeAndProcessAudio(
                    wavBytes = wavBytes,
                    onTranscribed = { transcript ->
                        voiceEngine.markTranscriptionComplete(transcript)
                    },
                    onTranscriptionError = { msg ->
                        voiceEngine.markTranscriptionError(msg)
                    }
                )
            },
            onError = { message, isPermissionError, offerFallback ->
                viewModel.onVoiceError(
                    message = message,
                    offerFallback = offerFallback,
                    isPermissionError = isPermissionError
                )
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginListeningAfterPermission()
        } else {
            val permissionMsg = VoiceEngine.localizedPermissionError(uiState.detectedLanguage)
            viewModel.onVoiceError(
                message = permissionMsg,
                offerFallback = false,
                isPermissionError = true
            )
        }
    }

    val startListeningAction: () -> Unit = {
        val hasMicPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasMicPermission) {
            beginListeningAfterPermission()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val stopListeningAction: () -> Unit = {
        voiceEngine.stopListening()
    }

    val retryListeningAction: () -> Unit = {
        voiceEngine.cancelListening()
        voiceEngine.clearRecognizedText()
        viewModel.clearRecognizedSpeech()
        startListeningAction()
    }

    val copy = VoiceWorkStrings.forLanguage(uiState.detectedLanguage)
    val savedCount = (profilesState as? ProfilesUiState.Success)?.profiles?.size ?: 0
    val isCloudConnected = currentCloudUser != null
    val combinedRecognizedText = uiState.recognizedSpeechText.ifBlank { engineRecognizedText }

    when (uiState.currentScreen) {
        VoiceWorkScreen.WELCOME -> {
            WelcomeScreen(
                copy = copy,
                activeLanguage = uiState.detectedLanguage,
                activeSession = uiState.activeSession,
                savedProfileCount = savedCount,
                isCloudConnected = isCloudConnected,
                isListening = isListening,
                isInitializingMic = isInitializingMic,
                isProcessingAi = uiState.isProcessingAi,
                isTranscribingAudio = uiState.isTranscribingAudio,
                isSpeaking = isSpeaking,
                soundLevel = soundLevel,
                recordingDurationMs = recordingDurationMs,
                bytesCaptured = captureStats.bytesCaptured,
                partialTranscript = partialTranscript,
                recognizedSpeechText = combinedRecognizedText,
                errorMessage = uiState.errorMessage,
                isPermissionError = uiState.isPermissionError,
                onSelectLanguage = { viewModel.selectLanguage(it) },
                onSpeakWelcome = { viewModel.speakWelcomeGreeting() },
                onWorkerLoginClick = {
                    voiceEngine.cancelListening()
                    viewModel.openMobileLogin(UserRole.WORKER)
                },
                onEmployerLoginClick = {
                    voiceEngine.cancelListening()
                    viewModel.openMobileLogin(UserRole.EMPLOYER)
                },
                onVoiceJobSearchClick = {
                    voiceEngine.cancelListening()
                    viewModel.openVoiceJobSearch()
                },
                onPostJobClick = {
                    voiceEngine.cancelListening()
                    viewModel.openPostJob()
                },
                onOpenSavedProfiles = {
                    voiceEngine.cancelListening()
                    viewModel.openSavedProfiles()
                },
                onCloudSyncClick = triggerOptionalCloudSync,
                onStartListening = startListeningAction,
                onStopListening = stopListeningAction,
                onRetryListening = retryListeningAction,
                onOpenMicSettings = openAppMicSettings,
                onFallbackClick = {
                    voiceEngine.cancelListening()
                    viewModel.toggleFallbackInput(true)
                }
            )
        }

        VoiceWorkScreen.MOBILE_LOGIN -> {
            MobileLoginScreen(
                copy = copy,
                initialRole = uiState.selectedRole,
                initialName = uiState.activeSession?.fullName.orEmpty(),
                initialPhone = uiState.activeSession?.phoneNumber.orEmpty(),
                initialVillage = uiState.activeSession?.village.orEmpty(),
                isCloudConnected = isCloudConnected,
                isSaving = uiState.isSavingProfile,
                errorMessage = uiState.errorMessage,
                onBackClick = { viewModel.navigateBack() },
                onRoleChanged = { viewModel.updateSelectedRole(it) },
                onSubmitDemoRegistration = { role, name, phone, village, skills ->
                    viewModel.submitMobileDemoRegistration(role, name, phone, village, skills)
                },
                onSwitchToVoiceRegistration = { role ->
                    viewModel.startVoiceRegistration(role)
                },
                onConnectGoogleCloud = triggerOptionalCloudSync
            )
        }

        VoiceWorkScreen.REGISTRATION -> {
            VoiceRegistrationScreen(
                copy = copy,
                language = uiState.detectedLanguage,
                role = uiState.selectedRole,
                currentStep = uiState.currentStep,
                draftProfile = uiState.draftProfile,
                isListening = isListening,
                isInitializingMic = isInitializingMic,
                isProcessingAi = uiState.isProcessingAi,
                isTranscribingAudio = uiState.isTranscribingAudio,
                isSpeaking = isSpeaking,
                soundLevel = soundLevel,
                recordingDurationMs = recordingDurationMs,
                bytesCaptured = captureStats.bytesCaptured,
                partialTranscript = partialTranscript,
                lastSpokenTranscript = uiState.lastSpokenTranscript,
                currentStepInputText = uiState.currentStepInputText,
                stepSuccessMessage = uiState.stepSuccessMessage,
                assistantMessage = uiState.assistantMessage,
                errorMessage = uiState.errorMessage,
                isPermissionError = uiState.isPermissionError,
                onBackClick = {
                    voiceEngine.cancelListening()
                    voiceEngine.stopSpeaking()
                    viewModel.navigateBack()
                },
                onReplayQuestion = { viewModel.replayCurrentQuestion() },
                onStartListening = startListeningAction,
                onStopListening = stopListeningAction,
                onRetryListening = retryListeningAction,
                onStepInputChanged = { viewModel.updateCurrentStepInputText(it) },
                onManualSubmit = { manual ->
                    voiceEngine.cancelListening()
                    viewModel.processSpokenUtterance(manual)
                },
                onOpenMicSettings = openAppMicSettings,
                onFallbackClick = {
                    voiceEngine.cancelListening()
                    viewModel.toggleFallbackInput(true)
                }
            )
        }

        VoiceWorkScreen.CONFIRMATION -> {
            ProfileConfirmationScreen(
                copy = copy,
                language = uiState.detectedLanguage,
                draftProfile = uiState.draftProfile,
                isSpeaking = isSpeaking,
                isSaving = uiState.isSavingProfile,
                errorMessage = uiState.errorMessage,
                onBackClick = {
                    voiceEngine.stopSpeaking()
                    viewModel.navigateBack()
                },
                onListenSummary = { viewModel.speakDraftSummary() },
                onEditStep = { step ->
                    voiceEngine.stopSpeaking()
                    viewModel.editStepFromConfirmation(step)
                },
                onConfirmAndSave = {
                    voiceEngine.stopSpeaking()
                    viewModel.confirmAndSaveProfile()
                }
            )
        }

        VoiceWorkScreen.SAVED_PROFILES -> {
            SavedProfilesScreen(
                copy = copy,
                profilesState = profilesState,
                showSavedBanner = uiState.savedSuccessBanner,
                isCloudConnected = isCloudConnected,
                isSyncingCloud = uiState.isSyncingCloud,
                onBackClick = {
                    voiceEngine.stopSpeaking()
                    viewModel.navigateBack()
                },
                onConnectCloudSync = triggerOptionalCloudSync,
                onSpeakProfile = { profile -> viewModel.speakSavedProfile(profile) },
                onDeleteProfile = { profileId -> viewModel.deleteSavedProfile(profileId) },
                onStartNewRegistration = {
                    voiceEngine.stopSpeaking()
                    viewModel.startVoiceRegistration(uiState.selectedRole)
                }
            )
        }

        VoiceWorkScreen.VOICE_JOB_SEARCH -> {
            VoiceJobSearchScreen(
                copy = copy,
                language = uiState.detectedLanguage,
                allPostedJobs = allJobs,
                searchResult = uiState.jobSearchResult,
                lastQuery = uiState.lastJobSearchQuery,
                recognizedSpeechText = combinedRecognizedText,
                isListening = isListening,
                isInitializingMic = isInitializingMic,
                isProcessingAi = uiState.isProcessingAi,
                isTranscribingAudio = uiState.isTranscribingAudio,
                isSpeaking = isSpeaking,
                soundLevel = soundLevel,
                recordingDurationMs = recordingDurationMs,
                bytesCaptured = captureStats.bytesCaptured,
                partialTranscript = partialTranscript,
                errorMessage = uiState.errorMessage,
                isPermissionError = uiState.isPermissionError,
                onSelectLanguage = { viewModel.selectLanguage(it) },
                onBackClick = {
                    voiceEngine.cancelListening()
                    voiceEngine.stopSpeaking()
                    viewModel.navigateBack()
                },
                onQuickSampleSearch = { sample ->
                    voiceEngine.cancelListening()
                    viewModel.handleJobSearchUtterance(sample)
                },
                onSpeakText = { text -> viewModel.speakText(text) },
                onStartListening = startListeningAction,
                onStopListening = stopListeningAction,
                onRetryListening = retryListeningAction,
                onOpenMicSettings = openAppMicSettings,
                onFallbackClick = {
                    voiceEngine.cancelListening()
                    viewModel.toggleFallbackInput(true)
                }
            )
        }

        VoiceWorkScreen.POST_JOB -> {
            PostJobScreen(
                copy = copy,
                defaultEmployerName = uiState.activeSession?.fullName.orEmpty(),
                defaultVillage = uiState.activeSession?.village.orEmpty(),
                defaultPhone = uiState.activeSession?.phoneNumber.orEmpty(),
                voiceDraft = uiState.jobPostingVoiceDraft,
                recognizedSpeechText = combinedRecognizedText,
                partialTranscript = partialTranscript,
                isListening = isListening,
                isInitializingMic = isInitializingMic,
                isProcessingAi = uiState.isProcessingAi,
                isTranscribingAudio = uiState.isTranscribingAudio,
                isSpeaking = isSpeaking,
                soundLevel = soundLevel,
                recordingDurationMs = recordingDurationMs,
                bytesCaptured = captureStats.bytesCaptured,
                isSaving = uiState.isSavingProfile,
                errorMessage = uiState.errorMessage,
                isPermissionError = uiState.isPermissionError,
                onBackClick = {
                    voiceEngine.cancelListening()
                    voiceEngine.stopSpeaking()
                    viewModel.navigateBack()
                },
                onStartListening = startListeningAction,
                onStopListening = stopListeningAction,
                onRetryListening = retryListeningAction,
                onOpenMicSettings = openAppMicSettings,
                onFallbackClick = {
                    voiceEngine.cancelListening()
                    viewModel.toggleFallbackInput(true)
                },
                onSubmitJob = { title, employerName, village, dailyWage, contactPhone, description ->
                    voiceEngine.cancelListening()
                    viewModel.submitEmployerJob(
                        title = title,
                        employerName = employerName,
                        village = village,
                        dailyWage = dailyWage,
                        contactPhone = contactPhone,
                        description = description
                    )
                }
            )
        }
    }

    if (uiState.showVoiceFallbackInput) {
        val phrases = when (uiState.currentScreen) {
            VoiceWorkScreen.WELCOME -> listOf(
                "मेरा नाम राहुल कुमार है।",
                "मुझे पटना में मजदूरी का काम चाहिए।",
                "हमार नाम राजू ह, काम चाहीं",
                "Hello, I am looking for work"
            )
            VoiceWorkScreen.VOICE_JOB_SEARCH -> listOf(
                "मुझे पटना में मजदूरी का काम चाहिए।",
                "हमरा छपरा में राजमिस्त्री के काम चाहीं",
                "मुझे कल से काम चाहिए।",
                "Need plumbing work near Patna"
            )
            VoiceWorkScreen.POST_JOB -> listOf(
                "पटना में राजमिस्त्री चाहिए, ₹750 प्रति दिन, कल से काम शुरू",
                "हमरा छपरा में मजदूरी खातिर 2 कामगार चाहीं, ₹600 रोज",
                "Need Electrician in Patna, ₹700/day, call 9876543210"
            )
            else -> copy.samplePhrases(uiState.currentStep)
        }
        VoiceFallbackInputSheet(
            copy = copy,
            samplePhrases = phrases,
            onDismiss = { viewModel.toggleFallbackInput(false) },
            onSubmitUtterance = { spoken ->
                viewModel.toggleFallbackInput(false)
                viewModel.processSpokenUtterance(spoken)
            }
        )
    }
}
