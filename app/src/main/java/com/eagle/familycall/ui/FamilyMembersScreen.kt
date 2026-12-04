package com.eagle.familycall.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eagle.familycall.data.AuthRepository
import com.google.firebase.database.*

data class FamilyMember(
    val uid: String,
    val name: String,
    val country: String
)

@Composable
fun FamilyMembersScreen(
    onBack: () -> Unit,
    onAudioCall: (FamilyMember) -> Unit,
    onVideoCall: (FamilyMember) -> Unit
) {
    var members by remember { mutableStateOf<List<FamilyMember>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val ref = FirebaseDatabase.getInstance()
            .reference.child("users")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val currentUid = AuthRepository.currentUserId

                members = snapshot.children.mapNotNull { child ->
                    val uid = child.child("uid").getValue(String::class.java)
                        ?: child.key ?: return@mapNotNull null

                    val status = child.child("approvalStatus")
                        .getValue(String::class.java)

                    if (uid == currentUid || status != "approved") {
                        return@mapNotNull null
                    }

                    FamilyMember(
                        uid = uid,
                        name = child.child("name")
                            .getValue(String::class.java) ?: "Family Member",
                        country = child.child("country")
                            .getValue(String::class.java) ?: ""
                    )
                }
                loading = false
                error = null
            }

            override fun onCancelled(databaseError: DatabaseError) {
                loading = false
                error = databaseError.message
            }
        }

        ref.addValueEventListener(listener)

        onDispose {
            ref.removeEventListener(listener)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("← Back")
        }

        Text(
            "🦅 Family Members",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(20.dp))

        when {
            loading -> CircularProgressIndicator()

            error != null -> Text(
                "Could not load members: $error",
                color = MaterialTheme.colorScheme.error
            )

            members.isEmpty() -> Text("No approved family members found.")

            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(members, key = { it.uid }) { member ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                member.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(member.country)

                            Spacer(Modifier.height(12.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onAudioCall(member) }
                                ) {
                                    Text("Voice Call")
                                }

                                OutlinedButton(
                                    onClick = { onVideoCall(member) }
                                ) {
                                    Text("Video Call")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
