package com.example.ui.viewmodel

import android.content.Context
import com.example.data.firestore.FirestoreLiveComment
import com.example.data.firestore.FirestoreLiveService
import com.example.data.firestore.FirestoreLiveSignalingService
import com.example.data.firestore.FirestoreLiveStream
import com.example.data.firestore.FirestoreLiveTip
import com.example.data.firestore.LiveBroadcastSummary
import com.example.data.firestore.LiveConnectionState
import com.example.data.firestore.LivePresenceUtils
import com.example.data.firestore.LiveViewerPresence
import com.example.data.model.LiveComment
import com.example.data.model.LiveGiftComboTracker
import com.example.data.model.LiveGiftEvent
import com.example.data.model.LiveStream
import com.example.data.model.LiveVirtualGift
import com.example.data.model.UserProfile
import com.example.webrtc.LiveWebRtcManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.webrtc.SurfaceViewRenderer
import java.util.UUID

/**
 * Coordinates creator live broadcasting, viewer playback, WebRTC signaling,
 * Firestore live comments/reactions, and heartbeat-based viewer count presence.
 */
class LiveStreamingController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val userProfileProvider: () -> UserProfile
) {
    private val liveService: FirestoreLiveService? by lazy {
        runCatching { FirestoreLiveService.create(context) }.getOrNull()
    }
    private val signalingService: FirestoreLiveSignalingService? by lazy {
        runCatching { FirestoreLiveSignalingService.create(context) }.getOrNull()
    }
    private val webRtcManager: LiveWebRtcManager? by lazy {
        signalingService?.let { sig ->
            runCatching { LiveWebRtcManager(context, sig, scope) }.getOrNull()
        }
    }

    private val _activeLiveStreams = MutableStateFlow<List<LiveStream>>(emptyList())
    val activeLiveStreams: StateFlow<List<LiveStream>> = _activeLiveStreams.asStateFlow()

    private val _isLiveBroadcastOpen = MutableStateFlow(false)
    val isLiveBroadcastOpen: StateFlow<Boolean> = _isLiveBroadcastOpen.asStateFlow()

    private val _currentBroadcastStream = MutableStateFlow<LiveStream?>(null)
    val currentBroadcastStream: StateFlow<LiveStream?> = _currentBroadcastStream.asStateFlow()

    private val _broadcastSummary = MutableStateFlow<LiveBroadcastSummary?>(null)
    val broadcastSummary: StateFlow<LiveBroadcastSummary?> = _broadcastSummary.asStateFlow()

    private val _activeLiveToWatch = MutableStateFlow<LiveStream?>(null)
    val activeLiveToWatch: StateFlow<LiveStream?> = _activeLiveToWatch.asStateFlow()

    private val _currentLiveComments = MutableStateFlow<List<LiveComment>>(emptyList())
    val currentLiveComments: StateFlow<List<LiveComment>> = _currentLiveComments.asStateFlow()

    private val _currentLiveGifts = MutableStateFlow<List<LiveGiftEvent>>(emptyList())
    val currentLiveGifts: StateFlow<List<LiveGiftEvent>> = _currentLiveGifts.asStateFlow()

    private val _activeGiftBanner = MutableStateFlow<LiveGiftEvent?>(null)
    val activeGiftBanner: StateFlow<LiveGiftEvent?> = _activeGiftBanner.asStateFlow()

    private val _currentLiveViewers = MutableStateFlow<List<LiveViewerPresence>>(emptyList())
    val currentLiveViewers: StateFlow<List<LiveViewerPresence>> = _currentLiveViewers.asStateFlow()

    private val _mutedUserIds = MutableStateFlow<Set<String>>(emptySet())
    val mutedUserIds: StateFlow<Set<String>> = _mutedUserIds.asStateFlow()

    private val _isCurrentUserMuted = MutableStateFlow(false)
    val isCurrentUserMuted: StateFlow<Boolean> = _isCurrentUserMuted.asStateFlow()

    private val _liveViewerCount = MutableStateFlow(0)
    val liveViewerCount: StateFlow<Int> = _liveViewerCount.asStateFlow()

    private val _liveConnectionState = MutableStateFlow(LiveConnectionState.IDLE)
    val liveConnectionState: StateFlow<LiveConnectionState> = _liveConnectionState.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _isCameraEnabled = MutableStateFlow(true)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var activeStreamsJob: Job? = null
    private var streamDetailJob: Job? = null
    private var commentsJob: Job? = null
    private var tipsJob: Job? = null
    private var mutedJob: Job? = null
    private var giftBannerJob: Job? = null
    private var viewersJob: Job? = null
    private var heartbeatJob: Job? = null
    private var rtcStateJob: Job? = null
    private var rtcErrorJob: Job? = null
    private var rtcFlagsJob: Job? = null
    private var seenTipIds = mutableSetOf<String>()
    private val comboTracker = LiveGiftComboTracker()
    private var peakViewersDuringBroadcast = 0
    private var lastHostSyncedViewerCount = -1

    init {
        startObservingActiveStreams()
        observeWebRtcState()
    }

    private fun observeWebRtcState() {
        val rtc = webRtcManager ?: return
        rtcStateJob?.cancel()
        rtcStateJob = scope.launch {
            rtc.connectionState.collect { state ->
                if (_liveConnectionState.value != LiveConnectionState.STARTING ||
                    state != LiveConnectionState.IDLE
                ) {
                    _liveConnectionState.value = state
                }
            }
        }
        rtcErrorJob?.cancel()
        rtcErrorJob = scope.launch {
            rtc.errorMessage.collect { err ->
                if (!err.isNullOrBlank()) {
                    _errorMessage.value = err
                }
            }
        }
        rtcFlagsJob?.cancel()
        rtcFlagsJob = scope.launch {
            launch { rtc.isMicMuted.collect { _isMicMuted.value = it } }
            launch { rtc.isCameraEnabled.collect { _isCameraEnabled.value = it } }
            launch { rtc.isFrontCamera.collect { _isFrontCamera.value = it } }
        }
    }

    fun startObservingActiveStreams() {
        val service = liveService ?: return
        if (service.currentUserId() == null) return
        activeStreamsJob?.cancel()
        activeStreamsJob = scope.launch {
            service.observeActiveLiveStreams().collect { result ->
                result.onSuccess { list ->
                    val uid = service.currentUserId()
                    _activeLiveStreams.value = list.map { it.toUiModel(uid) }
                }
            }
        }
    }

    fun openGoLive() {
        _errorMessage.value = null
        _broadcastSummary.value = null
        _currentLiveComments.value = emptyList()
        _currentLiveGifts.value = emptyList()
        _activeGiftBanner.value = null
        seenTipIds.clear()
        _currentLiveViewers.value = emptyList()
        _liveViewerCount.value = 0
        _liveConnectionState.value = LiveConnectionState.IDLE
        _isLiveBroadcastOpen.value = true
    }

    fun closeGoLive() {
        if (_currentBroadcastStream.value != null) {
            endLiveBroadcast()
            return
        }
        stopRoomObservers()
        webRtcManager?.release()
        _broadcastSummary.value = null
        _errorMessage.value = null
        _isLiveBroadcastOpen.value = false
    }

    fun startPreview() {
        webRtcManager?.startLocalPreview()
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer?) {
        webRtcManager?.attachLocalRenderer(renderer)
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer?) {
        webRtcManager?.attachRemoteRenderer(renderer)
    }

    fun startLiveBroadcast(title: String) {
        val service = liveService
        val sig = signalingService
        if (service == null || sig == null) {
            _errorMessage.value = "Live service unavailable. Check Firebase configuration."
            return
        }
        if (service.currentUserId() == null) {
            _errorMessage.value = "Please sign in before starting a live broadcast."
            return
        }
        if (_liveConnectionState.value == LiveConnectionState.STARTING) return

        val profile = userProfileProvider()
        val liveId = "live_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val cleanTitle = title.trim().ifBlank { "Live Video" }.take(120)

        _errorMessage.value = null
        _liveConnectionState.value = LiveConnectionState.STARTING
        peakViewersDuringBroadcast = 0
        lastHostSyncedViewerCount = -1

        scope.launch {
            val result = service.startLiveStream(
                liveId = liveId,
                hostUsername = profile.username,
                hostAvatarUrl = profile.avatarUrl,
                title = cleanTitle,
                streamUrl = "webrtc://$liveId",
                thumbnailUrl = profile.avatarUrl
            )
            result.onSuccess { remote ->
                val model = remote.toUiModel(service.currentUserId())
                _currentBroadcastStream.value = model
                _currentLiveComments.value = emptyList()
                _currentLiveGifts.value = emptyList()
                _activeGiftBanner.value = null
                seenTipIds.clear()
                _currentLiveViewers.value = emptyList()
                _liveViewerCount.value = 0
                webRtcManager?.startHostingSignaling(liveId)
                observeRoomDetails(liveId, isHost = true)
            }.onFailure { err ->
                _liveConnectionState.value = LiveConnectionState.ERROR
                _errorMessage.value = err.message ?: "Unable to start live broadcast"
            }
        }
    }

    fun endLiveBroadcast() {
        val stream = _currentBroadcastStream.value ?: return
        val commentsCount = _currentLiveComments.value.count { !it.isReaction }
        val giftsCount = _currentLiveGifts.value.sumOf { it.quantity }
        val durationSeconds = ((System.currentTimeMillis() - stream.startedAt) / 1000L).coerceAtLeast(0L)
        val summary = LiveBroadcastSummary(
            title = stream.title,
            durationSeconds = durationSeconds,
            peakViewers = peakViewersDuringBroadcast.coerceAtLeast(_liveViewerCount.value),
            likesCount = stream.likesCount,
            commentsCount = commentsCount,
            giftsCount = giftsCount
        )

        stopRoomObservers()
        webRtcManager?.stopHosting()
        webRtcManager?.release()
        _currentBroadcastStream.value = null
        _broadcastSummary.value = summary
        _liveConnectionState.value = LiveConnectionState.ENDED

        scope.launch {
            liveService?.endLiveStream(stream.id)
            signalingService?.clearAllStreamPresenceAndSignaling(stream.id)
        }
    }

    fun watchLiveStream(stream: LiveStream) {
        val service = liveService
        val sig = signalingService
        _errorMessage.value = null
        _currentLiveComments.value = emptyList()
        _currentLiveGifts.value = emptyList()
        _activeGiftBanner.value = null
        seenTipIds.clear()
        _currentLiveViewers.value = emptyList()
        _liveViewerCount.value = stream.viewerCount
        _activeLiveToWatch.value = stream
        _liveConnectionState.value = if (stream.isLive) LiveConnectionState.CONNECTING else LiveConnectionState.ENDED

        val uid = service?.currentUserId()
        if (service == null || sig == null || uid == null) {
            _errorMessage.value = "Sign in to join this live video stream."
            return
        }

        val profile = userProfileProvider()
        observeRoomDetails(stream.id, isHost = false)
        webRtcManager?.startViewing(stream.id, uid)

        scope.launch {
            sig.joinLiveAsViewer(
                liveId = stream.id,
                username = profile.username,
                avatarUrl = profile.avatarUrl,
                state = "joining"
            )
        }

        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && _activeLiveToWatch.value?.id == stream.id) {
                delay(LivePresenceUtils.HEARTBEAT_INTERVAL_MS)
                val connLabel = if (_liveConnectionState.value == LiveConnectionState.LIVE) "connected" else "joining"
                sig.heartbeatViewer(
                    liveId = stream.id,
                    username = profile.username,
                    avatarUrl = profile.avatarUrl,
                    state = connLabel
                )
            }
        }
    }

    fun leaveLiveStream() {
        val stream = _activeLiveToWatch.value
        stopRoomObservers()
        webRtcManager?.stopViewing()
        webRtcManager?.release()
        _activeLiveToWatch.value = null
        _currentLiveComments.value = emptyList()
        _currentLiveGifts.value = emptyList()
        _activeGiftBanner.value = null
        seenTipIds.clear()
        comboTracker.reset()
        _mutedUserIds.value = emptySet()
        _isCurrentUserMuted.value = false
        _currentLiveViewers.value = emptyList()
        _liveViewerCount.value = 0
        _liveConnectionState.value = LiveConnectionState.IDLE
        _errorMessage.value = null

        if (stream != null) {
            scope.launch {
                signalingService?.leaveLiveAsViewer(stream.id)
            }
        }
    }

    private fun observeRoomDetails(liveId: String, isHost: Boolean) {
        val service = liveService ?: return
        val sig = signalingService ?: return

        streamDetailJob?.cancel()
        streamDetailJob = scope.launch {
            service.observeLiveStream(liveId).collect { res ->
                res.onSuccess { remote ->
                    if (remote != null) {
                        val model = remote.toUiModel(service.currentUserId())
                        if (isHost) {
                            _currentBroadcastStream.value = model
                        } else {
                            _activeLiveToWatch.value = model
                            if (!model.isLive) {
                                _liveConnectionState.value = LiveConnectionState.ENDED
                                webRtcManager?.stopViewing()
                            }
                        }
                    }
                }
            }
        }

        commentsJob?.cancel()
        commentsJob = scope.launch {
            service.observeLiveComments(liveId).collect { res ->
                res.onSuccess { list ->
                    _currentLiveComments.value = list.map { it.toUiModel() }
                }
            }
        }

        tipsJob?.cancel()
        var isFirstTipsSnapshot = true
        tipsJob = scope.launch {
            service.observeLiveTips(liveId).collect { res ->
                res.onSuccess { list ->
                    val mapped = list.map { it.toUiModel() }
                    if (isFirstTipsSnapshot) {
                        isFirstTipsSnapshot = false
                        seenTipIds.addAll(mapped.map { it.id })
                        _currentLiveGifts.value = mapped
                    } else {
                        val incomingNew = mapped.filter { it.id !in seenTipIds }
                        seenTipIds.addAll(incomingNew.map { it.id })
                        _currentLiveGifts.value = mapped
                        incomingNew.lastOrNull()?.let { newest ->
                            val combo = comboTracker.recordGift(
                                senderKey = newest.senderId.ifBlank { newest.senderUsername },
                                giftId = newest.giftId,
                                nowMillis = System.currentTimeMillis()
                            )
                            showGiftBanner(newest.copy(comboCount = combo))
                        }
                    }
                }
            }
        }

        mutedJob?.cancel()
        val uid = service.currentUserId()
        if (isHost) {
            mutedJob = scope.launch {
                service.observeMutedUserIds(liveId).collect { res ->
                    res.onSuccess { _mutedUserIds.value = it }
                }
            }
        } else if (uid != null) {
            mutedJob = scope.launch {
                service.observeIsUserMuted(liveId, uid).collect { res ->
                    res.onSuccess { _isCurrentUserMuted.value = it }
                }
            }
        }

        viewersJob?.cancel()
        viewersJob = scope.launch {
            sig.observeLiveViewers(liveId).collect { res ->
                res.onSuccess { list ->
                    val active = LivePresenceUtils.filterActiveViewers(list, System.currentTimeMillis())
                    _currentLiveViewers.value = active
                    val count = active.size
                    _liveViewerCount.value = count
                    if (isHost) {
                        if (count > peakViewersDuringBroadcast) {
                            peakViewersDuringBroadcast = count
                        }
                        if (count != lastHostSyncedViewerCount) {
                            lastHostSyncedViewerCount = count
                            launch { sig.updateHostViewerCount(liveId, count) }
                        }
                    }
                }
            }
        }
    }

    fun sendComment(text: String, isReaction: Boolean = false) {
        val stream = _currentBroadcastStream.value ?: _activeLiveToWatch.value ?: return
        if (!isReaction && _isCurrentUserMuted.value && _currentBroadcastStream.value == null) return
        val clean = text.trim()
        if (clean.isEmpty()) return
        val profile = userProfileProvider()
        val commentId = "lc_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        scope.launch {
            liveService?.sendLiveComment(
                liveId = stream.id,
                commentId = commentId,
                senderUsername = profile.username,
                senderAvatarUrl = profile.avatarUrl,
                text = clean,
                isReaction = isReaction
            )
        }
    }

    fun sendHeartReaction() {
        sendEmojiReaction("❤️")
    }

    fun sendEmojiReaction(emoji: String) {
        val stream = _activeLiveToWatch.value ?: return
        val cleanEmoji = emoji.trim().ifBlank { "❤️" }.take(8)
        if (cleanEmoji == "❤️" || cleanEmoji == "💖") {
            scope.launch {
                liveService?.incrementLikes(stream.id, stream.likesCount)
            }
        }
        sendComment(cleanEmoji, isReaction = true)
    }

    fun sendVirtualGift(
        gift: LiveVirtualGift,
        quantity: Int,
        note: String,
        resolvedGiftName: String
    ) {
        val stream = _activeLiveToWatch.value ?: return
        val safeQty = quantity.coerceIn(1, 5)
        val safeNote = note.trim().take(160)
        val profile = userProfileProvider()
        val tipId = "tip_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val totalCoins = (gift.coinCost * safeQty).coerceIn(1, 2500)

        val combo = comboTracker.recordGift(
            senderKey = liveService?.currentUserId().orEmpty().ifBlank { profile.username },
            giftId = gift.id,
            nowMillis = System.currentTimeMillis()
        )
        val localEvent = LiveGiftEvent(
            id = tipId,
            liveStreamId = stream.id,
            senderId = liveService?.currentUserId().orEmpty(),
            senderUsername = profile.username,
            senderAvatarUrl = profile.avatarUrl,
            giftId = gift.id,
            giftEmoji = gift.emoji,
            giftName = resolvedGiftName,
            coinValue = totalCoins,
            quantity = safeQty,
            message = safeNote,
            isDemoShoutout = true,
            comboCount = combo,
            createdAt = System.currentTimeMillis()
        )
        seenTipIds.add(tipId)
        _currentLiveGifts.value = _currentLiveGifts.value + localEvent
        showGiftBanner(localEvent)

        val chatLine = buildString {
            append("${gift.emoji} ×$safeQty $resolvedGiftName")
            if (safeNote.isNotEmpty()) append(" — $safeNote")
        }
        sendComment(chatLine, isReaction = true)

        scope.launch {
            liveService?.sendLiveTip(
                liveId = stream.id,
                tipId = tipId,
                senderUsername = profile.username,
                senderAvatarUrl = profile.avatarUrl,
                giftId = gift.id,
                giftEmoji = gift.emoji,
                giftName = resolvedGiftName,
                coinValue = totalCoins,
                quantity = safeQty,
                message = safeNote,
                isDemoShoutout = true
            )
        }
    }

    private fun showGiftBanner(event: LiveGiftEvent) {
        _activeGiftBanner.value = event
        giftBannerJob?.cancel()
        giftBannerJob = scope.launch {
            delay(4_500L)
            if (_activeGiftBanner.value?.id == event.id) {
                _activeGiftBanner.value = null
            }
        }
    }

    fun toggleMic() {
        webRtcManager?.toggleMicMuted()
    }

    fun toggleCamera() {
        webRtcManager?.toggleCameraEnabled()
    }

    fun switchCamera() {
        webRtcManager?.switchCamera()
    }

    fun dismissError() {
        _errorMessage.value = null
        webRtcManager?.clearError()
    }

    fun pinComment(comment: LiveComment) {
        val stream = _currentBroadcastStream.value ?: return
        _currentBroadcastStream.value = stream.copy(
            pinnedCommentId = comment.id,
            pinnedCommentAuthor = comment.senderUsername,
            pinnedCommentText = comment.text
        )
        scope.launch {
            liveService?.pinComment(stream.id, comment.id, comment.senderUsername, comment.text)
        }
    }

    fun unpinComment() {
        val stream = _currentBroadcastStream.value ?: return
        _currentBroadcastStream.value = stream.copy(
            pinnedCommentId = "",
            pinnedCommentAuthor = "",
            pinnedCommentText = ""
        )
        scope.launch {
            liveService?.unpinComment(stream.id)
        }
    }

    fun deleteComment(commentId: String) {
        val stream = _currentBroadcastStream.value ?: return
        _currentLiveComments.value = _currentLiveComments.value.filterNot { it.id == commentId }
        if (stream.pinnedCommentId == commentId) {
            unpinComment()
        }
        scope.launch {
            liveService?.deleteLiveComment(stream.id, commentId)
        }
    }

    fun toggleMuteViewer(viewerUid: String, username: String) {
        val stream = _currentBroadcastStream.value ?: return
        if (viewerUid.isBlank() || viewerUid == stream.hostUserId) return
        val currentlyMuted = viewerUid in _mutedUserIds.value
        _mutedUserIds.value = if (currentlyMuted) {
            _mutedUserIds.value - viewerUid
        } else {
            _mutedUserIds.value + viewerUid
        }
        scope.launch {
            if (currentlyMuted) {
                liveService?.unmuteViewer(stream.id, viewerUid)
            } else {
                liveService?.muteViewer(stream.id, viewerUid, username)
            }
        }
    }

    fun removeBlockedViewer(viewerUid: String, username: String) {
        val stream = _currentBroadcastStream.value ?: return
        if (viewerUid.isBlank() || viewerUid == stream.hostUserId) return
        _currentLiveComments.value = _currentLiveComments.value.filterNot {
            it.senderId == viewerUid || it.senderUsername.equals(username, ignoreCase = true)
        }
        _currentLiveViewers.value = _currentLiveViewers.value.filterNot { it.userId == viewerUid }
        _mutedUserIds.value = _mutedUserIds.value + viewerUid
        scope.launch {
            liveService?.muteViewer(stream.id, viewerUid, username)
            signalingService?.cleanupViewerSignaling(stream.id, viewerUid)
        }
    }

    private fun stopRoomObservers() {
        streamDetailJob?.cancel()
        streamDetailJob = null
        commentsJob?.cancel()
        commentsJob = null
        tipsJob?.cancel()
        tipsJob = null
        mutedJob?.cancel()
        mutedJob = null
        giftBannerJob?.cancel()
        giftBannerJob = null
        viewersJob?.cancel()
        viewersJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    fun release() {
        stopRoomObservers()
        activeStreamsJob?.cancel()
        rtcStateJob?.cancel()
        rtcErrorJob?.cancel()
        rtcFlagsJob?.cancel()
        webRtcManager?.release()
    }

    private fun FirestoreLiveStream.toUiModel(currentUid: String?): LiveStream = LiveStream(
        id = id,
        hostUserId = hostUserId,
        hostUsername = hostUsername,
        hostAvatarUrl = hostAvatarUrl,
        title = title,
        isLive = active,
        viewerCount = viewerCount.toInt().coerceAtLeast(0),
        likesCount = likesCount.toInt().coerceAtLeast(0),
        streamUrl = streamUrl,
        thumbnailUrl = thumbnailUrl,
        startedAt = startedAt?.toDate()?.time ?: System.currentTimeMillis(),
        isOwnStream = currentUid != null && currentUid == hostUserId,
        syncedToCloud = true,
        pinnedCommentId = pinnedCommentId,
        pinnedCommentAuthor = pinnedCommentAuthor,
        pinnedCommentText = pinnedCommentText
    )

    private fun FirestoreLiveComment.toUiModel(): LiveComment = LiveComment(
        id = id,
        liveStreamId = liveStreamId,
        senderId = senderId,
        senderUsername = senderUsername,
        senderAvatarUrl = senderAvatarUrl,
        text = text,
        isReaction = reaction,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun FirestoreLiveTip.toUiModel(): LiveGiftEvent = LiveGiftEvent(
        id = id,
        liveStreamId = liveStreamId,
        senderId = senderId,
        senderUsername = senderUsername,
        senderAvatarUrl = senderAvatarUrl,
        giftId = giftId,
        giftEmoji = giftEmoji,
        giftName = giftName,
        coinValue = coinValue,
        quantity = quantity,
        message = message,
        isDemoShoutout = isDemoShoutout,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}
