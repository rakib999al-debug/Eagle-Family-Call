package com.eagle.familycall.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eagle.familycall.data.AppSettings
import com.eagle.familycall.data.AuthResultState
import com.eagle.familycall.data.FamilyRepository
import com.eagle.familycall.data.SettingsRepository
import com.eagle.familycall.model.CallHistoryItem
import com.eagle.familycall.model.ContactRequest
import com.eagle.familycall.model.IncomingCallIndex
import com.eagle.familycall.model.ProfileLoadState
import com.eagle.familycall.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

sealed class AppSessionState {
    data object Loading : AppSessionState()
    data object Unauthenticated : AppSessionState()
    data class PendingApproval(val user: User) : AppSessionState()
    data class Authenticated(val user: User) : AppSessionState()
}

class EagleViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application.applicationContext)

    val appSettings: StateFlow<AppSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _sessionState = MutableStateFlow<AppSessionState>(AppSessionState.Loading)
    val sessionState: StateFlow<AppSessionState> = _sessionState.asStateFlow()

    private val _profileState = MutableStateFlow<ProfileLoadState>(ProfileLoadState.Loading)
    val profileState: StateFlow<ProfileLoadState> = _profileState.asStateFlow()

    private val _contacts = MutableStateFlow<List<User>>(emptyList())
    val contacts: StateFlow<List<User>> = _contacts.asStateFlow()

    private val _incomingRequests = MutableStateFlow<List<ContactRequest>>(emptyList())
    val incomingRequests: StateFlow<List<ContactRequest>> = _incomingRequests.asStateFlow()

    private val _callHistory = MutableStateFlow<List<CallHistoryItem>>(emptyList())
    val callHistory: StateFlow<List<CallHistoryItem>> = _callHistory.asStateFlow()

    private val _pendingApprovals = MutableStateFlow<List<User>>(emptyList())
    val pendingApprovals: StateFlow<List<User>> = _pendingApprovals.asStateFlow()

    private val _allApprovedUsers = MutableStateFlow<List<User>>(emptyList())
    val allApprovedUsers: StateFlow<List<User>> = _allApprovedUsers.asStateFlow()

    private val _incomingCall = MutableStateFlow<IncomingCallIndex?>(null)
    val incomingCall: StateFlow<IncomingCallIndex?> = _incomingCall.asStateFlow()

    private val _activeCallId = MutableStateFlow<String?>(null)
    val activeCallId: StateFlow<String?> = _activeCallId.asStateFlow()

    private var userCollectorsJob: Job? = null

    init {
        bootstrapSession()
    }

    fun bootstrapSession() {
        viewModelScope.launch {
            val uid = FamilyRepository.currentUserId
            if (uid == null) {
                _sessionState.value = AppSessionState.Unauthenticated
                return@launch
            }
            val result = FamilyRepository.ensureCurrentUserProfile()
            result.onSuccess { user ->
                if (user.approved || FamilyRepository.isAdminUser(user)) {
                    _profileState.value = ProfileLoadState.Ready(user)
                    _sessionState.value = AppSessionState.Authenticated(user)
                    FamilyRepository.setupPresence(user.uid, appSettings.value.showOnlineStatus)
                    startUserCollectors(user.uid, FamilyRepository.isAdminUser(user))
                } else {
                    _profileState.value = ProfileLoadState.Ready(user)
                    _sessionState.value = AppSessionState.PendingApproval(user)
                    observePendingStatus(user.uid)
                }
            }.onFailure { err ->
                _profileState.value = ProfileLoadState.Error(err.localizedMessage ?: "Failed to load profile")
                _sessionState.value = AppSessionState.Unauthenticated
            }
        }
    }

    fun refreshProfile() {
        val uid = FamilyRepository.currentUserId ?: return
        viewModelScope.launch {
            _profileState.value = ProfileLoadState.Loading
            FamilyRepository.ensureCurrentUserProfile()
                .onSuccess { user ->
                    _profileState.value = ProfileLoadState.Ready(user)
                    if (user.approved || FamilyRepository.isAdminUser(user)) {
                        if (_sessionState.value !is AppSessionState.Authenticated) {
                            _sessionState.value = AppSessionState.Authenticated(user)
                            FamilyRepository.setupPresence(uid, appSettings.value.showOnlineStatus)
                            startUserCollectors(uid, FamilyRepository.isAdminUser(user))
                        }
                    } else {
                        _sessionState.value = AppSessionState.PendingApproval(user)
                    }
                }
                .onFailure {
                    _profileState.value = ProfileLoadState.Error(it.localizedMessage ?: "Network error")
                }
        }
    }

    private fun observePendingStatus(uid: String) {
        userCollectorsJob?.cancel()
        userCollectorsJob = viewModelScope.launch {
            FamilyRepository.observeCurrentUserProfile(uid).collect { state ->
                _profileState.value = state
                if (state is ProfileLoadState.Ready) {
                    val user = state.user
                    if (user.approved || FamilyRepository.isAdminUser(user)) {
                        _sessionState.value = AppSessionState.Authenticated(user)
                        FamilyRepository.setupPresence(user.uid, appSettings.value.showOnlineStatus)
                        startUserCollectors(user.uid, FamilyRepository.isAdminUser(user))
                    } else {
                        _sessionState.value = AppSessionState.PendingApproval(user)
                    }
                }
            }
        }
    }

    private fun startUserCollectors(uid: String, isAdmin: Boolean) {
        userCollectorsJob?.cancel()
        userCollectorsJob = viewModelScope.launch {
            launch {
                FamilyRepository.observeCurrentUserProfile(uid).collect { state ->
                    _profileState.value = state
                    if (state is ProfileLoadState.Ready) {
                        val user = state.user
                        if (!user.approved && !FamilyRepository.isAdminUser(user)) {
                            _sessionState.value = AppSessionState.PendingApproval(user)
                        }
                    }
                }
            }
            launch {
                FamilyRepository.getMyContactsFlow(uid).collect { _contacts.value = it }
            }
            launch {
                FamilyRepository.getIncomingContactRequestsFlow(uid).collect { _incomingRequests.value = it }
            }
            launch {
                FamilyRepository.getCallHistoryFlow(uid).collect { _callHistory.value = it }
            }
            launch {
                FamilyRepository.observeIncomingCalls(uid).collect { incoming ->
                    // Ignore incoming ring if user is already in an active call
                    val active = _activeCallId.value
                    if (incoming != null && active != null && incoming.callId != active) {
                        FamilyRepository.updateCallStatus(incoming.callId, "busy", uid)
                    } else {
                        _incomingCall.value = incoming
                    }
                }
            }
            if (isAdmin) {
                launch {
                    FamilyRepository.getPendingUsersFlow().collect { _pendingApprovals.value = it }
                }
                launch {
                    FamilyRepository.getAllApprovedUsersFlow(uid).collect { _allApprovedUsers.value = it }
                }
            }
        }
    }

    suspend fun signIn(email: String, password: String): AuthResultState {
        val result = FamilyRepository.signIn(email, password)
        when (result) {
            is AuthResultState.Approved -> {
                _profileState.value = ProfileLoadState.Ready(result.user)
                _sessionState.value = AppSessionState.Authenticated(result.user)
                startUserCollectors(result.user.uid, FamilyRepository.isAdminUser(result.user))
            }
            is AuthResultState.PendingApproval -> {
                _profileState.value = ProfileLoadState.Ready(result.user)
                _sessionState.value = AppSessionState.PendingApproval(result.user)
                observePendingStatus(result.user.uid)
            }
            is AuthResultState.Error -> Unit
        }
        return result
    }

    suspend fun signUp(
        email: String,
        password: String,
        name: String,
        location: String
    ): AuthResultState {
        val result = FamilyRepository.signUp(email, password, name, location)
        when (result) {
            is AuthResultState.Approved -> {
                _profileState.value = ProfileLoadState.Ready(result.user)
                _sessionState.value = AppSessionState.Authenticated(result.user)
                startUserCollectors(result.user.uid, FamilyRepository.isAdminUser(result.user))
            }
            is AuthResultState.PendingApproval -> {
                _profileState.value = ProfileLoadState.Ready(result.user)
                _sessionState.value = AppSessionState.PendingApproval(result.user)
                observePendingStatus(result.user.uid)
            }
            is AuthResultState.Error -> Unit
        }
        return result
    }

    fun signOut() {
        userCollectorsJob?.cancel()
        userCollectorsJob = null
        _contacts.value = emptyList()
        _incomingRequests.value = emptyList()
        _callHistory.value = emptyList()
        _pendingApprovals.value = emptyList()
        _allApprovedUsers.value = emptyList()
        _incomingCall.value = null
        _activeCallId.value = null
        FamilyRepository.signOut()
        _profileState.value = ProfileLoadState.Loading
        _sessionState.value = AppSessionState.Unauthenticated
    }

    fun setActiveCallId(callId: String?) {
        _activeCallId.value = callId
    }

    fun dismissIncomingCallBanner() {
        _incomingCall.value = null
    }

    suspend fun updateProfileDetails(name: String, location: String, bio: String): Result<Unit> {
        return FamilyRepository.updateProfile(name, location, bio)
    }

    fun uploadAvatarFromUri(uri: Uri, onComplete: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val resolver = getApplication<Application>().contentResolver
                    val input = resolver.openInputStream(uri)
                        ?: return@withContext Result.failure<Unit>(Exception("Unable to read image"))
                    val original = input.use { BitmapFactory.decodeStream(it) }
                        ?: return@withContext Result.failure<Unit>(Exception("Invalid image format"))

                    val maxDim = 256
                    val scale = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
                    val targetW = (original.width * scale).toInt().coerceAtLeast(1)
                    val targetH = (original.height * scale).toInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(original, targetW, targetH, true)
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
                    if (scaled != original) scaled.recycle()
                    original.recycle()

                    val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    FamilyRepository.updateAvatarBase64(encoded)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            onComplete(result)
        }
    }

    // Settings updates
    fun setDefaultSpeakerForAudio(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setDefaultSpeakerForAudio(enabled)
    }

    fun setHdVideoEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setHdVideoEnabled(enabled)
    }

    fun setLowDataAudioMode(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setLowDataAudioMode(enabled)
    }

    fun setIncomingCallNotifications(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setIncomingCallNotifications(enabled)
    }

    fun setCallVibration(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setCallVibration(enabled)
    }

    fun setShowOnlineStatus(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setShowOnlineStatus(enabled)
        FamilyRepository.currentUserId?.let { uid ->
            FamilyRepository.setOnlineVisibility(uid, enabled)
        }
    }

    fun setGlassIntensity(value: String) = viewModelScope.launch {
        settingsRepo.setGlassIntensity(value)
    }
}
