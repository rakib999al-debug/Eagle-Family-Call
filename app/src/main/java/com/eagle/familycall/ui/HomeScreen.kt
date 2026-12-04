
package com.eagle.familycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(
    userName: String,
    eagleId: String,
    isAdmin: Boolean,
    onFindFamily: () -> Unit,
    onContacts: () -> Unit,
    onContactRequests: () -> Unit,
    onAdminDashboard: () -> Unit,
    onSignOut: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF10213D), Color(0xFF050914))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text("🦅", fontSize = 76.sp)

            Spacer(Modifier.height(16.dp))

            Text(
                "Eagle Family Call",
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Text("Welcome, $userName", color = Color.LightGray)

            Spacer(Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.10f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "YOUR EAGLE ID",
                        color = Color.LightGray,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = eagleId.ifBlank { "Loading..." },
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(14.dp))

                    OutlinedButton(
                        onClick = {
                            if (eagleId.isNotBlank()) {
                                clipboardManager.setText(
                                    AnnotatedString(eagleId)
                                )
                            }
                        },
                        enabled = eagleId.isNotBlank()
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Copy Eagle ID")
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = onContacts,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("My Contacts")
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onFindFamily,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Find Family")
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onContactRequests,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Contact Requests")
            }

            if (isAdmin) {
                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = onAdminDashboard,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFB58B38)
                    )
                ) {
                    Text("Admin Dashboard")
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "Private • Secure • Ad-Free",
                color = Color.Gray,
                fontSize = 13.sp
            )

            TextButton(onClick = onSignOut) {
                Text("Sign Out", color = Color.White)
            }
        }
    }
}
