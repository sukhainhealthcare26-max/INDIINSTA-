package com.example

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.components.formatReelDurationSeconds
import com.example.ui.screens.ReelCameraStudio
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ReelCameraProgressRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun formatReelDurationSeconds_formatsMinutesAndSecondsProperly() {
        assertEquals("00:00", formatReelDurationSeconds(0))
        assertEquals("00:15", formatReelDurationSeconds(15))
        assertEquals("01:00", formatReelDurationSeconds(60))
        assertEquals("00:00", formatReelDurationSeconds(-5))
    }

    @Test
    fun reelCameraStudio_displaysTopProgressBarWithCurrentDurationAndMaxAllowedTime() {
        composeTestRule.setContent {
            MyApplicationTheme {
                ReelCameraStudio(
                    onDismiss = {},
                    onPostReel = { _, _ -> },
                    maxDurationSeconds = 15
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_recording_progress_container").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_recording_progress_bar")
            .assertIsDisplayed()
            .assertRangeInfoEquals(ProgressBarRangeInfo(0f, 0f..1f))
        composeTestRule.onNodeWithTag("reel_recording_duration_text")
            .assertIsDisplayed()
            .assertTextEquals("00:00")
        composeTestRule.onNodeWithTag("reel_max_duration_text")
            .assertIsDisplayed()
            .assertTextEquals("00:15")
    }

    @Test
    fun reelCameraStudio_recordingAdvancesTopProgressBarAndDurationUntilMaxAndResetsOnRetake() {
        composeTestRule.setContent {
            MyApplicationTheme {
                ReelCameraStudio(
                    onDismiss = {},
                    onPostReel = { _, _ -> },
                    maxDurationSeconds = 15
                )
            }
        }

        composeTestRule.waitForIdle()

        // Freeze auto-advance so clock progression is exact
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag("record_reel_button").performClick()
        composeTestRule.mainClock.advanceTimeByFrame()
        repeat(60) {
            composeTestRule.mainClock.advanceTimeBy(100L)
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag("reel_recording_duration_text").assertTextEquals("00:06")
        composeTestRule.onNodeWithTag("reel_max_duration_text").assertTextEquals("00:15")
        composeTestRule.onNodeWithTag("reel_recording_progress_bar").assert(
            androidx.compose.ui.test.SemanticsMatcher("Progress is around 0.4") { node ->
                val info = node.config.getOrElse(SemanticsProperties.ProgressBarRangeInfo) {
                    ProgressBarRangeInfo.Indeterminate
                }
                info.current in 0.38f..0.45f
            }
        )

        // Advance past max duration -> auto-completes and navigates to review screen
        repeat(95) {
            composeTestRule.mainClock.advanceTimeBy(100L)
        }
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_review_screen").assertIsDisplayed()

        // Tap Retake -> returns to camera with progress bar reset to 00:00 / 00:15
        composeTestRule.onNodeWithText("Retake").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reel_recording_progress_bar")
            .assertIsDisplayed()
            .assertRangeInfoEquals(ProgressBarRangeInfo(0f, 0f..1f))
        composeTestRule.onNodeWithTag("reel_recording_duration_text").assertTextEquals("00:00")
        composeTestRule.onNodeWithTag("reel_max_duration_text").assertTextEquals("00:15")
    }
}
