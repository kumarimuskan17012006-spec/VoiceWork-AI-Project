package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.RegistrationStep
import com.example.localization.LocalizedCopy
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonBorderGlow
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.SurfaceNavyElevated

@Composable
fun VoiceWorkBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepObsidian, MidnightNavy, DeepObsidian)
                )
            )
            .drawBehind {
                // Top-left subtle neon purple ambient orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonPurple.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.12f, size.height * 0.08f)
                )
                // Bottom-right subtle neon pink ambient orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonPink.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.88f),
                        radius = size.width * 0.75f
                    ),
                    radius = size.width * 0.75f,
                    center = Offset(size.width * 0.88f, size.height * 0.88f)
                )
            }
    ) {
        content()
    }
}

fun iconForStep(step: RegistrationStep): ImageVector = when (step) {
    RegistrationStep.NAME -> Icons.Filled.Person
    RegistrationStep.VILLAGE -> Icons.Filled.LocationOn
    RegistrationStep.PHONE -> Icons.Filled.Call
    RegistrationStep.SKILLS -> Icons.Filled.Build
    RegistrationStep.AVAILABILITY -> Icons.Filled.Schedule
}

@Composable
fun DetectedLanguageBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = SurfaceNavyElevated.copy(alpha = 0.92f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(NeonPurple.copy(alpha = 0.75f), NeonPink.copy(alpha = 0.75f))
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = NeonPink,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun SpeakAloudChip(
    label: String,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.testTag("speak_aloud_button"),
        shape = RoundedCornerShape(50),
        color = if (isSpeaking) NeonPurple.copy(alpha = 0.25f) else SurfaceNavyElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSpeaking) NeonPink else NeonBorderGlow
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.VolumeUp,
                contentDescription = label,
                tint = if (isSpeaking) NeonPink else NeonPurple,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun RecognizedSpeechCard(
    label: String,
    text: String,
    isLive: Boolean,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfaceNavyElevated,
        border = BorderStroke(
            width = 1.25.dp,
            brush = Brush.horizontalGradient(listOf(NeonPurple, NeonPink))
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("recognized_speech_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = if (isLive) NeonPink else NeonPurple,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isLive) NeonPink else NeonPurple
                )
            }

            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("recognized_speech_text")
            )

            if (actionLabel != null && onActionClick != null) {
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("search_with_recognized_speech_button")
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceErrorBanner(
    errorMessage: String,
    isPermissionError: Boolean,
    grantMicLabel: String,
    openSettingsLabel: String,
    onGrantMicClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_error_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center
            )
            if (isPermissionError) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onGrantMicClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonPurple,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("grant_mic_permission_button")
                    ) {
                        Text(
                            text = grantMicLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Surface(
                        onClick = onOpenSettingsClick,
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceNavyElevated,
                        border = BorderStroke(1.dp, NeonBorderGlow),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_mic_settings_button")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(
                                text = openSettingsLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InlineManualInputBar(
    hint: String,
    sendLabel: String,
    enabled: Boolean = true,
    onSubmitText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var manualText by remember { mutableStateOf("") }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_manual_input_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = manualText,
            onValueChange = { manualText = it },
            placeholder = {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            singleLine = true,
            enabled = enabled,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeonPink,
                unfocusedBorderColor = NeonBorderGlow,
                focusedContainerColor = MidnightNavy,
                unfocusedContainerColor = MidnightNavy
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("inline_manual_text_field")
        )
        Button(
            onClick = {
                val trimmed = manualText.trim()
                if (trimmed.isNotEmpty()) {
                    onSubmitText(trimmed)
                    manualText = ""
                }
            },
            enabled = enabled && manualText.isNotBlank(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NeonPurple,
                contentColor = Color.White
            ),
            modifier = Modifier
                .height(52.dp)
                .testTag("inline_manual_send_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = sendLabel,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun LargeVoiceMicButton(
    isListening: Boolean,
    isProcessing: Boolean,
    isSpeaking: Boolean,
    soundLevel: Float,
    statusText: String,
    startListeningLabel: String,
    stopListeningLabel: String,
    retryListeningLabel: String,
    fallbackHint: String,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onRetryListening: () -> Unit,
    onFallbackClick: () -> Unit,
    recordingDurationMs: Long = 0L,
    bytesCaptured: Int = 0,
    modifier: Modifier = Modifier
) {
    // Strictly reactive to real microphone RMS sound level — ZERO fake idle animations
    val realAudioScale by animateFloatAsState(
        targetValue = if (isListening) 1.0f + (soundLevel.coerceIn(0f, 1f) * 0.25f) else 1f,
        animationSpec = tween(90),
        label = "realAudioScale"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium,
            color = when {
                isListening -> NeonPink
                isProcessing -> NeonPurple
                isSpeaking -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.onSurface
            },
            textAlign = TextAlign.Center
        )

        if (isListening) {
            Spacer(modifier = Modifier.height(6.dp))
            val secs = (recordingDurationMs / 1000L).toInt()
            val tenths = ((recordingDurationMs % 1000L) / 100L).toInt()
            val kb = bytesCaptured / 1024
            val levelPct = (soundLevel.coerceIn(0f, 1f) * 100).toInt()
            Text(
                text = "REC ${secs}.${tenths}s • ${kb} KB • Mic ${levelPct}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (levelPct > 0) Color(0xFF34D399) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("live_audio_metrics_text")
            )
            Spacer(modifier = Modifier.height(6.dp))
            // Real RMS audio bar (0% width when silent, grows strictly from live PCM samples)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceNavyElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(soundLevel.coerceIn(0.02f, 1f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(NeonPurple, NeonPink)))
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(110.dp)
        ) {
            if (isListening) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .scale(realAudioScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(NeonPink.copy(alpha = 0.36f), Color.Transparent)
                            )
                        )
                )
            }

            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (isListening) 2.5.dp else 1.5.dp,
                        brush = Brush.linearGradient(
                            colors = if (isListening) listOf(NeonPink, NeonPurple) else listOf(
                                NeonPurple.copy(alpha = 0.7f),
                                NeonPink.copy(alpha = 0.7f)
                            )
                        ),
                        shape = CircleShape
                    )
            )

            // Main interactive microphone button (80.dp > 48.dp touch target)
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = if (isListening) {
                                listOf(NeonPink, Color(0xFFD946EF))
                            } else {
                                listOf(NeonPurple, NeonPink)
                            }
                        )
                    )
                    .clickable(enabled = !isProcessing) {
                        if (isListening) onStopListening() else onStartListening()
                    }
                    .testTag("large_voice_mic_button"),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isProcessing -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = Color.White,
                            strokeWidth = 3.dp
                        )
                    }
                    isListening -> {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = stopListeningLabel,
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = startListeningLabel,
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Explicit Start / Stop AND Retry action buttons (48.dp+ touch targets)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { if (isListening) onStopListening() else onStartListening() },
                enabled = !isProcessing,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListening) NeonPink else NeonPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(if (isListening) "stop_listening_button" else "start_listening_button")
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isListening) stopListeningLabel else startListeningLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }

            OutlinedButton(
                onClick = onRetryListening,
                enabled = !isProcessing,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, NeonBorderGlow),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("retry_listening_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = retryListeningLabel,
                    tint = NeonPurple,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = retryListeningLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        TextButton(
            onClick = onFallbackClick,
            modifier = Modifier.testTag("voice_fallback_trigger")
        ) {
            Icon(
                imageVector = Icons.Filled.Keyboard,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = fallbackHint,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceFallbackInputSheet(
    copy: LocalizedCopy,
    samplePhrases: List<String>,
    onDismiss: () -> Unit,
    onSubmitUtterance: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var textValue by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceNavy,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = copy.voiceInputSheetTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (samplePhrases.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    samplePhrases.forEachIndexed { idx, phrase ->
                        Surface(
                            onClick = { onSubmitUtterance(phrase) },
                            shape = RoundedCornerShape(16.dp),
                            color = SurfaceNavyElevated,
                            border = BorderStroke(1.dp, NeonBorderGlow),
                            modifier = Modifier.testTag("sample_phrase_chip_$idx")
                        ) {
                            Text(
                                text = phrase,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            OutlinedTextField(
                value = textValue,
                onValueChange = { textValue = it },
                placeholder = { Text(copy.voiceInputFieldHint) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonPink,
                    unfocusedBorderColor = NeonBorderGlow,
                    focusedContainerColor = MidnightNavy,
                    unfocusedContainerColor = MidnightNavy
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_fallback_input_field")
            )

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    val trimmed = textValue.trim()
                    if (trimmed.isNotEmpty()) {
                        onSubmitUtterance(trimmed)
                    }
                },
                enabled = textValue.isNotBlank(),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("voice_fallback_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = copy.sendVoiceTextButton,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
