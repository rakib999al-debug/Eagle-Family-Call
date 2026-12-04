
package com.eagle.familycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eagle.familycall.data.AdminMember
import com.eagle.familycall.data.AdminRepository
import kotlinx.coroutines.launch

@Composable
fun AdminDashboardScreen(
    onBack: () -> Unit
) {
    var members by remember {
        mutableStateOf<List<AdminMember>>(emptyList())
    }
    var loading by remember { mutableStateOf(true) }
    var workingUid by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    fun loadMembers() {
        scope.launch {
            loading = true

            AdminRepository.getMembers()
                .onSuccess { members = it }
                .onFailure {
                    message = it.message ?: "Could not load members"
                }

            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadMembers()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF10213D), Color(0xFF050914))
                )
            )
            .padding(20.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("← Back", color = Color.White)
        }

        Text(
            "Admin Dashboard",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Manage family account approvals",
            color = Color.LightGray
        )

        Spacer(Modifier.height(18.dp))

        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            }

            members.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No registered members.", color = Color.LightGray)
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(members, key = { it.uid }) { member ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White.copy(alpha = 0.10f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    member.name,
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(member.email, color = Color.LightGray)
                                Text(member.country, color = Color.LightGray)

                                Spacer(Modifier.height(8.dp))

                                Text(
                                    "Status: ${member.status}",
                                    color = if (member.status == "approved")
                                        Color(0xFF80E6A2)
                                    else Color(0xFFFFD180)
                                )

                                if (member.status == "pending") {
                                    Spacer(Modifier.height(12.dp))

                                    Row(
                                        horizontalArrangement =
                                            Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            enabled = workingUid == null,
                                            onClick = {
                                                scope.launch {
                                                    workingUid = member.uid

                                                    AdminRepository.updateApproval(
                                                        member.uid,
                                                        "approved"
                                                    ).onSuccess {
                                                        message = "Member approved."
                                                        loadMembers()
                                                    }.onFailure {
                                                        message = it.message
                                                            ?: "Approval failed"
                                                    }

                                                    workingUid = null
                                                }
                                            }
                                        ) {
                                            Text(
                                                if (workingUid == member.uid)
                                                    "Please wait..."
                                                else "Approve"
                                            )
                                        }

                                        OutlinedButton(
                                            enabled = workingUid == null,
                                            onClick = {
                                                scope.launch {
                                                    workingUid = member.uid

                                                    AdminRepository.updateApproval(
                                                        member.uid,
                                                        "rejected"
                                                    ).onSuccess {
                                                        message = "Member rejected."
                                                        loadMembers()
                                                    }.onFailure {
                                                        message = it.message
                                                            ?: "Rejection failed"
                                                    }

                                                    workingUid = null
                                                }
                                            }
                                        ) {
                                            Text("Reject")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { loadMembers() },
            enabled = !loading && workingUid == null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Refresh Members")
        }
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("Eagle Family Call") },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = { message = null }) {
                    Text("OK")
                }
            }
        )
    }
}
