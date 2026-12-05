package com.eagle.familycall.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eagle.familycall.model.CallHistoryItem
import com.eagle.familycall.model.User
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.theme.*
import com.eagle.familycall.ui.viewmodel.EagleViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CallsHistoryScreen(
    viewModel: EagleViewModel,
    onCallPeer: (peerId: String, peerName: String, peerLocation: String, callType: String) -> Unit
) {
    val history by viewModel.callHistory.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    var filterMissedOnly by remember { mutableStateOf(false) }

    val displayed = remember(history, filterMissedOnly) {
        if (filterMissedOnly) history.filter { it.status == "missed" || it.status == "rejected" }
        else history
    }

    val contactLookup = remember(contacts) { contacts.associateBy { it.uid } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PureWhite, SoftMistBackground)))
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Calls",
            style = MaterialTheme.typography.displaySmall,
            color = EagleNavy,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Recent voice & video call log",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateGray
        )
        Spacer(modifier = Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = !filterMissedOnly,
                onClick = { filterMissedOnly = false },
                label = { Text("All (${history.size})") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ElectricBlueSoft,
                    selectedLabelColor = ElectricBlue
                )
            )
            FilterChip(
                selected = filterMissedOnly,
                onClick = { filterMissedOnly = true },
                label = { Text("Missed") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CrimsonSoft,
                    selectedLabelColor = CrimsonRed
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (displayed.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 100.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Outlined.History,
                        contentDescription = null,
                        tint = MutedGray,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (filterMissedOnly) "No missed calls" else "No recent calls yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = SlateGray
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 110.dp)
            ) {
                items(displayed, key = { it.id }) { item ->
                    val resolvedPeer: User? = contactLookup[item.peerId]
                    CallHistoryCard(
                        item = item,
                        glassIntensity = settings.glassSurfaceIntensity,
                        onAudioCall = {
                            if (item.peerId.isNotBlank()) {
                                onCallPeer(
                                    item.peerId,
                                    resolvedPeer?.name ?: item.peerName,
                                    resolvedPeer?.location ?: item.peerLocation,
                                    "audio"
                                )
                            }
                        },
                        onVideoCall = {
                            if (item.peerId.isNotBlank()) {
                                onCallPeer(
                                    item.peerId,
                                    resolvedPeer?.name ?: item.peerName,
                                    resolvedPeer?.location ?: item.peerLocation,
                                    "video"
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CallHistoryCard(
    item: CallHistoryItem,
    glassIntensity: String,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    val isMissed = item.status == "missed" || item.status == "rejected"

    LiquidGlassCard(
        cornerRadius = 20.dp,
        glassIntensity = glassIntensity
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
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
                    contentDescription = item.status,
                    tint = if (isMissed) CrimsonRed else ElectricBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.peerName.ifBlank { "Family Member" },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isMissed) CrimsonRed else EagleNavy,
                    fontWeight = FontWeight.Bold
                )
                val durationLabel = if (item.durationSeconds > 0) {
                    val m = item.durationSeconds / 60
                    val s = item.durationSeconds % 60
                    " • ${String.format(Locale.US, "%d:%02d", m, s)}"
                } else {
                    " • ${item.status.replaceFirstChar { it.uppercase() }}"
                }
                Text(
                    text = "${if (item.callType == "video") "Video" else "Voice"} • ${formatter.format(Date(item.timestamp))}$durationLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateGray
                )
            }

            if (item.peerId.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onAudioCall,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ElectricBlueSoft)
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = "Voice Call", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onVideoCall,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ElectricBlue)
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video Call", tint = PureWhite, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
