package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.AccountDeletionResult
import com.example.data.firestore.FirestoreModerationService
import com.example.data.model.UserProfile
import com.example.data.preferences.ConsentPreferences
import com.example.notification.NotificationPreferences
import com.example.ui.components.AccountSettingsSheet
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReleaseCandidateComplianceRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun applicationIdAndBuildConfigMatchReleaseCandidateSpec() {
        assertEquals("com.aistudio.instagramclone.igapp", BuildConfig.APPLICATION_ID)
        assertFalse(BuildConfig.CREATOR_REWARDS_PAYOUTS_ENABLED)
    }

    @Test
    fun privacyPolicyScreenSupportsHindiToggleAndAcceptAction() {
        var accepted = false
        composeRule.setContent {
            MyApplicationTheme {
                PrivacyPolicyScreen(
                    onBack = {},
                    showAcceptAction = true,
                    onAccept = { accepted = true }
                )
            }
        }

        composeRule.onNodeWithTag("privacy_policy_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("privacy_policy_lang_toggle").performClick()
        composeRule.onNodeWithText("गोपनीयता नीति और शर्तें").assertIsDisplayed()
        composeRule.onNodeWithTag("privacy_policy_lang_toggle").performClick()
        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("privacy_policy_accept_button"))
        composeRule.onNodeWithTag("privacy_policy_accept_button").performClick()
        assertTrue(accepted)
    }

    @Test
    fun consentPreferencesPersistAcceptance() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        ConsentPreferences.setAcceptedCurrentPolicy(context, false)
        assertFalse(ConsentPreferences.hasAcceptedCurrentPolicy(context))
        ConsentPreferences.setAcceptedCurrentPolicy(context, true)
        assertTrue(ConsentPreferences.hasAcceptedCurrentPolicy(context))
    }

    @Test
    fun accountSettingsDeleteFlowRequiresTypingDeleteAndShowsErrorsHonestly() {
        var privacyOpened = false
        var deleteInvoked = false
        composeRule.setContent {
            MyApplicationTheme {
                AccountSettingsSheet(
                    userProfile = UserProfile(),
                    ownKeyFingerprint = "TEST-KEY",
                    blockedCount = 0,
                    archivedStoriesCount = 0,
                    unreadMessagesCount = 0,
                    themeMode = ThemeMode.SYSTEM,
                    useDynamicColor = false,
                    notificationPreferences = NotificationPreferences(),
                    onDismiss = {},
                    onOpenEditProfile = {},
                    onOpenMessages = {},
                    onOpenBlockedAccounts = {},
                    onOpenPushNotifications = {},
                    onOpenThemeSettings = {},
                    onOpenTimeSpent = {},
                    onOpenArchive = {},
                    onOpenDiscoverPeople = {},
                    onOpenPrivacyPolicy = { privacyOpened = true },
                    accountDeletionError = "Please log out and sign back in first.",
                    onDeleteAccount = { deleteInvoked = true }
                )
            }
        }

        composeRule.onNodeWithTag("account_settings_privacy_policy_row")
            .performScrollTo()
            .performClick()
        assertTrue(privacyOpened)

        composeRule.onNodeWithTag("account_settings_delete_account_row")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("delete_account_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_account_error_text").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_account_confirm_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("delete_account_confirm_input").performTextInput("DELETE")
        composeRule.onNodeWithTag("delete_account_confirm_button").assertIsEnabled().performClick()
        assertTrue(deleteInvoked)
    }

    @Test
    fun moderationServiceNeverFakesSuccessWhenUnauthenticated() {
        val service = FirestoreModerationService(
            authProvider = { null },
            dbProvider = { null },
            functionsProvider = { null }
        )
        runBlocking {
            val reportRes = service.submitReport("post", "post_1", "user_a", "It's spam")
            assertTrue(reportRes.isFailure)

            val deleteRes = service.deleteCurrentUserAccount()
            assertTrue(deleteRes is AccountDeletionResult.Error)
        }
    }
}
