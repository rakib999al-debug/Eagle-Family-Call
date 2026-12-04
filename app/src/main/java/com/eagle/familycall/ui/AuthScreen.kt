
package com.eagle.familycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AuthScreen(
    isLoading: Boolean,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String, String) -> Unit
) {
    var isRegister by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("Bangladesh") }
    var passwordVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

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
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🦅", fontSize = 66.sp)

            Text(
                "Eagle Family Call",
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                if (isRegister) "Create your family account"
                else "Welcome back",
                color = Color.LightGray
            )

            Spacer(Modifier.height(28.dp))

            if (isRegister) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading,
                    label = { Text("Full Name") },
                    singleLine = true
                )

                Spacer(Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it.trim(); error = null },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                label = { Text("Email Address") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email
                )
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = if (passwordVisible)
                    VisualTransformation.None
                else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            passwordVisible = !passwordVisible
                        },
                        enabled = !isLoading
                    ) {
                        Icon(
                            if (passwordVisible)
                                Icons.Default.VisibilityOff
                            else Icons.Default.Visibility,
                            contentDescription = "Toggle password visibility"
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password
                )
            )

            if (isRegister) {
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading,
                    label = { Text("Country") },
                    singleLine = true
                )
            }

            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    it,
                    color = Color(0xFFFF8A8A),
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = {
                    error = null

                    when {
                        email.isBlank() ->
                            error = "Enter your email address."

                        password.isBlank() ->
                            error = "Enter your password."

                        isRegister && name.isBlank() ->
                            error = "Enter your full name."

                        isRegister && password.length < 6 ->
                            error = "Password must contain at least 6 characters."

                        isRegister && country.isBlank() ->
                            error = "Enter your country."

                        else -> {
                            if (isRegister) {
                                onRegister(
                                    name.trim(),
                                    email.trim(),
                                    password,
                                    country.trim()
                                )
                            } else {
                                onLogin(email.trim(), password)
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(21.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (isRegister) "Creating account..."
                        else "Signing in..."
                    )
                } else {
                    Text(
                        if (isRegister) "Create Account"
                        else "Sign In",
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            TextButton(
                onClick = {
                    isRegister = !isRegister
                    error = null
                },
                enabled = !isLoading
            ) {
                Text(
                    if (isRegister)
                        "Already have an account? Sign In"
                    else
                        "New family member? Register",
                    color = Color.White
                )
            }

            if (isLoading) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Please wait. Connecting securely...",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )
            }
        }
    }
}
