package com.eagle.familycall

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.fcm.FamilyMessagingService
import com.eagle.familycall.model.IncomingCallIndex
import com.eagle.familycall.service.CallForegroundService
import com.eagle.familycall.ui.components.FloatingLiquidDock
import com.eagle.familycall.ui.components.MainTab
import com.eagle.familycall.ui.screens.*
import com.eagle.familycall.ui.theme.EagleFamilyCallTheme
import com.eagle.familycall.ui.theme.PureWhite
import com.eagle.familycall.ui.viewmodel.AppSessionState
import com.eagle.familycall.ui.viewmodel.EagleViewModel
import kotlinx.coroutines.launch

private sealed class OverlayRoute {
    data object None : OverlayRoute()
    data object Settings : OverlayRoute()
    data object AdminDashboard : OverlayRoute()
    data class ActiveCall(
        val callId: String,
        val peerId: String,
        val peerName: String,
        val peerLocation: String,
        val isInitiator: Boolean,
        val callType: String
    ) : OverlayRoute()
}

class MainActivity : ComponentActivity() {

    private val viewModel: EagleViewModel by viewModels()
    private val pendingNotificationCall = mutableStateOf<IncomingCallIndex?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingCallIntent(intent)

        setContent {
            EagleFamilyCallTheme {
                val sessionState by viewModel.sessionState.collectAsState()
                val incomingCallFromDb by viewModel.incomingCall.collectAsState()
                val pendingRequests by viewModel.incomingRequests.collectAsState()
                val appSettings by viewModel.appSettings.collectAsState()

                val snackbarHostState = remember { SnackbarHostState() }
                val coroutineScope = rememberCoroutineScope()

                var selectedTab by remember { mutableStateOf(MainTab.FAMILY) }
                var overlayRoute by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }

                // Android 13+ POST_NOTIFICATIONS permission prompt once authenticated
                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { }

                LaunchedEffect(sessionState) {
                    if (sessionState is AppSessionState.Authenticated &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                // Prefer real-time DB incoming call; fallback to FCM notification tap payload
                val activeIncomingCall = incomingCallFromDb ?: pendingNotificationCall.value

                fun showSnackbar(message: String) {
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(message)
                    }
                }

                fun startCallService(peerName: String, callType: String) {
                    val intent = Intent(applicationContext, CallForegroundService::class.java).apply {
                        putExtra(CallForegroundService.EXTRA_PEER_NAME, peerName)
                        putExtra(CallForegroundService.EXTRA_CALL_TYPE, callType)
                    }
                    startForegroundService(intent)
                }

                fun stopCallService() {
                    stopService(Intent(applicationContext, CallForegroundService::class.java))
                }

                fun launchOutgoingCall(peerId: String, peerName: String, peerLocation: String, callType: String) {
                    if (viewModel.activeCallId.value != null) {
                        showSnackbar("A call is already in progress")
                        return
                    }
                    coroutineScope.launch {
                        val result = FamilyRepository.createCall(
                            calleeId = peerId,
                            calleeName = peerName,
                            calleeLocation = peerLocation,
                            callType = callType
                        )
                        result.onSuccess { callId ->
                            viewModel.setActiveCallId(callId)
                            startCallService(peerName, callType)
                            overlayRoute = OverlayRoute.ActiveCall(
                                callId = callId,
                                peerId = peerId,
                                peerName = peerName,
                                peerLocation = peerLocation,
                                isInitiator = true,
                                callType = callType
                            )
                        }.onFailure { err ->
                            showSnackbar(err.localizedMessage ?: "Failed to start call")
                        }
                    }
                }

                when (val route = overlayRoute) {
                    is OverlayRoute.ActiveCall -> {
                        CallScreen(
                            callId = route.callId,
                            peerId = route.peerId,
                            peerName = route.peerName,
                            peerLocation = route.peerLocation,
                            isInitiator = route.isInitiator,
                            callType = route.callType,
                            appSettings = appSettings,
                            onCallEnded = {
                                stopCallService()
                                viewModel.setActiveCallId(null)
                                overlayRoute = OverlayRoute.None
                            }
                        )
                    }
                    is OverlayRoute.Settings -> {
                        BackHandler { overlayRoute = OverlayRoute.None }
                        SettingsScreen(
                            viewModel = viewModel,
                            onBack = { overlayRoute = OverlayRoute.None }
                        )
                    }
                    is OverlayRoute.AdminDashboard -> {
                        BackHandler { overlayRoute = OverlayRoute.None }
                        AdminDashboardScreen(
                            viewModel = viewModel,
                            onBack = { overlayRoute = OverlayRoute.None }
                        )
                    }
                    OverlayRoute.None -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when (val state = sessionState) {
                                AppSessionState.Loading -> SplashScreen()
                                AppSessionState.Unauthenticated -> AuthScreen(viewModel = viewModel)
                                is AppSessionState.PendingApproval -> {
                                    PendingApprovalScreen(user = state.user, viewModel = viewModel)
                                }
                                is AppSessionState.Authenticated -> {
                                    Scaffold(
                                        containerColor = PureWhite,
                                        snackbarHost = {
                                            SnackbarHost(
                                                hostState = snackbarHostState,
                                                modifier = Modifier.padding(bottom = 86.dp)
                                            )
                                        },
                                        bottomBar = {
                                            FloatingLiquidDock(
                                                selectedTab = selectedTab,
                                                pendingRequestCount = pendingRequests.size,
                                                onSelectTab = { selectedTab = it }
                                            )
                                        }
                                    ) { innerPadding ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(bottom = innerPadding.calculateBottomPadding() * 0f)
                                        ) {
                                            Crossfade(targetState = selectedTab, label = "mainTabs") { tab ->
                                                when (tab) {
                                                    MainTab.FAMILY -> FamilyHomeScreen(
                                                        viewModel = viewModel,
                                                        onStartCall = { peer, callType ->
                                                            launchOutgoingCall(
                                                                peerId = peer.uid,
                                                                peerName = peer.name.ifBlank { peer.email },
                                                                peerLocation = peer.location,
                                                                callType = callType
                                                            )
                                                        },
                                                        onOpenAddFamily = { selectedTab = MainTab.CONTACTS },
                                                        onOpenSettings = { overlayRoute = OverlayRoute.Settings },
                                                        onOpenAdmin = { overlayRoute = OverlayRoute.AdminDashboard },
                                                        onOpenProfile = { selectedTab = MainTab.PROFILE },
                                                        onShowMessage = ::showSnackbar
                                                    )
                                                    MainTab.CALLS -> CallsHistoryScreen(
                                                        viewModel = viewModel,
                                                        onCallPeer = { peerId, peerName, peerLoc, callType ->
                                                            launchOutgoingCall(peerId, peerName, peerLoc, callType)
                                                        }
                                                    )
                                                    MainTab.CONTACTS -> ContactsScreen(
                                                        viewModel = viewModel,
                                                        onStartCall = { peer, callType ->
                                                            launchOutgoingCall(
                                                                peerId = peer.uid,
                                                                peerName = peer.name.ifBlank { peer.email },
                                                                peerLocation = peer.location,
                                                                callType = callType
                                                            )
                                                        },
                                                        onShowMessage = ::showSnackbar
                                                    )
                                                    MainTab.PROFILE -> ProfileScreen(
                                                        viewModel = viewModel,
                                                        onOpenSettings = { overlayRoute = OverlayRoute.Settings },
                                                        onOpenAdmin = { overlayRoute = OverlayRoute.AdminDashboard },
                                                        onShowMessage = ::showSnackbar
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Full-screen Incoming Call Overlay when Authenticated and not already in a call
                            if (sessionState is AppSessionState.Authenticated &&
                                activeIncomingCall != null &&
                                viewModel.activeCallId.value == null
                            ) {
                                IncomingCallDialog(
                                    call = activeIncomingCall,
                                    vibrationEnabled = appSettings.callVibration,
                                    onAccept = {
                                        val call = activeIncomingCall
                                        pendingNotificationCall.value = null
                                        viewModel.dismissIncomingCallBanner()
                                        viewModel.setActiveCallId(call.callId)
                                        coroutineScope.launch {
                                            FamilyRepository.updateCallStatus(
                                                callId = call.callId,
                                                status = "accepted",
                                                calleeId = FamilyRepository.currentUserId
                                            )
                                            startCallService(call.callerName, call.callType)
                                            overlayRoute = OverlayRoute.ActiveCall(
                                                callId = call.callId,
                                                peerId = call.callerId,
                                                peerName = call.callerName,
                                                peerLocation = call.callerLocation,
                                                isInitiator = false,
                                                callType = call.callType
                                            )
                                        }
                                    },
                                    onReject = {
                                        val call = activeIncomingCall
                                        pendingNotificationCall.value = null
                                        viewModel.dismissIncomingCallBanner()
                                        coroutineScope.launch {
                                            FamilyRepository.recordCallHistory(
                                                callId = call.callId,
                                                peerId = call.callerId,
                                                peerName = call.callerName,
                                                peerLocation = call.callerLocation,
                                                callType = call.callType,
                                                direction = "incoming",
                                                durationSeconds = 0,
                                                status = "rejected"
                                            )
                                            FamilyRepository.updateCallStatus(
                                                callId = call.callId,
                                                status = "rejected",
                                                calleeId = FamilyRepository.currentUserId
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingCallIntent(intent)
    }

    private fun handleIncomingCallIntent(intent: Intent?) {
        val callId = intent?.getStringExtra(FamilyMessagingService.EXTRA_INCOMING_CALL_ID) ?: return
        val callerId = intent.getStringExtra(FamilyMessagingService.EXTRA_INCOMING_CALLER_ID) ?: ""
        val callerName = intent.getStringExtra(FamilyMessagingService.EXTRA_INCOMING_CALLER_NAME) ?: "Family Member"
        val callType = intent.getStringExtra(FamilyMessagingService.EXTRA_INCOMING_CALL_TYPE) ?: "audio"
        pendingNotificationCall.value = IncomingCallIndex(
            callId = callId,
            callerId = callerId,
            callerName = callerName,
            callType = callType,
            status = "ringing",
            timestamp = System.currentTimeMillis()
        )
    }
}
