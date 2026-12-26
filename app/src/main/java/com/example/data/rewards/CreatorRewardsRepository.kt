package com.example.data.rewards

import com.example.BuildConfig
import com.example.InstagramApplication
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.Reel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.util.Locale

class CreatorRewardsRepository(
    private val authProvider: () -> FirebaseAuth? = {
        runCatching { FirebaseAuth.getInstance() }.getOrNull()
    },
    private val dbProvider: () -> FirebaseFirestore? = {
        runCatching {
            val app = InstagramApplication.instance
            val dbId = app.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }.getOrNull()
    },
    private val functionsProvider: () -> FirebaseFunctions? = {
        runCatching { FirebaseFunctions.getInstance() }.getOrNull()
    },
    private val payoutsEnabled: Boolean = BuildConfig.CREATOR_REWARDS_PAYOUTS_ENABLED
) {

    companion object {
        const val TARGET_ELIGIBLE_VIEWS = 1_000_000L
        const val REWARD_PAISE = 200_000L
        const val MIN_WITHDRAWAL_PAISE = 10_000L
        const val STATUS_AVAILABLE = "available"
        const val STATUS_PAID = "paid"
        const val PAYOUTS_DISABLED_MESSAGE =
            "Creator Rewards requests and payouts are temporarily disabled until backend functions and payment verification are completed."

        const val FUNCTION_REQUEST_MILESTONE_REVIEW = "requestMilestoneReview"
        const val FUNCTION_APPROVE_REWARD_REQUEST = "approveRewardRequest"
        const val FUNCTION_REJECT_REWARD_REQUEST = "rejectRewardRequest"
        const val FUNCTION_REQUEST_WITHDRAWAL = "requestWithdrawal"
        const val FUNCTION_REVIEW_WITHDRAWAL = "reviewWithdrawalRequest"

        private const val COLLECTION_USERS = "users"
        private const val SUBCOLLECTION_CREATOR_REWARDS = "creatorRewards"
        private const val SUBCOLLECTION_WALLET = "wallet"
        private const val DOC_WALLET_SUMMARY = "summary"
        private const val COLLECTION_REWARD_REQUESTS = "rewardRequests"
        private const val COLLECTION_REELS = "reels"
        private const val COLLECTION_ADMINS = "admins"
        private const val COLLECTION_REWARD_POOL = "rewardPool"
        private const val DOC_POOL_CURRENT = "current"
        private const val COLLECTION_WITHDRAWALS = "withdrawalRequests"
        private const val COLLECTION_TRANSACTIONS = "rewardTransactions"

        fun calculateTotalEarnings(rewards: List<CreatorReward>): Long {
            return rewards
                .filter { it.status == STATUS_AVAILABLE }
                .sumOf { it.amountPaise.coerceAtLeast(0L) }
        }

        fun computeDashboardMetrics(
            creatorReels: List<CreatorReelMilestone>,
            rewards: List<CreatorReward>,
            requests: List<CreatorRewardRequest>,
            wallet: CreatorWalletSummary
        ): CreatorDashboardMetrics {
            val totalViews = creatorReels.sumOf { maxOf(it.totalViews, it.eligibleViews).coerceAtLeast(0L) }
            val eligibleViews = creatorReels.sumOf { it.eligibleViews.coerceAtLeast(0L) }
            val pendingReviewPaise = requests
                .filter { it.status == CreatorReelMilestone.STATUS_PENDING_REVIEW }
                .sumOf { it.rewardPaise.coerceAtLeast(0L) }
            val paidFromRewards = rewards
                .filter { it.status == STATUS_PAID }
                .sumOf { it.amountPaise.coerceAtLeast(0L) }

            return CreatorDashboardMetrics(
                totalReelViews = totalViews,
                totalEligibleViews = eligibleViews,
                availableEarningsPaise = wallet.availablePaise.coerceAtLeast(0L),
                pendingRewardsPaise = (pendingReviewPaise + wallet.pendingWithdrawalPaise).coerceAtLeast(0L),
                paidRewardsPaise = maxOf(wallet.paidTotalPaise, paidFromRewards).coerceAtLeast(0L)
            )
        }

        fun formatAmount(paise: Long): String {
            return "₹%.2f".format(Locale.US, paise / 100.0)
        }

        fun formatViewsCount(views: Long): String {
            return when {
                views >= 1_000_000L -> String.format(Locale.US, "%.2fM", views / 1_000_000.0)
                views >= 1_000L -> String.format(Locale.US, "%.1fK", views / 1_000.0)
                else -> views.toString()
            }
        }
    }

    private suspend fun callFunction(name: String, payload: Map<String, Any?>, defaultSuccessMsg: String): Result<String> {
        val auth = authProvider()
        if (auth?.currentUser == null) {
            return Result.failure(IllegalStateException("Please login first"))
        }
        val functions = functionsProvider()
            ?: return Result.failure(IllegalStateException("Cloud Functions unavailable"))

        return try {
            val callableResult = functions
                .getHttpsCallable(name)
                .call(payload)
                .await()

            val message = (callableResult.data as? Map<*, *>)
                ?.get("message")
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?: defaultSuccessMsg
            Result.success(message)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ffe: FirebaseFunctionsException) {
            val friendly = when (ffe.code) {
                FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Please login first"
                FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                    ffe.message?.takeIf { it.isNotBlank() } ?: "Permission denied for this operation"
                FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                    ffe.message?.takeIf { it.isNotBlank() }
                        ?: "Preconditions not met. Verify eligible views and fund rewardPool/current in Firestore."
                FirebaseFunctionsException.Code.ALREADY_EXISTS -> "Already requested or processed"
                FirebaseFunctionsException.Code.NOT_FOUND -> {
                    val rawMsg = ffe.message.orEmpty()
                    if (rawMsg.contains("Reel", ignoreCase = true) ||
                        rawMsg.contains("Request", ignoreCase = true) ||
                        rawMsg.contains("pool", ignoreCase = true)
                    ) {
                        rawMsg
                    } else {
                        "Cloud Function '$name' is not deployed yet. Deploy functions/src/index.ts with Firebase CLI and try again."
                    }
                }
                FirebaseFunctionsException.Code.UNIMPLEMENTED ->
                    "Cloud Function '$name' is not deployed yet. Deploy functions/src/index.ts with Firebase CLI and try again."
                FirebaseFunctionsException.Code.UNAVAILABLE ->
                    "Backend function '$name' is currently unreachable. Check your connection and confirm Cloud Functions are deployed."
                else -> ffe.message?.takeIf { it.isNotBlank() } ?: "Request could not be completed"
            }
            Result.failure(IllegalStateException(friendly, ffe))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Request could not be completed", e))
        }
    }

    private fun checkPayoutsEnabled(): Result<String>? {
        return if (!payoutsEnabled) {
            Result.failure(IllegalStateException(PAYOUTS_DISABLED_MESSAGE))
        } else {
            null
        }
    }

    suspend fun requestReward(reelId: String): Result<String> {
        checkPayoutsEnabled()?.let { return it }
        val cleanReelId = reelId.trim()
        if (cleanReelId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Reel ID is required"))
        }
        return callFunction(
            name = FUNCTION_REQUEST_MILESTONE_REVIEW,
            payload = mapOf("reelId" to cleanReelId),
            defaultSuccessMsg = "Reward request submitted"
        )
    }

    suspend fun requestWithdrawal(
        amountPaise: Long,
        payoutMethod: String,
        payoutDestination: String
    ): Result<String> {
        checkPayoutsEnabled()?.let { return it }
        if (amountPaise < MIN_WITHDRAWAL_PAISE) {
            return Result.failure(IllegalArgumentException("Minimum withdrawal is ₹100"))
        }
        val cleanDest = payoutDestination.trim()
        if (cleanDest.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid UPI ID or bank reference"))
        }
        return callFunction(
            name = FUNCTION_REQUEST_WITHDRAWAL,
            payload = mapOf(
                "amountPaise" to amountPaise,
                "payoutMethod" to payoutMethod.trim().uppercase(Locale.US),
                "payoutDestination" to cleanDest
            ),
            defaultSuccessMsg = "Withdrawal request submitted"
        )
    }

    suspend fun approveRewardRequest(reelId: String): Result<String> {
        checkPayoutsEnabled()?.let { return it }
        return callFunction(
            name = FUNCTION_APPROVE_REWARD_REQUEST,
            payload = mapOf("reelId" to reelId.trim()),
            defaultSuccessMsg = "₹2000 reward approved"
        )
    }

    suspend fun rejectRewardRequest(reelId: String, reason: String): Result<String> {
        checkPayoutsEnabled()?.let { return it }
        return callFunction(
            name = FUNCTION_REJECT_REWARD_REQUEST,
            payload = mapOf(
                "reelId" to reelId.trim(),
                "reason" to reason.trim().ifBlank { "Not eligible" }
            ),
            defaultSuccessMsg = "Reward rejected"
        )
    }

    suspend fun reviewWithdrawalRequest(
        withdrawalId: String,
        approve: Boolean,
        reason: String = ""
    ): Result<String> {
        checkPayoutsEnabled()?.let { return it }
        return callFunction(
            name = FUNCTION_REVIEW_WITHDRAWAL,
            payload = mapOf(
                "withdrawalId" to withdrawalId.trim(),
                "approve" to approve,
                "reason" to reason.trim()
            ),
            defaultSuccessMsg = if (approve) "Withdrawal marked as paid" else "Withdrawal rejected"
        )
    }

    suspend fun checkIsAdmin(): Boolean {
        val user = authProvider()?.currentUser ?: return false
        val claimAdmin = runCatching {
            val tokenResult = user.getIdToken(false).await()
            tokenResult.claims["admin"] == true
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            false
        }
        if (claimAdmin) return true

        val db = dbProvider() ?: return false
        return try {
            db.collection(COLLECTION_ADMINS).document(user.uid).get().await().exists()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            false
        }
    }

    suspend fun getRewards(): List<CreatorReward> {
        val uid = authProvider()?.currentUser?.uid
            ?: throw IllegalStateException("Please login first")
        val db = dbProvider()
            ?: throw IllegalStateException("Cloud Firestore unavailable")

        return try {
            val snapshot = db.collection(COLLECTION_USERS)
                .document(uid)
                .collection(SUBCOLLECTION_CREATOR_REWARDS)
                .get()
                .await()

            snapshot.documents.map { doc ->
                val createdTs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                CreatorReward(
                    reelId = doc.getString("reelId")?.ifBlank { doc.id } ?: doc.id,
                    amountPaise = doc.getLong("amountPaise") ?: 0L,
                    status = doc.getString("status") ?: "pending",
                    createdAtMs = createdTs?.toDate()?.time ?: 0L
                )
            }.sortedByDescending { it.createdAtMs }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "$COLLECTION_USERS/$uid/$SUBCOLLECTION_CREATOR_REWARDS")
        }
    }

    suspend fun getWalletSummary(
        rewards: List<CreatorReward>,
        withdrawals: List<WithdrawalRequest>
    ): CreatorWalletSummary {
        val uid = authProvider()?.currentUser?.uid ?: return CreatorWalletSummary()
        val db = dbProvider()
        val doc = runCatching {
            db?.collection(COLLECTION_USERS)
                ?.document(uid)
                ?.collection(SUBCOLLECTION_WALLET)
                ?.document(DOC_WALLET_SUMMARY)
                ?.get()
                ?.await()
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            null
        }

        if (doc != null && doc.exists()) {
            return CreatorWalletSummary(
                availablePaise = doc.getLong("availablePaise") ?: 0L,
                pendingWithdrawalPaise = doc.getLong("pendingWithdrawalPaise") ?: 0L,
                paidTotalPaise = doc.getLong("paidTotalPaise") ?: 0L,
                lifetimeEarnedPaise = doc.getLong("lifetimeEarnedPaise") ?: 0L
            )
        }

        val pendingWd = withdrawals
            .filter { it.status == WithdrawalRequest.STATUS_PENDING_APPROVAL }
            .sumOf { it.amountPaise }
        val paidWd = withdrawals
            .filter { it.status == WithdrawalRequest.STATUS_PAID }
            .sumOf { it.amountPaise }
        val availableFromRewards = calculateTotalEarnings(rewards)
        val paidFromRewards = rewards.filter { it.status == STATUS_PAID }.sumOf { it.amountPaise }
        return CreatorWalletSummary(
            availablePaise = (availableFromRewards - pendingWd).coerceAtLeast(0L),
            pendingWithdrawalPaise = pendingWd,
            paidTotalPaise = maxOf(paidWd, paidFromRewards),
            lifetimeEarnedPaise = rewards.sumOf { it.amountPaise }
        )
    }

    suspend fun getRewardRequests(): List<CreatorRewardRequest> {
        val uid = authProvider()?.currentUser?.uid ?: return emptyList()
        val db = dbProvider() ?: return emptyList()

        return try {
            val snapshot = db.collection(COLLECTION_REWARD_REQUESTS)
                .whereEqualTo("creatorUid", uid)
                .get()
                .await()

            snapshot.documents.map { mapRewardRequest(it, uid) }.sortedByDescending { it.createdAtMs }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_REWARD_REQUESTS)
        }
    }

    suspend fun getWithdrawals(): List<WithdrawalRequest> {
        val uid = authProvider()?.currentUser?.uid ?: return emptyList()
        val db = dbProvider() ?: return emptyList()

        return try {
            val snapshot = db.collection(COLLECTION_WITHDRAWALS)
                .whereEqualTo("creatorUid", uid)
                .get()
                .await()

            snapshot.documents.map { mapWithdrawal(it, uid) }.sortedByDescending { it.createdAtMs }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getCreatorTransactions(): List<RewardTransaction> {
        val uid = authProvider()?.currentUser?.uid ?: return emptyList()
        val db = dbProvider() ?: return emptyList()

        return try {
            val snapshot = db.collection(COLLECTION_TRANSACTIONS)
                .whereEqualTo("creatorUid", uid)
                .get()
                .await()

            snapshot.documents.map(::mapTransaction).sortedByDescending { it.createdAtMs }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getOwnedCloudReels(): List<CreatorReelMilestone> {
        val uid = authProvider()?.currentUser?.uid ?: return emptyList()
        val db = dbProvider() ?: return emptyList()

        return try {
            val snapshot = db.collection(COLLECTION_REELS)
                .whereEqualTo("ownerUid", uid)
                .get()
                .await()

            snapshot.documents.map { doc ->
                val eligible = doc.getLong("eligibleViews") ?: 0L
                val total = doc.getLong("totalViews") ?: eligible
                CreatorReelMilestone(
                    reelId = doc.id,
                    caption = doc.getString("caption").orEmpty().ifBlank { "Reel #${doc.id.take(8)}" },
                    thumbnailUrl = doc.getString("thumbnailUrl").orEmpty(),
                    totalViews = maxOf(total, eligible),
                    eligibleViews = eligible,
                    rewardStatus = doc.getString("rewardStatus") ?: CreatorReelMilestone.STATUS_NONE,
                    isCloudBacked = true
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_REELS)
        }
    }

    private suspend fun getAdminPool(): RewardPoolState? {
        val db = dbProvider() ?: return null
        return runCatching {
            val doc = db.collection(COLLECTION_REWARD_POOL).document(DOC_POOL_CURRENT).get().await()
            if (!doc.exists()) return@runCatching null
            val updatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            RewardPoolState(
                availablePaise = doc.getLong("availablePaise") ?: 0L,
                reservedPaise = doc.getLong("reservedPaise") ?: 0L,
                totalDisbursedPaise = doc.getLong("totalDisbursedPaise") ?: 0L,
                updatedAtMs = updatedTs?.toDate()?.time ?: 0L
            )
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            null
        }
    }

    private suspend fun getAllAdminRewardRequests(): List<CreatorRewardRequest> {
        val db = dbProvider() ?: return emptyList()
        return runCatching {
            val snap = db.collection(COLLECTION_REWARD_REQUESTS).get().await()
            snap.documents.map { mapRewardRequest(it, "") }
                .sortedWith(
                    compareBy<CreatorRewardRequest> {
                        if (it.status == CreatorReelMilestone.STATUS_PENDING_REVIEW) 0 else 1
                    }.thenByDescending { it.createdAtMs }
                )
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    private suspend fun getAllAdminWithdrawals(): List<WithdrawalRequest> {
        val db = dbProvider() ?: return emptyList()
        return runCatching {
            val snap = db.collection(COLLECTION_WITHDRAWALS).get().await()
            snap.documents.map { mapWithdrawal(it, "") }
                .sortedWith(
                    compareBy<WithdrawalRequest> {
                        if (it.status == WithdrawalRequest.STATUS_PENDING_APPROVAL) 0 else 1
                    }.thenByDescending { it.createdAtMs }
                )
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    private suspend fun getAllAdminTransactions(): List<RewardTransaction> {
        val db = dbProvider() ?: return emptyList()
        return runCatching {
            val snap = db.collection(COLLECTION_TRANSACTIONS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
            snap.documents.map(::mapTransaction)
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    suspend fun loadDashboardData(
        localReels: List<Reel> = emptyList(),
        currentUsername: String = ""
    ): CreatorRewardsSnapshot {
        val rewards = getRewards()
        val requests = runCatching { getRewardRequests() }.getOrElse { emptyList() }
        val withdrawals = runCatching { getWithdrawals() }.getOrElse { emptyList() }
        val transactions = runCatching { getCreatorTransactions() }.getOrElse { emptyList() }
        val cloudReels = runCatching { getOwnedCloudReels() }.getOrElse { emptyList() }
        val wallet = getWalletSummary(rewards = rewards, withdrawals = withdrawals)

        val mergedReels = mergeMilestoneReels(
            cloudReels = cloudReels,
            requests = requests,
            rewards = rewards,
            localReels = localReels,
            currentUsername = currentUsername
        )
        val metrics = computeDashboardMetrics(
            creatorReels = mergedReels,
            rewards = rewards,
            requests = requests,
            wallet = wallet
        )

        val isAdmin = checkIsAdmin()
        val adminPool = if (isAdmin) getAdminPool() else null
        val adminRequests = if (isAdmin) getAllAdminRewardRequests() else emptyList()
        val adminWithdrawals = if (isAdmin) getAllAdminWithdrawals() else emptyList()
        val adminTransactions = if (isAdmin) getAllAdminTransactions() else emptyList()

        return CreatorRewardsSnapshot(
            metrics = metrics,
            wallet = wallet,
            rewards = rewards,
            requests = requests,
            withdrawals = withdrawals,
            transactions = transactions,
            creatorReels = mergedReels,
            isAdmin = isAdmin,
            adminPool = adminPool,
            adminRequests = adminRequests,
            adminWithdrawals = adminWithdrawals,
            adminTransactions = adminTransactions
        )
    }

    suspend fun loadAdminPanelData(): AdminPanelSnapshot {
        authProvider()?.currentUser ?: throw IllegalStateException("Please login first")
        val isAdmin = checkIsAdmin()
        if (!isAdmin) {
            return AdminPanelSnapshot(isAuthorized = false)
        }
        return coroutineScope {
            val poolDeferred = async { getAdminPool() }
            val requestsDeferred = async { getAllAdminRewardRequests() }
            val withdrawalsDeferred = async { getAllAdminWithdrawals() }
            val transactionsDeferred = async { getAllAdminTransactions() }

            AdminPanelSnapshot(
                isAuthorized = true,
                pool = poolDeferred.await(),
                requests = requestsDeferred.await(),
                withdrawals = withdrawalsDeferred.await(),
                transactions = transactionsDeferred.await()
            )
        }
    }

    fun mergeMilestoneReels(
        cloudReels: List<CreatorReelMilestone>,
        requests: List<CreatorRewardRequest>,
        rewards: List<CreatorReward>,
        localReels: List<Reel>,
        currentUsername: String
    ): List<CreatorReelMilestone> {
        val requestByReelId = requests.associateBy { it.reelId }
        val rewardByReelId = rewards.associateBy { it.reelId }
        val localById = localReels.associateBy { it.id }
        val merged = linkedMapOf<String, CreatorReelMilestone>()

        for (cloudReel in cloudReels) {
            val req = requestByReelId[cloudReel.reelId]
            val reward = rewardByReelId[cloudReel.reelId]
            val local = localById[cloudReel.reelId]
            val resolvedStatus = when {
                reward != null -> CreatorReelMilestone.STATUS_APPROVED
                req != null -> req.status
                else -> cloudReel.rewardStatus
            }
            merged[cloudReel.reelId] = cloudReel.copy(
                caption = cloudReel.caption.ifBlank { local?.caption ?: "Reel #${cloudReel.reelId.take(8)}" },
                thumbnailUrl = cloudReel.thumbnailUrl.ifBlank { local?.videoThumbnailUrl.orEmpty() },
                rewardStatus = resolvedStatus
            )
        }

        val cleanUser = currentUsername.trim().removePrefix("@")
        if (cleanUser.isNotEmpty()) {
            for (local in localReels) {
                if (merged.containsKey(local.id)) continue
                if (!local.authorUsername.trim().removePrefix("@").equals(cleanUser, ignoreCase = true)) {
                    continue
                }
                val req = requestByReelId[local.id]
                val reward = rewardByReelId[local.id]
                val resolvedStatus = when {
                    reward != null -> CreatorReelMilestone.STATUS_APPROVED
                    req != null -> req.status
                    else -> CreatorReelMilestone.STATUS_NONE
                }
                // Local-only reels have 0 verified views until backend records genuine views
                merged[local.id] = CreatorReelMilestone(
                    reelId = local.id,
                    caption = local.caption.ifBlank { "My Reel" },
                    thumbnailUrl = local.videoThumbnailUrl,
                    totalViews = 0L,
                    eligibleViews = 0L,
                    rewardStatus = resolvedStatus,
                    isCloudBacked = false
                )
            }
        }

        return merged.values.sortedWith(
            compareByDescending<CreatorReelMilestone> { it.canRequestReward }
                .thenByDescending { it.eligibleViews }
                .thenByDescending { it.totalViews }
        )
    }

    private fun mapRewardRequest(doc: DocumentSnapshot, fallbackUid: String): CreatorRewardRequest {
        val createdTs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return CreatorRewardRequest(
            reelId = doc.getString("reelId")?.ifBlank { doc.id } ?: doc.id,
            creatorUid = doc.getString("creatorUid") ?: fallbackUid,
            rewardPaise = doc.getLong("rewardPaise") ?: REWARD_PAISE,
            status = doc.getString("status") ?: CreatorReelMilestone.STATUS_PENDING_REVIEW,
            reason = doc.getString("reason") ?: "",
            eligibleViewsAtRequest = doc.getLong("eligibleViewsAtRequest") ?: 0L,
            createdAtMs = createdTs?.toDate()?.time ?: 0L
        )
    }

    private fun mapWithdrawal(doc: DocumentSnapshot, fallbackUid: String): WithdrawalRequest {
        val createdTs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return WithdrawalRequest(
            id = doc.id,
            creatorUid = doc.getString("creatorUid") ?: fallbackUid,
            amountPaise = doc.getLong("amountPaise") ?: 0L,
            payoutMethod = doc.getString("payoutMethod") ?: "UPI",
            payoutDestination = doc.getString("payoutDestination") ?: "",
            status = doc.getString("status") ?: WithdrawalRequest.STATUS_PENDING_APPROVAL,
            reason = doc.getString("reason") ?: "",
            createdAtMs = createdTs?.toDate()?.time ?: 0L
        )
    }

    private fun mapTransaction(doc: DocumentSnapshot): RewardTransaction {
        val createdTs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return RewardTransaction(
            id = doc.id,
            type = doc.getString("type") ?: "",
            creatorUid = doc.getString("creatorUid") ?: "",
            reelId = doc.getString("reelId"),
            withdrawalId = doc.getString("withdrawalId"),
            amountPaise = doc.getLong("amountPaise") ?: 0L,
            actorUid = doc.getString("actorUid") ?: "",
            note = doc.getString("note") ?: "",
            createdAtMs = createdTs?.toDate()?.time ?: 0L
        )
    }

    fun formatAmount(paise: Long): String = Companion.formatAmount(paise)
}
