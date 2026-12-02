package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.localization.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

private const val TAG = "VoiceEngine"
private const val PREFERRED_SAMPLE_RATE_HZ = 16_000
private const val TARGET_TRANSCRIPTION_SAMPLE_RATE_HZ = 8_000
private const val MAX_RECORD_SECONDS = 15
private const val MIN_RECORD_DURATION_MS = 250L
private const val AUTO_STOP_SILENCE_MS = 1_800L
private const val MIN_SPEECH_BEFORE_AUTO_STOP_MS = 350L

enum class VoiceCaptureMode {
    DIRECT_AUDIO_GEMINI,
    ANDROID_SPEECH_RECOGNIZER
}

data class AudioCaptureStats(
    val sampleRateHz: Int = PREFERRED_SAMPLE_RATE_HZ,
    val durationMs: Long = 0L,
    val bytesCaptured: Int = 0,
    val peakAmplitude: Int = 0,
    val nonZeroSamples: Int = 0,
    val audioSourceUsed: String = "MIC"
) {
    val hasRealAudioSignal: Boolean
        get() = bytesCaptured > 0 && peakAmplitude > 0 && nonZeroSamples > 0
}

sealed interface VoiceRecognitionStatus {
    data object Idle : VoiceRecognitionStatus
    data object Initializing : VoiceRecognitionStatus
    data class Listening(
        val mode: VoiceCaptureMode = VoiceCaptureMode.DIRECT_AUDIO_GEMINI,
        val durationMs: Long = 0L,
        val bytesCaptured: Int = 0,
        val peakAmplitude: Int = 0
    ) : VoiceRecognitionStatus

    data class Transcribing(
        val durationMs: Long = 0L,
        val bytesCaptured: Int = 0
    ) : VoiceRecognitionStatus

    data class Recognized(val text: String) : VoiceRecognitionStatus

    data class Error(
        val message: String,
        val technicalDetail: String = "",
        val isPermissionError: Boolean = false,
        val isUnsupported: Boolean = false
    ) : VoiceRecognitionStatus
}

