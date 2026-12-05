package com.eagle.familycall.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.model.ContactRequest
import com.eagle.familycall.model.FamilySearchResult
import com.eagle.familycall.model.User
import com.eagle.familycall.ui.components.LiquidGlassCard
import com.eagle.familycall.ui.components.LocationPill
import com.eagle.familycall.ui.components.UserAvatar
import com.eagle.familycall.ui.theme.*
import com.eagle.familycall.ui.viewmodel.EagleViewModel
import kotlinx.coroutines.launch

@Composable
fun ContactsScreen(
    viewModel: EagleViewModel,
    onStartCall: (User, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val contacts by viewModel.contacts.collectAsState()
    val requests by viewModel.incomingRequests.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResult by remember { mutableStateOf<FamilySearchResult?>(null) }
    var contactToRemove by remember { mutableStateOf<User?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PureWhite)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Family Contacts",
                style = MaterialTheme.typography.displaySmall,
                color = EagleNavy,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Search by permanent Family ID or manage requests",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateGray
            )
        }

        // Find by Family ID Card
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                glassIntensity = settings.glassSurfaceIntensity
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Find Family by ID",
                        style = MaterialTheme.typography.titleMedium,
                        color = EagleNavy,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it.uppercase()
                                if (it.isBlank()) searchResult = null
                            },
                            placeholder = { Text("EAGLE-123456") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_family_id_input")
                        )
                        Button(
                            onClick = {
                                if (searchQuery.isBlank()) return@Button
                                isSearching = true
                                coroutineScope.launch {
                                    searchResult = FamilyRepository.searchFamilyByEagleId(searchQuery)
                                    isSearching = false
                                }
                            },
                            enabled = !isSearching,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("search_family_id_button")
                        ) {
                            if (isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = PureWhite,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Find")
                            }
                        }
                    }

                    searchResult?.let { result ->
                        Spacer(modifier = Modifier.height(12.dp))
                        when (result) {
                            is FamilySearchResult.Found -> {
                                val found = result.user
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SoftMistBackground,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(
                                            name = found.name.ifBlank { found.email },
                                            avatarBase64 = found.avatarBase64,
                                            size = 44.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = found.name.ifBlank { found.email },
                                                style = MaterialTheme.typography.titleMedium,
                                                color = EagleNavy
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                LocationPill(found.location)
                                                Text(found.eagleId, style = MaterialTheme.typography.bodySmall, color = SlateGray)
                                            }
                                        }
                                        when {
                                            result.isAlreadyContact -> {
                                                Text("Added", color = EmeraldGreen, fontWeight = FontWeight.SemiBold)
                                            }
                                            result.isPendingRequest -> {
                                                Text("Pending", color = AmberGold, fontWeight = FontWeight.SemiBold)
                                            }
                                            else -> {
                                                Button(
                                                    onClick = {
                                                        coroutineScope.launch {
                                                            val res = FamilyRepository.sendContactRequest(found)
                                                            if (res.isSuccess) {
                                                                onShowMessage("Request sent to ${found.name}")
                                                                searchResult = FamilySearchResult.Found(found, false, true)
                                                            } else {
                                                                onShowMessage(res.exceptionOrNull()?.localizedMessage ?: "Failed")
                                                            }
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                                                ) {
                                                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Add")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            FamilySearchResult.NotFound -> {
                                Text("No family member found with that Eagle ID.", color = CrimsonRed, style = MaterialTheme.typography.bodySmall)
                            }
                            FamilySearchResult.CannotAddSelf -> {
                                Text("That is your own Family ID.", color = AmberGold, style = MaterialTheme.typography.bodySmall)
                            }
                            FamilySearchResult.NotApproved -> {
                                Text("This member's account is still pending admin approval.", color = AmberGold, style = MaterialTheme.typography.bodySmall)
                            }
                            is FamilySearchResult.Error -> {
                                Text(result.message, color = CrimsonRed, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // Incoming Contact Requests
        if (requests.isNotEmpty()) {
            item {
                Text(
                    text = "Contact Requests (${requests.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = EagleNavy,
                    fontWeight = FontWeight.Bold
                )
            }
            items(requests, key = { it.requestId }) { req ->
                ContactRequestItemCard(
                    request = req,
                    glassIntensity = settings.glassSurfaceIntensity,
                    onAccept = {
                        coroutineScope.launch {
                            FamilyRepository.acceptContactRequest(req)
                            onShowMessage("${req.senderName} added to contacts")
                        }
                    },
                    onReject = {
                        coroutineScope.launch {
                            FamilyRepository.rejectContactRequest(req.requestId)
                        }
                    }
                )
            }
        }

        // Saved Family Contacts
        item {
            Text(
                text = "My Family (${contacts.size})",
                style = MaterialTheme.typography.titleMedium,
                color = EagleNavy,
                fontWeight = FontWeight.Bold
            )
        }

        if (contacts.isEmpty()) {
            item {
                LiquidGlassCard(cornerRadius = 20.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Outlined.PeopleOutline, contentDescription = null, tint = MutedGray, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Your family list is empty", color = EagleNavy, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Enter a relative's Family ID above to connect.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateGray
                        )
                    }
                }
            }
        } else {
            items(contacts, key = { it.uid }) { member ->
                Column {
                    FamilyContactCallCard(
                        member = member,
                        glassIntensity = settings.glassSurfaceIntensity,
                        onAudioCall = { onStartCall(member, "audio") },
                        onVideoCall = { onStartCall(member, "video") }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { contactToRemove = member }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = SlateGray, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove", color = SlateGray, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    contactToRemove?.let { target ->
        AlertDialog(
            onDismissRequest = { contactToRemove = null },
            containerColor = PureWhite,
            title = { Text("Remove Contact", color = EagleNavy, fontWeight = FontWeight.Bold) },
            text = { Text("Remove ${target.name.ifBlank { target.email }} from your family contacts?", color = SlateGray) },
            confirmButton = {
                Button(
                    onClick = {
                        coroutineScope.launch {
                            FamilyRepository.removeContact(target.uid)
                            onShowMessage("Removed ${target.name}")
                            contactToRemove = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { contactToRemove = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ContactRequestItemCard(
    request: ContactRequest,
    glassIntensity: String,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    LiquidGlassCard(
        cornerRadius = 20.dp,
        glassIntensity = glassIntensity
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(name = request.senderName, size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.senderName,
                    style = MaterialTheme.typography.titleMedium,
                    color = EagleNavy,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${request.senderEagleId} • ${request.senderLocation.ifBlank { "Family" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateGray
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = onReject,
                    modifier = Modifier
                        .size(40.dp)
                        .background(CrimsonSoft, RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Decline", tint = CrimsonRed)
                }
                IconButton(
                    onClick = onAccept,
                    modifier = Modifier
                        .size(40.dp)
                        .background(EmeraldSoft, RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Accept", tint = EmeraldGreen)
                }
            }
        }
    }
}
