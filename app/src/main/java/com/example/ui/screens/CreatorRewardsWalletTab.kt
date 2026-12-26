package com.example.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.rewards.CreatorReelMilestone
import com.example.data.rewards.CreatorReward
import com.example.data.rewards.CreatorRewardRequest
import com.example.data.rewards.CreatorRewardsRepository
import com.example.data.rewards.CreatorRewardsSnapshot
import com.example.data.rewards.WithdrawalRequest
import com.example.ui.theme.IgBlue
import kotlin.math.roundToLong

@Composable
internal fun CreatorRewardsWalletTab(
    snapshot: CreatorRewardsSnapshot,
    res: Resources,
    isProcessingAction: Boolean,
    payoutsEnabled: Boolean,
    onRequestWithdrawal: (amountPaise: Long, method: String, destination: String) -> Unit
) {
    var showWithdrawDialog by remember { mutableStateOf(false) }

    val wallet = snapshot.wallet
    val canWithdraw = payoutsEnabled && wallet.availablePaise >= CreatorRewardsRepository.MIN_WITHDRAWAL_PAISE && !isProcessingAction
    val nonCreditedRequests = snapshot.requests.filter { req ->
        snapshot.rewards.none { it.reelId == req.reelId }
    }

    if (showWithdrawDialog) {
        WithdrawalRequestDialog(
            availablePaise = wallet.availablePaise,
            res = res,
            onDismiss = { showWithdrawDialog = false },
            onSubmit = { amountPaise, method, destination ->
                showWithdrawDialog = false
                onRequestWithdrawal(amountPaise, method, destination)
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("creator_rewards_wallet_list")
    ) {
        if (!payoutsEnabled) {
            item {
                RewardsPayoutsDisabledBanner(
                    res = res,
                    testTag = "creator_rewards_wallet_disabled_banner"
                )
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(IgBlue.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = IgBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = res.getString(R.string.creator_rewards_wallet_available),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CreatorRewardsRepository.formatAmount(wallet.availablePaise),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("wallet_available_balance")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .semantics(mergeDescendants = true) {}
                                .testTag("wallet_pending_balance")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = res.getString(R.string.creator_rewards_wallet_pending),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = CreatorRewardsRepository.formatAmount(snapshot.metrics.pendingRewardsPaise),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .semantics(mergeDescendants = true) {}
                                .testTag("wallet_paid_balance")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = res.getString(R.string.creator_rewards_wallet_paid),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = CreatorRewardsRepository.formatAmount(snapshot.metrics.paidRewardsPaise),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { showWithdrawDialog = true },
                        enabled = canWithdraw,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IgBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("wallet_request_withdrawal_button")
                    ) {
                        Text(
                            text = res.getString(R.string.creator_rewards_withdraw_cta),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = res.getString(R.string.creator_rewards_withdraw_min_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                text = res.getString(R.string.creator_rewards_history_section),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (snapshot.rewards.isEmpty() && nonCreditedRequests.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creator_rewards_history_empty")
                ) {
                    Text(
                        text = res.getString(R.string.creator_rewards_history_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = snapshot.rewards,
                key = { "reward_${it.reelId}" }
            ) { reward ->
                CreatorRewardHistoryCard(reward = reward)
            }

            items(
                items = nonCreditedRequests,
                key = { "request_${it.reelId}" }
            ) { req ->
                CreatorRewardRequestHistoryCard(request = req)
            }
        }

        item {
            Text(
                text = res.getString(R.string.creator_rewards_withdraw_history),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (snapshot.withdrawals.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = res.getString(R.string.creator_rewards_withdraw_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = snapshot.withdrawals,
                key = { "wd_${it.id}" }
            ) { wd ->
                WithdrawalHistoryCard(withdrawal = wd)
            }
        }
    }
}

@Composable
private fun WithdrawalRequestDialog(
    availablePaise: Long,
    res: Resources,
    onDismiss: () -> Unit,
    onSubmit: (Long, String, String) -> Unit
) {
    var method by remember { mutableStateOf("UPI") }
    var amountRupeesText by remember {
        mutableStateOf((availablePaise / 100L).toString())
    }
    var destination by remember { mutableStateOf("") }

    val parsedAmountPaise = ((amountRupeesText.trim().toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val isValid = parsedAmountPaise in CreatorRewardsRepository.MIN_WITHDRAWAL_PAISE..availablePaise &&
        destination.trim().length >= 4

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = res.getString(R.string.creator_rewards_withdraw_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = method == "UPI",
                        onClick = { method = "UPI" },
                        label = { Text(res.getString(R.string.creator_rewards_withdraw_method_upi)) },
                        modifier = Modifier.testTag("withdraw_method_upi")
                    )
                    FilterChip(
                        selected = method == "BANK",
                        onClick = { method = "BANK" },
                        label = { Text(res.getString(R.string.creator_rewards_withdraw_method_bank)) },
                        modifier = Modifier.testTag("withdraw_method_bank")
                    )
                }

                OutlinedTextField(
                    value = amountRupeesText,
                    onValueChange = { amountRupeesText = it },
                    label = { Text(res.getString(R.string.creator_rewards_withdraw_amount_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("withdraw_amount_input")
                )

                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = {
                        Text(
                            if (method == "UPI") res.getString(R.string.creator_rewards_withdraw_dest_upi_hint)
                            else res.getString(R.string.creator_rewards_withdraw_dest_bank_hint)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("withdraw_destination_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(parsedAmountPaise, method, destination.trim()) },
                enabled = isValid,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("withdraw_submit_button")
            ) {
                Text(res.getString(R.string.creator_rewards_withdraw_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(res.getString(R.string.reels_cancel))
            }
        }
    )
}

@Composable
private fun CreatorRewardHistoryCard(reward: CreatorReward) {
    val isAvailable = reward.status == CreatorRewardsRepository.STATUS_AVAILABLE
    val badgeBg = if (isAvailable) Color(0xFF16A34A).copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
    val badgeFg = if (isAvailable) Color(0xFF15803D) else MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("creator_reward_item_${reward.reelId}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF16A34A).copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF16A34A),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Reel #${reward.reelId}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = CreatorRewardsRepository.formatAmount(reward.amountPaise),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {}
            ) {
                Text(
                    text = reward.status.replaceFirstChar { it.uppercase() },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CreatorRewardRequestHistoryCard(request: CreatorRewardRequest) {
    val isPending = request.status == CreatorReelMilestone.STATUS_PENDING_REVIEW
    val badgeBg = if (isPending) Color(0xFFD97706).copy(alpha = 0.14f) else MaterialTheme.colorScheme.errorContainer
    val badgeFg = if (isPending) Color(0xFFB45309) else MaterialTheme.colorScheme.onErrorContainer

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("creator_reward_request_${request.reelId}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
            ) {
                Icon(
                    imageVector = if (isPending) Icons.Default.HourglassTop else Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Reel #${request.reelId}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = CreatorRewardsRepository.formatAmount(request.rewardPaise),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (request.reason.isNotBlank() && !isPending) {
                    Text(
                        text = request.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {}
            ) {
                Text(
                    text = if (isPending) "Pending" else "Rejected",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun WithdrawalHistoryCard(withdrawal: WithdrawalRequest) {
    val isPaid = withdrawal.status == WithdrawalRequest.STATUS_PAID
    val isPending = withdrawal.status == WithdrawalRequest.STATUS_PENDING_APPROVAL
    val badgeBg = when {
        isPaid -> Color(0xFF16A34A).copy(alpha = 0.14f)
        isPending -> Color(0xFFD97706).copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val badgeFg = when {
        isPaid -> Color(0xFF15803D)
        isPending -> Color(0xFFB45309)
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("withdrawal_item_${withdrawal.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(IgBlue.copy(alpha = 0.12f))
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = IgBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${withdrawal.payoutMethod} • ${withdrawal.payoutDestination}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = CreatorRewardsRepository.formatAmount(withdrawal.amountPaise),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (withdrawal.reason.isNotBlank() && !isPaid && !isPending) {
                    Text(
                        text = withdrawal.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {}
            ) {
                Text(
                    text = when {
                        isPaid -> "Paid"
                        isPending -> "Pending"
                        else -> "Rejected"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
