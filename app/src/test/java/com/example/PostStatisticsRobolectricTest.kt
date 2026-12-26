package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Post
import com.example.data.model.PostStatsRange
import com.example.data.repository.InstagramRepository
import com.example.ui.components.PostCard
import com.example.ui.components.PostStatisticsSheet
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class PostStatisticsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun viewModel_openPostInsightsComputesImpressionsProfileVisitsAndReachTrends() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        val targetPost = viewModel.posts.value.first()

        viewModel.openPostInsights(targetPost)
        val sevenDayInsights = viewModel.postInsightsData.value
        assertNotNull(sevenDayInsights)
        sevenDayInsights!!

        assertEquals(targetPost.id, sevenDayInsights.postId)
        assertTrue(sevenDayInsights.totalImpressions >= sevenDayInsights.reachCount)
        assertTrue(sevenDayInsights.reachCount > targetPost.likesCount)
        assertTrue(sevenDayInsights.profileVisits > 0)
        assertEquals(7, sevenDayInsights.dailyTrends.size)
        assertEquals(sevenDayInsights.reachCount, sevenDayInsights.dailyTrends.sumOf { it.reach })
        assertEquals(sevenDayInsights.totalImpressions, sevenDayInsights.dailyTrends.sumOf { it.impressions })
        assertEquals(sevenDayInsights.profileVisits, sevenDayInsights.dailyTrends.sumOf { it.profileVisits })

        viewModel.selectPostInsightsRange(PostStatsRange.FOURTEEN_DAYS)
        val fourteenDayInsights = viewModel.postInsightsData.value!!
        assertEquals(14, fourteenDayInsights.dailyTrends.size)
        assertTrue(fourteenDayInsights.reachCount >= sevenDayInsights.reachCount)

        viewModel.selectPostInsightsRange(PostStatsRange.THIRTY_DAYS)
        val thirtyDayInsights = viewModel.postInsightsData.value!!
        assertEquals(30, thirtyDayInsights.dailyTrends.size)
        assertTrue(thirtyDayInsights.totalImpressions >= fourteenDayInsights.totalImpressions)

        viewModel.closePostInsights()
        assertNull(viewModel.selectedPostForInsights.value)
        assertNull(viewModel.postInsightsData.value)
    }

    @Test
    fun viewModel_profileVisitAndEngagementIncrementPostStatisticsLive() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        val targetPost = viewModel.posts.value.first()

        viewModel.openPostInsights(targetPost)
        val initialInsights = viewModel.postInsightsData.value!!

        viewModel.recordProfileVisitFromPost(targetPost.id, targetPost.authorName)
        assertEquals(targetPost.authorName, viewModel.viewingUserProfile.value)

        val afterVisitInsights = viewModel.postInsightsData.value!!
        assertEquals(initialInsights.profileVisits + 1, afterVisitInsights.profileVisits)
        assertTrue(afterVisitInsights.totalImpressions > initialInsights.totalImpressions)

        viewModel.toggleLike(targetPost.id)
        val afterLikeInsights = viewModel.postInsightsData.value!!
        assertEquals(initialInsights.engagementCount + 1, afterLikeInsights.engagementCount)
        assertTrue(afterLikeInsights.reachCount > afterVisitInsights.reachCount)
    }

    @Test
    fun postStatisticsSheet_rendersKpisLineChartSwitchesRangesAndSeries() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        val samplePost = viewModel.posts.value.first()
        viewModel.openPostInsights(samplePost)
        var dismissed = false

        composeTestRule.setContent {
            val activePost by viewModel.selectedPostForInsights.collectAsStateWithLifecycle()
            val insights by viewModel.postInsightsData.collectAsStateWithLifecycle()
            val selectedRange by viewModel.selectedPostInsightsRange.collectAsStateWithLifecycle()
            MyApplicationTheme {
                if (activePost != null && insights != null && !dismissed) {
                    PostStatisticsSheet(
                        post = activePost!!,
                        insights = insights!!,
                        selectedRange = selectedRange,
                        onSelectRange = { viewModel.selectPostInsightsRange(it) },
                        onDismiss = {
                            dismissed = true
                            viewModel.closePostInsights()
                        }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("post_insights_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_insights_impressions_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_insights_profile_visits_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_insights_reach_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("post_insights_line_chart").performScrollTo()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("post_insights_line_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_insights_selected_point_pill").assertIsDisplayed()

        composeTestRule.onNodeWithTag("post_insights_range_14d").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(PostStatsRange.FOURTEEN_DAYS, viewModel.selectedPostInsightsRange.value)
        assertEquals(14, viewModel.postInsightsData.value?.dailyTrends?.size)

        composeTestRule.onNodeWithTag("post_insights_range_30d").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(PostStatsRange.THIRTY_DAYS, viewModel.selectedPostInsightsRange.value)
        assertEquals(30, viewModel.postInsightsData.value?.dailyTrends?.size)

        composeTestRule.onNodeWithTag("post_insights_series_visits").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("post_insights_line_chart").assertIsDisplayed()

        composeTestRule.onNodeWithTag("close_post_insights_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
        assertNull(viewModel.selectedPostForInsights.value)
    }

    @Test
    fun postCard_displaysViewInsightsActionButtonAndOpensInsightsSheet() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        val samplePost: Post = viewModel.posts.value.first()

        composeTestRule.setContent {
            val selectedPost by viewModel.selectedPostForInsights.collectAsStateWithLifecycle()
            val insights by viewModel.postInsightsData.collectAsStateWithLifecycle()
            val selectedRange by viewModel.selectedPostInsightsRange.collectAsStateWithLifecycle()
            var showDialog by rememberMutableState(selectedPost != null)
            showDialog = selectedPost != null

            MyApplicationTheme {
                PostCard(
                    post = samplePost,
                    currentUserAvatar = "https://i.pravatar.cc/150?img=12",
                    onToggleLike = { viewModel.toggleLike(it) },
                    onDoubleTapLike = { viewModel.doubleTapLike(it) },
                    onToggleSave = { viewModel.toggleSave(it) },
                    onAddComment = { id, text -> viewModel.addComment(id, text) },
                    onOpenComments = {},
                    onOpenInsights = { viewModel.openPostInsights(it) }
                )

                if (showDialog && selectedPost != null && insights != null) {
                    PostStatisticsSheet(
                        post = selectedPost!!,
                        insights = insights!!,
                        selectedRange = selectedRange,
                        onSelectRange = { viewModel.selectPostInsightsRange(it) },
                        onDismiss = { viewModel.closePostInsights() }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("post_insights_button_${samplePost.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_insights_button_${samplePost.id}").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("post_insights_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_insights_impressions_card").assertTextContains("Impressions", substring = true)
        composeTestRule.onNodeWithTag("post_insights_profile_visits_card").assertTextContains("Profile Visits", substring = true)
        composeTestRule.onNodeWithTag("post_insights_reach_card").assertTextContains("Reach", substring = true)
    }
}

@androidx.compose.runtime.Composable
private fun rememberMutableState(initial: Boolean) =
    androidx.compose.runtime.remember { mutableStateOf(initial) }
