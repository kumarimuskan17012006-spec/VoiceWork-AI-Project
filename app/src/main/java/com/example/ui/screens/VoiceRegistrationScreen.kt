package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DraftVoiceProfile
import com.example.data.RegistrationStep
import com.example.data.UserRole
import com.example.localization.AppLanguage
import com.example.localization.LocalizedCopy
import com.example.ui.components.DetectedLanguageBadge
import com.example.ui.components.LargeVoiceMicButton
import com.example.ui.components.RecognizedSpeechCard
import com.example.ui.components.SpeakAloudChip
import com.example.ui.components.VoiceErrorBanner
import com.example.ui.components.VoiceWorkBackground
import com.example.ui.components.iconForStep
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.MintConfirmed
import com.example.ui.theme.NeonBorderGlow
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SoftMintContainer
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.SurfaceNavyElevated

@Composable
fun VoiceRegistrationScreen(
    copy: LocalizedCopy,
    language: AppLanguage,
    role: UserRole,
    currentStep: RegistrationStep,
    draftProfile: DraftVoiceProfile,
    isListening: Boolean,
    isInitializingMic: Boolean,
    isProcessingAi: Boolean,
    isTranscribingAudio: Boolean,
    isSpeaking: Boolean,
    soundLevel: Float,
    recordingDurationMs: Long,
    bytesCaptured: Int,
    partialTranscript: String,
    lastSpokenTranscript: String,
    currentStepInputText: String,
    stepSuccessMessage: String?,
    assistantMessage: String,
    errorMessage: String?,
    isPermissionError: Boolean,
    onBackClick: () -> Unit,
    onReplayQuestion: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onRetryListening: () -> Unit,
    onStepInputChanged: (String) -> Unit,
    onManualSubmit: (String) -> Unit,
    onOpenMicSettings: () -> Unit,
    onFallbackClick: () -> Unit
) {
    BackHandler(onBack = onBackClick)

    val totalSteps = RegistrationStep.entries.size
    val currentStepNumber = currentStep.index + 1
    val questionText = copy.stepQuestion(currentStep, role)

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
            // Top Navigation & Step Progress
            Column(modifier = Modifier.fillMaxWidth()) {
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
                                .testTag("registration_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = copy.backLabel,
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Column {
                            Text(
                                text = copy.registrationTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = copy.stepProgressTemplate(currentStepNumber, totalSteps),
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonPink
                            )
                        }
                    }

                    DetectedLanguageBadge(label = language.nativeLabel)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Neon segmented step progress bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RegistrationStep.entries.forEach { step ->
                        val filled = draftProfile.valueFor(step).isNotBlank()
                        val isCurrent = step == currentStep
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    when {
                                        isCurrent -> Brush.horizontalGradient(listOf(NeonPurple, NeonPink))
                                        filled -> Brush.horizontalGradient(listOf(MintConfirmed, MintConfirmed))
                                        else -> Brush.horizontalGradient(listOf(SurfaceNavyElevated, SurfaceNavyElevated))
                                    }
                                )
                        )
                    }
                }
            }

            // Center Question & Live Transcript Area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Main Question Focus Card
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = SurfaceNavy.copy(alpha = 0.94f),
                    border = BorderStroke(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(NeonPurple.copy(alpha = 0.8f), NeonPink.copy(alpha = 0.6f))
                        )
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(NeonPurple, NeonPink))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForStep(currentStep),
                                contentDescription = copy.stepLabel(currentStep),
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = copy.stepLabel(currentStep),
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonPink
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = questionText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        SpeakAloudChip(
                            label = copy.listenAgain,
                            isSpeaking = isSpeaking,
                            onClick = onReplayQuestion
                        )
                    }
                }

                // Explicit Loading / Transcribing feedback state
                if (isTranscribingAudio || isProcessingAi) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceNavyElevated,
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("registration_loading_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = NeonPink,
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = if (isTranscribingAudio) copy.transcribingAudioLabel else copy.understandingVoice,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Explicit Success state showing captured name / previous field confirmation
                if (!stepSuccessMessage.isNullOrBlank() && errorMessage == null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SoftMintContainer,
                        border = BorderStroke(1.dp, MintConfirmed.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("registration_success_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MintConfirmed,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stepSuccessMessage,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }

                // Live recognized speech card
                val displayedSpoken = when {
                    isListening && partialTranscript.isNotBlank() -> partialTranscript
                    lastSpokenTranscript.isNotBlank() -> lastSpokenTranscript
                    else -> ""
                }

                if (displayedSpoken.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    RecognizedSpeechCard(
                        label = copy.recognizedSpeechLabel,
                        text = displayedSpoken,
                        isLive = isListening
                    )
                }

                if (assistantMessage.isNotBlank() && assistantMessage != questionText) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceNavyElevated.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, NeonBorderGlow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = assistantMessage,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(16.dp)
                                .testTag("registration_assistant_message")
                        )
                    }
                }

                // Error feedback banner (handles permission & unsupported states clearly)
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    VoiceErrorBanner(
                        errorMessage = errorMessage,
                        isPermissionError = isPermissionError,
                        grantMicLabel = copy.grantMicButton,
                        openSettingsLabel = copy.openSettingsLabel,
                        onGrantMicClick = onStartListening,
                        onOpenSettingsClick = onOpenMicSettings
                    )
                }

                // Captured fields summary strip
                val filledSteps = RegistrationStep.entries.filter {
                    draftProfile.valueFor(it).isNotBlank()
                }
                if (filledSteps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filledSteps.forEach { step ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SoftMintContainer,
                                border = BorderStroke(1.dp, MintConfirmed.copy(alpha = 0.5f)),
                                modifier = Modifier.testTag("captured_chip_${step.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MintConfirmed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${copy.stepLabel(step)}: ${draftProfile.valueFor(step)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Active step input field (e.g., Full Name) synced automatically with speech recognition & editable anytime
                Spacer(modifier = Modifier.height(14.dp))
                val displayedFieldValue = if (isListening && partialTranscript.isNotBlank()) {
                    partialTranscript
                } else {
                    currentStepInputText
                }
                val isInputEnabled = !isProcessingAi && !isTranscribingAudio
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("registration_step_input_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = displayedFieldValue,
                        onValueChange = onStepInputChanged,
                        label = {
                            Text(
                                text = copy.stepLabel(currentStep),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        placeholder = {
                            Text(
                                text = copy.manualInputHint,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        singleLine = true,
                        enabled = isInputEnabled,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonPink,
                            unfocusedBorderColor = NeonBorderGlow,
                            focusedLabelColor = NeonPink,
                            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            focusedContainerColor = MidnightNavy,
                            unfocusedContainerColor = MidnightNavy
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("registration_step_input_field")
                    )
                    Button(
                        onClick = {
                            val trimmed = displayedFieldValue.trim()
                            if (trimmed.isNotEmpty()) {
                                onManualSubmit(trimmed)
                            }
                        },
                        enabled = isInputEnabled && displayedFieldValue.isNotBlank(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonPurple,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("registration_step_submit_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = copy.sendVoiceTextButton,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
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
                    else -> copy.tapMicToStart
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
