package com.example.ui.screens

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.model.Story
import com.example.data.model.SuggestedUser
import com.example.data.model.UserProfile
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.NavigationTab
import com.example.ui.viewmodel.NotificationSyncState
import com.example.ui.viewmodel.ProfileSyncState

@Composable
internal fun MainTabScreenContent(
    currentTab: NavigationTab,
    posts: List<Post>,
    stories: List<Story>,
    reels: List<Reel>,
    suggestedUsers: List<SuggestedUser>,
    userProfile: UserProfile,
    searchQuery: String,
    filteredPosts: List<Post>,
    savedPosts: List<Post>,
    isReelsFeedActive: Boolean,
    viewModel: InstagramViewModel
) {
    val isRefreshingFeed by viewModel.isRefreshingFeed.collectAsStateWithLifecycle()
    val feedSyncState by viewModel.feedSyncState.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val activities by viewModel.activities.collectAsStateWithLifecycle()
    val blockedUsernames by viewModel.blockedUsernames.collectAsStateWithLifecycle()
    val highlights by viewModel.highlights.collectAsStateWithLifecycle()
    val archivedStories by viewModel.archivedStories.collectAsStateWithLifecycle()
    val searchedUsers by viewModel.searchedUsers.collectAsStateWithLifecycle()
    val isSearchingFirestore by viewModel.isSearchingFirestore.collectAsStateWithLifecycle()
    val followingUsers by viewModel.followingUsers.collectAsStateWithLifecycle()
    val followSyncState by viewModel.followSyncState.collectAsStateWithLifecycle()
    val blockedUserRecords by viewModel.blockedUserRecords.collectAsStateWithLifecycle()
    val blockSyncState by viewModel.blockSyncState.collectAsStateWithLifecycle()
    val currentAuthUserId by viewModel.currentAuthUserId.collectAsStateWithLifecycle()
    val storiesSyncState by viewModel.storiesSyncState.collectAsStateWithLifecycle()
    val likesSyncState by viewModel.likesSyncState.collectAsStateWithLifecycle()
    val profileSyncState by viewModel.profileSyncState.collectAsStateWithLifecycle()
    val currentUserFirestorePosts by viewModel.currentUserFirestorePosts.collectAsStateWithLifecycle()
    val isLoadingProfilePosts by viewModel.isLoadingProfilePosts.collectAsStateWithLifecycle()
    val unreadMessagesCount by viewModel.unreadMessagesCount.collectAsStateWithLifecycle()
    val hashtagSearchState by viewModel.hashtagSearchState.collectAsStateWithLifecycle()
    val activeHashtag by viewModel.activeHashtag.collectAsStateWithLifecycle()
    val trendingHashtags by viewModel.trendingHashtags.collectAsStateWithLifecycle()
    val activeLiveStreams by viewModel.liveController.activeLiveStreams.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val handleReportPost: (Post, String) -> Unit = { post, reason ->
        viewModel.reportContent(
            targetType = "post",
            targetId = post.id,
            targetUsername = post.authorName,
            reason = reason
        ) { result ->
            result.onSuccess {
                Toast.makeText(
                    context,
                    "Report submitted for review.",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.message ?: "Could not submit report. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val saveableStateHolder = rememberSaveableStateHolder()
    val activeDestination = if (currentTab == NavigationTab.CREATE) NavigationTab.HOME else currentTab

    saveableStateHolder.SaveableStateProvider(key = activeDestination) {
        when (activeDestination) {
            NavigationTab.HOME, NavigationTab.CREATE -> {
                HomeScreen(
                    posts = posts,
                    stories = stories,
                    suggestedUsers = suggestedUsers,
                    currentUserProfile = userProfile,
                    onStoryClick = { viewModel.openStory(it) },
                    onToggleLike = { viewModel.toggleLike(it) },
                    onDoubleTapLike = { viewModel.doubleTapLike(it) },
                    onToggleSave = { viewModel.toggleSave(it) },
                    onAddComment = { postId, comment -> viewModel.addComment(postId, comment) },
                    onOpenComments = { viewModel.openComments(it) },
                    onToggleFollowSuggested = { viewModel.toggleFollowSuggested(it) },
                    onViewProfile = { viewModel.selectTab(NavigationTab.PROFILE) },
                    isRefreshing = isRefreshingFeed,
                    onRefresh = { viewModel.refreshFeed() },
                    onBlockUser = { viewModel.blockUser(it) },
                    onAuthorClick = { viewModel.openUserProfile(it) },
                    onOpenDiscoverPeople = { viewModel.openDiscoverPeople() },
                    onAddStoryClick = { viewModel.openStoryCamera() },
                    onMessageAuthor = { viewModel.openChatWithUser(it) },
                    storiesSyncState = storiesSyncState,
                    onRefreshStories = { viewModel.refreshFollowedStories() },
                    likesSyncState = likesSyncState,
                    onRetryLikesSync = { viewModel.refreshPostLikesSync() },
                    onSendPostToDm = { viewModel.openSendPostToDm(it) },
                    onOpenPostInsights = { viewModel.openPostInsights(it) },
                    onRecordProfileVisitFromPost = { postId, authorUsername ->
                        viewModel.recordProfileVisitFromPost(postId, authorUsername)
                    },
                    feedSyncState = feedSyncState,
                    onDismissFeedSyncStatus = { viewModel.dismissFeedSyncStatus() },
                    onPickPhotoStory = { photoUrl -> viewModel.openStoryCameraWithPhoto(photoUrl) },
                    onReportPost = handleReportPost,
                    activeLiveStreams = activeLiveStreams,
                    onGoLiveClick = { viewModel.liveController.openGoLive() },
                    onWatchLiveClick = { stream -> viewModel.liveController.watchLiveStream(stream) }
                )
            }
            NavigationTab.SEARCH -> {
                SearchScreen(
                    searchQuery = searchQuery,
                    onSearchQueryChanged = { viewModel.onSearchQueryChanged(it) },
                    filteredPosts = filteredPosts,
                    allPosts = posts,
                    currentUserAvatar = userProfile.avatarUrl,
                    onToggleLike = { viewModel.toggleLike(it) },
                    onDoubleTapLike = { viewModel.doubleTapLike(it) },
                    onToggleSave = { viewModel.toggleSave(it) },
                    onAddComment = { postId, comment -> viewModel.addComment(postId, comment) },
                    onOpenComments = { viewModel.openComments(it) },
                    onBlockUser = { viewModel.blockUser(it) },
                    onAuthorClick = { viewModel.openUserProfile(it) },
                    onOpenDiscoverPeople = { viewModel.openDiscoverPeople() },
                    firestoreUsers = searchedUsers,
                    isSearchingUsers = isSearchingFirestore,
                    onToggleFollowUser = { viewModel.toggleFollowUser(it) },
                    onMessageUser = { viewModel.startConversationWithFirestoreUser(it) },
                    unreadMessagesCount = unreadMessagesCount,
                    onOpenMessages = { viewModel.openMessages() },
                    onSendPostToDm = { viewModel.openSendPostToDm(it) },
                    hashtagSearchState = hashtagSearchState,
                    activeHashtag = activeHashtag,
                    trendingHashtags = trendingHashtags,
                    onSelectHashtag = { viewModel.selectHashtag(it) },
                    onClearHashtag = { viewModel.clearHashtagSearch() },
                    onRetryHashtagSearch = { viewModel.retryHashtagSearch() },
                    onOpenPostInsights = { viewModel.openPostInsights(it) },
                    onRecordProfileVisitFromPost = { postId, authorUsername ->
                        viewModel.recordProfileVisitFromPost(postId, authorUsername)
                    },
                    onReportPost = handleReportPost
                )
            }
            NavigationTab.REELS -> {
                ReelsScreen(
                    reels = reels,
                    onToggleLike = { viewModel.toggleReelLike(it) },
                    onDoubleTapLike = { viewModel.doubleTapReelLike(it) },
                    onToggleFollow = { viewModel.toggleReelFollow(it) },
                    onOpenComments = { viewModel.openReelComments(it) },
                    onRecordReelClick = { viewModel.openRecordReel() },
                    isFeedActive = isReelsFeedActive,
                    onAuthorClick = { viewModel.openUserProfile(it) },
                    onBlockUser = { viewModel.blockUser(it) },
                    onToggleSave = { viewModel.toggleReelSave(it) },
                    onShareReel = { reel ->
                        viewModel.openSendPostToDm(
                            Post(
                                id = reel.id,
                                authorName = reel.authorUsername,
                                authorAvatarUrl = reel.authorAvatarUrl,
                                imageUrl = reel.videoThumbnailUrl.ifBlank { reel.effectiveVideoUrl() },
                                likesCount = reel.likesCount,
                                isLiked = reel.isLiked,
                                isSaved = reel.isSaved,
                                caption = reel.caption,
                                comments = reel.comments,
                                timeAgo = "Just now",
                                mediaType = "video",
                                videoUrl = reel.effectiveVideoUrl()
                            )
                        )
                    },
                    onReportReel = { reel, reason ->
                        viewModel.reportContent(
                            targetType = "reel",
                            targetId = reel.id,
                            targetUsername = reel.authorUsername,
                            reason = reason
                        ) { result ->
                            result.onSuccess {
                                Toast.makeText(
                                    context,
                                    "Reel report submitted for review.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Could not submit report. Please try again.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                )
            }
            NavigationTab.ACTIVITY -> {
                val activityContext = LocalContext.current
                val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
                val notifSyncState by viewModel.notificationSyncState.collectAsStateWithLifecycle()
                ActivityScreen(
                    activities = activities,
                    onToggleFollow = { viewModel.toggleFollowActivity(it) },
                    onOpenPushNotificationSettings = { viewModel.openPushSettings() },
                    unreadCount = unreadCount,
                    notificationSyncState = notifSyncState,
                    onMarkAllRead = { viewModel.markAllNotificationsRead() },
                    onActivityClick = { viewModel.handleActivityClick(it) },
                    onRefresh = { viewModel.refreshNotificationsSync(activityContext, forceTokenRefresh = false) },
                    onGoogleAuthSuccess = { viewModel.refreshNotificationsSync(activityContext, forceTokenRefresh = false) },
                    isRefreshing = notifSyncState is NotificationSyncState.Syncing
                )
            }
            NavigationTab.PROFILE -> {
                val profileContext = LocalContext.current
                val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
                val notifSyncState by viewModel.notificationSyncState.collectAsStateWithLifecycle()
                ProfileScreen(
                    userProfile = userProfile,
                    allPosts = posts,
                    savedPosts = savedPosts,
                    onToggleLike = { viewModel.toggleLike(it) },
                    onDoubleTapLike = { viewModel.doubleTapLike(it) },
                    onToggleSave = { viewModel.toggleSave(it) },
                    onAddComment = { postId, comment -> viewModel.addComment(postId, comment) },
                    onOpenComments = { viewModel.openComments(it) },
                    onEditProfileClick = { viewModel.openEditProfile() },
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { viewModel.openThemeSettings() },
                    onOpenArchive = { viewModel.openArchive() },
                    blockedUsernames = blockedUsernames,
                    blockedUserRecords = blockedUserRecords,
                    blockSyncState = blockSyncState,
                    onBlockUser = { viewModel.blockUser(it) },
                    onUnblockUser = { viewModel.unblockUser(it) },
                    highlights = highlights,
                    archivedStories = archivedStories,
                    onHighlightClick = { viewModel.openHighlight(it) },
                    onCreateHighlight = { title, cover, storiesList ->
                        viewModel.createHighlight(title, cover, storiesList)
                    },
                    onDeleteHighlight = { viewModel.deleteHighlight(it) },
                    onOpenPushNotificationSettings = { viewModel.openPushSettings() },
                    onOpenTimeSpent = { viewModel.openTimeSpent() },
                    onOpenDiscoverPeople = { viewModel.openDiscoverPeople() },
                    followingUsers = followingUsers,
                    followSyncState = followSyncState,
                    isCloudSignedIn = currentAuthUserId != null,
                    onToggleFollowUser = { viewModel.toggleFollowUser(it) },
                    onUserClick = { viewModel.openUserProfile(it) },
                    onGoogleAuthSuccess = {
                        viewModel.refreshFollowSync()
                        viewModel.refreshBlockSync()
                        viewModel.refreshProfileSync()
                        viewModel.refreshNotificationsSync(profileContext, forceTokenRefresh = false)
                    },
                    unreadMessagesCount = unreadMessagesCount,
                    onOpenMessages = { viewModel.openMessages() },
                    onOpenAccountSettings = { viewModel.openAccountSettings() },
                    onOpenBlockedAccounts = { viewModel.openBlockedAccounts() },
                    onSendPostToDm = { viewModel.openSendPostToDm(it) },
                    firestoreUserPosts = currentUserFirestorePosts,
                    profileSyncState = profileSyncState,
                    onRefreshProfile = { viewModel.refreshProfileSync() },
                    isRefreshingProfile = profileSyncState is ProfileSyncState.Syncing,
                    isLoadingPosts = isLoadingProfilePosts,
                    onCreatePost = { viewModel.openCreatePost() },
                    activities = activities,
                    unreadActivityCount = unreadCount,
                    notificationSyncState = notifSyncState,
                    onToggleActivityFollow = { viewModel.toggleFollowActivity(it) },
                    onMarkAllActivitiesRead = { viewModel.markAllNotificationsRead() },
                    onActivityClick = { viewModel.handleActivityClick(it) },
                    onRefreshActivities = { viewModel.refreshNotificationsSync(profileContext, forceTokenRefresh = false) },
                    onOpenPostInsights = { viewModel.openPostInsights(it) },
                    onOpenProfileAnalytics = { viewModel.openProfileAnalytics() },
                    onOpenCreatorRewards = { viewModel.openCreatorRewards() },
                    onReportPost = handleReportPost
                )
            }
        }
    }
}
