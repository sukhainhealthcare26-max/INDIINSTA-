package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.Post
import com.example.data.model.PostInsightsData
import com.example.data.model.PostStatsRange
import com.example.data.model.PostTrendMetric
import com.example.data.model.PostTrendPoint
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgGradientDeepPurple
import com.example.ui.theme.IgGradientPink
import com.example.ui.theme.IgHeartRed
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PostStatisticsSheet(
    post: Post,
    insights: PostInsightsData,
    selectedRange: PostStatsRange,
    onSelectRange: (PostStatsRange) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var enabledMetrics by remember {
        mutableStateOf(
            setOf(
                PostTrendMetric.REACH,
                PostTrendMetric.IMPRESSIONS
            )
        )
    }
    var selectedPointIndex by remember(insights.postId, selectedRange) {
        mutableIntStateOf((insights.dailyTrends.size - 1).coerceAtLeast(0))
    }

    LaunchedEffect(insights.dailyTrends.size) {
        if (insights.dailyTrends.isNotEmpty()) {
            selectedPointIndex = selectedPointIndex.coerceIn(0, insights.dailyTrends.lastIndex)
        }
    }

    val safeSelectedPoint = insights.dailyTrends.getOrNull(
        selectedPointIndex.coerceIn(0, (insights.dailyTrends.size - 1).coerceAtLeast(0))
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .heightIn(max = 780.dp)
                    .testTag("post_insights_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    // Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(IgBlue.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BarChart,
                                    contentDescription = null,
                                    tint = IgBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Post Statistics",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "@${post.authorName.removePrefix("@")} • ${post.timeAgo}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_post_insights_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close post statistics",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Post Summary Strip
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        ) {
                            AsyncImage(
                                model = post.imageUrl,
                                contentDescription = "Post preview thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = post.caption.ifBlank { "Photo post by @${post.authorName}" },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${formatStatNumber(post.likesCount)} likes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${formatStatNumber(post.comments.size)} comments",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 3 KPI Metric Cards: Impressions, Profile Visits, Reach
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PostKpiMetricCard(
                            title = "Impressions",
                            value = formatStatNumber(insights.totalImpressions),
                            subtitle = formatDeltaText(insights.impressionsDeltaPercent),
                            icon = Icons.Default.Visibility,
                            accentColor = IgGradientDeepPurple,
                            cardTag = "post_insights_impressions_card",
                            valueTag = "post_insights_impressions_value",
                            modifier = Modifier.weight(1f)
                        )
                        PostKpiMetricCard(
                            title = "Profile Visits",
                            value = formatStatNumber(insights.profileVisits),
                            subtitle = "From this post",
                            icon = Icons.Default.PersonOutline,
                            accentColor = IgGradientPink,
                            cardTag = "post_insights_profile_visits_card",
                            valueTag = "post_insights_profile_visits_value",
                            modifier = Modifier.weight(1f)
                        )
                        PostKpiMetricCard(
                            title = "Reach",
                            value = formatStatNumber(insights.reachCount),
                            subtitle = formatDeltaText(insights.reachDeltaPercent),
                            icon = Icons.Default.Groups,
                            accentColor = IgBlue,
                            cardTag = "post_insights_reach_card",
                            valueTag = "post_insights_reach_value",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Audience Reach Breakdown Card
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("post_insights_audience_breakdown")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Accounts Reached Breakdown",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${formatStatNumber(insights.reachCount)} accounts",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = IgBlue
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            val followerFraction = (insights.followerReachPercent / 100f).coerceIn(0.1f, 0.9f)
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
                                        .fillMaxWidth(followerFraction)
                                        .background(IgBlue)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                LegendDotLabel(
                                    color = IgBlue,
                                    text = "${insights.followerReachPercent}% Followers"
                                )
                                LegendDotLabel(
                                    color = IgGradientPink,
                                    text = "${insights.nonFollowerReachPercent}% Non-followers"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Reach Trends Line Chart Header + Period Toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = IgBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "REACH TRENDS",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PostStatsRange.entries.forEach { range ->
                                val isSelected = range == selectedRange
                                val rangeTag = when (range) {
                                    PostStatsRange.SEVEN_DAYS -> "post_insights_range_7d"
                                    PostStatsRange.FOURTEEN_DAYS -> "post_insights_range_14d"
                                    PostStatsRange.THIRTY_DAYS -> "post_insights_range_30d"
                                }
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectRange(range) },
                                    label = {
                                        Text(
                                            text = range.label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = IgBlue,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .testTag(rangeTag)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Series Filter Chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PostTrendMetric.entries.forEach { metric ->
                            val isActive = enabledMetrics.contains(metric)
                            val accent = metricColor(metric)
                            val seriesTag = when (metric) {
                                PostTrendMetric.REACH -> "post_insights_series_reach"
                                PostTrendMetric.IMPRESSIONS -> "post_insights_series_impressions"
                                PostTrendMetric.PROFILE_VISITS -> "post_insights_series_visits"
                            }
                            FilterChip(
                                selected = isActive,
                                onClick = {
                                    enabledMetrics = if (isActive && enabledMetrics.size > 1) {
                                        enabledMetrics - metric
                                    } else {
                                        enabledMetrics + metric
                                    }
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isActive) Color.White else accent)
                                    )
                                },
                                label = {
                                    Text(
                                        text = metric.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag(seriesTag)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Line Chart Container Card
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                        ),
                        border = BorderStroke(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (safeSelectedPoint != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("post_insights_selected_point_pill")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = safeSelectedPoint.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Reach ${formatStatNumber(safeSelectedPoint.reach)} · Imp ${formatStatNumber(safeSelectedPoint.impressions)} · Visits ${formatStatNumber(safeSelectedPoint.profileVisits)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            ReachTrendLineChart(
                                trends = insights.dailyTrends,
                                enabledMetrics = enabledMetrics,
                                selectedIndex = selectedPointIndex,
                                onSelectIndex = { selectedPointIndex = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .testTag("post_insights_line_chart")
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap or drag across the chart to inspect daily reach, impressions, and profile visits",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Post Engagement Summary Strip
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Post Interactions",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                EngagementMiniItem(
                                    icon = Icons.Default.Favorite,
                                    tint = IgHeartRed,
                                    label = "Likes",
                                    value = formatStatNumber(post.likesCount)
                                )
                                EngagementMiniItem(
                                    icon = Icons.Default.ChatBubble,
                                    tint = IgBlue,
                                    label = "Comments",
                                    value = formatStatNumber(post.comments.size)
                                )
                                EngagementMiniItem(
                                    icon = Icons.Default.Bookmark,
                                    tint = IgGradientDeepPurple,
                                    label = "Saved",
                                    value = if (post.isSaved) "Yes" else "0"
                                )
                                val rate = if (insights.reachCount > 0) {
                                    ((insights.engagementCount.toFloat() / insights.reachCount) * 100f)
                                } else 0f
                                EngagementMiniItem(
                                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                                    tint = Color(0xFF1B8E5A),
                                    label = "Eng. Rate",
                                    value = String.format(Locale.US, "%.1f%%", rate)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("post_insights_done_button")
                    ) {
                        Text(
                            text = "Done",
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PostKpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    cardTag: String,
    valueTag: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier.testTag(cardTag)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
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
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(valueTag)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendDotLabel(
    color: Color,
    text: String
) {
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
private fun EngagementMiniItem(
    icon: ImageVector,
    tint: Color,
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ReachTrendLineChart(
    trends: List<PostTrendPoint>,
    enabledMetrics: Set<PostTrendMetric>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (trends.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val axisLabelStyle = remember(axisTextColor) {
        TextStyle(
            color = axisTextColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }

    val maxValue = remember(trends, enabledMetrics) {
        val rawMax = trends.maxOfOrNull { point ->
            var m = 0
            if (enabledMetrics.contains(PostTrendMetric.REACH)) m = maxOf(m, point.reach)
            if (enabledMetrics.contains(PostTrendMetric.IMPRESSIONS)) m = maxOf(m, point.impressions)
            if (enabledMetrics.contains(PostTrendMetric.PROFILE_VISITS)) m = maxOf(m, point.profileVisits)
            m
        } ?: 10
        rawMax.coerceAtLeast(10)
    }

    val chartDescription = remember(trends, enabledMetrics, selectedIndex) {
        val pt = trends.getOrNull(selectedIndex.coerceIn(0, trends.lastIndex))
        if (pt != null) {
            "Reach trends line chart showing ${trends.size} periods. Selected ${pt.label}: reach ${pt.reach}, impressions ${pt.impressions}, profile visits ${pt.profileVisits}."
        } else {
            "Reach trends line chart"
        }
    }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = chartDescription }
            .pointerInput(trends) {
                detectTapGestures { offset ->
                    val leftPad = 40.dp.toPx()
                    val rightPad = 14.dp.toPx()
                    val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    if (trends.size > 1) {
                        val relX = (offset.x - leftPad).coerceIn(0f, chartWidth)
                        val idx = ((relX / chartWidth) * (trends.size - 1)).roundToInt()
                            .coerceIn(0, trends.lastIndex)
                        onSelectIndex(idx)
                    }
                }
            }
            .pointerInput(trends) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val leftPad = 40.dp.toPx()
                    val rightPad = 14.dp.toPx()
                    val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    if (trends.size > 1) {
                        val relX = (change.position.x - leftPad).coerceIn(0f, chartWidth)
                        val idx = ((relX / chartWidth) * (trends.size - 1)).roundToInt()
                            .coerceIn(0, trends.lastIndex)
                        onSelectIndex(idx)
                    }
                }
            }
    ) {
        val leftPadding = 40.dp.toPx()
        val rightPadding = 14.dp.toPx()
        val topPadding = 12.dp.toPx()
        val bottomPadding = 26.dp.toPx()

        val chartWidth = (size.width - leftPadding - rightPadding).coerceAtLeast(1f)
        val chartHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
        val count = trends.size
        val stepX = if (count <= 1) 0f else chartWidth / (count - 1).toFloat()

        // Horizontal dashed gridlines & Y-axis labels
        val gridSteps = 3
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        for (i in 0..gridSteps) {
            val ratio = i.toFloat() / gridSteps.toFloat()
            val y = topPadding + chartHeight * (1f - ratio)
            drawLine(
                color = gridLineColor,
                start = Offset(leftPadding, y),
                end = Offset(leftPadding + chartWidth, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (i == 0) null else dashEffect
            )

            val tickValue = (maxValue * ratio).roundToInt()
            val labelText = formatCompactAxisValue(tickValue)
            val measured = textMeasurer.measure(labelText, style = axisLabelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (leftPadding - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
                )
            )
        }

        // Bottom X-axis labels (all for 7D, evenly sampled for 14D/30D)
        val labelIndices = when {
            count <= 7 -> (0 until count).toList()
            count <= 14 -> listOf(0, 3, 6, 9, count - 1).distinct()
            else -> listOf(0, 7, 14, 21, count - 1).distinct()
        }
        for (idx in labelIndices) {
            val x = if (count <= 1) leftPadding + chartWidth / 2f else leftPadding + idx * stepX
            val measured = textMeasurer.measure(trends[idx].label, style = axisLabelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (x - measured.size.width / 2f).coerceIn(leftPadding - 6.dp.toPx(), size.width - measured.size.width),
                    y = topPadding + chartHeight + 8.dp.toPx()
                )
            )
        }

        fun pointsFor(selector: (PostTrendPoint) -> Int): List<Offset> {
            return trends.mapIndexed { idx, point ->
                val x = if (count <= 1) leftPadding + chartWidth / 2f else leftPadding + idx * stepX
                val normalized = (selector(point).toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
                val y = topPadding + chartHeight * (1f - normalized)
                Offset(x, y)
            }
        }

        fun buildSmoothLinePath(points: List<Offset>): Path {
            val path = Path()
            if (points.isEmpty()) return path
            path.moveTo(points.first().x, points.first().y)
            if (points.size == 1) return path
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val ctrlX = (p0.x + p1.x) / 2f
                path.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
            }
            return path
        }

        val orderedMetrics = listOf(
            PostTrendMetric.IMPRESSIONS,
            PostTrendMetric.REACH,
            PostTrendMetric.PROFILE_VISITS
        ).filter { enabledMetrics.contains(it) }

        val clampedSelected = selectedIndex.coerceIn(0, trends.lastIndex)

        // Vertical crosshair on selected point
        val selectedX = if (count <= 1) leftPadding + chartWidth / 2f else leftPadding + clampedSelected * stepX
        drawLine(
            color = axisTextColor.copy(alpha = 0.35f),
            start = Offset(selectedX, topPadding),
            end = Offset(selectedX, topPadding + chartHeight),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect
        )

        for (metric in orderedMetrics) {
            val color = metricColor(metric)
            val pts = pointsFor { pt ->
                when (metric) {
                    PostTrendMetric.REACH -> pt.reach
                    PostTrendMetric.IMPRESSIONS -> pt.impressions
                    PostTrendMetric.PROFILE_VISITS -> pt.profileVisits
                }
            }
            val linePath = buildSmoothLinePath(pts)

            // Gradient area fill under the primary Reach curve (or single active curve)
            if (metric == PostTrendMetric.REACH || orderedMetrics.size == 1) {
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(pts.last().x, topPadding + chartHeight)
                    lineTo(pts.first().x, topPadding + chartHeight)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            color.copy(alpha = 0.24f),
                            color.copy(alpha = 0.01f)
                        ),
                        startY = topPadding,
                        endY = topPadding + chartHeight
                    )
                )
            }

            drawPath(
                path = linePath,
                color = color,
                style = Stroke(
                    width = if (metric == PostTrendMetric.REACH) 3.dp.toPx() else 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Draw nodes
            pts.forEachIndexed { idx, pt ->
                val isSelected = idx == clampedSelected
                if (isSelected) {
                    drawCircle(
                        color = color.copy(alpha = 0.22f),
                        radius = 8.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = 5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = color,
                        radius = 3.5.dp.toPx(),
                        center = pt
                    )
                } else if (count <= 14) {
                    drawCircle(
                        color = color,
                        radius = 2.5.dp.toPx(),
                        center = pt
                    )
                }
            }
        }
    }
}

private fun metricColor(metric: PostTrendMetric): Color = when (metric) {
    PostTrendMetric.REACH -> IgBlue
    PostTrendMetric.IMPRESSIONS -> IgGradientDeepPurple
    PostTrendMetric.PROFILE_VISITS -> IgGradientPink
}

private fun formatStatNumber(value: Int): String {
    return NumberFormat.getNumberInstance(Locale.US).format(value.coerceAtLeast(0))
}

private fun formatCompactAxisValue(value: Int): String {
    return when {
        value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
        value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000f)
        else -> value.toString()
    }
}

private fun formatDeltaText(deltaPercent: Int): String {
    return if (deltaPercent >= 0) "+$deltaPercent% trend" else "$deltaPercent% trend"
}
