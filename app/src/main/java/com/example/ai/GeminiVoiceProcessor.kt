package com.example.ai

import android.util.Log
import com.example.data.JobListing
import com.example.data.RegistrationStep
import com.example.data.UserRole
import com.example.localization.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiVoiceProcessor"
private const val FAST_MODEL_NAME = "gemini-3.5-flash-lite"
private const val MODEL_NAME = "gemini-3.8-flash"
private const val TRANSCRIPTION_PRIMARY_TIMEOUT_MS = 25_000L
private const val TRANSCRIPTION_FALLBACK_TIMEOUT_MS = 30_000L
private const val AI_TIMEOUT_MS = 60_000L

data class VoiceExtractionResult(
    val detectedLanguage: AppLanguage,
    val extractedValue: String,
    val answerValid: Boolean,
    val languageSwitchOnly: Boolean,
    val spokenReply: String
)

data class WelcomeIntentResult(
    val detectedLanguage: AppLanguage,
    val detectedRole: UserRole?,
    val wantsJobSearch: Boolean,
    val extractedName: String?,
    val spokenReply: String
)

data class AiJobSuggestion(
    val title: String,
    val estimatedWage: String,
    val locationNote: String,
    val guidance: String
)

data class VoiceJobSearchResult(
    val detectedLanguage: AppLanguage,
    val understoodSkill: String,
    val understoodLocation: String,
    val spokenSummary: String,
    val matchedJobIds: List<String>,
    val aiSuggestions: List<AiJobSuggestion>
)

data class VoiceTranscriptionResult(
    val transcript: String,
    val detectedLanguage: AppLanguage
)

data class VoiceJobPostingExtraction(
    val detectedLanguage: AppLanguage,
    val title: String,
    val village: String,
    val dailyWage: String,
    val employerName: String,
    val contactPhone: String,
    val description: String,
    val spokenReply: String
)

interface VoiceAiProcessor {
    suspend fun processRegistrationUtterance(
        spokenText: String,
        step: RegistrationStep,
        role: UserRole,
        currentLanguage: AppLanguage
    ): Result<VoiceExtractionResult>

    suspend fun detectWelcomeUtterance(
        spokenText: String,
        currentLanguage: AppLanguage
    ): Result<WelcomeIntentResult>

    suspend fun searchJobsByVoice(
        spokenQuery: String,
        availableJobs: List<JobListing>,
        currentLanguage: AppLanguage
    ): Result<VoiceJobSearchResult>

    suspend fun parseJobPostingUtterance(
        spokenText: String,
        currentLanguage: AppLanguage
    ): Result<VoiceJobPostingExtraction>

    suspend fun transcribeAudioWav(
        wavBytes: ByteArray,
        preferredLanguage: AppLanguage,
        contextHint: String = ""
    ): Result<VoiceTranscriptionResult>
}

class GeminiVoiceProcessor : VoiceAiProcessor {

    private val supportedLangEnum = listOf("hi", "bho", "en")

