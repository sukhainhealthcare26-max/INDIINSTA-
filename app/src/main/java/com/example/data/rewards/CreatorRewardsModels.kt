package com.example.data.rewards

data class CreatorReward(
    val reelId: String = "",
    val amountPaise: Long = 0L,
    val status: String = "",
    val createdAtMs: Long = 0L
)

data class CreatorRewardRequest(
    val reelId: String = "",
    val creatorUid: String = "",
    val rewardPaise: Long = 0L,
    val status: String = "",
    val reason: String = "",
    val eligibleViewsAtRequest: Long = 0L,
    val createdAtMs: Long = 0L
)

data class CreatorReelMilestone(
    val reelId: String,
    val caption: String,
    val thumbnailUrl: String = "",
    val totalViews: Long = 0L,
    val eligibleViews: Long = 0L,
    val rewardStatus: String = STATUS_NONE,
    val isCloudBacked: Boolean = true
) {
    val progressFraction: Float
        get() = (eligibleViews.toFloat() / CreatorRewardsRepository.TARGET_ELIGIBLE_VIEWS.toFloat())
            .coerceIn(0f, 1f)

    val isEligible: Boolean
        get() = isCloudBacked && eligibleViews >= CreatorRewardsRepository.TARGET_ELIGIBLE_VIEWS

    val canRequestReward: Boolean
        get() = isEligible &&
            rewardStatus != STATUS_PENDING_REVIEW &&
            rewardStatus != STATUS_APPROVED

    companion object {
        const val STATUS_NONE = "none"
        const val STATUS_PENDING_REVIEW = "pending_review"
        const val STATUS_APPROVED = "approved"
        const val STATUS_REJECTED = "rejected"
    }
}

data class CreatorWalletSummary(
    val availablePaise: Long = 0L,
    val pendingWithdrawalPaise: Long = 0L,
    val paidTotalPaise: Long = 0L,
    val lifetimeEarnedPaise: Long = 0L
)

data class WithdrawalRequest(
    val id: String = "",
    val creatorUid: String = "",
    val amountPaise: Long = 0L,
    val payoutMethod: String = "UPI",
    val payoutDestination: String = "",
    val status: String = STATUS_PENDING_APPROVAL,
    val reason: String = "",
    val createdAtMs: Long = 0L
) {
    companion object {
        const val STATUS_PENDING_APPROVAL = "pending_approval"
        const val STATUS_PAID = "paid"
        const val STATUS_REJECTED = "rejected"
    }
}

data class RewardPoolState(
    val availablePaise: Long = 0L,
    val reservedPaise: Long = 0L,
    val totalDisbursedPaise: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class RewardTransaction(
    val id: String = "",
    val type: String = "",
    val creatorUid: String = "",
    val reelId: String? = null,
    val withdrawalId: String? = null,
    val amountPaise: Long = 0L,
    val actorUid: String = "",
    val note: String = "",
    val createdAtMs: Long = 0L
)

data class CreatorDashboardMetrics(
    val totalReelViews: Long = 0L,
    val totalEligibleViews: Long = 0L,
    val availableEarningsPaise: Long = 0L,
    val pendingRewardsPaise: Long = 0L,
    val paidRewardsPaise: Long = 0L
)

data class CreatorRewardsSnapshot(
    val metrics: CreatorDashboardMetrics = CreatorDashboardMetrics(),
    val wallet: CreatorWalletSummary = CreatorWalletSummary(),
    val rewards: List<CreatorReward> = emptyList(),
    val requests: List<CreatorRewardRequest> = emptyList(),
    val withdrawals: List<WithdrawalRequest> = emptyList(),
    val transactions: List<RewardTransaction> = emptyList(),
    val creatorReels: List<CreatorReelMilestone> = emptyList(),
    val isAdmin: Boolean = false,
    val adminPool: RewardPoolState? = null,
    val adminRequests: List<CreatorRewardRequest> = emptyList(),
    val adminWithdrawals: List<WithdrawalRequest> = emptyList(),
    val adminTransactions: List<RewardTransaction> = emptyList()
) {
    val totalAvailableEarningsPaise: Long
        get() = wallet.availablePaise
}

data class AdminPanelSnapshot(
    val isAuthorized: Boolean = false,
    val pool: RewardPoolState? = null,
    val requests: List<CreatorRewardRequest> = emptyList(),
    val withdrawals: List<WithdrawalRequest> = emptyList(),
    val transactions: List<RewardTransaction> = emptyList()
)
