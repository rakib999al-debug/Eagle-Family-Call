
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
import com.eagle.familycall.data.ContactsRepository
import com.eagle.familycall.data.SavedContact
import kotlinx.coroutines.launch

@Composable
fun ContactsScreen(
    onBack: () -> Unit,
    onFindFamily: () -> Unit,
    onContactRequests: () -> Unit
) {
    var contacts by remember {
        mutableStateOf<List<SavedContact>>(emptyList())
    }

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    fun loadContacts() {
        scope.launch {
            loading = true
            error = null

            ContactsRepository.getMyContacts()
                .onSuccess {
                    contacts = it
                }
                .onFailure {
                    error = it.message ?: "Could not load contacts"
                }

            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadContacts()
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

            Spacer(Modifier.height(12.dp))

            Text(
                "My Contacts",
                color = Color.White,
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "${contacts.size} family members",
                color = Color.LightGray,
                fontSize = 14.sp
            )

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onFindFamily,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Find Family")
                }

                OutlinedButton(
                    onClick = onContactRequests,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Requests")
                }
            }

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

                error != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            error ?: "Something went wrong",
                            color = Color(0xFFFFB4B4)
                        )

                        Spacer(Modifier.height(12.dp))

                        Button(onClick = { loadContacts() }) {
                            Text("Try Again")
                        }
                    }
                }

                contacts.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("🦅", fontSize = 48.sp)

                        Spacer(Modifier.height(12.dp))

                        Text(
                            "No contacts yet",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "Find your family members and connect.",
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )

                        Spacer(Modifier.height(18.dp))

                        Button(onClick = onFindFamily) {
                            Text("Find Family")
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = contacts,
                            key = { it.uid }
                        ) { contact ->
                            ContactCard(contact)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { loadContacts() },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Refresh Contacts")
            }
        }
    }
}

@Composable
private fun ContactCard(contact: SavedContact) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.10f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("👤", fontSize = 30.sp)

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    contact.name,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    "Eagle ID: ${contact.eagleId}",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )
            }
        }
    }
}
