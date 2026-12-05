package com.eagle.familycall.webrtc

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import org.webrtc.*

class WebRtcClient(
    private val context: Context,
    private val localVideoView: SurfaceViewRenderer?,
    private val remoteVideoView: SurfaceViewRenderer?,
    private val onIceCandidate: (IceCandidate) -> Unit,
    private val onRemoteStreamAdded: (MediaStream) -> Unit
) {
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioManager: AudioManager? = null
    
    private var localVideoTrack: VideoTrack? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var localStream: MediaStream? = null
    private var eglBase: EglBase? = null
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    @Volatile private var remoteDescriptionReady = false

    init {
        initPeerConnectionFactory(context)
        initAudioManager(context)
    }

    private fun initPeerConnectionFactory(context: Context) {
        initializeWebRtc(context)
        eglBase = EglBase.create()
        val eglContext = eglBase!!.eglBaseContext
        val encoderFactory = DefaultVideoEncoderFactory(eglContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglContext)

        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
    }

    private fun initAudioManager(context: Context) {
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager?.isSpeakerphoneOn = true
    }

    fun initPeerConnection(isInitiator: Boolean, callId: String) {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer()
        )

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }

        peerConnection = peerConnectionFactory?.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {}
            override fun onIceConnectionReceivingChange(p0: Boolean) {}
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) {
                    onIceCandidate(candidate)
                }
            }
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream) {
                if (stream.videoTracks.isNotEmpty()) {
                    val remoteTrack = stream.videoTracks[0]
                    Handler(Looper.getMainLooper()).post {
                        remoteVideoView?.let { remoteTrack.addSink(it) }
                    }
                }
                onRemoteStreamAdded(stream)
            }
            override fun onRemoveStream(stream: MediaStream) {}
            override fun onDataChannel(p0: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val videoTrack = receiver?.track() as? VideoTrack ?: return
                Handler(Looper.getMainLooper()).post {
                    remoteVideoView?.let { videoTrack.addSink(it) }
                }
            }
            override fun onTrack(transceiver: RtpTransceiver?) {
                val videoTrack = transceiver?.receiver?.track() as? VideoTrack ?: return
                Handler(Looper.getMainLooper()).post {
                    remoteVideoView?.let { videoTrack.addSink(it) }
                }
            }
        })
    }

    fun startMedia(enableVideo: Boolean) {
        val eglContext = eglBase?.eglBaseContext ?: return

        localVideoView?.let {
            it.init(eglContext, null)
            it.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            it.setMirror(true)
        }

        remoteVideoView?.let {
            it.init(eglContext, null)
            it.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            it.setMirror(false)
        }

        val factory = peerConnectionFactory ?: return
        val audioSource = factory.createAudioSource(MediaConstraints())
        localAudioTrack = factory.createAudioTrack("eagle_audio", audioSource)

        localStream = factory.createLocalMediaStream("eagle_stream")
        localAudioTrack?.let { localStream?.addTrack(it) }

        if (enableVideo) {
            videoCapturer = createCameraCapturer()
            val capturer = videoCapturer ?: return
            val textureHelper = SurfaceTextureHelper.create("EagleCaptureThread", eglContext)
            surfaceTextureHelper = textureHelper
            val videoSource = factory.createVideoSource(capturer.isScreencast)
            capturer.initialize(textureHelper, context, videoSource.capturerObserver)
            capturer.startCapture(640, 480, 24)

            localVideoTrack = factory.createVideoTrack("eagle_video", videoSource)
            localVideoView?.let { view -> localVideoTrack?.addSink(view) }
            localVideoTrack?.let { localStream?.addTrack(it) }
        }

        localAudioTrack?.let { track ->
            peerConnection?.addTrack(track, listOf("eagle_stream"))
        }
        localVideoTrack?.let { track ->
            peerConnection?.addTrack(track, listOf("eagle_stream"))
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(context)
        val deviceNames = enumerator.deviceNames

        for (deviceName in deviceNames) {
            if (enumerator.isFrontFacing(deviceName)) {
                return enumerator.createCapturer(deviceName, null)
            }
        }
        for (deviceName in deviceNames) {
            if (!enumerator.isFrontFacing(deviceName)) {
                return enumerator.createCapturer(deviceName, null)
            }
        }
        return null
    }

    fun createOffer(onSdpReady: (SessionDescription) -> Unit) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }
        peerConnection?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {
                desc?.let {
                    peerConnection?.setLocalDescription(object : SdpObserver {
                        override fun onCreateSuccess(p0: SessionDescription?) {}
                        override fun onSetSuccess() { onSdpReady(desc) }
                        override fun onCreateFailure(p0: String?) {}
                        override fun onSetFailure(p0: String?) {}
                    }, it)
                }
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) {}
        }, constraints)
    }

    fun createAnswer(onSdpReady: (SessionDescription) -> Unit) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }
        peerConnection?.createAnswer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {
                desc?.let {
                    peerConnection?.setLocalDescription(object : SdpObserver {
                        override fun onCreateSuccess(p0: SessionDescription?) {}
                        override fun onSetSuccess() { onSdpReady(desc) }
                        override fun onCreateFailure(p0: String?) {}
                        override fun onSetFailure(p0: String?) {}
                    }, it)
                }
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) {}
        }, constraints)
    }

    fun setRemoteDescription(
        sdp: SessionDescription,
        onSet: () -> Unit = {}
    ) {
        val connection = peerConnection ?: return
        connection.setRemoteDescription(object : SdpObserver {
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onSetSuccess() {
                remoteDescriptionReady = true
                synchronized(pendingRemoteCandidates) {
                    pendingRemoteCandidates.forEach { connection.addIceCandidate(it) }
                    pendingRemoteCandidates.clear()
                }
                onSet()
            }
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(p0: String?) {}
        }, sdp)
    }

    fun addIceCandidate(candidate: IceCandidate) {
        val connection = peerConnection ?: return
        if (remoteDescriptionReady) {
            connection.addIceCandidate(candidate)
        } else {
            synchronized(pendingRemoteCandidates) {
                pendingRemoteCandidates.add(candidate)
            }
        }
    }

    fun toggleMute(mute: Boolean) {
        localAudioTrack?.setEnabled(!mute)
    }

    fun toggleCamera(cameraOff: Boolean) {
        localVideoTrack?.setEnabled(!cameraOff)
    }

    fun switchCamera() {
        (videoCapturer as? CameraVideoCapturer)?.switchCamera(null)
    }

    fun setSpeaker(speakerOn: Boolean) {
        audioManager?.isSpeakerphoneOn = speakerOn
    }

    private fun initializeWebRtc(context: Context) {
        synchronized(WebRtcClient::class.java) {
            if (!initialized) {
                val options = PeerConnectionFactory.InitializationOptions.builder(context)
                    .createInitializationOptions()
                PeerConnectionFactory.initialize(options)
                initialized = true
            }
        }
    }

    fun close() {
        try {
            videoCapturer?.stopCapture()
            videoCapturer?.dispose()
            surfaceTextureHelper?.dispose()
            localVideoView?.release()
            remoteVideoView?.release()
            peerConnection?.close()
            peerConnection?.dispose()
            peerConnection = null
            localStream?.dispose()
            localStream = null
            pendingRemoteCandidates.clear()
            remoteDescriptionReady = false
            localVideoTrack?.dispose()
            localVideoTrack = null
            localAudioTrack?.dispose()
            localAudioTrack = null
            peerConnectionFactory?.dispose()
            peerConnectionFactory = null
            eglBase?.release()
            eglBase = null
            audioManager?.mode = AudioManager.MODE_NORMAL
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    companion object {
        @Volatile private var initialized = false
    }
}
