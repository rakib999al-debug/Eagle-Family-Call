package com.eagle.familycall.ui.screens

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.model.CallModel
import com.eagle.familycall.webrtc.WebRtcClient
import com.eagle.familycall.service.CallForegroundService
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.webrtc.IceCandidate
import org.webrtc.MediaStream
import org.webrtc.SessionDescription
import org.webrtc.SurfaceViewRenderer

@Composable
fun CallScreen(
    callId: String,
    calleeId: String?,
    peerName: String,
    isInitiator: Boolean,
    callType: String,
    onCallEnded: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isMuted by remember { mutableStateOf(false) }
    var isCameraOff by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(true) }
    var callStatusText by remember { mutableStateOf(if (isInitiator) "Calling $peerName..." else "Incoming call from $peerName...") }

    val localRenderer = remember { SurfaceViewRenderer(context) }
    val remoteRenderer = remember { SurfaceViewRenderer(context) }
    var webRtcClient by remember { mutableStateOf<WebRtcClient?>(null) }
    var iceCandidateListener by remember {
        mutableStateOf<com.google.firebase.database.ChildEventListener?>(null)
    }
    var answerCreatedFor by remember { mutableStateOf<String?>(null) }
    var answerAppliedFor by remember { mutableStateOf<String?>(null) }

    // Permissions launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.RECORD_AUDIO] == true &&
            (callType != "video" || permissions[Manifest.permission.CAMERA] == true)
        if (granted) {
            val serviceIntent = Intent(context, CallForegroundService::class.java)
                .putExtra("callType", callType)
            ContextCompat.startForegroundService(context, serviceIntent)
            val client = WebRtcClient(
                context = context,
                localVideoView = if (callType == "video") localRenderer else null,
                remoteVideoView = if (callType == "video") remoteRenderer else null,
                onIceCandidate = { candidate ->
                    FamilyRepository.sendIceCandidate(callId, isInitiator, candidate)
                },
                onRemoteStreamAdded = { stream ->
                    callStatusText = "Connected"
                }
            )
            webRtcClient = client
            client.initPeerConnection(isInitiator, callId)
            client.startMedia(callType == "video")

            if (isInitiator) {
                client.createOffer { sdp ->
                    coroutineScope.launch {
                        FamilyRepository.saveSdpOffer(callId, sdp.description)
                    }
                }
            } else {
                // Fetch offer and set remote description
                coroutineScope.launch {
                    // Handled via observation below
                }
            }

            iceCandidateListener = FamilyRepository.observeIceCandidates(callId, isInitiator) { candidate ->
                client.addIceCandidate(candidate)
            }
        } else {
            callStatusText = "Microphone permission is required to call"
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            if (callType == "video") {
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            } else {
                arrayOf(Manifest.permission.RECORD_AUDIO)
            }
        )
    }

    // Observe call state and SDP
    LaunchedEffect(callId, webRtcClient) {
        FamilyRepository.observeCallStatus(callId).collectLatest { call ->
            if (call == null) {
                callStatusText = "Waiting for call details..."
            } else if (call.status == "ended" || call.status == "rejected" || call.status == "cancelled" || call.status == "missed") {
                webRtcClient?.close()
                onCallEnded()
            } else if (!isInitiator && call.status == "accepted" && call.sdpOffer != null &&
                webRtcClient != null && answerCreatedFor != call.sdpOffer
            ) {
                answerCreatedFor = call.sdpOffer
                webRtcClient?.setRemoteDescription(
                    SessionDescription(SessionDescription.Type.OFFER, call.sdpOffer)
                ) {
                    webRtcClient?.createAnswer { sdp ->
                        coroutineScope.launch {
                            FamilyRepository.saveSdpAnswer(callId, sdp.description)
                        }
                    }
                }
            } else if (isInitiator && call.sdpAnswer != null && webRtcClient != null &&
                answerAppliedFor != call.sdpAnswer
            ) {
                answerAppliedFor = call.sdpAnswer
                webRtcClient?.setRemoteDescription(
                    SessionDescription(SessionDescription.Type.ANSWER, call.sdpAnswer)
                )
                callStatusText = "Connecting..."
            } else if (call.status == "accepted") {
                callStatusText = "Connecting..."
            }
        }
    }

    DisposableEffect(callId) {
        onDispose {
            iceCandidateListener?.let {
                FamilyRepository.removeIceCandidateListener(callId, isInitiator, it)
            }
            webRtcClient?.close()
            context.stopService(Intent(context, CallForegroundService::class.java))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (callType == "video") {
            // Remote Video Fullscreen
            AndroidView(
                factory = { remoteRenderer },
                modifier = Modifier.fillMaxSize()
            )

            // Local Video Floating Box
            Box(
                modifier = Modifier
                    .size(120.dp, 160.dp)
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.DarkGray)
            ) {
                AndroidView(
                    factory = { localRenderer },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Call Control Overlay
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header: Peer Name & Status
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = callStatusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.LightGray
                )
            }

            // Bottom Actions: Mute, Camera, Speaker, End Call
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mute Mic
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        webRtcClient?.toggleMute(isMuted)
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .background(if (isMuted) Color.Red else Color.White.copy(alpha = 0.2f), CircleShape)
                ) {
                    Icon(
                        if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Mute",
                        tint = Color.White
                    )
                }

                if (callType == "video") {
                    // Toggle Camera
                    IconButton(
                        onClick = {
                            isCameraOff = !isCameraOff
                            webRtcClient?.toggleCamera(isCameraOff)
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .background(if (isCameraOff) Color.Red else Color.White.copy(alpha = 0.2f), CircleShape)
                    ) {
                        Icon(
                            if (isCameraOff) Icons.Default.VideocamOff else Icons.Default.Videocam,
                            contentDescription = "Camera",
                            tint = Color.White
                        )
                    }

                    // Switch Camera
                    IconButton(
                        onClick = { webRtcClient?.switchCamera() },
                        modifier = Modifier
                            .size(56.dp)
                            .background(Color.White.copy(alpha = 0.2f), CircleShape)
                    ) {
                        Icon(
                            Icons.Default.SwitchCamera,
                            contentDescription = "Switch Camera",
                            tint = Color.White
                        )
                    }
                }

                // Speaker
                IconButton(
                    onClick = {
                        isSpeakerOn = !isSpeakerOn
                        webRtcClient?.setSpeaker(isSpeakerOn)
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .background(if (isSpeakerOn) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.2f), CircleShape)
                    ) {
                    Icon(
                        if (isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = "Speaker",
                        tint = Color.White
                    )
                }

                // End Call
                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            FamilyRepository.updateCallStatus(callId, "ended")
                            webRtcClient?.close()
                            onCallEnded()
                        }
                    },
                    modifier = Modifier
                        .size(64.dp)
                        .background(Color(0xFFEF4444), CircleShape)
                ) {
                    Icon(
                        Icons.Default.CallEnd,
                        contentDescription = "End Call",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
