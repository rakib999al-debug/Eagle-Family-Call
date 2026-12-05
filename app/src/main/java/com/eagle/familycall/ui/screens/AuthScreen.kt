package com.eagle.familycall.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eagle.familycall.data.AuthResultState
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.ui.components.EagleBrandLogo
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.theme.*
import com.eagle.familycall.ui.viewmodel.EagleViewModel
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    viewModel: EagleViewModel
) {
    var isLogin by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("Qatar") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetMessage by remember { mutableStateOf<String?>(null) }

    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(PureWhite, ElectricBlueSoft.copy(alpha = 0.45f), PureWhite)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            EagleBrandLogo(size = 84.dp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Eagle Family Call",
                style = MaterialTheme.typography.headlineMedium,
                color = EagleNavy,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Private encrypted calls between Qatar & Bangladesh",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateGray,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                cornerRadius = 28.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    // Segmented Login / Register Pill
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SoftMistBackground,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp)
                        ) {
                            val tabModifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                            Button(
                                onClick = {
                                    isLogin = true
                                    errorMessage = null
                                },
                                modifier = tabModifier.testTag("auth_tab_login"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isLogin) PureWhite else SoftMistBackground,
                                    contentColor = if (isLogin) EagleNavy else SlateGray
                                ),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = if (isLogin) 2.dp else 0.dp
                                )
                            ) {
                                Text("Sign In", fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = {
                                    isLogin = false
                                    errorMessage = null
                                },
                                modifier = tabModifier.testTag("auth_tab_register"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!isLogin) PureWhite else SoftMistBackground,
                                    contentColor = if (!isLogin) EagleNavy else SlateGray
                                ),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = if (!isLogin) 2.dp else 0.dp
                                )
                            ) {
                                Text("Register", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    AnimatedVisibility(visible = !isLogin) {
                        Column {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Full Name") },
                                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_name_input"),
                                shape = RoundedCornerShape(16.dp),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Country",
                                style = MaterialTheme.typography.labelLarge,
                                color = EagleNavy
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOf("Qatar", "Bangladesh").forEach { country ->
                                    val selected = location == country
                                    FilterChip(
                                        selected = selected,
                                        onClick = { location = country },
                                        label = { Text(country) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.LocationOn,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricBlueSoft,
                                            selectedLabelColor = ElectricBlue,
                                            selectedLeadingIconColor = ElectricBlue
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("email_input"),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("password_input"),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )

                    if (isLogin) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = {
                                resetEmail = email
                                resetMessage = null
                                showResetDialog = true
                            }) {
                                Text("Forgot password?", color = ElectricBlue)
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = CrimsonSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage!!,
                                color = CrimsonRed,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    Button(
                        onClick = {
                            if (email.isBlank() || password.isBlank()) {
                                errorMessage = "Please enter your email and password."
                                return@Button
                            }
                            if (!isLogin && name.isBlank()) {
                                errorMessage = "Please enter your name."
                                return@Button
                            }
                            if (!isLogin && password.length < 6) {
                                errorMessage = "Password must be at least 6 characters."
                                return@Button
                            }
                            isLoading = true
                            errorMessage = null
                            coroutineScope.launch {
                                val result = if (isLogin) {
                                    viewModel.signIn(email, password)
                                } else {
                                    viewModel.signUp(email, password, name, location)
                                }
                                isLoading = false
                                if (result is AuthResultState.Error) {
                                    errorMessage = result.message
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("auth_submit_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = PureWhite,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Text(
                                text = if (isLogin) "Sign In" else "Create Family Account",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "New registrations receive a permanent Family ID and require family administrator approval before calling.",
                style = MaterialTheme.typography.bodySmall,
                color = SlateGray,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = PureWhite,
            title = { Text("Reset Password", color = EagleNavy, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Enter your registered email address to receive a password reset link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateGray
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (resetMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = resetMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricBlue
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (resetEmail.isBlank()) {
                            resetMessage = "Please enter your email address."
                            return@Button
                        }
                        coroutineScope.launch {
                            val res = FamilyRepository.sendPasswordReset(resetEmail)
                            resetMessage = if (res.isSuccess) {
                                "Password reset link sent to $resetEmail."
                            } else {
                                res.exceptionOrNull()?.localizedMessage ?: "Failed to send reset email."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("Send Link")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
