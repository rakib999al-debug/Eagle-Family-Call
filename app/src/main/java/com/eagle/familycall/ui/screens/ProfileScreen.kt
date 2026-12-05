package com.eagle.familycall.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.model.ProfileLoadState
import com.eagle.familycall.ui.components.*
import com.eagle.familycall.ui.theme.*
import com.eagle.familycall.ui.viewmodel.EagleViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    viewModel: EagleViewModel,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val profileState by viewModel.profileState.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    val user = (profileState as? ProfileLoadState.Ready)?.user
    val isAdmin = FamilyRepository.isAdminUser(user)

    var showEditDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadAvatarFromUri(uri) { result ->
                if (result.isSuccess) {
                    onShowMessage("Profile photo updated")
                } else {
                    onShowMessage(result.exceptionOrNull()?.localizedMessage ?: "Photo update failed")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PureWhite, SoftMistBackground)))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Profile",
            style = MaterialTheme.typography.displaySmall,
            color = EagleNavy,
            fontWeight = FontWeight.Bold
        )

        // Hero Profile Card
        LiquidGlassCard(
            cornerRadius = 26.dp,
            glassIntensity = settings.glassSurfaceIntensity
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    UserAvatar(
                        name = user?.name ?: "Eagle",
                        avatarBase64 = user?.avatarBase64 ?: "",
                        size = 88.dp,
                        isOnline = user?.online
                    )
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(ElectricBlue)
                            .testTag("edit_avatar_button")
                    ) {
                        Icon(
                            Icons.Outlined.PhotoCamera,
                            contentDescription = "Change Profile Photo",
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = user?.name?.ifBlank { user.email } ?: "Loading...",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EagleNavy,
                    fontWeight = FontWeight.Bold
                )
                user?.bio?.takeIf { it.isNotBlank() }?.let { bioText ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = bioText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateGray
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LocationPill(location = user?.location ?: "Qatar")
                    if (isAdmin) {
                        Surface(shape = RoundedCornerShape(50), color = ElectricBlueSoft) {
                            Text(
                                text = "Administrator",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricBlue,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { showEditDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("edit_profile_button")
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Profile")
                }
            }
        }

        // Permanent Family ID Card
        when (val state = profileState) {
            is ProfileLoadState.Loading -> FamilyIdCard(eagleId = "", isLoading = true)
            is ProfileLoadState.Ready -> FamilyIdCard(
                eagleId = state.user.eagleId,
                onCopied = { onShowMessage("Family ID $it copied") }
            )
            is ProfileLoadState.Error -> FamilyIdCard(
                eagleId = "",
                errorMessage = state.message,
                onRetry = { viewModel.refreshProfile() }
            )
        }

        // Account Info Card
        LiquidGlassCard(
            cornerRadius = 22.dp,
            glassIntensity = settings.glassSurfaceIntensity
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Account Information",
                    style = MaterialTheme.typography.titleMedium,
                    color = EagleNavy,
                    fontWeight = FontWeight.Bold
                )
                ProfileInfoRow("Email", user?.email ?: "—")
                ProfileInfoRow(
                    "Membership",
                    if (isAdmin) "Family Administrator" else if (user?.approved == true) "Approved Family Member" else "Pending"
                )
                val joinedDate = remember(user?.createdAt) {
                    val ts = user?.createdAt ?: 0L
                    if (ts > 0L) SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ts)) else "—"
                }
                ProfileInfoRow("Member Since", joinedDate)
            }
        }

        // Navigation Actions
        LiquidGlassCard(
            cornerRadius = 22.dp,
            glassIntensity = settings.glassSurfaceIntensity
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProfileNavRow(
                    icon = Icons.Outlined.Settings,
                    title = "Settings & Preferences",
                    subtitle = "Audio, video, notifications & privacy",
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("profile_settings_row")
                )
                if (isAdmin) {
                    HorizontalDivider(color = GlassBorderSilver, modifier = Modifier.padding(horizontal = 16.dp))
                    ProfileNavRow(
                        icon = Icons.Outlined.AdminPanelSettings,
                        title = "Admin Dashboard",
                        subtitle = "Approve new family registrations",
                        onClick = onOpenAdmin,
                        modifier = Modifier.testTag("profile_admin_row")
                    )
                }
                HorizontalDivider(color = GlassBorderSilver, modifier = Modifier.padding(horizontal = 16.dp))
                ProfileNavRow(
                    icon = Icons.AutoMirrored.Outlined.ExitToApp,
                    title = "Sign Out",
                    subtitle = "End current session safely",
                    tint = CrimsonRed,
                    onClick = { showSignOutConfirm = true },
                    modifier = Modifier.testTag("profile_sign_out_row")
                )
            }
        }

        Spacer(modifier = Modifier.height(96.dp))
    }

    if (showEditDialog && user != null) {
        var editedName by remember(user) { mutableStateOf(user.name) }
        var editedLocation by remember(user) { mutableStateOf(user.location.ifBlank { "Qatar" }) }
        var editedBio by remember(user) { mutableStateOf(user.bio) }
        var isSaving by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isSaving) showEditDialog = false },
            containerColor = PureWhite,
            title = { Text("Edit Profile", color = EagleNavy, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editedBio,
                        onValueChange = { editedBio = it },
                        label = { Text("Bio / City (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Country", style = MaterialTheme.typography.labelLarge, color = EagleNavy)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Qatar", "Bangladesh").forEach { c ->
                            FilterChip(
                                selected = editedLocation == c,
                                onClick = { editedLocation = c },
                                label = { Text(c) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editedName.isBlank()) return@Button
                        isSaving = true
                        coroutineScope.launch {
                            val res = viewModel.updateProfileDetails(editedName, editedLocation, editedBio)
                            isSaving = false
                            if (res.isSuccess) {
                                onShowMessage("Profile saved")
                                showEditDialog = false
                            } else {
                                onShowMessage(res.exceptionOrNull()?.localizedMessage ?: "Save failed")
                            }
                        }
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text(if (isSaving) "Saving..." else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }, enabled = !isSaving) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = PureWhite,
            title = { Text("Sign Out", color = EagleNavy, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to sign out of Eagle Family Call?", color = SlateGray) },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        viewModel.signOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SlateGray)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = EagleNavy, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: androidx.compose.ui.graphics.Color = EagleNavy,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .minimumInteractiveComponentSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = tint, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateGray)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MutedGray)
    }
}
