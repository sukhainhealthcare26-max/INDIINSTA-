package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.repository.InstagramRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.NavigationTab
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class MainBottomNavigationRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun instagramApp_bottomNavSwitchesBetweenFeedSearchReelsAndProfile() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                InstagramApp(viewModel = viewModel)
            }
        }

        composeTestRule.onNodeWithTag("instagram_app_root").assertIsDisplayed()
        composeTestRule.onNodeWithTag("instagram_bottom_nav").assertIsDisplayed()

        // Initial tab is Feed (HOME)
        assertEquals(NavigationTab.HOME, viewModel.currentTab.value)
        composeTestRule.onNodeWithTag("nav_home").assertIsSelected()
        composeTestRule.onNodeWithTag("feed_lazy_column").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_camera_fab").assertIsDisplayed()

        // Switch to Search screen
        composeTestRule.onNodeWithTag("nav_search").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavigationTab.SEARCH, viewModel.currentTab.value)
        composeTestRule.onNodeWithTag("nav_search").assertIsSelected()
        composeTestRule.onNodeWithTag("nav_home").assertIsNotSelected()
        composeTestRule.onNodeWithTag("search_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_camera_fab").assertDoesNotExist()

        // Switch to Reels screen
        composeTestRule.onNodeWithTag("nav_reels").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavigationTab.REELS, viewModel.currentTab.value)
        composeTestRule.onNodeWithTag("nav_reels").assertIsSelected()
        composeTestRule.onNodeWithTag("reels_component").assertIsDisplayed()

        // Switch to Profile screen
        composeTestRule.onNodeWithTag("nav_profile").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavigationTab.PROFILE, viewModel.currentTab.value)
        composeTestRule.onNodeWithTag("nav_profile").assertIsSelected()
        composeTestRule.onNodeWithTag("profile_screen").assertIsDisplayed()

        // Switch back to Feed screen
        composeTestRule.onNodeWithTag("nav_home").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavigationTab.HOME, viewModel.currentTab.value)
        composeTestRule.onNodeWithTag("nav_home").assertIsSelected()
        composeTestRule.onNodeWithTag("feed_lazy_column").assertIsDisplayed()
    }

    @Test
    fun instagramApp_bottomNavShowsAllPrimaryDestinationsAndActivityTab() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                InstagramApp(viewModel = viewModel)
            }
        }

        composeTestRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_search").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_reels").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_create").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_activity").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_profile").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_activity").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavigationTab.ACTIVITY, viewModel.currentTab.value)
        composeTestRule.onNodeWithTag("activity_screen").assertIsDisplayed()
    }
}
