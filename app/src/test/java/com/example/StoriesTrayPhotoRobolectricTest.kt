package com.example

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.firestore.FirestoreStory
import com.example.data.repository.InstagramRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class StoriesTrayPhotoRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun feedStoriesTray_postEphemeralPhotoStory_andViewInFullScreenViewer() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                InstagramApp(viewModel = viewModel)
            }
        }

        // Stories tray and quick Photo picker pill appear at the top of the Feed screen
        composeTestRule.onNodeWithTag("ephemeral_stories_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stories_tray").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stories_add_story_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stories_pick_photo_button").assertIsDisplayed()

        // Tap Add Story -> opens StoryCameraStudio -> switch to Photo mode and capture
        composeTestRule.onNodeWithTag("stories_add_story_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_camera_studio").assertIsDisplayed()

        composeTestRule.onNodeWithTag("story_mode_photo").performClick()
        composeTestRule.onNodeWithTag("story_camera_capture_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("story_captured_photo_preview").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share Photo Story • 24h TTL").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_caption_input").performTextInput("Sunset rooftop photo")
        composeTestRule.onNodeWithTag("story_publish_button").performClick()
        composeTestRule.waitForIdle()

        assertFalse(viewModel.isStoryCameraOpen.value)
        val ownStories = viewModel.followedStories.value.filter { it.isOwnStory }
        assertTrue(ownStories.any { it.storyCaption == "Sunset rooftop photo" && !it.isVideoStory() })

        // Pause auto-advance so the 5s story progress timer doesn't auto-dismiss before assertions
        composeTestRule.mainClock.autoAdvance = false
        try {
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("story_avatar_Your Story").assertIsDisplayed().performClick()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.mainClock.advanceTimeBy(120L)
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            assertNotNull(viewModel.selectedStory.value)
            composeTestRule.onNodeWithTag("full_screen_story_viewer").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_viewer_username").assertTextEquals("Your Story")
            composeTestRule.onNodeWithTag("story_viewer_24h_pill").assertIsDisplayed()
            composeTestRule.onNodeWithText("Sunset rooftop photo").assertIsDisplayed()

            composeTestRule.onNodeWithTag("close_story_button").performClick()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.mainClock.advanceTimeBy(80L)
            composeTestRule.onNodeWithTag("full_screen_story_viewer").assertDoesNotExist()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun feedStoriesTray_preloadedPhotoStoryAndMultiStoryGroup_preservesActive24hStories() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                InstagramApp(viewModel = viewModel)
            }
        }

        // Simulate picking a photo from the Feed Stories tray photo picker
        viewModel.openStoryCameraWithPhoto("file:///tmp/picked_story_photo.jpg")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("story_camera_studio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_captured_photo_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_caption_input").performTextInput("First photo story")
        composeTestRule.onNodeWithTag("story_publish_button").performClick()
        composeTestRule.waitForIdle()

        // Post a second ephemeral photo story and verify both remain active for 24h
        viewModel.openStoryCameraWithPhoto("file:///tmp/picked_story_photo_2.jpg")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_caption_input").performTextInput("Second photo story")
        composeTestRule.onNodeWithTag("story_publish_button").performClick()
        composeTestRule.waitForIdle()

        val ownActiveStories = viewModel.followedStories.value.filter { it.isOwnStory && !it.isExpired() }
        assertTrue(ownActiveStories.size >= 2)
        assertTrue(ownActiveStories.all { it.mediaType == FirestoreStory.MEDIA_TYPE_PHOTO })
        assertTrue(ownActiveStories.any { it.storyCaption == "First photo story" })
        assertTrue(ownActiveStories.any { it.storyCaption == "Second photo story" })

        composeTestRule.onNodeWithTag("story_count_badge_Your Story", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun feedStoriesTray_viewingFollowedStoryMarksSeenWithoutDisruptingSession() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                InstagramApp(viewModel = viewModel)
            }
        }

        composeTestRule.mainClock.autoAdvance = false
        try {
            composeTestRule.onNodeWithTag("story_avatar_sarah").assertIsDisplayed().performClick()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.mainClock.advanceTimeBy(120L)
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            composeTestRule.onNodeWithTag("full_screen_story_viewer").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_viewer_username").assertTextEquals("sarah")

            val sarahStory = viewModel.followedStories.value.firstOrNull {
                it.username.equals("sarah", ignoreCase = true)
            }
            assertTrue(sarahStory?.isSeen == true)

            composeTestRule.onNodeWithTag("close_story_button").performClick()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.mainClock.advanceTimeBy(80L)
            composeTestRule.onNodeWithTag("full_screen_story_viewer").assertDoesNotExist()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }
}