    private val registrationSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.enumeration(
                values = supportedLangEnum,
                description = "Detected language: 'bho' for Bhojpuri (e.g. हमार, बानी, रउआ, चाहीं, ह, के काम), 'hi' for Hindi/Hinglish, 'en' for English."
            ),
            "extractedValue" to Schema.string(
                description = "Clean extracted field value in the detected language script (Devanagari for Hindi/Bhojpuri, Latin for English; 0-9 digits for phone). Empty if invalid."
            ),
            "answerValid" to Schema.boolean(
                description = "True if the utterance contains a usable answer for the requested registration step."
            ),
            "languageSwitchOnly" to Schema.boolean(
                description = "True if the user only asked to switch language without answering the field."
            ),
            "spokenReply" to Schema.string(
                description = "Short, warm, 1-sentence verbal confirmation in the detected language (authentic Bhojpuri for 'bho', simple Hindi for 'hi', simple English for 'en')."
            )
        )
    )

    private val welcomeSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.enumeration(
                values = supportedLangEnum,
                description = "Detected language: 'bho' for Bhojpuri, 'hi' for Hindi/Hinglish, 'en' for English."
            ),
            "detectedRole" to Schema.enumeration(
                values = listOf("worker", "employer", "unknown"),
                description = "Whether speaker seeks work ('worker'), is hiring ('employer'), or unspecified."
            ),
            "wantsJobSearch" to Schema.boolean(
                description = "True if the speaker specifically asked to search/find jobs right now (e.g., 'मुझे पटना में मजदूरी का काम चाहिए', 'बिजली का काम चाहिए', 'काम खोजीं', 'find driver job')."
            ),
            "extractedName" to Schema.string(
                description = "If the speaker introduced their name (e.g., 'मेरा नाम राहुल कुमार है'), extract 'राहुल कुमार' cleanly; otherwise empty string."
            ),
            "spokenReply" to Schema.string(
                description = "Short warm 1-sentence greeting in the detected language."
            )
        )
    )

    private val jobSearchSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.enumeration(
                values = supportedLangEnum,
                description = "Detected language of the job search query: 'bho' for Bhojpuri, 'hi' for Hindi/Hinglish, 'en' for English."
            ),
            "understoodSkill" to Schema.string(
                description = "Job category, skill, or trade requested by the worker in the detected language (e.g., 'मजदूरी', 'राजमिस्त्री', 'बिजली मिस्त्री')."
            ),
            "understoodLocation" to Schema.string(
                description = "Village, town, city, or area mentioned by the worker (e.g., 'पटना', 'छपरा'), or empty string if not specified."
            ),
            "spokenSummary" to Schema.string(
                description = "Warm, clear 2-sentence verbal summary in the detected language explaining matching jobs and practical advice."
            ),
            "matchedJobIds" to Schema.array(
                items = Schema.string(),
                description = "IDs of posted employer jobs from the provided list that match the worker's spoken query."
            ),
            "aiSuggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Recommended work role title in detected language"),
                        "estimatedWage" to Schema.string(description = "Typical local daily/monthly wage range in ₹"),
                        "locationNote" to Schema.string(description = "Location or nearby area note in detected language"),
                        "guidance" to Schema.string(description = "1 short practical tip on how to get hired for this work")
                    )
                ),
                description = "2 to 3 helpful, realistic local work category recommendations tailored to the worker's spoken skill and location."
            )
        )
    )

    private val jobPostingSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.enumeration(
                values = supportedLangEnum,
                description = "Detected language: 'bho', 'hi', or 'en'."
            ),
            "title" to Schema.string(description = "Job title or worker category needed (e.g., 'राजमिस्त्री', 'मजदूरी', 'Electrician'). Empty if not mentioned."),
            "village" to Schema.string(description = "Location, city, or village mentioned (e.g., 'पटना', 'छपरा'). Empty if not mentioned."),
            "dailyWage" to Schema.string(description = "Daily or monthly wage mentioned (e.g., '₹750/दिन'). Empty if not mentioned."),
            "employerName" to Schema.string(description = "Employer or contractor name if spoken. Empty if not mentioned."),
            "contactPhone" to Schema.string(description = "Digits-only phone number if spoken. Empty if not mentioned."),
            "description" to Schema.string(description = "Clean summary of work details, timings, or experience needed."),
            "spokenReply" to Schema.string(description = "Short 1-sentence confirmation in the detected language.")
        )
    )

    // Lazy initialization ensures Firebase.ai is only evaluated after App Check is configured.
    // Audio transcription uses plain-text streaming on ultra-fast gemini-3.5-flash-lite (no JSON schema overhead)
    // with automatic fallback to gemini-3.8-flash to eliminate 60s unary stalls.
    private val fastTranscriptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FAST_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.0f
                maxOutputTokens = 256
            }
        )
    }

    private val fallbackTranscriptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.0f
                maxOutputTokens = 256
            }
        )
    }

    private val registrationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FAST_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = registrationSchema
            }
        )
    }

    private val welcomeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FAST_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = welcomeSchema
            }
        )
    }

    private val jobSearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.3f
                responseMimeType = "application/json"
                responseSchema = jobSearchSchema
            }
        )
    }

    private val jobPostingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FAST_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = jobPostingSchema
            }
        )
    }

    private suspend fun streamAudioTranscript(
        model: com.google.firebase.ai.GenerativeModel,
        prompt: com.google.firebase.ai.type.Content,
        timeoutMs: Long
    ): String {
        val sb = StringBuilder()
        withTimeout(timeoutMs) {
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { sb.append(it) }
            }
        }
        return sb.toString().trim()
    }

    override suspend fun transcribeAudioWav(
        wavBytes: ByteArray,
        preferredLanguage: AppLanguage,
        contextHint: String
    ): Result<VoiceTranscriptionResult> = withContext(Dispatchers.IO) {
        try {
            if (wavBytes.size <= 44) {
                return@withContext Result.failure(
                    IllegalArgumentException("Audio capture error: WAV payload contained only ${wavBytes.size} bytes (no PCM frames).")
                )
            }
            val extraContext = if (contextHint.isNotBlank()) " Context: $contextHint" else ""
            val prompt = content {
                inlineData(wavBytes, "audio/wav")
                text(
                    "Transcribe this Indian speech verbatim. Default recognition language: Hindi (hi-IN). Also accurately recognize English personal names, Hinglish, and Bhojpuri (e.g., 'मेरा नाम राहुल कुमार है', 'राहुल कुमार', 'Rahul Kumar', 'Mera naam Muskan hai'). Current UI language: ${preferredLanguage.englishLabel} (${preferredLanguage.bcp47}).$extraContext Always transcribe even short 1-3 word answers like a person's name. Write Hindi/Bhojpuri in Devanagari script and English names/sentences cleanly. Output ONLY the spoken words with no labels, quotes, or explanations. Output NO_SPEECH only if there is zero human voice."
                )
            }

            Log.i(TAG, "Starting Gemini audio transcription (${wavBytes.size} bytes) via $FAST_MODEL_NAME")
            val rawText = try {
                streamAudioTranscript(
                    model = fastTranscriptionModel,
                    prompt = prompt,
                    timeoutMs = TRANSCRIPTION_PRIMARY_TIMEOUT_MS
                )
            } catch (primaryTimeout: TimeoutCancellationException) {
                Log.w(TAG, "$FAST_MODEL_NAME timed out after ${TRANSCRIPTION_PRIMARY_TIMEOUT_MS}ms; retrying with $MODEL_NAME", primaryTimeout)
                streamAudioTranscript(
                    model = fallbackTranscriptionModel,
                    prompt = prompt,
                    timeoutMs = TRANSCRIPTION_FALLBACK_TIMEOUT_MS
                )
            } catch (e: CancellationException) {
                throw e
            } catch (primaryErr: Exception) {
                Log.w(TAG, "$FAST_MODEL_NAME transcription failed (${primaryErr.localizedMessage}); retrying with $MODEL_NAME", primaryErr)
                streamAudioTranscript(
                    model = fallbackTranscriptionModel,
                    prompt = prompt,
                    timeoutMs = TRANSCRIPTION_FALLBACK_TIMEOUT_MS
                )
            }

            val cleanedTranscript = cleanTranscriptOutput(rawText)
            if (cleanedTranscript.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Transcription completed (${wavBytes.size / 1024} KB audio sent), but no human speech was detected in the recording."
                    )
                )
            }

            val detectedLang = detectLanguageFromTranscript(cleanedTranscript, preferredLanguage)
            Log.i(TAG, "Gemini transcription succeeded (lang=${detectedLang.code}): $cleanedTranscript")
            Result.success(
                VoiceTranscriptionResult(
                    transcript = cleanedTranscript,
                    detectedLanguage = detectedLang
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini audio transcription timed out after primary + fallback attempts", e)
            Result.failure(
                Exception(
                    "Transcription timed out while contacting Gemini AI (${wavBytes.size / 1024} KB sent). Check internet connection and tap Retry, or type below.",
                    e
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini audio transcription failed", e)
            val detail = e.localizedMessage ?: e::class.java.simpleName
            Result.failure(Exception("Gemini transcription API error: $detail", e))
        }
    }

    override suspend fun processRegistrationUtterance(
        spokenText: String,
        step: RegistrationStep,
        role: UserRole,
        currentLanguage: AppLanguage
    ): Result<VoiceExtractionResult> = withContext(Dispatchers.IO) {
        try {
            val fieldDescription = when (step) {
                RegistrationStep.NAME -> "Full name of the person in Hindi, Hinglish, Bhojpuri, or English (e.g., 'मेरा नाम राहुल कुमार है।' -> 'राहुल कुमार', 'Mera naam Muskan Kumari hai' -> 'Muskan Kumari', 'Rahul Kumar' -> 'Rahul Kumar', 'राहुल' -> 'राहुल'). Even a single-word first name is completely valid!"
                RegistrationStep.VILLAGE -> "Location, village, town, district, or city (e.g., 'पटना', 'छपरा, बिहार', 'Rampur')."
                RegistrationStep.PHONE -> "Mobile phone number — convert spoken Hindi, Bhojpuri, or English number words into clean 0-9 digits."
                RegistrationStep.SKILLS -> if (role == UserRole.WORKER) {
                    "Job category and skills (e.g., 'मैं राजमिस्त्री का काम जानता हूं।' -> 'राजमिस्त्री', 'मजदूरी', 'बिजली मिस्त्री, प्लंबर', 'Electrician')."
                } else {
                    "Job category or worker skills the employer wants to hire for."
                }
                RegistrationStep.AVAILABILITY -> "Work experience and/or when they are available to start (e.g., 'मुझे कल से काम चाहिए।' -> 'कल से उपलब्ध', '5 साल का अनुभव, तुरंत उपलब्ध', 'Available from tomorrow')."
            }

            val prompt = """
                You are VoiceWork AI, a warm voice assistant helping Indian workers who may not read or write register by voice.
                Current app language: ${currentLanguage.code} (${currentLanguage.englishLabel}, ${currentLanguage.bcp47})
                User role: ${role.key}
                Current registration step: ${step.name}
                Field to extract: $fieldDescription
                User's spoken transcript: "$spokenText"

                Language detection rules:
                - Default to "hi" (Hindi / hi-IN) for Hindi and Hinglish (e.g. "मेरा नाम राहुल कुमार है", "Mera naam Rahul hai", "मैं राजमिस्त्री का काम जानता हूं").
                - Detect "bho" (Bhojpuri) when the speaker uses Bhojpuri markers like "हमार/hamar", "हमरा/hamra", "बानी/bani", "रउआ/raua", "चाहीं/chahi", "बा/ba", "जानेनी/janeni", "खातिर/khatir".
                - IMPORTANT FOR NAME STEP: If the user is currently in Hindi/Bhojpuri and simply speaks an English/Hinglish name (like "Rahul Kumar" or "Muskan"), KEEP currentLanguage (${currentLanguage.code}) instead of switching the app to English! Only switch to "en" if they speak full English sentences like "My name is Rahul Kumar" or explicitly ask for English.
                - If the utterance is purely digits (like "9876543210"), preserve currentLanguage (${currentLanguage.code}).

                Extraction rules:
                - Be very forgiving and accept natural conversational sentences OR short 1-word answers (especially for NAME, e.g., "राहुल", "Muskan", "Rahul Kumar").
                - If the user only asked to switch language, set languageSwitchOnly = true and answerValid = false.
                - For NAME: remove filler phrases like "मेरा नाम", "हमार नाम", "Mera naam", "My name is", "है", "ह", "जी" and return the clean name cleanly preserving Hindi or English spelling as spoken.
                - For PHONE: return digits only (at least 4 digits).
                - Write spokenReply in the exact detectedLanguage (natural polite Bhojpuri for "bho", simple Hindi for "hi", simple English for "en").
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                registrationModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: return@withContext Result.failure(IllegalStateException("Gemini registration parser returned an empty response."))

            val json = JSONObject(rawJson)
            val detectedLang = AppLanguage.fromCode(json.optString("detectedLanguage", currentLanguage.code))
            val extracted = json.optString("extractedValue", "").trim()
            val valid = json.optBoolean("answerValid", false) && extracted.isNotBlank()
            val switchOnly = json.optBoolean("languageSwitchOnly", false)
            val reply = json.optString("spokenReply", "").trim()

            Result.success(
                VoiceExtractionResult(
                    detectedLanguage = detectedLang,
                    extractedValue = extracted,
                    answerValid = valid,
                    languageSwitchOnly = switchOnly,
                    spokenReply = reply
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini registration extraction timed out", e)
            Result.failure(Exception("AI request timed out after 60s. Tap Retry or enter text below.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini registration extraction failed", e)
            Result.failure(Exception("AI understanding error: ${e.localizedMessage ?: e::class.java.simpleName}", e))
        }
    }

    override suspend fun detectWelcomeUtterance(
        spokenText: String,
        currentLanguage: AppLanguage
    ): Result<WelcomeIntentResult> = withContext(Dispatchers.IO) {
        try {
            val prompt = """
                You are VoiceWork AI on the home screen of an illiterate-friendly Indian job finder app.
                The user spoke: "$spokenText"
                Current UI language: ${currentLanguage.code}

                Instructions:
                1. Detect language: "bho" for Bhojpuri (हमार, हमरा, बानी, चाहीं, काम खोजीं), "hi" for Hindi/Hinglish (default), "en" for English.
                2. Detect if they want to search for a specific job right now (wantsJobSearch = true, e.g. "मुझे पटना में मजदूरी का काम चाहिए") OR register their profile (wantsJobSearch = false, e.g. "मेरा नाम राहुल कुमार है").
                3. Detect role ("worker", "employer", or "unknown").
                4. If they said their name (e.g., "मेरा नाम राहुल कुमार है"), extract it cleanly in extractedName ("राहुल कुमार").
                5. Write a warm 1-sentence spokenReply in the detected language.
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                welcomeModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: return@withContext Result.failure(IllegalStateException("Gemini welcome parser returned an empty response."))

            val json = JSONObject(rawJson)
            val detectedLang = AppLanguage.fromCode(json.optString("detectedLanguage", currentLanguage.code))
            val roleRaw = json.optString("detectedRole", "unknown")
            val role = when (roleRaw) {
                "worker" -> UserRole.WORKER
                "employer" -> UserRole.EMPLOYER
                else -> null
            }
            val wantsJobSearch = json.optBoolean("wantsJobSearch", false)
            val extractedName = json.optString("extractedName", "").trim().ifBlank { null }
            val reply = json.optString("spokenReply", "").trim()

            Result.success(
                WelcomeIntentResult(
                    detectedLanguage = detectedLang,
                    detectedRole = role,
                    wantsJobSearch = wantsJobSearch,
                    extractedName = extractedName,
                    spokenReply = reply
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini welcome detection timed out", e)
            Result.failure(Exception("AI request timed out after 60s. Tap Retry.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini welcome detection failed", e)
            Result.failure(Exception("AI understanding error: ${e.localizedMessage ?: e::class.java.simpleName}", e))
        }
    }

    override suspend fun searchJobsByVoice(
        spokenQuery: String,
        availableJobs: List<JobListing>,
        currentLanguage: AppLanguage
    ): Result<VoiceJobSearchResult> = withContext(Dispatchers.IO) {
        try {
            val jobsCatalog = if (availableJobs.isEmpty()) {
                "None posted yet."
            } else {
                availableJobs.joinToString("\n") { job ->
                    "- id=${job.id} | title=${job.title} | village=${job.village} | wage=${job.dailyWage} | employer=${job.employerName} | desc=${job.description}"
                }
            }

            val prompt = """
                You are VoiceWork AI helping an Indian worker search for local jobs by speaking in Hindi, Hinglish, Bhojpuri, or English.
                Current app language: ${currentLanguage.code}
                Worker's spoken job search: "$spokenQuery"

                Employer-posted jobs currently available in the app:
                $jobsCatalog

                Instructions:
                1. Detect language: "bho" for Bhojpuri (हमार, हमरा, बानी, चाहीं, बा का, खोजीं), "hi" for Hindi/Hinglish (default), "en" for English.
                2. Understand the requested job category/skill and village/city location (e.g., "मुझे पटना में मजदूरी का काम चाहिए।" -> skill="मजदूरी", location="पटना").
                3. Include matching IDs from the posted jobs list in matchedJobIds (matching by skill, category, or location).
                4. Always provide 2 to 3 realistic, helpful local job category recommendations in aiSuggestions (with typical Indian village/city daily wage in ₹, location note, and a simple 1-line practical tip) written in the detectedLanguage.
                5. Write spokenSummary as a warm, clear 2-sentence voice reply in the detectedLanguage suitable for reading aloud.
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                jobSearchModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: return@withContext Result.failure(IllegalStateException("Gemini job search returned an empty response."))

            val json = JSONObject(rawJson)
            val detectedLang = AppLanguage.fromCode(json.optString("detectedLanguage", currentLanguage.code))
            val skill = json.optString("understoodSkill", "").trim()
            val location = json.optString("understoodLocation", "").trim()
            val spokenSummary = json.optString("spokenSummary", "").trim()

            val matchedIdsArr = json.optJSONArray("matchedJobIds")
            val matchedIds = if (matchedIdsArr != null) {
                (0 until matchedIdsArr.length()).map { matchedIdsArr.getString(it) }
            } else {
                emptyList()
            }

            val suggestionsArr = json.optJSONArray("aiSuggestions")
            val suggestions = if (suggestionsArr != null) {
                (0 until suggestionsArr.length()).mapNotNull { idx ->
                    val item = suggestionsArr.optJSONObject(idx) ?: return@mapNotNull null
                    AiJobSuggestion(
                        title = item.optString("title", "").trim(),
                        estimatedWage = item.optString("estimatedWage", "").trim(),
                        locationNote = item.optString("locationNote", "").trim(),
                        guidance = item.optString("guidance", "").trim()
                    )
                }.filter { it.title.isNotBlank() }
            } else {
                emptyList()
            }

            Result.success(
                VoiceJobSearchResult(
                    detectedLanguage = detectedLang,
                    understoodSkill = skill,
                    understoodLocation = location,
                    spokenSummary = spokenSummary,
                    matchedJobIds = matchedIds,
                    aiSuggestions = suggestions
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini voice job search timed out", e)
            Result.failure(Exception("Job search timed out after 60s. Tap Retry.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini voice job search failed", e)
            Result.failure(Exception("AI job search error: ${e.localizedMessage ?: e::class.java.simpleName}", e))
        }
    }

    override suspend fun parseJobPostingUtterance(
        spokenText: String,
        currentLanguage: AppLanguage
    ): Result<VoiceJobPostingExtraction> = withContext(Dispatchers.IO) {
        try {
            val prompt = """
                You are VoiceWork AI helping an Indian employer post a local job by speaking in Hindi, Hinglish, Bhojpuri, or English.
                Current UI language: ${currentLanguage.code}
                Employer's spoken job details: "$spokenText"

                Extract any mentioned job title/category, location/village/city, daily wage, employer name, contact phone (digits only), and work description.
                Leave fields empty if not mentioned. Write a short 1-sentence confirmation in spokenReply in the detected language.
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                jobPostingModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: return@withContext Result.failure(IllegalStateException("Gemini job posting parser returned an empty response."))

            val json = JSONObject(rawJson)
            val detectedLang = AppLanguage.fromCode(json.optString("detectedLanguage", currentLanguage.code))
            Result.success(
                VoiceJobPostingExtraction(
                    detectedLanguage = detectedLang,
                    title = json.optString("title", "").trim(),
                    village = json.optString("village", "").trim(),
                    dailyWage = json.optString("dailyWage", "").trim(),
                    employerName = json.optString("employerName", "").trim(),
                    contactPhone = json.optString("contactPhone", "").filter { it.isDigit() }.take(15),
                    description = json.optString("description", "").trim(),
                    spokenReply = json.optString("spokenReply", "").trim()
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini job posting parse timed out", e)
            Result.failure(Exception("Job posting voice parse timed out after 60s. Tap Retry.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini job posting parse failed", e)
            Result.failure(Exception("AI job posting parse error: ${e.localizedMessage ?: e::class.java.simpleName}", e))
        }
    }

    companion object {
        private val bhojpuriMarkers = listOf(
            "हमार", "हमरा", "बानी", "रउआ", "चाहीं", "खातिर", "जानेनी", "खोजीं", "कवनो", "नइखे",
            "hamar", "hamra", "bani", "raua", "chahi", "khatir", "janeni"
        )

        fun cleanTranscriptOutput(raw: String): String {
            var cleaned = raw.trim()
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            for (prefix in listOf("Transcript:", "Transcription:", "Text:", "Output:", "Spoken:")) {
                if (cleaned.startsWith(prefix, ignoreCase = true)) {
                    cleaned = cleaned.substring(prefix.length).trim()
                }
            }
            cleaned = cleaned
                .removePrefix("\"")
                .removeSuffix("\"")
                .trim()
            if (cleaned.equals("NO_SPEECH", ignoreCase = true) ||
                cleaned.equals("EMPTY", ignoreCase = true) ||
                cleaned.equals("[silence]", ignoreCase = true) ||
                cleaned.equals("(silence)", ignoreCase = true)
            ) {
                return ""
            }
            return cleaned
        }

        fun detectLanguageFromTranscript(
            transcript: String,
            preferredLanguage: AppLanguage
        ): AppLanguage {
            val trimmed = transcript.trim()
            if (trimmed.isEmpty()) return preferredLanguage
            val lower = trimmed.lowercase()
            if (bhojpuriMarkers.any { lower.contains(it) }) {
                return AppLanguage.BHOJPURI
            }
            val hasDevanagari = trimmed.any { it in '\u0900'..'\u097F' }
            if (hasDevanagari) {
                return AppLanguage.HINDI
            }
            val hasLatinLetters = trimmed.any { it in 'a'..'z' || it in 'A'..'Z' }
            if (hasLatinLetters) {
                return AppLanguage.ENGLISH
            }
            return preferredLanguage
        }
    }
}
