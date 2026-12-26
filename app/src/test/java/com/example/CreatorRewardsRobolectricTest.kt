package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.model.Reel
import com.example.data.model.UserProfile
import com.example.data.rewards.AdminPanelSnapshot
import com.example.data.rewards.CreatorDashboardMetrics
import com.example.data.rewards.CreatorReelMilestone
import com.example.data.rewards.CreatorReward
import com.example.data.rewards.CreatorRewardRequest
import com.example.data.rewards.CreatorRewardsRepository
import com.example.data.rewards.CreatorRewardsSnapshot
import com.example.data.rewards.CreatorWalletSummary
import com.example.data.rewards.RewardPoolState
import com.example.data.rewards.RewardTransaction
import com.example.data.rewards.WithdrawalRequest
import com.example.notification.NotificationPreferences
import com.example.ui.components.AccountSettingsSheet
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AdminPanelUiState
import com.example.ui.screens.CreatorRewardsScreen
import com.example.ui.screens.CreatorRewardsUiState
import com.example.ui.screens.ProfileScreen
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
class CreatorRewardsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repositoryCalculatesDashboardMetricsAndFormatsRupees() {
        val rewards = listOf(
            CreatorReward(reelId = "r1", amountPaise = 200_000L, status = "available"),
            CreatorReward(reelId = "r2", amountPaise = 200_000L, status = "paid")
        )
        val requests = listOf(
            CreatorRewardRequest(
                reelId = "r3",
                creatorUid = "u1",
                rewardPaise = 200_000L,
                status = CreatorReelMilestone.STATUS_PENDING_REVIEW
            )
        )
        val reels = listOf(
            CreatorReelMilestone(
                reelId = "r1",
                caption = "First reel",
                totalViews = 1_500_000L,
                eligibleViews = 1_200_000L,
                rewardStatus = CreatorReelMilestone.STATUS_APPROVED
            ),
            CreatorReelMilestone(
                reelId = "r3",
                caption = "Pending reel",
                totalViews = 1_100_000L,
                eligibleViews = 1_010_000L,
                rewardStatus = CreatorReelMilestone.STATUS_PENDING_REVIEW
            )
        )
        val wallet = CreatorWalletSummary(
            availablePaise = 200_000L,
            pendingWithdrawalPaise = 50_000L,
            paidTotalPaise = 200_000L,
            lifetimeEarnedPaise = 400_000L
        )

