package com.eagle.familycall.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.model.User
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.components.LocationPill
import com.eagle.familycall.ui.components.UserAvatar
import com.eagle.familycall.ui.theme.*
import com.eagle.familycall.ui.viewmodel.EagleViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: EagleViewModel,
    onBack: () -> Unit
) {
    val pendingUsers by viewModel.pendingApprovals.collectAsState()
    val approvedUsers by viewModel.allApprovedUsers.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var selectedSection by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = SoftMistBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Admin Console",
                            style = MaterialTheme.typography.titleLarge,
                            color = EagleNavy,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Family Membership Governance",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateGray
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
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
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    label = { Text("Pending (${pendingUsers.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlueSoft,
                        selectedLabelColor = ElectricBlue
                    )
                )
                FilterChip(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    label = { Text("Approved (${approvedUsers.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlueSoft,
                        selectedLabelColor = ElectricBlue
                    )
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (selectedSection == 0) {
                if (pendingUsers.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = EmeraldGreen,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("All family requests reviewed", color = SlateGray)
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(pendingUsers, key = { it.uid }) { user ->
                            PendingUserCard(
                                user = user,
                                onApprove = {
                                    coroutineScope.launch { FamilyRepository.approveUser(user.uid) }
                                },
                                onReject = {
                                    coroutineScope.launch { FamilyRepository.rejectUser(user.uid) }
                                }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(approvedUsers, key = { it.uid }) { user ->
                        LiquidGlassCard(cornerRadius = 20.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = user.name.ifBlank { user.email },
                                    avatarBase64 = user.avatarBase64,
                                    size = 44.dp,
                                    isOnline = user.online
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.name.ifBlank { user.email },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EagleNavy
                                    )
                                    Text(
                                        text = "${user.eagleId} • ${user.email}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateGray
                                    )
                                }
                                LocationPill(location = user.location)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingUserCard(
    user: User,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    LiquidGlassCard(cornerRadius = 22.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = user.name.ifBlank { user.email },
                avatarBase64 = user.avatarBase64,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.name.ifBlank { user.email },
                    style = MaterialTheme.typography.titleMedium,
                    color = EagleNavy,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateGray
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LocationPill(location = user.location)
                    Text(
                        text = user.eagleId,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = onReject,
                    modifier = Modifier
                        .size(44.dp)
                        .background(CrimsonSoft, RoundedCornerShape(14.dp))
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Reject", tint = CrimsonRed)
                }
                IconButton(
                    onClick = onApprove,
                    modifier = Modifier
                        .size(44.dp)
                        .background(EmeraldSoft, RoundedCornerShape(14.dp))
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Approve", tint = EmeraldGreen)
                }
            }
        }
    }
}
