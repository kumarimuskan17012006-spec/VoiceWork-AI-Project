package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DemoSession
import com.example.localization.AppLanguage
import com.example.localization.LocalizedCopy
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
fun WelcomeScreen(
    copy: LocalizedCopy,
    activeLanguage: AppLanguage,
    activeSession: DemoSession?,
    savedProfileCount: Int,
    isCloudConnected: Boolean,
    isListening: Boolean,
    isInitializingMic: Boolean,
    isProcessingAi: Boolean,
    isTranscribingAudio: Boolean,
    isSpeaking: Boolean,
    soundLevel: Float,
    recordingDurationMs: Long,
    bytesCaptured: Int,
    partialTranscript: String,
    recognizedSpeechText: String,
    errorMessage: String?,
    isPermissionError: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSpeakWelcome: () -> Unit,
    onWorkerLoginClick: () -> Unit,
    onEmployerLoginClick: () -> Unit,
    onVoiceJobSearchClick: () -> Unit,
    onPostJobClick: () -> Unit,
    onOpenSavedProfiles: () -> Unit,
    onCloudSyncClick: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onRetryListening: () -> Unit,
    onOpenMicSettings: () -> Unit,
    onFallbackClick: () -> Unit
) {
    VoiceWorkBackground {
        Image(
            painter = painterResource(id = R.drawable.img_voice_wave_hero_1796178543160),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.28f,
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Brand Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(listOf(NeonPurple, NeonPink)),
                                shape = CircleShape
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_voicework_icon_1796178542613),
                            contentDescription = "VoiceWork AI Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = copy.brandTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onOpenSavedProfiles,
                        shape = RoundedCornerShape(50),
                        color = SurfaceNavyElevated,
                        border = BorderStroke(1.dp, NeonBorderGlow),
                        modifier = Modifier.testTag("saved_profiles_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Badge,
                                contentDescription = copy.savedProfilesButton,
                                tint = NeonPurple,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (savedProfileCount > 0) {
                                    "${copy.savedProfilesButton} ($savedProfileCount)"
                                } else {
                                    copy.savedProfilesButton
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Optional Firebase Cloud Sync Pill (non-blocking)
                    Surface(
                        onClick = onCloudSyncClick,
                        shape = RoundedCornerShape(50),
                        color = if (isCloudConnected) SoftMintContainer else SurfaceNavyElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isCloudConnected) MintConfirmed else NeonBorderGlow
                        ),
                        modifier = Modifier.testTag("cloud_sync_header_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isCloudConnected) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                                contentDescription = if (isCloudConnected) copy.cloudSyncedLabel else copy.cloudSyncButton,
                                tint = if (isCloudConnected) MintConfirmed else NeonPink,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Middle Scrollable Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Active Language Selector Pills (Hindi, Bhojpuri, English — also auto-updated by voice)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = lang == activeLanguage
                        Surface(
                            onClick = { onSelectLanguage(lang) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) NeonPurple.copy(alpha = 0.28f) else SurfaceNavy.copy(alpha = 0.9f),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) NeonPink else NeonBorderGlow
                            ),
                            modifier = Modifier.testTag("lang_chip_${lang.code}")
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

                // Active Worker/Employer Demo Session OR No-Gmail Required badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SoftMintContainer.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, MintConfirmed.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (activeSession != null) Icons.Filled.PhoneAndroid else Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = MintConfirmed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (activeSession != null) {
                                "${activeSession.fullName} • ${activeSession.village} (${copy.roleDisplay(activeSession.role)})"
                            } else {
                                copy.noGmailRequiredChip
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }

                // Welcome Headline & Audio Replay
                Text(
                    text = copy.welcomeHeadline,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = copy.welcomeSubtext,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                SpeakAloudChip(
                    label = copy.listenAgain,
                    isSpeaking = isSpeaking,
                    onClick = onSpeakWelcome
                )

                val shownSpeech = when {
                    isListening && partialTranscript.isNotBlank() -> partialTranscript
                    recognizedSpeechText.isNotBlank() -> recognizedSpeechText
                    else -> ""
                }
                if (shownSpeech.isNotBlank()) {
                    RecognizedSpeechCard(
                        label = copy.recognizedSpeechLabel,
                        text = shownSpeech,
                        isLive = isListening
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

                // Prominent Voice Job Search Banner Card
                Surface(
                    onClick = onVoiceJobSearchClick,
                    shape = RoundedCornerShape(24.dp),
                    color = SurfaceNavy.copy(alpha = 0.96f),
                    border = BorderStroke(
                        1.5.dp,
                        Brush.horizontalGradient(listOf(NeonPink, NeonPurple))
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_job_search_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(NeonPink, NeonPurple))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = copy.voiceJobSearchButton,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = copy.voiceJobSearchButton,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = copy.voiceJobSearchSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Worker Login & Employer Login Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RoleActionCard(
                        title = copy.workerTitle,
                        subtitle = copy.workerSubtitle,
                        icon = Icons.Filled.Engineering,
                        accentStart = NeonPurple,
                        accentEnd = Color(0xFF6366F1),
                        onClick = onWorkerLoginClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("worker_option_card")
                    )

                    RoleActionCard(
                        title = copy.employerTitle,
                        subtitle = copy.employerSubtitle,
                        icon = Icons.Filled.BusinessCenter,
                        accentStart = NeonPink,
                        accentEnd = NeonPurple,
                        onClick = onEmployerLoginClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("employer_option_card")
                    )
                }

                // Quick Employer Post Job Action
                Surface(
                    onClick = onPostJobClick,
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceNavyElevated.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, NeonBorderGlow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("post_job_quick_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddCircleOutline,
                            contentDescription = copy.postJobButton,
                            tint = NeonPink,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = copy.postJobButton,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Bottom Large Voice Microphone Button with Start / Stop / Retry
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

@Composable
private fun RoleActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentStart: Color,
    accentEnd: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = SurfaceNavy.copy(alpha = 0.94f),
        border = BorderStroke(
            width = 1.25.dp,
            brush = Brush.linearGradient(
                listOf(accentStart.copy(alpha = 0.7f), accentEnd.copy(alpha = 0.35f))
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(accentStart, accentEnd))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
