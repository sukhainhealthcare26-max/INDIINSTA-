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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.rewards.CreatorReelMilestone
import com.example.data.rewards.CreatorRewardsRepository
import com.example.data.rewards.CreatorRewardsSnapshot
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgGradientDeepPurple
import com.example.ui.theme.IgGradientOrange
import com.example.ui.theme.IgGradientPink
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun CreatorRewardsDashboardTab(
    snapshot: CreatorRewardsSnapshot,
    res: Resources,
    requestingReelId: String?,
    payoutsEnabled: Boolean,
    onRequestReward: (String) -> Unit,
    onRecordReelClick: (() -> Unit)?
) {
    val metrics = snapshot.metrics

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("creator_rewards_list")
    ) {
        item {
            CreatorHeroCard(
                availableEarningsPaise = metrics.availableEarningsPaise,
                res = res
            )
        }

        if (!payoutsEnabled) {
            item {
                RewardsPayoutsDisabledBanner(
                    res = res,
                    testTag = "creator_rewards_dashboard_disabled_banner"
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DashboardKpiCard(
                        icon = Icons.Default.PlayArrow,
                        tint = IgBlue,
                        label = res.getString(R.string.creator_rewards_kpi_total_views),
                        value = CreatorRewardsRepository.formatViewsCount(metrics.totalReelViews),
                        testTag = "kpi_total_reel_views",
                        modifier = Modifier.weight(1f)
                    )
                    DashboardKpiCard(
                        icon = Icons.Default.Verified,
                        tint = Color(0xFF16A34A),
                        label = res.getString(R.string.creator_rewards_kpi_eligible_views),
                        value = CreatorRewardsRepository.formatViewsCount(metrics.totalEligibleViews),
                        testTag = "kpi_eligible_views",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DashboardKpiCard(
                        icon = Icons.Default.CheckCircle,
                        tint = Color(0xFF059669),
                        label = res.getString(R.string.creator_rewards_kpi_available),
                        value = CreatorRewardsRepository.formatAmount(metrics.availableEarningsPaise),
                        testTag = "kpi_available_earnings",
                        modifier = Modifier.weight(1f)
                    )
                    DashboardKpiCard(
                        icon = Icons.Default.HourglassTop,
                        tint = Color(0xFFD97706),
                        label = res.getString(R.string.creator_rewards_kpi_pending),
                        value = CreatorRewardsRepository.formatAmount(metrics.pendingRewardsPaise),
                        testTag = "kpi_pending_rewards",
                        modifier = Modifier.weight(1f)
                    )
                }
                DashboardKpiCard(
                    icon = Icons.Default.Payments,
                    tint = IgGradientPink,
                    label = res.getString(R.string.creator_rewards_kpi_paid),
                    value = CreatorRewardsRepository.formatAmount(metrics.paidRewardsPaise),
                    testTag = "kpi_paid_rewards",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Text(
                text = res.getString(R.string.creator_rewards_reels_section),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (snapshot.creatorReels.isEmpty()) {
            item {
                EmptyCreatorReelsCard(res = res, onRecordReelClick = onRecordReelClick)
            }
        } else {
            items(
                items = snapshot.creatorReels,
                key = { "reel_${it.reelId}" }
            ) { reel ->
                CreatorReelMilestoneCard(
                    reel = reel,
                    res = res,
                    isSubmitting = requestingReelId == reel.reelId,
                    anySubmitting = requestingReelId != null || !payoutsEnabled,
                    onRequestReward = { onRequestReward(reel.reelId) }
                )
            }
        }

        if (snapshot.creatorReels.none { it.isCloudBacked }) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creator_rewards_setup_note")
                ) {
                    Text(
                        text = res.getString(R.string.rewards_dashboard_setup_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatorHeroCard(
    availableEarningsPaise: Long,
    res: Resources
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("creator_rewards_wallet_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            IgGradientOrange,
                            IgGradientPink,
                            IgGradientDeepPurple
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = res.getString(R.string.creator_rewards_wallet_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = Color(0xFFFDE047),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = res.getString(R.string.creator_rewards_milestone_pill),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = CreatorRewardsRepository.formatAmount(availableEarningsPaise),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    modifier = Modifier.testTag("creator_rewards_total_earnings")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = res.getString(R.string.creator_rewards_policy_banner),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun DashboardKpiCard(
    icon: ImageVector,
    tint: Color,
    label: String,
    value: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CreatorReelMilestoneCard(
    reel: CreatorReelMilestone,
    res: Resources,
    isSubmitting: Boolean,
    anySubmitting: Boolean,
    onRequestReward: () -> Unit
) {
    val formattedViews = NumberFormat.getNumberInstance(Locale.US).format(reel.eligibleViews)
    val formattedTarget = NumberFormat.getNumberInstance(Locale.US)
        .format(CreatorRewardsRepository.TARGET_ELIGIBLE_VIEWS)
    val formattedTotalViews = NumberFormat.getNumberInstance(Locale.US)
        .format(maxOf(reel.totalViews, reel.eligibleViews))

    val (badgeLabel, badgeContainer, badgeContent) = when (reel.rewardStatus) {
        CreatorReelMilestone.STATUS_APPROVED -> Triple(
            "Approved • ₹2,000",
            Color(0xFF16A34A).copy(alpha = 0.14f),
            Color(0xFF15803D)
        )
        CreatorReelMilestone.STATUS_PENDING_REVIEW -> Triple(
            "Pending Review",
            Color(0xFFD97706).copy(alpha = 0.14f),
            Color(0xFFB45309)
        )
        CreatorReelMilestone.STATUS_REJECTED -> Triple(
            "Rejected",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        else -> if (reel.isEligible) {
            Triple(
                "1M Milestone Reached • ₹2,000",
                IgBlue.copy(alpha = 0.14f),
                IgBlue
            )
        } else if (!reel.isCloudBacked) {
            Triple(
                res.getString(R.string.creator_rewards_unverified_views_note),
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Triple(
                "${(reel.progressFraction * 100).toInt()}% to Goal",
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("creator_reward_reel_card_${reel.reelId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (reel.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = reel.thumbnailUrl,
                            contentDescription = "Reel ${reel.reelId} thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.MovieCreation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reel.caption.ifBlank { "Reel #${reel.reelId}" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Reel ID: ${reel.reelId} • Total: $formattedTotalViews",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = badgeContainer,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("creator_reward_reel_status_${reel.reelId}")
                    ) {
                        Text(
                            text = badgeLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeContent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { reel.progressFraction },
                color = if (reel.isEligible) Color(0xFF16A34A) else IgBlue,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "$formattedViews / $formattedTarget verified eligible views",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (reel.canRequestReward) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRequestReward,
                    enabled = !anySubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IgBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("request_reward_button_${reel.reelId}")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = res.getString(R.string.creator_rewards_requesting_cta))
                    } else {
                        Text(
                            text = res.getString(R.string.creator_rewards_request_cta),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCreatorReelsCard(
    res: Resources,
    onRecordReelClick: (() -> Unit)?
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("creator_rewards_no_reels_empty")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Videocam,
                contentDescription = null,
                tint = IgBlue,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = res.getString(R.string.creator_rewards_no_reels_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = res.getString(R.string.creator_rewards_no_reels_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onRecordReelClick != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRecordReelClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("creator_rewards_record_reel_button")
                ) {
                    Text(text = res.getString(R.string.creator_rewards_create_reel_cta))
                }
            }
        }
    }
}
