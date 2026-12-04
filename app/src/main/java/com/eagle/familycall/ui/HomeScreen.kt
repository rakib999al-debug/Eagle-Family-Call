
package com.eagle.familycall.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(
    userName: String,
    eagleId: String,
    isAdmin: Boolean,
    onFindFamily: () -> Unit,
    onContacts: () -> Unit,
    onContactRequests: () -> Unit,
    onSentRequests: () -> Unit,
    onAdminDashboard: () -> Unit,
    onSignOut: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "🦅 Eagle Family Call",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "Welcome, $userName",
            style = MaterialTheme.typography.titleMedium
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Your Eagle ID",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = eagleId,
                    style = MaterialTheme.typography.headlineSmall
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        clipboardManager.setText(
                            AnnotatedString(eagleId)
                        )
                    },
                    enabled = eagleId.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Copy Eagle ID")
                }
            }
        }

        Button(
            onClick = onContacts,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("My Contacts")
        }

        Button(
            onClick = onFindFamily,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Find Family")
        }

        Button(
            onClick = onContactRequests,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Incoming Requests")
        }

        Button(
            onClick = onSentRequests,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Sent Requests")
        }

        if (isAdmin) {
            Button(
                onClick = onAdminDashboard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Admin Dashboard")
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Sign Out")
        }
    }
}
