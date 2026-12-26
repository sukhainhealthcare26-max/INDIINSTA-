package com.example.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.rewards.CreatorReelMilestone
import com.example.data.rewards.CreatorRewardRequest
import com.example.data.rewards.CreatorRewardsRepository
import com.example.data.rewards.CreatorRewardsSnapshot
import com.example.data.rewards.RewardPoolState
import com.example.data.rewards.RewardTransaction
import com.example.data.rewards.WithdrawalRequest
import com.example.ui.theme.IgBlue
import java.text.NumberFormat
import java.util.Locale

private sealed interface RejectTarget {
    data class Milestone(val reelId: String) : RejectTarget
    data class Withdrawal(val withdrawalId: String) : RejectTarget
}

@Composable
internal fun CreatorRewardsAdminTab(
    snapshot: CreatorRewardsSnapshot,
    res: Resources,
    isProcessingAction: Boolean,
    payoutsEnabled: Boolean,
    onApproveReward: (String) -> Unit,
    onRejectReward: (String, String) -> Unit,
    onReviewWithdrawal: (withdrawalId: String, approve: Boolean, reason: String) -> Unit
) {
    var rejectTarget by remember { mutableStateOf<RejectTarget?>(null) }
    var approveTarget by remember { mutableStateOf<CreatorRewardRequest?>(null) }

    approveTarget?.let { req ->
        ApproveRewardConfirmDialog(
            request = req,
            res = res,
            onDismiss = { approveTarget = null },
            onConfirm = {
                approveTarget = null
                onApproveReward(req.reelId)
            }
        )
    }

    rejectTarget?.let { target ->
        val body = when (target) {
            is RejectTarget.Milestone -> res.getString(R.string.admin_panel_reject_dialog_body, target.reelId)
            is RejectTarget.Withdrawal -> null
        }
        RejectRewardReasonDialog(
            title = res.getString(R.string.creator_rewards_admin_reject_reason_title),
            body = body,
            res = res,
            onDismiss = { rejectTarget = null },
            onConfirm = { reason ->
                when (target) {
                    is RejectTarget.Milestone -> onRejectReward(target.reelId, reason)
                    is RejectTarget.Withdrawal -> onReviewWithdrawal(target.withdrawalId, false, reason)
                }
                rejectTarget = null
            }
        )
    }

    val isPoolUnfunded = snapshot.adminPool == null ||
        (snapshot.adminPool.availablePaise <= 0L && snapshot.adminPool.reservedPaise <= 0L && snapshot.adminPool.totalDisbursedPaise <= 0L)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("creator_rewards_admin_list")
    ) {
        item {
            AdminPoolCard(pool = snapshot.adminPool, res = res)
        }

        if (!payoutsEnabled) {
            item {
                RewardsPayoutsDisabledBanner(
                    res = res,
                    testTag = "creator_rewards_admin_disabled_banner"
                )
            }
        }

        if (isPoolUnfunded) {
            item {
                BackendSetupGuidanceCard(
                    res = res,
                    showPoolItem = true,
                    showFunctionsItem = true,
                    showAdminItem = false,
                    testTag = "admin_tab_pool_setup_guidance"
                )
            }
        }

        item {
            Text(
                text = res.getString(R.string.creator_rewards_admin_requests_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (snapshot.adminRequests.isEmpty()) {
            item {
                AdminEmptyCard(text = res.getString(R.string.creator_rewards_admin_no_requests))
            }
        } else {
            items(
                items = snapshot.adminRequests,
                key = { "admin_req_${it.reelId}" }
            ) { req ->
                AdminRewardRequestCard(
                    request = req,
                    res = res,
                    isProcessingAction = isProcessingAction || !payoutsEnabled,
                    onApprove = { approveTarget = req },
                    onRejectClick = { rejectTarget = RejectTarget.Milestone(req.reelId) }
                )
            }
        }

        item {
            Text(
                text = res.getString(R.string.creator_rewards_admin_withdrawals_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (snapshot.adminWithdrawals.isEmpty()) {
            item {
                AdminEmptyCard(text = res.getString(R.string.creator_rewards_admin_no_withdrawals))
            }
        } else {
            items(
                items = snapshot.adminWithdrawals,
                key = { "admin_wd_${it.id}" }
            ) { wd ->
                AdminWithdrawalCard(
                    withdrawal = wd,
                    res = res,
                    isProcessingAction = isProcessingAction || !payoutsEnabled,
                    onMarkPaid = { onReviewWithdrawal(wd.id, true, "") },
                    onRejectClick = { rejectTarget = RejectTarget.Withdrawal(wd.id) }
                )
            }
        }

        item {
            Text(
                text = res.getString(R.string.creator_rewards_admin_tx_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("admin_tx_history_section")
            )
        }

        if (snapshot.adminTransactions.isEmpty()) {
            item {
                AdminEmptyCard(text = res.getString(R.string.creator_rewards_admin_no_tx))
            }
        } else {
            items(
                items = snapshot.adminTransactions,
                key = { "admin_tx_${it.id}" }
            ) { tx ->
                AdminTransactionCard(tx = tx)
            }
        }
    }
}

@Composable
private fun AdminPoolCard(
    pool: RewardPoolState?,
    res: Resources
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_reward_pool_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = res.getString(R.string.creator_rewards_admin_pool_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PoolMetricTile(
                    label = res.getString(R.string.creator_rewards_admin_pool_available),
                    value = CreatorRewardsRepository.formatAmount(pool?.availablePaise ?: 0L),
                    testTag = "admin_pool_available",
                    modifier = Modifier.weight(1f)
                )
                PoolMetricTile(
                    label = res.getString(R.string.creator_rewards_admin_pool_reserved),
                    value = CreatorRewardsRepository.formatAmount(pool?.reservedPaise ?: 0L),
                    testTag = "admin_pool_reserved",
                    modifier = Modifier.weight(1f)
                )
                PoolMetricTile(
                    label = res.getString(R.string.creator_rewards_admin_pool_disbursed),
                    value = CreatorRewardsRepository.formatAmount(pool?.totalDisbursedPaise ?: 0L),
                    testTag = "admin_pool_disbursed",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PoolMetricTile(
    label: String,
    value: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminRewardRequestCard(
    request: CreatorRewardRequest,
    res: Resources,
    isProcessingAction: Boolean,
    onApprove: () -> Unit,
    onRejectClick: () -> Unit
) {
    val isPending = request.status == CreatorReelMilestone.STATUS_PENDING_REVIEW
    val viewsFormatted = NumberFormat.getNumberInstance(Locale.US).format(request.eligibleViewsAtRequest)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_request_card_${request.reelId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reel ID: ${request.reelId}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Creator: ${request.creatorUid}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Verified Views: $viewsFormatted • ${CreatorRewardsRepository.formatAmount(request.rewardPaise)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = request.status.replace("_", " ").replaceFirstChar { it.uppercase() },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (isPending) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onApprove,
                        enabled = !isProcessingAction,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_approve_reward_${request.reelId}")
                    ) {
                        Text(res.getString(R.string.creator_rewards_admin_approve))
                    }
                    OutlinedButton(
                        onClick = onRejectClick,
                        enabled = !isProcessingAction,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_reject_reward_${request.reelId}")
                    ) {
                        Text(
                            text = res.getString(R.string.creator_rewards_admin_reject),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminWithdrawalCard(
    withdrawal: WithdrawalRequest,
    res: Resources,
    isProcessingAction: Boolean,
    onMarkPaid: () -> Unit,
    onRejectClick: () -> Unit
) {
    val isPending = withdrawal.status == WithdrawalRequest.STATUS_PENDING_APPROVAL

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_withdrawal_card_${withdrawal.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "${withdrawal.payoutMethod}: ${withdrawal.payoutDestination}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Creator: ${withdrawal.creatorUid} • ${CreatorRewardsRepository.formatAmount(withdrawal.amountPaise)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isPending) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onMarkPaid,
                        enabled = !isProcessingAction,
                        colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_approve_withdrawal_${withdrawal.id}")
                    ) {
                        Text(res.getString(R.string.creator_rewards_admin_mark_paid))
                    }
                    OutlinedButton(
                        onClick = onRejectClick,
                        enabled = !isProcessingAction,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_reject_withdrawal_${withdrawal.id}")
                    ) {
                        Text(
                            text = res.getString(R.string.creator_rewards_admin_reject),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTransactionCard(tx: RewardTransaction) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_tx_item_${tx.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.type.replace("_", " ").replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (tx.note.isNotBlank()) {
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = CreatorRewardsRepository.formatAmount(tx.amountPaise),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AdminEmptyCard(text: String) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}
