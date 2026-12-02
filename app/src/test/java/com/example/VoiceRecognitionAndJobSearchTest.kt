package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiJobSuggestion
import com.example.ai.GeminiVoiceProcessor
import com.example.ai.VoiceAiProcessor
import com.example.ai.VoiceExtractionResult
import com.example.ai.VoiceJobPostingExtraction
import com.example.ai.VoiceJobSearchResult
import com.example.ai.VoiceTranscriptionResult
import com.example.ai.WelcomeIntentResult
import com.example.data.CloudProfileRepository
import com.example.data.DraftVoiceProfile
import com.example.data.JobListing
import com.example.data.LocalDemoStore
import com.example.data.RegistrationStep
import com.example.data.UserRole
import com.example.data.VoiceProfile
import com.example.localization.AppLanguage
import com.example.localization.VoiceWorkStrings
import com.example.ui.screens.VoiceJobSearchScreen
import com.example.ui.screens.VoiceRegistrationScreen
import com.example.ui.theme.VoiceWorkTheme
import com.example.viewmodel.VoiceWorkScreen
import com.example.viewmodel.VoiceWorkViewModel
import com.example.voice.AudioCaptureStats
import com.example.voice.VoiceEngine
import com.example.voice.VoiceRecognitionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

private class FakeCloudRepository : CloudProfileRepository {
    override fun observeProfiles(userId: String): Flow<List<VoiceProfile>> = flowOf(emptyList())
    override suspend fun saveProfile(userId: String, draft: DraftVoiceProfile, languageCode: String): Result<String> =
        Result.success("cloud_profile_1")
    override suspend fun deleteProfile(userId: String, profileId: String): Result<Unit> = Result.success(Unit)
    override fun observeJobs(userId: String): Flow<List<JobListing>> = flowOf(emptyList())
    override suspend fun saveJob(
        userId: String,
        title: String,
        employerName: String,
        village: String,
        dailyWage: String,
        contactPhone: String,
        description: String,
        languageCode: String
    ): Result<String> = Result.success("cloud_job_1")
    override suspend fun deleteJob(userId: String, jobId: String): Result<Unit> = Result.success(Unit)
}

private class FakeVoiceAiProcessor : VoiceAiProcessor {
    var nextTranscription: VoiceTranscriptionResult = VoiceTranscriptionResult(
        transcript = "मुझे पटना में मजदूरी का काम चाहिए।",
        detectedLanguage = AppLanguage.HINDI
    )
    var lastTranscriptionContextHint: String = ""

    override suspend fun processRegistrationUtterance(
        spokenText: String,
        step: RegistrationStep,
        role: UserRole,
        currentLanguage: AppLanguage
    ): Result<VoiceExtractionResult> {
        val detected = when {
            spokenText.contains("हमरा") || spokenText.contains("चाहीं") -> AppLanguage.BHOJPURI
            spokenText.any { it in '\u0900'..'\u097F' } -> AppLanguage.HINDI
            step == RegistrationStep.NAME &&
                currentLanguage != AppLanguage.ENGLISH &&
                !spokenText.contains("my name is", ignoreCase = true) -> currentLanguage
            else -> AppLanguage.ENGLISH
        }
        val extracted = when (step) {
            RegistrationStep.NAME -> spokenText
                .replace("मेरा नाम", "")
                .replace("Mera naam", "", ignoreCase = true)
                .replace("My name is", "", ignoreCase = true)
                .replace("है।", "")
                .replace("है", "")
                .replace("hai", "", ignoreCase = true)
                .trim()
            RegistrationStep.VILLAGE -> when {
                spokenText.contains("पटना") -> "पटना"
                else -> spokenText.trim()
            }
            RegistrationStep.PHONE -> spokenText.filter { it.isDigit() }
            RegistrationStep.SKILLS -> when {
                spokenText.contains("राजमिस्त्री") -> "राजमिस्त्री"
                spokenText.contains("मजदूरी") -> "मजदूरी"
                else -> spokenText.trim()
            }
            RegistrationStep.AVAILABILITY -> when {
                spokenText.contains("कल से") -> "कल से उपलब्ध"
                else -> spokenText.trim()
            }
        }
        return Result.success(
            VoiceExtractionResult(
                detectedLanguage = detected,
                extractedValue = extracted,
                answerValid = extracted.isNotBlank(),
                languageSwitchOnly = false,
                spokenReply = "ठीक है, $extracted दर्ज हो गया।"
            )
        )
    }

