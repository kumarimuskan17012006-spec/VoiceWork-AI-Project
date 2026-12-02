package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ai.VoiceJobPostingExtraction
import com.example.localization.LocalizedCopy
import com.example.ui.components.LargeVoiceMicButton
import com.example.ui.components.RecognizedSpeechCard
import com.example.ui.components.VoiceErrorBanner
import com.example.ui.components.VoiceWorkBackground
import com.example.ui.theme.NeonBorderGlow
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.SurfaceNavyElevated

@Composable
fun PostJobScreen(
    copy: LocalizedCopy,
    defaultEmployerName: String,
    defaultVillage: String,
    defaultPhone: String,
    voiceDraft: VoiceJobPostingExtraction?,
    recognizedSpeechText: String,
    partialTranscript: String,
    isListening: Boolean,
    isInitializingMic: Boolean,
    isProcessingAi: Boolean,
    isTranscribingAudio: Boolean,
    isSpeaking: Boolean,
    soundLevel: Float,
    recordingDurationMs: Long,
    bytesCaptured: Int,
    isSaving: Boolean,
    errorMessage: String?,
    isPermissionError: Boolean,
    onBackClick: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onRetryListening: () -> Unit,
    onOpenMicSettings: () -> Unit,
    onFallbackClick: () -> Unit,
    onSubmitJob: (
        title: String,
        employerName: String,
        village: String,
        dailyWage: String,
        contactPhone: String,
        description: String
    ) -> Unit
) {
    BackHandler(onBack = onBackClick)

    var title by remember { mutableStateOf("") }
    var employerName by remember(defaultEmployerName) { mutableStateOf(defaultEmployerName) }
    var village by remember(defaultVillage) { mutableStateOf(defaultVillage) }
    var dailyWage by remember { mutableStateOf("₹650/दिन") }
    var contactPhone by remember(defaultPhone) { mutableStateOf(defaultPhone) }
    var description by remember { mutableStateOf("") }

    // Apply Gemini voice-extracted job posting fields seamlessly when spoken
    LaunchedEffect(voiceDraft) {
        if (voiceDraft != null) {
            if (voiceDraft.title.isNotBlank()) title = voiceDraft.title.take(120)
            if (voiceDraft.village.isNotBlank()) village = voiceDraft.village.take(120)
            if (voiceDraft.dailyWage.isNotBlank()) dailyWage = voiceDraft.dailyWage.take(60)
            if (voiceDraft.employerName.isNotBlank()) employerName = voiceDraft.employerName.take(100)
            if (voiceDraft.contactPhone.isNotBlank()) contactPhone = voiceDraft.contactPhone.take(15)
            if (voiceDraft.description.isNotBlank()) description = voiceDraft.description.take(300)
        }
    }

    val digitsPhone = contactPhone.filter { it.isDigit() }
    val canPost = title.trim().isNotEmpty() &&
        employerName.trim().isNotEmpty() &&
        village.trim().isNotEmpty() &&
        digitsPhone.length >= 6 &&
        !isSaving

    VoiceWorkBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("post_job_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = copy.backLabel,
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = copy.postJobTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Unified Voice Input Panel for Employer Job Posting
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SurfaceNavy.copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(listOf(NeonPurple.copy(alpha = 0.7f), NeonPink.copy(alpha = 0.6f)))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val liveSpeech = when {
                            isListening && partialTranscript.isNotBlank() -> partialTranscript
                            recognizedSpeechText.isNotBlank() -> recognizedSpeechText
                            else -> ""
                        }
                        if (liveSpeech.isNotBlank()) {
                            RecognizedSpeechCard(
                                label = copy.recognizedSpeechLabel,
                                text = liveSpeech,
                                isLive = isListening
                            )
                        }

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
                                else -> copy.postJobVoiceHint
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

                // Manual / Editable Employer Job Form Card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SurfaceNavy.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, NeonBorderGlow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(120) },
                            label = { Text(copy.jobTitleLabel) },
                            leadingIcon = { Icon(Icons.Filled.Work, contentDescription = null, tint = NeonPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_job_title_input")
                        )

                        OutlinedTextField(
                            value = employerName,
                            onValueChange = { employerName = it.take(100) },
                            label = { Text(copy.nameFieldLabel) },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = NeonPink) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_job_employer_input")
                        )

                        OutlinedTextField(
                            value = village,
                            onValueChange = { village = it.take(120) },
                            label = { Text(copy.villageFieldLabel) },
                            leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, tint = NeonPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_job_village_input")
                        )

                        OutlinedTextField(
                            value = dailyWage,
                            onValueChange = { dailyWage = it.take(60) },
                            label = { Text(copy.dailyWageLabel) },
                            leadingIcon = { Icon(Icons.Filled.CurrencyRupee, contentDescription = null, tint = NeonPink) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_job_wage_input")
                        )

                        OutlinedTextField(
                            value = contactPhone,
                            onValueChange = { contactPhone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(15) },
                            label = { Text(copy.phoneFieldLabel) },
                            leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null, tint = NeonPurple) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_job_phone_input")
                        )

                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it.take(300) },
                            label = { Text(copy.jobDescLabel) },
                            leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null, tint = NeonPink) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_job_desc_input")
                        )
                    }
                }

                Button(
                    onClick = {
                        onSubmitJob(
                            title.trim(),
                            employerName.trim(),
                            village.trim(),
                            dailyWage.trim(),
                            digitsPhone,
                            description.trim().ifBlank { title.trim() }
                        )
                    },
                    enabled = canPost,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = SurfaceNavyElevated
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("post_job_submit_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (canPost) {
                                    Brush.horizontalGradient(listOf(NeonPurple, NeonPink))
                                } else {
                                    Brush.horizontalGradient(listOf(SurfaceNavyElevated, SurfaceNavyElevated))
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Text(
                                text = copy.publishJobButton,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
