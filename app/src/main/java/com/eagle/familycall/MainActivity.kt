
package com.eagle.familycall

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.model.CallModel
import com.eagle.familycall.service.CallForegroundService
import com.eagle.familycall.ui.screens.*
import com.eagle.familycall.ui.theme.EagleFamilyCallTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            EagleFamilyCallTheme {

                val navController = rememberNavController()

                var currentUser by remember {
                    mutableStateOf(FamilyRepository.currentUserId)
                }

                val startDestination =
                    if (currentUser != null) "contacts" else "auth"

                var incomingCall by remember {
                    mutableStateOf<CallModel?>(null)
                }

                val coroutineScope = rememberCoroutineScope()

                val notificationPermissionLauncher =
                    rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { }

                LaunchedEffect(Unit) {
                    if (
                        Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    }
                }

                // Observe incoming calls
                LaunchedEffect(currentUser) {

                    val userId = currentUser

                    if (userId != null) {

                        com.google.firebase.messaging.FirebaseMessaging
                            .getInstance()
                            .token
                            .addOnSuccessListener { token ->
                                FamilyRepository.saveFcmToken(token)
                            }

                        FamilyRepository.observeIncomingCalls(userId)
                            .collectLatest { call ->
                                incomingCall = call
                            }
                    }
                }

                // Handle notification call
                LaunchedEffect(currentUser) {

                    val userId = currentUser
                    val callIdFromNotification =
                        intent.getStringExtra("callId")

                    if (
                        userId != null &&
                        !callIdFromNotification.isNullOrBlank()
                    ) {
                        incomingCall =
                            FamilyRepository.getCall(callIdFromNotification)

                        intent.removeExtra("callId")
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {

                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {

                        NavHost(
                            navController = navController,
                            startDestination = startDestination
                        ) {

                            composable("auth") {

                                AuthScreen(
                                    onAuthenticated = {
                                        currentUser =
                                            FamilyRepository.currentUserId

                                        navController.navigate("contacts") {
                                            popUpTo("auth") {
                                                inclusive = true
                                            }
                                        }
                                    },
                                    onPendingApproval = {
                                        navController.navigate("pending_approval") {
                                            popUpTo("auth") {
                                                inclusive = true
                                            }
                                        }
                                    }
                                )
                            }

                            composable("pending_approval") {

                                PendingApprovalScreen(
                                    onSignOut = {
                                        currentUser = null

                                        navController.navigate("auth") {
                                            popUpTo("pending_approval") {
                                                inclusive = true
                                            }
                                        }
                                    }
                                )
                            }

                            composable("contacts") {

                                ContactListScreen(

                                    onStartCall = {
                                        calleeId,
                                        calleeName,
                                        callType ->

                                        coroutineScope.launch {

                                            val callId =
                                                FamilyRepository.createCall(
                                                    calleeId,
                                                    calleeName,
                                                    callType
                                                )

                                            navController.navigate(
                                                "call/$callId/$calleeId/${Uri.encode(calleeName)}/true/$callType"
                                            )
                                        }
                                    },

                                    onFindFamily = {
                                        navController.navigate("find_family")
                                    },

                                    onViewRequests = {
                                        navController.navigate("contact_requests")
                                    },

                                    onAdminDashboard = {
                                        navController.navigate("admin_dashboard")
                                    },

                                    onSignOut = {
                                        currentUser = null

                                        navController.navigate("auth") {
                                            popUpTo("contacts") {
                                                inclusive = true
                                            }
                                        }
                                    }
                                )
                            }

                            composable("find_family") {

                                FindFamilyScreen(
                                    onBack = {
                                        navController.popBackStack()
                                    }
                                )
                            }

                            composable("contact_requests") {

                                ContactRequestsScreen(
                                    onBack = {
                                        navController.popBackStack()
                                    }
                                )
                            }

                            composable("admin_dashboard") {

                                AdminDashboardScreen(
                                    onBack = {
                                        navController.popBackStack()
                                    }
                                )
                            }

                            composable(
                                "call/{callId}/{calleeId}/{peerName}/{isInitiator}/{callType}"
                            ) { backStackEntry ->

                                val callId =
                                    backStackEntry.arguments
                                        ?.getString("callId") ?: ""

                                val calleeId =
                                    backStackEntry.arguments
                                        ?.getString("calleeId")

                                val peerName =
                                    backStackEntry.arguments
                                        ?.getString("peerName") ?: "Family"

                                val isInitiator =
                                    backStackEntry.arguments
                                        ?.getString("isInitiator")
                                        ?.toBoolean() ?: true

                                val callType =
                                    backStackEntry.arguments
                                        ?.getString("callType") ?: "video"

                                CallScreen(
                                    callId = callId,
                                    calleeId = calleeId,
                                    peerName = peerName,
                                    isInitiator = isInitiator,
                                    callType = callType,

                                    onCallEnded = {
                                        stopService(
                                            Intent(
                                                applicationContext,
                                                CallForegroundService::class.java
                                            )
                                        )

                                        navController.popBackStack(
                                            "contacts",
                                            false
                                        )
                                    }
                                )
                            }
                        }

                        // Incoming Call Overlay

                        if (incomingCall != null) {

                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {

                                IncomingCallDialog(

                                    call = incomingCall!!,

                                    onAccept = {

                                        val call = incomingCall!!
                                        incomingCall = null

                                        coroutineScope.launch {

                                            FamilyRepository.updateCallStatus(
                                                call.callId,
                                                "accepted"
                                            )

                                            navController.navigate(
                                                "call/${call.callId}/${call.callerId}/${Uri.encode(call.callerName)}/false/${call.callType}"
                                            )
                                        }
                                    },

                                    onReject = {

                                        val call = incomingCall!!
                                        incomingCall = null

                                        coroutineScope.launch {

                                            FamilyRepository.updateCallStatus(
                                                call.callId,
                                                "rejected"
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
}