    override suspend fun detectWelcomeUtterance(
        spokenText: String,
        currentLanguage: AppLanguage
    ): Result<WelcomeIntentResult> {
        val wantsSearch = spokenText.contains("काम चाहिए") || spokenText.contains("work", ignoreCase = true)
        val extractedName = if (spokenText.contains("मेरा नाम")) {
            spokenText.replace("मेरा नाम", "").replace("है।", "").replace("है", "").trim()
        } else {
            null
        }
        return Result.success(
            WelcomeIntentResult(
                detectedLanguage = AppLanguage.HINDI,
                detectedRole = UserRole.WORKER,
                wantsJobSearch = wantsSearch,
                extractedName = extractedName,
                spokenReply = "नमस्ते!"
            )
        )
    }

    override suspend fun searchJobsByVoice(
        spokenQuery: String,
        availableJobs: List<JobListing>,
        currentLanguage: AppLanguage
    ): Result<VoiceJobSearchResult> {
        val detected = when {
            spokenQuery.contains("हमरा") || spokenQuery.contains("चाहीं") -> AppLanguage.BHOJPURI
            spokenQuery.any { it in '\u0900'..'\u097F' } -> AppLanguage.HINDI
            else -> AppLanguage.ENGLISH
        }
        val queryLower = spokenQuery.lowercase()
        val matchedIds = availableJobs.filter { job ->
            val combined = "${job.title} ${job.village} ${job.description}".lowercase()
            (queryLower.contains("मजदूरी") && combined.contains("मजदूरी")) ||
                (queryLower.contains("पटना") && combined.contains("पटना")) ||
                (queryLower.contains("राजमिस्त्री") && combined.contains("राजमिस्त्री")) ||
                (queryLower.contains("electrician") && combined.contains("electrician"))
        }.map { it.id }

        return Result.success(
            VoiceJobSearchResult(
                detectedLanguage = detected,
                understoodSkill = if (spokenQuery.contains("मजदूरी")) "मजदूरी" else spokenQuery,
                understoodLocation = if (spokenQuery.contains("पटना")) "पटना" else "",
                spokenSummary = "पटना में ${matchedIds.size} काम मिले हैं।",
                matchedJobIds = matchedIds,
                aiSuggestions = listOf(
                    AiJobSuggestion(
                        title = "निर्माण मजदूरी",
                        estimatedWage = "₹600/दिन",
                        locationNote = "पटना",
                        guidance = "ठेकेदार से सीधे बात करें"
                    )
                )
            )
        )
    }

    override suspend fun parseJobPostingUtterance(
        spokenText: String,
        currentLanguage: AppLanguage
    ): Result<VoiceJobPostingExtraction> {
        return Result.success(
            VoiceJobPostingExtraction(
                detectedLanguage = AppLanguage.HINDI,
                title = if (spokenText.contains("राजमिस्त्री")) "राजमिस्त्री" else "मजदूरी",
                village = if (spokenText.contains("पटना")) "पटना" else "छपरा",
                dailyWage = "₹750/दिन",
                employerName = "",
                contactPhone = "9876543210",
                description = spokenText,
                spokenReply = "काम की जानकारी भर दी गई है।"
            )
        )
    }

