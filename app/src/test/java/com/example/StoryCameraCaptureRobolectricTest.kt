package com.example

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.FirestoreStory
import com.example.data.repository.InstagramRepository
import com.example.ui.components.EphemeralStoriesBar
import com.example.ui.screens.CreatePostSheet
import com.example.ui.screens.StoryCameraStudio
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.StoriesSyncState
import com.example.utils.CameraPhotoHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoryCameraCaptureRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun ephemeralStoriesBar_addStoryButton_triggersStoryCameraCallback() {
        var openStoryCameraCount = 0

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                EphemeralStoriesBar(
                    stories = emptyList(),
                    currentUserAvatar = "",
                    onStoryClick = {},
                    onAddStoryClick = { openStoryCameraCount++ }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stories_add_story_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, openStoryCameraCount)
    }

    @Test
    fun createPostSheet_storyCameraButton_triggersStoryCameraCallback() {
        var openStoryCameraCalled = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                CreatePostSheet(
                    onDismiss = {},
                    onPostCreated = { _, _, _, _, _ -> },
                    onOpenStoryCamera = { openStoryCameraCalled = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_post_open_story_camera_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue(openStoryCameraCalled)
    }

    @Test
    fun storyCameraStudio_photoModeCaptureAndPublish_emits24hPhotoStory() {
        var postedUrl: String? = null
        var postedCaption: String? = null
        var postedMediaType: String? = null
        var postedDuration: Int? = null
        var postedFilter: String? = null

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                StoryCameraStudio(
                    storiesSyncState = StoriesSyncState.LocalOnly,
                    onDismiss = {},
                    onPostStory = { mediaUrl, caption, mediaType, durationSeconds, filterName ->
                        postedUrl = mediaUrl
                        postedCaption = caption
                        postedMediaType = mediaType
                        postedDuration = durationSeconds
                        postedFilter = filterName
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_camera_studio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_24h_badge").assertIsDisplayed()

        // Switch to Photo capture mode and snap a photo
        composeTestRule.onNodeWithTag("story_mode_photo").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_camera_capture_button").performClick()
        composeTestRule.waitForIdle()

        // Review screen shows captured photo preview, 24h TTL pill, caption input, and filter cycle
        composeTestRule.onNodeWithTag("story_ttl_review_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_captured_photo_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_filter_cycle_button").performClick()
        composeTestRule.onNodeWithTag("story_caption_input").performTextInput("Golden hour CameraX snap")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("story_publish_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(!postedUrl.isNullOrBlank())
        assertEquals("Golden hour CameraX snap", postedCaption)
        assertEquals(FirestoreStory.MEDIA_TYPE_PHOTO, postedMediaType)
        assertEquals(FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS, postedDuration)
        assertEquals("Warm Sunset", postedFilter)
    }

    @Test
    fun storyCameraStudio_videoModeRecordRetakeAndPublish_emitsVideoStory() {
        var postedMediaType: String? = null
        var postedDuration: Int? = null
        var postedCaption: String? = null

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                StoryCameraStudio(
                    storiesSyncState = StoriesSyncState.LocalOnly,
                    onDismiss = {},
                    onPostStory = { _, caption, mediaType, durationSeconds, _ ->
                        postedCaption = caption
                        postedMediaType = mediaType
                        postedDuration = durationSeconds
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_mode_video_15s").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Start then stop recording
        composeTestRule.onNodeWithTag("story_camera_capture_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_camera_capture_button").performClick()
        composeTestRule.waitForIdle()

        // Review screen opens; retake returns to live viewfinder
        composeTestRule.onNodeWithTag("story_ttl_review_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_retake_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_24h_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("15s • 24h TTL").assertIsDisplayed()

        // Re-record and publish
        composeTestRule.onNodeWithTag("story_camera_capture_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_camera_capture_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("story_caption_input").performTextInput("15s studio clip")
        composeTestRule.onNodeWithTag("story_publish_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(FirestoreStory.MEDIA_TYPE_VIDEO, postedMediaType)
        assertEquals("15s studio clip", postedCaption)
        assertTrue((postedDuration ?: 0) in 1..FirestoreStory.MAX_STORY_DURATION_SECONDS)
    }

    @Test
    fun viewModel_postStory_persistsLocalPhotoAndVideoWith24hExpiryAndClosesCamera() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        viewModel.openStoryCamera()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(viewModel.isStoryCameraOpen.value)

        // Photo CameraX upload
        viewModel.postStory(
            imageUrl = "file:///data/user/0/com.example/files/stories/story_img_1.jpg",
            caption = "Morning coffee shot",
            mediaType = FirestoreStory.MEDIA_TYPE_PHOTO,
            durationSeconds = 5,
            filterName = "Vintage"
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        delay(20)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertFalse(viewModel.isStoryCameraOpen.value)
        val photoStory = viewModel.followedStories.value.firstOrNull { it.storyCaption == "Morning coffee shot" }
        assertTrue(photoStory != null)
        assertEquals(FirestoreStory.MEDIA_TYPE_PHOTO, photoStory?.mediaType)
        assertEquals("Vintage", photoStory?.filterName)
        assertEquals(
            FirestoreStory.TTL_24_HOURS_MS,
            (photoStory?.expiresAt ?: 0L) - (photoStory?.createdAt ?: 0L)
        )

        // Video CameraX upload
        viewModel.openStoryCamera()
        viewModel.postStory(
            imageUrl = "file:///data/user/0/com.example/files/stories/story_vid_1.mp4",
            caption = "Street walk 15s",
            mediaType = FirestoreStory.MEDIA_TYPE_VIDEO,
            durationSeconds = 12,
            filterName = "Normal"
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        delay(20)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val videoStory = viewModel.followedStories.value.firstOrNull { it.storyCaption == "Street walk 15s" }
        assertTrue(videoStory != null)
        assertTrue(videoStory!!.isVideoStory())
        assertEquals("file:///data/user/0/com.example/files/stories/story_vid_1.mp4", videoStory.effectiveVideoUrl())
        assertEquals(12, videoStory.durationSeconds)
        assertEquals(FirestoreStory.TTL_24_HOURS_MS, videoStory.expiresAt - videoStory.createdAt)
    }

    @Test
    fun cameraPhotoHelper_persistUriToStoryStorage_copiesPhotoAndVideoIntoStoriesDir() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourcePhoto = File(context.cacheDir, "temp_story_src.jpg").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4, 5))
        }
        val sourceVideo = File(context.cacheDir, "temp_story_src.mp4").apply {
            writeBytes(byteArrayOf(9, 8, 7, 6, 5, 4))
        }

        val persistedPhoto = CameraPhotoHelper.persistUriToStoryStorage(
            context = context,
            sourceUri = Uri.fromFile(sourcePhoto),
            isVideo = false
        )
        val persistedVideo = CameraPhotoHelper.persistUriToStoryStorage(
            context = context,
            sourceUri = Uri.fromFile(sourceVideo),
            isVideo = true
        )

        assertTrue(persistedPhoto.startsWith("file://"))
        assertTrue(persistedPhoto.endsWith(".jpg"))
        assertTrue(persistedPhoto.contains("/stories/story_pick_"))
        val savedPhotoFile = File(Uri.parse(persistedPhoto).path!!)
        assertTrue(savedPhotoFile.exists())
        assertEquals(5L, savedPhotoFile.length())

        assertTrue(persistedVideo.startsWith("file://"))
        assertTrue(persistedVideo.endsWith(".mp4"))
        assertTrue(persistedVideo.contains("/stories/story_pick_"))
        val savedVideoFile = File(Uri.parse(persistedVideo).path!!)
        assertTrue(savedVideoFile.exists())
        assertEquals(6L, savedVideoFile.length())

        sourcePhoto.delete()
        sourceVideo.delete()
        savedPhotoFile.delete()
        savedVideoFile.delete()
    }
}
