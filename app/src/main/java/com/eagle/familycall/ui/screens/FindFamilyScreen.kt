package com.eagle.familycall.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindFamilyScreen(
    onBack: () -> Unit
) {
    var targetEagleId by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        containerColor = SoftMistBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Find Family by ID",
                        style = MaterialTheme.typography.titleLarge,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = EagleNavy)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Brush.verticalGradient(listOf(PureWhite, SoftMistBackground)))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiquidGlassCard(cornerRadius = 24.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Enter Family ID",
                        style = MaterialTheme.typography.titleMedium,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Connect with approved family members in Qatar or Bangladesh using their permanent Eagle ID (e.g. EAGLE-123456).",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateGray
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    OutlinedTextField(
                        value = targetEagleId,
                        onValueChange = { targetEagleId = it.uppercase() },
                        label = { Text("Eagle ID") },
                        placeholder = { Text("EAGLE-123456") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )

                    if (statusMessage != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = statusMessage!!,
                            color = if (isError) CrimsonRed else EmeraldGreen,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            if (targetEagleId.isBlank()) {
                                statusMessage = "Please enter an Eagle ID"
                                isError = true
                                return@Button
                            }
                            isLoading = true
                            statusMessage = null
                            coroutineScope.launch {
                                val result = FamilyRepository.sendContactRequest(targetEagleId)
                                isLoading = false
                                if (result.isSuccess) {
                                    statusMessage = "Contact request sent successfully!"
                                    isError = false
                                    targetEagleId = ""
                                } else {
                                    statusMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to send request"
                                    isError = true
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = PureWhite, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send Contact Request")
                        }
                    }
                }
            }
        }
    }
}
