package com.example.data.firestore

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

enum class LiveConnectionState {
    IDLE,
    REQUESTING_PERMISSIONS,
    STARTING,
    CONNECTING,
    LIVE,
    RECONNECTING,
    ENDED,
    ERROR
}

enum class LiveIceCandidateRole(val subcollection: String) {
    HOST("hostCandidates"),
    VIEWER("viewerCandidates")
}

@Keep
@IgnoreExtraProperties
data class LiveViewerPresence(
    @DocumentId val userId: String = "",
    val username: String = "viewer",
    val avatarUrl: String = "",
    val state: String = "joining",
    val joinedAtMillis: Long = 0L,
    val lastHeartbeatAtMillis: Long = 0L
)

@Keep
data class WebRtcIceCandidateData(
    val id: String = "",
    val sdpMid: String? = null,
    val sdpMLineIndex: Int = 0,
    val sdp: String = "",
    val createdAtMillis: Long = 0L
)

@Keep
data class LiveSignalingSession(
    val viewerId: String = "",
    val status: String = STATUS_AWAITING_OFFER,
    val hostOfferSdp: String? = null,
    val hostOfferType: String? = null,
    val viewerAnswerSdp: String? = null,
    val viewerAnswerType: String? = null,
    val updatedAtMillis: Long = 0L
) {
    companion object {
        const val STATUS_AWAITING_OFFER = "awaiting_offer"
        const val STATUS_OFFER_SENT = "offer_sent"
        const val STATUS_ANSWER_RECEIVED = "answer_received"
    }
}

data class LiveBroadcastSummary(
    val title: String,
    val durationSeconds: Long,
    val peakViewers: Int,
    val likesCount: Int,
    val commentsCount: Int,
    val giftsCount: Int = 0
)

object LivePresenceUtils {
    const val DEFAULT_STALE_THRESHOLD_MS = 35_000L
    const val HEARTBEAT_INTERVAL_MS = 12_000L

    /**
     * Returns distinct viewers whose heartbeat is within [staleThresholdMs] of [nowMillis].
     */
    fun filterActiveViewers(
        viewers: List<LiveViewerPresence>,
        nowMillis: Long,
        staleThresholdMs: Long = DEFAULT_STALE_THRESHOLD_MS
    ): List<LiveViewerPresence> {
        val cutoff = nowMillis - staleThresholdMs
        return viewers
            .filter { it.userId.isNotBlank() && it.lastHeartbeatAtMillis >= cutoff }
            .distinctBy { it.userId }
            .sortedByDescending { it.lastHeartbeatAtMillis }
    }

    /**
     * Computes deduplicated active viewer count excluding stale presence records.
     */
    fun computeActiveViewerCount(
        viewers: List<LiveViewerPresence>,
        nowMillis: Long,
        staleThresholdMs: Long = DEFAULT_STALE_THRESHOLD_MS
    ): Int = filterActiveViewers(viewers, nowMillis, staleThresholdMs).size

