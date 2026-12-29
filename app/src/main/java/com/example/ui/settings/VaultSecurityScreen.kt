package com.example.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.i18n.LocalizationProvider
import com.example.core.i18n.LocalizedStrings
import com.example.core.security.BiometricHelper
import com.example.data.local.OfflineCacheSnapshot
import com.example.data.model.LauncherLayout
import com.example.data.model.UserProfile
import com.example.hardware.CameraGestureTelemetry
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarn

@Composable
fun VaultSecurityScreen(
    profile: UserProfile,
    layouts: List<LauncherLayout>,
    offlineSnapshot: OfflineCacheSnapshot,
    cameraTelemetry: CameraGestureTelemetry,
    isOnline: Boolean,
    strings: LocalizedStrings,
    onBackupNow: () -> Unit,
    onSelectLayout: (String) -> Unit,
    onDeleteLayout: (String) -> Unit,
    onSaveVaultNote: (String) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onConfigureMfaPin: (String) -> Unit,
    onDisableMfaPin: () -> Unit,
    onLockVaultNow: () -> Unit,
    onToggleVoice: (Boolean) -> Unit,
    onToggleCameraGesture: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onReplayOnboarding: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var vaultNoteInput by remember(offlineSnapshot.decryptedVaultNote) {
        mutableStateOf(offlineSnapshot.decryptedVaultNote)
    }
    var mfaPinInput by remember { mutableStateOf("") }
    val biometricSupported = remember(context) { BiometricHelper.canAuthenticate(context) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleCameraGesture(true)
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "AES-256-GCM • MFA • CLOUD BACKUPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = strings.vaultTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // 1. Encrypted Cloud Sync & Offline Cache Card
        item {
            VaultCard(icon = Icons.Rounded.CloudUpload, title = "Cloud Sync & Offline Cache") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOnline) "Firestore Real-Time Sync Active" else strings.offlineCached,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isOnline) StatusSuccess else StatusWarn
                    )
                    Text(
                        text = "${layouts.size} backups",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "Keystore Fingerprint: ${profile.encryptionKeyFingerprint.ifBlank { "aes256_hardware" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onBackupNow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cloud_backup_now_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.cloudBackupNow)
                }

                layouts.forEach { saved ->
                    val isActive = saved.id == profile.activeLayoutId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isActive) 0.85f else 0.4f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${saved.name} (v${saved.version})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${saved.gridColumns}x${saved.gridRows} • ${saved.deviceOrigin}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { onSelectLayout(saved.id) },
                                enabled = !isActive,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(if (isActive) "Active" else "Restore")
                            }
                            if (layouts.size > 1) {
                                IconButton(onClick = { onDeleteLayout(saved.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete layout backup",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. AES-256-GCM Encrypted Private Vault Note
        item {
            VaultCard(icon = Icons.Rounded.EnhancedEncryption, title = "Hardware-Encrypted Vault Note") {
                OutlinedTextField(
                    value = vaultNoteInput,
                    onValueChange = { vaultNoteInput = it },
                    label = { Text("Private Note (displayed on Vault Note widget)") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypted_vault_note_input")
                )
                Button(
                    onClick = { onSaveVaultNote(vaultNoteInput) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypt_vault_note_button")
                ) {
                    Text("Encrypt with AES-256-GCM & Sync")
                }
                if (offlineSnapshot.encryptedVaultPreview.isNotBlank()) {
                    Text(
                        text = "Ciphertext stored: ${offlineSnapshot.encryptedVaultPreview.take(64)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // 3. Multi-Factor Authentication & Biometric Login
        item {
            VaultCard(icon = Icons.Rounded.Fingerprint, title = "MFA & Biometric Protection") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.biometricLock, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (biometricSupported) "Hardware BiometricPrompt ready" else "Set screen lock in Android Settings to enable",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = profile.biometricEnabled,
                        onCheckedChange = onToggleBiometric,
                        modifier = Modifier.testTag("biometric_toggle")
                    )
                }

                if (profile.mfaEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "6-Digit MFA PIN Active (Salted SHA-256)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusSuccess
                        )
                        OutlinedButton(onClick = onDisableMfaPin, shape = RoundedCornerShape(10.dp)) {
                            Text("Disable")
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = mfaPinInput,
                        onValueChange = { next ->
                            if (next.length <= 6 && next.all { it.isDigit() }) mfaPinInput = next
                        },
                        label = { Text(strings.mfaPinLabel) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_mfa_pin_input")
                    )
                    Button(
                        onClick = {
                            onConfigureMfaPin(mfaPinInput)
                            mfaPinInput = ""
                        },
                        enabled = mfaPinInput.length == 6,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("activate_mfa_pin_button")
                    ) {
                        Text("Enable 6-Digit MFA PIN")
                    }
                }

                if (profile.mfaEnabled || profile.biometricEnabled) {
                    OutlinedButton(
                        onClick = onLockVaultNow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lock_vault_now_button")
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Test Vault Lock Now")
                    }
                }
            }
        }

        // 4. Voice Control & CameraX Gesture Controls
        item {
            VaultCard(icon = Icons.Rounded.Videocam, title = "Voice & Camera Gestures") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(strings.voiceControl, style = MaterialTheme.typography.titleMedium)
                            Text("On-device Android SpeechRecognizer", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Switch(
                        checked = profile.voiceControlEnabled,
                        onCheckedChange = onToggleVoice
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text(strings.cameraGestures, style = MaterialTheme.typography.titleMedium)
                            Text("On-device CameraX optical air-wave", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Switch(
                        checked = profile.cameraGestureEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) onToggleCameraGesture(true)
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            } else {
                                onToggleCameraGesture(false)
                            }
                        },
                        modifier = Modifier.testTag("camera_gesture_toggle")
                    )
                }

                if (profile.cameraGestureEnabled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Sensor Status: ${cameraTelemetry.lastGesture} • Luma ${cameraTelemetry.meanLuminance.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            LinearProgressIndicator(
                                progress = { (cameraTelemetry.motionEnergy / 60f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                            )
                            Text(
                                text = "Wave left/right in front of camera to switch layouts, or briefly cover camera for voice control.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 5. Localization & System Integration
        item {
            VaultCard(icon = Icons.Rounded.Language, title = "${strings.languageSetting} & System") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LocalizationProvider.supportedLanguages.forEach { (code, label) ->
                        FilterChip(
                            selected = profile.languageCode == code,
                            onClick = { onSelectLanguage(code) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("language_chip_$code")
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.setDefaultLauncher)
                }

                OutlinedButton(
                    onClick = onReplayOnboarding,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.replayOnboarding)
                }

                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.signOut, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun VaultCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}
