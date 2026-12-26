package com.example.ui.components

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firestore.FirestoreUser
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.BlockedAccountsDialog
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CreatorRewardsScreen
import com.example.ui.screens.DirectMessagesScreen
import com.example.ui.screens.EditProfileSheet
import com.example.ui.screens.LiveBroadcastScreen
import com.example.ui.screens.LiveViewerScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ProfileAnalyticsScreen
import com.example.ui.screens.SendPostToDmDialog
import com.example.ui.viewmodel.InstagramViewModel

@Composable
internal fun MainSocialAndSettingsOverlays(
    viewModel: InstagramViewModel,
    onLogOutClick: (() -> Unit)?
) {
    val context = LocalContext.current
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val currentAuthUserId by viewModel.currentAuthUserId.collectAsStateWithLifecycle()
    val isEditProfileOpen by viewModel.isEditProfileOpen.collectAsStateWithLifecycle()
    val isArchiveOpen by viewModel.isArchiveOpen.collectAsStateWithLifecycle()
    val archivedStories by viewModel.archivedStories.collectAsStateWithLifecycle()
    val isMessagesOpen by viewModel.isMessagesOpen.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val blockedUsernames by viewModel.blockedUsernames.collectAsStateWithLifecycle()
    val viewingUserProfile by viewModel.viewingUserProfile.collectAsStateWithLifecycle()
    val isPushSettingsOpen by viewModel.isPushSettingsOpen.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val useDynamicColor by viewModel.useDynamicColor.collectAsStateWithLifecycle()
    val isThemeSettingsOpen by viewModel.isThemeSettingsOpen.collectAsStateWithLifecycle()
    val isTimeSpentOpen by viewModel.isTimeSpentOpen.collectAsStateWithLifecycle()
    val isDiscoverPeopleOpen by viewModel.isDiscoverPeopleOpen.collectAsStateWithLifecycle()
    val recommendations by viewModel.recommendations.collectAsStateWithLifecycle()
    val followSyncState by viewModel.followSyncState.collectAsStateWithLifecycle()
    val viewedUserProfileData by viewModel.viewedUserProfileData.collectAsStateWithLifecycle()
    val unreadMessagesCount by viewModel.unreadMessagesCount.collectAsStateWithLifecycle()
    val messagesSyncState by viewModel.messagesSyncState.collectAsStateWithLifecycle()
    val messageSendError by viewModel.messageSendError.collectAsStateWithLifecycle()
    val searchedUsers by viewModel.searchedUsers.collectAsStateWithLifecycle()
    val followingUsers by viewModel.followingUsers.collectAsStateWithLifecycle()
    val notificationSyncState by viewModel.notificationSyncState.collectAsStateWithLifecycle()
    val notificationPreferences by viewModel.notificationPreferences.collectAsStateWithLifecycle()
    val isAccountSettingsOpen by viewModel.isAccountSettingsOpen.collectAsStateWithLifecycle()
    val isBlockedAccountsOpen by viewModel.isBlockedAccountsOpen.collectAsStateWithLifecycle()
    val postToShareViaDm by viewModel.postToShareViaDm.collectAsStateWithLifecycle()
    val selectedPostForInsights by viewModel.selectedPostForInsights.collectAsStateWithLifecycle()
    val postInsightsData by viewModel.postInsightsData.collectAsStateWithLifecycle()
    val selectedPostInsightsRange by viewModel.selectedPostInsightsRange.collectAsStateWithLifecycle()
    val isBlockedByViewedUser by viewModel.isBlockedByViewedUser.collectAsStateWithLifecycle()
    val viewedUserRemotePosts by viewModel.viewedUserRemotePosts.collectAsStateWithLifecycle()
    val blockSyncState by viewModel.blockSyncState.collectAsStateWithLifecycle()
    val blockedUserRecords by viewModel.blockedUserRecords.collectAsStateWithLifecycle()
    val isCreatorRewardsOpen by viewModel.isCreatorRewardsOpen.collectAsStateWithLifecycle()
    val isProfileAnalyticsOpen by viewModel.isProfileAnalyticsOpen.collectAsStateWithLifecycle()
    val selectedAnalyticsRange by viewModel.selectedAnalyticsRange.collectAsStateWithLifecycle()
    val profileAnalyticsSnapshot by viewModel.profileAnalyticsSnapshot.collectAsStateWithLifecycle()
    val creatorRewardsUiState by viewModel.creatorRewardsUiState.collectAsStateWithLifecycle()
    val requestingRewardReelId by viewModel.requestingRewardReelId.collectAsStateWithLifecycle()
    val isProcessingRewardAction by viewModel.isProcessingRewardAction.collectAsStateWithLifecycle()
    val creatorRewardsActionMessage by viewModel.creatorRewardsActionMessage.collectAsStateWithLifecycle()
    val isAdminPanelOpen by viewModel.isAdminPanelOpen.collectAsStateWithLifecycle()
    val adminPanelUiState by viewModel.adminPanelUiState.collectAsStateWithLifecycle()
    val adminReportsUiState by viewModel.adminReportsUiState.collectAsStateWithLifecycle()
    val isProcessingAdminAction by viewModel.isProcessingAdminAction.collectAsStateWithLifecycle()
    val adminPanelActionMessage by viewModel.adminPanelActionMessage.collectAsStateWithLifecycle()
    val appLanguageCode by viewModel.appLanguageCode.collectAsStateWithLifecycle()
    val isPrivacyPolicyOpen by viewModel.isPrivacyPolicyOpen.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val accountDeletionError by viewModel.accountDeletionError.collectAsStateWithLifecycle()
    val liveController = viewModel.liveController
    val isLiveBroadcastOpen by liveController.isLiveBroadcastOpen.collectAsStateWithLifecycle()
    val currentBroadcastStream by liveController.currentBroadcastStream.collectAsStateWithLifecycle()
    val broadcastSummary by liveController.broadcastSummary.collectAsStateWithLifecycle()
    val activeLiveToWatch by liveController.activeLiveToWatch.collectAsStateWithLifecycle()
    val currentLiveComments by liveController.currentLiveComments.collectAsStateWithLifecycle()
    val currentLiveViewers by liveController.currentLiveViewers.collectAsStateWithLifecycle()
    val liveViewerCount by liveController.liveViewerCount.collectAsStateWithLifecycle()
    val liveConnectionState by liveController.liveConnectionState.collectAsStateWithLifecycle()
    val isLiveMicMuted by liveController.isMicMuted.collectAsStateWithLifecycle()
    val isLiveCameraEnabled by liveController.isCameraEnabled.collectAsStateWithLifecycle()
    val isLiveFrontCamera by liveController.isFrontCamera.collectAsStateWithLifecycle()
    val liveErrorMessage by liveController.errorMessage.collectAsStateWithLifecycle()
    val activeGiftBanner by liveController.activeGiftBanner.collectAsStateWithLifecycle()
    val currentLiveGifts by liveController.currentLiveGifts.collectAsStateWithLifecycle()
    val mutedLiveUserIds by liveController.mutedUserIds.collectAsStateWithLifecycle()
    val isCurrentUserMutedInLive by liveController.isCurrentUserMuted.collectAsStateWithLifecycle()

    if (isEditProfileOpen) {
        EditProfileSheet(
            userProfile = userProfile,
            onDismiss = { viewModel.closeEditProfile() },
            onSaveProfile = { displayName, bio -> viewModel.saveProfile(displayName, bio) },
            onSaveProfileWithAvatar = { displayName, bio, avatarUrl ->
                viewModel.saveProfile(displayName, bio, avatarUrl)
            }
        )
    }

    if (isArchiveOpen) {
        ArchiveScreen(
            archivedStories = archivedStories,
            userProfile = userProfile,
            onBack = { viewModel.closeArchive() },
            onReshareStory = { story -> viewModel.reshareArchivedStory(story) },
            onShareAsPost = { story -> viewModel.shareArchivedStoryAsPost(story) }
        )
    }

    val dmFriendCandidates = (
        conversations.map { conv ->
            FirestoreUser(
                id = conv.participantId,
                username = conv.participantUsername,
                displayName = conv.participantName,
                avatarUrl = conv.participantAvatarUrl,
                e2eePublicKey = conv.peerPublicKey
            )
        } + followingUsers + searchedUsers
        ).distinctBy { it.username.lowercase() }

    if (isMessagesOpen) {
        val activeConv = activeConversation
        if (activeConv != null) {
            ChatScreen(
                conversation = activeConv,
                onBack = { viewModel.closeChat() },
                onSendMessage = { text -> viewModel.sendDirectMessage(activeConv.id, text) },
                isBlocked = viewModel.isUserBlocked(activeConv.participantUsername),
                onBlockUser = { viewModel.blockUser(it) },
                onUnblockUser = { viewModel.unblockUser(it) },
                messagesSyncState = messagesSyncState,
                sendError = messageSendError,
                onDismissError = { viewModel.dismissMessageSendError() },
                ownKeyFingerprint = viewModel.getOwnPublicKeyFingerprint(),
                onVerifySafetyKey = { verified ->
                    viewModel.verifyConversationSafetyKey(activeConv.id, verified)
                },
                onDeleteMessage = { messageId ->
                    viewModel.deleteDirectMessage(activeConv.id, messageId)
                },
                onRotateEncryptionKey = { viewModel.rotateOwnEncryptionKey(activeConv.id) },
                onRefreshSync = { viewModel.refreshMessagesSync() },
                onGoogleAuthSuccess = {
                    viewModel.refreshMessagesSync()
                    viewModel.refreshFollowSync()
                    viewModel.refreshBlockSync()
                    viewModel.refreshPostLikesSync()
                },
                onBeforeSignOut = { viewModel.prepareForSignOut() },
                shareablePosts = posts,
                onSharePostInChat = { post, note ->
                    viewModel.sendPostInConversation(activeConv.id, post, note)
                    Toast.makeText(context, "Shared post in chat", Toast.LENGTH_SHORT).show()
                },
                onToggleLike = { postId -> viewModel.toggleLike(postId) },
                onToggleSave = { postId -> viewModel.toggleSave(postId) },
                onOpenComments = { post -> viewModel.openComments(post) },
                onForwardPost = { post -> viewModel.openSendPostToDm(post) },
                onAuthorClick = { author ->
                    viewModel.closeMessages()
                    viewModel.openUserProfile(author)
                },
                onToggleReaction = { messageId, emoji ->
                    viewModel.toggleMessageReaction(activeConv.id, messageId, emoji)
                },
                currentUserReactionKey = currentAuthUserId ?: userProfile.username,
                currentUserAvatar = userProfile.avatarUrl
            )
        } else {
            DirectMessagesScreen(
                currentUsername = userProfile.username,
                conversations = conversations,
                onBack = { viewModel.closeMessages() },
                onConversationClick = { conv -> viewModel.openChat(conv) },
                blockedUsernames = blockedUsernames,
                onBlockUser = { viewModel.blockUser(it) },
                onUnblockUser = { viewModel.unblockUser(it) },
                blockedUserRecords = blockedUserRecords,
                blockSyncState = blockSyncState,
                isCloudSignedIn = currentAuthUserId != null,
                onNewChatClick = { target -> viewModel.openChatWithUser(target) },
                messagesSyncState = messagesSyncState,
                availableUsers = dmFriendCandidates,
                onSearchUsers = { query -> viewModel.searchFirestoreUsers(query) },
                onStartConversationUser = { user -> viewModel.startConversationWithFirestoreUser(user) },
                onRefreshSync = { viewModel.refreshMessagesSync() },
                onGoogleAuthSuccess = {
                    viewModel.refreshMessagesSync()
                    viewModel.refreshFollowSync()
                    viewModel.refreshBlockSync()
                    viewModel.refreshPostLikesSync()
                },
                onBeforeSignOut = { viewModel.prepareForSignOut() }
            )
        }
    }

    viewingUserProfile?.let { username ->
        val mergedUserPosts = (viewedUserRemotePosts + posts).distinctBy { it.id }
        OtherUserProfileDialog(
            username = username,
            posts = mergedUserPosts,
            isBlocked = viewModel.isUserBlocked(username),
            isBlockedByTarget = isBlockedByViewedUser,
            onBlockUser = { viewModel.blockUser(it) },
            onUnblockUser = { viewModel.unblockUser(it) },
            onDismiss = { viewModel.closeUserProfile() },
            onMessageClick = { target -> viewModel.openChatWithUser(target) },
            profileData = viewedUserProfileData,
            isFollowing = viewedUserProfileData?.isFollowing ?: viewModel.isFollowingUsername(username),
            isCloudSignedIn = currentAuthUserId != null,
            followSyncState = followSyncState,
            blockSyncState = blockSyncState,
            onToggleFollow = { viewModel.toggleFollowByUsername(username, viewedUserProfileData) },
            onGoogleAuthSuccess = {
                viewModel.refreshFollowSync()
                viewModel.refreshBlockSync()
                viewModel.refreshPostLikesSync()
            }
        )
    }

    if (isPushSettingsOpen) {
        PushNotificationSettingsSheet(
            onDismiss = { viewModel.closePushSettings() },
            preferences = notificationPreferences,
            notificationSyncState = notificationSyncState,
            isCloudSignedIn = currentAuthUserId != null,
            onTogglePreference = { type, enabled ->
                viewModel.setNotificationCategoryEnabled(context, type, enabled)
            },
            onSendTestAlert = { type -> viewModel.triggerTestPushAlert(context, type) },
            onRefreshToken = { forceRefresh ->
                viewModel.refreshNotificationsSync(context, forceTokenRefresh = forceRefresh)
            },
            onGoogleAuthSuccess = {
                viewModel.refreshNotificationsSync(context, forceTokenRefresh = false)
            }
        )
    }

    if (isThemeSettingsOpen) {
        ThemeSettingsDialog(
            themeMode = themeMode,
            onThemeModeChange = { viewModel.setThemeMode(it) },
            useDynamicColor = useDynamicColor,
            onDynamicColorToggle = { viewModel.setUseDynamicColor(it) },
            onDismiss = { viewModel.closeThemeSettings() }
        )
    }

    if (isTimeSpentOpen) {
        TimeSpentDashboardDialog(onDismiss = { viewModel.closeTimeSpent() })
    }

    if (isDiscoverPeopleOpen) {
        DiscoverPeopleSheet(
            recommendations = recommendations,
            onToggleFollow = { viewModel.toggleFollowRecommendation(it) },
            onAuthorClick = {
                viewModel.closeDiscoverPeople()
                viewModel.openUserProfile(it)
            },
            onDismiss = { viewModel.closeDiscoverPeople() }
        )
    }

    if (isAccountSettingsOpen) {
        AccountSettingsSheet(
            userProfile = userProfile,
            ownKeyFingerprint = viewModel.getOwnPublicKeyFingerprint(),
            blockedCount = blockedUsernames.size,
            archivedStoriesCount = archivedStories.size,
            unreadMessagesCount = unreadMessagesCount,
            themeMode = themeMode,
            useDynamicColor = useDynamicColor,
            notificationPreferences = notificationPreferences,
            onDismiss = { viewModel.closeAccountSettings() },
            onOpenEditProfile = { viewModel.openEditProfile() },
            onOpenMessages = { viewModel.openMessages() },
            onOpenBlockedAccounts = { viewModel.openBlockedAccounts() },
            onOpenPushNotifications = { viewModel.openPushSettings() },
            onOpenThemeSettings = { viewModel.openThemeSettings() },
            onOpenTimeSpent = { viewModel.openTimeSpent() },
            onOpenArchive = { viewModel.openArchive() },
            onOpenDiscoverPeople = { viewModel.openDiscoverPeople() },
            onOpenProfileAnalytics = { viewModel.openProfileAnalytics() },
            onOpenCreatorRewards = { viewModel.openCreatorRewards() },
            onOpenAdminPanel = { viewModel.openAdminPanel() },
            onOpenPrivacyPolicy = { viewModel.openPrivacyPolicy() },
            languageCode = appLanguageCode,
            onToggleLanguage = { viewModel.toggleAppLanguage() },
            isDeletingAccount = isDeletingAccount,
            accountDeletionError = accountDeletionError,
            onDismissDeletionError = { viewModel.dismissAccountDeletionError() },
            onDeleteAccount = {
                viewModel.deleteAccount {
                    Toast.makeText(context, "Account deleted.", Toast.LENGTH_SHORT).show()
                    onLogOutClick?.invoke()
                }
            },
            onGoogleAuthSuccess = {
                viewModel.refreshFollowSync()
                viewModel.refreshBlockSync()
                viewModel.refreshMessagesSync()
                viewModel.refreshNotificationsSync(context, forceTokenRefresh = false)
                viewModel.refreshPostLikesSync()
                liveController.startObservingActiveStreams()
            },
            onGoogleSignOut = {
                viewModel.refreshFollowSync()
                viewModel.refreshBlockSync()
                viewModel.refreshMessagesSync()
                viewModel.refreshPostLikesSync()
            },
            onLogOutClick = onLogOutClick
        )
    }

    if (isBlockedAccountsOpen) {
        BlockedAccountsDialog(
            blockedUsernames = blockedUsernames,
            blockedUserRecords = blockedUserRecords,
            blockSyncState = blockSyncState,
            isCloudSignedIn = currentAuthUserId != null,
            onBlockUser = { viewModel.blockUser(it) },
            onUnblockUser = { viewModel.unblockUser(it) },
            onGoogleAuthSuccess = {
                viewModel.refreshFollowSync()
                viewModel.refreshBlockSync()
                viewModel.refreshPostLikesSync()
            },
            onDismiss = { viewModel.closeBlockedAccounts() }
        )
    }

    postToShareViaDm?.let { postToSend ->
        SendPostToDmDialog(
            post = postToSend,
            currentUsername = userProfile.username,
            availableUsers = dmFriendCandidates,
            blockedUsernames = blockedUsernames,
            onSearchUsers = { query -> viewModel.searchFirestoreUsers(query) },
            onSendToUser = { recipient, note ->
                viewModel.sendPostViaDirectMessage(postToSend, recipient, note)
                Toast.makeText(context, "Sent post to @${recipient.username}", Toast.LENGTH_SHORT).show()
            },
            onShareExternally = { p -> sharePost(context, p) },
            onDismiss = { viewModel.closeSendPostToDm() }
        )
    }

    val activeInsightsPost = selectedPostForInsights
    val activeInsightsData = postInsightsData
    if (activeInsightsPost != null && activeInsightsData != null) {
        PostStatisticsSheet(
            post = activeInsightsPost,
            insights = activeInsightsData,
            selectedRange = selectedPostInsightsRange,
            onSelectRange = { viewModel.selectPostInsightsRange(it) },
            onDismiss = { viewModel.closePostInsights() }
        )
    }

    if (isProfileAnalyticsOpen) {
        ProfileAnalyticsScreen(
            snapshot = profileAnalyticsSnapshot,
            selectedRange = selectedAnalyticsRange,
            onSelectRange = { viewModel.selectAnalyticsRange(it) },
            onOpenPostInsights = { post -> viewModel.openPostInsights(post) },
            onOpenCreatorRewards = {
                viewModel.closeProfileAnalytics()
                viewModel.openCreatorRewards()
            },
            onBack = { viewModel.closeProfileAnalytics() },
            languageCode = appLanguageCode,
            onToggleLanguage = { viewModel.toggleAppLanguage() }
        )
    }

    if (isCreatorRewardsOpen) {
        CreatorRewardsScreen(
            uiState = creatorRewardsUiState,
            requestingReelId = requestingRewardReelId,
            isProcessingAction = isProcessingRewardAction,
            actionMessage = creatorRewardsActionMessage,
            onDismissActionMessage = { viewModel.dismissCreatorRewardsMessage() },
            onRefresh = { viewModel.refreshCreatorRewards() },
            onRequestReward = { reelId -> viewModel.requestMilestoneReward(reelId) },
            onRequestWithdrawal = { amountPaise, method, dest ->
                viewModel.requestRewardWithdrawal(amountPaise, method, dest)
            },
            onApproveReward = { reelId -> viewModel.approveCreatorRewardRequest(reelId) },
            onRejectReward = { reelId, reason -> viewModel.rejectCreatorRewardRequest(reelId, reason) },
            onReviewWithdrawal = { wdId, approve, reason ->
                viewModel.reviewWithdrawalRequest(wdId, approve, reason)
            },
            onBack = { viewModel.closeCreatorRewards() },
            onRecordReelClick = {
                viewModel.closeCreatorRewards()
                viewModel.openRecordReel()
            },
            languageCode = appLanguageCode,
            onToggleLanguage = { viewModel.toggleAppLanguage() }
        )
    }

    if (isAdminPanelOpen) {
        AdminPanelScreen(
            uiState = adminPanelUiState,
            reportsUiState = adminReportsUiState,
            isProcessingAction = isProcessingAdminAction,
            actionMessage = adminPanelActionMessage,
            onDismissActionMessage = { viewModel.dismissAdminPanelMessage() },
            onRefresh = { viewModel.refreshAdminPanel() },
            onRefreshReports = { viewModel.refreshAdminReports() },
            onApproveRequest = { reelId -> viewModel.approveRewardFromAdminPanel(reelId) },
            onRejectRequest = { reelId, reason -> viewModel.rejectRewardFromAdminPanel(reelId, reason) },
            onUpdateReportStatus = { reportId, status, note ->
                viewModel.updateReportStatusFromAdminPanel(reportId, status, note)
            },
            onBack = { viewModel.closeAdminPanel() },
            languageCode = appLanguageCode,
            onToggleLanguage = { viewModel.toggleAppLanguage() }
        )
    }

    if (isPrivacyPolicyOpen) {
        PrivacyPolicyScreen(
            onBack = { viewModel.closePrivacyPolicy() }
        )
    }

    if (isLiveBroadcastOpen) {
        LiveBroadcastScreen(
            activeStream = currentBroadcastStream,
            comments = currentLiveComments,
            viewers = currentLiveViewers,
            viewerCount = liveViewerCount,
            connectionState = liveConnectionState,
            summary = broadcastSummary,
            isCloudSignedIn = currentAuthUserId != null,
            isMicMuted = isLiveMicMuted,
            isCameraEnabled = isLiveCameraEnabled,
            isFrontCamera = isLiveFrontCamera,
            errorMessage = liveErrorMessage,
            onStartPreview = { liveController.startPreview() },
            onAttachLocalRenderer = { renderer -> liveController.attachLocalRenderer(renderer) },
            onStartBroadcast = { title -> liveController.startLiveBroadcast(title) },
            onEndBroadcast = { liveController.endLiveBroadcast() },
            onSendComment = { text -> liveController.sendComment(text) },
            onToggleMic = { liveController.toggleMic() },
            onToggleCamera = { liveController.toggleCamera() },
            onSwitchCamera = { liveController.switchCamera() },
            onDismissError = { liveController.dismissError() },
            onClose = { liveController.closeGoLive() },
            activeGiftBanner = activeGiftBanner,
            gifts = currentLiveGifts,
            mutedUserIds = mutedLiveUserIds,
            onPinComment = { comment -> liveController.pinComment(comment) },
            onUnpinComment = { liveController.unpinComment() },
            onDeleteComment = { commentId -> liveController.deleteComment(commentId) },
            onToggleMuteViewer = { uid, username -> liveController.toggleMuteViewer(uid, username) },
            onBlockViewer = { uid, username ->
                viewModel.blockUser(username)
                liveController.removeBlockedViewer(uid, username)
            }
        )
    }

    val watchStream = activeLiveToWatch
    if (watchStream != null) {
        LiveViewerScreen(
            stream = watchStream,
            comments = currentLiveComments,
            viewers = currentLiveViewers,
            viewerCount = liveViewerCount,
            connectionState = liveConnectionState,
            errorMessage = liveErrorMessage,
            onAttachRemoteRenderer = { renderer -> liveController.attachRemoteRenderer(renderer) },
            onSendComment = { text -> liveController.sendComment(text) },
            onSendHeart = { liveController.sendHeartReaction() },
            onClose = { liveController.leaveLiveStream() },
            activeGiftBanner = activeGiftBanner,
            gifts = currentLiveGifts,
            isCurrentUserMuted = isCurrentUserMutedInLive,
            onSendEmojiReaction = { emoji -> liveController.sendEmojiReaction(emoji) },
            onSendGift = { gift, quantity, note, resolvedName ->
                liveController.sendVirtualGift(gift, quantity, note, resolvedName)
            }
        )
    }
}
