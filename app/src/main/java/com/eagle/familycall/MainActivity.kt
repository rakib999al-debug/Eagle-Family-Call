
package com.eagle.familycall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import com.eagle.familycall.data.AuthRepository
import com.eagle.familycall.data.ContactRequestRepository
import com.eagle.familycall.data.EagleIdRepository
import com.eagle.familycall.ui.*
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                var message by remember { mutableStateOf<String?>(null) }
                var isHome by remember { mutableStateOf(false) }
                var isLoading by remember { mutableStateOf(false) }

                var showSearch by remember { mutableStateOf(false) }
                var showRequests by remember { mutableStateOf(false) }
                var showSentRequests by remember { mutableStateOf(false) }
                var showContacts by remember { mutableStateOf(false) }
                var showAdmin by remember { mutableStateOf(false) }

                var isAdmin by remember { mutableStateOf(false) }
                var userName by remember { mutableStateOf("Family Member") }
                var eagleId by remember { mutableStateOf("") }

                val scope = rememberCoroutineScope()

                fun closeScreens() {
                    showSearch = false
                    showRequests = false
                    showSentRequests = false
                    showContacts = false
                    showAdmin = false
                }

                BackHandler(
                    enabled = showSearch || showRequests ||
                        showSentRequests || showContacts || showAdmin
                ) {
                    closeScreens()
                }

                when {
                    showAdmin && isAdmin -> {
                        AdminDashboardScreen(
                            onBack = { showAdmin = false }
                        )
                    }

                    showSearch -> {
                        ContactSearchScreen(
                            onBack = { showSearch = false },
                            onSendRequest = { contact ->
                                scope.launch {
                                    val result =
                                        ContactRequestRepository.sendRequest(contact)

                                    if (result.isSuccess) {
                                        showSearch = false
                                        message = "Contact request sent successfully."
                                    } else {
                                        message = result.exceptionOrNull()?.message
                                            ?: "Could not send contact request."
                                    }
                                }
                            }
                        )
                    }

                    showRequests -> {
                        IncomingRequestsScreen(
                            onBack = { showRequests = false }
                        )
                    }

                    showSentRequests -> {
                        SentRequestsScreen(
                            onBack = { showSentRequests = false }
                        )
                    }

                    showContacts -> {
                        ContactsScreen(
                            onBack = { showContacts = false },
                            onFindFamily = {
                                showContacts = false
                                showSearch = true
                            },
                            onContactRequests = {
                                showContacts = false
                                showRequests = true
                            }
                        )
                    }

                    isHome -> {
                        HomeScreen(
                            userName = userName,
                            eagleId = eagleId,
                            isAdmin = isAdmin,
                            onFindFamily = { showSearch = true },
                            onContacts = { showContacts = true },
                            onContactRequests = { showRequests = true },
                            onSentRequests = { showSentRequests = true },
                            onAdminDashboard = {
                                if (isAdmin) showAdmin = true
                            },
                            onSignOut = {
                                AuthRepository.signOut()
                                closeScreens()
                                isHome = false
                                isAdmin = false
                                userName = "Family Member"
                                eagleId = ""
                            }
                        )
                    }

                    else -> {
                        AuthScreen(
                            isLoading = isLoading,

                            onLogin = { email, password ->
                                scope.launch {
                                    isLoading = true
                                    message = null

                                    try {
                                        val result =
                                            AuthRepository.login(email, password)

                                        if (result.isSuccess &&
                                            result.getOrNull() == "approved"
                                        ) {
                                            val uid =
                                                AuthRepository.currentUserId
                                                    ?: throw Exception(
                                                        "User session not found"
                                                    )

                                            val nameSnapshot =
                                                FirebaseDatabase.getInstance()
                                                    .reference
                                                    .child("users")
                                                    .child(uid)
                                                    .child("name")
                                                    .get()
                                                    .await()

                                            val loadedName =
                                                nameSnapshot.getValue(
                                                    String::class.java
                                                ) ?: "Family Member"

                                            val eagleResult =
                                                EagleIdRepository.ensureEagleId()

                                            if (eagleResult.isFailure) {
                                                throw Exception(
                                                    eagleResult.exceptionOrNull()
                                                        ?.message
                                                        ?: "Eagle ID loading failed"
                                                )
                                            }

                                            userName = loadedName
                                            eagleId = eagleResult.getOrNull()
                                                ?: throw Exception(
                                                    "Eagle ID is empty"
                                                )

                                            isAdmin =
                                                uid == "MfJFcLAZ5WQ5dVNxb3qSWzqPPCk1"

                                            closeScreens()
                                            isHome = true

                                        } else if (result.isSuccess) {
                                            AuthRepository.signOut()
                                            message =
                                                "Your registration is pending approval."
                                        } else {
                                            message =
                                                result.exceptionOrNull()?.message
                                                    ?: "Login failed."
                                        }

                                    } catch (e: Exception) {
                                        AuthRepository.signOut()
                                        message = e.message ?: "Login failed."
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            },

                            onRegister = { name, email, password, country ->
                                scope.launch {
                                    isLoading = true
                                    message = null

                                    try {
                                        val result = AuthRepository.register(
                                            name,
                                            email,
                                            password,
                                            country
                                        )

                                        if (result.isSuccess) {
                                            AuthRepository.signOut()
                                            message =
                                                "Registration successful! Wait for family approval."
                                        } else {
                                            message =
                                                result.exceptionOrNull()?.message
                                                    ?: "Registration failed."
                                        }
                                    } catch (e: Exception) {
                                        message =
                                            e.message ?: "Registration failed."
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            }
                        )
                    }
                }

                message?.let { dialogMessage ->
                    AlertDialog(
                        onDismissRequest = { message = null },
                        title = {
                            Text("Eagle Family Call")
                        },
                        text = {
                            Text(dialogMessage)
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
        }
    }
}
