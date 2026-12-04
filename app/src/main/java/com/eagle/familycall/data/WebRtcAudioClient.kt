
package com.eagle.familycall.data

import android.content.Context
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.MediaStream
import org.webrtc.DataChannel
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class WebRtcAudioClient(
    context: Context,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onConnectionState: (String) -> Unit
) {
    private val appContext = context.applicationContext

    private var factory: PeerConnectionFactory
    private var peer: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null

    init {
        initializeWebRtc(appContext)

        factory = PeerConnectionFactory.builder()
            .createPeerConnectionFactory()

        createAudioTrack()
    }

    private fun createAudioTrack() {
        val constraints = MediaConstraints()
        audioSource = factory.createAudioSource(constraints)

        audioTrack = factory.createAudioTrack(
            "eagle_audio_track",
            audioSource
        )

        audioTrack?.setEnabled(true)
    }

    fun createConnection(): Boolean {
        if (peer != null) return true

        val iceServers = listOf(
            PeerConnection.IceServer
                .builder("stun:stun.l.google.com:19302")
                .createIceServer()
        )

        val configuration =
            PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics =
                    PeerConnection.SdpSemantics.UNIFIED_PLAN
            }

        peer = factory.createPeerConnection(
            configuration,
            observer
        )

        val track = audioTrack ?: return false
        val connection = peer ?: return false

        connection.addTrack(
            track,
            listOf("eagle_audio_stream")
        )

        return true
    }

    suspend fun createOffer(): String {
        val connection = requireConnection()

        val offer = createSessionDescription { observer ->
            connection.createOffer(
                observer,
                MediaConstraints()
            )
        }

        setLocalDescription(connection, offer)
        return offer.description
    }

    suspend fun acceptOffer(remoteSdp: String): String {
        val connection = requireConnection()

        val offer = SessionDescription(
            SessionDescription.Type.OFFER,
            remoteSdp
        )

        setRemoteDescription(connection, offer)

        val answer = createSessionDescription { observer ->
            connection.createAnswer(
                observer,
                MediaConstraints()
            )
        }

        setLocalDescription(connection, answer)
        return answer.description
    }

    suspend fun applyAnswer(remoteSdp: String) {
        val connection = requireConnection()

        val answer = SessionDescription(
            SessionDescription.Type.ANSWER,
            remoteSdp
        )

        setRemoteDescription(connection, answer)
    }

    fun addRemoteIceCandidate(
        candidate: IceCandidateModel
    ): Boolean {
        val connection = peer ?: return false

        return connection.addIceCandidate(
            IceCandidate(
                candidate.sdpMid,
                candidate.sdpMLineIndex,
                candidate.candidate
            )
        )
    }

    fun setMicrophoneEnabled(enabled: Boolean) {
        audioTrack?.setEnabled(enabled)
    }

    fun close() {
        try {
            peer?.close()
            peer?.dispose()
            peer = null

            audioTrack?.dispose()
            audioTrack = null

            audioSource?.dispose()
            audioSource = null

            factory.dispose()
        } catch (_: Exception) {
        }
    }

    private fun requireConnection(): PeerConnection {
        return peer ?: throw IllegalStateException(
            "WebRTC connection is not initialized"
        )
    }

    private suspend fun createSessionDescription(
        create: (SdpObserver) -> Unit
    ): SessionDescription =
        suspendCancellableCoroutine { continuation ->

            create(object : SdpObserver {
                override fun onCreateSuccess(
                    description: SessionDescription
                ) {
                    if (continuation.isActive) {
                        continuation.resume(description)
                    }
                }

                override fun onSetSuccess() = Unit

                override fun onCreateFailure(error: String) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(
                            Exception(error)
                        )
                    }
                }

                override fun onSetFailure(error: String) = Unit
            })
        }

    private suspend fun setLocalDescription(
        connection: PeerConnection,
        description: SessionDescription
    ) {
        setDescription(connection, description, true)
    }

    private suspend fun setRemoteDescription(
        connection: PeerConnection,
        description: SessionDescription
    ) {
        setDescription(connection, description, false)
    }

    private suspend fun setDescription(
        connection: PeerConnection,
        description: SessionDescription,
        local: Boolean
    ) = suspendCancellableCoroutine<Unit> { continuation ->

        val callback = object : SdpObserver {
            override fun onCreateSuccess(
                description: SessionDescription
            ) = Unit

            override fun onSetSuccess() {
                if (continuation.isActive) {
                    continuation.resume(Unit)
                }
            }

            override fun onCreateFailure(error: String) = Unit

            override fun onSetFailure(error: String) {
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        Exception(error)
                    )
                }
            }
        }

        if (local) {
            connection.setLocalDescription(
                callback,
                description
            )
        } else {
            connection.setRemoteDescription(
                callback,
                description
            )
        }
    }

    private val observer =
        object : PeerConnection.Observer {

            override fun onSignalingChange(
                state: PeerConnection.SignalingState
            ) = Unit

            override fun onIceConnectionChange(
                state: PeerConnection.IceConnectionState
            ) {
                onConnectionState(state.name)
            }

            override fun onIceConnectionReceivingChange(
                receiving: Boolean
            ) = Unit

            override fun onIceGatheringChange(
                state: PeerConnection.IceGatheringState
            ) = Unit

            override fun onIceCandidate(
                candidate: IceCandidate
            ) {
                onLocalIceCandidate(candidate)
            }

            override fun onIceCandidatesRemoved(
                candidates: Array<IceCandidate>
            ) = Unit

            override fun onAddStream(stream: MediaStream) = Unit

            override fun onRemoveStream(stream: MediaStream) = Unit

            override fun onDataChannel(channel: DataChannel) = Unit

            override fun onRenegotiationNeeded() = Unit

            override fun onAddTrack(
                receiver: RtpReceiver,
                streams: Array<out MediaStream>
            ) = Unit

            override fun onTrack(
                transceiver: RtpTransceiver
            ) = Unit
        }

    companion object {
        @Volatile
        private var initialized = false

        @Synchronized
        private fun initializeWebRtc(context: Context) {
            if (initialized) return

            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions
                    .builder(context)
                    .createInitializationOptions()
            )

            initialized = true
        }
    }
}
