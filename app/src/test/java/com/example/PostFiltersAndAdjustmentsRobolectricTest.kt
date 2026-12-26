package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.InstagramRepository
import com.example.filters.PhotoBitmapMaterializer
import com.example.filters.PhotoEditConfig
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import com.example.ui.screens.CreatePostSheet
import com.example.ui.screens.FeedCameraStudio
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class PostFiltersAndAdjustmentsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createSyntheticLocalPhotoUri(width: Int = 160, height: Int = 120): String {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val r = if (x < width / 2) 190 else 80
                val g = 120
                val b = if (y < height / 2) 90 else 170
                bmp.setPixel(x, y, Color.rgb(r, g, b))
            }
        }
        val file = File(context.cacheDir, "adjust_test_${System.nanoTime()}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
        return Uri.fromFile(file).toString()
    }

    @Test
    fun processor_brightnessAndContrastColorMatrixTransformPixelsAccurately() {
        val source = Bitmap.createBitmap(2, 1, Bitmap.Config.ARGB_8888).apply {
            setPixel(0, 0, Color.rgb(80, 80, 80))   // Darker than mid-gray
            setPixel(1, 0, Color.rgb(180, 180, 180)) // Brighter than mid-gray
        }

        // Brightness +0.4f shifts luminance up; -0.4f shifts luminance down
        val brighter = PhotoFilterProcessor.applyCropAndEditWithCanvas(
            source,
            PhotoEditConfig(brightness = 0.4f)
        )
        val darker = PhotoFilterProcessor.applyCropAndEditWithCanvas(
            source,
            PhotoEditConfig(brightness = -0.4f)
        )
        assertTrue(Color.red(brighter.getPixel(0, 0)) > 80)
        assertTrue(Color.red(darker.getPixel(1, 0)) < 180)

        // Contrast 1.5f expands spread around 128: dark gets darker, bright gets brighter
        val highContrast = PhotoFilterProcessor.applyCropAndEditWithCanvas(
            source,
            PhotoEditConfig(contrast = 1.5f)
        )
        assertTrue(Color.red(highContrast.getPixel(0, 0)) < 80)
        assertTrue(Color.red(highContrast.getPixel(1, 0)) > 180)

        // Combined Sepia filter + Brightness + Contrast produces warm tone (R >= G > B)
        val combined = PhotoFilterProcessor.applyCropAndEditWithCanvas(
            source,
            PhotoEditConfig(
                filter = PhotoFilter.SEPIA,
                filterIntensity = 1f,
                brightness = 0.15f,
                contrast = 1.2f
            )
        )
        val combinedPx = combined.getPixel(1, 0)
        assertTrue(Color.red(combinedPx) >= Color.green(combinedPx))
        assertTrue(Color.green(combinedPx) > Color.blue(combinedPx))

        source.recycle()
        brighter.recycle()
        darker.recycle()
        highContrast.recycle()
        combined.recycle()
    }

    @Test
    fun bitmapMaterializer_rendersLocalPhotoWithTonalAdjustmentsToJpeg() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceUri = createSyntheticLocalPhotoUri()

        val bakedUri = PhotoBitmapMaterializer.materializeEditedBitmap(
            context = context,
            imageUrl = sourceUri,
            config = PhotoEditConfig(
                brightness = 0.25f,
                contrast = 1.3f,
                saturation = 1.15f
            )
        )

        assertNotNull(bakedUri)
        assertTrue(bakedUri!!.startsWith("file://"))
        assertNotEquals(sourceUri, bakedUri)
        val outputFile = File(Uri.parse(bakedUri).path!!)
        assertTrue(outputFile.exists() && outputFile.length() > 0L)
        val decoded = BitmapFactory.decodeFile(outputFile.absolutePath)
        assertNotNull(decoded)
        decoded.recycle()
    }

    @Test
    fun createPostSheet_adjustsBrightnessContrastResetsAndPublishesBakedPostWithFilter() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceUri = createSyntheticLocalPhotoUri()
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)
        val initialCount = viewModel.posts.value.size

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                CreatePostSheet(
                    initialImageUrl = sourceUri,
                    onDismiss = {},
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

        // Open Adjust tab and inspect Brightness, Contrast, Saturation controls
        composeTestRule.onNodeWithTag("post_studio_tab_adjust")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("post_adjustments_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_brightness_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_contrast_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_saturation_slider").performScrollTo().assertIsDisplayed()

        // Tap Auto Tone, verify active badge and Compare Original toggle
        composeTestRule.onNodeWithTag("post_adjust_auto_button")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("create_post_preview_image").performScrollTo()
        composeTestRule.onNodeWithTag("create_post_active_filter_badge")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_post_compare_filter_button").performClick()
        composeTestRule.onNodeWithTag("create_post_active_filter_badge")
            .assertTextContains("Original (Comparing)", substring = true)
        composeTestRule.onNodeWithTag("create_post_compare_filter_button").performClick()

        // Adjust Brightness & Contrast via sliders, verify live readout updates
        composeTestRule.onNodeWithTag("post_brightness_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.35f) }
        composeTestRule.onNodeWithTag("post_brightness_value")
            .assertTextContains("+35", substring = true)

        composeTestRule.onNodeWithTag("post_contrast_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(1.4f) }
        composeTestRule.onNodeWithTag("post_contrast_value")
            .assertTextContains("140%", substring = true)

        // Reset tone only, verify values reset, then apply Brightness + Sepia filter
        composeTestRule.onNodeWithTag("post_adjust_reset_tone_button")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("post_brightness_value")
            .assertTextContains("0")
        composeTestRule.onNodeWithTag("post_brightness_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.25f) }

        composeTestRule.onNodeWithTag("post_studio_tab_filters")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("post_filter_option_${PhotoFilter.SEPIA.id}")
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithTag("create_post_caption_input")
            .performScrollTo()
            .performTextInput("Brightened sepia portrait")
        composeTestRule.onNodeWithTag("submit_create_post_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000L) {
            viewModel.posts.value.size == initialCount + 1
        }

        val published = viewModel.posts.value.first()
        assertEquals("Brightened sepia portrait", published.caption)
        assertEquals(PhotoFilter.SEPIA.id, published.filterId)
        assertTrue(published.imageUrl.startsWith("file://"))
        assertNotEquals(sourceUri, published.imageUrl)
        val outFile = File(Uri.parse(published.imageUrl).path!!)
        assertTrue(outFile.exists() && outFile.length() > 0L)
        assertTrue(context.filesDir != null)
    }

    @Test
    fun feedCameraStudio_reviewAppliesInlineBrightnessContrastAndFilter() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)
        val initialCount = viewModel.posts.value.size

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

        // Switch to Adjust tab on FeedCameraStudio review step and boost Brightness & Contrast
        composeTestRule.onNodeWithTag("post_studio_tab_adjust")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("post_brightness_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.20f) }
        composeTestRule.onNodeWithTag("post_contrast_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(1.25f) }

        composeTestRule.onNodeWithTag("feed_camera_active_filter_badge", useUnmergedTree = true)
            .assertIsDisplayed()

        // Switch back to Filters tab and select Cool Noir
        composeTestRule.onNodeWithTag("post_studio_tab_filters")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("feed_camera_filter_chip_${PhotoFilter.COOL_NOIR.id}")
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithTag("feed_camera_caption_input")
            .performScrollTo()
            .performTextInput("Balanced CameraX Noir")
        composeTestRule.onNodeWithTag("feed_camera_post_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000L) {
            viewModel.posts.value.size == initialCount + 1
        }

        val published = viewModel.posts.value.first()
        assertEquals("Balanced CameraX Noir", published.caption)
        assertEquals(PhotoFilter.COOL_NOIR.id, published.filterId)
    }
}
