package com.eagle.familycall.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.eagle.familycall.model.ProfileLoadState
import com.eagle.familycall.ui.components.EagleBrandLogo
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.theme.*
import com.eagle.familycall.ui.viewmodel.EagleViewModel
import com.example.BuildConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: EagleViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.appSettings.collectAsState()
    val profileState by viewModel.profileState.collectAsState()
    val user = (profileState as? ProfileLoadState.Ready)?.user
    val context = LocalContext.current

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var notifGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        result[Manifest.permission.RECORD_AUDIO]?.let { micGranted = it }
        result[Manifest.permission.CAMERA]?.let { cameraGranted = it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            result[Manifest.permission.POST_NOTIFICATIONS]?.let { notifGranted = it }
        }
    }

    Scaffold(
        containerColor = SoftMistBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = EagleNavy)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Account Summary
            SettingsSectionTitle("Account")
            LiquidGlassCard(cornerRadius = 22.dp, glassIntensity = settings.glassSurfaceIntensity) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(user?.name?.ifBlank { user.email } ?: "Signed In", style = MaterialTheme.typography.titleMedium, color = EagleNavy, fontWeight = FontWeight.Bold)
                    Text("Family ID: ${user?.eagleId ?: "—"}", style = MaterialTheme.typography.bodyMedium, color = ElectricBlue)
                    Text("${user?.email ?: ""} • ${user?.location ?: ""}", style = MaterialTheme.typography.bodySmall, color = SlateGray)
                }
            }

            // Privacy & Presence
            SettingsSectionTitle("Privacy")
            LiquidGlassCard(cornerRadius = 22.dp, glassIntensity = settings.glassSurfaceIntensity) {
                SettingsToggleRow(
                    title = "Show Online Status",
                    subtitle = "Allow family contacts to see when you are active",
                    checked = settings.showOnlineStatus,
                    onCheckedChange = { viewModel.setShowOnlineStatus(it) }
                )
            }

            // Notifications
            SettingsSectionTitle("Notifications")
            LiquidGlassCard(cornerRadius = 22.dp, glassIntensity = settings.glassSurfaceIntensity) {
                Column {
                    SettingsToggleRow(
                        title = "Incoming Call Alerts",
                        subtitle = "Show high-priority ring notifications for calls",
                        checked = settings.incomingCallNotifications,
                        onCheckedChange = { viewModel.setIncomingCallNotifications(it) }
                    )
                    HorizontalDivider(color = GlassBorderSilver, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsToggleRow(
                        title = "Ring Vibration",
                        subtitle = "Vibrate on incoming family calls",
                        checked = settings.callVibration,
                        onCheckedChange = { viewModel.setCallVibration(it) }
                    )
                }
            }

            // Audio & Video Settings
            SettingsSectionTitle("Audio & Video")
            LiquidGlassCard(cornerRadius = 22.dp, glassIntensity = settings.glassSurfaceIntensity) {
                Column {
                    SettingsToggleRow(
                        title = "Speakerphone Default (Voice)",
                        subtitle = "Start voice calls on loudspeaker automatically",
                        checked = settings.defaultSpeakerForAudio,
                        onCheckedChange = { viewModel.setDefaultSpeakerForAudio(it) }
                    )
                    HorizontalDivider(color = GlassBorderSilver, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsToggleRow(
                        title = "Low-Data Audio Saver",
                        subtitle = "Optimize bandwidth on weak mobile connections",
                        checked = settings.lowDataAudioMode,
                        onCheckedChange = { viewModel.setLowDataAudioMode(it) }
                    )
                    HorizontalDivider(color = GlassBorderSilver, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsToggleRow(
                        title = "HD Video Calling (720p)",
                        subtitle = "Disable for 480p smoother video on slower networks",
                        checked = settings.hdVideoEnabled,
                        onCheckedChange = { viewModel.setHdVideoEnabled(it) }
                    )
                }
            }

            // Appearance
            SettingsSectionTitle("Appearance")
            LiquidGlassCard(cornerRadius = 22.dp, glassIntensity = settings.glassSurfaceIntensity) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Liquid Glass Depth", style = MaterialTheme.typography.titleMedium, color = EagleNavy, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Subtle", "Balanced", "Rich").forEach { mode ->
                            FilterChip(
                                selected = settings.glassSurfaceIntensity == mode,
                                onClick = { viewModel.setGlassIntensity(mode) },
                                label = { Text(mode) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlueSoft,
                                    selectedLabelColor = ElectricBlue
                                )
                            )
                        }
                    }
                }
            }

            // Permissions Status
            SettingsSectionTitle("Permissions")
            LiquidGlassCard(cornerRadius = 22.dp, glassIntensity = settings.glassSurfaceIntensity) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionRow("Microphone", micGranted)
                    PermissionRow("Camera", cameraGranted)
                    PermissionRow("Notifications", notifGranted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val perms = mutableListOf(
                                    Manifest.permission.RECORD_AUDIO,
                                    Manifest.permission.CAMERA
                                )
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    perms.add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                permLauncher.launch(perms.toTypedArray())
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Request Permissions")
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("App Settings")
                        }
                    }
                }
            }

            // About
            SettingsSectionTitle("About Eagle Family Call")
            LiquidGlassCard(cornerRadius = 22.dp, glassIntensity = settings.glassSurfaceIntensity) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EagleBrandLogo(size = 52.dp)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Eagle Family Call",
                            style = MaterialTheme.typography.titleMedium,
                            color = EagleNavy,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} • Ad-Free Private Calling",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateGray
                        )
                        Text(
                            text = "Built for family across Qatar & Bangladesh",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricBlue
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = SlateGray,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = EagleNavy, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateGray)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = ElectricBlue
            )
        )
    }
}

@Composable
private fun PermissionRow(name: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, style = MaterialTheme.typography.bodyMedium, color = EagleNavy)
        Surface(
            shape = RoundedCornerShape(50),
            color = if (granted) EmeraldSoft else AmberSoft
        ) {
            Text(
                text = if (granted) "Granted" else "Needed",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) EmeraldGreen else AmberGold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}
