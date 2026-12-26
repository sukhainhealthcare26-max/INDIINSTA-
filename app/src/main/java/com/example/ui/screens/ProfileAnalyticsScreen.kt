package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Post
import com.example.data.model.PostEngagementItem
import com.example.data.model.PostStatsRange
import com.example.data.model.ProfileAnalyticsSnapshot
import com.example.ui.components.FollowerGrowthTrendChart
import com.example.ui.components.PostEngagementRateBarChart
import com.example.ui.components.ProfileReachAreaChart
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgGradientDeepPurple
import com.example.ui.theme.IgGradientPink
import java.text.NumberFormat
import java.util.Locale

private val PositiveEmerald = Color(0xFF10B981)
private val NegativeCoral = Color(0xFFEF4444)
private val RewardAmber = Color(0xFFF59E0B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileAnalyticsScreen(
    snapshot: ProfileAnalyticsSnapshot,
    selectedRange: PostStatsRange,
    onSelectRange: (PostStatsRange) -> Unit,
    onOpenPostInsights: (Post) -> Unit,
    onOpenCreatorRewards: () -> Unit,
    onBack: () -> Unit,
    languageCode: String = "en",
    onToggleLanguage: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val scrollState = rememberScrollState()
    var showReachSeries by remember { mutableStateOf(true) }
    var showImpressionsSeries by remember { mutableStateOf(true) }

    val lastIdx = (snapshot.dailySeries.size - 1).coerceAtLeast(0)
    var selectedReachIdx by remember(snapshot.range, snapshot.dailySeries.size) { mutableIntStateOf(lastIdx) }
    var selectedEngIdx by remember(snapshot.range, snapshot.dailySeries.size) { mutableIntStateOf(lastIdx) }
    var selectedFollowerIdx by remember(snapshot.range, snapshot.dailySeries.size) { mutableIntStateOf(lastIdx) }

    val rangeDisplayLabel = when (selectedRange) {
        PostStatsRange.SEVEN_DAYS -> stringResource(R.string.analytics_range_7d)
        PostStatsRange.FOURTEEN_DAYS -> stringResource(R.string.analytics_range_14d)
        PostStatsRange.THIRTY_DAYS -> stringResource(R.string.analytics_range_30d)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.analytics_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.analytics_subtitle_fmt,
                                snapshot.username,
                                rangeDisplayLabel
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("analytics_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.analytics_back_desc)
                        )
                    }
                },
                actions = {
                    if (onToggleLanguage != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onToggleLanguage)
                                .testTag("analytics_language_toggle")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = IgBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (languageCode == "hi") "HI" else "EN",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.statusBarsPadding()
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_analytics_screen")
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Timeframe Filter Chips (defaults to 30D)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analytics_range_chips_row")
                ) {
                    PostStatsRange.entries.forEach { range ->
                        val isSelected = range == selectedRange
                        val chipTag = when (range) {
                            PostStatsRange.SEVEN_DAYS -> "analytics_range_7d"
                            PostStatsRange.FOURTEEN_DAYS -> "analytics_range_14d"
                            PostStatsRange.THIRTY_DAYS -> "analytics_range_30d"
                        }
                        val label = when (range) {
                            PostStatsRange.SEVEN_DAYS -> stringResource(R.string.analytics_range_7d)
                            PostStatsRange.FOURTEEN_DAYS -> stringResource(R.string.analytics_range_14d)
                            PostStatsRange.THIRTY_DAYS -> stringResource(R.string.analytics_range_30d)
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectRange(range) },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IgBlue,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(chipTag)
                        )
                    }
                }

                // Transparent Estimation Notice Banner
                if (snapshot.isEstimatedFromLocalActivity) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analytics_estimate_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = IgBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.analytics_estimate_notice),
                                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3 Hero KPI Cards Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnalyticsKpiCard(
                        title = stringResource(R.string.analytics_kpi_reach),
                        value = formatCompactCount(snapshot.totalProfileReach),
                        badgeText = formatSignedPercent(snapshot.reachDeltaPercent),
                        isPositive = snapshot.reachDeltaPercent >= 0,
                        icon = Icons.Default.Groups,
                        accent = IgBlue,
                        tag = "analytics_kpi_reach_card",
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsKpiCard(
                        title = stringResource(R.string.analytics_kpi_engagement),
                        value = String.format(Locale.US, "%.1f%%", snapshot.averageEngagementRatePercent),
                        badgeText = String.format(
                            Locale.US,
                            "%+.1f pts",
                            snapshot.engagementDeltaPercent
                        ),
                        isPositive = snapshot.engagementDeltaPercent >= 0f,
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accent = IgGradientPink,
                        tag = "analytics_kpi_engagement_card",
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsKpiCard(
                        title = stringResource(R.string.analytics_kpi_followers),
                        value = formatCompactCount(snapshot.currentFollowers),
                        badgeText = stringResource(
                            R.string.analytics_kpi_net_fmt,
                            "+${formatCompactCount(snapshot.netFollowerGrowth)}"
                        ),
                        isPositive = snapshot.netFollowerGrowth >= 0,
                        icon = Icons.Default.PersonAdd,
                        accent = PositiveEmerald,
                        tag = "analytics_kpi_followers_card",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Graph 1: Profile Reach & Impressions Area Chart
                AnalyticsSectionCard(
                    title = stringResource(R.string.analytics_section_reach),
                    icon = Icons.Default.Insights,
                    accent = IgBlue,
                    trailingText = stringResource(
                        R.string.analytics_visits_fmt,
                        formatNumber(snapshot.totalProfileVisits)
                    ),
                    cardTag = "analytics_reach_card"
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = showReachSeries,
                            onClick = {
                                if (!showReachSeries || showImpressionsSeries) {
                                    showReachSeries = !showReachSeries
                                }
                            },
                            label = { Text(stringResource(R.string.analytics_chip_reach), fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IgBlue,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("analytics_toggle_reach_chip")
                        )
                        FilterChip(
                            selected = showImpressionsSeries,
                            onClick = {
                                if (!showImpressionsSeries || showReachSeries) {
                                    showImpressionsSeries = !showImpressionsSeries
                                }
                            },
                            label = { Text(stringResource(R.string.analytics_chip_impressions), fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IgGradientDeepPurple,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("analytics_toggle_impressions_chip")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val reachPoint = snapshot.dailySeries.getOrNull(selectedReachIdx.coerceIn(0, lastIdx))
                    if (reachPoint != null) {
                        SelectedPointPill(
                            dateLabel = reachPoint.dayLabel,
                            summary = "Reach ${formatNumber(reachPoint.reach)} · Imp ${formatNumber(reachPoint.impressions)}",
                            pillTag = "analytics_reach_selected_pill"
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    ProfileReachAreaChart(
                        series = snapshot.dailySeries,
                        showReach = showReachSeries,
                        showImpressions = showImpressionsSeries,
                        selectedIndex = selectedReachIdx,
                        onSelectIndex = { selectedReachIdx = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .testTag("analytics_reach_chart")
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.analytics_breakdown_title),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val followerFrac = (snapshot.followerReachPercent / 100f).coerceIn(0.1f, 0.9f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(IgGradientPink.copy(alpha = 0.85f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(followerFrac)
                                .background(IgBlue)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DotLegend(
                            color = IgBlue,
                            text = stringResource(
                                R.string.analytics_breakdown_followers_fmt,
                                snapshot.followerReachPercent
                            )
                        )
                        DotLegend(
                            color = IgGradientPink,
                            text = stringResource(
                                R.string.analytics_breakdown_non_followers_fmt,
                                snapshot.nonFollowerReachPercent
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Graph 2: Post Engagement Rate Bar Chart
                AnalyticsSectionCard(
                    title = stringResource(R.string.analytics_section_engagement),
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    accent = IgGradientPink,
                    trailingText = stringResource(
                        R.string.analytics_avg_label_fmt,
                        snapshot.averageEngagementRatePercent
                    ),
                    cardTag = "analytics_engagement_card"
                ) {
                    val engPoint = snapshot.dailySeries.getOrNull(selectedEngIdx.coerceIn(0, lastIdx))
                    if (engPoint != null) {
                        SelectedPointPill(
                            dateLabel = engPoint.dayLabel,
                            summary = String.format(
                                Locale.US,
                                "%.1f%% · %s",
                                engPoint.engagementRatePercent,
                                stringResource(
                                    R.string.analytics_interactions_fmt,
                                    formatNumber(snapshot.totalInteractions)
                                )
                            ),
                            pillTag = "analytics_engagement_selected_pill"
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    PostEngagementRateBarChart(
                        series = snapshot.dailySeries,
                        averageRatePercent = snapshot.averageEngagementRatePercent,
                        selectedIndex = selectedEngIdx,
                        onSelectIndex = { selectedEngIdx = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .testTag("analytics_engagement_chart")
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.analytics_chart_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Graph 3: Follower Growth Trend Line Chart
                AnalyticsSectionCard(
                    title = stringResource(R.string.analytics_section_followers),
                    icon = Icons.Default.PersonAdd,
                    accent = PositiveEmerald,
                    trailingText = stringResource(
                        R.string.analytics_followers_span_fmt,
                        formatNumber(snapshot.startingFollowers),
                        formatNumber(snapshot.currentFollowers)
                    ),
                    cardTag = "analytics_follower_card"
                ) {
                    val folPoint = snapshot.dailySeries.getOrNull(selectedFollowerIdx.coerceIn(0, lastIdx))
                    if (folPoint != null) {
                        SelectedPointPill(
                            dateLabel = folPoint.dayLabel,
                            summary = "${formatNumber(folPoint.followersTotal)} · ${
                                stringResource(
                                    R.string.analytics_followers_delta_fmt,
                                    "+${formatNumber(folPoint.netFollowersDelta)}"
                                )
                            }",
                            pillTag = "analytics_follower_selected_pill"
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FollowerGrowthTrendChart(
                        series = snapshot.dailySeries,
                        selectedIndex = selectedFollowerIdx,
                        onSelectIndex = { selectedFollowerIdx = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .testTag("analytics_follower_chart")
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Top Posts by Engagement
                Text(
                    text = stringResource(R.string.analytics_section_top_posts),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (snapshot.topPosts.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analytics_top_posts_empty")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.analytics_top_posts_empty_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.analytics_top_posts_empty_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            snapshot.topPosts.take(5).forEachIndexed { idx, item ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                TopPostEngagementRow(
                                    item = item,
                                    rank = idx + 1,
                                    onClick = { onOpenPostInsights(item.post) }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Shortcut Card to Creator Rewards
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = RewardAmber.copy(alpha = 0.12f)
                    ),
                    border = BorderStroke(0.8.dp, RewardAmber.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenCreatorRewards)
                        .testTag("analytics_rewards_shortcut_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(RewardAmber.copy(alpha = 0.22f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = RewardAmber,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.analytics_rewards_cta_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.analytics_rewards_cta_body),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun AnalyticsKpiCard(
    title: String,
    value: String,
    badgeText: String,
    isPositive: Boolean,
    icon: ImageVector,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.testTag(tag)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isPositive) PositiveEmerald else NegativeCoral,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AnalyticsSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    trailingText: String,
    cardTag: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTag)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SelectedPointPill(
    dateLabel: String,
    summary: String,
    pillTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(pillTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DotLegend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TopPostEngagementRow(
    item: PostEngagementItem,
    rank: Int,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("analytics_top_post_row_${item.post.id}")
    ) {
        Text(
            text = "#$rank",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(24.dp)
        )
        AsyncImage(
            model = item.post.imageUrl,
            contentDescription = item.post.caption.ifBlank { "Top post thumbnail" },
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.post.caption.ifBlank { "@${item.post.authorName}" },
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${formatCompactCount(item.estimatedReach)} reach • ${item.engagementCount} interactions",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = IgGradientPink.copy(alpha = 0.14f)
        ) {
            Text(
                text = String.format(Locale.US, "%.1f%%", item.engagementRatePercent),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = IgGradientPink,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

private fun formatNumber(value: Int): String =
    NumberFormat.getNumberInstance(Locale.US).format(value.coerceAtLeast(0))

private fun formatSignedPercent(value: Int): String =
    if (value >= 0) "+$value%" else "$value%"
