package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.Comment
import com.example.data.model.Post
import com.example.data.model.PostStatsRange
import com.example.data.model.Reel
import com.example.data.model.UserProfile
import com.example.data.repository.ProfileAnalyticsCalculator
import com.example.ui.screens.ProfileAnalyticsScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ProfileAnalyticsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleProfile = UserProfile(
        username = "ananya.creates",
        displayName = "Ananya Verma",
        bio = "Visual storyteller",
        followersCount = 2400,
        followingCount = 180
    )

    private val samplePosts = listOf(
        Post(
            id = "p_1",
            authorName = "ananya.creates",
            authorAvatarUrl = "",
            imageUrl = "https://example.com/1.jpg",
            likesCount = 320,
            caption = "Jaipur sunrise frames",
            comments = listOf(
                Comment(id = "c1", authorName = "rohit", authorAvatarUrl = "", text = "Stunning!"),
                Comment(id = "c2", authorName = "maya", authorAvatarUrl = "", text = "Love the light")
            ),
            timeAgo = "2d ago",
            isSaved = true
        ),
        Post(
            id = "p_2",
            authorName = "ananya.creates",
            authorAvatarUrl = "",
            imageUrl = "https://example.com/2.jpg",
            likesCount = 110,
            caption = "Coffee & camera roll",
            comments = emptyList(),
            timeAgo = "6d ago"
        )
    )

    private val sampleReels = listOf(
        Reel(
            id = "r_1",
            authorUsername = "ananya.creates",
            authorAvatarUrl = "",
            videoThumbnailUrl = "",
            caption = "Transition test",
            audioTitle = "Original",
            likesCount = 540,
            commentsCount = 28
        )
    )

    @Test
    fun calculator_reconciles30DayReachEngagementAndFollowers() {
        val snapshot = ProfileAnalyticsCalculator.buildSnapshot(
            userProfile = sampleProfile,
            ownPosts = samplePosts,
            ownReels = sampleReels,
            range = PostStatsRange.THIRTY_DAYS
        )

        assertEquals(30, snapshot.dailySeries.size)
        assertEquals(snapshot.totalProfileReach, snapshot.dailySeries.sumOf { it.reach })
        assertEquals(snapshot.totalImpressions, snapshot.dailySeries.sumOf { it.impressions })
        assertEquals(sampleProfile.followersCount, snapshot.dailySeries.last().followersTotal)
        assertEquals(snapshot.startingFollowers, snapshot.dailySeries.first().followersTotal)
        assertEquals(
            snapshot.netFollowerGrowth,
            snapshot.dailySeries.sumOf { it.netFollowersDelta }
        )
        assertTrue(snapshot.averageEngagementRatePercent > 0f)
        assertEquals(2, snapshot.topPosts.size)
        assertTrue(snapshot.topPosts[0].engagementRatePercent >= snapshot.topPosts[1].engagementRatePercent)
    }

    @Test
    fun calculator_handlesZeroContentSafely() {
        val emptySnapshot = ProfileAnalyticsCalculator.buildSnapshot(
            userProfile = UserProfile(username = "new_user", followersCount = 0),
            ownPosts = emptyList(),
            ownReels = emptyList(),
            range = PostStatsRange.THIRTY_DAYS
        )

        assertEquals(30, emptySnapshot.dailySeries.size)
        assertEquals(0, emptySnapshot.totalProfileReach)
        assertEquals(0f, emptySnapshot.averageEngagementRatePercent, 0.001f)
        assertEquals(0, emptySnapshot.netFollowerGrowth)
        assertTrue(emptySnapshot.topPosts.isEmpty())
    }

    @Test
    fun screen_rendersAllThreeCharts_switchesRanges_andOpensPostAndRewards() {
        var openedPost: Post? = null
        var openedRewards = false
        var backed = false
        var toggledLang = false

        composeTestRule.setContent {
            var selectedRange by remember { mutableStateOf(PostStatsRange.THIRTY_DAYS) }
            val snapshot = remember(selectedRange) {
                ProfileAnalyticsCalculator.buildSnapshot(
                    userProfile = sampleProfile,
                    ownPosts = samplePosts,
                    ownReels = sampleReels,
                    range = selectedRange
                )
            }

            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ProfileAnalyticsScreen(
                    snapshot = snapshot,
                    selectedRange = selectedRange,
                    onSelectRange = { selectedRange = it },
                    onOpenPostInsights = { openedPost = it },
                    onOpenCreatorRewards = { openedRewards = true },
                    onBack = { backed = true },
                    languageCode = "en",
                    onToggleLanguage = { toggledLang = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_analytics_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_estimate_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_kpi_reach_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_kpi_engagement_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_kpi_followers_card").assertIsDisplayed()

        // Switch timeframe chip to 7D and back to 30D
        composeTestRule.onNodeWithTag("analytics_range_7d").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_range_30d").performClick()
        composeTestRule.waitForIdle()

        // All 3 graphs render
        composeTestRule.onNodeWithTag("analytics_reach_chart").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_engagement_chart").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_follower_chart").performScrollTo().assertIsDisplayed()

        // Toggle impressions series chip off and back on
        composeTestRule.onNodeWithTag("analytics_toggle_impressions_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_toggle_impressions_chip").performClick()

        // Tap top post to open per-post insights
        composeTestRule.onNodeWithTag("analytics_top_post_row_p_1").performScrollTo().performClick()
        assertEquals("p_1", openedPost?.id)

        // Tap Creator Rewards shortcut card
        composeTestRule.onNodeWithTag("analytics_rewards_shortcut_card").performScrollTo().performClick()
        assertTrue(openedRewards)

        // Header actions
        composeTestRule.onNodeWithTag("analytics_language_toggle").performClick()
        assertTrue(toggledLang)
        composeTestRule.onNodeWithTag("analytics_back_button").performClick()
        assertTrue(backed)
    }

    @Test
    fun screen_showsEmptyStateWhenCreatorHasNoPosts() {
        val emptySnapshot = ProfileAnalyticsCalculator.buildSnapshot(
            userProfile = UserProfile(username = "brand_new", followersCount = 12),
            ownPosts = emptyList(),
            ownReels = emptyList(),
            range = PostStatsRange.THIRTY_DAYS
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = true, dynamicColor = false) {
                ProfileAnalyticsScreen(
                    snapshot = emptySnapshot,
                    selectedRange = PostStatsRange.THIRTY_DAYS,
                    onSelectRange = {},
                    onOpenPostInsights = {},
                    onOpenCreatorRewards = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("analytics_top_posts_empty").performScrollTo().assertIsDisplayed()
    }
}
