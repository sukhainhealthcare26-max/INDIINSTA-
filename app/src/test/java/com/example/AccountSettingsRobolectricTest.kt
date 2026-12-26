package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.repository.InstagramRepository
import com.example.notification.NotificationPreferences
import com.example.ui.components.AccountSettingsSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemeMode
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
@Config(sdk = [34])
class AccountSettingsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun profileScreen_accountSettingsButtonIsDisplayedAndInvokesCallback() {
        val repository = InstagramRepository(database = null)
        var settingsOpened = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ProfileScreen(
                    userProfile = repository.userProfile.value,
                    allPosts = emptyList(),
                    savedPosts = emptyList(),
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    onOpenAccountSettings = { settingsOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_account_settings_button").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Account Settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_account_settings_button").performClick()

        assertTrue(settingsOpened)
    }

    @Test
    fun accountSettingsSheet_displaysRealStateAndInvokesActionCallbacks() {
        val repository = InstagramRepository(database = null)
        var dismissedCount = 0
        var editProfileOpened = false
        var messagesOpened = false
        var blockedOpened = false
        var notificationsOpened = false
        var themeOpened = false
        var timeSpentOpened = false
        var archiveOpened = false
        var discoverOpened = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                AccountSettingsSheet(
                    userProfile = repository.userProfile.value,
                    ownKeyFingerprint = "A1B2 C3D4 E5F6 7890",
                    blockedCount = 2,
                    archivedStoriesCount = 3,
                    unreadMessagesCount = 4,
                    themeMode = ThemeMode.DARK,
                    useDynamicColor = false,
                    notificationPreferences = NotificationPreferences(
                        likesEnabled = true,
                        commentsEnabled = true,
                        followsEnabled = false,
                        messagesEnabled = true
                    ),
                    onDismiss = { dismissedCount++ },
                    onOpenEditProfile = { editProfileOpened = true },
                    onOpenMessages = { messagesOpened = true },
                    onOpenBlockedAccounts = { blockedOpened = true },
                    onOpenPushNotifications = { notificationsOpened = true },
                    onOpenThemeSettings = { themeOpened = true },
                    onOpenTimeSpent = { timeSpentOpened = true },
                    onOpenArchive = { archiveOpened = true },
                    onOpenDiscoverPeople = { discoverOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("account_settings_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Account Settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_settings_e2ee_fingerprint")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("A1B2 C3D4 E5F6 7890")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("2 blocked accounts")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("3 of 4 alert categories active")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("account_settings_edit_profile_row")
            .performScrollTo()
            .performClick()
        assertTrue(editProfileOpened)

        composeTestRule.onNodeWithTag("account_settings_messages_row")
            .performScrollTo()
            .performClick()
        assertTrue(messagesOpened)

        composeTestRule.onNodeWithTag("account_settings_blocked_row")
            .performScrollTo()
            .performClick()
        assertTrue(blockedOpened)

        composeTestRule.onNodeWithTag("account_settings_notifications_row")
            .performScrollTo()
            .performClick()
        assertTrue(notificationsOpened)

        composeTestRule.onNodeWithTag("account_settings_theme_row")
            .performScrollTo()
            .performClick()
        assertTrue(themeOpened)

        composeTestRule.onNodeWithTag("account_settings_time_spent_row")
            .performScrollTo()
            .performClick()
        assertTrue(timeSpentOpened)

        composeTestRule.onNodeWithTag("account_settings_archive_row")
            .performScrollTo()
            .performClick()
        assertTrue(archiveOpened)

        composeTestRule.onNodeWithTag("account_settings_discover_row")
            .performScrollTo()
            .performClick()
        assertTrue(discoverOpened)

        assertEquals(8, dismissedCount)
    }

    @Test
    fun viewModel_accountSettingsAndBlockedAccountsStatesToggleCleanly() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        assertFalse(viewModel.isAccountSettingsOpen.value)
        viewModel.openAccountSettings()
        assertTrue(viewModel.isAccountSettingsOpen.value)
        viewModel.closeAccountSettings()
        assertFalse(viewModel.isAccountSettingsOpen.value)

        assertFalse(viewModel.isBlockedAccountsOpen.value)
        viewModel.openBlockedAccounts()
        assertTrue(viewModel.isBlockedAccountsOpen.value)
        viewModel.closeBlockedAccounts()
        assertFalse(viewModel.isBlockedAccountsOpen.value)
    }
}
