
package com.eagle.familycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eagle.familycall.data.ContactSearchRepository
import com.eagle.familycall.data.EagleContactResult
import kotlinx.coroutines.launch

@Composable
fun ContactSearchScreen(
    onBack: () -> Unit,
    onSendRequest: (EagleContactResult) -> Unit
) {
    var eagleId by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<EagleContactResult?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF101A32),
                        Color(0xFF080D1A),
                        Color(0xFF03060D)
                    )
                )
            )
            .padding(22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.height(25.dp))

            Text(
                text = "Find Family",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Search using a 12-character Eagle ID",
                color = Color.LightGray,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(28.dp))

            OutlinedTextField(
                value = eagleId,
                onValueChange = {
                    eagleId = it.uppercase().filter { c ->
                        c.isLetterOrDigit()
                    }.take(12)
                    result = null
                    message = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Enter Eagle ID") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF78C8FF),
                    unfocusedBorderColor = Color.Gray,
                    focusedLabelColor = Color(0xFF78C8FF),
                    unfocusedLabelColor = Color.LightGray,
                    cursorColor = Color.White
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        result = null
                        message = null

                        val response =
                            ContactSearchRepository.searchByEagleId(eagleId)

                        response.onSuccess {
                            if (it == null) {
                                message = "No member found with this Eagle ID."
                            } else {
                                result = it
                            }
                        }.onFailure {
                            message = it.message ?: "Search failed."
                        }

                        loading = false
                    }
                },
                enabled = eagleId.length == 12 && !loading,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF438BFF)
                )
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Text("Searching...")
                } else {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Search")
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            result?.let { contact ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White.copy(alpha = 0.10f)
                    )
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            contact.name,
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(7.dp))

                        Text(
                            "Eagle ID: ${contact.eagleId}",
                            color = Color.LightGray
                        )

                        Spacer(modifier = Modifier.height(17.dp))

                        Button(
                            onClick = { onSendRequest(contact) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add Contact")
                        }
                    }
                }
            }

            message?.let {
                Text(
                    text = it,
                    color = Color(0xFFFFC7C7),
                    modifier = Modifier.padding(top = 14.dp)
                )
            }
        }
    }
}
