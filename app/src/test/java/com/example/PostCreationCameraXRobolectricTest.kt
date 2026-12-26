package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.InstagramRepository
import com.example.filters.PhotoFilter
import com.example.ui.screens.CreatePostSheet
import com.example.ui.screens.FeedCameraStudio
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class PostCreationCameraXRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun createPostSheet_inlineCameraXCapturesPhotoPreservesCaptionAndPublishesToInteractiveFeed() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)
        val initialPostCount = viewModel.posts.value.size

        viewModel.openCreatePost()

        composeTestRule.setContent {
            val isCreatePostOpen = viewModel.isCreatePostOpen.collectAsStateWithLifecycle().value
            val posts = viewModel.posts.collectAsStateWithLifecycle().value
            val stories = viewModel.stories.collectAsStateWithLifecycle().value
            val suggested = viewModel.suggested.collectAsStateWithLifecycle().value
            val profile = viewModel.userProfile.collectAsStateWithLifecycle().value

            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                HomeScreen(
                    posts = posts,
                    stories = stories,
                    suggestedUsers = suggested,
                    currentUserProfile = profile,
                    onStoryClick = {},
                    onToggleLike = { viewModel.toggleLike(it) },
                    onDoubleTapLike = { viewModel.doubleTapLike(it) },
                    onToggleSave = { viewModel.toggleSave(it) },
                    onAddComment = { postId, comment -> viewModel.addComment(postId, comment) },
                    onOpenComments = {},
                    onToggleFollowSuggested = {},
                    onViewProfile = {}
                )

                if (isCreatePostOpen) {
                    CreatePostSheet(
                        onDismiss = { viewModel.closeCreatePost() },
                        onPostCreated = { imageUrl, caption, location, filter, intensity ->
                            viewModel.addPost(
                                imageUrl = imageUrl,
                                caption = caption,
                                location = location,
                                filter = filter,
                                filterIntensity = intensity
                            )
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("create_post_sheet").assertIsDisplayed()

        // Enter caption first and verify counter updates
        composeTestRule.onNodeWithTag("create_post_caption_input")
            .performScrollTo()
            .performTextInput("Sunset captured straight with CameraX!")
        composeTestRule.onNodeWithTag("create_post_caption_counter")
            .performScrollTo()
            .assertIsDisplayed()

        // Capture photo using inline CameraX modal and verify typed caption is preserved
        composeTestRule.onNodeWithTag("create_post_take_photo_button")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("create_post_camerax_capture_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_post_camerax_shutter_button").performClick()
        composeTestRule.onNodeWithTag("create_post_camerax_capture_modal").assertDoesNotExist()

        // Apply Warm filter and enter location
        composeTestRule.onNodeWithTag("post_filter_option_${PhotoFilter.WARM_SUNSET.id}")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("create_post_preview_image").performScrollTo()
        composeTestRule.onNodeWithTag("create_post_active_filter_badge", useUnmergedTree = true)
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("create_post_location_input")
            .performScrollTo()
            .performTextInput("Golden Gate")

        // Share post to interactive feed
        composeTestRule.onNodeWithTag("submit_create_post_button").performClick()

        assertFalse(viewModel.isCreatePostOpen.value)
        assertEquals(initialPostCount + 1, viewModel.posts.value.size)

        val published = viewModel.posts.value.first()
        assertEquals("Sunset captured straight with CameraX!", published.caption)
        assertEquals("Golden Gate", published.location)
        assertEquals(PhotoFilter.WARM_SUNSET.id, published.filterId)

        // Verify the newly published post appears in the interactive HomeScreen feed and responds to like
        composeTestRule.onNodeWithText("Sunset captured straight with CameraX!", substring = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("like_button_${published.id}")
            .performScrollTo()
            .performClick()
        assertTrue(viewModel.posts.value.first().isLiked)
        assertEquals(1, viewModel.posts.value.first().likesCount)
    }

    @Test
    fun createPostSheet_validatesCustomImageUrlBeforeApplying() {
        var submittedUrl: String? = null

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                CreatePostSheet(
                    onDismiss = {},
                    onPostCreated = { imageUrl, _, _, _, _ ->
                        submittedUrl = imageUrl
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("create_post_url_toggle_button")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("create_post_url_input")
            .performScrollTo()
            .performTextInput("not-a-valid-uri")
        composeTestRule.onNodeWithTag("create_post_url_apply_button")
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithTag("create_post_url_error").assertIsDisplayed()

        composeTestRule.onNodeWithTag("create_post_url_input").performTextClearance()
        composeTestRule.onNodeWithTag("create_post_url_input")
            .performTextInput("https://images.unsplash.com/photo-1507525428034-b723cf961d3e")
        composeTestRule.onNodeWithTag("create_post_url_apply_button").performClick()
        composeTestRule.onNodeWithTag("create_post_url_error").assertDoesNotExist()
        composeTestRule.onNodeWithTag("submit_create_post_button").performClick()
        assertEquals("https://images.unsplash.com/photo-1507525428034-b723cf961d3e", submittedUrl)
    }

    @Test
    fun feedCameraStudio_reviewAppliesFilterAndDisplaysCaptionCounterAndGalleryOption() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                FeedCameraStudio(
                    onDismiss = {},
                    onPublishPost = { imageUrl, caption, location, filter, intensity, mediaType, videoUrl ->
                        viewModel.addPost(
                            imageUrl = imageUrl,
                            caption = caption,
                            location = location,
                            filter = filter,
                            filterIntensity = intensity,
                            mediaType = mediaType,
                            videoUrl = videoUrl
                        )
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("feed_camera_shutter_button").performClick()
        composeTestRule.onNodeWithTag("feed_camera_review_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_camera_review_gallery_button").assertIsDisplayed()

        // Select a non-original filter to reveal the intensity slider
        composeTestRule.onNodeWithTag("feed_camera_filter_chip_${PhotoFilter.WARM_SUNSET.id}")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("feed_camera_filter_intensity_slider")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("feed_camera_caption_input")
            .performScrollTo()
            .performTextInput("Filtered CameraX shot")
        composeTestRule.onNodeWithTag("feed_camera_caption_counter")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_camera_post_button").performClick()

        val newest = viewModel.posts.value.first()
        assertEquals("Filtered CameraX shot", newest.caption)
        assertEquals(PhotoFilter.WARM_SUNSET.id, newest.filterId)
    }
}
