package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ai.AiJobSuggestion
import com.example.ai.VoiceJobSearchResult
import com.example.data.JobListing
import com.example.localization.AppLanguage
import com.example.localization.LocalizedCopy
import com.example.ui.components.DetectedLanguageBadge
import com.example.ui.components.InlineManualInputBar
import com.example.ui.components.LargeVoiceMicButton
import com.example.ui.components.RecognizedSpeechCard
import com.example.ui.components.SpeakAloudChip
import com.example.ui.components.VoiceErrorBanner
import com.example.ui.components.VoiceWorkBackground
import com.example.ui.theme.MintConfirmed
import com.example.ui.theme.NeonBorderGlow
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SoftMintContainer
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.SurfaceNavyElevated

@Composable
fun VoiceJobSearchScreen(
    copy: LocalizedCopy,
    language: AppLanguage,
    allPostedJobs: List<JobListing>,
    searchResult: VoiceJobSearchResult?,
    lastQuery: String,
    recognizedSpeechText: String,
    isListening: Boolean,
    isInitializingMic: Boolean,
    isProcessingAi: Boolean,
    isTranscribingAudio: Boolean,
    isSpeaking: Boolean,
    soundLevel: Float,
    recordingDurationMs: Long,
    bytesCaptured: Int,
    partialTranscript: String,
    errorMessage: String?,
    isPermissionError: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onBackClick: () -> Unit,
    onQuickSampleSearch: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onRetryListening: () -> Unit,
    onOpenMicSettings: () -> Unit,
    onFallbackClick: () -> Unit
) {
    BackHandler(onBack = onBackClick)
    val context = LocalContext.current

    val matchedJobs = if (searchResult != null && searchResult.matchedJobIds.isNotEmpty()) {
        val idSet = searchResult.matchedJobIds.toSet()
        allPostedJobs.filter { it.id in idSet }
    } else if (searchResult == null) {
        allPostedJobs
    } else {
        emptyList()
    }

    VoiceWorkBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("job_search_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = copy.backLabel,
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = copy.jobSearchTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                DetectedLanguageBadge(label = language.nativeLabel)
            }

            // Scrollable search results & voice prompts
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Language selector pills for Hindi (hi-IN), Bhojpuri, and English (en-IN)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = lang == language
                            Surface(
                                onClick = { onSelectLanguage(lang) },
                                shape = RoundedCornerShape(50),
                                color = if (selected) NeonPurple.copy(alpha = 0.28f) else SurfaceNavy.copy(alpha = 0.9f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) NeonPink else NeonBorderGlow
                                ),
                                modifier = Modifier.testTag("job_search_lang_${lang.code}")
                            ) {
                                Text(
                                    text = lang.nativeLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // Recognized speech text card — shown prominently right at the top when speech is captured
                val displayedQuery = when {
                    isListening && partialTranscript.isNotBlank() -> partialTranscript
                    recognizedSpeechText.isNotBlank() -> recognizedSpeechText
                    lastQuery.isNotBlank() -> lastQuery
                    else -> ""
                }
                if (displayedQuery.isNotBlank()) {
                    RecognizedSpeechCard(
                        label = copy.recognizedSpeechLabel,
                        text = displayedQuery,
                        isLive = isListening,
                        actionLabel = if (!isListening && !isProcessingAi && !isTranscribingAudio) {
                            copy.searchWithRecognizedSpeechButton
                        } else {
                            null
                        },
                        onActionClick = { onQuickSampleSearch(displayedQuery) }
                    )
                }

                if (errorMessage != null) {
                    VoiceErrorBanner(
                        errorMessage = errorMessage,
                        isPermissionError = isPermissionError,
                        grantMicLabel = copy.grantMicButton,
                        openSettingsLabel = copy.openSettingsLabel,
                        onGrantMicClick = onStartListening,
                        onOpenSettingsClick = onOpenMicSettings
                    )
                }

                // Voice Search Prompt Card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SurfaceNavy.copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.25.dp,
                        Brush.linearGradient(listOf(NeonPurple.copy(alpha = 0.7f), NeonPink.copy(alpha = 0.5f)))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = copy.jobSearchPrompt,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SpeakAloudChip(
                            label = copy.listenAgain,
                            isSpeaking = isSpeaking,
                            onClick = { onSpeakText(copy.jobSearchPrompt) }
                        )
                    }
                }

                // Quick sample voice search pills (Hindi, Bhojpuri, English)
                val quickQueries = listOf(
                    "मुझे बिजली मिस्त्री का काम चाहिए",
                    "हमरा छपरा में राजमिस्त्री के काम चाहीं",
                    "गाँव के पास ड्राइवर का काम",
                    "Need plumbing work near Rampur"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickQueries.forEachIndexed { idx, sample ->
                        Surface(
                            onClick = { onQuickSampleSearch(sample) },
                            shape = RoundedCornerShape(50),
                            color = SurfaceNavyElevated,
                            border = BorderStroke(1.dp, NeonBorderGlow),
                            modifier = Modifier.testTag("job_search_sample_$idx")
                        ) {
                            Text(
                                text = sample,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                if (searchResult != null && searchResult.spokenSummary.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceNavyElevated,
                        border = BorderStroke(1.dp, NeonPink.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("job_search_ai_summary_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = searchResult.spokenSummary,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SpeakAloudChip(
                                label = copy.listenAgain,
                                isSpeaking = isSpeaking,
                                onClick = { onSpeakText(searchResult.spokenSummary) }
                            )
                        }
                    }
                }

                // Employer Posted Jobs section
                if (matchedJobs.isNotEmpty()) {
                    Text(
                        text = copy.employerPostedJobsHeading,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MintConfirmed
                    )
                    matchedJobs.forEach { job ->
                        EmployerJobCard(
                            job = job,
                            onListen = {
                                onSpeakText("${job.title}, ${job.village}, ${job.dailyWage}. ${job.description}. ${job.employerName}, ${job.contactPhone}")
                            },
                            onCall = {
                                val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                                    data = Uri.parse("tel:${job.contactPhone}")
                                }
                                runCatching { context.startActivity(dialIntent) }
                            }
                        )
                    }
                }

                // Gemini AI Job Match Suggestions
                if (searchResult != null && searchResult.aiSuggestions.isNotEmpty()) {
                    Text(
                        text = copy.aiJobMatchesHeading,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = NeonPink
                    )
                    searchResult.aiSuggestions.forEach { suggestion ->
                        AiSuggestionJobCard(
                            suggestion = suggestion,
                            onListen = {
                                onSpeakText("${suggestion.title}. ${suggestion.estimatedWage}. ${suggestion.locationNote}. ${suggestion.guidance}")
                            }
                        )
                    }
                } else if (searchResult == null && matchedJobs.isEmpty()) {
                    Text(
                        text = copy.noSearchYetHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                }
                // Inline manual text search fallback
                InlineManualInputBar(
                    hint = copy.manualInputHint,
                    sendLabel = copy.sendVoiceTextButton,
                    enabled = !isProcessingAi && !isTranscribingAudio,
                    onSubmitText = onQuickSampleSearch
                )
            }

            // Bottom Large Neon Microphone Button with Start / Stop / Retry
            LargeVoiceMicButton(
                isListening = isListening,
                isProcessing = isProcessingAi || isTranscribingAudio || isInitializingMic,
                isSpeaking = isSpeaking,
                soundLevel = soundLevel,
                recordingDurationMs = recordingDurationMs,
                bytesCaptured = bytesCaptured,
                statusText = when {
                    isInitializingMic -> copy.initializingMicLabel
                    isTranscribingAudio -> copy.transcribingAudioLabel
                    isProcessingAi -> copy.understandingVoice
                    isListening -> copy.listeningNow
                    isSpeaking -> copy.speakingGuide
                    else -> copy.voiceJobSearchButton
                },
                startListeningLabel = copy.startListeningLabel,
                stopListeningLabel = copy.stopListeningLabel,
                retryListeningLabel = copy.retryListeningLabel,
                fallbackHint = copy.typeInsteadHint,
                onStartListening = onStartListening,
                onStopListening = onStopListening,
                onRetryListening = onRetryListening,
                onFallbackClick = onFallbackClick
            )
        }
    }
}

