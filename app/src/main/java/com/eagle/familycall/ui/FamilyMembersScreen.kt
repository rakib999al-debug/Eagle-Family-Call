package com.eagle.familycall.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.DisposableEffect
import com.google.firebase.auth.FirebaseAuth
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
            .reference.child("approvedMembers")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val currentUid = FirebaseAuth.getInstance().currentUser?.uid

                members = snapshot.children.mapNotNull { child ->
                    val uid = child.key ?: return@mapNotNull null
                    if (uid == currentUid) return@mapNotNull null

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

            override fun onCancelled(e: DatabaseError) {
                loading = false
                error = e.message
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
                "Error: $error",
                color = MaterialTheme.colorScheme.error
            )
            members.isEmpty() -> Text("No approved family members found.")
            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(members, key = { it.uid }) { member ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(member.name, style = MaterialTheme.typography.titleMedium)
                            Text(member.country)

                            Row {
                                Button(onClick = { onAudioCall(member) }) {
                                    Text("Voice Call")
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(onClick = { onVideoCall(member) }) {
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
