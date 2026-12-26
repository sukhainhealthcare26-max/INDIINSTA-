package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.filters.CropAspectRatio
import com.example.filters.PhotoEditConfig
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import com.example.ui.components.PhotoEditorDialog
import com.example.ui.screens.CreatePostSheet
import com.example.ui.theme.MyApplicationTheme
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
class PhotoEditorRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createSyntheticLocalPhotoUri(width: Int = 240, height: Int = 160): String {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val r = if (x < width / 2) 210 else 60
                val g = 120
                val b = if (y < height / 2) 70 else 190
                bmp.setPixel(x, y, Color.rgb(r, g, b))
            }
        }
        val file = File(context.cacheDir, "test_photo_${System.nanoTime()}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
        return Uri.fromFile(file).toString()
    }

    @Test
    fun processor_computesCropRectWithAspectRatioAndZoom() {
        val squareRect = PhotoFilterProcessor.computeCropRect(
            sourceWidth = 1200,
            sourceHeight = 800,
            aspectRatio = CropAspectRatio.SQUARE,
            zoom = 1f,
            panX = 0f,
            panY = 0f
        )
        assertEquals(800, squareRect.width())
        assertEquals(800, squareRect.height())
        assertEquals(200, squareRect.left)

        val zoomedRect = PhotoFilterProcessor.computeCropRect(
            sourceWidth = 1200,
            sourceHeight = 800,
            aspectRatio = CropAspectRatio.SQUARE,
            zoom = 2f,
            panX = 0.8f,
            panY = 0f
        )
        assertEquals(400, zoomedRect.width())
        assertEquals(400, zoomedRect.height())
        assertEquals(80, zoomedRect.left)
    }

    @Test
    fun processor_appliesRotationCropAndColorAdjustmentsToBitmap() {
        val source = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.rgb(200, 100, 50))

        val config = PhotoEditConfig(
            filter = PhotoFilter.GRAYSCALE,
            filterIntensity = 1f,
            brightness = 0.1f,
            contrast = 1.2f,
            aspectRatio = CropAspectRatio.PORTRAIT,
            rotationDegrees = 90
        )

        val edited = PhotoFilterProcessor.applyCropAndEditWithCanvas(source, config)
        // Rotated 90° turns 120x80 into 80x120; 4:5 portrait crop inside 80x120 -> 80x100
        assertEquals(80, edited.width)
        assertEquals(100, edited.height)

        val px = edited.getPixel(40, 50)
        // Grayscale should make R == G == B (within rounding tolerance)
        val r = Color.red(px)
        val g = Color.green(px)
        val b = Color.blue(px)
        assertTrue("Expected grayscale channels near equal, got ($r,$g,$b)", kotlin.math.abs(r - b) <= 2)
        assertNotEquals(Color.rgb(200, 100, 50), px)

        source.recycle()
        edited.recycle()
    }

    @Test
    fun processor_rendersEditedLocalUriToSquareCroppedFile() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceUri = createSyntheticLocalPhotoUri(width = 300, height = 180)
        val config = PhotoEditConfig(
            filter = PhotoFilter.WARM_SUNSET,
            filterIntensity = 0.85f,
            aspectRatio = CropAspectRatio.SQUARE,
            saturation = 1.2f
        )

        val outputUriString = PhotoFilterProcessor.renderEditedUriToFile(
            context = context,
            uriString = sourceUri,
            config = config
        )

        assertNotNull(outputUriString)
        val outputFile = File(Uri.parse(outputUriString).path!!)
        assertTrue(outputFile.exists() && outputFile.length() > 0L)
        val decoded = BitmapFactory.decodeFile(outputFile.absolutePath)
        assertNotNull(decoded)
        assertEquals(decoded.width, decoded.height)
        decoded.recycle()
    }

    @Test
    fun photoEditorDialog_switchesCropAndFilterTabsAndAppliesEditedFile() {
        val sourceUri = createSyntheticLocalPhotoUri(width = 240, height = 160)
        var appliedUri: String? = null
        var appliedConfig: PhotoEditConfig? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                PhotoEditorDialog(
                    imageUrl = sourceUri,
                    onDismiss = {},
                    onApply = { editedUrl, cfg ->
                        appliedUri = editedUrl
                        appliedConfig = cfg
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("photo_editor_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_editor_tab_crop").performClick()
        composeTestRule.onNodeWithTag("photo_editor_aspect_1_1").performClick()
        composeTestRule.onNodeWithTag("photo_editor_rotate_button").performClick()

        composeTestRule.onNodeWithTag("photo_editor_tab_filters").performClick()
        composeTestRule.onNodeWithTag("photo_editor_filter_sepia").performClick()

        composeTestRule.onNodeWithTag("photo_editor_compare_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_editor_apply_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000L) { appliedUri != null }

        assertNotNull(appliedUri)
        assertTrue(appliedUri!!.startsWith("file://"))
        assertNotEquals(sourceUri, appliedUri)
        assertNotNull(appliedConfig)
        // Since crop+filter were baked cleanly into the new JPEG file, resulting config resets cleanly
        assertEquals(PhotoFilter.ORIGINAL, appliedConfig!!.filter)
    }

    @Test
    fun createPostSheet_opensPhotoEditorDialogFromEditAndCropButton() {
        val sourceUri = createSyntheticLocalPhotoUri()

        composeTestRule.setContent {
            MyApplicationTheme {
                CreatePostSheet(
                    initialImageUrl = sourceUri,
                    onDismiss = {},
                    onPostCreated = { _, _, _, _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithTag("create_post_open_photo_editor_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_post_open_photo_editor_button").performClick()
        composeTestRule.onNodeWithTag("photo_editor_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_editor_tab_crop").performClick()
        composeTestRule.onNodeWithTag("photo_editor_aspect_4_5").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_editor_aspect_4_5").performClick()
        composeTestRule.onNodeWithTag("photo_editor_reset_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_editor_reset_button").performClick()
        composeTestRule.onNodeWithTag("photo_editor_reset_button").assertDoesNotExist()
    }

    @Test
    fun processor_normalizesExifOrientationCorrectly() {
        val landscape = Bitmap.createBitmap(100, 60, Bitmap.Config.ARGB_8888)
        val rotated90 = PhotoFilterProcessor.applyExifOrientation(
            landscape,
            ExifInterface.ORIENTATION_ROTATE_90
        )
        assertEquals(60, rotated90.width)
        assertEquals(100, rotated90.height)

        val normal = PhotoFilterProcessor.applyExifOrientation(
            landscape,
            ExifInterface.ORIENTATION_NORMAL
        )
        assertEquals(100, normal.width)
        assertEquals(60, normal.height)

        landscape.recycle()
        if (rotated90 !== landscape) rotated90.recycle()
    }
}
