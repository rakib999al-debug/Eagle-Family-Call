
package com.eagle.familycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(
    userName: String,
    onFindFamily: () -> Unit,
    onContactRequests: () -> Unit,
    onSignOut: () -> Unit
) {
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
            modifier = Modifier.padding(24.dp)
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

            Spacer(Modifier.height(30.dp))

            Button(
                onClick = onFindFamily,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Find Family")
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onContactRequests,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Contact Requests", color = Color.White)
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "Private • Secure • Ad-Free",
                color = Color.Gray,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(24.dp))

            TextButton(onClick = onSignOut) {
                Text("Sign Out", color = Color.White)
            }
        }
    }
}
