package com.example.webrtc

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.data.firestore.FirestoreLiveSignalingService
import com.example.data.firestore.LiveConnectionState
import com.example.data.firestore.LiveIceCandidateRole
import com.example.data.firestore.LiveSignalingSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages WebRTC peer connections, local camera/mic capture, and Firestore SDP/ICE signaling
 * for 1-to-many creator live broadcasts and viewers.
 *
 * Production note: Uses public Google STUN servers for direct NAT discovery. For guaranteed
 * connectivity behind strict carrier-grade NATs or corporate firewalls, add a TURN relay server
 * to [defaultIceServers].
 */
class LiveWebRtcManager(
    private val context: Context,
    private val signalingService: FirestoreLiveSignalingService,
    private val scope: CoroutineScope
) {
    companion object {
        private const val TAG = "LiveWebRtcManager"
        private const val VIDEO_TRACK_ID = "instaindi_live_video"
        private const val AUDIO_TRACK_ID = "instaindi_live_audio"
        private const val STREAM_ID = "instaindi_live_stream"
        private const val CAPTURE_WIDTH = 720
        private const val CAPTURE_HEIGHT = 1280
        private const val CAPTURE_FPS = 30

        private val factoryInitialized = AtomicBoolean(false)

        fun isRobolectric(): Boolean =
            Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

        fun defaultIceServers(): List<PeerConnection.IceServer> = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
        )
    }

    private var eglBase: EglBase? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var videoSource: VideoSource? = null
    private var audioSource: AudioSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var localAudioTrack: AudioTrack? = null

    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var activeRemoteVideoTrack: VideoTrack? = null

    private val hostPeerConnections = ConcurrentHashMap<String, PeerConnection>()
    private val hostIceJobs = ConcurrentHashMap<String, Job>()
    private val hostHandledAnswers = ConcurrentHashMap.newKeySet<String>()
    private val hostKnownCandidates = ConcurrentHashMap<String, MutableSet<String>>()

    private var viewerPeerConnection: PeerConnection? = null
    private var viewerSignalingJob: Job? = null
    private var viewerIceJob: Job? = null
    private val viewerKnownCandidates = ConcurrentHashMap.newKeySet<String>()
    private var viewerOfferApplied = false

    private var hostSignalingJob: Job? = null

    private val _connectionState = MutableStateFlow(LiveConnectionState.IDLE)
    val connectionState: StateFlow<LiveConnectionState> = _connectionState.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _isCameraEnabled = MutableStateFlow(true)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isPreviewReady = MutableStateFlow(false)
    val isPreviewReady: StateFlow<Boolean> = _isPreviewReady.asStateFlow()

    fun getEglContext(): EglBase.Context? = eglBase?.eglBaseContext

    private fun ensureFactory(): Boolean {
        if (isRobolectric()) return false
        if (peerConnectionFactory != null && eglBase != null) return true
        return runCatching {
            val base = eglBase ?: EglBase.create().also { eglBase = it }
            if (factoryInitialized.compareAndSet(false, true)) {
                val initOptions = PeerConnectionFactory.InitializationOptions
                    .builder(context.applicationContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
                PeerConnectionFactory.initialize(initOptions)
            }
            val encoderFactory = DefaultVideoEncoderFactory(base.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(base.eglBaseContext)
            peerConnectionFactory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            true
        }.onFailure { err ->
            Log.e(TAG, "Failed to initialize WebRTC factory", err)
            _errorMessage.value = err.message ?: "Unable to initialize WebRTC engine"
            _connectionState.value = LiveConnectionState.ERROR
        }.getOrDefault(false)
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer?) {
        localRenderer?.let { prev ->
            runCatching { localVideoTrack?.removeSink(prev) }
        }
        localRenderer = renderer
        if (renderer != null && eglBase != null) {
            runCatching {
                renderer.init(eglBase?.eglBaseContext, null)
            }
            runCatching {
                renderer.setMirror(_isFrontCamera.value)
                renderer.setEnableHardwareScaler(true)
                localVideoTrack?.addSink(renderer)
            }
        }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer?) {
        remoteRenderer?.let { prev ->
            runCatching { activeRemoteVideoTrack?.removeSink(prev) }
        }
        remoteRenderer = renderer
        if (renderer != null && eglBase != null) {
            runCatching {
                renderer.init(eglBase?.eglBaseContext, null)
            }
            runCatching {
                renderer.setMirror(false)
                renderer.setEnableHardwareScaler(true)
                activeRemoteVideoTrack?.addSink(renderer)
            }
        }
    }

    fun prepareEglForViewer(): EglBase.Context? {
        if (!ensureFactory()) return null
        return eglBase?.eglBaseContext
    }

    fun startLocalPreview(): Boolean {
        if (isRobolectric()) {
            _isPreviewReady.value = true
            return true
        }
        if (!ensureFactory()) return false
        if (videoCapturer != null && localVideoTrack != null) {
            _isPreviewReady.value = true
            return true
        }
        return runCatching {
            val enumerator = Camera2Enumerator(context)
            val frontName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
            val backName = enumerator.deviceNames.firstOrNull { enumerator.isBackFacing(it) }
            val selectedName = frontName ?: backName ?: enumerator.deviceNames.firstOrNull()
                ?: error("No camera device available")
            _isFrontCamera.value = (selectedName == frontName)

            val capturer = enumerator.createCapturer(selectedName, null)
                ?: error("Unable to open camera capturer")
            videoCapturer = capturer

            val factory = peerConnectionFactory ?: error("PeerConnectionFactory unavailable")
            val vSource = factory.createVideoSource(capturer.isScreencast)
            videoSource = vSource

            val helper = SurfaceTextureHelper.create("InstaIndiCaptureThread", eglBase!!.eglBaseContext)
            surfaceTextureHelper = helper
            capturer.initialize(helper, context.applicationContext, vSource.capturerObserver)
            capturer.startCapture(CAPTURE_WIDTH, CAPTURE_HEIGHT, CAPTURE_FPS)

            val vTrack = factory.createVideoTrack(VIDEO_TRACK_ID, vSource).apply {
                setEnabled(_isCameraEnabled.value)
            }
            localVideoTrack = vTrack
            localRenderer?.let { renderer ->
                runCatching {
                    renderer.setMirror(_isFrontCamera.value)
                    vTrack.addSink(renderer)
                }
            }

            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
            val aSource = factory.createAudioSource(audioConstraints)
            audioSource = aSource
            localAudioTrack = factory.createAudioTrack(AUDIO_TRACK_ID, aSource).apply {
                setEnabled(!_isMicMuted.value)
            }

            _isPreviewReady.value = true
            true
        }.onFailure { err ->
            Log.e(TAG, "Failed to start local camera preview", err)
            _errorMessage.value = err.message ?: "Unable to start camera preview"
            _isPreviewReady.value = false
        }.getOrDefault(false)
    }

    fun startHostingSignaling(liveId: String) {
        hostSignalingJob?.cancel()
        _connectionState.value = LiveConnectionState.LIVE
        if (isRobolectric()) return
        if (!startLocalPreview()) {
            _connectionState.value = LiveConnectionState.ERROR
            return
        }
        hostSignalingJob = scope.launch {
            signalingService.observeSignalingSessionsForHost(liveId).collect { result ->
                result.onSuccess { sessions ->
                    val activeViewerIds = sessions.map { it.viewerId }.toSet()
                    // Close peers for viewers whose signaling session was deleted.
                    val staleIds = hostPeerConnections.keys.filter { it !in activeViewerIds }
                    staleIds.forEach { closeHostPeer(it) }

                    sessions.forEach { session ->
                        handleHostSignalingSession(liveId, session)
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Host signaling observer error: ${err.message}")
                }
            }
        }
    }

    private fun handleHostSignalingSession(liveId: String, session: LiveSignalingSession) {
        val viewerId = session.viewerId
        if (viewerId.isBlank()) return

        if (session.status == LiveSignalingSession.STATUS_AWAITING_OFFER &&
            !hostPeerConnections.containsKey(viewerId)
        ) {
            createOfferForViewer(liveId, viewerId)
        } else if (session.status == LiveSignalingSession.STATUS_ANSWER_RECEIVED &&
            !session.viewerAnswerSdp.isNullOrBlank() &&
            hostHandledAnswers.add(viewerId)
        ) {
            val pc = hostPeerConnections[viewerId] ?: return
            val type = SessionDescription.Type.fromCanonicalForm(
                session.viewerAnswerType ?: "answer"
            )
            val answer = SessionDescription(type, session.viewerAnswerSdp)
            pc.setRemoteDescription(NoOpSdpObserver("hostSetRemote($viewerId)"), answer)
        }
    }

    private fun createOfferForViewer(liveId: String, viewerId: String) {
        val factory = peerConnectionFactory ?: return
        val rtcConfig = PeerConnection.RTCConfiguration(defaultIceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }

        val pc = factory.createPeerConnection(
            rtcConfig,
            object : SimplePeerObserver() {
                override fun onIceCandidate(candidate: IceCandidate) {
                    scope.launch {
                        signalingService.addIceCandidate(
                            liveId = liveId,
                            viewerId = viewerId,
                            role = LiveIceCandidateRole.HOST,
                            sdpMid = candidate.sdpMid,
                            sdpMLineIndex = candidate.sdpMLineIndex,
                            sdp = candidate.sdp
                        )
                    }
                }

                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                    if (state == PeerConnection.IceConnectionState.CLOSED ||
                        state == PeerConnection.IceConnectionState.FAILED
                    ) {
                        closeHostPeer(viewerId)
                    }
                }
            }
        ) ?: return

        hostPeerConnections[viewerId] = pc
        localVideoTrack?.let { pc.addTrack(it, listOf(STREAM_ID)) }
        localAudioTrack?.let { pc.addTrack(it, listOf(STREAM_ID)) }

        val knownSet = hostKnownCandidates.getOrPut(viewerId) { ConcurrentHashMap.newKeySet() }
        hostIceJobs[viewerId]?.cancel()
        hostIceJobs[viewerId] = scope.launch {
            signalingService.observeIceCandidates(liveId, viewerId, LiveIceCandidateRole.VIEWER)
                .collect { res ->
                    res.onSuccess { list ->
                        list.forEach { data ->
                            if (knownSet.add(data.id)) {
                                pc.addIceCandidate(
                                    IceCandidate(data.sdpMid, data.sdpMLineIndex, data.sdp)
                                )
                            }
                        }
                    }
                }
        }

        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "false"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }

        pc.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription) {
                pc.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        scope.launch {
                            signalingService.writeHostOffer(
                                liveId = liveId,
                                viewerId = viewerId,
                                sdp = sdp.description,
                                type = sdp.type.canonicalForm()
                            )
                        }
                    }
                    override fun onSetFailure(error: String?) {
                        Log.w(TAG, "host setLocalDescription failed: $error")
                    }
                    override fun onCreateSuccess(p0: SessionDescription?) = Unit
                    override fun onCreateFailure(p0: String?) = Unit
                }, sdp)
            }

            override fun onCreateFailure(error: String?) {
                Log.w(TAG, "host createOffer failed: $error")
                closeHostPeer(viewerId)
            }

            override fun onSetSuccess() = Unit
            override fun onSetFailure(error: String?) = Unit
        }, constraints)
    }

    private fun closeHostPeer(viewerId: String) {
        hostIceJobs.remove(viewerId)?.cancel()
        hostHandledAnswers.remove(viewerId)
        hostKnownCandidates.remove(viewerId)
        hostPeerConnections.remove(viewerId)?.let { pc ->
            runCatching { pc.close() }
            runCatching { pc.dispose() }
        }
    }

    fun startViewing(liveId: String, viewerUid: String) {
        stopViewing()
        _connectionState.value = LiveConnectionState.CONNECTING
        viewerOfferApplied = false
        viewerKnownCandidates.clear()

        if (isRobolectric()) {
            _connectionState.value = LiveConnectionState.CONNECTING
            return
        }
        if (!ensureFactory()) return
        val factory = peerConnectionFactory ?: return

        val rtcConfig = PeerConnection.RTCConfiguration(defaultIceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        val pc = factory.createPeerConnection(
            rtcConfig,
            object : SimplePeerObserver() {
                override fun onIceCandidate(candidate: IceCandidate) {
                    scope.launch {
                        signalingService.addIceCandidate(
                            liveId = liveId,
                            viewerId = viewerUid,
                            role = LiveIceCandidateRole.VIEWER,
                            sdpMid = candidate.sdpMid,
                            sdpMLineIndex = candidate.sdpMLineIndex,
                            sdp = candidate.sdp
                        )
                    }
                }

                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                    when (state) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> {
                            _connectionState.value = LiveConnectionState.LIVE
                        }
                        PeerConnection.IceConnectionState.DISCONNECTED -> {
                            _connectionState.value = LiveConnectionState.RECONNECTING
                        }
                        PeerConnection.IceConnectionState.FAILED -> {
                            _connectionState.value = LiveConnectionState.ERROR
                            _errorMessage.value = "Live video connection lost. A TURN relay may be required on this network."
                        }
                        PeerConnection.IceConnectionState.CLOSED -> {
                            _connectionState.value = LiveConnectionState.ENDED
                        }
                        else -> Unit
                    }
                }

                override fun onTrack(transceiver: org.webrtc.RtpTransceiver?) {
                    val track = transceiver?.receiver?.track()
                    if (track is VideoTrack) {
                        activeRemoteVideoTrack = track
                        remoteRenderer?.let { renderer ->
                            runCatching { track.addSink(renderer) }
                        }
                    }
                }

                override fun onAddStream(stream: MediaStream) {
                    stream.videoTracks?.firstOrNull()?.let { track ->
                        activeRemoteVideoTrack = track
                        remoteRenderer?.let { renderer ->
                            runCatching { track.addSink(renderer) }
                        }
                    }
                }
            }
        ) ?: return

        viewerPeerConnection = pc

        viewerSignalingJob = scope.launch {
            signalingService.requestOfferAsViewer(liveId)
            signalingService.observeSignalingSession(liveId, viewerUid).collect { res ->
                res.onSuccess { session ->
                    if (session != null &&
                        !viewerOfferApplied &&
                        !session.hostOfferSdp.isNullOrBlank()
                    ) {
                        viewerOfferApplied = true
                        val offerType = SessionDescription.Type.fromCanonicalForm(
                            session.hostOfferType ?: "offer"
                        )
                        val offer = SessionDescription(offerType, session.hostOfferSdp)
                        pc.setRemoteDescription(object : SdpObserver {
                            override fun onSetSuccess() {
                                val answerConstraints = MediaConstraints().apply {
                                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                                }
                                pc.createAnswer(object : SdpObserver {
                                    override fun onCreateSuccess(answer: SessionDescription) {
                                        pc.setLocalDescription(object : SdpObserver {
                                            override fun onSetSuccess() {
                                                scope.launch {
                                                    signalingService.writeViewerAnswer(
                                                        liveId = liveId,
                                                        sdp = answer.description,
                                                        type = answer.type.canonicalForm()
                                                    )
                                                }
                                            }
                                            override fun onSetFailure(error: String?) = Unit
                                            override fun onCreateSuccess(p0: SessionDescription?) = Unit
                                            override fun onCreateFailure(p0: String?) = Unit
                                        }, answer)
                                    }
                                    override fun onCreateFailure(error: String?) {
                                        _connectionState.value = LiveConnectionState.ERROR
                                        _errorMessage.value = error ?: "Failed to create answer"
                                    }
                                    override fun onSetSuccess() = Unit
                                    override fun onSetFailure(error: String?) = Unit
                                }, answerConstraints)
                            }
                            override fun onSetFailure(error: String?) {
                                _connectionState.value = LiveConnectionState.ERROR
                                _errorMessage.value = error ?: "Failed to apply host offer"
                            }
                            override fun onCreateSuccess(p0: SessionDescription?) = Unit
                            override fun onCreateFailure(p0: String?) = Unit
                        }, offer)
                    }
                }
            }
        }

        viewerIceJob = scope.launch {
            signalingService.observeIceCandidates(liveId, viewerUid, LiveIceCandidateRole.HOST)
                .collect { res ->
                    res.onSuccess { candidates ->
                        candidates.forEach { data ->
                            if (viewerKnownCandidates.add(data.id)) {
                                pc.addIceCandidate(
                                    IceCandidate(data.sdpMid, data.sdpMLineIndex, data.sdp)
                                )
                            }
                        }
                    }
                }
        }
    }

    fun stopViewing() {
        viewerSignalingJob?.cancel()
        viewerSignalingJob = null
        viewerIceJob?.cancel()
        viewerIceJob = null
        viewerOfferApplied = false
        viewerKnownCandidates.clear()
        remoteRenderer?.let { renderer ->
            runCatching { activeRemoteVideoTrack?.removeSink(renderer) }
        }
        activeRemoteVideoTrack = null
        viewerPeerConnection?.let { pc ->
            runCatching { pc.close() }
            runCatching { pc.dispose() }
        }
        viewerPeerConnection = null
    }

    fun stopHosting() {
        hostSignalingJob?.cancel()
        hostSignalingJob = null
        hostPeerConnections.keys.toList().forEach { closeHostPeer(it) }
    }

    fun toggleMicMuted() {
        val next = !_isMicMuted.value
        _isMicMuted.value = next
        runCatching { localAudioTrack?.setEnabled(!next) }
    }

    fun toggleCameraEnabled() {
        val next = !_isCameraEnabled.value
        _isCameraEnabled.value = next
        runCatching { localVideoTrack?.setEnabled(next) }
    }

    fun switchCamera() {
        val capturer = videoCapturer ?: return
        capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                _isFrontCamera.value = isFrontCamera
                localRenderer?.let { renderer ->
                    runCatching { renderer.setMirror(isFrontCamera) }
                }
            }
            override fun onCameraSwitchError(errorDescription: String?) {
                Log.w(TAG, "Camera switch error: $errorDescription")
            }
        })
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun release() {
        stopHosting()
        stopViewing()
        localRenderer?.let { renderer ->
            runCatching { localVideoTrack?.removeSink(renderer) }
        }
        localRenderer = null
        remoteRenderer = null

        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null

        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { peerConnectionFactory?.dispose() }
        peerConnectionFactory = null
        runCatching { eglBase?.release() }
        eglBase = null
        _isPreviewReady.value = false
        _connectionState.value = LiveConnectionState.IDLE
    }

    private open class SimplePeerObserver : PeerConnection.Observer {
        override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) = Unit
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit
        override fun onIceCandidate(candidate: IceCandidate) = Unit
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
        override fun onAddStream(stream: MediaStream) = Unit
        override fun onRemoveStream(stream: MediaStream) = Unit
        override fun onDataChannel(channel: DataChannel) = Unit
        override fun onRenegotiationNeeded() = Unit
        override fun onAddTrack(receiver: RtpReceiver, streams: Array<out MediaStream>) = Unit
    }

    private class NoOpSdpObserver(private val label: String) : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "$label create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w(TAG, "$label set failure: $error")
        }
    }
}
