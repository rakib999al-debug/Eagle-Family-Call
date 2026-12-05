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
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.model.ContactRequest
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.components.UserAvatar
import com.eagle.familycall.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactRequestsScreen(
    onBack: () -> Unit
) {
    val requests by FamilyRepository.getContactRequestsFlow().collectAsState(initial = emptyList())
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        containerColor = SoftMistBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Contact Requests",
                        style = MaterialTheme.typography.titleLarge,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                .background(Brush.verticalGradient(listOf(PureWhite, SoftMistBackground)))
                .padding(18.dp)
        ) {
            if (requests.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.NotificationsNone, contentDescription = null, tint = MutedGray, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No pending contact requests", color = SlateGray)
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(requests, key = { it.requestId }) { request: ContactRequest ->
                        LiquidGlassCard(cornerRadius = 20.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(name = request.senderName, size = 44.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = request.senderName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EagleNavy,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${request.senderEagleId} • ${request.senderLocation.ifBlank { "Family" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateGray
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconButton(
                                        onClick = {
                                            coroutineScope.launch {
                                                FamilyRepository.rejectContactRequest(request.requestId)
                                            }
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(CrimsonSoft, RoundedCornerShape(12.dp))
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Decline", tint = CrimsonRed)
                                    }
                                    IconButton(
                                        onClick = {
                                            coroutineScope.launch {
                                                FamilyRepository.acceptContactRequest(request)
                                            }
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(EmeraldSoft, RoundedCornerShape(12.dp))
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = "Accept", tint = EmeraldGreen)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
