package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.ConsentPreferences
import com.example.data.repository.InstagramRepository
import com.example.notification.NotificationPreferences
import com.example.ui.components.AccountSettingsSheet
import com.example.ui.components.PhoneAuthValidation
import com.example.ui.screens.AuthMode
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AuthValidation
import com.example.ui.screens.SignUpProfileDraft
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class AuthScreenRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun authValidation_validatesAndNormalizesUsernameAndDisplayName() {
        assertEquals("aria_vance", AuthValidation.normalizeUsername("  @Aria_Vance  "))
        assertNull(AuthValidation.validateUsername("@aria.vance_1"))
        assertNotNull(AuthValidation.validateUsername("ab"))
        assertNotNull(AuthValidation.validateUsername("bad user!"))
        assertNull(AuthValidation.validateDisplayName("Aria Vance"))
        assertNotNull(AuthValidation.validateDisplayName("   "))
    }

    @Test
    fun authScreen_switchesBetweenLoginAndSignUpAndTriggersLogin() {
        var loginInvoked = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                AuthScreen(
                    initialMode = AuthMode.LOGIN,
                    allowAutoSignIn = false,
                    onAuthSuccess = {},
                    onGoogleSignInOverride = { draft ->
                        if (draft == null) loginInvoked = true
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_brand_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_google_login_button").assertIsDisplayed()

        // Without privacy consent, login must be blocked with error banner
        composeTestRule.onNodeWithTag("auth_google_login_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_error_banner").assertIsDisplayed()
        assertEquals(false, loginInvoked)

        // Accepting consent allows login to proceed
        composeTestRule.onNodeWithTag("auth_privacy_consent_checkbox").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_google_login_button").performScrollTo().performClick()
        assertTrue(loginInvoked)

        // Switch to Phone OTP tab and verify phone input renders
        composeTestRule.onNodeWithTag("auth_method_phone").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("phone_auth_number_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("phone_auth_send_otp_button").assertIsDisplayed()

        // Switch to Sign Up tab
        composeTestRule.onNodeWithTag("auth_mode_signup").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("signup_username_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("signup_display_name_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("signup_method_google").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auth_google_signup_button").performScrollTo().assertIsDisplayed()

        // Switch back via bottom link
        composeTestRule.onNodeWithTag("auth_switch_to_login").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_method_google").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auth_google_login_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun phoneAuthValidation_normalizesIndianNumbersAndValidatesOtp() {
        assertEquals("+919876543210", PhoneAuthValidation.normalizeToE164("98765 43210"))
        assertEquals("+919876543210", PhoneAuthValidation.normalizeToE164("+91-98765-43210"))
        assertNull(PhoneAuthValidation.validatePhoneNumber("9876543210"))
        assertNotNull(PhoneAuthValidation.validatePhoneNumber("12345"))
        assertNull(PhoneAuthValidation.validateOtp("123456"))
        assertNotNull(PhoneAuthValidation.validateOtp("12ab56"))
        assertNotNull(PhoneAuthValidation.validateOtp("123"))
    }

    @Test
    fun authScreen_signUpValidatesInputsAndSubmitsNormalizedDraft() {
        var submittedDraft: SignUpProfileDraft? = null

        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ConsentPreferences.setAcceptedCurrentPolicy(ctx, true)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                AuthScreen(
                    initialMode = AuthMode.SIGN_UP,
                    allowAutoSignIn = false,
                    onAuthSuccess = {},
                    onGoogleSignInOverride = { draft ->
                        submittedDraft = draft
                    }
                )
            }
        }

        // Submitting empty fields shows inline errors without launching auth
        composeTestRule.onNodeWithTag("auth_google_signup_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("signup_username_error").assertIsDisplayed()
        composeTestRule.onNodeWithTag("signup_display_name_error").assertIsDisplayed()
        assertNull(submittedDraft)

        // Enter valid registration details
        composeTestRule.onNodeWithTag("signup_username_input").performScrollTo().performTextInput("@Aria_Studio")
        composeTestRule.onNodeWithTag("signup_display_name_input").performScrollTo().performTextInput("Aria Vance")
        composeTestRule.onNodeWithTag("signup_bio_input").performScrollTo().performTextInput("Capturing light & reels")

        composeTestRule.onNodeWithTag("auth_google_signup_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertNotNull(submittedDraft)
        assertEquals("aria_studio", submittedDraft?.username)
        assertEquals("Aria Vance", submittedDraft?.displayName)
        assertEquals("Capturing light & reels", submittedDraft?.bio)
    }

    @Test
    fun accountSettingsSheet_displaysLogOutRowAndInvokesCallback() {
        val repository = InstagramRepository(database = null)
        var logOutClicked = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                AccountSettingsSheet(
                    userProfile = repository.userProfile.value,
                    ownKeyFingerprint = "ABCD 1234",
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
                    onLogOutClick = { logOutClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("account_settings_logout_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(logOutClicked)
    }
}