    fun formatDuration(elapsedSeconds: Long): String {
        val safe = elapsedSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

class FirestoreLiveSignalingService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val COLLECTION_LIVE_STREAMS = "liveStreams"
        private const val SUBCOLLECTION_VIEWERS = "viewers"
        private const val SUBCOLLECTION_SIGNALING = "signaling"

        fun create(context: Context): FirestoreLiveSignalingService {
            val databaseId = context.getString(R.string.firestore_database_id)
            return FirestoreLiveSignalingService(FirebaseFirestore.getInstance(databaseId))
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    private fun parseViewer(doc: DocumentSnapshot): LiveViewerPresence? {
        if (!doc.exists()) return null
        val userId = doc.getString("userId") ?: doc.id
        if (userId.isBlank()) return null
        val username = doc.getString("username") ?: "viewer"
        val avatarUrl = doc.getString("avatarUrl") ?: ""
        val state = doc.getString("state") ?: "joining"
        val joined = doc.getTimestamp("joinedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
        val heartbeat = doc.getTimestamp("lastHeartbeatAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: joined
        return LiveViewerPresence(
            userId = userId,
            username = username,
            avatarUrl = avatarUrl,
            state = state,
            joinedAtMillis = joined,
            lastHeartbeatAtMillis = heartbeat
        )
    }

    private fun parseSignaling(doc: DocumentSnapshot): LiveSignalingSession? {
        if (!doc.exists()) return null
        val viewerId = doc.getString("viewerId") ?: doc.id
        val status = doc.getString("status") ?: LiveSignalingSession.STATUS_AWAITING_OFFER
        val updated = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L
        return LiveSignalingSession(
            viewerId = viewerId,
            status = status,
            hostOfferSdp = doc.getString("hostOfferSdp"),
            hostOfferType = doc.getString("hostOfferType"),
            viewerAnswerSdp = doc.getString("viewerAnswerSdp"),
            viewerAnswerType = doc.getString("viewerAnswerType"),
            updatedAtMillis = updated
        )
    }

    private fun parseIceCandidate(doc: DocumentSnapshot): WebRtcIceCandidateData? {
        if (!doc.exists()) return null
        val sdp = doc.getString("sdp") ?: return null
        val sdpMLineIndex = (doc.get("sdpMLineIndex") as? Number)?.toInt() ?: 0
        val created = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L
        return WebRtcIceCandidateData(
            id = doc.id,
            sdpMid = doc.getString("sdpMid"),
            sdpMLineIndex = sdpMLineIndex,
            sdp = sdp,
            createdAtMillis = created
        )
    }

    fun observeLiveViewers(liveId: String): Flow<Result<List<LiveViewerPresence>>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .collection(SUBCOLLECTION_VIEWERS)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull(::parseViewer)
                Result.success(list)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    suspend fun joinLiveAsViewer(
        liveId: String,
        username: String,
        avatarUrl: String,
        state: String = "joining"
    ): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in required to join live stream"))
        if (!FirestoreLiveService.isValidId(liveId)) {
            return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        }
        val path = "$COLLECTION_LIVE_STREAMS/$liveId/$SUBCOLLECTION_VIEWERS/$uid"
        return try {
            val safeState = if (state == "connected") "connected" else "joining"
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "username" to username.trim().ifBlank { "viewer" }.take(60),
                "avatarUrl" to avatarUrl.take(1000),
                "state" to safeState,
                "joinedAt" to FieldValue.serverTimestamp(),
                "lastHeartbeatAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_VIEWERS)
                .document(uid)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.CREATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun heartbeatViewer(
        liveId: String,
        username: String,
        avatarUrl: String,
        state: String
    ): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!FirestoreLiveService.isValidId(liveId)) {
            return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        }
        val safeState = if (state == "connected") "connected" else "joining"
        val docRef = firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .collection(SUBCOLLECTION_VIEWERS)
            .document(uid)
        return try {
            val payload = mapOf(
                "userId" to uid,
                "username" to username.trim().ifBlank { "viewer" }.take(60),
                "avatarUrl" to avatarUrl.take(1000),
                "state" to safeState,
                "lastHeartbeatAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun leaveLiveAsViewer(liveId: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (!FirestoreLiveService.isValidId(liveId)) return Result.success(Unit)
        return try {
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_VIEWERS)
                .document(uid)
                .delete()
                .await()
            cleanupViewerSignaling(liveId, uid)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun updateHostViewerCount(liveId: String, count: Int): Result<Unit> {
        currentUserId() ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!FirestoreLiveService.isValidId(liveId)) {
            return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        }
        return try {
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .update(
                    mapOf(
                        "viewerCount" to count.coerceAtLeast(0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun requestOfferAsViewer(liveId: String): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!FirestoreLiveService.isValidId(liveId)) {
            return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        }
        val path = "$COLLECTION_LIVE_STREAMS/$liveId/$SUBCOLLECTION_SIGNALING/$uid"
        return try {
            val payload = hashMapOf<String, Any>(
                "viewerId" to uid,
                "status" to LiveSignalingSession.STATUS_AWAITING_OFFER,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_SIGNALING)
                .document(uid)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.CREATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun writeHostOffer(
        liveId: String,
        viewerId: String,
        sdp: String,
        type: String
    ): Result<Unit> {
        currentUserId() ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!FirestoreLiveService.isValidId(liveId) || !FirestoreLiveService.isValidId(viewerId)) {
            return Result.failure(IllegalArgumentException("Invalid signaling ID"))
        }
        return try {
            val payload = mapOf(
                "viewerId" to viewerId,
                "hostOfferSdp" to sdp.take(65536),
                "hostOfferType" to type.take(24),
                "status" to LiveSignalingSession.STATUS_OFFER_SENT,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_SIGNALING)
                .document(viewerId)
                .set(payload, SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun writeViewerAnswer(
        liveId: String,
        sdp: String,
        type: String
    ): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!FirestoreLiveService.isValidId(liveId)) {
            return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        }
        return try {
            val payload = mapOf(
                "viewerAnswerSdp" to sdp.take(65536),
                "viewerAnswerType" to type.take(24),
                "status" to LiveSignalingSession.STATUS_ANSWER_RECEIVED,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_SIGNALING)
                .document(uid)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    fun observeSignalingSessionsForHost(liveId: String): Flow<Result<List<LiveSignalingSession>>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .collection(SUBCOLLECTION_SIGNALING)
            .snapshots()
            .map { snapshot ->
                Result.success(snapshot.documents.mapNotNull(::parseSignaling))
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    fun observeSignalingSession(liveId: String, viewerId: String): Flow<Result<LiveSignalingSession?>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .collection(SUBCOLLECTION_SIGNALING)
            .document(viewerId)
            .snapshots()
            .map { snapshot -> Result.success(parseSignaling(snapshot)) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    suspend fun addIceCandidate(
        liveId: String,
        viewerId: String,
        role: LiveIceCandidateRole,
        sdpMid: String?,
        sdpMLineIndex: Int,
        sdp: String
    ): Result<Unit> {
        currentUserId() ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!FirestoreLiveService.isValidId(liveId) || !FirestoreLiveService.isValidId(viewerId)) {
            return Result.failure(IllegalArgumentException("Invalid candidate path"))
        }
        val safeSdp = sdp.trim().take(2048)
        if (safeSdp.isEmpty()) return Result.success(Unit)
        return try {
            val candidateId = "ice_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = hashMapOf<String, Any>(
                "sdp" to safeSdp,
                "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!sdpMid.isNullOrBlank()) {
                payload["sdpMid"] = sdpMid.take(64)
            }
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_SIGNALING)
                .document(viewerId)
                .collection(role.subcollection)
                .document(candidateId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    fun observeIceCandidates(
        liveId: String,
        viewerId: String,
        role: LiveIceCandidateRole
    ): Flow<Result<List<WebRtcIceCandidateData>>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .collection(SUBCOLLECTION_SIGNALING)
            .document(viewerId)
            .collection(role.subcollection)
            .snapshots()
            .map { snapshot ->
                Result.success(snapshot.documents.mapNotNull(::parseIceCandidate))
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    suspend fun cleanupViewerSignaling(liveId: String, viewerId: String): Result<Unit> {
        return try {
            val signalingRef = firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_SIGNALING)
                .document(viewerId)
            for (role in LiveIceCandidateRole.entries) {
                runCatching {
                    val docs = signalingRef.collection(role.subcollection).get().await()
                    docs.documents.forEach { it.reference.delete().await() }
                }
            }
            runCatching { signalingRef.delete().await() }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun clearAllStreamPresenceAndSignaling(liveId: String): Result<Unit> {
        return try {
            val streamRef = firestore.collection(COLLECTION_LIVE_STREAMS).document(liveId)
            val signalingDocs = runCatching { streamRef.collection(SUBCOLLECTION_SIGNALING).get().await() }.getOrNull()
            signalingDocs?.documents?.forEach { doc ->
                cleanupViewerSignaling(liveId, doc.id)
            }
            val viewerDocs = runCatching { streamRef.collection(SUBCOLLECTION_VIEWERS).get().await() }.getOrNull()
            viewerDocs?.documents?.forEach { doc ->
                runCatching { doc.reference.delete().await() }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }
}
