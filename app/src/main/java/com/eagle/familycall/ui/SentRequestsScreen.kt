
package com.eagle.familycall.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eagle.familycall.data.ContactRequestRepository
import com.eagle.familycall.data.OutgoingContactRequest
import kotlinx.coroutines.launch

@Composable
fun SentRequestsScreen(
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var requests by remember {
        mutableStateOf<List<OutgoingContactRequest>>(emptyList())
    }
    var loading by remember { mutableStateOf(true) }
    var workingUid by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadRequests() {
        scope.launch {
            loading = true

            val result = ContactRequestRepository.getOutgoingRequests()

            result.onSuccess {
                requests = it
                error = null
            }.onFailure {
                error = it.message ?: "Could not load sent requests"
            }

            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadRequests()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sent Requests",
                style = MaterialTheme.typography.headlineSmall
            )

            TextButton(onClick = onBack) {
                Text("Back")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = { loadRequests() },
            enabled = !loading && workingUid == null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Refresh")
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        } else if (error != null) {
            Text(
                text = error!!,
                color = MaterialTheme.colorScheme.error
            )

            Button(onClick = { loadRequests() }) {
                Text("Try Again")
            }
        } else if (requests.isEmpty()) {
            Text(
                text = "You haven't sent any pending requests.",
                style = MaterialTheme.typography.bodyLarge
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = requests,
                    key = { it.toUid }
                ) { request ->

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = request.toName,
                                style = MaterialTheme.typography.titleMedium
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text("Eagle ID: ${request.toEagleId}")

                            Spacer(modifier = Modifier.height(8.dp))

                            val statusText = when (request.status) {
                                "pending" -> "Waiting for response"
                                "accepted" -> "Accepted — completing contact setup"
                                "completed" -> "Contact added successfully"
                                else -> request.status.replaceFirstChar {
                                    it.uppercase()
                                }
                            }

                            Text(
                                text = statusText,
                                color = when (request.status) {
                                    "pending" -> MaterialTheme.colorScheme.primary
                                    "completed" -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )

                            if (request.status == "pending") {
                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            workingUid = request.toUid

                                            val result =
                                                ContactRequestRepository.cancelOutgoingRequest(
                                                    request.toUid
                                                )

                                            result.onSuccess {
                                                message = "Request cancelled."
                                            }.onFailure {
                                                message = it.message
                                                    ?: "Could not cancel request"
                                            }

                                            workingUid = null
                                            loadRequests()
                                        }
                                    },
                                    enabled = workingUid == null,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Cancel Request")
                                }
                            }

                            if (workingUid == request.toUid) {
                                Spacer(modifier = Modifier.height(8.dp))
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }

    if (message != null) {
        AlertDialog(
            onDismissRequest = { message = null },
            title = {
                Text("Eagle Family Call")
            },
            text = {
                Text(message!!)
            },
            confirmButton = {
                TextButton(
                    onClick = { message = null }
                ) {
                    Text("OK")
                }
            }
        )
    }
}
