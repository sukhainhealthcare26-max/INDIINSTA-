package com.example

import android.content.Context
import android.os.Build
import androidx.camera.core.CameraEffect
import androidx.camera.view.PreviewView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.test.core.app.ApplicationProvider
import com.example.camera.CameraFilterSurfaceProcessor
import com.example.camera.CameraXColorFilterEffect
import com.example.camera.CameraXColorMatrixMath
import com.example.camera.CameraXPreviewFilterRenderer
import com.example.filters.PhotoFilter
import com.example.ui.screens.ReelCameraStudio
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class ReelsCameraFilterRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun cameraXColorMatrixMath_convertsPhotoFiltersToColumnMajorGlslUniforms() {
        assertTrue(CameraXColorMatrixMath.isIdentity(PhotoFilter.ORIGINAL))
        assertFalse(CameraXColorMatrixMath.isIdentity(PhotoFilter.SEPIA))

        val (idMat, idOffset) = CameraXColorMatrixMath.toGlUniforms(PhotoFilter.ORIGINAL)
        assertEquals(16, idMat.size)
        assertEquals(4, idOffset.size)
        assertEquals(1f, idMat[0], 0.0001f)
        assertEquals(1f, idMat[5], 0.0001f)
        assertEquals(1f, idMat[10], 0.0001f)
        assertEquals(1f, idMat[15], 0.0001f)
        assertEquals(0f, idOffset[0], 0.0001f)

        val (warmMat, warmOffset) = CameraXColorMatrixMath.toGlUniforms(PhotoFilter.WARM_SUNSET)
        assertEquals(1.18f, warmMat[0], 0.001f)
        assertEquals(12f / 255f, warmOffset[0], 0.001f)
        assertEquals(-8f / 255f, warmOffset[2], 0.001f)
    }

    @Test
    fun cameraXColorFilterEffect_andPreviewViewFallback_manageFilterStateAndRenderEffect() {
        val processor = CameraFilterSurfaceProcessor()
        val effect = CameraXColorFilterEffect(
            executor = processor.executor,
            filterProcessor = processor,
            errorListener = {}
        )
        try {
            assertEquals(CameraEffect.PREVIEW, effect.targets)
            assertEquals(PhotoFilter.ORIGINAL, processor.activeFilter)

            processor.updateFilter(PhotoFilter.COOL_NOIR)
            assertEquals(PhotoFilter.COOL_NOIR, processor.activeFilter)
        } finally {
            processor.release()
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val previewView = PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }

        CameraXPreviewFilterRenderer.applyPreviewViewFilter(
            previewView = previewView,
            filter = PhotoFilter.SEPIA,
            glEffectActive = false
        )
        assertEquals(PhotoFilter.SEPIA, CameraXPreviewFilterRenderer.appliedFallbackFilterFor(previewView))

        // Clearing when GL SurfaceProcessor takes over or filter returns to ORIGINAL
        CameraXPreviewFilterRenderer.applyPreviewViewFilter(
            previewView = previewView,
            filter = PhotoFilter.SEPIA,
            glEffectActive = true
        )
        assertNull(CameraXPreviewFilterRenderer.appliedFallbackFilterFor(previewView))
    }

    @Test
    fun reelCameraStudio_filterCarouselSelectsColorFiltersShowsLiveBadgeAndPersistsToReview() {
        var latestFilter: PhotoFilter = PhotoFilter.ORIGINAL

        composeTestRule.setContent {
            MyApplicationTheme {
                ReelCameraStudio(
                    onDismiss = {},
                    onPostReel = { _, _ -> },
                    onFilterChanged = { latestFilter = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_filter_carousel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_filter_item_original").assertIsSelected()
        composeTestRule.onNodeWithTag("reel_active_filter_badge").assertDoesNotExist()

        // Scroll carousel and select Warm filter
        composeTestRule.onNodeWithTag("reel_filter_carousel")
            .performScrollToNode(hasTestTag("reel_filter_item_warm_sunset"))
        composeTestRule.onNodeWithTag("reel_filter_item_warm_sunset").performClick()
        composeTestRule.waitForIdle()

        assertEquals(PhotoFilter.WARM_SUNSET, latestFilter)
        composeTestRule.onNodeWithTag("reel_filter_item_warm_sunset").assertIsSelected()
        composeTestRule.onNodeWithTag("reel_filter_carousel")
            .performScrollToNode(hasTestTag("reel_filter_item_original"))
        composeTestRule.onNodeWithTag("reel_filter_item_original").assertIsNotSelected()
        composeTestRule.onNodeWithTag("reel_active_filter_badge")
            .assertIsDisplayed()
            .assertTextContains("Warm", substring = true)

        // Toggle filter carousel off and back on
        composeTestRule.onNodeWithTag("toggle_filter_carousel_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_filter_carousel").assertDoesNotExist()

        composeTestRule.onNodeWithTag("toggle_filter_carousel_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_filter_carousel").assertIsDisplayed()

        // Tap active filter badge to reset back to Original
        composeTestRule.onNodeWithTag("reel_active_filter_badge").performClick()
        composeTestRule.waitForIdle()
        assertEquals(PhotoFilter.ORIGINAL, latestFilter)
        composeTestRule.onNodeWithTag("reel_filter_item_original").assertIsSelected()
        composeTestRule.onNodeWithTag("reel_active_filter_badge").assertDoesNotExist()

        // Select Sepia, record clip, and verify filter badge persists on review screen
        composeTestRule.onNodeWithTag("reel_filter_item_sepia").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("record_reel_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("record_reel_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reel_review_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_review_filter_badge")
            .assertIsDisplayed()
            .assertTextContains("Sepia", substring = true)
    }
}
