package com.example

import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.firestore.ModerationReport
import com.example.data.preferences.AppLanguagePreferences
import com.example.data.preferences.ProvideAppLanguage
import com.example.data.rewards.AdminPanelSnapshot
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AdminPanelUiState
import com.example.ui.screens.AdminReportsUiState
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AdminReportsTabRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleReports = listOf(
        ModerationReport(
            id = "rep_1",
            targetType = "reel",
            targetId = "reel_901",
            targetUsername = "spammer_in",
            reason = "Spam or misleading",
            reporterUid = "uid_alpha",
            status = ModerationReport.STATUS_OPEN
        ),
        ModerationReport(
            id = "rep_2",
            targetType = "post",
            targetId = "post_202",
            targetUsername = "harasser_in",
            reason = "Harassment",
            reporterUid = "uid_beta",
            status = ModerationReport.STATUS_RESOLVED,
            resolutionNote = "Removed content"
        )
    )

    @Test
    fun reportsTab_filtersByStatusAndSearch_andConfirmsResolutionNote() {
        var updatedId: String? = null
        var updatedStatus: String? = null
        var updatedNote: String? = null

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                AdminPanelScreen(
                    uiState = AdminPanelUiState.Success(
                        AdminPanelSnapshot(isAuthorized = true)
                    ),
                    reportsUiState = AdminReportsUiState.Success(sampleReports),
                    languageCode = AppLanguagePreferences.LANG_EN,
                    onUpdateReportStatus = { id, status, note ->
                        updatedId = id
                        updatedStatus = status
                        updatedNote = note
                    }
                )
            }
        }

        // Switch to Reports tab
        composeRule.onNodeWithTag("admin_panel_tab_reports").performClick()
        composeRule.onNodeWithTag("admin_report_card_rep_1").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_reports_list")
            .performScrollToNode(hasTestTag("admin_report_card_rep_2"))
        composeRule.onNodeWithTag("admin_report_card_rep_2").assertIsDisplayed()

        // Scroll back to filter row and filter to Open only
        composeRule.onNodeWithTag("admin_reports_list")
            .performScrollToNode(hasTestTag("admin_reports_filter_row"))
        composeRule.onNodeWithTag("admin_reports_filter_open").performClick()
        composeRule.onNodeWithTag("admin_report_card_rep_1").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_report_card_rep_2").assertDoesNotExist()

        // Search filters down further
        composeRule.onNodeWithTag("admin_reports_search_input").performTextInput("reel_901")
        composeRule.onNodeWithTag("admin_report_card_rep_1").assertIsDisplayed()

        // Resolve report with optional audit note
        composeRule.onNodeWithTag("admin_reports_list")
            .performScrollToNode(hasTestTag("admin_report_card_rep_1"))
        composeRule.onNodeWithTag("admin_report_resolve_btn_rep_1").performClick()
        composeRule.onNodeWithTag("admin_report_note_input").performTextInput("Verified violation")
        composeRule.onNodeWithTag("admin_report_confirm_action_button").performClick()

        assertEquals("rep_1", updatedId)
        assertEquals(ModerationReport.STATUS_RESOLVED, updatedStatus)
        assertEquals("Verified violation", updatedNote)
    }

    @Test
    fun reportsTab_showsUnauthorizedAndEmptyStatesHonestly() {
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                AdminPanelScreen(
                    uiState = AdminPanelUiState.Success(AdminPanelSnapshot(isAuthorized = false)),
                    reportsUiState = AdminReportsUiState.Unauthorized,
                    languageCode = AppLanguagePreferences.LANG_EN,
                    initialTab = 1
                )
            }
        }
        composeRule.onNodeWithTag("admin_reports_unauthorized").assertIsDisplayed()
    }

    @Test
    fun reportsTab_emptyStateShownWhenNoReports() {
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                AdminPanelScreen(
                    uiState = AdminPanelUiState.Success(AdminPanelSnapshot(isAuthorized = true)),
                    reportsUiState = AdminReportsUiState.Success(emptyList()),
                    languageCode = AppLanguagePreferences.LANG_EN,
                    initialTab = 1
                )
            }
        }
        composeRule.onNodeWithTag("admin_reports_empty").assertIsDisplayed()
    }

    @Test
    fun appLanguagePreferences_andProvideAppLanguage_switchBetweenEnglishAndHindi() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        AppLanguagePreferences.setLanguageCode(context, AppLanguagePreferences.LANG_EN)
        assertEquals(AppLanguagePreferences.LANG_EN, AppLanguagePreferences.getLanguageCode(context))

        val toggled = AppLanguagePreferences.toggle(context)
        assertEquals(AppLanguagePreferences.LANG_HI, toggled)
        assertEquals(AppLanguagePreferences.LANG_HI, AppLanguagePreferences.getLanguageCode(context))

        composeRule.setContent {
            ProvideAppLanguage(languageCode = AppLanguagePreferences.LANG_HI) {
                Text(
                    text = stringResource(R.string.admin_panel_tab_reports),
                    modifier = Modifier.testTag("localized_reports_label")
                )
            }
        }
        composeRule.onNodeWithText("रिपोर्ट्स").assertIsDisplayed()
    }
}