        val metrics = CreatorRewardsRepository.computeDashboardMetrics(reels, rewards, requests, wallet)
        assertEquals(2_600_000L, metrics.totalReelViews)
        assertEquals(2_210_000L, metrics.totalEligibleViews)
        assertEquals(200_000L, metrics.availableEarningsPaise)
        assertEquals(250_000L, metrics.pendingRewardsPaise)
        assertEquals(200_000L, metrics.paidRewardsPaise)
        assertEquals("₹2000.00", CreatorRewardsRepository.formatAmount(metrics.availableEarningsPaise))
    }

    @Test
    fun repositoryNeverFabricatesViewsForLocalReels() {
        val repo = CreatorRewardsRepository(
            authProvider = { null },
            dbProvider = { null },
            functionsProvider = { null }
        )

        val cloudReels = listOf(
            CreatorReelMilestone(
                reelId = "reel_eligible",
                caption = "1M views dance clip",
                totalViews = 1_400_000L,
                eligibleViews = 1_150_000L,
                rewardStatus = CreatorReelMilestone.STATUS_NONE
            ),
            CreatorReelMilestone(
                reelId = "reel_pending",
                caption = "Pending review reel",
                totalViews = 1_100_000L,
                eligibleViews = 1_020_000L,
                rewardStatus = CreatorReelMilestone.STATUS_NONE
            )
        )
        val requests = listOf(
            CreatorRewardRequest(
                reelId = "reel_pending",
                creatorUid = "u1",
                rewardPaise = 200_000L,
                status = CreatorReelMilestone.STATUS_PENDING_REVIEW
            )
        )
        val localReels = listOf(
            Reel(
                id = "reel_local_only",
                authorUsername = "your_username",
                authorAvatarUrl = "",
                videoThumbnailUrl = "",
                caption = "Draft local reel",
                audioTitle = "Original",
                likesCount = 12,
                commentsCount = 1
            )
        )

        val merged = repo.mergeMilestoneReels(
            cloudReels = cloudReels,
            requests = requests,
            rewards = emptyList(),
            localReels = localReels,
            currentUsername = "your_username"
        )

        val eligible = merged.first { it.reelId == "reel_eligible" }
        val pending = merged.first { it.reelId == "reel_pending" }
        val local = merged.first { it.reelId == "reel_local_only" }

        assertTrue(eligible.canRequestReward)
        assertFalse(pending.canRequestReward)
        assertEquals(0L, local.eligibleViews)
        assertEquals(0L, local.totalViews)
        assertFalse(local.isCloudBacked)
        assertFalse(local.canRequestReward)
    }

    @Test
    fun creatorDashboardWalletAndHindiToggleWorkEndToEnd() {
        var requestedReelId: String? = null
        var submittedWithdrawal: Triple<Long, String, String>? = null
        var backClicked = false

        val snapshot = CreatorRewardsSnapshot(
            metrics = CreatorDashboardMetrics(
                totalReelViews = 2_400_000L,
                totalEligibleViews = 2_300_000L,
                availableEarningsPaise = 200_000L,
                pendingRewardsPaise = 200_000L,
                paidRewardsPaise = 200_000L
            ),
            wallet = CreatorWalletSummary(
                availablePaise = 200_000L,
                pendingWithdrawalPaise = 0L,
                paidTotalPaise = 200_000L,
                lifetimeEarnedPaise = 400_000L
            ),
            rewards = listOf(
                CreatorReward(reelId = "reel_paid_1", amountPaise = 200_000L, status = "paid")
            ),
            requests = listOf(
                CreatorRewardRequest(
                    reelId = "reel_pending_1",
                    creatorUid = "u1",
                    rewardPaise = 200_000L,
                    status = CreatorReelMilestone.STATUS_PENDING_REVIEW
                )
            ),
            creatorReels = listOf(
                CreatorReelMilestone(
                    reelId = "reel_1m",
                    caption = "Himalayan sunrise timelapse",
                    totalViews = 1_300_000L,
                    eligibleViews = 1_250_000L,
                    rewardStatus = CreatorReelMilestone.STATUS_NONE
                ),
                CreatorReelMilestone(
                    reelId = "reel_pending_1",
                    caption = "Street food tour",
                    totalViews = 1_100_000L,
                    eligibleViews = 1_050_000L,
                    rewardStatus = CreatorReelMilestone.STATUS_PENDING_REVIEW
                )
            ),
            isAdmin = false
        )

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                CreatorRewardsScreen(
                    uiState = CreatorRewardsUiState.Success(snapshot),
                    onRequestReward = { requestedReelId = it },
                    onRequestWithdrawal = { amt, method, dest ->
                        submittedWithdrawal = Triple(amt, method, dest)
                    },
                    onBack = { backClicked = true },
                    payoutsEnabled = true
                )
            }
        }

        // Dashboard KPIs and milestone request
        composeRule.onNodeWithTag("creator_rewards_tab_admin").assertDoesNotExist()
        composeRule.onNodeWithTag("kpi_total_reel_views").assertTextContains("2.40M")
        composeRule.onNodeWithTag("kpi_eligible_views").assertTextContains("2.30M")
        composeRule.onNodeWithTag("kpi_available_earnings").assertTextContains("₹2000.00")
        composeRule.onNodeWithTag("creator_rewards_list")
            .performScrollToNode(hasTestTag("request_reward_button_reel_1m"))
        composeRule.onNodeWithTag("request_reward_button_reel_1m").performClick()
        assertEquals("reel_1m", requestedReelId)

        // Toggle Hindi & back to English
        composeRule.onNodeWithTag("creator_rewards_lang_toggle").performClick()
        composeRule.onNodeWithTag("creator_rewards_tab_dashboard").assertTextContains("डैशबोर्ड")
        composeRule.onNodeWithTag("creator_rewards_lang_toggle").performClick()
        composeRule.onNodeWithTag("creator_rewards_tab_dashboard").assertTextContains("Dashboard")

        // Switch to Wallet tab and submit Withdrawal Request
        composeRule.onNodeWithTag("creator_rewards_tab_wallet").performClick()
        composeRule.onNodeWithTag("wallet_available_balance").assertTextContains("₹2000.00")
        composeRule.onNodeWithTag("wallet_request_withdrawal_button").performClick()
        composeRule.onNodeWithTag("withdraw_destination_input").performTextInput("creator@upi")
        composeRule.onNodeWithTag("withdraw_submit_button").performClick()
        assertEquals(Triple(200_000L, "UPI", "creator@upi"), submittedWithdrawal)

        composeRule.onNodeWithTag("creator_rewards_back_button").performClick()
        assertTrue(backClicked)
    }

    @Test
    fun adminPanelDisplaysPoolApprovesRejectsAndShowsTransactions() {
        var approvedReelId: String? = null
        var rejectedPair: Pair<String, String>? = null
        var reviewedWithdrawal: Triple<String, Boolean, String>? = null

        val adminSnapshot = CreatorRewardsSnapshot(
            isAdmin = true,
            adminPool = RewardPoolState(
                availablePaise = 1_000_000L,
                reservedPaise = 200_000L,
                totalDisbursedPaise = 400_000L
            ),
            adminRequests = listOf(
                CreatorRewardRequest(
                    reelId = "reel_req_1",
                    creatorUid = "creator_1",
                    rewardPaise = 200_000L,
                    status = CreatorReelMilestone.STATUS_PENDING_REVIEW,
                    eligibleViewsAtRequest = 1_080_000L
                ),
                CreatorRewardRequest(
                    reelId = "reel_req_2",
                    creatorUid = "creator_2",
                    rewardPaise = 200_000L,
                    status = CreatorReelMilestone.STATUS_PENDING_REVIEW,
                    eligibleViewsAtRequest = 1_020_000L
                )
            ),
            adminWithdrawals = listOf(
                WithdrawalRequest(
                    id = "wd_1",
                    creatorUid = "creator_1",
                    amountPaise = 200_000L,
                    payoutMethod = "UPI",
                    payoutDestination = "creator1@upi",
                    status = WithdrawalRequest.STATUS_PENDING_APPROVAL
                )
            ),
            adminTransactions = listOf(
                RewardTransaction(
                    id = "tx_1",
                    type = "milestone_reserved",
                    creatorUid = "creator_1",
                    reelId = "reel_req_1",
                    amountPaise = 200_000L,
                    actorUid = "creator_1",
                    note = "Milestone review requested"
                )
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                CreatorRewardsScreen(
                    uiState = CreatorRewardsUiState.Success(adminSnapshot),
                    onApproveReward = { approvedReelId = it },
                    onRejectReward = { id, reason -> rejectedPair = id to reason },
                    onReviewWithdrawal = { id, approve, reason ->
                        reviewedWithdrawal = Triple(id, approve, reason)
                    },
                    payoutsEnabled = true
                )
            }
        }

        composeRule.onNodeWithTag("creator_rewards_tab_admin").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("admin_pool_available").assertTextContains("₹10000.00")
        composeRule.onNodeWithTag("admin_pool_reserved").assertTextContains("₹2000.00")

        composeRule.onNodeWithTag("creator_rewards_admin_list")
            .performScrollToNode(hasTestTag("admin_approve_reward_reel_req_1"))
        composeRule.onNodeWithTag("admin_approve_reward_reel_req_1").performClick()
        composeRule.onNodeWithTag("admin_panel_approve_confirm_button").performClick()
        assertEquals("reel_req_1", approvedReelId)

        composeRule.onNodeWithTag("creator_rewards_admin_list")
            .performScrollToNode(hasTestTag("admin_reject_reward_reel_req_2"))
        composeRule.onNodeWithTag("admin_reject_reward_reel_req_2").performClick()
        composeRule.onNodeWithTag("admin_reject_reason_input").performTextInput("Bot traffic")
        composeRule.onNodeWithTag("admin_reject_confirm_button").performClick()
        assertEquals("reel_req_2" to "Bot traffic", rejectedPair)

        composeRule.onNodeWithTag("creator_rewards_admin_list")
            .performScrollToNode(hasTestTag("admin_approve_withdrawal_wd_1"))
        composeRule.onNodeWithTag("admin_approve_withdrawal_wd_1").performClick()
        assertEquals(Triple("wd_1", true, ""), reviewedWithdrawal)

        composeRule.onNodeWithTag("creator_rewards_admin_list")
            .performScrollToNode(hasTestTag("admin_tx_item_tx_1"))
        composeRule.onNodeWithTag("admin_tx_item_tx_1").assertIsDisplayed()
    }

    @Test
    fun creatorRewardsErrorStateTriggersRetry() {
        var retried = false
        composeRule.setContent {
            MyApplicationTheme {
                CreatorRewardsScreen(
                    uiState = CreatorRewardsUiState.Error("Please login first"),
                    onRefresh = { retried = true }
                )
            }
        }

        composeRule.onNodeWithTag("creator_rewards_error").assertIsDisplayed()
        composeRule.onNodeWithText("Please login first").assertIsDisplayed()
        composeRule.onNodeWithTag("creator_rewards_retry_button").performClick()
        assertTrue(retried)
    }

    @Test
    fun profileAndAccountSettingsTriggerCreatorRewardsNavigation() {
        var openedFromProfile = false
        composeRule.setContent {
            MyApplicationTheme {
                ProfileScreen(
                    userProfile = UserProfile(),
                    allPosts = emptyList(),
                    savedPosts = emptyList(),
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    onOpenCreatorRewards = { openedFromProfile = true }
                )
            }
        }

        composeRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_quick_tools_row"))
        composeRule.onNodeWithTag("profile_quick_tools_row")
            .performScrollToNode(hasTestTag("profile_creator_rewards_button"))
        composeRule.onNodeWithTag("profile_creator_rewards_button").performClick()
        assertTrue(openedFromProfile)
    }

    @Test
    fun accountSettingsSheetCreatorRewardsRowOpensRewards() {
        var openedFromSettings = false
        composeRule.setContent {
            MyApplicationTheme {
                AccountSettingsSheet(
                    userProfile = UserProfile(),
                    ownKeyFingerprint = "ABCD-1234",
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
                    onOpenCreatorRewards = { openedFromSettings = true }
                )
            }
        }

        composeRule.onNodeWithTag("account_settings_creator_rewards_row")
            .performScrollTo()
            .performClick()
        assertTrue(openedFromSettings)
    }

    @Test
    fun accountSettingsSheetAdminPanelRowOpensAdminPanel() {
        var openedAdmin = false
        composeRule.setContent {
            MyApplicationTheme {
                AccountSettingsSheet(
                    userProfile = UserProfile(),
                    ownKeyFingerprint = "ABCD-1234",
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
                    onOpenAdminPanel = { openedAdmin = true }
                )
            }
        }

        composeRule.onNodeWithTag("account_settings_admin_panel_row")
            .performScrollTo()
            .performClick()
        assertTrue(openedAdmin)
    }

    @Test
    fun standaloneAdminPanelSupportsFilterSearchConfirmApprovePresetRejectAndHindi() {
        var approvedReelId: String? = null
        var rejectedPair: Pair<String, String>? = null

        val snapshot = AdminPanelSnapshot(
            isAuthorized = true,
            pool = RewardPoolState(
                availablePaise = 0L,
                reservedPaise = 0L,
                totalDisbursedPaise = 0L
            ),
            requests = listOf(
                CreatorRewardRequest(
                    reelId = "reel_alpha",
                    creatorUid = "creator_a",
                    rewardPaise = 200_000L,
                    status = CreatorReelMilestone.STATUS_PENDING_REVIEW,
                    eligibleViewsAtRequest = 1_120_000L
                ),
                CreatorRewardRequest(
                    reelId = "reel_beta",
                    creatorUid = "creator_b",
                    rewardPaise = 200_000L,
                    status = CreatorReelMilestone.STATUS_PENDING_REVIEW,
                    eligibleViewsAtRequest = 1_040_000L
                ),
                CreatorRewardRequest(
                    reelId = "reel_done",
                    creatorUid = "creator_c",
                    rewardPaise = 200_000L,
                    status = CreatorReelMilestone.STATUS_APPROVED,
                    eligibleViewsAtRequest = 1_500_000L
                )
            )
        )

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                AdminPanelScreen(
                    uiState = AdminPanelUiState.Success(snapshot),
                    onApproveRequest = { approvedReelId = it },
                    onRejectRequest = { id, reason -> rejectedPair = id to reason },
                    payoutsEnabled = true
                )
            }
        }

        // Unfunded pool shows clear setup guidance card
        composeRule.onNodeWithTag("admin_panel_pool_setup_guidance").assertIsDisplayed()

        // Search filters down to reel_alpha
        composeRule.onNodeWithTag("admin_panel_requests_list")
            .performScrollToNode(hasTestTag("admin_panel_search_input"))
        composeRule.onNodeWithTag("admin_panel_search_input").performTextInput("alpha")
        composeRule.onNodeWithTag("admin_panel_requests_list")
            .performScrollToNode(hasTestTag("admin_panel_approve_btn_reel_alpha"))
        composeRule.onNodeWithTag("admin_panel_request_card_reel_beta").assertDoesNotExist()

        // Approve opens confirmation dialog first
        composeRule.onNodeWithTag("admin_panel_approve_btn_reel_alpha").performClick()
        composeRule.onNodeWithTag("admin_panel_approve_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_panel_approve_confirm_button").performClick()
        assertEquals("reel_alpha", approvedReelId)

        // Clear search and filter Pending -> reject reel_beta using preset chip
        composeRule.onNodeWithTag("admin_panel_requests_list")
            .performScrollToNode(hasTestTag("admin_panel_search_clear_button"))
        composeRule.onNodeWithTag("admin_panel_search_clear_button").performClick()
        composeRule.onNodeWithTag("admin_panel_requests_list")
            .performScrollToNode(hasTestTag("admin_panel_filter_row"))
        composeRule.onNodeWithTag("admin_panel_filter_row")
            .performScrollToNode(hasTestTag("admin_panel_filter_pending"))
        composeRule.onNodeWithTag("admin_panel_filter_pending").performClick()
        composeRule.onNodeWithTag("admin_panel_requests_list")
            .performScrollToNode(hasTestTag("admin_panel_reject_btn_reel_beta"))
        composeRule.onNodeWithTag("admin_panel_reject_btn_reel_beta").performClick()
        composeRule.onNodeWithTag("admin_panel_reject_preset_0").performClick()
        composeRule.onNodeWithTag("admin_panel_reject_confirm_button").performClick()
        assertEquals("reel_beta" to "Suspicious or non-genuine views", rejectedPair)

        // Toggle Hindi localization
        composeRule.onNodeWithTag("admin_panel_lang_toggle").performClick()
        composeRule.onNodeWithText("एडमिन पैनल").assertIsDisplayed()
    }

    @Test
    fun standaloneAdminPanelBlocksUnauthorizedUsersWithSetupGuidance() {
        var backPressed = false
        composeRule.setContent {
            MyApplicationTheme {
                AdminPanelScreen(
                    uiState = AdminPanelUiState.Success(AdminPanelSnapshot(isAuthorized = false)),
                    onBack = { backPressed = true }
                )
            }
        }

        composeRule.onNodeWithTag("admin_panel_unauthorized").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_panel_unauthorized_setup_guidance").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_panel_unauthorized_back_button").performClick()
        assertTrue(backPressed)
    }

    @Test
    fun releaseCandidateKeepsRewardsAndPayoutsDisabledByDefault() {
        assertFalse(BuildConfig.CREATOR_REWARDS_PAYOUTS_ENABLED)

        val repo = CreatorRewardsRepository(
            authProvider = { null },
            dbProvider = { null },
            functionsProvider = { null }
        )
        runBlocking {
            assertTrue(repo.requestReward("reel_1m").isFailure)
            assertTrue(repo.requestWithdrawal(200_000L, "UPI", "creator@upi").isFailure)
            assertTrue(repo.approveRewardRequest("reel_1m").isFailure)
            assertTrue(repo.rejectRewardRequest("reel_1m", "test").isFailure)
            assertTrue(repo.reviewWithdrawalRequest("wd_1", true, "").isFailure)
        }

        val snapshot = CreatorRewardsSnapshot(
            wallet = CreatorWalletSummary(availablePaise = 200_000L),
            creatorReels = listOf(
                CreatorReelMilestone(
                    reelId = "reel_ready",
                    caption = "Eligible reel",
                    totalViews = 1_200_000L,
                    eligibleViews = 1_100_000L,
                    rewardStatus = CreatorReelMilestone.STATUS_NONE
                )
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                CreatorRewardsScreen(
                    uiState = CreatorRewardsUiState.Success(snapshot)
                )
            }
        }

        composeRule.onNodeWithTag("creator_rewards_dashboard_disabled_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("creator_rewards_list")
            .performScrollToNode(hasTestTag("request_reward_button_reel_ready"))
        composeRule.onNodeWithTag("request_reward_button_reel_ready").assertIsNotEnabled()

        composeRule.onNodeWithTag("creator_rewards_tab_wallet").performClick()
        composeRule.onNodeWithTag("creator_rewards_wallet_disabled_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("creator_rewards_wallet_list")
            .performScrollToNode(hasTestTag("wallet_request_withdrawal_button"))
        composeRule.onNodeWithTag("wallet_request_withdrawal_button").assertIsNotEnabled()
    }
}
