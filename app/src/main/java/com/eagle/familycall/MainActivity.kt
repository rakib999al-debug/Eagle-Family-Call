
package com.eagle.familycall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.eagle.familycall.data.AuthRepository
import com.eagle.familycall.data.EagleIdRepository
import com.eagle.familycall.data.ContactRequestRepository
import com.eagle.familycall.ui.AuthScreen
import com.eagle.familycall.ui.HomeScreen
import com.eagle.familycall.ui.ContactSearchScreen
import com.eagle.familycall.ui.IncomingRequestsScreen
import com.eagle.familycall.ui.ContactsScreen
import com.eagle.familycall.ui.AdminDashboardScreen
import com.google.firebase.auth.FirebaseAuth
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
                var showContacts by remember { mutableStateOf(false) }
                var showAdmin by remember { mutableStateOf(false) }

                var isAdmin by remember { mutableStateOf(false) }
                var userName by remember { mutableStateOf("Family Member") }
                var eagleId by remember { mutableStateOf("") }

                val scope = rememberCoroutineScope()

                BackHandler(
                    enabled = showSearch || showRequests ||
                        showContacts || showAdmin
                ) {
                    showSearch = false
                    showRequests = false
                    showContacts = false
                    showAdmin = false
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
                                        message =
                                            result.exceptionOrNull()?.message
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
                            onAdminDashboard = {
                                if (isAdmin) showAdmin = true
                            },
                            onSignOut = {
                                AuthRepository.signOut()
                                showSearch = false
                                showRequests = false
                                showContacts = false
                                showAdmin = false
                                isHome = false
                                isAdmin = false
                                eagleId = ""
                                userName = "Family Member"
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

                                            val snapshot =
                                                FirebaseDatabase.getInstance()
                                                    .reference
                                                    .child("users")
                                                    .child(uid)
                                                    .child("name")
                                                    .get()
                                                    .await()

                                            val loadedName =
                                                snapshot.getValue(String::class.java)
                                                    ?: "Family Member"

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
                                            eagleId =
                                                eagleResult.getOrNull()
                                                    ?: throw Exception(
                                                        "Eagle ID is empty"
                                                    )

                                            isAdmin = uid ==
                                                "MfJFcLAZ5WQ5dVNxb3qSWzqPPCk1"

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
                                            name, email, password, country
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
                                        message = e.message
                                            ?: "Registration failed."
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            }
                        )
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
        }
    }
}
