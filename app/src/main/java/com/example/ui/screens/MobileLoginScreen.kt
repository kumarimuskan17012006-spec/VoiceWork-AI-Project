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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.UserRole
import com.example.localization.LocalizedCopy
import com.example.ui.components.VoiceWorkBackground
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.MintConfirmed
import com.example.ui.theme.NeonBorderGlow
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SoftMintContainer
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.SurfaceNavyElevated

@Composable
fun MobileLoginScreen(
    copy: LocalizedCopy,
    initialRole: UserRole,
    initialName: String,
    initialPhone: String,
    initialVillage: String,
    isCloudConnected: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onBackClick: () -> Unit,
    onRoleChanged: (UserRole) -> Unit,
    onSubmitDemoRegistration: (
        role: UserRole,
        fullName: String,
        phoneNumber: String,
        village: String,
        skills: String
    ) -> Unit,
    onSwitchToVoiceRegistration: (UserRole) -> Unit,
    onConnectGoogleCloud: () -> Unit
) {
    BackHandler(onBack = onBackClick)

    var role by remember(initialRole) { mutableStateOf(initialRole) }
    var fullName by remember(initialName) { mutableStateOf(initialName) }
    var phoneNumber by remember(initialPhone) { mutableStateOf(initialPhone) }
    var village by remember(initialVillage) { mutableStateOf(initialVillage) }
    var skills by remember { mutableStateOf("") }

    val digitsOnlyPhone = phoneNumber.filter { it.isDigit() }
    val canSubmit = fullName.trim().isNotEmpty() &&
        digitsOnlyPhone.length >= 6 &&
        village.trim().isNotEmpty() &&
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
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mobile_login_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = copy.backLabel,
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column {
                    Text(
                        text = copy.mobileLoginTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = copy.mobileLoginSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Worker & Employer Login Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RoleTabChip(
                        label = copy.workerLoginTab,
                        icon = Icons.Filled.Engineering,
                        selected = role == UserRole.WORKER,
                        onClick = {
                            role = UserRole.WORKER
                            onRoleChanged(UserRole.WORKER)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("login_tab_worker")
                    )
                    RoleTabChip(
                        label = copy.employerLoginTab,
                        icon = Icons.Filled.BusinessCenter,
                        selected = role == UserRole.EMPLOYER,
                        onClick = {
                            role = UserRole.EMPLOYER
                            onRoleChanged(UserRole.EMPLOYER)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("login_tab_employer")
                    )
                }

                // Demo Mode badge (No Gmail / No paid SMS OTP)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SoftMintContainer,
                    border = BorderStroke(1.dp, MintConfirmed.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = MintConfirmed,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = copy.demoModeBadge,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }

                // Registration Form Card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SurfaceNavy.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, NeonBorderGlow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it.take(100) },
                            label = { Text(copy.nameFieldLabel) },
                            leadingIcon = {
                                Icon(Icons.Filled.Person, contentDescription = null, tint = NeonPurple)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mobile_reg_name_input")
                        )

                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { input ->
                                phoneNumber = input.filter { it.isDigit() || it == '+' || it == ' ' }.take(15)
                            },
                            label = { Text(copy.phoneFieldLabel) },
                            leadingIcon = {
                                Icon(Icons.Filled.Call, contentDescription = null, tint = NeonPink)
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mobile_reg_phone_input")
                        )

                        OutlinedTextField(
                            value = village,
                            onValueChange = { village = it.take(120) },
                            label = { Text(copy.villageFieldLabel) },
                            leadingIcon = {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = NeonPurple)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mobile_reg_village_input")
                        )

                        OutlinedTextField(
                            value = skills,
                            onValueChange = { skills = it.take(200) },
                            label = { Text(copy.skillsOptionalLabel) },
                            leadingIcon = {
                                Icon(Icons.Filled.Build, contentDescription = null, tint = NeonPink)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = neonTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mobile_reg_skills_input")
                        )
                    }
                }

                // Future optional OTP verification notice (non-blocking)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceNavyElevated.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, NeonBorderGlow.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = NeonPurple,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = copy.otpFutureNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                // Primary Demo Mobile Register CTA
                Button(
                    onClick = {
                        onSubmitDemoRegistration(
                            role,
                            fullName.trim(),
                            digitsOnlyPhone,
                            village.trim(),
                            skills.trim()
                        )
                    },
                    enabled = canSubmit,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = SurfaceNavyElevated
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("mobile_reg_submit_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (canSubmit) {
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
                                text = copy.registerDemoButton,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }

                // Voice Registration shortcut button
                OutlinedButton(
                    onClick = { onSwitchToVoiceRegistration(role) },
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.2.dp, NeonPink),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("switch_to_voice_registration_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = null,
                        tint = NeonPink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = copy.orRegisterByVoice,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Optional Firebase Cloud Sync with Google (never mandatory for workers)
                OutlinedButton(
                    onClick = onConnectGoogleCloud,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isCloudConnected) MintConfirmed else NeonBorderGlow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("optional_google_cloud_sync_button")
                ) {
                    Icon(
                        imageVector = if (isCloudConnected) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                        contentDescription = null,
                        tint = if (isCloudConnected) MintConfirmed else NeonPurple,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCloudConnected) copy.cloudSyncedLabel else copy.employerCloudLoginButton,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun RoleTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) NeonPurple.copy(alpha = 0.28f) else SurfaceNavy,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) NeonPink else NeonBorderGlow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) NeonPink else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun neonTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonPink,
    unfocusedBorderColor = NeonBorderGlow,
    focusedLabelColor = NeonPink,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedContainerColor = MidnightNavy,
    unfocusedContainerColor = MidnightNavy,
    cursorColor = NeonPink
)
