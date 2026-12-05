package com.eagle.familycall.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.model.User
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactListScreen(
    onStartCall: (calleeId: String, calleeName: String, callType: String) -> Unit,
    onFindFamily: () -> Unit,
    onViewRequests: () -> Unit,
    onAdminDashboard: () -> Unit,
    onSignOut: () -> Unit
) {
    val familyMembers by FamilyRepository.getFamilyMembersFlow().collectAsState(initial = emptyList())
    val isAdmin = FamilyRepository.isAdmin

    Scaffold(
        containerColor = SoftMistBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Family Network",
                        style = MaterialTheme.typography.titleLarge,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = onFindFamily) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = "Find Family", tint = EagleNavy)
                    }
                    IconButton(onClick = onViewRequests) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Contact Requests", tint = EagleNavy)
                    }
                    if (isAdmin) {
                        IconButton(onClick = onAdminDashboard) {
                            Icon(Icons.Outlined.AdminPanelSettings, contentDescription = "Admin Dashboard", tint = ElectricBlue)
                        }
                    }
                    IconButton(onClick = {
                        FamilyRepository.signOut()
                        onSignOut()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ExitToApp, contentDescription = "Sign Out", tint = CrimsonRed)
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
                .background(Brush.verticalGradient(listOf(PureWhite, SoftMistBackground)))
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Qatar ⇄ Bangladesh Private Calling",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateGray
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (familyMembers.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassCard(cornerRadius = 24.dp) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Outlined.PeopleOutline, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("No approved family contacts yet", style = MaterialTheme.typography.titleMedium, color = EagleNavy, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onFindFamily,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                            ) {
                                Icon(Icons.Outlined.PersonAdd, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Family by Eagle ID")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(familyMembers, key = { it.uid }) { member: User ->
                        FamilyContactCallCard(
                            member = member,
                            onAudioCall = {
                                onStartCall(member.uid, member.name.ifBlank { member.email }, "audio")
                            },
                            onVideoCall = {
                                onStartCall(member.uid, member.name.ifBlank { member.email }, "video")
                            }
                        )
                    }
                }
            }
        }
    }
}
