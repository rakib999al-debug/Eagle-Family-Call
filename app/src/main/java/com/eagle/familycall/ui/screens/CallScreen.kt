package com.eagle.familycall.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.eagle.familycall.data.AppSettings
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.components.LocationPill
import com.eagle.familycall.ui.components.UserAvatar
import com.eagle.familycall.ui.theme.*
import com.eagle.familycall.webrtc.WebRtcClient
import com.eagle.familycall.webrtc.WebRtcConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.webrtc.SessionDescription
import org.webrtc.SurfaceViewRenderer
import java.util.Locale

@Composable
fun CallScreen(
    callId: String,
    peerId: String,
    peerName: String,
    peerLocation: String,
    isInitiator: Boolean,
    callType: String,
    appSettings: AppSettings,
    onCallEnded: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isVideo = callType == "video"

    val requiredPermissions = remember(isVideo) {
        if (isVideo) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        else arrayOf(Manifest.permission.RECORD_AUDIO)
    }

    var permissionsGranted by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val allGranted = requiredPermissions.all { perm -> result[perm] == true }
        permissionsGranted = allGranted
        permissionDenied = !allGranted
    }

    LaunchedEffect(Unit) {
        if (!permissionsGranted) {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    var isMuted by remember { mutableStateOf(false) }
    var isCameraOff by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(if (isVideo) true else appSettings.defaultSpeakerForAudio) }

    var connectionState by remember {
        mutableStateOf(if (isInitiator) WebRtcConnectionState.RINGING else WebRtcConnectionState.CONNECTING)
    }
    var remoteCallStatus by remember { mutableStateOf(if (isInitiator) "ringing" else "accepted") }
    var callDurationSeconds by remember { mutableIntStateOf(0) }
    var hasRemoteVideo by remember { mutableStateOf(false) }
    var hasRecordedHistory by remember { mutableStateOf(false) }
    var hasFinished by remember { mutableStateOf(false) }

    val localRenderer = remember(isVideo) { if (isVideo) SurfaceViewRenderer(context) else null }
    val remoteRenderer = remember(isVideo) { if (isVideo) SurfaceViewRenderer(context) else null }
    var webRtcClient by remember { mutableStateOf<WebRtcClient?>(null) }

    var remoteOfferApplied by remember { mutableStateOf(false) }
    var remoteAnswerApplied by remember { mutableStateOf(false) }

    fun finishCall(finalStatus: String) {
        if (hasFinished) return
        hasFinished = true
        coroutineScope.launch {
            if (!hasRecordedHistory) {
                hasRecordedHistory = true
                val historyStatus = when {
                    callDurationSeconds > 0 -> "completed"
                    finalStatus == "rejected" -> "rejected"
                    finalStatus == "missed" -> "missed"
                    else -> if (isInitiator) "missed" else "completed"
                }
                FamilyRepository.recordCallHistory(
                    callId = callId,
                    peerId = peerId,
                    peerName = peerName,
                    peerLocation = peerLocation,
                    callType = callType,
                    direction = if (isInitiator) "outgoing" else "incoming",
                    durationSeconds = callDurationSeconds,
                    status = historyStatus
                )
            }
            FamilyRepository.updateCallStatus(callId, finalStatus, if (isInitiator) peerId else FamilyRepository.currentUserId)
            webRtcClient?.close()
            webRtcClient = null
            onCallEnded()
        }
    }

    BackHandler {
        finishCall("ended")
    }

    // Initialize WebRTC once permissions are granted
    LaunchedEffect(permissionsGranted, callId) {
        if (!permissionsGranted) return@LaunchedEffect

        val client = WebRtcClient(
            context = context,
            isVideoCall = isVideo,
            hdVideoEnabled = appSettings.hdVideoEnabled,
            lowDataAudioMode = appSettings.lowDataAudioMode,
            defaultSpeakerOn = isSpeakerOn,
            localVideoView = localRenderer,
            remoteVideoView = remoteRenderer,
            onIceCandidate = { candidate ->
                FamilyRepository.sendIceCandidate(
                    callId = callId,
                    isCaller = isInitiator,
                    sdpMid = candidate.sdpMid ?: "",
                    sdpMLineIndex = candidate.sdpMLineIndex,
                    sdp = candidate.sdp
                )
            },
            onConnectionStateChanged = { state ->
                connectionState = state
            },
            onRemoteVideoTrack = {
                hasRemoteVideo = true
            }
        )
        webRtcClient = client
        client.initPeerConnection()
        client.startMedia()

        if (isInitiator) {
            client.createOffer { sdp ->
                coroutineScope.launch {
                    FamilyRepository.saveSdpOffer(callId, sdp.description)
                }
            }
        }
    }

    // Observe remote ICE candidates
    LaunchedEffect(webRtcClient, callId) {
        val client = webRtcClient ?: return@LaunchedEffect
        FamilyRepository.observeIceCandidates(callId, isInitiator).collect { candidate ->
            client.addIceCandidate(candidate)
        }
    }

    // Observe Firebase call signaling state
    LaunchedEffect(callId, webRtcClient) {
        FamilyRepository.observeCallStatus(callId).collectLatest { call ->
            if (call == null) return@collectLatest
            remoteCallStatus = call.status

            when (call.status) {
                "ended", "rejected", "missed", "busy" -> {
                    finishCall(call.status)
                    return@collectLatest
                }
                "accepted" -> {
                    if (connectionState == WebRtcConnectionState.RINGING) {
                        connectionState = WebRtcConnectionState.CONNECTING
                    }
                }
            }

            val client = webRtcClient ?: return@collectLatest
            if (!isInitiator && !remoteOfferApplied && !call.sdpOffer.isNullOrBlank()) {
                remoteOfferApplied = true
                client.setRemoteDescriptionAndDrainCandidates(
                    SessionDescription(SessionDescription.Type.OFFER, call.sdpOffer)
                ) {
                    client.createAnswer { answerSdp ->
                        coroutineScope.launch {
                            FamilyRepository.saveSdpAnswer(callId, answerSdp.description)
                        }
                    }
                }
            } else if (isInitiator && !remoteAnswerApplied && !call.sdpAnswer.isNullOrBlank()) {
                remoteAnswerApplied = true
                client.setRemoteDescriptionAndDrainCandidates(
                    SessionDescription(SessionDescription.Type.ANSWER, call.sdpAnswer)
                )
            }
        }
    }

    // 45-second ringing timeout -> missed call
    LaunchedEffect(isInitiator, remoteCallStatus) {
        if (isInitiator && remoteCallStatus == "ringing") {
            delay(45_000L)
            if (remoteCallStatus == "ringing" && !hasFinished) {
                finishCall("missed")
            }
        }
    }

    // Call duration timer while connected
    LaunchedEffect(connectionState) {
        if (connectionState == WebRtcConnectionState.CONNECTED) {
            while (true) {
                delay(1000L)
                callDurationSeconds += 1
            }
        }
    }

    // Ensure WebRTC resources are always released if composable leaves composition
    DisposableEffect(callId) {
        onDispose {
            webRtcClient?.close()
            webRtcClient = null
        }
    }

    if (!permissionsGranted) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SoftMistBackground)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(cornerRadius = 26.dp) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Outlined.MicOff,
                        contentDescription = null,
                        tint = CrimsonRed,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (isVideo) "Microphone & Camera Required" else "Microphone Required",
                        style = MaterialTheme.typography.titleLarge,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (permissionDenied)
                            "Permission was denied. Enable it in Android Settings or retry to continue your call."
                        else
                            "Eagle Family Call needs audio${if (isVideo) " and camera" else ""} access to connect this call.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateGray,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { permissionLauncher.launch(requiredPermissions) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        Text("Allow Access")
                    }
                    if (permissionDenied) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Open App Settings")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { finishCall("ended") }) {
                        Text("End Call", color = CrimsonRed)
                    }
                }
            }
        }
        return
    }

    val statusDisplay = when {
        connectionState == WebRtcConnectionState.CONNECTED -> {
            val mins = callDurationSeconds / 60
            val secs = callDurationSeconds % 60
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
        connectionState == WebRtcConnectionState.RECONNECTING -> "Reconnecting..."
        connectionState == WebRtcConnectionState.FAILED -> "Network Interrupted"
        remoteCallStatus == "ringing" && isInitiator -> "Ringing..."
        else -> "Connecting..."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (isVideo) Brush.verticalGradient(listOf(Color(0xFF060E1C), Color(0xFF0B1A33)))
                else Brush.verticalGradient(listOf(PureWhite, ElectricBlueSoft.copy(alpha = 0.55f), SoftMistBackground))
            )
    ) {
        if (isVideo) {
            if (remoteRenderer != null) {
                AndroidView(
                    factory = { remoteRenderer },
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (!hasRemoteVideo) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        UserAvatar(name = peerName, size = 96.dp)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = statusDisplay,
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Local Video Picture-in-Picture Preview
            if (localRenderer != null && !isCameraOff) {
                Box(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(top = 18.dp, end = 18.dp)
                        .size(110.dp, 156.dp)
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.5.dp, PureWhite.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .background(EagleNavy)
                ) {
                    AndroidView(
                        factory = { localRenderer },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        } else {
            // Premium Clean White & Navy Liquid Glass Voice Call Studio
            val infiniteTransition = rememberInfiniteTransition(label = "voicePulse")
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = if (connectionState == WebRtcConnectionState.CONNECTED) 1.06f else 1.16f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "voiceAvatarPulse"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 120.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(152.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(
                                    if (connectionState == WebRtcConnectionState.CONNECTED)
                                        EmeraldSoft
                                    else
                                        ElectricBlueSoft
                                )
                        )
                        UserAvatar(name = peerName, size = 116.dp)
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.displaySmall,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (peerLocation.isNotBlank()) {
                        LocationPill(location = peerLocation)
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (connectionState == WebRtcConnectionState.CONNECTED) EmeraldSoft else PureWhite
                    ) {
                        Text(
                            text = statusDisplay,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (connectionState == WebRtcConnectionState.CONNECTED) EmeraldGreen else ElectricBlue,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Top Header for Video Call
        if (isVideo) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = EagleNavy.copy(alpha = 0.68f),
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 18.dp, top = 18.dp)
                    .align(Alignment.TopStart)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = statusDisplay,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Floating Liquid Glass Call Controls Dock
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 22.dp)
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(32.dp),
            color = if (isVideo) EagleNavy.copy(alpha = 0.78f) else PureWhite.copy(alpha = 0.92f),
            shadowElevation = 14.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallControlCircle(
                    icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = if (isMuted) "Unmute" else "Mute",
                    active = isMuted,
                    isDarkSurface = isVideo,
                    activeColor = CrimsonRed,
                    onClick = {
                        isMuted = !isMuted
                        webRtcClient?.toggleMute(isMuted)
                    },
                    testTag = "call_mute_button"
                )

                if (isVideo) {
                    CallControlCircle(
                        icon = if (isCameraOff) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                        label = "Camera",
                        active = isCameraOff,
                        isDarkSurface = true,
                        activeColor = CrimsonRed,
                        onClick = {
                            isCameraOff = !isCameraOff
                            webRtcClient?.toggleCamera(isCameraOff)
                        },
                        testTag = "call_camera_toggle_button"
                    )

                    CallControlCircle(
                        icon = Icons.Filled.Cameraswitch,
                        label = "Flip",
                        active = false,
                        isDarkSurface = true,
                        activeColor = ElectricBlue,
                        onClick = { webRtcClient?.switchCamera() },
                        testTag = "call_switch_camera_button"
                    )
                }

                CallControlCircle(
                    icon = if (isSpeakerOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeDown,
                    label = "Speaker",
                    active = isSpeakerOn,
                    isDarkSurface = isVideo,
                    activeColor = ElectricBlue,
                    onClick = {
                        isSpeakerOn = !isSpeakerOn
                        webRtcClient?.setSpeaker(isSpeakerOn)
                    },
                    testTag = "call_speaker_button"
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { finishCall("ended") },
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(CrimsonRed)
                            .testTag("call_end_button")
                    ) {
                        Icon(
                            Icons.Filled.CallEnd,
                            contentDescription = "End Call",
                            tint = PureWhite,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "End",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isVideo) PureWhite else CrimsonRed
                    )
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    isDarkSurface: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val bgColor = when {
        active -> activeColor
        isDarkSurface -> PureWhite.copy(alpha = 0.16f)
        else -> SoftMistBackground
    }
    val iconTint = when {
        active -> PureWhite
        isDarkSurface -> PureWhite
        else -> EagleNavy
    }
    val labelTint = if (isDarkSurface) PureWhite.copy(alpha = 0.85f) else SlateGray

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(bgColor)
                .testTag(testTag)
        ) {
            Icon(icon, contentDescription = label, tint = iconTint)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = labelTint)
    }
}
