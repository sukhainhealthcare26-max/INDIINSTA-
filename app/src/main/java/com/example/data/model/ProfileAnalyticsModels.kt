package com.example.data.model

/**
 * Single daily point for the Creator Insights & Profile Analytics time-series charts.
 */
data class ProfileAnalyticsPoint(
    val dayLabel: String,
    val reach: Int,
    val impressions: Int,
    val engagementRatePercent: Float,
    val followersTotal: Int,
    val netFollowersDelta: Int
)

/**
 * Per-post engagement breakdown shown in the Top Posts section of Profile Analytics.
 */
data class PostEngagementItem(
    val post: Post,
    val estimatedReach: Int,
    val engagementCount: Int,
    val engagementRatePercent: Float
)

/**
 * Aggregated analytics snapshot powering the Creator Insights & Profile Analytics screen.
 * When historical daily Firestore snapshots are unavailable, [isEstimatedFromLocalActivity] is true
 * and values are deterministically derived from live profile, post, and reel telemetry.
 */
data class ProfileAnalyticsSnapshot(
    val username: String,
    val range: PostStatsRange,
    val totalProfileReach: Int,
    val reachDeltaPercent: Int,
    val totalImpressions: Int,
    val averageEngagementRatePercent: Float,
    val engagementDeltaPercent: Float,
    val currentFollowers: Int,
    val startingFollowers: Int,
    val netFollowerGrowth: Int,
    val followerGrowthPercent: Float,
    val totalProfileVisits: Int,
    val totalInteractions: Int,
    val followerReachPercent: Int,
    val nonFollowerReachPercent: Int,
    val dailySeries: List<ProfileAnalyticsPoint>,
    val topPosts: List<PostEngagementItem>,
    val isEstimatedFromLocalActivity: Boolean = true
)
