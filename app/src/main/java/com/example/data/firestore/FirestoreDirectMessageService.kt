package com.example.data.firestore

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

import com.example.crypto.EncryptedPayload
import com.example.crypto.EndToEndEncryptionManager

@Keep
@IgnoreExtraProperties
data class FirestoreConversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantUsernames: List<String> = emptyList(),
    val participantAvatarUrls: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageSenderUsername: String = "",
    @ServerTimestamp val lastMessageTime: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val isEncrypted: Boolean = false,
    val encryptionVersion: String = "",
    val lastMessageCiphertext: String = "",
    val lastMessageIv: String = "",
    val participantPublicKeys: Map<String, String> = emptyMap()
)

@Keep
@IgnoreExtraProperties
data class FirestoreMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val senderAvatarUrl: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val read: Boolean = false,
    val readAt: Timestamp? = null,
    val reactions: Map<String, String> = emptyMap(),
    val ciphertext: String = "",
    val iv: String = "",
    val encryptionVersion: String = "",
    val senderPublicKey: String = ""
)

class FirestoreDirectMessageService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "FirestoreDMService"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidId(id: String): Boolean {
            return id.isNotBlank() && id.length <= 128 && VALID_ID_REGEX.matches(id)
        }

        fun getDeterministicConversationId(user1: String, user2: String): String {
            val u1 = user1.trim().lowercase()
                .replace(".", "_")
                .replace("@", "")
                .replace(Regex("[^a-z0-9_\\-]+"), "_")
                .trim('_')
                .ifBlank { "user1" }
            val u2 = user2.trim().lowercase()
                .replace(".", "_")
                .replace("@", "")
                .replace(Regex("[^a-z0-9_\\-]+"), "_")
                .trim('_')
                .ifBlank { "user2" }
            val sorted = listOf(u1, u2).sorted()
            return "conv_${sorted[0]}_${sorted[1]}".take(128)
        }

        fun create(context: Context): FirestoreDirectMessageService {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            return FirestoreDirectMessageService(db)
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    fun isUserSignedIn(): Boolean = auth.currentUser != null

    /**
     * Real-time stream of conversations where the current user UID is a participant.
     */
    fun observeConversations(userId: String): Flow<Result<List<FirestoreConversation>>> {
        if (userId.isBlank() || !isValidId(userId)) {
            return flowOf(Result.failure(IllegalArgumentException("Valid authenticated userId is required")))
        }
        val path = "conversations"
        return firestore.collection(path)
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents
                    .mapNotNull { doc -> parseConversationSnapshot(doc) }
                    .sortedByDescending {
                        it.lastMessageTime?.seconds ?: it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L
                    }
                Result.success(list)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null && auth.currentUser?.uid != userId) {
                    return@catch
                }
                val rootError = firestoreError ?: error
                val wrapped = try {
                    handleFirestoreError(rootError, OperationType.LIST, path)
                } catch (logged: RuntimeException) {
                    logged
                }
                emit(Result.failure(wrapped))
            }
    }

    /**
     * Real-time stream of messages in a conversation ordered chronologically.
     */
    fun observeMessages(conversationId: String): Flow<Result<List<FirestoreMessage>>> {
        if (conversationId.isBlank() || !isValidId(conversationId)) {
            return flowOf(Result.failure(IllegalArgumentException("Valid conversationId is required")))
        }
        val path = "conversations/$conversationId/messages"
        return firestore.collection("conversations")
            .document(conversationId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc -> parseMessageSnapshot(doc) }
                Result.success(list)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null && auth.currentUser == null) {
                    return@catch
                }
                val rootError = firestoreError ?: error
                val wrapped = try {
                    handleFirestoreError(rootError, OperationType.LIST, path)
                } catch (logged: RuntimeException) {
                    logged
                }
                emit(Result.failure(wrapped))
            }
    }

    /**
     * Ensures a conversation document exists in Firestore when opening or starting a chat.
     */
    suspend fun ensureConversation(
        conversationId: String,
        recipientId: String,
        recipientUsername: String,
        recipientAvatarUrl: String = "",
        senderUsernameOverride: String? = null,
        senderAvatarUrl: String = "",
        participantPublicKeys: Map<String, String> = emptyMap(),
        isEncrypted: Boolean = true
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("User must sign in with Google to sync conversations"))
        val senderId = user.uid
        if (!isValidId(conversationId) || !isValidId(senderId)) {
            return Result.failure(IllegalArgumentException("Invalid conversation or user ID"))
        }

        val cleanRecipientId = recipientId.trim().takeIf { isValidId(it) }
            ?: "user_${recipientUsername.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_').ifBlank { "member" }}".take(128)
        val senderUsername = senderUsernameOverride?.trim()?.ifBlank { null }
            ?: user.displayName?.trim()?.ifBlank { null }
            ?: "your_username"
        val cleanRecipientUsername = recipientUsername.trim().ifBlank { "member" }.take(60)
        val convRef = firestore.collection("conversations").document(conversationId)
        val path = convRef.path
        val sanitizedKeys = participantPublicKeys.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .associate { it.key.take(128) to it.value.trim().take(512) }

        return try {
            val existing = convRef.get().await()
            if (!existing.exists()) {
                val ids = if (cleanRecipientId == senderId) listOf(senderId) else listOf(senderId, cleanRecipientId)
                val usernames = if (cleanRecipientId == senderId) listOf(senderUsername.take(60)) else listOf(senderUsername.take(60), cleanRecipientUsername)
                val avatars = if (cleanRecipientId == senderId) {
                    listOf(senderAvatarUrl.trim().take(500))
                } else {
                    listOf(senderAvatarUrl.trim().take(500), recipientAvatarUrl.trim().take(500))
                }
                val newConv = mutableMapOf<String, Any>(
                    "participantIds" to ids,
                    "participantUsernames" to usernames,
                    "participantAvatarUrls" to avatars,
                    "lastMessage" to "",
                    "lastMessageSenderId" to senderId,
                    "lastMessageSenderUsername" to senderUsername.take(60),
                    "lastMessageTime" to FieldValue.serverTimestamp(),
                    "isEncrypted" to isEncrypted,
                    "encryptionVersion" to EndToEndEncryptionManager.PROTOCOL_VERSION,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (sanitizedKeys.isNotEmpty()) {
                    newConv["participantPublicKeys"] = sanitizedKeys
                }
                convRef.set(newConv).await()
            } else if (sanitizedKeys.isNotEmpty()) {
                @Suppress("UNCHECKED_CAST")
                val existingKeys = (existing.get("participantPublicKeys") as? Map<String, String>) ?: emptyMap()
                val mergedKeys = existingKeys + sanitizedKeys
                if (mergedKeys != existingKeys) {
                    convRef.update(
                        mapOf(
                            "participantPublicKeys" to mergedKeys,
                            "isEncrypted" to isEncrypted,
                            "encryptionVersion" to EndToEndEncryptionManager.PROTOCOL_VERSION,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed ensuring conversation $conversationId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Sends a direct message atomically with parent conversation creation/update.
     * Deliberately excludes @DocumentId "id" from both conversation and message payloads.
     */
    suspend fun sendMessage(
        conversationId: String,
        text: String,
        recipientId: String,
        recipientUsername: String,
        senderUsernameOverride: String? = null,
        senderAvatarUrl: String = "",
        recipientAvatarUrl: String = "",
        encryptedPayload: EncryptedPayload? = null,
        participantPublicKeys: Map<String, String> = emptyMap(),
        messageId: String = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    ): Result<String> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("User must be signed in with Google to send cloud messages"))

        val cleanText = text.trim()
        if (encryptedPayload == null && (cleanText.isEmpty() || cleanText.length > 2000)) {
            return Result.failure(IllegalArgumentException("Message must be between 1 and 2000 characters"))
        }

        val senderId = user.uid
        if (!isValidId(conversationId) || !isValidId(senderId)) {
            return Result.failure(IllegalArgumentException("Invalid conversation or sender ID"))
        }

        val cleanRecipientId = recipientId.trim().takeIf { isValidId(it) }
            ?: "user_${recipientUsername.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_').ifBlank { "member" }}".take(128)
        val senderUsername = (senderUsernameOverride?.trim()?.ifBlank { null }
            ?: user.displayName?.trim()?.ifBlank { null }
            ?: "user").take(60)
        val cleanRecipientUsername = recipientUsername.trim().ifBlank { "member" }.take(60)
        val resolvedMessageId = messageId.trim().takeIf { isValidId(it) }
            ?: "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val convRef = firestore.collection("conversations").document(conversationId)
        val msgRef = convRef.collection("messages").document(resolvedMessageId)
        val path = msgRef.path

        val ids = if (cleanRecipientId == senderId) listOf(senderId) else listOf(senderId, cleanRecipientId)
        val usernames = if (cleanRecipientId == senderId) listOf(senderUsername) else listOf(senderUsername, cleanRecipientUsername)
        val avatars = if (cleanRecipientId == senderId) {
            listOf(senderAvatarUrl.trim().take(500))
        } else {
            listOf(senderAvatarUrl.trim().take(500), recipientAvatarUrl.trim().take(500))
        }
        val wireText = if (encryptedPayload != null) {
            EndToEndEncryptionManager.OPAQUE_CIPHER_LABEL
        } else {
            cleanText
        }
        val snippet = if (encryptedPayload != null) {
            EndToEndEncryptionManager.OPAQUE_CIPHER_LABEL
        } else {
            cleanText.take(1000)
        }
        val sanitizedKeys = buildMap<String, String> {
            for ((k, v) in participantPublicKeys) {
                if (k.isNotBlank() && v.isNotBlank()) put(k.take(128), v.trim().take(512))
            }
            if (encryptedPayload != null) {
                if (encryptedPayload.senderPublicKey.isNotBlank()) {
                    put(senderId, encryptedPayload.senderPublicKey.take(512))
                }
                if (encryptedPayload.recipientPublicKey.isNotBlank() && cleanRecipientId != senderId) {
                    put(cleanRecipientId, encryptedPayload.recipientPublicKey.take(512))
                }
            }
        }

        return try {
            firestore.runTransaction { transaction ->
                val convSnapshot = transaction.get(convRef)
                if (!convSnapshot.exists()) {
                    val newConv = mutableMapOf<String, Any>(
                        "participantIds" to ids,
                        "participantUsernames" to usernames,
                        "participantAvatarUrls" to avatars,
                        "lastMessage" to snippet,
                        "lastMessageSenderId" to senderId,
                        "lastMessageSenderUsername" to senderUsername,
                        "lastMessageTime" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (encryptedPayload != null) {
                        newConv["isEncrypted"] = true
                        newConv["encryptionVersion"] = encryptedPayload.version.take(32)
                        newConv["lastMessageCiphertext"] = encryptedPayload.ciphertext.take(4096)
                        newConv["lastMessageIv"] = encryptedPayload.iv.take(128)
                    }
                    if (sanitizedKeys.isNotEmpty()) {
                        newConv["participantPublicKeys"] = sanitizedKeys
                    }
                    transaction.set(convRef, newConv)
                } else {
                    val convUpdates = mutableMapOf<String, Any>(
                        "lastMessage" to snippet,
                        "lastMessageSenderId" to senderId,
                        "lastMessageSenderUsername" to senderUsername,
                        "lastMessageTime" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (encryptedPayload != null) {
                        convUpdates["isEncrypted"] = true
                        convUpdates["encryptionVersion"] = encryptedPayload.version.take(32)
                        convUpdates["lastMessageCiphertext"] = encryptedPayload.ciphertext.take(4096)
                        convUpdates["lastMessageIv"] = encryptedPayload.iv.take(128)
                    }
                    if (sanitizedKeys.isNotEmpty()) {
                        @Suppress("UNCHECKED_CAST")
                        val existingKeys = (convSnapshot.get("participantPublicKeys") as? Map<String, String>) ?: emptyMap()
                        convUpdates["participantPublicKeys"] = existingKeys + sanitizedKeys
                    }
                    transaction.update(convRef, convUpdates)
                }

                val newMsg = mutableMapOf<String, Any>(
                    "conversationId" to conversationId,
                    "senderId" to senderId,
                    "senderUsername" to senderUsername,
                    "senderAvatarUrl" to senderAvatarUrl.trim().take(1000),
                    "text" to wireText,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "read" to false
                )
                if (encryptedPayload != null) {
                    newMsg["ciphertext"] = encryptedPayload.ciphertext.take(4096)
                    newMsg["iv"] = encryptedPayload.iv.take(128)
                    newMsg["encryptionVersion"] = encryptedPayload.version.take(32)
                    newMsg["senderPublicKey"] = encryptedPayload.senderPublicKey.take(512)
                }
                transaction.set(msgRef, newMsg)
            }.await()

            Log.d(TAG, "Message $resolvedMessageId sent successfully to conversation $conversationId")
            Result.success(resolvedMessageId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send message at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Marks a single incoming message as read in Firestore.
     */
    suspend fun markMessageRead(conversationId: String, messageId: String): Result<Unit> {
        auth.currentUser
            ?: return Result.failure(IllegalStateException("User must be signed in"))
        if (!isValidId(conversationId) || !isValidId(messageId)) {
            return Result.failure(IllegalArgumentException("Invalid conversation or message ID"))
        }
        val docRef = firestore.collection("conversations")
            .document(conversationId)
            .collection("messages")
            .document(messageId)
        val path = docRef.path
        return try {
            docRef.update(
                mapOf(
                    "read" to true,
                    "readAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.UPDATE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed marking message read at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Batch-marks unread incoming messages as read when opening/viewing a chat.
     */
    suspend fun markMessagesAsRead(conversationId: String, messageIds: List<String>): Result<Unit> {
        auth.currentUser
            ?: return Result.failure(IllegalStateException("User must be signed in"))
        val validIds = messageIds.filter { isValidId(it) }.distinct().take(50)
        if (!isValidId(conversationId) || validIds.isEmpty()) return Result.success(Unit)
        val col = firestore.collection("conversations")
            .document(conversationId)
            .collection("messages")
        val path = "conversations/$conversationId/messages"
        return try {
            val batch = firestore.batch()
            val updates = mapOf(
                "read" to true,
                "readAt" to FieldValue.serverTimestamp()
            )
            for (msgId in validIds) {
                batch.update(col.document(msgId), updates)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.UPDATE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed batch marking messages read at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Toggles the current authenticated user's emoji reaction on a message in Firestore.
     * Passing the same emoji already set by this user removes the reaction.
     */
    suspend fun toggleMessageReaction(
        conversationId: String,
        messageId: String,
        emoji: String
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("User must be signed in"))
        val uid = user.uid
        val cleanEmoji = emoji.trim()
        if (!isValidId(conversationId) || !isValidId(messageId) || !isValidId(uid)) {
            return Result.failure(IllegalArgumentException("Invalid conversation, message, or user ID"))
        }
        if (cleanEmoji.length > 16) {
            return Result.failure(IllegalArgumentException("Invalid emoji reaction"))
        }
        val docRef = firestore.collection("conversations")
            .document(conversationId)
            .collection("messages")
            .document(messageId)
        val path = docRef.path
        return try {
            firestore.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    throw IllegalStateException("Message not found")
                }
                @Suppress("UNCHECKED_CAST")
                val existingReactions = (snap.get("reactions") as? Map<String, String>)
                    ?.toMutableMap() ?: mutableMapOf()
                if (cleanEmoji.isEmpty() || existingReactions[uid] == cleanEmoji) {
                    existingReactions.remove(uid)
                } else {
                    existingReactions[uid] = cleanEmoji
                }
                tx.update(docRef, "reactions", existingReactions)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.UPDATE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed toggling message reaction at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Unsends (deletes) a single message authored by the current authenticated user
     * and refreshes the parent conversation's lastMessage preview in Firestore.
     */
    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        auth.currentUser
            ?: return Result.failure(IllegalStateException("User must be signed in"))
        if (!isValidId(conversationId) || !isValidId(messageId)) {
            return Result.failure(IllegalArgumentException("Invalid conversation or message ID"))
        }
        val convRef = firestore.collection("conversations").document(conversationId)
        val docRef = convRef.collection("messages").document(messageId)
        val path = docRef.path
        return try {
            docRef.delete().await()
            val latestSnap = convRef.collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()
            val latestMsg = latestSnap.documents.firstOrNull()?.let { parseMessageSnapshot(it) }
            val convUpdate = if (latestMsg != null) {
                mutableMapOf<String, Any>(
                    "lastMessage" to latestMsg.text.take(1000),
                    "lastMessageSenderId" to latestMsg.senderId.take(128),
                    "lastMessageSenderUsername" to latestMsg.senderUsername.take(60),
                    "lastMessageTime" to (latestMsg.createdAt ?: FieldValue.serverTimestamp()),
                    "lastMessageCiphertext" to latestMsg.ciphertext.take(4096),
                    "lastMessageIv" to latestMsg.iv.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mutableMapOf<String, Any>(
                    "lastMessage" to "",
                    "lastMessageSenderId" to "",
                    "lastMessageSenderUsername" to "",
                    "lastMessageTime" to FieldValue.serverTimestamp(),
                    "lastMessageCiphertext" to "",
                    "lastMessageIv" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            convRef.update(convUpdate).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.DELETE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed deleting message at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun parseConversationSnapshot(doc: DocumentSnapshot): FirestoreConversation? {
        if (!doc.exists()) return null
        val participantIds = (doc.get("participantIds") as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()
        val participantUsernames = (doc.get("participantUsernames") as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()
        val participantAvatarUrls = (doc.get("participantAvatarUrls") as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()
        val rawPublicKeys = doc.get("participantPublicKeys") as? Map<*, *>
        val participantPublicKeys = rawPublicKeys?.entries
            ?.mapNotNull { entry ->
                val k = entry.key as? String
                val v = entry.value as? String
                if (!k.isNullOrBlank() && !v.isNullOrBlank()) k to v else null
            }?.toMap() ?: emptyMap()
        return FirestoreConversation(
            id = doc.id,
            participantIds = participantIds,
            participantUsernames = participantUsernames,
            participantAvatarUrls = participantAvatarUrls,
            lastMessage = doc.getString("lastMessage") ?: "",
            lastMessageSenderId = doc.getString("lastMessageSenderId") ?: "",
            lastMessageSenderUsername = doc.getString("lastMessageSenderUsername") ?: "",
            lastMessageTime = doc.getTimestamp("lastMessageTime", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            isEncrypted = doc.getBoolean("isEncrypted") ?: false,
            encryptionVersion = doc.getString("encryptionVersion") ?: "",
            lastMessageCiphertext = doc.getString("lastMessageCiphertext") ?: "",
            lastMessageIv = doc.getString("lastMessageIv") ?: "",
            participantPublicKeys = participantPublicKeys
        )
    }

    private fun parseMessageSnapshot(doc: DocumentSnapshot): FirestoreMessage? {
        if (!doc.exists()) return null
        val text = doc.getString("text") ?: return null
        val rawReactions = doc.get("reactions") as? Map<*, *>
        val reactions = rawReactions?.entries
            ?.mapNotNull { entry ->
                val k = entry.key as? String
                val v = entry.value as? String
                if (!k.isNullOrBlank() && !v.isNullOrBlank()) k to v else null
            }?.toMap() ?: emptyMap()
        return FirestoreMessage(
            id = doc.id,
            conversationId = doc.getString("conversationId") ?: "",
            senderId = doc.getString("senderId") ?: "",
            senderUsername = doc.getString("senderUsername") ?: "",
            senderAvatarUrl = doc.getString("senderAvatarUrl") ?: "",
            text = text,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            read = doc.getBoolean("read") ?: false,
            readAt = doc.getTimestamp("readAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            reactions = reactions,
            ciphertext = doc.getString("ciphertext") ?: "",
            iv = doc.getString("iv") ?: "",
            encryptionVersion = doc.getString("encryptionVersion") ?: "",
            senderPublicKey = doc.getString("senderPublicKey") ?: ""
        )
    }
}
