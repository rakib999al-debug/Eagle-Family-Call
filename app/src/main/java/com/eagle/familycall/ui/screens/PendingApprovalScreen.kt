package com.eagle.familycall.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eagle.familycall.model.User
import com.eagle.familycall.ui.components.FamilyIdCard
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.components.LocationPill
import com.eagle.familycall.ui.theme.*
import com.eagle.familycall.ui.viewmodel.EagleViewModel

@Composable
fun PendingApprovalScreen(
    user: User,
    viewModel: EagleViewModel
) {
    var snackbarText by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(PureWhite, SoftMistBackground, PureWhite)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 28.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(AmberSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.HourglassTop,
                            contentDescription = "Pending Approval",
                            tint = AmberGold,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Approval Pending",
                        style = MaterialTheme.typography.headlineSmall,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LocationPill(location = user.location)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Welcome, ${user.name.ifBlank { user.email }}. Your account is awaiting verification by the Eagle Family Administrator (${com.eagle.familycall.data.FamilyRepository.ADMIN_EMAIL}).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateGray,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    FamilyIdCard(
                        eagleId = user.eagleId,
                        onCopied = { snackbarText = "Family ID $it copied" }
                    )

                    if (snackbarText != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = snackbarText!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldGreen
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { viewModel.refreshProfile() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("check_approval_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Check Approval Status")
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { viewModel.signOut() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pending_sign_out_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Sign Out", color = CrimsonRed)
                    }
                }
            }
        }
    }
}