    override suspend fun transcribeAudioWav(
        wavBytes: ByteArray,
        preferredLanguage: AppLanguage,
        contextHint: String
    ): Result<VoiceTranscriptionResult> {
        lastTranscriptionContextHint = contextHint
        return Result.success(nextTranscription)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceRecognitionAndJobSearchTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("voicework_local_demo_store", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `voiceEngine reports clear technical permission error without crashing when mic denied`() {
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
        val engine = VoiceEngine(app)
        var capturedMsg = ""
        var wasPermErr = false

        engine.startListening(
            preferredLanguage = AppLanguage.HINDI,
            onResult = {},
            onError = { message, isPermError, _ ->
                capturedMsg = message
                wasPermErr = isPermError
            }
        )

        assertTrue("Expected permission error flag", wasPermErr)
        assertTrue("Expected technical RECORD_AUDIO hint", capturedMsg.contains("RECORD_AUDIO"))
        assertFalse(engine.isListening.value)
        assertTrue(engine.voiceStatus.value is VoiceRecognitionStatus.Error)
        engine.release()
    }

    @Test
    fun `voiceEngine reports meaningful technical error when audio hardware and SpeechRecognizer are unavailable`() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val engine = VoiceEngine(app, preferDirectAudioRecording = true, enableDirectAudioCapture = false)
        var capturedMsg = ""

        engine.startListening(
            preferredLanguage = AppLanguage.HINDI,
            onResult = {},
            onError = { message, isPermError, _ ->
                capturedMsg = message
                assertFalse(isPermError)
            }
        )

        assertTrue("Expected technical error explaining hardware unavailability", capturedMsg.contains("AudioRecord"))
        assertFalse(engine.isListening.value)
        assertTrue((engine.voiceStatus.value as? VoiceRecognitionStatus.Error)?.isUnsupported == true)
        engine.release()
    }

    @Test
    fun `audio capture stats detect digital silence while quiet speech is preserved and normalized`() {
        val silentStats = AudioCaptureStats(
            sampleRateHz = 16_000,
            durationMs = 2500L,
            bytesCaptured = 80_000,
            peakAmplitude = 0,
            nonZeroSamples = 0
        )
        assertFalse("Digital silence (peak=0) must be flagged", silentStats.hasRealAudioSignal)

        val quietSpeechStats = AudioCaptureStats(
            sampleRateHz = 16_000,
            durationMs = 2500L,
            bytesCaptured = 80_000,
            peakAmplitude = 1500,
            nonZeroSamples = 12_000
        )
        assertTrue("Quiet valid human speech must NOT be rejected", quietSpeechStats.hasRealAudioSignal)

        // Build quiet PCM waveform (peak = 2000) and verify normalizeQuietPcm boosts it safely without clipping
        val pcmBuf = ByteBuffer.allocate(200).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until 100) {
            pcmBuf.putShort(if (i % 2 == 0) 2000 else -2000)
        }
        val boosted = VoiceEngine.normalizeQuietPcm(pcmBuf.array(), peakAmplitude = 2000)
        val boostedPeak = ByteBuffer.wrap(boosted).order(ByteOrder.LITTLE_ENDIAN).let { buf ->
            var maxVal = 0
            repeat(100) {
                val v = abs(buf.short.toInt())
                if (v > maxVal) maxVal = v
            }
            maxVal
        }
        assertTrue("Expected quiet audio to be gently boosted (> 8000), got $boostedPeak", boostedPeak > 8000)

        val wav = VoiceEngine.wrapPcmAsWav(boosted, sampleRate = 16_000, channels = 1, bitsPerSample = 16)
        assertEquals(44 + boosted.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
    }

    @Test
    fun `complete Hindi voice registration workflow handles all user test sentences end to end`() = runTest(testDispatcher) {
        val localStore = LocalDemoStore(app)
        val fakeAi = FakeVoiceAiProcessor()
        val vm = VoiceWorkViewModel(
            repository = FakeCloudRepository(),
            localStore = localStore,
            geminiProcessor = fakeAi
        )

        // Default language must be Hindi (hi-IN)
        assertEquals(AppLanguage.HINDI, vm.uiState.value.detectedLanguage)

        vm.startVoiceRegistration(UserRole.WORKER)
        assertEquals(RegistrationStep.NAME, vm.uiState.value.currentStep)

        // Test Sentence 1: Name
        vm.processSpokenUtterance("मेरा नाम राहुल कुमार है।")
        advanceUntilIdle()
        assertEquals("राहुल कुमार", vm.uiState.value.draftProfile.fullName)
        assertEquals(RegistrationStep.VILLAGE, vm.uiState.value.currentStep)

        // Location: Patna
        vm.processSpokenUtterance("पटना")
        advanceUntilIdle()
        assertEquals("पटना", vm.uiState.value.draftProfile.village)
        assertEquals(RegistrationStep.PHONE, vm.uiState.value.currentStep)

        // Mobile number
        vm.processSpokenUtterance("9876543210")
        advanceUntilIdle()
        assertEquals("9876543210", vm.uiState.value.draftProfile.phoneNumber)
        assertEquals(RegistrationStep.SKILLS, vm.uiState.value.currentStep)

        // Test Sentence 3: Skills / Job category
        vm.processSpokenUtterance("मैं राजमिस्त्री का काम जानता हूं।")
        advanceUntilIdle()
        assertEquals("राजमिस्त्री", vm.uiState.value.draftProfile.skills)
        assertEquals(RegistrationStep.AVAILABILITY, vm.uiState.value.currentStep)

        // Test Sentence 4: Availability / Experience
        vm.processSpokenUtterance("मुझे कल से काम चाहिए।")
        advanceUntilIdle()
        assertEquals("कल से उपलब्ध", vm.uiState.value.draftProfile.availability)
        assertEquals(VoiceWorkScreen.CONFIRMATION, vm.uiState.value.currentScreen)
        assertTrue(vm.uiState.value.draftProfile.isComplete())
    }

    @Test
    fun `audio WAV transcription and Hindi job search sentence plus employer voice posting work end to end`() = runTest(testDispatcher) {
        val localStore = LocalDemoStore(app)
        val fakeAi = FakeVoiceAiProcessor()
        val vm = VoiceWorkViewModel(
            repository = FakeCloudRepository(),
            localStore = localStore,
            geminiProcessor = fakeAi
        )

        // 1. Employer voice dictation on PostJobScreen
        vm.openPostJob()
        vm.processSpokenUtterance("पटना में मजदूरी और राजमिस्त्री का काम चाहिए, ₹750 प्रति दिन")
        advanceUntilIdle()
        val voiceDraft = vm.uiState.value.jobPostingVoiceDraft
        assertNotNull(voiceDraft)
        assertEquals("पटना", voiceDraft!!.village)

        // Save posted Patna labor job
        vm.submitEmployerJob(
            title = "मजदूरी काम (Patna Labor)",
            employerName = "बिहार ठेकेदार",
            village = "पटना",
            dailyWage = "₹650/दिन",
            contactPhone = "9876543210",
            description = "पटना में निर्माण मजदूरी का काम"
        )
        advanceUntilIdle()

        // 2. Worker records audio WAV -> Gemini transcribes Test Sentence 2 -> searches Patna jobs automatically
        vm.openVoiceJobSearch()
        val fakeWav = VoiceEngine.wrapPcmAsWav(ByteArray(3200) { 12 }, 16_000, 1, 16)
        vm.transcribeAndProcessAudio(fakeWav)
        advanceUntilIdle()

        assertEquals("मुझे पटना में मजदूरी का काम चाहिए।", vm.uiState.value.recognizedSpeechText)
        assertEquals("मुझे पटना में मजदूरी का काम चाहिए।", vm.uiState.value.lastJobSearchQuery)
        assertEquals(AppLanguage.HINDI, vm.uiState.value.detectedLanguage)
        assertNotNull(vm.uiState.value.jobSearchResult)
        assertEquals(1, vm.uiState.value.jobSearchResult!!.matchedJobIds.size)
    }

    @Test
    fun `job search UI renders Start Stop Retry controls, live audio metrics, inline manual input, and matches jobs`() {
        var isListening by mutableStateOf(false)
        var recognizedSpeech by mutableStateOf("")
        var triggeredSearchQuery by mutableStateOf("")
        var startClicks = 0
        var stopClicks = 0
        var retryClicks = 0

        val sampleJob = JobListing(
            id = "job_patna_1",
            title = "मजदूरी काम",
            employerName = "पटना बिल्डर्स",
            village = "पटना",
            dailyWage = "₹650/दिन",
            contactPhone = "9876543210",
            description = "पटना में निर्माण मजदूरी"
        )
        val fakeResult = VoiceJobSearchResult(
            detectedLanguage = AppLanguage.HINDI,
            understoodSkill = "मजदूरी",
            understoodLocation = "पटना",
            spokenSummary = "पटना में 1 मजदूरी का काम मिला है।",
            matchedJobIds = listOf("job_patna_1"),
            aiSuggestions = emptyList()
        )

        composeTestRule.setContent {
            VoiceWorkTheme {
                VoiceJobSearchScreen(
                    copy = VoiceWorkStrings.forLanguage(AppLanguage.HINDI),
                    language = AppLanguage.HINDI,
                    allPostedJobs = listOf(sampleJob),
                    searchResult = if (triggeredSearchQuery.isNotBlank()) fakeResult else null,
                    lastQuery = triggeredSearchQuery,
                    recognizedSpeechText = recognizedSpeech,
                    isListening = isListening,
                    isInitializingMic = false,
                    isProcessingAi = false,
                    isTranscribingAudio = false,
                    isSpeaking = false,
                    soundLevel = if (isListening) 0.45f else 0f,
                    recordingDurationMs = if (isListening) 2300L else 0L,
                    bytesCaptured = if (isListening) 73_728 else 0,
                    partialTranscript = "",
                    errorMessage = null,
                    isPermissionError = false,
                    onSelectLanguage = {},
                    onBackClick = {},
                    onQuickSampleSearch = { triggeredSearchQuery = it },
                    onSpeakText = {},
                    onStartListening = {
                        startClicks++
                        isListening = true
                    },
                    onStopListening = {
                        stopClicks++
                        isListening = false
                        recognizedSpeech = "मुझे पटना में मजदूरी का काम चाहिए।"
                    },
                    onRetryListening = {
                        retryClicks++
                        recognizedSpeech = ""
                        isListening = true
                    },
                    onOpenMicSettings = {},
                    onFallbackClick = {}
                )
            }
        }

        // Start Listening -> shows real live REC telemetry + Stop + Retry buttons
        composeTestRule.onNodeWithTag("start_listening_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, startClicks)
        composeTestRule.onNodeWithTag("live_audio_metrics_text")
            .assertIsDisplayed()
            .assertTextContains("REC 2.3s", substring = true)

        // Retry button works cleanly
        composeTestRule.onNodeWithTag("retry_listening_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, retryClicks)

        // Stop Listening -> shows recognized Hindi text prominently
        composeTestRule.onNodeWithTag("stop_listening_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, stopClicks)

        composeTestRule.onNodeWithTag("recognized_speech_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("मुझे पटना में मजदूरी का काम चाहिए।")

        // Inline manual text input fallback works too
        composeTestRule.onNodeWithTag("inline_manual_text_field")
            .performScrollTo()
            .performTextInput("मुझे पटना में मजदूरी का काम चाहिए।")
        composeTestRule.onNodeWithTag("inline_manual_send_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("मुझे पटना में मजदूरी का काम चाहिए।", triggeredSearchQuery)
        composeTestRule.onNodeWithTag("employer_job_card_job_patna_1")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `audio trimming and 8kHz downsampling shrink large WAV payloads while preserving speech`() {
        val sampleRate16k = 16_000
        // 3 seconds total: 1s leading silence + 1s voice + 1s trailing silence
        val totalSamples = sampleRate16k * 3
        val buf = ByteBuffer.allocate(totalSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            val sample: Short = if (i in sampleRate16k until (sampleRate16k * 2)) {
                if (i % 4 < 2) 5000 else -5000
            } else {
                0
            }
            buf.putShort(sample)
        }
        val rawPcm = buf.array()
        val trimmed = VoiceEngine.trimSilencePcm(rawPcm, sampleRate16k, peakAmplitude = 5000)
        assertTrue(
            "Expected leading/trailing silence to be trimmed (${trimmed.size} < ${rawPcm.size})",
            trimmed.size < rawPcm.size * 2 / 3
        )

        val (downsampled16k, rateAfter16k) = VoiceEngine.downsamplePcmToTarget(trimmed, sampleRate16k, 8_000)
        assertEquals(8_000, rateAfter16k)
        assertEquals(trimmed.size / 2, downsampled16k.size)

        // Verify 44.1kHz -> 8kHz achieves >5x payload reduction
        val pcm44k = ByteArray(44_100 * 2 * 2) { 20 } // 2 seconds at 44.1kHz (~176 KB)
        val (downsampled44k, rateAfter44k) = VoiceEngine.downsamplePcmToTarget(pcm44k, 44_100, 8_000)
        assertEquals(8_000, rateAfter44k)
        assertTrue(
            "Expected 44.1kHz -> 8kHz to shrink payload by >5x (got ${downsampled44k.size} vs ${pcm44k.size})",
            downsampled44k.size < pcm44k.size / 5
        )
    }

    @Test
    fun `gemini transcript cleanup and local language detection classify Hindi Bhojpuri English accurately`() {
        assertEquals("", GeminiVoiceProcessor.cleanTranscriptOutput("NO_SPEECH"))
        assertEquals("", GeminiVoiceProcessor.cleanTranscriptOutput("  EMPTY "))
        assertEquals("मेरा नाम राहुल कुमार है।", GeminiVoiceProcessor.cleanTranscriptOutput("\"मेरा नाम राहुल कुमार है।\""))

        assertEquals(
            AppLanguage.HINDI,
            GeminiVoiceProcessor.detectLanguageFromTranscript("मेरा नाम राहुल कुमार है।", AppLanguage.ENGLISH)
        )
        assertEquals(
            AppLanguage.BHOJPURI,
            GeminiVoiceProcessor.detectLanguageFromTranscript("हमरा छपरा में काम चाहीं", AppLanguage.HINDI)
        )
        assertEquals(
            AppLanguage.ENGLISH,
            GeminiVoiceProcessor.detectLanguageFromTranscript("Need electrician in Patna", AppLanguage.HINDI)
        )
        assertEquals(
            AppLanguage.HINDI,
            GeminiVoiceProcessor.detectLanguageFromTranscript("9876543210", AppLanguage.HINDI)
        )
    }

    @Test
    fun `end of speech detector auto-stops cleanly after spoken name followed by natural pause`() {
        val detector = VoiceEngine.EndOfSpeechDetector(
            autoStopSilenceMs = 1_800L,
            minSpeechDurationMs = 350L
        )
        // 300ms ambient noise calibration (quiet room)
        repeat(3) {
            assertFalse(detector.onChunk(chunkRms = 120.0, chunkPeak = 300, chunkDurationMs = 100L))
        }
        assertFalse(detector.hasDetectedSpeech)

        // 700ms spoken name ("राहुल कुमार" / "Rahul Kumar")
        repeat(7) {
            assertFalse(detector.onChunk(chunkRms = 2400.0, chunkPeak = 6500, chunkDurationMs = 100L))
        }
        assertTrue(detector.hasDetectedSpeech)

        // Brief 500ms mid-name pause should NOT auto-stop yet
        repeat(5) {
            assertFalse(detector.onChunk(chunkRms = 100.0, chunkPeak = 250, chunkDurationMs = 100L))
        }

        // Speaker says last name (300ms) -> resets silence timer
        repeat(3) {
            assertFalse(detector.onChunk(chunkRms = 2100.0, chunkPeak = 5400, chunkDurationMs = 100L))
        }

        // 1.7s post-speech silence -> still waiting
        repeat(17) {
            assertFalse(detector.onChunk(chunkRms = 95.0, chunkPeak = 220, chunkDurationMs = 100L))
        }
        // Reaching 1.8s silence -> auto-stops cleanly!
        assertTrue(detector.onChunk(chunkRms = 95.0, chunkPeak = 220, chunkDurationMs = 100L))
    }

    @Test
    fun `name voice input flow captures WAV audio, passes hi-IN name context, handles Hindi and English names, updates field, and carries name to next question`() = runTest(testDispatcher) {
        val localStore = LocalDemoStore(app)
        val fakeAi = FakeVoiceAiProcessor()
        val vm = VoiceWorkViewModel(
            repository = FakeCloudRepository(),
            localStore = localStore,
            geminiProcessor = fakeAi
        )

        // Step 1: Enter registration -> AI asks "नमस्ते! आपका पूरा नाम क्या है?" in hi-IN
        vm.startVoiceRegistration(UserRole.WORKER)
        assertEquals(VoiceWorkScreen.REGISTRATION, vm.uiState.value.currentScreen)
        assertEquals(RegistrationStep.NAME, vm.uiState.value.currentStep)
        assertEquals(AppLanguage.HINDI, vm.uiState.value.detectedLanguage)
        assertEquals("hi-IN", vm.uiState.value.detectedLanguage.bcp47)

        // Simulate real captured WAV audio for an English/Hinglish name spoken while UI is in Hindi
        fakeAi.nextTranscription = VoiceTranscriptionResult(
            transcript = "Mera naam Rahul Kumar hai",
            detectedLanguage = AppLanguage.ENGLISH
        )
        val nameWav = VoiceEngine.wrapPcmAsWav(ByteArray(16_000) { 25 }, 8_000, 1, 16)
        var transcribedCallback = ""
        vm.transcribeAndProcessAudio(
            wavBytes = nameWav,
            onTranscribed = { transcribedCallback = it }
        )
        advanceUntilIdle()

        // Verify audio transcription received Name question context hint
        assertTrue(
            "Expected Full Name context hint, got: ${fakeAi.lastTranscriptionContextHint}",
            fakeAi.lastTranscriptionContextHint.contains("Full Name")
        )
        assertEquals("Mera naam Rahul Kumar hai", transcribedCallback)
        // Verify Hindi language preserved when speaking Hinglish/English name
        assertEquals(AppLanguage.HINDI, vm.uiState.value.detectedLanguage)
        // Verify extracted name saved into profile and success state populated
        assertEquals("Rahul Kumar", vm.uiState.value.draftProfile.fullName)
        assertTrue(
            "Expected success banner with recognized name",
            vm.uiState.value.stepSuccessMessage?.contains("Rahul Kumar") == true
        )
        // Verify AI advanced to VILLAGE step and carried recognized name into next AI question
        assertEquals(RegistrationStep.VILLAGE, vm.uiState.value.currentStep)
        assertTrue(
            "Expected next AI message to include recognized name, got: ${vm.uiState.value.assistantMessage}",
            vm.uiState.value.assistantMessage.contains("Rahul Kumar")
        )
    }

    @Test
    fun `voice registration screen displays listening, loading, success, error states and updates Name input field`() {
        var isListening by mutableStateOf(false)
        var isTranscribing by mutableStateOf(false)
        var partial by mutableStateOf("")
        var stepInput by mutableStateOf("")
        var successMsg by mutableStateOf<String?>(null)
        var errorMsg by mutableStateOf<String?>(null)
        var draft by mutableStateOf(DraftVoiceProfile(role = UserRole.WORKER))
        var step by mutableStateOf(RegistrationStep.NAME)

        composeTestRule.setContent {
            VoiceWorkTheme {
                VoiceRegistrationScreen(
                    copy = VoiceWorkStrings.forLanguage(AppLanguage.HINDI),
                    language = AppLanguage.HINDI,
                    role = UserRole.WORKER,
                    currentStep = step,
                    draftProfile = draft,
                    isListening = isListening,
                    isInitializingMic = false,
                    isProcessingAi = false,
                    isTranscribingAudio = isTranscribing,
                    isSpeaking = false,
                    soundLevel = if (isListening) 0.5f else 0f,
                    recordingDurationMs = if (isListening) 1400L else 0L,
                    bytesCaptured = if (isListening) 22_400 else 0,
                    partialTranscript = partial,
                    lastSpokenTranscript = stepInput,
                    currentStepInputText = stepInput,
                    stepSuccessMessage = successMsg,
                    assistantMessage = if (step == RegistrationStep.VILLAGE) "राहुल कुमार जी, आप किस गाँव या शहर से हैं?" else "",
                    errorMessage = errorMsg,
                    isPermissionError = false,
                    onBackClick = {},
                    onReplayQuestion = {},
                    onStartListening = {
                        isListening = true
                        partial = "राहुल कुमार"
                    },
                    onStopListening = {
                        isListening = false
                        isTranscribing = true
                    },
                    onRetryListening = {},
                    onStepInputChanged = { stepInput = it },
                    onManualSubmit = {
                        isTranscribing = false
                        draft = draft.copy(fullName = it)
                        successMsg = "✓ पूरा नाम: $it"
                        step = RegistrationStep.VILLAGE
                        stepInput = ""
                    },
                    onOpenMicSettings = {},
                    onFallbackClick = {}
                )
            }
        }

        // 1. Listening state updates Name field live
        composeTestRule.onNodeWithTag("start_listening_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("live_audio_metrics_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("registration_step_input_field")
            .performScrollTo()
            .assertTextContains("राहुल कुमार", substring = true)

        // 2. Loading / Transcribing state displays explicit loading banner
        composeTestRule.onNodeWithTag("stop_listening_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("registration_loading_banner")
            .performScrollTo()
            .assertIsDisplayed()

        // 3. Success state displays captured name & advances to next question with name
        isTranscribing = false
        stepInput = "राहुल कुमार"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("registration_step_submit_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("registration_success_banner")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("registration_step_input_row")
            .performScrollTo()
        composeTestRule.onNodeWithTag("captured_chip_name")
            .assertIsDisplayed()

        // 4. Error state displays VoiceErrorBanner clearly
        errorMsg = "Speech recognition unavailable on this device."
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("voice_error_banner")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
