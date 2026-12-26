package com.example.data.repository

import com.example.data.model.Post
import com.example.data.model.PostEngagementItem
import com.example.data.model.PostStatsRange
import com.example.data.model.ProfileAnalyticsPoint
import com.example.data.model.ProfileAnalyticsSnapshot
import com.example.data.model.Reel
import com.example.data.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Computes deterministic, zero-division-safe Creator Insights & Profile Analytics trends
 * derived from the creator's live profile, own posts, reels, and recorded session deltas.
 */
object ProfileAnalyticsCalculator {

    fun buildSnapshot(
        userProfile: UserProfile,
        ownPosts: List<Post>,
        ownReels: List<Reel>,
        postImpressionDeltas: Map<String, Int> = emptyMap(),
        postProfileVisits: Map<String, Int> = emptyMap(),
        range: PostStatsRange = PostStatsRange.THIRTY_DAYS
    ): ProfileAnalyticsSnapshot {
        val cleanHandle = userProfile.username.trim().removePrefix("@").ifBlank { "creator" }
        val seed = abs(cleanHandle.hashCode())
        val days = range.days.coerceAtLeast(1)
        val currentFollowers = userProfile.followersCount.coerceAtLeast(0)
        val labels = buildDateLabels(days)

        val rangeScale = when (range) {
            PostStatsRange.SEVEN_DAYS -> 0.30
            PostStatsRange.FOURTEEN_DAYS -> 0.56
            PostStatsRange.THIRTY_DAYS -> 1.0
        }

        // Compute per-post engagement breakdowns strictly from the creator's own posts
        val postItems = ownPosts.map { post ->
            val postSeed = abs(post.id.hashCode())
            val likes = post.likesCount.coerceAtLeast(0)
            val comments = post.comments.size
            val saveCount = if (post.isSaved) 1 else 0
            val deltaImp = (postImpressionDeltas[post.id] ?: 0).coerceAtLeast(0)
            val baseReach = ((likes * 7) + (comments * 16) + (saveCount * 24) + 180 + (postSeed % 140))
                .coerceAtLeast(likes + 40)
            val estimatedReach = (baseReach * rangeScale).roundToInt().coerceAtLeast(1) + deltaImp
            val engagementCount = likes + comments + saveCount
            val engagementRate = ((engagementCount.toFloat() / estimatedReach.toFloat()) * 100f)
                .coerceIn(0f, 100f)
            PostEngagementItem(
                post = post,
                estimatedReach = estimatedReach,
                engagementCount = engagementCount,
                engagementRatePercent = engagementRate
            )
        }.sortedByDescending { it.engagementRatePercent }

        val postReachTotal = postItems.sumOf { it.estimatedReach }
        val postEngagementTotal = postItems.sumOf { it.engagementCount }
        val reelEngagementTotal = ownReels.sumOf { it.likesCount.coerceAtLeast(0) + it.commentsCount.coerceAtLeast(0) }
        val reelReachTotal = ownReels.sumOf { reel ->
            val rLikes = reel.likesCount.coerceAtLeast(0)
            val rComments = reel.commentsCount.coerceAtLeast(0)
            ((rLikes * 9 + rComments * 18) * rangeScale).roundToInt()
        }

        val hasContent = ownPosts.isNotEmpty() || ownReels.isNotEmpty()
        val baselineProfileReach = if (hasContent) {
            ((currentFollowers * 0.45) * rangeScale).roundToInt()
        } else {
            0
        }
        val totalProfileReach = (postReachTotal + reelReachTotal + baselineProfileReach).coerceAtLeast(0)
        val totalInteractions = (postEngagementTotal + reelEngagementTotal).coerceAtLeast(0)

        val liveVisitSum = ownPosts.sumOf { (postProfileVisits[it.id] ?: 0).coerceAtLeast(0) }
        val totalProfileVisits = if (totalProfileReach > 0) {
            ((totalProfileReach * (0.06 + (seed % 4) * 0.01)).roundToInt() + liveVisitSum)
                .coerceAtLeast(liveVisitSum)
        } else {
            liveVisitSum
        }

        val impMultiplier = 1.28 + ((seed % 14) * 0.015)
        val totalImpressions = (totalProfileReach * impMultiplier).roundToInt()
            .coerceAtLeast(totalProfileReach)

        val avgEngagementRate = if (totalProfileReach > 0) {
            ((totalInteractions.toFloat() / totalProfileReach.toFloat()) * 100f)
                .coerceIn(0f, 100f)
        } else {
            0f
        }

        // Follower growth window across the selected range
        val growthFraction = when (range) {
            PostStatsRange.SEVEN_DAYS -> 0.032 + ((seed % 18) * 0.001)
            PostStatsRange.FOURTEEN_DAYS -> 0.064 + ((seed % 24) * 0.001)
            PostStatsRange.THIRTY_DAYS -> 0.125 + ((seed % 45) * 0.001)
        }
        val netFollowerGrowth = if (currentFollowers == 0) {
            0
        } else {
            (currentFollowers * growthFraction).roundToInt()
                .coerceIn(if (hasContent) 1 else 0, currentFollowers)
        }
        val startingFollowers = (currentFollowers - netFollowerGrowth).coerceAtLeast(0)
        val followerGrowthPercent = if (startingFollowers > 0) {
            (netFollowerGrowth.toFloat() / startingFollowers.toFloat()) * 100f
        } else if (netFollowerGrowth > 0) {
            100f
        } else {
            0f
        }

        // Distribute daily weights deterministically across `days` points
        val reachWeights = List(days) { idx ->
            val progress = if (days <= 1) 1.0 else idx.toDouble() / (days - 1).toDouble()
            val wave = kotlin.math.sin((progress * Math.PI * 2.1) + ((seed % 9) * 0.45)) * 0.26
            val micro = kotlin.math.cos((idx * 0.85) + (seed % 5)) * 0.12
            val lift = 0.68 + (progress * 0.62)
            (lift + wave + micro).coerceAtLeast(0.25)
        }
        val reachWeightSum = reachWeights.sum().coerceAtLeast(1.0)

        val dailyReach = if (totalProfileReach == 0) {
            MutableList(days) { 0 }
        } else {
            reachWeights.map { ((totalProfileReach * (it / reachWeightSum)).roundToInt()).coerceAtLeast(0) }
                .toMutableList()
                .also { list ->
                    val diff = totalProfileReach - list.sum()
                    list[days - 1] = (list[days - 1] + diff).coerceAtLeast(0)
                }
        }

        val dailyImpressions = if (totalImpressions == 0) {
            MutableList(days) { 0 }
        } else {
            dailyReach.mapIndexed { idx, r ->
                val dayVar = 1.18 + ((abs(seed + idx * 17) % 20) * 0.01)
                (r * dayVar).roundToInt().coerceAtLeast(r)
            }.toMutableList().also { list ->
                val diff = totalImpressions - list.sum()
                list[days - 1] = (list[days - 1] + diff).coerceAtLeast(dailyReach[days - 1])
            }
        }

        // Daily follower additions summing strictly to netFollowerGrowth
        val followerWeights = List(days) { idx ->
            val progress = if (days <= 1) 1.0 else idx.toDouble() / (days - 1).toDouble()
            val wave = kotlin.math.sin((progress * Math.PI * 1.8) + ((seed % 7) * 0.3)) * 0.22
            (0.75 + progress * 0.55 + wave).coerceAtLeast(0.25)
        }
        val dailyDeltas = if (days == 1 || netFollowerGrowth == 0) {
            MutableList(days) { 0 }
        } else {
            // Day 0 is the starting baseline; days 1..days-1 accumulate net growth
            val stepCount = days - 1
            val stepWeights = followerWeights.drop(1)
            val stepSum = stepWeights.sum().coerceAtLeast(1.0)
            val steps = stepWeights.map {
                ((netFollowerGrowth * (it / stepSum)).roundToInt()).coerceAtLeast(0)
            }.toMutableList()
            val diff = netFollowerGrowth - steps.sum()
            steps[stepCount - 1] = (steps[stepCount - 1] + diff).coerceAtLeast(0)
            // Keep exact reconciliation even if rounding pushed negative
            var excess = steps.sum() - netFollowerGrowth
            var cursor = stepCount - 1
            while (excess > 0 && cursor >= 0) {
                val reducible = minOf(excess, steps[cursor])
                steps[cursor] -= reducible
                excess -= reducible
                cursor--
            }
            (listOf(0) + steps).toMutableList()
        }

        var runningFollowers = startingFollowers
        val dailySeries = List(days) { idx ->
            val delta = dailyDeltas[idx]
            runningFollowers += delta
            if (idx == days - 1) {
                runningFollowers = currentFollowers
            }
            val r = dailyReach[idx]
            val dayEng = if (r == 0 || avgEngagementRate == 0f) {
                0f
            } else {
                val engWave = kotlin.math.sin((idx * 0.65) + ((seed % 11) * 0.28)).toFloat() * (avgEngagementRate * 0.22f)
                (avgEngagementRate + engWave).coerceIn(0.4f, 100f)
            }
            ProfileAnalyticsPoint(
                dayLabel = labels[idx],
                reach = r,
                impressions = dailyImpressions[idx],
                engagementRatePercent = dayEng,
                followersTotal = runningFollowers,
                netFollowersDelta = delta
            )
        }

        // Compute directional trends comparing second half vs first half
        val half = (days / 2).coerceAtLeast(1)
        val firstHalfReach = dailySeries.take(half).sumOf { it.reach }
        val secondHalfReach = dailySeries.drop(half).sumOf { it.reach }
        val reachDeltaPercent = if (firstHalfReach > 0) {
            (((secondHalfReach - firstHalfReach).toFloat() / firstHalfReach.toFloat()) * 100f)
                .roundToInt()
                .coerceIn(-99, 300)
        } else 0

        val firstHalfEng = dailySeries.take(half).map { it.engagementRatePercent }.average().toFloat()
        val secondHalfEng = dailySeries.drop(half).map { it.engagementRatePercent }.average().toFloat()
        val engagementDeltaPercent = if (firstHalfEng > 0f) {
            (secondHalfEng - firstHalfEng)
        } else 0f

        val followerReachPercent = (52 + (seed % 22)).coerceIn(35, 84)
        val nonFollowerReachPercent = (100 - followerReachPercent).coerceIn(16, 65)

        return ProfileAnalyticsSnapshot(
            username = cleanHandle,
            range = range,
            totalProfileReach = totalProfileReach,
            reachDeltaPercent = reachDeltaPercent,
            totalImpressions = totalImpressions,
            averageEngagementRatePercent = avgEngagementRate,
            engagementDeltaPercent = engagementDeltaPercent,
            currentFollowers = currentFollowers,
            startingFollowers = startingFollowers,
            netFollowerGrowth = netFollowerGrowth,
            followerGrowthPercent = followerGrowthPercent,
            totalProfileVisits = totalProfileVisits,
            totalInteractions = totalInteractions,
            followerReachPercent = followerReachPercent,
            nonFollowerReachPercent = nonFollowerReachPercent,
            dailySeries = dailySeries,
            topPosts = postItems,
            isEstimatedFromLocalActivity = true
        )
    }

    private fun buildDateLabels(days: Int): List<String> {
        val formatter = SimpleDateFormat("MMM d", Locale.US)
        val cal = Calendar.getInstance()
        return List(days) { idx ->
            val pointCal = cal.clone() as Calendar
            pointCal.add(Calendar.DAY_OF_YEAR, -(days - 1 - idx))
            formatter.format(pointCal.time)
        }
    }
}
