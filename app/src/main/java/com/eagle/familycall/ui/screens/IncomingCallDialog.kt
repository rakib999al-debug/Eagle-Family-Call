package com.eagle.familycall.ui.screens

import android.content.Context
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eagle.familycall.model.IncomingCallIndex
import com.eagle.familycall.ui.components.LocationPill
import com.eagle.familycall.ui.components.UserAvatar
import com.eagle.familycall.ui.theme.*

@Composable
fun IncomingCallDialog(
    call: IncomingCallIndex,
    vibrationEnabled: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val context = LocalContext.current

    // Play ringtone and subtle vibration while incoming screen is active
    DisposableEffect(call.callId, vibrationEnabled) {
        val ringtone = try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            RingtoneManager.getRingtone(context, uri)?.apply { play() }
        } catch (_: Exception) {
            null
        }

        val vibrator: Vibrator? = if (vibrationEnabled) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            } catch (_: Exception) {
                null
            }
        } else null

        try {
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 600), 0))
        } catch (_: Exception) {
        }

        onDispose {
            try {
                ringtone?.stop()
            } catch (_: Exception) {
            }
            try {
                vibrator?.cancel()
            } catch (_: Exception) {
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "incomingPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(EagleNavyDeep, EagleNavy, PureWhite.copy(alpha = 0.96f))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 42.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ElectricBlue.copy(alpha = 0.22f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (call.callType == "video") "Incoming Eagle Video Call" else "Incoming Eagle Voice Call",
                            style = MaterialTheme.typography.labelLarge,
                            color = PureWhite
                        )
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))

                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(134.dp)
                            .scale(pulse)
                            .clip(CircleShape)
                            .background(ElectricBlue.copy(alpha = 0.25f))
                    )
                    UserAvatar(
                        name = call.callerName,
                        size = 108.dp
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = call.callerName.ifBlank { "Family Member" },
                    style = MaterialTheme.typography.displaySmall,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (call.callerLocation.isNotBlank()) {
                    LocationPill(location = call.callerLocation)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 36.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onReject,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(CrimsonRed)
                            .testTag("incoming_reject_button")
                    ) {
                        Icon(
                            Icons.Filled.CallEnd,
                            contentDescription = "Decline Call",
                            tint = PureWhite,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Decline", style = MaterialTheme.typography.labelLarge, color = EagleNavy)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onAccept,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(EmeraldGreen)
                            .testTag("incoming_accept_button")
                    ) {
                        Icon(
                            imageVector = if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                            contentDescription = "Accept Call",
                            tint = PureWhite,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Accept", style = MaterialTheme.typography.labelLarge, color = EagleNavy)
                }
            }
        }
    }
}
