package com.eagle.familycall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import com.eagle.familycall.data.AuthRepository
import com.eagle.familycall.ui.AuthScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                var message by remember { mutableStateOf<String?>(null) }
                val scope = rememberCoroutineScope()

                AuthScreen(
                    onLogin = { email, password ->
                        scope.launch {
                            val result = AuthRepository.login(email, password)
                            message = if (result.isSuccess) {
                                if (result.getOrNull() == "approved") {
                                    "Welcome! Your account is approved."
                                } else {
                                    "Your registration is pending family approval."
                                }
                            } else {
                                result.exceptionOrNull()?.message
                                    ?: "Login failed."
                            }
                        }
                    },
                    onRegister = { name, email, password, country ->
                        scope.launch {
                            val result = AuthRepository.register(
                                name, email, password, country
                            )
                            message = if (result.isSuccess) {
                                "Registration successful! Please wait for family approval."
                            } else {
                                result.exceptionOrNull()?.message
                                    ?: "Registration failed."
                            }
                        }
                    }
                )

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
