package com.eagle.familycall.webrtc

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import com.example.BuildConfig
import org.webrtc.*
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

enum class WebRtcConnectionState {
    INITIALIZING,
    RINGING,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    FAILED,
    CLOSED
}

class WebRtcClient(
    private val context: Context,
    private val isVideoCall: Boolean,
    private val hdVideoEnabled: Boolean = true,
    private val lowDataAudioMode: Boolean = false,
    private val defaultSpeakerOn: Boolean = isVideoCall,
    private val localVideoView: SurfaceViewRenderer?,
    private val remoteVideoView: SurfaceViewRenderer?,
    private val onIceCandidate: (IceCandidate) -> Unit,
    private val onConnectionStateChanged: (WebRtcConnectionState) -> Unit,
    private val onRemoteVideoTrack: (VideoTrack) -> Unit = {}
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val eglBase: EglBase = EglBase.create()
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private var localAudioTrack: AudioTrack? = null
    private var localVideoTrack: VideoTrack? = null
    private var localAudioSource: AudioSource? = null
    private var localVideoSource: VideoSource? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private val isClosed = AtomicBoolean(false)
    private val isRemoteDescriptionSet = AtomicBoolean(false)
    private val pendingRemoteCandidates = CopyOnWriteArrayList<IceCandidate>()
    private var renderersInitialized = false

    init {
        initFactory()
        initAudioManager()
        initNetworkMonitor()
    }

    private fun initFactory() {
        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
    }

    private fun initAudioManager() {
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener { }
            .build()
        audioFocusRequest = focusReq
        audioManager?.requestAudioFocus(focusReq)
        audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager?.isSpeakerphoneOn = defaultSpeakerOn
    }

    private fun initNetworkMonitor() {
        try {
            connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (!isClosed.get()) {
                        val iceState = peerConnection?.iceConnectionState()
                        if (iceState == PeerConnection.IceConnectionState.DISCONNECTED ||
                            iceState == PeerConnection.IceConnectionState.FAILED
                        ) {
                            peerConnection?.restartIce()
                        }
                    }
                }

                override fun onLost(network: Network) {
                    if (!isClosed.get()) {
                        mainHandler.post {
                            onConnectionStateChanged(WebRtcConnectionState.RECONNECTING)
                        }
                    }
                }
            }
            networkCallback = callback
            connectivityManager?.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
        }
    }

    fun initPeerConnection() {
        val iceServers = buildIceServers()
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            iceTransportsType = PeerConnection.IceTransportsType.ALL
        }

        peerConnection = peerConnectionFactory?.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                if (isClosed.get() || state == null) return
                val mapped = when (state) {
                    PeerConnection.IceConnectionState.NEW -> WebRtcConnectionState.INITIALIZING
                    PeerConnection.IceConnectionState.CHECKING -> WebRtcConnectionState.CONNECTING
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> WebRtcConnectionState.CONNECTED
                    PeerConnection.IceConnectionState.DISCONNECTED -> WebRtcConnectionState.RECONNECTING
                    PeerConnection.IceConnectionState.FAILED -> WebRtcConnectionState.FAILED
                    PeerConnection.IceConnectionState.CLOSED -> WebRtcConnectionState.CLOSED
                }
                mainHandler.post { onConnectionStateChanged(mapped) }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}

            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null && !isClosed.get()) {
                    onIceCandidate(candidate)
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

            override fun onAddStream(stream: MediaStream?) {
                if (stream != null && stream.videoTracks.isNotEmpty()) {
                    val track = stream.videoTracks[0]
                    attachRemoteVideoTrack(track)
                }
            }

            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    attachRemoteVideoTrack(track)
                }
            }
        })
    }

    private fun attachRemoteVideoTrack(track: VideoTrack) {
        mainHandler.post {
            if (!isClosed.get()) {
                track.setEnabled(true)
                remoteVideoView?.let { track.addSink(it) }
                onRemoteVideoTrack(track)
            }
        }
    }

    private fun buildIceServers(): List<PeerConnection.IceServer> {
        val servers = mutableListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer()
        )
        if (BuildConfig.TURN_URL.isNotBlank()) {
            val builder = PeerConnection.IceServer.builder(BuildConfig.TURN_URL)
            if (BuildConfig.TURN_USERNAME.isNotBlank()) {
                builder.setUsername(BuildConfig.TURN_USERNAME)
            }
            if (BuildConfig.TURN_CREDENTIAL.isNotBlank()) {
                builder.setPassword(BuildConfig.TURN_CREDENTIAL)
            }
            servers.add(builder.createIceServer())
        }
        return servers
    }

    fun startMedia() {
        if (isClosed.get()) return

        if (isVideoCall && !renderersInitialized) {
            renderersInitialized = true
            localVideoView?.let { renderer ->
                renderer.init(eglBase.eglBaseContext, null)
                renderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                renderer.setMirror(true)
                renderer.setZOrderMediaOverlay(true)
                renderer.setEnableHardwareScaler(true)
            }
            remoteVideoView?.let { renderer ->
                renderer.init(eglBase.eglBaseContext, null)
                renderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                renderer.setMirror(false)
                renderer.setEnableHardwareScaler(true)
            }
        }

        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
        }

        val audioSource = peerConnectionFactory?.createAudioSource(audioConstraints)
        localAudioSource = audioSource
        val audioTrack = peerConnectionFactory?.createAudioTrack("EAGLE_AUDIO_0", audioSource)
        audioTrack?.setEnabled(true)
        localAudioTrack = audioTrack
        if (audioTrack != null) {
            val sender = peerConnection?.addTrack(audioTrack, listOf("EAGLE_STREAM"))
            if (lowDataAudioMode && sender != null) {
                try {
                    val params = sender.parameters
                    params.encodings.forEach { it.maxBitrateBps = 24_000 }
                    sender.parameters = params
                } catch (_: Exception) {
                }
            }
        }

        if (isVideoCall) {
            val capturer = createCameraCapturer()
            if (capturer != null) {
                videoCapturer = capturer
                val helper = SurfaceTextureHelper.create("EagleCaptureThread", eglBase.eglBaseContext)
                surfaceTextureHelper = helper
                val videoSource = peerConnectionFactory?.createVideoSource(capturer.isScreencast)
                localVideoSource = videoSource
                capturer.initialize(helper, context, videoSource?.capturerObserver)
                val width = if (hdVideoEnabled) 1280 else 640
                val height = if (hdVideoEnabled) 720 else 480
                val fps = if (hdVideoEnabled) 30 else 24
                capturer.startCapture(width, height, fps)

                val videoTrack = peerConnectionFactory?.createVideoTrack("EAGLE_VIDEO_0", videoSource)
                videoTrack?.setEnabled(true)
                localVideoTrack = videoTrack
                if (videoTrack != null) {
                    localVideoView?.let { videoTrack.addSink(it) }
                    peerConnection?.addTrack(videoTrack, listOf("EAGLE_STREAM"))
                }
            }
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(context)
        val devices = enumerator.deviceNames
        for (name in devices) {
            if (enumerator.isFrontFacing(name)) {
                return enumerator.createCapturer(name, null)
            }
        }
        for (name in devices) {
            if (!enumerator.isFrontFacing(name)) {
                return enumerator.createCapturer(name, null)
            }
        }
        return null
    }

    fun createOffer(onSdpReady: (SessionDescription) -> Unit) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
        }
        peerConnection?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || isClosed.get()) return
                peerConnection?.setLocalDescription(object : SdpObserver {
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onSetSuccess() { onSdpReady(desc) }
                    override fun onCreateFailure(p0: String?) {}
                    override fun onSetFailure(p0: String?) {}
                }, desc)
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) {}
        }, constraints)
    }

    fun setRemoteDescriptionAndDrainCandidates(
        sdp: SessionDescription,
        onComplete: () -> Unit = {}
    ) {
        if (isClosed.get()) return
        peerConnection?.setRemoteDescription(object : SdpObserver {
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onSetSuccess() {
                isRemoteDescriptionSet.set(true)
                for (candidate in pendingRemoteCandidates) {
                    peerConnection?.addIceCandidate(candidate)
                }
                pendingRemoteCandidates.clear()
                onComplete()
            }
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) {}
        }, sdp)
    }

    fun createAnswer(onSdpReady: (SessionDescription) -> Unit) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
        }
        peerConnection?.createAnswer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || isClosed.get()) return
                peerConnection?.setLocalDescription(object : SdpObserver {
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onSetSuccess() { onSdpReady(desc) }
                    override fun onCreateFailure(p0: String?) {}
                    override fun onSetFailure(p0: String?) {}
                }, desc)
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) {}
        }, constraints)
    }

    fun addIceCandidate(candidate: IceCandidate) {
        if (isClosed.get()) return
        if (isRemoteDescriptionSet.get()) {
            peerConnection?.addIceCandidate(candidate)
        } else {
            pendingRemoteCandidates.add(candidate)
        }
    }

    fun toggleMute(mute: Boolean) {
        localAudioTrack?.setEnabled(!mute)
    }

    fun toggleCamera(cameraOff: Boolean) {
        localVideoTrack?.setEnabled(!cameraOff)
    }

    fun switchCamera() {
        videoCapturer?.switchCamera(null)
    }

    fun setSpeaker(speakerOn: Boolean) {
        audioManager?.isSpeakerphoneOn = speakerOn
    }

    fun close() {
        if (!isClosed.compareAndSet(false, true)) return
        try {
            networkCallback?.let { connectivityManager?.unregisterNetworkCallback(it) }
            networkCallback = null

            videoCapturer?.let {
                try {
                    it.stopCapture()
                } catch (_: Exception) {
                }
                it.dispose()
            }
            videoCapturer = null

            localVideoTrack?.let { track ->
                localVideoView?.let { track.removeSink(it) }
                track.dispose()
            }
            localVideoTrack = null

            localAudioTrack?.dispose()
            localAudioTrack = null
            localVideoSource?.dispose()
            localVideoSource = null
            localAudioSource?.dispose()
            localAudioSource = null

            surfaceTextureHelper?.dispose()
            surfaceTextureHelper = null

            mainHandler.post {
                try {
                    localVideoView?.release()
                } catch (_: Exception) {
                }
                try {
                    remoteVideoView?.release()
                } catch (_: Exception) {
                }
            }

            peerConnection?.close()
            peerConnection?.dispose()
            peerConnection = null

            peerConnectionFactory?.dispose()
            peerConnectionFactory = null

            eglBase.release()

            audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            audioManager?.isSpeakerphoneOn = false
            audioManager?.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
    }
}
