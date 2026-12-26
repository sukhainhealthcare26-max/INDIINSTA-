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
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class FirestoreUser(
    @DocumentId val id: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val isFollowing: Boolean = false,
    val e2eePublicKey: String = ""
) {
    /**
     * Write payload matching /users/{userId} rules.
     * Deliberately excludes @DocumentId "id" and client-only "isFollowing".
     */
    fun toProfileWriteMap(): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>(
            "username" to username.trim().take(60),
            "displayName" to displayName.trim().take(80),
            "avatarUrl" to avatarUrl.trim().take(1000),
            "bio" to bio.trim().take(500),
            "followersCount" to followersCount.coerceAtLeast(0),
            "followingCount" to followingCount.coerceAtLeast(0),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (e2eePublicKey.isNotBlank()) {
            map["e2eePublicKey"] = e2eePublicKey.trim().take(512)
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class FollowingRecord(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val targetUsername: String = "",
    val targetDisplayName: String = "",
    val targetAvatarUrl: String = "",
    @ServerTimestamp val followedAt: Timestamp? = null
) {
    /**
     * Write payload matching /users/{userId}/following/{followingId} rules.
     * Deliberately excludes @DocumentId "id".
     */
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "targetUserId" to targetUserId,
        "targetUsername" to targetUsername.trim().take(60),
        "targetDisplayName" to targetDisplayName.trim().take(80),
        "targetAvatarUrl" to targetAvatarUrl.trim().take(1000),
        "followedAt" to FieldValue.serverTimestamp()
    )
}

class FirestoreUserService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "FirestoreUserService"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidId(id: String): Boolean {
            return id.isNotBlank() && id.length <= 128 && VALID_ID_REGEX.matches(id)
        }

        fun canonicalTargetUserId(rawId: String, username: String): String {
            val trimmed = rawId.trim()
            if (isValidId(trimmed)) return trimmed
            val cleanHandle = username.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_')
            return "user_${cleanHandle.ifBlank { "member" }}".take(128)
        }

        val SEED_USERS = listOf(
            FirestoreUser(
                id = "user_alex",
                username = "alex_adventures",
                displayName = "Alex Rivers",
                avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=300&q=80",
                bio = "Outdoor photographer & mountain trail guide 🏔️",
                followersCount = 14200,
                followingCount = 421
            ),
            FirestoreUser(
                id = "user_elena",
                username = "elena.design",
                displayName = "Elena Rostova",
                avatarUrl = "https://i.pravatar.cc/150?img=20",
                bio = "UI/UX & Architectural aesthetics • Tokyo / Milan 🏛️",
                followersCount = 28900,
                followingCount = 312
            ),
            FirestoreUser(
                id = "user_urban",
                username = "urban_nomad",
                displayName = "Kai Tanaka",
                avatarUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?auto=format&fit=crop&w=300&q=80",
                bio = "Street photography & cinematic night walks 📸",
                followersCount = 9850,
                followingCount = 194
            ),
            FirestoreUser(
                id = "user_sophia",
                username = "sophia.vibes",
                displayName = "Sophia Martinez",
                avatarUrl = "https://images.unsplash.com/photo-1494790108377-be9c29b29330?auto=format&fit=crop&w=300&q=80",
                bio = "Visual storyteller, latte art lover & coffee explorer ☕",
                followersCount = 16300,
                followingCount = 520
            ),
            FirestoreUser(
                id = "user_marcus",
                username = "marcus_lens",
                displayName = "Marcus Vance",
                avatarUrl = "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?auto=format&fit=crop&w=300&q=80",
                bio = "Golden hour portraits & medium format film 🎞️",
                followersCount = 34100,
                followingCount = 612
            ),
            FirestoreUser(
                id = "user_chef_marco",
                username = "chef.marco",
                displayName = "Marco Rossi",
                avatarUrl = "https://images.unsplash.com/photo-1577219491135-ce391730fb2c?auto=format&fit=crop&w=300&q=80",
                bio = "Artisan pasta & wood-fired sourdough master 🍕🍝",
                followersCount = 45200,
                followingCount = 280
            ),
            FirestoreUser(
                id = "user_clara",
                username = "clara_travels",
                displayName = "Clara Dupont",
                avatarUrl = "https://images.unsplash.com/photo-1524504388940-b1c1722653e1?auto=format&fit=crop&w=300&q=80",
                bio = "Solo backpacker through 42 countries ✈️🎒",
                followersCount = 51200,
                followingCount = 410
            ),
            FirestoreUser(
                id = "user_zack",
                username = "zack_fitness",
                displayName = "Zack Taylor",
                avatarUrl = "https://images.unsplash.com/photo-1539571696357-5a69c17a67c6?auto=format&fit=crop&w=300&q=80",
                bio = "Daily mobility drills, calisthenics & mindful wellness 💪",
                followersCount = 21700,
                followingCount = 189
            )
        )

        fun findSeedUserByUsername(username: String): FirestoreUser? {
            val clean = username.trim().removePrefix("@")
            return SEED_USERS.firstOrNull { it.username.equals(clean, ignoreCase = true) }
        }

        fun create(context: Context): FirestoreUserService {
            val databaseId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            return FirestoreUserService(db)
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    fun isUserSignedIn(): Boolean = auth.currentUser != null

    /**
     * Seeds initial user documents to Firestore when authenticated (without overwriting existing follower counts).
     * Never writes the @DocumentId "id" key or client-only fields.
     */
    suspend fun seedInitialUsers() {
        auth.currentUser ?: return
        runCatching {
            for (user in SEED_USERS) {
                val docRef = firestore.collection("users").document(user.id)
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    docRef.set(user.toProfileWriteMap()).await()
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "Failed seeding initial Firestore users: ${e.message}")
        }
    }

    /**
     * Ensures the authenticated user's own /users/{uid} profile document exists in Firestore
     * and publishes their E2EE public key if provided.
     */
    suspend fun ensureCurrentUserProfile(
        username: String,
        displayName: String,
        avatarUrl: String,
        bio: String,
        initialFollowersCount: Int = 0,
        initialFollowingCount: Int = 0,
        e2eePublicKey: String = ""
    ): Result<FirestoreUser> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("User must sign in with Google before accessing Firestore."))
        if (!isValidId(uid)) {
            return Result.failure(IllegalArgumentException("Invalid uid"))
        }
        val path = "users/$uid"
        return try {
            val docRef = firestore.collection("users").document(uid)
            val snap = docRef.get().await()
            val cleanPubKey = e2eePublicKey.trim().take(512)
            if (snap.exists()) {
                val existing = parseUserSnapshot(snap) ?: FirestoreUser(
                    id = uid,
                    username = username,
                    displayName = displayName,
                    avatarUrl = avatarUrl,
                    bio = bio,
                    followersCount = initialFollowersCount,
                    followingCount = initialFollowingCount,
                    e2eePublicKey = cleanPubKey
                )
                if (cleanPubKey.isNotBlank() && existing.e2eePublicKey != cleanPubKey) {
                    runCatching {
                        docRef.update(
                            mapOf(
                                "e2eePublicKey" to cleanPubKey,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                Result.success(
                    if (cleanPubKey.isNotBlank()) existing.copy(e2eePublicKey = cleanPubKey) else existing
                )
            } else {
                val firebaseUser = auth.currentUser
                val derivedHandle = firebaseUser?.email
                    ?.substringBefore('@')
                    ?.lowercase()
                    ?.replace(Regex("[^a-z0-9._]+"), "_")
                    ?.trim('_')
                    ?.takeIf { it.length >= 3 }
                    ?: firebaseUser?.displayName
                        ?.lowercase()
                        ?.replace(Regex("[^a-z0-9._]+"), "_")
                        ?.trim('_')
                        ?.takeIf { it.length >= 3 }
                val resolvedUsername = if (username.isBlank() || username == "your_username") {
                    derivedHandle ?: "user_${uid.take(6).lowercase()}"
                } else {
                    username
                }
                val resolvedDisplayName = if (displayName.isBlank() || displayName == "Creative Explorer") {
                    firebaseUser?.displayName?.takeIf { it.isNotBlank() } ?: resolvedUsername
                } else {
                    displayName
                }
                val resolvedAvatarUrl = if (avatarUrl.isBlank() || avatarUrl.startsWith("https://i.pravatar.cc/150?img=1")) {
                    firebaseUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() } ?: avatarUrl
                } else {
                    avatarUrl
                }
                val created = FirestoreUser(
                    id = uid,
                    username = resolvedUsername,
                    displayName = resolvedDisplayName,
                    avatarUrl = resolvedAvatarUrl,
                    bio = bio,
                    followersCount = initialFollowersCount.coerceAtLeast(0),
                    followingCount = initialFollowingCount.coerceAtLeast(0),
                    e2eePublicKey = cleanPubKey
                )
                docRef.set(created.toProfileWriteMap()).await()
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.CREATE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed ensuring current user profile at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Persists profile edits (displayName, bio, optional avatarUrl) to /users/{uid}.
     */
    suspend fun updateCurrentUserProfile(
        displayName: String,
        bio: String,
        avatarUrl: String? = null,
        fallbackUsername: String = "your_username"
    ): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("User must sign in with Google to save profile to Firestore."))
        if (!isValidId(uid)) {
            return Result.failure(IllegalArgumentException("Invalid uid"))
        }
        val path = "users/$uid"
        return try {
            val docRef = firestore.collection("users").document(uid)
            val snap = docRef.get().await()
            val cleanName = displayName.trim().take(80)
            val cleanBio = bio.trim().take(500)
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!avatarUrl.isNullOrBlank()) {
                    updates["avatarUrl"] = avatarUrl.trim().take(1000)
                }
                docRef.update(updates).await()
            } else {
                val created = FirestoreUser(
                    id = uid,
                    username = fallbackUsername.ifBlank { auth.currentUser?.displayName ?: "your_username" },
                    displayName = cleanName.ifBlank { fallbackUsername },
                    avatarUrl = avatarUrl.orEmpty(),
                    bio = cleanBio
                )
                docRef.set(created.toProfileWriteMap()).await()
            }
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
            Log.e(TAG, "Failed updating profile at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Persists a newly registered user's chosen username, displayName, and bio to /users/{uid}.
     */
    suspend fun upsertSignUpProfile(
        username: String,
        displayName: String,
        bio: String,
        avatarUrl: String? = null,
        e2eePublicKey: String = ""
    ): Result<FirestoreUser> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("User must sign in with Google before saving profile."))
        if (!isValidId(uid)) {
            return Result.failure(IllegalArgumentException("Invalid uid"))
        }
        val cleanUsername = username.trim().removePrefix("@").lowercase().take(60)
        if (cleanUsername.isBlank()) {
            return Result.failure(IllegalArgumentException("Username cannot be blank"))
        }
        val cleanName = displayName.trim().take(80).ifBlank { cleanUsername }
        val cleanBio = bio.trim().take(500)
        val cleanAvatar = avatarUrl?.trim()?.take(1000).orEmpty()
        val cleanPubKey = e2eePublicKey.trim().take(512)
        val path = "users/$uid"
        return try {
            val docRef = firestore.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = parseUserSnapshot(snap)
                val updates = mutableMapOf<String, Any>(
                    "username" to cleanUsername,
                    "displayName" to cleanName,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanAvatar.isNotBlank()) {
                    updates["avatarUrl"] = cleanAvatar
                }
                if (cleanPubKey.isNotBlank()) {
                    updates["e2eePublicKey"] = cleanPubKey
                }
                docRef.update(updates).await()
                val updated = (existing ?: FirestoreUser(id = uid)).copy(
                    id = uid,
                    username = cleanUsername,
                    displayName = cleanName,
                    bio = cleanBio,
                    avatarUrl = cleanAvatar.ifBlank { existing?.avatarUrl.orEmpty() },
                    e2eePublicKey = cleanPubKey.ifBlank { existing?.e2eePublicKey.orEmpty() }
                )
                Result.success(updated)
            } else {
                val created = FirestoreUser(
                    id = uid,
                    username = cleanUsername,
                    displayName = cleanName,
                    avatarUrl = cleanAvatar,
                    bio = cleanBio,
                    followersCount = 0,
                    followingCount = 0,
                    e2eePublicKey = cleanPubKey
                )
                docRef.set(created.toProfileWriteMap()).await()
                Result.success(created)
            }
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
            Log.e(TAG, "Failed upserting sign-up profile at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun fetchUserPublicKey(userId: String): String? {
        if (!isValidId(userId)) return null
        return runCatching {
            firestore.collection("users")
                .document(userId)
                .get()
                .await()
                .getString("e2eePublicKey")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun findUserByUsername(username: String): FirestoreUser? {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank()) return null
        return runCatching {
            val exact = firestore.collection("users")
                .whereEqualTo("username", clean)
                .limit(1)
                .get()
                .await()
                .documents
                .firstOrNull()
                ?.let { parseUserSnapshot(it) }
            if (exact != null) return@runCatching exact
            val lower = clean.lowercase()
            if (lower != clean) {
                firestore.collection("users")
                    .whereEqualTo("username", lower)
                    .limit(1)
                    .get()
                    .await()
                    .documents
                    .firstOrNull()
                    ?.let { parseUserSnapshot(it) }
            } else {
                null
            }
        }.getOrNull()
    }

    /**
     * Real-time stream of the current authenticated user's profile document (/users/{uid}).
     */
    fun observeCurrentUserProfile(): Flow<Result<FirestoreUser?>> {
        val uid = currentUserId()
            ?: return flowOf(Result.failure(IllegalStateException("Sign in with Google to sync profile counts.")))
        if (!isValidId(uid)) {
            return flowOf(Result.failure(IllegalArgumentException("Invalid uid")))
        }
        val path = "users/$uid"
        return firestore.collection("users")
            .document(uid)
            .snapshots()
            .map { snap ->
                Result.success(parseUserSnapshot(snap))
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null && currentUserId() != uid) return@catch
                val rootError = firestoreError ?: error
                val wrapped = try {
                    handleFirestoreError(rootError, OperationType.GET, path)
                } catch (logged: RuntimeException) {
                    logged
                }
                emit(Result.failure(wrapped))
            }
    }

    /**
     * Real-time stream of the current authenticated user's followed accounts (/users/{uid}/following).
     */
    fun observeFollowingRecords(): Flow<Result<List<FollowingRecord>>> {
        val uid = currentUserId()
            ?: return flowOf(Result.failure(IllegalStateException("Sign in with Google to view following list.")))
        if (!isValidId(uid)) {
            return flowOf(Result.failure(IllegalArgumentException("Invalid uid")))
        }
        val path = "users/$uid/following"
        return firestore.collection("users")
            .document(uid)
            .collection("following")
            .orderBy("followedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    val targetUserId = doc.getString("targetUserId") ?: doc.id
                    val targetUsername = doc.getString("targetUsername") ?: return@mapNotNull null
                    val targetDisplayName = doc.getString("targetDisplayName") ?: targetUsername
                    val targetAvatarUrl = doc.getString("targetAvatarUrl") ?: ""
                    val followedAt = doc.getTimestamp(
                        "followedAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    FollowingRecord(
                        id = doc.id,
                        targetUserId = targetUserId,
                        targetUsername = targetUsername,
                        targetDisplayName = targetDisplayName,
                        targetAvatarUrl = targetAvatarUrl,
                        followedAt = followedAt
                    )
                }
                Result.success(list)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null && currentUserId() != uid) return@catch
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
     * Real-time stream of a viewed user profile matching [username].
     */
    fun observeUserByUsername(username: String): Flow<Result<FirestoreUser?>> {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank()) return flowOf(Result.success(null))
        val path = "users"
        return firestore.collection("users")
            .whereEqualTo("username", clean)
            .limit(1)
            .snapshots()
            .map { snap ->
                val doc = snap.documents.firstOrNull()
                Result.success(doc?.let { parseUserSnapshot(it) } ?: findSeedUserByUsername(clean))
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null && currentUserId() == null) return@catch
                val rootError = firestoreError ?: error
                val wrapped = try {
                    handleFirestoreError(rootError, OperationType.GET, path)
                } catch (logged: RuntimeException) {
                    logged
                }
                emit(Result.failure(wrapped))
            }
    }

    /**
     * Queries user profiles from Firestore matching [query] by handle (username) or display name.
     * Runs Firestore queries against `/users` (`username` prefix, Title-Case `displayName` prefix,
     * and full directory scan for surname/partial matches) and merges with seed users for offline resilience.
     */
    fun searchUsers(query: String, followingUsernames: Set<String> = emptySet()): Flow<List<FirestoreUser>> = flow {
        val cleanQuery = query.trim().lowercase().removePrefix("@")
        val rawTrimmed = query.trim().removePrefix("@")
        val titleQuery = rawTrimmed.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { ch -> ch.uppercase() }
            }

        val remoteResults = runCatching {
            val col = firestore.collection("users")
            if (cleanQuery.isBlank()) {
                val orderedSnap = runCatching {
                    col.orderBy("followersCount", Query.Direction.DESCENDING)
                        .limit(30)
                        .get()
                        .await()
                }.getOrElse {
                    col.limit(30).get().await()
                }
                orderedSnap.documents.mapNotNull { parseUserSnapshot(it) }
            } else {
                val byHandlePrefix = runCatching {
                    col.orderBy("username")
                        .startAt(cleanQuery)
                        .endAt(cleanQuery + "\uf8ff")
                        .limit(20)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { parseUserSnapshot(it) }
                }.getOrDefault(emptyList())

                val namePrefixTerms = listOfNotNull(
                    rawTrimmed.takeIf { it.isNotBlank() },
                    titleQuery.takeIf { it.isNotBlank() && it != rawTrimmed }
                )
                val byDisplayNamePrefix = namePrefixTerms.flatMap { term ->
                    runCatching {
                        col.orderBy("displayName")
                            .startAt(term)
                            .endAt(term + "\uf8ff")
                            .limit(20)
                            .get()
                            .await()
                            .documents
                            .mapNotNull { parseUserSnapshot(it) }
                    }.getOrDefault(emptyList())
                }

                // Substring & surname fallback across Firestore /users directory (e.g. "Rostova", "Rivers")
                val bySubstringScan = runCatching {
                    col.limit(50)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { parseUserSnapshot(it) }
                        .filter { user ->
                            user.username.lowercase().contains(cleanQuery) ||
                                user.displayName.lowercase().contains(cleanQuery)
                        }
                }.getOrDefault(emptyList())

                (byHandlePrefix + byDisplayNamePrefix + bySubstringScan)
            }
        }.getOrDefault(emptyList())

        val localMatches = filterCandidatesByHandleOrName(SEED_USERS, cleanQuery)

        val combinedMap = linkedMapOf<String, FirestoreUser>()
        for (user in remoteResults) {
            combinedMap[user.username.lowercase()] = user
        }
        for (user in localMatches) {
            if (!combinedMap.containsKey(user.username.lowercase())) {
                combinedMap[user.username.lowercase()] = user
            }
        }

        val finalResults = combinedMap.values
            .map { user ->
                user.copy(isFollowing = followingUsernames.any { it.equals(user.username, ignoreCase = true) })
            }
            .sortedWith(
                compareByDescending<FirestoreUser> {
                    cleanQuery.isNotBlank() && it.username.lowercase().startsWith(cleanQuery)
                }.thenByDescending {
                    cleanQuery.isNotBlank() && it.displayName.lowercase().startsWith(cleanQuery)
                }.thenByDescending { it.followersCount }
            )

        emit(finalResults)
    }

    private fun filterCandidatesByHandleOrName(
        candidates: List<FirestoreUser>,
        cleanQuery: String
    ): List<FirestoreUser> {
        if (cleanQuery.isBlank()) return candidates
        return candidates.filter {
            it.username.lowercase().contains(cleanQuery) ||
                it.displayName.lowercase().contains(cleanQuery)
        }
    }

    /**
     * Atomically follows or unfollows [targetUser] in Firestore via a Transaction:
     * 1. Creates or deletes `/users/{currentUid}/following/{targetId}`
     * 2. Updates `/users/{currentUid}.followingCount` (+1 / -1)
     * 3. Updates `/users/{targetId}.followersCount` (+1 / -1)
     *
     * Returns Result.success(true) if now following, Result.success(false) if unfollowed.
     */
    suspend fun toggleFollowTransaction(
        targetUser: FirestoreUser,
        currentUsername: String,
        currentDisplayName: String,
        currentAvatarUrl: String,
        currentBio: String,
        desiredFollowingState: Boolean? = null
    ): Result<Boolean> {
        val currentUid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to persist Follow/Unfollow to Firestore"))
        if (!isValidId(currentUid)) {
            return Result.failure(IllegalArgumentException("Invalid authenticated user ID"))
        }

        val targetId = canonicalTargetUserId(targetUser.id, targetUser.username)
        val cleanTargetUsername = targetUser.username.trim().removePrefix("@").ifBlank { "user" }.take(60)
        if (targetId == currentUid) {
            return Result.failure(IllegalArgumentException("You cannot follow your own account"))
        }

        val followDocRef = firestore.collection("users")
            .document(currentUid)
            .collection("following")
            .document(targetId)
        val currentUserRef = firestore.collection("users").document(currentUid)
        val targetUserRef = firestore.collection("users").document(targetId)
        val path = followDocRef.path

        return try {
            val nowFollowing = firestore.runTransaction { transaction ->
                val followSnap = transaction.get(followDocRef)
                val currentUserSnap = transaction.get(currentUserRef)
                val targetUserSnap = transaction.get(targetUserRef)

                val currentlyFollowing = followSnap.exists()
                val nextFollowing = desiredFollowingState ?: !currentlyFollowing

                if (nextFollowing == currentlyFollowing) {
                    return@runTransaction nextFollowing
                }

                val existingFollowingCount = (currentUserSnap.getLong("followingCount") ?: 0L).toInt()
                val existingCurrentFollowersCount = (currentUserSnap.getLong("followersCount") ?: 0L).toInt()
                val targetExistingFollowers = (targetUserSnap.getLong("followersCount")
                    ?: targetUser.followersCount.toLong()).toInt()
                val targetExistingFollowing = (targetUserSnap.getLong("followingCount")
                    ?: targetUser.followingCount.toLong()).toInt()

                if (nextFollowing) {
                    val record = FollowingRecord(
                        id = targetId,
                        targetUserId = targetId,
                        targetUsername = cleanTargetUsername,
                        targetDisplayName = targetUser.displayName.ifBlank { cleanTargetUsername },
                        targetAvatarUrl = targetUser.avatarUrl
                    )
                    transaction.set(followDocRef, record.toCreateMap())

                    val nextOwnFollowing = (existingFollowingCount + 1).coerceAtLeast(1)
                    if (currentUserSnap.exists()) {
                        transaction.update(
                            currentUserRef,
                            mapOf(
                                "followingCount" to nextOwnFollowing,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        val newOwnProfile = FirestoreUser(
                            id = currentUid,
                            username = currentUsername.ifBlank { "your_username" },
                            displayName = currentDisplayName.ifBlank { "Creative Explorer" },
                            avatarUrl = currentAvatarUrl,
                            bio = currentBio,
                            followersCount = existingCurrentFollowersCount,
                            followingCount = nextOwnFollowing
                        )
                        transaction.set(currentUserRef, newOwnProfile.toProfileWriteMap())
                    }

                    val nextTargetFollowers = (targetExistingFollowers + 1).coerceAtLeast(1)
                    if (targetUserSnap.exists()) {
                        transaction.update(
                            targetUserRef,
                            mapOf(
                                "followersCount" to nextTargetFollowers,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else if (targetId.startsWith("user_")) {
                        val seededTarget = targetUser.copy(
                            id = targetId,
                            username = cleanTargetUsername,
                            followersCount = nextTargetFollowers,
                            followingCount = targetExistingFollowing
                        )
                        transaction.set(targetUserRef, seededTarget.toProfileWriteMap())
                    }
                } else {
                    transaction.delete(followDocRef)

                    val nextOwnFollowing = (existingFollowingCount - 1).coerceAtLeast(0)
                    if (currentUserSnap.exists()) {
                        transaction.update(
                            currentUserRef,
                            mapOf(
                                "followingCount" to nextOwnFollowing,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    if (targetUserSnap.exists()) {
                        val nextTargetFollowers = (targetExistingFollowers - 1).coerceAtLeast(0)
                        transaction.update(
                            targetUserRef,
                            mapOf(
                                "followersCount" to nextTargetFollowers,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                nextFollowing
            }.await()

            Result.success(nowFollowing)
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
            Log.e(TAG, "Failed toggling follow transaction at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Legacy convenience wrapper preserved for existing callers; delegates to toggleFollowTransaction.
     */
    suspend fun toggleFollow(
        targetUserId: String,
        targetUsername: String,
        isCurrentlyFollowing: Boolean
    ): Result<Boolean> {
        val seedMatch = findSeedUserByUsername(targetUsername)
        val user = seedMatch ?: FirestoreUser(
            id = canonicalTargetUserId(targetUserId, targetUsername),
            username = targetUsername,
            displayName = targetUsername,
            avatarUrl = "https://i.pravatar.cc/150?u=$targetUsername"
        )
        return toggleFollowTransaction(
            targetUser = user,
            currentUsername = "your_username",
            currentDisplayName = "Creative Explorer",
            currentAvatarUrl = "",
            currentBio = "",
            desiredFollowingState = !isCurrentlyFollowing
        )
    }

    private fun parseUserSnapshot(snap: DocumentSnapshot): FirestoreUser? {
        if (!snap.exists()) return null
        val username = snap.getString("username") ?: return null
        val displayName = snap.getString("displayName") ?: username
        val avatarUrl = snap.getString("avatarUrl") ?: ""
        val bio = snap.getString("bio") ?: ""
        val followers = (snap.getLong("followersCount") ?: 0L).toInt().coerceAtLeast(0)
        val following = (snap.getLong("followingCount") ?: 0L).toInt().coerceAtLeast(0)
        val e2eePublicKey = snap.getString("e2eePublicKey") ?: ""
        return FirestoreUser(
            id = snap.id,
            username = username,
            displayName = displayName,
            avatarUrl = avatarUrl,
            bio = bio,
            followersCount = followers,
            followingCount = following,
            e2eePublicKey = e2eePublicKey
        )
    }
}
