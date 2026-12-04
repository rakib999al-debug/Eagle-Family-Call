
package com.eagle.familycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.eagle.familycall.data.ContactRequest
import com.eagle.familycall.data.ContactRequestRepository
import kotlinx.coroutines.launch

@Composable
fun IncomingRequestsScreen(
    onBack: () -> Unit
) {
    var requests by remember {
        mutableStateOf<List<ContactRequest>>(emptyList())
    }
    var loading by remember { mutableStateOf(true) }
    var workingUid by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    fun loadRequests() {
        scope.launch {
            loading = true

            ContactRequestRepository.getIncomingRequests()
                .onSuccess {
                    requests = it
                }
                .onFailure {
                    message = it.message ?: "Could not load requests"
                }

            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadRequests()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF10213D),
                        Color(0xFF050914)
                    )
                )
            )
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            TextButton(onClick = onBack) {
                Text("← Back", color = Color.White)
            }

            Spacer(Modifier.height(18.dp))

            Text(
                "Contact Requests",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "People who want to connect with you",
                color = Color.LightGray,
                fontSize = 14.sp
            )

            Spacer(Modifier.height(24.dp))

            when {
                loading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }

                requests.isEmpty() -> {
                    Text(
                        "No pending contact requests.",
                        color = Color.LightGray
                    )
                }

                else -> {
                    requests.forEach { request ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor =
                                    Color.White.copy(alpha = 0.10f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp)
                            ) {
                                Text(
                                    request.fromName,
                                    color = Color.White,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(6.dp))

                                Text(
                                    "Eagle ID: ${request.fromEagleId}",
                                    color = Color.LightGray
                                )

                                Spacer(Modifier.height(16.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        modifier = Modifier.weight(1f),
                                        enabled = workingUid == null,
                                        onClick = {
                                            scope.launch {
                                                workingUid = request.fromUid

                                                ContactRequestRepository
                                                    .acceptRequest(request.fromUid)
                                                    .onSuccess {
                                                        message = "Contact request accepted."
                                                        loadRequests()
                                                    }
                                                    .onFailure {
                                                        message = it.message
                                                            ?: "Accept failed"
                                                    }

                                                workingUid = null
                                            }
                                        }
                                    ) {
                                        Text(
                                            if (workingUid == request.fromUid)
                                                "Please wait..."
                                            else "Accept"
                                        )
                                    }

                                    OutlinedButton(
                                        modifier = Modifier.weight(1f),
                                        enabled = workingUid == null,
                                        onClick = {
                                            scope.launch {
                                                workingUid = request.fromUid

                                                ContactRequestRepository
                                                    .rejectRequest(request.fromUid)
                                                    .onSuccess {
                                                        message = "Request rejected."
                                                        loadRequests()
                                                    }
                                                    .onFailure {
                                                        message = it.message
                                                            ?: "Reject failed"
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

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = { loadRequests() },
                enabled = !loading && workingUid == null
            ) {
                Text("Refresh")
            }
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