class VoiceEngine(
    private val context: Context,
    private val preferDirectAudioRecording: Boolean = true,
    private val enableDirectAudioCapture: Boolean = true
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingUtterance: Pair<String, AppLanguage>? = null

    private var audioRecord: AudioRecord? = null
    private val isRecordingAudio = AtomicBoolean(false)
    private val discardNextAudio = AtomicBoolean(false)
    private var captureThread: Thread? = null

    private var latestPartialForSession: String = ""
    private var lastPreferredLanguage: AppLanguage = AppLanguage.HINDI
    private var lastOnResult: ((String) -> Unit)? = null
    private var lastOnAudioCaptured: ((ByteArray, AudioCaptureStats) -> Unit)? = null
    private var lastOnError: ((String, Boolean, Boolean) -> Unit)? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _recognizedText = MutableStateFlow("")
    val recognizedText: StateFlow<String> = _recognizedText.asStateFlow()

    // Real-time RMS audio level derived strictly from actual PCM samples / SpeechRecognizer RMS (0f..1f)
    private val _soundLevel = MutableStateFlow(0f)
    val soundLevel: StateFlow<Float> = _soundLevel.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _captureStats = MutableStateFlow(AudioCaptureStats())
    val captureStats: StateFlow<AudioCaptureStats> = _captureStats.asStateFlow()

    private val _voiceStatus = MutableStateFlow<VoiceRecognitionStatus>(VoiceRecognitionStatus.Idle)
    val voiceStatus: StateFlow<VoiceRecognitionStatus> = _voiceStatus.asStateFlow()

    val isRecognitionAvailable: Boolean
        get() = try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (e: Exception) {
            Log.w(TAG, "Failed checking SpeechRecognizer availability", e)
            false
        }

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                        }
                    })
                    pendingUtterance?.let { (text, language) ->
                        pendingUtterance = null
                        speak(text, language)
                    }
                } else {
                    Log.w(TAG, "TextToSpeech initialization failed with status=$status")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "TextToSpeech unavailable in this environment", e)
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun speak(text: String, language: AppLanguage) {
        if (text.isBlank()) return
        if (!ttsReady) {
            pendingUtterance = text to language
            return
        }
        try {
            val engine = tts ?: return
            val locale = language.toLocale()
            val result = engine.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.w(TAG, "TTS locale ${language.bcp47} unavailable on device; falling back to default locale")
            }
            engine.setSpeechRate(0.95f)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak failed", e)
            _isSpeaking.value = false
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "TTS stop failed", e)
        }
        _isSpeaking.value = false
    }

    fun clearRecognizedText() {
        _partialTranscript.value = ""
        _recognizedText.value = ""
        _recordingDurationMs.value = 0L
        _captureStats.value = AudioCaptureStats()
        if (!_isListening.value) {
            _voiceStatus.value = VoiceRecognitionStatus.Idle
        }
    }

    fun markTranscriptionComplete(transcript: String) {
        _partialTranscript.value = transcript
        _recognizedText.value = transcript
        _voiceStatus.value = VoiceRecognitionStatus.Recognized(transcript)
    }

    fun markTranscriptionError(message: String, technicalDetail: String = "") {
        _voiceStatus.value = VoiceRecognitionStatus.Error(
            message = message,
            technicalDetail = technicalDetail
        )
    }

    /**
     * Explicit Start Listening function.
     * Primary path: Direct PCM AudioRecord capture -> WAV -> Gemini multimodal transcription
     * (handles normal speed, natural pauses, Hindi/Hinglish/Bhojpuri without SpeechRecognizer ERROR_NO_MATCH cutoffs).
     * Automatic fallback: Android SpeechRecognizer with extended pause tolerances when direct AudioRecord cannot open.
     */
    fun startListening(
        preferredLanguage: AppLanguage = AppLanguage.HINDI,
        onResult: (String) -> Unit,
        onAudioCaptured: (ByteArray, AudioCaptureStats) -> Unit = { _, _ -> },
        onError: (message: String, isPermissionError: Boolean, offerFallback: Boolean) -> Unit
    ) {
        // Release any lingering prior microphone session cleanly before starting
        val wasSpeaking = _isSpeaking.value
        stopSpeaking()
        if (_isListening.value || isRecordingAudio.get()) {
            cancelListening()
        }

        lastPreferredLanguage = preferredLanguage
        lastOnResult = onResult
        lastOnAudioCaptured = onAudioCaptured
        lastOnError = onError
        latestPartialForSession = ""
        _partialTranscript.value = ""
        _recordingDurationMs.value = 0L
        _soundLevel.value = 0f

        if (!hasRecordAudioPermission()) {
            val msg = localizedPermissionError(preferredLanguage)
            _isListening.value = false
            _voiceStatus.value = VoiceRecognitionStatus.Error(
                message = msg,
                technicalDetail = "RECORD_AUDIO permission not granted by user.",
                isPermissionError = true,
                isUnsupported = false
            )
            onError(msg, true, false)
            return
        }

        _voiceStatus.value = VoiceRecognitionStatus.Initializing

        if (preferDirectAudioRecording && enableDirectAudioCapture) {
            val started = startDirectAudioRecord(
                preferredLanguage = preferredLanguage,
                wasSpeakingBeforeStart = wasSpeaking,
                onResult = onResult,
                onAudioCaptured = onAudioCaptured,
                onError = onError
            )
            if (started) return
            Log.w(TAG, "Direct AudioRecord could not initialize; falling back to Android SpeechRecognizer.")
        }

        if (isRecognitionAvailable) {
            runOnMain {
                startSystemSpeechRecognizer(preferredLanguage, onResult, onAudioCaptured, onError)
            }
            return
        }

        if (!preferDirectAudioRecording && enableDirectAudioCapture) {
            val started = startDirectAudioRecord(
                preferredLanguage = preferredLanguage,
                wasSpeakingBeforeStart = wasSpeaking,
                onResult = onResult,
                onAudioCaptured = onAudioCaptured,
                onError = onError
            )
            if (started) return
        }

        val technical = "Neither Android AudioRecord hardware nor android.speech.SpeechRecognizer service is available."
        val msg = localizedUnsupportedError(preferredLanguage, technical)
        _isListening.value = false
        _voiceStatus.value = VoiceRecognitionStatus.Error(
            message = msg,
            technicalDetail = technical,
            isPermissionError = false,
            isUnsupported = true
        )
        onError(msg, false, true)
    }

    /**
     * Explicit Retry function: stops/discards any active recording, clears old errors & text,
     * releases microphone hardware, and begins a clean new recording session.
     */
    fun retryListening(
        preferredLanguage: AppLanguage = lastPreferredLanguage,
        onResult: (String) -> Unit = lastOnResult ?: {},
        onAudioCaptured: (ByteArray, AudioCaptureStats) -> Unit = lastOnAudioCaptured ?: { _, _ -> },
        onError: (String, Boolean, Boolean) -> Unit = lastOnError ?: { _, _, _ -> }
    ) {
        cancelListening()
        clearRecognizedText()
        startListening(
            preferredLanguage = preferredLanguage,
            onResult = onResult,
            onAudioCaptured = onAudioCaptured,
            onError = onError
        )
    }

    private data class OpenedRecorder(
        val recorder: AudioRecord,
        val sampleRateHz: Int,
        val bufferSizeBytes: Int,
        val sourceName: String
    )

    @SuppressLint("MissingPermission")
    private fun openAudioRecordWithFallback(): Pair<OpenedRecorder?, String> {
        val sources = listOf(
            MediaRecorder.AudioSource.MIC to "MIC",
            MediaRecorder.AudioSource.VOICE_RECOGNITION to "VOICE_RECOGNITION",
            MediaRecorder.AudioSource.DEFAULT to "DEFAULT"
        )
        val rates = listOf(PREFERRED_SAMPLE_RATE_HZ, 44_100, 8_000)
        val diagnostics = mutableListOf<String>()

        for ((source, sourceName) in sources) {
            for (rate in rates) {
                val minBuf = try {
                    AudioRecord.getMinBufferSize(
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    )
                } catch (e: Exception) {
                    diagnostics.add("$sourceName@$rate: getMinBufferSize threw ${e::class.java.simpleName}")
                    AudioRecord.ERROR_BAD_VALUE
                }
                if (minBuf <= 0) {
                    diagnostics.add("$sourceName@$rate: minBufferSize=$minBuf")
                    continue
                }
                val bufferSize = (minBuf * 2).coerceAtLeast(4096)
                val recorder = try {
                    AudioRecord(
                        source,
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSize
                    )
                } catch (e: Exception) {
                    diagnostics.add("$sourceName@$rate: init threw ${e.localizedMessage ?: e::class.java.simpleName}")
                    null
                }
                if (recorder != null && recorder.state == AudioRecord.STATE_INITIALIZED) {
                    return OpenedRecorder(recorder, rate, bufferSize, sourceName) to ""
                }
                diagnostics.add("$sourceName@$rate: state=${recorder?.state ?: "null"}")
                runCatching { recorder?.release() }
            }
        }
        return null to diagnostics.joinToString("; ")
    }

    private fun startDirectAudioRecord(
        preferredLanguage: AppLanguage,
        wasSpeakingBeforeStart: Boolean,
        onResult: (String) -> Unit,
        onAudioCaptured: (ByteArray, AudioCaptureStats) -> Unit,
        onError: (String, Boolean, Boolean) -> Unit
    ): Boolean {
        val (opened, failureReason) = openAudioRecordWithFallback()
        if (opened == null) {
            Log.e(TAG, "AudioRecord open failed across all sources: $failureReason")
            return false
        }

        val recorder = opened.recorder
        val sampleRate = opened.sampleRateHz
        val maxPcmBytes = sampleRate * 2 * MAX_RECORD_SECONDS

        audioRecord = recorder
        discardNextAudio.set(false)
        isRecordingAudio.set(true)
        _isListening.value = true
        _recordingDurationMs.value = 0L
        _soundLevel.value = 0f
        _captureStats.value = AudioCaptureStats(
            sampleRateHz = sampleRate,
            audioSourceUsed = opened.sourceName
        )
        _voiceStatus.value = VoiceRecognitionStatus.Listening(
            mode = VoiceCaptureMode.DIRECT_AUDIO_GEMINI,
            durationMs = 0L,
            bytesCaptured = 0,
            peakAmplitude = 0
        )

        captureThread = thread(start = true, name = "VoiceWorkDirectAudioCapture") {
            val pcmOut = ByteArrayOutputStream()
            val readBuf = ShortArray((opened.bufferSizeBytes / 2).coerceAtLeast(512))
            var peakAmplitude = 0
            var nonZeroSamples = 0
            var readFailureDetail: String? = null
            val endOfSpeechDetector = EndOfSpeechDetector()

            try {
                // Allow Android audio routing a brief moment to settle after TTS stops
                if (wasSpeakingBeforeStart) {
                    runCatching { Thread.sleep(120L) }
                }
                if (!isRecordingAudio.get()) {
                    return@thread
                }

                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    readFailureDetail = "AudioRecord.startRecording() did not enter RECORDSTATE_RECORDING (state=${recorder.recordingState})."
                } else {
                    while (isRecordingAudio.get() && pcmOut.size() < maxPcmBytes) {
                        val readCount = recorder.read(readBuf, 0, readBuf.size)
                        if (readCount > 0) {
                            var sumSquares = 0.0
                            var chunkPeak = 0
                            val byteBuf = ByteBuffer.allocate(readCount * 2).order(ByteOrder.LITTLE_ENDIAN)
                            for (i in 0 until readCount) {
                                val sample = readBuf[i]
                                byteBuf.putShort(sample)
                                val magnitude = abs(sample.toInt())
                                if (magnitude > peakAmplitude) peakAmplitude = magnitude
                                if (magnitude > chunkPeak) chunkPeak = magnitude
                                if (sample.toInt() != 0) nonZeroSamples++
                                sumSquares += sample.toDouble() * sample.toDouble()
                            }
                            pcmOut.write(byteBuf.array())

                            val chunkDurationMs = (readCount * 1000L) / sampleRate.toLong()
                            val bytesSoFar = pcmOut.size()
                            val durationMs = (bytesSoFar * 1000L) / (sampleRate * 2L)
                            val chunkRmsRaw = sqrt(sumSquares / readCount)
                            val rmsNormalized = chunkRmsRaw / 6000.0
                            _soundLevel.value = rmsNormalized.toFloat().coerceIn(0f, 1f)
                            _recordingDurationMs.value = durationMs
                            _captureStats.value = AudioCaptureStats(
                                sampleRateHz = sampleRate,
                                durationMs = durationMs,
                                bytesCaptured = bytesSoFar,
                                peakAmplitude = peakAmplitude,
                                nonZeroSamples = nonZeroSamples,
                                audioSourceUsed = opened.sourceName
                            )
                            _voiceStatus.value = VoiceRecognitionStatus.Listening(
                                mode = VoiceCaptureMode.DIRECT_AUDIO_GEMINI,
                                durationMs = durationMs,
                                bytesCaptured = bytesSoFar,
                                peakAmplitude = peakAmplitude
                            )

                            // Automatically finish recording after the speaker finishes their name/sentence
                            // and pauses naturally (~1.8s), so users never have to guess to press Stop.
                            if (endOfSpeechDetector.onChunk(chunkRmsRaw, chunkPeak, chunkDurationMs)) {
                                Log.i(TAG, "Auto-stopped recording after end-of-speech pause at ${durationMs}ms (peak=$peakAmplitude)")
                                isRecordingAudio.set(false)
                                break
                            }
                        } else if (readCount < 0) {
                            readFailureDetail = "AudioRecord.read() returned error code $readCount."
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Direct AudioRecord capture exception", e)
                readFailureDetail = "AudioRecord capture exception: ${e.localizedMessage ?: e::class.java.simpleName}"
            } finally {
                // Guarantee microphone hardware is ALWAYS released
                isRecordingAudio.set(false)
                runCatching {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                }
                runCatching { recorder.release() }
                audioRecord = null
                _isListening.value = false
                _soundLevel.value = 0f
            }

            if (discardNextAudio.getAndSet(false)) {
                _voiceStatus.value = VoiceRecognitionStatus.Idle
                return@thread
            }

            val rawPcm = pcmOut.toByteArray()
            val durationMs = if (sampleRate > 0) (rawPcm.size * 1000L) / (sampleRate * 2L) else 0L
            val finalStats = AudioCaptureStats(
                sampleRateHz = sampleRate,
                durationMs = durationMs,
                bytesCaptured = rawPcm.size,
                peakAmplitude = peakAmplitude,
                nonZeroSamples = nonZeroSamples,
                audioSourceUsed = opened.sourceName
            )
            _captureStats.value = finalStats

            if (readFailureDetail != null) {
                if (isRecognitionAvailable) {
                    Log.w(TAG, "AudioRecord failed ($readFailureDetail); falling back to Android SpeechRecognizer.")
                    runOnMain {
                        startSystemSpeechRecognizer(preferredLanguage, onResult, onAudioCaptured, onError)
                    }
                    return@thread
                }
                val msg = localizedAudioReadError(preferredLanguage, readFailureDetail)
                _voiceStatus.value = VoiceRecognitionStatus.Error(
                    message = msg,
                    technicalDetail = readFailureDetail
                )
                runOnMain { onError(msg, false, true) }
                return@thread
            }

            if (rawPcm.isEmpty() || durationMs < MIN_RECORD_DURATION_MS) {
                val detail = "Recording too short (${durationMs}ms, ${rawPcm.size} bytes captured via ${opened.sourceName}@${sampleRate}Hz)."
                val msg = localizedTooShortError(preferredLanguage, detail)
                _voiceStatus.value = VoiceRecognitionStatus.Error(
                    message = msg,
                    technicalDetail = detail
                )
                runOnMain { onError(msg, false, false) }
                return@thread
            }

            if (!finalStats.hasRealAudioSignal) {
                // If AudioRecord captured digital silence (peak=0), try Android SpeechRecognizer if available
                if (isRecognitionAvailable) {
                    Log.w(TAG, "AudioRecord captured digital silence (peak=0); falling back to Android SpeechRecognizer (hi-IN).")
                    runOnMain {
                        startSystemSpeechRecognizer(preferredLanguage, onResult, onAudioCaptured, onError)
                    }
                    return@thread
                }
                val detail = "Captured ${durationMs}ms (${rawPcm.size / 1024} KB via ${opened.sourceName}@${sampleRate}Hz) of digital silence (peak=0, nonZeroSamples=0). Microphone stream is muted or not routed to the device/emulator."
                val msg = localizedSilentStreamError(preferredLanguage, detail)
                _voiceStatus.value = VoiceRecognitionStatus.Error(
                    message = msg,
                    technicalDetail = detail
                )
                runOnMain { onError(msg, false, true) }
                return@thread
            }

            // Trim excess leading/trailing silence, gently boost quiet speech, and downsample to compact 8kHz mono WAV
            // so uploads to Gemini stay small (~16 KB/sec instead of 32-88 KB/sec) and transcribe rapidly without timing out.
            val trimmedPcm = trimSilencePcm(rawPcm, sampleRate, peakAmplitude)
            val boostedPcm = normalizeQuietPcm(trimmedPcm, peakAmplitude)
            val (compactPcm, outputSampleRate) = downsamplePcmToTarget(
                pcmBytes = boostedPcm,
                sourceSampleRate = sampleRate,
                targetSampleRate = TARGET_TRANSCRIPTION_SAMPLE_RATE_HZ
            )
            val wavBytes = wrapPcmAsWav(compactPcm, outputSampleRate, channels = 1, bitsPerSample = 16)
            val compactStats = finalStats.copy(
                sampleRateHz = outputSampleRate,
                bytesCaptured = wavBytes.size
            )
            _captureStats.value = compactStats
            Log.i(
                TAG,
                "Captured verified audio: ${durationMs}ms raw=${rawPcm.size}B@${sampleRate}Hz -> trimmed=${trimmedPcm.size}B -> WAV=${wavBytes.size}B@${outputSampleRate}Hz, peak=$peakAmplitude, source=${opened.sourceName}"
            )

            _voiceStatus.value = VoiceRecognitionStatus.Transcribing(
                durationMs = durationMs,
                bytesCaptured = wavBytes.size
            )
            runOnMain {
                onAudioCaptured(wavBytes, compactStats)
            }
        }
        return true
    }

    private fun startSystemSpeechRecognizer(
        preferredLanguage: AppLanguage,
        onResult: (String) -> Unit,
        onAudioCaptured: (ByteArray, AudioCaptureStats) -> Unit,
        onError: (String, Boolean, Boolean) -> Unit
    ) {
        try {
            destroyRecognizerLocked()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _voiceStatus.value = VoiceRecognitionStatus.Listening(
                        mode = VoiceCaptureMode.ANDROID_SPEECH_RECOGNIZER
                    )
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _soundLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _isListening.value = false
                    _soundLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _soundLevel.value = 0f

                    // Always preserve any live partial speech recognized before timeout/stop
                    if (latestPartialForSession.isNotBlank()) {
                        val recovered = latestPartialForSession.trim()
                        latestPartialForSession = ""
                        _recognizedText.value = recovered
                        _partialTranscript.value = recovered
                        _voiceStatus.value = VoiceRecognitionStatus.Recognized(recovered)
                        onResult(recovered)
                        return
                    }

                    val errorName = speechErrorCodeName(error)
                    val detail = "Android SpeechRecognizer failed with $errorName (code $error) for locale ${preferredLanguage.bcp47}."
                    Log.w(TAG, detail)

                    val isPerm = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                    val msg = if (isPerm) {
                        localizedPermissionError(preferredLanguage)
                    } else {
                        localizedTechnicalSpeechError(preferredLanguage, detail)
                    }
                    _voiceStatus.value = VoiceRecognitionStatus.Error(
                        message = msg,
                        technicalDetail = detail,
                        isPermissionError = isPerm,
                        isUnsupported = error == SpeechRecognizer.ERROR_CLIENT
                    )
                    onError(msg, isPerm, !isPerm)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _soundLevel.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                        .ifBlank { latestPartialForSession.trim() }
                    latestPartialForSession = ""
                    if (best.isNotBlank()) {
                        _partialTranscript.value = best
                        _recognizedText.value = best
                        _voiceStatus.value = VoiceRecognitionStatus.Recognized(best)
                        onResult(best)
                    } else {
                        val detail = "SpeechRecognizer returned an empty RESULTS_RECOGNITION list."
                        val msg = localizedTechnicalSpeechError(preferredLanguage, detail)
                        _voiceStatus.value = VoiceRecognitionStatus.Error(msg, technicalDetail = detail)
                        onError(msg, false, true)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        latestPartialForSession = partial
                        _partialTranscript.value = partial
                        _recognizedText.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val languageTag = preferredLanguage.bcp47
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                // Allow English names & Hinglish smoothly while defaulting to hi-IN
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                // Generous silence thresholds so normal speaking speed and natural pauses are not cut off
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            }

            _isListening.value = true
            _voiceStatus.value = VoiceRecognitionStatus.Listening(
                mode = VoiceCaptureMode.ANDROID_SPEECH_RECOGNIZER
            )
            recognizer.startListening(intent)
        } catch (e: Exception) {
            val detail = "SpeechRecognizer threw ${e::class.java.simpleName}: ${e.localizedMessage}"
            Log.e(TAG, detail, e)
            _isListening.value = false
            val msg = localizedTechnicalSpeechError(preferredLanguage, detail)
            _voiceStatus.value = VoiceRecognitionStatus.Error(msg, technicalDetail = detail, isUnsupported = true)
            onError(msg, false, true)
        }
    }

    /**
     * Explicit Stop Listening function — stops capture cleanly and triggers transcription of captured WAV audio.
     */
    fun stopListening() {
        if (isRecordingAudio.compareAndSet(true, false)) {
            _isListening.value = false
            _soundLevel.value = 0f
            return
        }

        runOnMain {
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.w(TAG, "stopListening failed", e)
            }
            _isListening.value = false
            _soundLevel.value = 0f
        }
    }

    /**
     * Cancels active recording and discards any partial audio without transcribing, releasing microphone immediately.
     */
    fun cancelListening() {
        if (isRecordingAudio.get()) {
            discardNextAudio.set(true)
            isRecordingAudio.set(false)
        }
        runOnMain {
            try {
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Log.w(TAG, "cancelListening failed", e)
            }
            _isListening.value = false
            _soundLevel.value = 0f
            _recordingDurationMs.value = 0L
            _voiceStatus.value = VoiceRecognitionStatus.Idle
        }
    }

    private fun destroyRecognizerLocked() {
        try {
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Recognizer destroy failed", e)
        }
        speechRecognizer = null
    }

    fun release() {
        cancelListening()
        stopSpeaking()
        runOnMain {
            destroyRecognizerLocked()
        }
        try {
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "TTS shutdown failed", e)
        }
        tts = null
    }

    /**
     * Adaptive end-of-speech detector for direct PCM capture.
     * Calibrates ambient noise floor during the first ~250ms, detects human speech above floor,
     * and returns true once >= 350ms of speech is followed by >= 1.8s of quiet pause.
     */
    class EndOfSpeechDetector(
        private val autoStopSilenceMs: Long = AUTO_STOP_SILENCE_MS,
        private val minSpeechDurationMs: Long = MIN_SPEECH_BEFORE_AUTO_STOP_MS
    ) {
        private var elapsedMs: Long = 0L
        private var noiseFloorRms: Double = 220.0
        private var calibrationChunks: Int = 0
        private var speechDurationMs: Long = 0L
        private var trailingSilenceMs: Long = 0L

        val hasDetectedSpeech: Boolean
            get() = speechDurationMs >= minSpeechDurationMs

        fun onChunk(chunkRms: Double, chunkPeak: Int, chunkDurationMs: Long): Boolean {
            if (chunkDurationMs <= 0L) return false
            elapsedMs += chunkDurationMs

            // Brief ambient noise calibration over the opening ~250ms
            if (elapsedMs <= 250L && chunkPeak < 4000) {
                calibrationChunks++
                noiseFloorRms = ((noiseFloorRms * (calibrationChunks - 1)) + chunkRms) / calibrationChunks
                return false
            }

            val speechRmsThreshold = (noiseFloorRms * 2.2).coerceIn(280.0, 2200.0)
            val speechPeakThreshold = (speechRmsThreshold * 2.4).toInt().coerceIn(700, 5000)
            val isSpeechChunk = chunkRms >= speechRmsThreshold || chunkPeak >= speechPeakThreshold

            if (isSpeechChunk) {
                speechDurationMs += chunkDurationMs
                trailingSilenceMs = 0L
            } else {
                if (speechDurationMs >= minSpeechDurationMs) {
                    trailingSilenceMs += chunkDurationMs
                    if (trailingSilenceMs >= autoStopSilenceMs) {
                        return true
                    }
                } else if (chunkRms > 0.0) {
                    // Slowly track quiet room noise before speech starts
                    noiseFloorRms = (noiseFloorRms * 0.9) + (chunkRms * 0.1)
                }
            }
            return false
        }
    }

    companion object {
        fun speechErrorCodeName(code: Int): String = when (code) {
            SpeechRecognizer.ERROR_AUDIO -> "ERROR_AUDIO"
            SpeechRecognizer.ERROR_CLIENT -> "ERROR_CLIENT"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ERROR_INSUFFICIENT_PERMISSIONS"
            SpeechRecognizer.ERROR_NETWORK -> "ERROR_NETWORK"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT"
            SpeechRecognizer.ERROR_NO_MATCH -> "ERROR_NO_MATCH"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ERROR_RECOGNIZER_BUSY"
            SpeechRecognizer.ERROR_SERVER -> "ERROR_SERVER"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ERROR_SPEECH_TIMEOUT"
            else -> "ERROR_UNKNOWN_$code"
        }

        fun localizedPermissionError(language: AppLanguage): String = when (language) {
            AppLanguage.BHOJPURI -> "माइक के अनुमति नइखे मिलल (RECORD_AUDIO denied)। कृपया माइक के अनुमति दीं।"
            AppLanguage.ENGLISH -> "Microphone permission denied (RECORD_AUDIO). Allow microphone access to record voice."
            AppLanguage.HINDI -> "माइक की अनुमति नहीं मिली (RECORD_AUDIO denied)। आवाज़ रिकॉर्ड करने के लिए माइक की अनुमति दें।"
        }

        fun localizedUnsupportedError(language: AppLanguage, detail: String): String = when (language) {
            AppLanguage.BHOJPURI -> "ई डिवाइस पर माइक ऑडियो कैप्चर उपलब्ध नइखे ($detail)। नीचे लिखके जवाब दीं।"
            AppLanguage.ENGLISH -> "Microphone audio capture is unavailable on this device ($detail). Use the text input below."
            AppLanguage.HINDI -> "इस डिवाइस पर माइक ऑडियो कैप्चर उपलब्ध नहीं है ($detail)। नीचे लिखकर जवाब दें।"
        }

        fun localizedTooShortError(language: AppLanguage, detail: String): String = when (language) {
            AppLanguage.BHOJPURI -> "रिकॉर्डिंग बहुत छोट रहल ($detail)। 'शुरू करीं' दबाईं, पूरा बात बोलीं, फेर 'बंद करीं' दबाईं।"
            AppLanguage.ENGLISH -> "Recording was too short ($detail). Tap Start, speak your sentence, then tap Stop."
            AppLanguage.HINDI -> "रिकॉर्डिंग बहुत छोटी थी ($detail)। 'सुनना शुरू करें' दबाएं, पूरा वाक्य बोलें, फिर 'सुनना बंद करें' दबाएं।"
        }

        fun localizedSilentStreamError(language: AppLanguage, detail: String): String = when (language) {
            AppLanguage.BHOJPURI -> "माइक से कवनो आवाज़ के सिग्नल नइखे आइल ($detail)। माइक म्यूट त नइखे? जाँचीं भा नीचे लिखीं।"
            AppLanguage.ENGLISH -> "No microphone audio signal received ($detail). Check if your mic is muted or unrouted, or type below."
            AppLanguage.HINDI -> "माइक से कोई ऑडियो सिग्नल नहीं मिला ($detail)। जांचें कि माइक म्यूट तो नहीं है, या नीचे लिखकर भेजें।"
        }

        fun localizedAudioReadError(language: AppLanguage, detail: String): String = when (language) {
            AppLanguage.BHOJPURI -> "ऑडियो रिकॉर्डिंग में तकनीकी दिक्कत आइल: $detail"
            AppLanguage.ENGLISH -> "Audio recording technical error: $detail"
            AppLanguage.HINDI -> "ऑडियो रिकॉर्डिंग में तकनीकी त्रुटि: $detail"
        }

        fun localizedTechnicalSpeechError(language: AppLanguage, detail: String): String = when (language) {
            AppLanguage.BHOJPURI -> "वॉइस रिकग्निशन तकनीकी त्रुटि: $detail"
            AppLanguage.ENGLISH -> "Speech recognition technical error: $detail"
            AppLanguage.HINDI -> "वॉइस रिकग्निशन तकनीकी त्रुटि: $detail"
        }

        /**
         * Trims excess leading and trailing silence from 16-bit mono PCM while preserving
         * ~200ms padding on both ends and never discarding quiet speech.
         */
        fun trimSilencePcm(
            pcmBytes: ByteArray,
            sampleRate: Int,
            peakAmplitude: Int
        ): ByteArray {
            val totalSamples = pcmBytes.size / 2
            if (totalSamples <= 0 || sampleRate <= 0 || peakAmplitude <= 0) return pcmBytes

            // Adaptive low threshold (~4% of peak, clamped safely) so quiet speech is never clipped
            val threshold = (peakAmplitude * 0.04).toInt().coerceIn(80, 600)
            val buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)

            var firstVoiceSample = -1
            var lastVoiceSample = -1
            for (i in 0 until totalSamples) {
                val magnitude = abs(buf.getShort(i * 2).toInt())
                if (magnitude >= threshold) {
                    if (firstVoiceSample == -1) firstVoiceSample = i
                    lastVoiceSample = i
                }
            }

            if (firstVoiceSample == -1 || lastVoiceSample < firstVoiceSample) {
                return pcmBytes
            }

            val padSamples = (sampleRate * 200) / 1000 // 200ms natural speech margin
            val startSample = (firstVoiceSample - padSamples).coerceAtLeast(0)
            val endSample = (lastVoiceSample + padSamples + 1).coerceAtMost(totalSamples)

            // Only trim if we actually save meaningful silence (> 200ms) and keep at least 300ms
            val keptSamples = endSample - startSample
            val minKeptSamples = (sampleRate * 300) / 1000
            if (keptSamples >= totalSamples - padSamples || keptSamples < minKeptSamples) {
                return pcmBytes
            }

            return pcmBytes.copyOfRange(startSample * 2, endSample * 2)
        }

        /**
         * Downsamples 16-bit little-endian mono PCM to targetSampleRate (e.g. 16kHz/44.1kHz -> 8kHz)
         * using box-filter averaging to avoid aliasing while shrinking upload size by 2x-5.5x.
         */
        fun downsamplePcmToTarget(
            pcmBytes: ByteArray,
            sourceSampleRate: Int,
            targetSampleRate: Int = TARGET_TRANSCRIPTION_SAMPLE_RATE_HZ
        ): Pair<ByteArray, Int> {
            val sourceSamples = pcmBytes.size / 2
            if (sourceSamples == 0 || sourceSampleRate <= targetSampleRate || targetSampleRate <= 0) {
                return pcmBytes to sourceSampleRate
            }

            val ratio = sourceSampleRate.toDouble() / targetSampleRate.toDouble()
            val outSamples = (sourceSamples / ratio).toInt().coerceAtLeast(1)
            val inBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
            val outBuf = ByteBuffer.allocate(outSamples * 2).order(ByteOrder.LITTLE_ENDIAN)

            for (outIdx in 0 until outSamples) {
                val srcStart = (outIdx * ratio).toInt().coerceIn(0, sourceSamples - 1)
                val srcEnd = (((outIdx + 1) * ratio).toInt()).coerceIn(srcStart + 1, sourceSamples)
                var sum = 0L
                val count = srcEnd - srcStart
                for (s in srcStart until srcEnd) {
                    sum += inBuf.getShort(s * 2).toLong()
                }
                val avg = (sum / count).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outBuf.putShort(avg.toShort())
            }
            return outBuf.array() to targetSampleRate
        }

        /**
         * Safely normalizes quiet 16-bit PCM recordings (up to 6x gain) without distorting loud speech,
         * preventing valid low-volume speech from being missed by transcription.
         */
        fun normalizeQuietPcm(pcmBytes: ByteArray, peakAmplitude: Int): ByteArray {
            if (peakAmplitude <= 0 || peakAmplitude >= 12_000 || pcmBytes.size < 2) {
                return pcmBytes
            }
            val gain = min(6.0, 20_000.0 / peakAmplitude.toDouble())
            if (gain <= 1.05) return pcmBytes

            val inBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
            val outBuf = ByteBuffer.allocate(pcmBytes.size).order(ByteOrder.LITTLE_ENDIAN)
            val sampleCount = pcmBytes.size / 2
            for (i in 0 until sampleCount) {
                val sample = inBuf.short.toInt()
                val scaled = (sample * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outBuf.putShort(scaled.toShort())
            }
            return outBuf.array()
        }

        fun wrapPcmAsWav(
            pcmData: ByteArray,
            sampleRate: Int,
            channels: Int,
            bitsPerSample: Int
        ): ByteArray {
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = (channels * bitsPerSample / 8).toShort()
            val dataSize = pcmData.size
            val totalDataLen = dataSize + 36

            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(totalDataLen)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16)
            header.putShort(1) // PCM
            header.putShort(channels.toShort())
            header.putInt(sampleRate)
            header.putInt(byteRate)
            header.putShort(blockAlign)
            header.putShort(bitsPerSample.toShort())
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(dataSize)

            return header.array() + pcmData
        }
    }
}