@Composable
private fun EmployerJobCard(
    job: JobListing,
    onListen: () -> Unit,
    onCall: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceNavy.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MintConfirmed.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("employer_job_card_${job.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(SoftMintContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Work,
                            contentDescription = null,
                            tint = MintConfirmed,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = job.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = job.employerName,
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonPink
                        )
                    }
                }
                Row {
                    IconButton(onClick = onListen, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.VolumeUp,
                            contentDescription = "Listen to job",
                            tint = NeonPurple
                        )
                    }
                    IconButton(onClick = onCall, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Call employer",
                            tint = MintConfirmed
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(job.village, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CurrencyRupee, contentDescription = null, tint = MintConfirmed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(job.dailyWage, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MintConfirmed)
                }
            }

            if (job.description.isNotBlank()) {
                Text(
                    text = job.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AiSuggestionJobCard(
    suggestion: AiJobSuggestion,
    onListen: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceNavy.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, NeonBorderGlow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = NeonPink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = suggestion.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onListen, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.VolumeUp,
                        contentDescription = "Listen to job match",
                        tint = NeonPurple
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = suggestion.estimatedWage,
                    style = MaterialTheme.typography.labelLarge,
                    color = MintConfirmed
                )
                if (suggestion.locationNote.isNotBlank()) {
                    Text(
                        text = "• ${suggestion.locationNote}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (suggestion.guidance.isNotBlank()) {
                Text(
                    text = suggestion.guidance,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
