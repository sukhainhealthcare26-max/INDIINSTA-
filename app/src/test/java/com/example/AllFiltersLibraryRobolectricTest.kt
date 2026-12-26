package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import com.example.camera.CameraXColorMatrixMath
import com.example.filters.FilterCategory
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import com.example.filters.StoryFilterSupport
import com.example.ui.components.FilterCategoryChipBar
import com.example.ui.screens.StoryPhotoFilter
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
class AllFiltersLibraryRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun photoFilterCatalog_containsAll24UniqueFiltersAndPreservesCoreOrder() {
        val entries = PhotoFilter.entries
        assertEquals(24, entries.size)
        assertEquals(entries.size, entries.map { it.id }.toSet().size)

        // Preserve original 8 filter order for compatibility with tests and UI expectations
        val expectedHead = listOf(
            PhotoFilter.ORIGINAL,
            PhotoFilter.GRAYSCALE,
            PhotoFilter.SEPIA,
            PhotoFilter.HIGH_CONTRAST,
            PhotoFilter.WARM_SUNSET,
            PhotoFilter.COOL_NOIR,
            PhotoFilter.VIVID,
            PhotoFilter.FADED_FILM
        )
        assertEquals(expectedHead, entries.take(8))

        // Every category includes Original and ALL returns every entry
        assertEquals(entries, PhotoFilter.forCategory(FilterCategory.ALL))
        for (category in FilterCategory.entries.filter { it != FilterCategory.ALL }) {
            val filtered = PhotoFilter.forCategory(category)
            assertTrue("Category $category should include ORIGINAL", PhotoFilter.ORIGINAL in filtered)
            assertTrue("Category $category should have at least 2 filters", filtered.size >= 2)
        }
    }

    @Test
    fun photoFilterProcessor_andGlUniforms_produceValidNonIdentityMatricesForAllFilters() {
        val identity = PhotoFilterProcessor.createMatrixValues(PhotoFilter.ORIGINAL, 1f)
        val samplePixel = 0xFF88AA66.toInt()
        for (filter in PhotoFilter.entries) {
            val values = PhotoFilterProcessor.createMatrixValues(filter, 1f)
            assertEquals(20, values.size)
            assertTrue("Matrix values for $filter must be finite", values.all { it.isFinite() })

            val (mat4, offset) = CameraXColorMatrixMath.toGlUniforms(filter, 1f)
            assertEquals(16, mat4.size)
            assertEquals(4, offset.size)

            if (filter == PhotoFilter.ORIGINAL) {
                assertTrue(CameraXColorMatrixMath.isIdentity(filter))
            } else {
                assertFalse("Filter $filter should not be identity", CameraXColorMatrixMath.isIdentity(filter))
                val differs = values.indices.any { kotlin.math.abs(values[it] - identity[it]) > 0.001f }
                assertTrue("Filter $filter matrix must differ from identity", differs)
                val gradedPixel = PhotoFilterProcessor.applyMatrixToArgbPixel(samplePixel, values)
                assertTrue("Graded pixel for $filter must remain valid ARGB", (gradedPixel ushr 24) == 0xFF)
            }
        }
    }

    @Test
    fun storyFilterSupport_resolvesEveryStoryPhotoFilter() {
        assertNull(StoryFilterSupport.colorMatrixForFilterName(StoryPhotoFilter.NORMAL.displayName))
        assertEquals(StoryPhotoFilter.NORMAL, StoryPhotoFilter.entries[0])
        assertEquals(StoryPhotoFilter.WARM, StoryPhotoFilter.entries[1])
        assertEquals("Warm Sunset", StoryPhotoFilter.WARM.displayName)

        for (filter in StoryPhotoFilter.entries.drop(1)) {
            assertTrue(
                "matchesCustomStoryFilter should be true for ${filter.displayName}",
                StoryFilterSupport.matchesCustomStoryFilter(filter.displayName)
            )
            assertNotNull(
                "colorMatrixForFilterName should be non-null for ${filter.displayName}",
                StoryFilterSupport.colorMatrixForFilterName(filter.displayName)
            )
        }
    }

    @Test
    fun filterCategoryChipBar_switchesCategoriesAndDefaultsToAll() {
        var latestCategory: FilterCategory = FilterCategory.ALL
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                var selected by remember { mutableStateOf(FilterCategory.ALL) }
                FilterCategoryChipBar(
                    selectedCategory = selected,
                    onSelectCategory = {
                        selected = it
                        latestCategory = it
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("filter_category_chip_all")
            .assertIsDisplayed()
            .assertIsSelected()

        composeTestRule.onNodeWithTag("filter_category_chip_row")
            .performScrollToNode(hasTestTag("filter_category_chip_warm"))
        composeTestRule.onNodeWithTag("filter_category_chip_warm").performClick()
        composeTestRule.waitForIdle()

        assertEquals(FilterCategory.WARM, latestCategory)
        composeTestRule.onNodeWithTag("filter_category_chip_warm").assertIsSelected()
    }
}
