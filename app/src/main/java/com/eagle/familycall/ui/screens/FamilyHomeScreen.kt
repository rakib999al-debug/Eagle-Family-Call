package com.eagle.familycall.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.model.CallHistoryItem
import com.eagle.familycall.model.ProfileLoadState
import com.eagle.familycall.model.User
import com.eagle.familycall.ui.components.*
import com.eagle.familycall.ui.theme.*
import com.eagle.familycall.ui.viewmodel.EagleViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FamilyHomeScreen(
    viewModel: EagleViewModel,
    onStartCall: (User, String) -> Unit,
    onOpenAddFamily: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenProfile: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val profileState by viewModel.profileState.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val pendingRequests by viewModel.incomingRequests.collectAsState()
    val callHistory by viewModel.callHistory.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val incomingCall by viewModel.incomingCall.collectAsState()

    val currentUser = (profileState as? ProfileLoadState.Ready)?.user
    val isAdmin = FamilyRepository.isAdminUser(currentUser)
    val onlineContacts = remember(contacts) { contacts.filter { it.online } }
    val recentCalls = remember(callHistory) { callHistory.take(3) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(PureWhite, SoftMistBackground, SoftMistBackground)
                )
            ),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 12.dp,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenProfile() }
                ) {
                    UserAvatar(
                        name = currentUser?.name ?: "Eagle",
                        avatarBase64 = currentUser?.avatarBase64 ?: "",
                        size = 48.dp,
                        isOnline = currentUser?.online ?: true
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Eagle Family",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = currentUser?.name?.ifBlank { currentUser.email } ?: "Loading...",
                            style = MaterialTheme.typography.headlineSmall,
                            color = EagleNavy,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isAdmin) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(ElectricBlueSoft)
                                .testTag("home_admin_button")
                        ) {
                            Icon(
                                Icons.Outlined.AdminPanelSettings,
                                contentDescription = "Admin Dashboard",
                                tint = ElectricBlue
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(PureWhite)
                            .testTag("home_settings_button")
                    ) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = EagleNavy
                        )
                    }
                }
            }
        }

        // Incoming Call Indicator Banner (if ringing)
        if (incomingCall != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ElectricBlue,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.RingVolume,
                            contentDescription = null,
                            tint = PureWhite
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Incoming ${incomingCall?.callType} call",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite.copy(alpha = 0.85f)
                            )
                            Text(
                                text = incomingCall?.callerName ?: "Family Member",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Prominent Family ID Card with Copy Button
        item {
            when (val state = profileState) {
                is ProfileLoadState.Loading -> {
                    FamilyIdCard(eagleId = "", isLoading = true)
                }
                is ProfileLoadState.Ready -> {
                    FamilyIdCard(
                        eagleId = state.user.eagleId,
                        onCopied = { copiedId ->
                            onShowMessage("Family ID $copiedId copied")
                        }
                    )
                }
                is ProfileLoadState.Error -> {
                    FamilyIdCard(
                        eagleId = "",
                        errorMessage = state.message,
                        onRetry = { viewModel.refreshProfile() }
                    )
                }
            }
        }

        // Quick Actions Dock
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionPill(
                    icon = Icons.Outlined.PersonAdd,
                    label = "Add Family",
                    badgeCount = 0,
                    onClick = onOpenAddFamily,
                    modifier = Modifier.weight(1f)
                )
                QuickActionPill(
                    icon = Icons.Outlined.NotificationsActive,
                    label = "Requests",
                    badgeCount = pendingRequests.size,
                    onClick = onOpenAddFamily,
                    modifier = Modifier.weight(1f)
                )
                QuickActionPill(
                    icon = Icons.Outlined.Call,
                    label = "Voice Call",
                    badgeCount = 0,
                    onClick = {
                        val target = onlineContacts.firstOrNull() ?: contacts.firstOrNull()
                        if (target != null) {
                            onStartCall(target, "audio")
                        } else {
                            onOpenAddFamily()
                            onShowMessage("Add a family contact first")
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                QuickActionPill(
                    icon = Icons.Outlined.Videocam,
                    label = "Video Call",
                    badgeCount = 0,
                    onClick = {
                        val target = onlineContacts.firstOrNull() ?: contacts.firstOrNull()
                        if (target != null) {
                            onStartCall(target, "video")
                        } else {
                            onOpenAddFamily()
                            onShowMessage("Add a family contact first")
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Online Family Members Strip
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Online Now",
                        style = MaterialTheme.typography.titleMedium,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${onlineContacts.size} active",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (onlineContacts.isNotEmpty()) EmeraldGreen else SlateGray
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (onlineContacts.isEmpty()) {
                    LiquidGlassCard(
                        cornerRadius = 20.dp,
                        glassIntensity = settings.glassSurfaceIntensity
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(ElectricBlueSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.WifiTethering,
                                    contentDescription = null,
                                    tint = ElectricBlue
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Qatar ⇄ Bangladesh Bridge Ready",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EagleNavy
                                )
                                Text(
                                    text = if (contacts.isEmpty())
                                        "Share your Family ID or add a member to start calling."
                                    else
                                        "Family contacts are currently offline. You can still ring them.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateGray
                                )
                            }
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(onlineContacts, key = { it.uid }) { member ->
                            LiquidGlassCard(
                                cornerRadius = 20.dp,
                                glassIntensity = settings.glassSurfaceIntensity,
                                onClick = { onStartCall(member, "audio") },
                                modifier = Modifier.width(120.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    UserAvatar(
                                        name = member.name.ifBlank { member.email },
                                        avatarBase64 = member.avatarBase64,
                                        size = 52.dp,
                                        isOnline = true
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = member.name.ifBlank { member.email },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EagleNavy,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = member.location,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateGray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Family Contacts Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Family Contacts",
                    style = MaterialTheme.typography.titleMedium,
                    color = EagleNavy,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenAddFamily) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Member", color = ElectricBlue)
                }
            }
        }

        if (contacts.isEmpty()) {
            item {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    glassIntensity = settings.glassSurfaceIntensity
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Outlined.FamilyRestroom,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No Family Contacts Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = EagleNavy,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Add your family members using their permanent Eagle ID to make private HD voice and video calls.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateGray
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onOpenAddFamily,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Find by Family ID")
                        }
                    }
                }
            }
        } else {
            items(contacts, key = { it.uid }) { member ->
                FamilyContactCallCard(
                    member = member,
                    glassIntensity = settings.glassSurfaceIntensity,
                    onAudioCall = { onStartCall(member, "audio") },
                    onVideoCall = { onStartCall(member, "video") }
                )
            }
        }

        // Recent Calls Preview
        if (recentCalls.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    color = EagleNavy,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(recentCalls, key = { it.id }) { item ->
                RecentCallPreviewCard(item = item, glassIntensity = settings.glassSurfaceIntensity)
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp)
                .minimumInteractiveComponentSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BadgedBox(
                badge = {
                    if (badgeCount > 0) {
                        Badge(containerColor = CrimsonRed) {
                            Text(badgeCount.toString(), color = PureWhite, fontSize = 10.sp)
                        }
                    }
                }
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ElectricBlueSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = label, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = EagleNavy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FamilyContactCallCard(
    member: User,
    glassIntensity: String = "Balanced",
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit
) {
    LiquidGlassCard(
        cornerRadius = 22.dp,
        glassIntensity = glassIntensity
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = member.name.ifBlank { member.email },
                avatarBase64 = member.avatarBase64,
                size = 50.dp,
                isOnline = member.online
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = member.name.ifBlank { member.email },
                    style = MaterialTheme.typography.titleMedium,
                    color = EagleNavy,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LocationPill(location = member.location)
                    if (member.eagleId.isNotBlank()) {
                        Text(
                            text = member.eagleId,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateGray
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = onAudioCall,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ElectricBlueSoft)
                        .testTag("audio_call_${member.uid}")
                ) {
                    Icon(
                        Icons.Filled.Call,
                        contentDescription = "Voice Call ${member.name}",
                        tint = ElectricBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onVideoCall,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ElectricBlue)
                        .testTag("video_call_${member.uid}")
                ) {
                    Icon(
                        Icons.Filled.Videocam,
                        contentDescription = "Video Call ${member.name}",
                        tint = PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentCallPreviewCard(
    item: CallHistoryItem,
    glassIntensity: String
) {
    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    val isMissed = item.status == "missed" || item.status == "rejected"
    LiquidGlassCard(
        cornerRadius = 18.dp,
        glassIntensity = glassIntensity
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isMissed) CrimsonSoft else ElectricBlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isMissed -> Icons.Filled.CallMissed
                        item.direction == "incoming" -> Icons.Filled.CallReceived
                        else -> Icons.Filled.CallMade
                    },
                    contentDescription = null,
                    tint = if (isMissed) CrimsonRed else ElectricBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.peerName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isMissed) CrimsonRed else EagleNavy
                )
                Text(
                    text = "${if (item.callType == "video") "Video" else "Voice"} • ${formatter.format(Date(item.timestamp))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateGray
                )
            }
            if (item.durationSeconds > 0) {
                val mins = item.durationSeconds / 60
                val secs = item.durationSeconds % 60
                Text(
                    text = String.format(Locale.US, "%d:%02d", mins, secs),
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateGray
                )
            }
        }
    }
}
