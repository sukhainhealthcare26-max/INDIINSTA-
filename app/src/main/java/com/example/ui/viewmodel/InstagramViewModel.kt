package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.example.InstagramApplication
import com.example.crypto.EndToEndEncryptionManager
import com.example.data.firestore.AccountDeletionResult
import com.example.data.firestore.AdminReportsResult
import com.example.data.firestore.BlockedUserRecord
import com.example.data.firestore.FirestoreBlockService
import com.example.data.firestore.FirestoreCommentService
import com.example.data.firestore.FirestoreDirectMessageService
import com.example.data.firestore.FirestoreModerationService
import com.example.data.preferences.AppLanguagePreferences
import com.example.data.firestore.FirestoreHashtagPost
import com.example.data.firestore.FirestoreHashtagService
import com.example.data.firestore.FirestoreNotification
import com.example.data.firestore.FirestoreNotificationService
import com.example.data.firestore.FirestorePostLikeService
import com.example.data.firestore.FirestoreStory
import com.example.data.firestore.FirestoreStoryService
import com.google.firebase.auth.FirebaseAuth
import com.example.data.firestore.FirestoreUser
import com.example.data.firestore.FirestoreUserService
import com.example.data.model.ActivityItem
import com.example.data.model.ActivityType
import com.example.data.model.computeActivitySection
import com.example.data.model.ArchivedStory
import com.example.data.model.AudioTrack
import com.example.data.model.Comment
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Post
import com.example.data.model.PostInsightsData
import com.example.data.model.PostStatsRange
import com.example.data.model.ProfileAnalyticsSnapshot
import com.example.data.model.Reel
import com.example.data.model.ReelAudioSelection
import com.example.data.model.SharedPostAttachment
import com.example.data.model.SharedPostMessageCodec
import com.example.data.model.Story
import com.example.data.model.StoryHighlight
import com.example.data.model.StoryReaction
import com.example.data.model.SuggestedUser
import com.example.data.model.UserProfile
import com.example.data.recommendation.RecommendationEngine
import com.example.data.recommendation.RecommendedUser
import com.example.data.repository.InstagramRepository
import com.example.data.repository.ProfileAnalyticsCalculator
import com.example.data.rewards.CreatorRewardsRepository
import com.example.notification.FcmNotificationEvent
import com.example.notification.NotificationHelper
import com.example.notification.NotificationPreferences
import com.example.ui.screens.AdminPanelUiState
import com.example.ui.screens.AdminReportsUiState
import com.example.ui.screens.CreatorRewardsUiState
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import java.util.UUID

enum class NavigationTab {
    HOME,
    SEARCH,
    REELS,
    CREATE,
    ACTIVITY,
    PROFILE
}

sealed interface CommentsSyncState {
    data object LocalOnly : CommentsSyncState
    data object Syncing : CommentsSyncState
    data object Synced : CommentsSyncState
    data object AuthRequired : CommentsSyncState
    data class Error(val message: String) : CommentsSyncState
}

sealed interface StoriesSyncState {
    data object LocalOnly : StoriesSyncState
    data object Syncing : StoriesSyncState
    data object Synced : StoriesSyncState
    data object AuthRequired : StoriesSyncState
    data class Error(val message: String) : StoriesSyncState
}

sealed interface StoryReactionSyncState {
    data object Idle : StoryReactionSyncState
    data object Syncing : StoryReactionSyncState
    data object Synced : StoryReactionSyncState
    data object AuthRequired : StoryReactionSyncState
    data class Error(val message: String) : StoryReactionSyncState
}

sealed interface FollowSyncState {
    data object LocalOnly : FollowSyncState
    data object Syncing : FollowSyncState
    data object Synced : FollowSyncState
    data object AuthRequired : FollowSyncState
    data class Error(val message: String) : FollowSyncState
}

sealed interface NotificationSyncState {
    data object LocalOnly : NotificationSyncState
    data object Syncing : NotificationSyncState
    data object Synced : NotificationSyncState
    data object AuthRequired : NotificationSyncState
    data class Error(val message: String) : NotificationSyncState
}

sealed interface BlockSyncState {
    data object LocalOnly : BlockSyncState
    data object Syncing : BlockSyncState
    data object Synced : BlockSyncState
    data object AuthRequired : BlockSyncState
    data class Error(val message: String) : BlockSyncState
}

sealed interface MessagesSyncState {
    data object LocalOnly : MessagesSyncState
    data object Syncing : MessagesSyncState
    data object Synced : MessagesSyncState
    data object AuthRequired : MessagesSyncState
    data class Error(val message: String) : MessagesSyncState
}

sealed interface LikesSyncState {
    data object LocalOnly : LikesSyncState
    data object Syncing : LikesSyncState
    data object Synced : LikesSyncState
    data object AuthRequired : LikesSyncState
    data class Error(val message: String) : LikesSyncState
}

sealed interface FeedSyncState {
    data object Idle : FeedSyncState
    data object Refreshing : FeedSyncState
    data class Synced(val syncedPostsCount: Int, val timestampLabel: String = "Just now") : FeedSyncState
    data class Error(val message: String) : FeedSyncState
}

sealed interface ProfileSyncState {
    data object LocalOnly : ProfileSyncState
    data object Syncing : ProfileSyncState
    data object Synced : ProfileSyncState
    data object AuthRequired : ProfileSyncState
    data class Error(val message: String) : ProfileSyncState
}

sealed interface HashtagSearchState {
    data object Idle : HashtagSearchState
    data class Loading(val hashtag: String) : HashtagSearchState
    data class Results(
        val hashtag: String,
        val posts: List<Post>,
        val sourceLabel: String = "Local"
    ) : HashtagSearchState
    data class Error(val hashtag: String, val message: String) : HashtagSearchState
}

class InstagramViewModel(
    private val repository: InstagramRepository = InstagramRepository()
) : ViewModel() {

    val blockedUsernames: StateFlow<Set<String>> = repository.blockedUsernames
    val posts: StateFlow<List<Post>> = repository.posts
    val stories: StateFlow<List<Story>> = repository.stories
    val reels: StateFlow<List<Reel>> = repository.reels
    val suggested: StateFlow<List<SuggestedUser>> = repository.suggested
    val userProfile: StateFlow<UserProfile> = repository.userProfile
    val conversations: StateFlow<List<Conversation>> = repository.conversations

    val unreadMessagesCount: StateFlow<Int> = repository.conversations
        .map { list -> list.sumOf { it.unreadCount } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _messagesSyncState = MutableStateFlow<MessagesSyncState>(MessagesSyncState.LocalOnly)
    val messagesSyncState: StateFlow<MessagesSyncState> = _messagesSyncState.asStateFlow()

    private val _messageSendError = MutableStateFlow<String?>(null)
    val messageSendError: StateFlow<String?> = _messageSendError.asStateFlow()

    private val _activeConversation = MutableStateFlow<Conversation?>(null)
    val activeConversation: StateFlow<Conversation?> = _activeConversation.asStateFlow()

    private val _isMessagesOpen = MutableStateFlow(false)
    val isMessagesOpen: StateFlow<Boolean> = _isMessagesOpen.asStateFlow()

    private val _currentTab = MutableStateFlow(NavigationTab.HOME)
    val currentTab: StateFlow<NavigationTab> = _currentTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeHashtag = MutableStateFlow<String?>(null)
    val activeHashtag: StateFlow<String?> = _activeHashtag.asStateFlow()

    private val _hashtagSearchState = MutableStateFlow<HashtagSearchState>(HashtagSearchState.Idle)
    val hashtagSearchState: StateFlow<HashtagSearchState> = _hashtagSearchState.asStateFlow()

    private val _remoteTrendingHashtags = MutableStateFlow<List<Pair<String, Int>>>(emptyList())

    val trendingHashtags: StateFlow<List<Pair<String, Int>>> = combine(
        posts,
        _remoteTrendingHashtags,
        blockedUsernames
    ) { localPosts, remoteCounts, blocked ->
        val blockedLower = blocked.map { it.lowercase() }.toSet()
        val aggregated = linkedMapOf<String, Int>()
        for ((tag, count) in remoteCounts) {
            val clean = Post.normalizeHashtag(tag)
            if (clean.isNotEmpty()) {
                aggregated[clean] = maxOf(aggregated[clean] ?: 0, count)
            }
        }
        for (post in localPosts) {
            if (blockedLower.contains(post.authorName.lowercase())) continue
            for (tag in post.effectiveHashtags().distinct()) {
                aggregated[tag] = (aggregated[tag] ?: 0) + 1
            }
        }
        aggregated.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(12)
            .map { it.key to it.value }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    private val _selectedStory = MutableStateFlow<Story?>(null)
    val selectedStory: StateFlow<Story?> = _selectedStory.asStateFlow()

    private val _commentingPost = MutableStateFlow<Post?>(null)
    val commentingPost: StateFlow<Post?> = _commentingPost.asStateFlow()

    private val _postToShareViaDm = MutableStateFlow<Post?>(null)
    val postToShareViaDm: StateFlow<Post?> = _postToShareViaDm.asStateFlow()

    private val _selectedPostForInsightsFallback = MutableStateFlow<Post?>(null)
    private val _selectedPostForInsightsId = MutableStateFlow<String?>(null)

    private val _selectedPostInsightsRange = MutableStateFlow(PostStatsRange.SEVEN_DAYS)
    val selectedPostInsightsRange: StateFlow<PostStatsRange> = _selectedPostInsightsRange.asStateFlow()

    private val _commentsSyncState = MutableStateFlow<CommentsSyncState>(CommentsSyncState.LocalOnly)
    val commentsSyncState: StateFlow<CommentsSyncState> = _commentsSyncState.asStateFlow()

    private val _reelCommentsSyncState = MutableStateFlow<CommentsSyncState>(CommentsSyncState.LocalOnly)
    val reelCommentsSyncState: StateFlow<CommentsSyncState> = _reelCommentsSyncState.asStateFlow()

    private val _storiesSyncState = MutableStateFlow<StoriesSyncState>(StoriesSyncState.LocalOnly)
    val storiesSyncState: StateFlow<StoriesSyncState> = _storiesSyncState.asStateFlow()

    val storyReactionsByStoryId: StateFlow<Map<String, List<StoryReaction>>> = repository.storyReactionsByStoryId

    private val _storyReactionSyncState = MutableStateFlow<StoryReactionSyncState>(StoryReactionSyncState.Idle)
    val storyReactionSyncState: StateFlow<StoryReactionSyncState> = _storyReactionSyncState.asStateFlow()

    private val _followSyncState = MutableStateFlow<FollowSyncState>(FollowSyncState.LocalOnly)
    val followSyncState: StateFlow<FollowSyncState> = _followSyncState.asStateFlow()

    private val _blockSyncState = MutableStateFlow<BlockSyncState>(BlockSyncState.LocalOnly)
    val blockSyncState: StateFlow<BlockSyncState> = _blockSyncState.asStateFlow()

    private val _likesSyncState = MutableStateFlow<LikesSyncState>(LikesSyncState.LocalOnly)
    val likesSyncState: StateFlow<LikesSyncState> = _likesSyncState.asStateFlow()

    private val _profileSyncState = MutableStateFlow<ProfileSyncState>(ProfileSyncState.LocalOnly)
    val profileSyncState: StateFlow<ProfileSyncState> = _profileSyncState.asStateFlow()

    private val _currentUserFirestorePosts = MutableStateFlow<List<Post>>(emptyList())
    val currentUserFirestorePosts: StateFlow<List<Post>> = _currentUserFirestorePosts.asStateFlow()

    private val _isLoadingProfilePosts = MutableStateFlow(false)
    val isLoadingProfilePosts: StateFlow<Boolean> = _isLoadingProfilePosts.asStateFlow()

    val selectedPostForInsights: StateFlow<Post?> = combine(
        _selectedPostForInsightsId,
        _selectedPostForInsightsFallback,
        posts,
        currentUserFirestorePosts
    ) { targetId, fallbackPost, localPosts, remoteOwnPosts ->
        if (targetId == null) {
            null
        } else {
            localPosts.firstOrNull { it.id == targetId }
                ?: remoteOwnPosts.firstOrNull { it.id == targetId }
                ?: fallbackPost?.takeIf { it.id == targetId }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val postInsightsData: StateFlow<PostInsightsData?> = combine(
        selectedPostForInsights,
        _selectedPostInsightsRange,
        repository.postProfileVisits,
        repository.postImpressionDeltas
    ) { post, range, _, _ ->
        post?.let { repository.computePostInsights(it, range) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _blockedUserRecords = MutableStateFlow<List<BlockedUserRecord>>(emptyList())
    val blockedUserRecords: StateFlow<List<BlockedUserRecord>> = _blockedUserRecords.asStateFlow()

    private val _followedUsernames = MutableStateFlow<Set<String>>(setOf("sarah", "alex", "mia"))
    val followedUsernames: StateFlow<Set<String>> = _followedUsernames.asStateFlow()

    private val _followingUsers = MutableStateFlow<List<FirestoreUser>>(emptyList())
    val followingUsers: StateFlow<List<FirestoreUser>> = _followingUsers.asStateFlow()

    private val _currentAuthUserId = MutableStateFlow<String?>(
        runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
    )
    val currentAuthUserId: StateFlow<String?> = _currentAuthUserId.asStateFlow()

    private fun filterFollowedStories(
        activeStories: List<Story>,
        followedNames: Set<String>,
        followedProfiles: List<FirestoreUser>,
        blocked: Set<String>,
        currentUid: String?
    ): List<Story> {
        val blockedLower = blocked.map { it.lowercase() }.toSet()
        val followedLower = followedNames.map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        val followedIds = followedProfiles.map { it.id }.filter { it.isNotBlank() }.toSet()
        val now = System.currentTimeMillis()
        return activeStories
            .filter { !it.isExpired(now) }
            .filterNot { blockedLower.contains(it.username.trim().lowercase()) }
            .filter { story ->
                story.isOwnStory ||
                    (!currentUid.isNullOrBlank() && story.userId == currentUid) ||
                    (story.userId.isNotBlank() && followedIds.contains(story.userId)) ||
                    followedLower.contains(story.username.trim().lowercase())
            }
    }

    val followedStories: StateFlow<List<Story>> = combine(
        stories,
        followedUsernames,
        followingUsers,
        blockedUsernames,
        currentAuthUserId
    ) { activeStories, followedNames, followedProfiles, blocked, currentUid ->
        filterFollowedStories(activeStories, followedNames, followedProfiles, blocked, currentUid)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = filterFollowedStories(
            activeStories = repository.stories.value,
            followedNames = _followedUsernames.value,
            followedProfiles = _followingUsers.value,
            blocked = repository.blockedUsernames.value,
            currentUid = _currentAuthUserId.value
        )
    )

    private val _commentingReel = MutableStateFlow<Reel?>(null)
    val commentingReel: StateFlow<Reel?> = _commentingReel.asStateFlow()

    private val _isCreatePostOpen = MutableStateFlow(false)
    val isCreatePostOpen: StateFlow<Boolean> = _isCreatePostOpen.asStateFlow()

    private val _pendingPostImageUri = MutableStateFlow<String?>(null)
    val pendingPostImageUri: StateFlow<String?> = _pendingPostImageUri.asStateFlow()

    private val _isEditProfileOpen = MutableStateFlow(false)
    val isEditProfileOpen: StateFlow<Boolean> = _isEditProfileOpen.asStateFlow()

    val archivedStories: StateFlow<List<ArchivedStory>> = repository.archivedStories

    val highlights: StateFlow<List<StoryHighlight>> = repository.highlights

    private val _selectedHighlight = MutableStateFlow<StoryHighlight?>(null)
    val selectedHighlight: StateFlow<StoryHighlight?> = _selectedHighlight.asStateFlow()

    private val _isArchiveOpen = MutableStateFlow(false)
    val isArchiveOpen: StateFlow<Boolean> = _isArchiveOpen.asStateFlow()

    val activities: StateFlow<List<ActivityItem>> = repository.activities

    val unreadNotificationCount: StateFlow<Int> = repository.activities
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _notificationSyncState = MutableStateFlow<NotificationSyncState>(NotificationSyncState.LocalOnly)
    val notificationSyncState: StateFlow<NotificationSyncState> = _notificationSyncState.asStateFlow()

    private val _activeInAppNotification = MutableStateFlow<FcmNotificationEvent?>(null)
    val activeInAppNotification: StateFlow<FcmNotificationEvent?> = _activeInAppNotification.asStateFlow()

    private val _notificationPreferences = MutableStateFlow(
        runCatching { NotificationHelper.getPreferences(InstagramApplication.instance) }
            .getOrDefault(NotificationPreferences())
    )
    val notificationPreferences: StateFlow<NotificationPreferences> = _notificationPreferences.asStateFlow()

    private val _isRecordingReelOpen = MutableStateFlow(false)
    val isRecordingReelOpen: StateFlow<Boolean> = _isRecordingReelOpen.asStateFlow()

    val trendingAudioTracks: StateFlow<List<AudioTrack>> = repository.trendingAudioTracks
    val localAudioTracks: StateFlow<List<AudioTrack>> = repository.localAudioTracks

    private val _selectedReelAudio = MutableStateFlow<ReelAudioSelection?>(null)
    val selectedReelAudio: StateFlow<ReelAudioSelection?> = _selectedReelAudio.asStateFlow()

    private val _isStoryCameraOpen = MutableStateFlow(false)
    val isStoryCameraOpen: StateFlow<Boolean> = _isStoryCameraOpen.asStateFlow()

    private val _pendingStoryMediaUrl = MutableStateFlow<String?>(null)
    val pendingStoryMediaUrl: StateFlow<String?> = _pendingStoryMediaUrl.asStateFlow()

    private val _isFeedCameraOpen = MutableStateFlow(false)
    val isFeedCameraOpen: StateFlow<Boolean> = _isFeedCameraOpen.asStateFlow()

    private val _isRefreshingFeed = MutableStateFlow(false)
    val isRefreshingFeed: StateFlow<Boolean> = _isRefreshingFeed.asStateFlow()

    private val _feedSyncState = MutableStateFlow<FeedSyncState>(FeedSyncState.Idle)
    val feedSyncState: StateFlow<FeedSyncState> = _feedSyncState.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _useDynamicColor = MutableStateFlow(false)
    val useDynamicColor: StateFlow<Boolean> = _useDynamicColor.asStateFlow()

    private val _isThemeSettingsOpen = MutableStateFlow(false)
    val isThemeSettingsOpen: StateFlow<Boolean> = _isThemeSettingsOpen.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(false)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _isTimeSpentOpen = MutableStateFlow(false)
    val isTimeSpentOpen: StateFlow<Boolean> = _isTimeSpentOpen.asStateFlow()

    private val _isDiscoverPeopleOpen = MutableStateFlow(false)
    val isDiscoverPeopleOpen: StateFlow<Boolean> = _isDiscoverPeopleOpen.asStateFlow()

    private val _isAccountSettingsOpen = MutableStateFlow(false)
    val isAccountSettingsOpen: StateFlow<Boolean> = _isAccountSettingsOpen.asStateFlow()

    private val _isBlockedAccountsOpen = MutableStateFlow(false)
    val isBlockedAccountsOpen: StateFlow<Boolean> = _isBlockedAccountsOpen.asStateFlow()

    private val _isCreatorRewardsOpen = MutableStateFlow(false)
    val isCreatorRewardsOpen: StateFlow<Boolean> = _isCreatorRewardsOpen.asStateFlow()

    private val _isProfileAnalyticsOpen = MutableStateFlow(false)
    val isProfileAnalyticsOpen: StateFlow<Boolean> = _isProfileAnalyticsOpen.asStateFlow()

    private val _selectedAnalyticsRange = MutableStateFlow(PostStatsRange.THIRTY_DAYS)
    val selectedAnalyticsRange: StateFlow<PostStatsRange> = _selectedAnalyticsRange.asStateFlow()

    val profileAnalyticsSnapshot: StateFlow<ProfileAnalyticsSnapshot> = combine(
        combine(
            repository.userProfile,
            repository.posts,
            _currentUserFirestorePosts,
            repository.reels
        ) { profile, localPosts, remoteOwnPosts, allReels ->
            val cleanHandle = profile.username.trim().removePrefix("@")
            val localOwn = localPosts.filter { it.authorName.removePrefix("@").equals(cleanHandle, ignoreCase = true) }
            val mergedOwnPosts = if (remoteOwnPosts.isEmpty()) {
                localOwn
            } else {
                val remoteIds = remoteOwnPosts.map { it.id }.toSet()
                remoteOwnPosts + localOwn.filterNot { remoteIds.contains(it.id) }
            }
            val ownReels = allReels.filter { it.authorUsername.removePrefix("@").equals(cleanHandle, ignoreCase = true) }
            Triple(profile, mergedOwnPosts, ownReels)
        },
        combine(
            _selectedAnalyticsRange,
            repository.postImpressionDeltas,
            repository.postProfileVisits
        ) { range, impDeltas, visitDeltas ->
            Triple(range, impDeltas, visitDeltas)
        }
    ) { content, meta ->
        ProfileAnalyticsCalculator.buildSnapshot(
            userProfile = content.first,
            ownPosts = content.second,
            ownReels = content.third,
            postImpressionDeltas = meta.second,
            postProfileVisits = meta.third,
            range = meta.first
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ProfileAnalyticsCalculator.buildSnapshot(
            userProfile = repository.userProfile.value,
            ownPosts = emptyList(),
            ownReels = emptyList(),
            range = PostStatsRange.THIRTY_DAYS
        )
    )

    private val _creatorRewardsUiState = MutableStateFlow<CreatorRewardsUiState>(CreatorRewardsUiState.Loading)
    val creatorRewardsUiState: StateFlow<CreatorRewardsUiState> = _creatorRewardsUiState.asStateFlow()

    private val _requestingRewardReelId = MutableStateFlow<String?>(null)
    val requestingRewardReelId: StateFlow<String?> = _requestingRewardReelId.asStateFlow()

    private val _isProcessingRewardAction = MutableStateFlow(false)
    val isProcessingRewardAction: StateFlow<Boolean> = _isProcessingRewardAction.asStateFlow()

    private val _creatorRewardsActionMessage = MutableStateFlow<String?>(null)
    val creatorRewardsActionMessage: StateFlow<String?> = _creatorRewardsActionMessage.asStateFlow()

    private var creatorRewardsJob: Job? = null

    private val _isAdminPanelOpen = MutableStateFlow(false)
    val isAdminPanelOpen: StateFlow<Boolean> = _isAdminPanelOpen.asStateFlow()

    private val _adminPanelUiState = MutableStateFlow<AdminPanelUiState>(AdminPanelUiState.Loading)
    val adminPanelUiState: StateFlow<AdminPanelUiState> = _adminPanelUiState.asStateFlow()

    private val _adminReportsUiState = MutableStateFlow<AdminReportsUiState>(AdminReportsUiState.Loading)
    val adminReportsUiState: StateFlow<AdminReportsUiState> = _adminReportsUiState.asStateFlow()

    private val _isProcessingAdminAction = MutableStateFlow(false)
    val isProcessingAdminAction: StateFlow<Boolean> = _isProcessingAdminAction.asStateFlow()

    private val _adminPanelActionMessage = MutableStateFlow<String?>(null)
    val adminPanelActionMessage: StateFlow<String?> = _adminPanelActionMessage.asStateFlow()

    private var adminPanelJob: Job? = null
    private var adminReportsJob: Job? = null

    private val _appLanguageCode = MutableStateFlow(
        runCatching { AppLanguagePreferences.getLanguageCode(InstagramApplication.instance) }
            .getOrDefault(AppLanguagePreferences.LANG_EN)
    )
    val appLanguageCode: StateFlow<String> = _appLanguageCode.asStateFlow()

    fun setAppLanguage(languageCode: String) {
        val normalized = if (languageCode == AppLanguagePreferences.LANG_HI) {
            AppLanguagePreferences.LANG_HI
        } else {
            AppLanguagePreferences.LANG_EN
        }
        _appLanguageCode.value = normalized
        runCatching { AppLanguagePreferences.setLanguageCode(InstagramApplication.instance, normalized) }
    }

    fun toggleAppLanguage() {
        val next = if (_appLanguageCode.value == AppLanguagePreferences.LANG_HI) {
            AppLanguagePreferences.LANG_EN
        } else {
            AppLanguagePreferences.LANG_HI
        }
        setAppLanguage(next)
    }

    private val moderationService = FirestoreModerationService()

    val liveController: LiveStreamingController by lazy {
        LiveStreamingController(
            context = com.example.InstagramApplication.instance,
            scope = viewModelScope,
            userProfileProvider = { userProfile.value }
        )
    }

    private val _isPrivacyPolicyOpen = MutableStateFlow(false)
    val isPrivacyPolicyOpen: StateFlow<Boolean> = _isPrivacyPolicyOpen.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val _accountDeletionError = MutableStateFlow<String?>(null)
    val accountDeletionError: StateFlow<String?> = _accountDeletionError.asStateFlow()

    fun openPrivacyPolicy() {
        _isPrivacyPolicyOpen.value = true
    }

    fun closePrivacyPolicy() {
        _isPrivacyPolicyOpen.value = false
    }

    fun dismissAccountDeletionError() {
        _accountDeletionError.value = null
    }

    fun reportContent(
        targetType: String,
        targetId: String,
        targetUsername: String,
        reason: String,
        onResult: (Result<String>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = moderationService.submitReport(
                targetType = targetType,
                targetId = targetId,
                targetUsername = targetUsername,
                reason = reason
            )
            onResult(result)
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        if (_isDeletingAccount.value) return
        _accountDeletionError.value = null
        viewModelScope.launch {
            _isDeletingAccount.value = true
            try {
                when (val result = moderationService.deleteCurrentUserAccount()) {
                    is AccountDeletionResult.Success -> {
                        prepareForSignOut()
                        _isAccountSettingsOpen.value = false
                        onDeleted()
                    }
                    is AccountDeletionResult.RequiresRecentLogin -> {
                        _accountDeletionError.value =
                            "For security, please log out and sign back in before deleting your account."
                    }
                    is AccountDeletionResult.Error -> {
                        _accountDeletionError.value = result.message
                    }
                }
            } finally {
                _isDeletingAccount.value = false
            }
        }
    }

    val recommendations: StateFlow<List<RecommendedUser>> = combine(
        userProfile,
        posts,
        suggested,
        blockedUsernames
    ) { profile, allPosts, candidates, blocked ->
        val following = candidates.filter { it.isFollowing }.map { it.username }.toSet()
        val nonBlocked = candidates.filter { !blocked.contains(it.username) }
        RecommendationEngine.generateRecommendations(
            currentUser = profile,
            allPosts = allPosts,
            allCandidates = nonBlocked,
            followingUsernames = following
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleFollowRecommendation(userId: String) {
        val target = repository.suggested.value.firstOrNull { it.id == userId }
        if (target != null) {
            toggleFollowByUsername(
                username = target.username,
                candidate = FirestoreUser(
                    id = FirestoreUserService.canonicalTargetUserId("", target.username),
                    username = target.username,
                    displayName = target.name,
                    avatarUrl = target.avatarUrl,
                    bio = target.subtitle,
                    followersCount = 418,
                    followingCount = 265,
                    isFollowing = target.isFollowing
                )
            )
        } else {
            repository.toggleFollowSuggested(userId)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        _isDarkTheme.value = when (mode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> false
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        _useDynamicColor.value = enabled
    }

    fun openThemeSettings() {
        _isThemeSettingsOpen.value = true
    }

    fun closeThemeSettings() {
        _isThemeSettingsOpen.value = false
    }

    fun openTimeSpent() {
        _isTimeSpentOpen.value = true
    }

    fun closeTimeSpent() {
        _isTimeSpentOpen.value = false
    }

    fun openDiscoverPeople() {
        _isDiscoverPeopleOpen.value = true
    }

    fun closeDiscoverPeople() {
        _isDiscoverPeopleOpen.value = false
    }

    fun openAccountSettings() {
        _isAccountSettingsOpen.value = true
    }

    fun closeAccountSettings() {
        _isAccountSettingsOpen.value = false
    }

    fun openBlockedAccounts() {
        _isBlockedAccountsOpen.value = true
    }

    fun closeBlockedAccounts() {
        _isBlockedAccountsOpen.value = false
    }

    fun openCreatorRewards() {
        _isCreatorRewardsOpen.value = true
        _creatorRewardsActionMessage.value = null
        refreshCreatorRewards()
    }

    fun closeCreatorRewards() {
        _isCreatorRewardsOpen.value = false
        _creatorRewardsActionMessage.value = null
    }

    fun openProfileAnalytics() {
        _isProfileAnalyticsOpen.value = true
    }

    fun closeProfileAnalytics() {
        _isProfileAnalyticsOpen.value = false
    }

    fun selectAnalyticsRange(range: PostStatsRange) {
        _selectedAnalyticsRange.value = range
    }

    fun dismissCreatorRewardsMessage() {
        _creatorRewardsActionMessage.value = null
    }

    fun refreshCreatorRewards() {
        creatorRewardsJob?.cancel()
        if (_creatorRewardsUiState.value !is CreatorRewardsUiState.Success) {
            _creatorRewardsUiState.value = CreatorRewardsUiState.Loading
        }
        creatorRewardsJob = viewModelScope.launch {
            try {
                val snapshot = creatorRewardsRepository.loadDashboardData(
                    localReels = repository.reels.value,
                    currentUsername = userProfile.value.username
                )
                _creatorRewardsUiState.value = CreatorRewardsUiState.Success(snapshot)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _creatorRewardsUiState.value = CreatorRewardsUiState.Error(
                    e.message ?: "Unable to load Creator Rewards"
                )
            }
        }
    }

    fun requestMilestoneReward(reelId: String) {
        if (_requestingRewardReelId.value != null || _isProcessingRewardAction.value) return
        viewModelScope.launch {
            _requestingRewardReelId.value = reelId
            try {
                val result = creatorRewardsRepository.requestReward(reelId)
                result.onSuccess { msg ->
                    _creatorRewardsActionMessage.value = msg
                    refreshCreatorRewards()
                }.onFailure { err ->
                    _creatorRewardsActionMessage.value =
                        err.message ?: "Unable to submit reward request"
                }
            } finally {
                _requestingRewardReelId.value = null
            }
        }
    }

    fun requestRewardWithdrawal(amountPaise: Long, method: String, destination: String) {
        runCreatorRewardAction {
            creatorRewardsRepository.requestWithdrawal(amountPaise, method, destination)
        }
    }

    fun approveCreatorRewardRequest(reelId: String) {
        runCreatorRewardAction {
            creatorRewardsRepository.approveRewardRequest(reelId)
        }
    }

    fun rejectCreatorRewardRequest(reelId: String, reason: String) {
        runCreatorRewardAction {
            creatorRewardsRepository.rejectRewardRequest(reelId, reason)
        }
    }

    fun reviewWithdrawalRequest(withdrawalId: String, approve: Boolean, reason: String) {
        runCreatorRewardAction {
            creatorRewardsRepository.reviewWithdrawalRequest(withdrawalId, approve, reason)
        }
    }

    private fun runCreatorRewardAction(block: suspend () -> Result<String>) {
        if (_isProcessingRewardAction.value) return
        viewModelScope.launch {
            _isProcessingRewardAction.value = true
            try {
                block().onSuccess { msg ->
                    _creatorRewardsActionMessage.value = msg
                    refreshCreatorRewards()
                }.onFailure { err ->
                    _creatorRewardsActionMessage.value =
                        err.message ?: "Unable to complete action"
                }
            } finally {
                _isProcessingRewardAction.value = false
            }
        }
    }

    fun openAdminPanel() {
        _isAdminPanelOpen.value = true
        _adminPanelActionMessage.value = null
        refreshAdminPanel()
        refreshAdminReports()
    }

    fun closeAdminPanel() {
        _isAdminPanelOpen.value = false
        _adminPanelActionMessage.value = null
    }

    fun dismissAdminPanelMessage() {
        _adminPanelActionMessage.value = null
    }

    fun refreshAdminPanel() {
        adminPanelJob?.cancel()
        if (_adminPanelUiState.value !is AdminPanelUiState.Success) {
            _adminPanelUiState.value = AdminPanelUiState.Loading
        }
        adminPanelJob = viewModelScope.launch {
            try {
                val snapshot = creatorRewardsRepository.loadAdminPanelData()
                _adminPanelUiState.value = AdminPanelUiState.Success(snapshot)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _adminPanelUiState.value = AdminPanelUiState.Error(
                    e.message ?: "Unable to load Admin Panel"
                )
            }
        }
    }

    fun refreshAdminReports() {
        adminReportsJob?.cancel()
        if (_adminReportsUiState.value !is AdminReportsUiState.Success) {
            _adminReportsUiState.value = AdminReportsUiState.Loading
        }
        adminReportsJob = viewModelScope.launch {
            try {
                when (val result = moderationService.fetchReportsForAdmin()) {
                    is AdminReportsResult.Loaded -> {
                        _adminReportsUiState.value = AdminReportsUiState.Success(result.reports)
                    }
                    is AdminReportsResult.Unauthorized -> {
                        _adminReportsUiState.value = AdminReportsUiState.Unauthorized
                    }
                    is AdminReportsResult.Error -> {
                        _adminReportsUiState.value = AdminReportsUiState.Error(result.message)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _adminReportsUiState.value = AdminReportsUiState.Error(
                    e.message ?: "Unable to load reports"
                )
            }
        }
    }

    fun updateReportStatusFromAdminPanel(
        reportId: String,
        newStatus: String,
        resolutionNote: String
    ) {
        if (_isProcessingAdminAction.value) return
        viewModelScope.launch {
            _isProcessingAdminAction.value = true
            try {
                moderationService.updateReportStatus(
                    reportId = reportId,
                    newStatus = newStatus,
                    resolutionNote = resolutionNote
                ).onSuccess {
                    _adminPanelActionMessage.value = "Report $reportId marked as $newStatus"
                    refreshAdminReports()
                }.onFailure { err ->
                    _adminPanelActionMessage.value =
                        err.message ?: "Unable to update report status"
                }
            } finally {
                _isProcessingAdminAction.value = false
            }
        }
    }

    fun approveRewardFromAdminPanel(reelId: String) {
        runAdminPanelAction {
            creatorRewardsRepository.approveRewardRequest(reelId)
        }
    }

    fun rejectRewardFromAdminPanel(reelId: String, reason: String) {
        runAdminPanelAction {
            creatorRewardsRepository.rejectRewardRequest(reelId, reason)
        }
    }

    private fun runAdminPanelAction(block: suspend () -> Result<String>) {
        if (_isProcessingAdminAction.value) return
        viewModelScope.launch {
            _isProcessingAdminAction.value = true
            try {
                block().onSuccess { msg ->
                    _adminPanelActionMessage.value = msg
                    refreshAdminPanel()
                    if (_isCreatorRewardsOpen.value) {
                        refreshCreatorRewards()
                    }
                }.onFailure { err ->
                    _adminPanelActionMessage.value =
                        err.message ?: "Unable to complete admin action"
                }
            } finally {
                _isProcessingAdminAction.value = false
            }
        }
    }

    fun toggleTheme() {
        val nextMode = if (_isDarkTheme.value) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(nextMode)
    }

    fun setDarkTheme(isDark: Boolean) {
        setThemeMode(if (isDark) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    fun dismissFeedSyncStatus() {
        _feedSyncState.value = FeedSyncState.Idle
    }

    fun refreshFeed() {
        if (_isRefreshingFeed.value) return
        viewModelScope.launch {
            _isRefreshingFeed.value = true
            _feedSyncState.value = FeedSyncState.Refreshing
            try {
                repository.pruneExpiredStories()
                repository.refreshFeed()
                refreshFollowedStories()

                val blockSvc = firestoreBlockService
                val uid = blockSvc?.currentUserId()
                if (blockSvc != null && uid != null) {
                    val likeSvc = firestorePostLikeService
                    if (likeSvc != null && likeSvc.isUserSignedIn()) {
                        likeSvc.fetchLatestLikesStateOnce(uid).onSuccess { (likedMap, countersMap) ->
                            latestRemoteLikedMap = likedMap
                            latestRemoteCounters = countersMap
                        }
                    }

                    val blockedIds = _blockedUserRecords.value.map { it.targetUserId }.toSet()
                    val blockedLower = repository.blockedUsernames.value.map { it.lowercase() }.toSet()
                    val targetUids = (listOf(uid) + _followingUsers.value
                        .filterNot { blockedIds.contains(it.id) || blockedLower.contains(it.username.lowercase()) }
                        .map { it.id })
                        .distinct()
                        .filter { FirestoreBlockService.isValidId(it) && !it.startsWith("user_") && !blockedIds.contains(it) }

                    val fetchResults = coroutineScope {
                        targetUids.map { targetUid ->
                            async { targetUid to blockSvc.fetchUserPostsOnce(targetUid) }
                        }.awaitAll()
                    }

                    val fetchedRemotePosts = mutableListOf<Pair<Long, Post>>()
                    var firstError: Throwable? = null
                    val localById = repository.posts.value.associateBy { it.id }

                    for ((_, result) in fetchResults) {
                        result.onSuccess { list ->
                            for (rp in list) {
                                val resolvedAuthor = rp.authorName.ifBlank { userProfile.value.username }
                                if (repository.isUserBlocked(resolvedAuthor)) continue
                                val localMatch = localById[rp.id]
                                val baseLiked = latestRemoteLikedMap[rp.id] ?: localMatch?.isLiked ?: false
                                val baseCount = latestRemoteCounters[rp.id] ?: rp.likesCount.toInt()
                                val mapped = Post(
                                    id = rp.id,
                                    authorName = rp.authorName.ifBlank { userProfile.value.username },
                                    authorAvatarUrl = rp.authorAvatarUrl.ifBlank {
                                        if (rp.userId == uid) userProfile.value.avatarUrl
                                        else "https://i.pravatar.cc/150?u=${rp.authorName}"
                                    },
                                    imageUrl = rp.imageUrl,
                                    likesCount = baseCount.coerceAtLeast(0),
                                    isLiked = baseLiked,
                                    isSaved = localMatch?.isSaved ?: false,
                                    caption = rp.caption,
                                    comments = localMatch?.comments ?: emptyList(),
                                    timeAgo = formatCommentTimestamp(rp.createdAt?.toDate()),
                                    location = rp.location,
                                    filterId = rp.filterId,
                                    filterIntensity = rp.filterIntensity.toFloat().coerceIn(0f, 1f),
                                    mediaType = rp.mediaType,
                                    videoUrl = rp.videoUrl,
                                    authorId = rp.userId
                                )
                                val sortTs = rp.createdAt?.toDate()?.time ?: 0L
                                fetchedRemotePosts.add(sortTs to mapped)
                            }
                        }.onFailure { err ->
                            val msg = err.message.orEmpty()
                            if (firstError == null && !msg.contains("PERMISSION_DENIED", ignoreCase = true)) {
                                firstError = err
                            }
                        }
                    }

                    val sortedPosts = fetchedRemotePosts
                        .sortedByDescending { it.first }
                        .map { it.second }
                    val updatedCount = repository.syncRemoteFeedPosts(sortedPosts)
                    applyRemoteLikesState()

                    if (firstError != null && sortedPosts.isEmpty()) {
                        _feedSyncState.value = FeedSyncState.Error(
                            firstError?.message ?: "Unable to sync latest feed posts"
                        )
                    } else {
                        _feedSyncState.value = FeedSyncState.Synced(
                            syncedPostsCount = updatedCount,
                            timestampLabel = "Just now"
                        )
                    }
                } else {
                    delay(350)
                    _feedSyncState.value = FeedSyncState.Synced(
                        syncedPostsCount = 0,
                        timestampLabel = "Just now"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedSyncState.value = FeedSyncState.Error(
                    e.message ?: "Unable to refresh feed"
                )
            } finally {
                _isRefreshingFeed.value = false
            }
        }
    }

    // Filtered feed for search tab or home search
    val filteredPosts: StateFlow<List<Post>> = combine(posts, searchQuery) { allPosts, query ->
        if (query.isBlank()) {
            allPosts
        } else {
            val q = query.trim().lowercase()
            val cleanTag = q.removePrefix("#")
            allPosts.filter { post ->
                post.authorName.lowercase().contains(q) ||
                    post.caption.lowercase().contains(q) ||
                    (post.location != null && post.location.lowercase().contains(q)) ||
                    (cleanTag.isNotEmpty() && post.effectiveHashtags().any { it.contains(cleanTag) })
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Saved posts for Profile tab
    val savedPosts: StateFlow<List<Post>> = combine(posts) { allPosts ->
        allPosts[0].filter { it.isSaved }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Current user's own posts for Profile tab
    val myPosts: StateFlow<List<Post>> = combine(posts, userProfile) { allPosts, profile ->
        allPosts.filter { it.authorName == profile.username }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTab(tab: NavigationTab) {
        if (tab == NavigationTab.CREATE) {
            _isCreatePostOpen.value = true
        } else {
            _currentTab.value = tab
            if (tab == NavigationTab.SEARCH) {
                searchFirestoreUsers(_searchQuery.value)
                refreshTrendingHashtags()
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        val trimmed = query.trim()
        if (trimmed.startsWith("#")) {
            val cleanTag = FirestoreHashtagService.normalizeHashtagQuery(trimmed)
            if (cleanTag.isNotEmpty()) {
                searchPostsByHashtag(cleanTag)
            } else {
                hashtagSearchJob?.cancel()
                _activeHashtag.value = null
                _hashtagSearchState.value = HashtagSearchState.Idle
            }
        } else {
            if (_activeHashtag.value != null) {
                hashtagSearchJob?.cancel()
                _activeHashtag.value = null
                _hashtagSearchState.value = HashtagSearchState.Idle
            }
            searchFirestoreUsers(query)
        }
    }

    fun selectHashtag(rawTag: String) {
        val cleanTag = Post.normalizeHashtag(rawTag)
        if (cleanTag.isEmpty()) return
        _searchQuery.value = "#$cleanTag"
        searchPostsByHashtag(cleanTag)
    }

    fun clearHashtagSearch() {
        hashtagSearchJob?.cancel()
        hashtagSearchJob = null
        _activeHashtag.value = null
        _hashtagSearchState.value = HashtagSearchState.Idle
        if (_searchQuery.value.trim().startsWith("#")) {
            _searchQuery.value = ""
            searchFirestoreUsers("")
        }
    }

    fun retryHashtagSearch() {
        val target = _activeHashtag.value
            ?: FirestoreHashtagService.normalizeHashtagQuery(_searchQuery.value)
        if (target.isNotEmpty()) {
            searchPostsByHashtag(target)
        }
    }

    fun refreshTrendingHashtags() {
        val service = firestoreHashtagService ?: return
        if (!service.isUserSignedIn()) return
        viewModelScope.launch {
            service.fetchTrendingHashtags().onSuccess { remoteCounts ->
                _remoteTrendingHashtags.value = remoteCounts
            }
        }
    }

    fun searchPostsByHashtag(rawTag: String) {
        val cleanTag = FirestoreHashtagService.normalizeHashtagQuery(rawTag)
        if (cleanTag.isEmpty()) {
            clearHashtagSearch()
            return
        }
        hashtagSearchJob?.cancel()
        _activeHashtag.value = cleanTag
        _hashtagSearchState.value = HashtagSearchState.Loading(cleanTag)

        val service = firestoreHashtagService
        if (service != null && service.isUserSignedIn()) {
            hashtagSearchJob = viewModelScope.launch {
                service.observePostsByHashtag(cleanTag).collect { result ->
                    result.onSuccess { remotePosts ->
                        val merged = mergeHashtagResults(cleanTag, remotePosts)
                        _hashtagSearchState.value = HashtagSearchState.Results(
                            hashtag = cleanTag,
                            posts = merged,
                            sourceLabel = "Firestore"
                        )
                    }.onFailure { err ->
                        _hashtagSearchState.value = HashtagSearchState.Error(
                            hashtag = cleanTag,
                            message = err.message ?: "Unable to search #$cleanTag in Firestore"
                        )
                    }
                }
            }
        } else {
            val localMatches = mergeHashtagResults(cleanTag, emptyList())
            _hashtagSearchState.value = HashtagSearchState.Results(
                hashtag = cleanTag,
                posts = localMatches,
                sourceLabel = "Local"
            )
        }
    }

    private fun mergeHashtagResults(
        cleanTag: String,
        remotePosts: List<FirestoreHashtagPost>
    ): List<Post> {
        val blockedLower = repository.blockedUsernames.value.map { it.lowercase() }.toSet()
        val localById = repository.posts.value.associateBy { it.id }

        val mappedRemote = remotePosts.mapNotNull { rp ->
            val author = rp.authorName.ifBlank { "member" }
            if (blockedLower.contains(author.lowercase())) return@mapNotNull null
            val localMatch = localById[rp.id]
            val isLiked = latestRemoteLikedMap[rp.id] ?: localMatch?.isLiked ?: false
            val likesCount = latestRemoteCounters[rp.id] ?: rp.likesCount.toInt().coerceAtLeast(0)
            rp.toPost(
                isLiked = isLiked,
                isSaved = localMatch?.isSaved ?: false,
                timeAgo = formatCommentTimestamp(rp.createdAt?.toDate())
            ).copy(
                likesCount = likesCount.coerceAtLeast(0),
                comments = localMatch?.comments ?: emptyList()
            )
        }

        val remoteIds = mappedRemote.map { it.id }.toSet()
        val localMatches = repository.searchPostsByHashtag(cleanTag)
            .filterNot { remoteIds.contains(it.id) || blockedLower.contains(it.authorName.lowercase()) }

        return mappedRemote + localMatches
    }

    fun toggleLike(postId: String) {
        val before = repository.posts.value.firstOrNull { it.id == postId }
            ?: _viewedUserRemotePosts.value.firstOrNull { it.id == postId }
            ?: (_hashtagSearchState.value as? HashtagSearchState.Results)?.posts?.firstOrNull { it.id == postId }
        if (before != null && repository.isUserBlocked(before.authorName)) return

        repository.toggleLike(postId)
        _viewedUserRemotePosts.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    val nextLiked = !post.isLiked
                    val nextCount = if (nextLiked) post.likesCount + 1 else (post.likesCount - 1).coerceAtLeast(0)
                    post.copy(isLiked = nextLiked, likesCount = nextCount)
                } else post
            }
        }
        _hashtagSearchState.update { state ->
            if (state is HashtagSearchState.Results) {
                state.copy(
                    posts = state.posts.map { post ->
                        if (post.id == postId) {
                            val nextLiked = !post.isLiked
                            val nextCount = if (nextLiked) post.likesCount + 1 else (post.likesCount - 1).coerceAtLeast(0)
                            post.copy(isLiked = nextLiked, likesCount = nextCount)
                        } else post
                    }
                )
            } else state
        }

        val after = repository.posts.value.firstOrNull { it.id == postId }
            ?: _viewedUserRemotePosts.value.firstOrNull { it.id == postId }
            ?: (_hashtagSearchState.value as? HashtagSearchState.Results)?.posts?.firstOrNull { it.id == postId }
        if (before != null && !before.isLiked && after?.isLiked == true) {
            dispatchPostLikeNotification(after)
        }

        if (before != null && after != null) {
            persistPostLikeToFirestore(
                postId = postId,
                desiredLiked = after.isLiked,
                optimisticCount = after.likesCount,
                baselineCountBeforeToggle = before.likesCount
            )
        }
    }

    fun doubleTapLike(postId: String) {
        val before = repository.posts.value.firstOrNull { it.id == postId }
            ?: _viewedUserRemotePosts.value.firstOrNull { it.id == postId }
            ?: (_hashtagSearchState.value as? HashtagSearchState.Results)?.posts?.firstOrNull { it.id == postId }
        if (before != null && repository.isUserBlocked(before.authorName)) return
        if (before != null && before.isLiked) return

        repository.doubleTapLike(postId)
        _viewedUserRemotePosts.update { list ->
            list.map { post ->
                if (post.id == postId && !post.isLiked) {
                    post.copy(isLiked = true, likesCount = post.likesCount + 1)
                } else post
            }
        }
        _hashtagSearchState.update { state ->
            if (state is HashtagSearchState.Results) {
                state.copy(
                    posts = state.posts.map { post ->
                        if (post.id == postId && !post.isLiked) {
                            post.copy(isLiked = true, likesCount = post.likesCount + 1)
                        } else post
                    }
                )
            } else state
        }

        val after = repository.posts.value.firstOrNull { it.id == postId }
            ?: _viewedUserRemotePosts.value.firstOrNull { it.id == postId }
            ?: (_hashtagSearchState.value as? HashtagSearchState.Results)?.posts?.firstOrNull { it.id == postId }
        if (before != null && !before.isLiked && after?.isLiked == true) {
            dispatchPostLikeNotification(after)
            persistPostLikeToFirestore(
                postId = postId,
                desiredLiked = true,
                optimisticCount = after.likesCount,
                baselineCountBeforeToggle = before.likesCount
            )
        }
    }

    private fun persistPostLikeToFirestore(
        postId: String,
        desiredLiked: Boolean,
        optimisticCount: Int,
        baselineCountBeforeToggle: Int
    ) {
        val service = firestorePostLikeService ?: return
        val uid = service.currentUserId()
        if (uid == null) {
            _likesSyncState.value = LikesSyncState.AuthRequired
            return
        }
        latestRemoteLikedMap = latestRemoteLikedMap + (postId to desiredLiked)
        latestRemoteCounters = latestRemoteCounters + (postId to optimisticCount.coerceAtLeast(0))
        _likesSyncState.value = LikesSyncState.Syncing
        viewModelScope.launch {
            service.setPostLike(
                postId = postId,
                desiredLiked = desiredLiked,
                baselineCountBeforeToggle = baselineCountBeforeToggle
            ).onSuccess { result ->
                latestRemoteLikedMap = latestRemoteLikedMap + (postId to result.liked)
                latestRemoteCounters = latestRemoteCounters + (postId to result.likesCount)
                applyRemoteLikesState()
                _likesSyncState.value = LikesSyncState.Synced
            }.onFailure { err ->
                _likesSyncState.value = LikesSyncState.Error(
                    err.message ?: "Unable to persist post like to Firestore"
                )
            }
        }
    }

    fun refreshPostLikesSync() {
        val service = firestorePostLikeService
        if (service == null) {
            _likesSyncState.value = LikesSyncState.LocalOnly
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        startObservingPostLikes(uid)
    }

    private fun startObservingPostLikes(uid: String?) {
        userLikesJob?.cancel()
        postLikeCountersJob?.cancel()
        val service = firestorePostLikeService
        if (service == null) {
            _likesSyncState.value = LikesSyncState.LocalOnly
            return
        }
        if (uid == null) {
            latestRemoteLikedMap = emptyMap()
            latestRemoteCounters = emptyMap()
            _likesSyncState.value = LikesSyncState.AuthRequired
            return
        }
        _likesSyncState.value = LikesSyncState.Syncing
        userLikesJob = viewModelScope.launch {
            service.observeUserLikedPosts(uid).collect { result ->
                result.onSuccess { likedMap ->
                    latestRemoteLikedMap = likedMap
                    applyRemoteLikesState()
                    _likesSyncState.value = LikesSyncState.Synced
                }.onFailure { err ->
                    _likesSyncState.value = LikesSyncState.Error(
                        err.message ?: "Failed to sync your likes from Firestore"
                    )
                }
            }
        }
        postLikeCountersJob = viewModelScope.launch {
            service.observePostLikeCounters().collect { result ->
                result.onSuccess { counterMap ->
                    latestRemoteCounters = counterMap
                    applyRemoteLikesState()
                    _likesSyncState.value = LikesSyncState.Synced
                }.onFailure { err ->
                    _likesSyncState.value = LikesSyncState.Error(
                        err.message ?: "Failed to sync live like counters from Firestore"
                    )
                }
            }
        }
    }

    private fun applyRemoteLikesState() {
        repository.reconcileRemoteLikes(latestRemoteLikedMap, latestRemoteCounters)
        _viewedUserRemotePosts.update { remotePosts ->
            remotePosts.map { post ->
                val remoteLiked = latestRemoteLikedMap[post.id]
                val remoteCount = latestRemoteCounters[post.id]
                if (remoteLiked == null && remoteCount == null) {
                    post
                } else {
                    val nextLiked = remoteLiked ?: post.isLiked
                    val nextCount = when {
                        remoteCount != null -> remoteCount.coerceAtLeast(0)
                        remoteLiked != null && remoteLiked != post.isLiked -> {
                            val diff = if (remoteLiked) 1 else -1
                            (post.likesCount + diff).coerceAtLeast(0)
                        }
                        else -> post.likesCount
                    }
                    post.copy(isLiked = nextLiked, likesCount = nextCount)
                }
            }
        }
        _currentUserFirestorePosts.update { remotePosts ->
            remotePosts.map { post ->
                val remoteLiked = latestRemoteLikedMap[post.id]
                val remoteCount = latestRemoteCounters[post.id]
                if (remoteLiked == null && remoteCount == null) {
                    post
                } else {
                    val nextLiked = remoteLiked ?: post.isLiked
                    val nextCount = when {
                        remoteCount != null -> remoteCount.coerceAtLeast(0)
                        remoteLiked != null && remoteLiked != post.isLiked -> {
                            val diff = if (remoteLiked) 1 else -1
                            (post.likesCount + diff).coerceAtLeast(0)
                        }
                        else -> post.likesCount
                    }
                    post.copy(isLiked = nextLiked, likesCount = nextCount)
                }
            }
        }
        _hashtagSearchState.update { state ->
            if (state is HashtagSearchState.Results) {
                state.copy(
                    posts = state.posts.map { post ->
                        val remoteLiked = latestRemoteLikedMap[post.id]
                        val remoteCount = latestRemoteCounters[post.id]
                        if (remoteLiked == null && remoteCount == null) {
                            post
                        } else {
                            val nextLiked = remoteLiked ?: post.isLiked
                            val nextCount = when {
                                remoteCount != null -> remoteCount.coerceAtLeast(0)
                                remoteLiked != null && remoteLiked != post.isLiked -> {
                                    val diff = if (remoteLiked) 1 else -1
                                    (post.likesCount + diff).coerceAtLeast(0)
                                }
                                else -> post.likesCount
                            }
                            post.copy(isLiked = nextLiked, likesCount = nextCount)
                        }
                    }
                )
            } else state
        }
    }

    fun toggleSave(postId: String) {
        repository.toggleSave(postId)
        _hashtagSearchState.update { state ->
            if (state is HashtagSearchState.Results) {
                state.copy(
                    posts = state.posts.map { post ->
                        if (post.id == postId) post.copy(isSaved = !post.isSaved) else post
                    }
                )
            } else state
        }
    }

    fun addComment(postId: String, commentText: String) {
        val cleanText = commentText.trim()
        if (cleanText.isBlank()) return

        val targetPost = repository.posts.value.firstOrNull { it.id == postId }
            ?: _commentingPost.value?.takeIf { it.id == postId }
            ?: _viewedUserRemotePosts.value.firstOrNull { it.id == postId }
            ?: _currentUserFirestorePosts.value.firstOrNull { it.id == postId }
            ?: (_hashtagSearchState.value as? HashtagSearchState.Results)?.posts?.firstOrNull { it.id == postId }
        val service = firestoreCommentService
        val uid = service?.currentUserId()
        if (service != null && uid != null) {
            val commentId = "cmt_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val inserted = repository.addComment(
                postId = postId,
                commentText = cleanText,
                commentId = commentId,
                userId = uid,
                syncedToCloud = false
            ) ?: return

            if (repository.posts.value.none { it.id == postId }) {
                _commentingPost.update { active ->
                    if (active != null && active.id == postId) {
                        active.copy(comments = active.comments + inserted)
                    } else active
                }
            }

            viewModelScope.launch {
                val result = service.addComment(
                    postId = postId,
                    authorName = inserted.authorName,
                    authorAvatarUrl = inserted.authorAvatarUrl,
                    text = cleanText,
                    commentId = commentId
                )
                result.onSuccess {
                    repository.markCommentSynced(postId, commentId, uid)
                    _commentingPost.update { active ->
                        if (active != null && active.id == postId) {
                            active.copy(
                                comments = active.comments.map { c ->
                                    if (c.id == commentId) c.copy(userId = uid, syncedToCloud = true) else c
                                }
                            )
                        } else active
                    }
                    _commentsSyncState.value = CommentsSyncState.Synced
                    if (targetPost != null) {
                        dispatchPostCommentNotification(targetPost, cleanText)
                    }
                }.onFailure { err ->
                    _commentsSyncState.value = CommentsSyncState.Error(
                        err.message ?: "Unable to persist comment to Firestore"
                    )
                }
            }
        } else {
            val inserted = repository.addComment(postId, cleanText) ?: return
            if (repository.posts.value.none { it.id == postId }) {
                _commentingPost.update { active ->
                    if (active != null && active.id == postId) {
                        active.copy(comments = active.comments + inserted)
                    } else active
                }
            }
        }
    }

    fun addPost(
        imageUrl: String,
        caption: String,
        location: String? = null,
        filter: com.example.filters.PhotoFilter = com.example.filters.PhotoFilter.ORIGINAL,
        filterIntensity: Float = 1f,
        mediaType: String = "photo",
        videoUrl: String = ""
    ) {
        val created = repository.addPost(
            imageUrl = imageUrl,
            caption = caption,
            location = location,
            filter = filter,
            filterIntensity = filterIntensity,
            mediaType = mediaType,
            videoUrl = videoUrl
        )
        _isCreatePostOpen.value = false
        _isFeedCameraOpen.value = false
        _pendingPostImageUri.value = null
        _currentTab.value = NavigationTab.HOME

        val blockService = firestoreBlockService
        val hashtagService = firestoreHashtagService
        val extractedTags = Post.extractHashtags(created.caption, created.hashtags)
        if (blockService != null && blockService.isUserSignedIn()) {
            viewModelScope.launch {
                blockService.publishPost(
                    postId = created.id,
                    authorName = created.authorName,
                    authorAvatarUrl = created.authorAvatarUrl,
                    imageUrl = created.imageUrl,
                    caption = created.caption,
                    location = created.location,
                    filterId = created.filterId,
                    filterIntensity = created.filterIntensity,
                    mediaType = created.mediaType,
                    videoUrl = created.videoUrl,
                    explicitHashtags = extractedTags
                )
            }
        }
        if (extractedTags.isNotEmpty() && hashtagService != null && hashtagService.isUserSignedIn()) {
            viewModelScope.launch {
                hashtagService.publishHashtagPost(
                    postId = created.id,
                    authorName = created.authorName,
                    authorAvatarUrl = created.authorAvatarUrl,
                    imageUrl = created.imageUrl,
                    caption = created.caption,
                    location = created.location,
                    filterId = created.filterId,
                    filterIntensity = created.filterIntensity,
                    mediaType = created.mediaType,
                    videoUrl = created.videoUrl,
                    explicitHashtags = extractedTags
                ).onSuccess {
                    refreshTrendingHashtags()
                }
            }
        }
    }

    fun openFeedCamera() {
        _isCreatePostOpen.value = false
        _isFeedCameraOpen.value = true
    }

    fun closeFeedCamera() {
        _isFeedCameraOpen.value = false
    }

    fun openStory(story: Story) {
        _selectedStory.value = story
        repository.markStorySeen(story.id)
        observeStoryReactions(story.id)
    }

    fun closeStory() {
        activeStoryReactionsJob?.cancel()
        activeStoryReactionsJob = null
        _storyReactionSyncState.value = StoryReactionSyncState.Idle
        _selectedStory.value = null
    }

    fun observeStoryReactions(storyId: String) {
        activeStoryReactionsJob?.cancel()
        val service = firestoreStoryService
        if (service == null) {
            _storyReactionSyncState.value = StoryReactionSyncState.Idle
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        if (uid == null) {
            _storyReactionSyncState.value = StoryReactionSyncState.AuthRequired
            return
        }
        _storyReactionSyncState.value = StoryReactionSyncState.Syncing
        activeStoryReactionsJob = viewModelScope.launch {
            service.observeStoryReactions(storyId).collect { result ->
                result.onSuccess { remoteList ->
                    val mapped = remoteList
                        .filterNot { repository.isUserBlocked(it.senderUsername) }
                        .map { fr ->
                            StoryReaction(
                                id = fr.id,
                                storyId = fr.storyId,
                                storyAuthorId = fr.storyAuthorId,
                                storyAuthorUsername = fr.storyAuthorUsername,
                                senderId = fr.senderId,
                                senderUsername = fr.senderUsername,
                                senderAvatarUrl = fr.senderAvatarUrl,
                                emoji = fr.emoji,
                                createdAt = fr.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                syncedToCloud = true
                            )
                        }
                    repository.syncRemoteStoryReactions(storyId, mapped)
                    _storyReactionSyncState.value = StoryReactionSyncState.Synced
                }.onFailure { err ->
                    _storyReactionSyncState.value = StoryReactionSyncState.Error(
                        err.message ?: "Unable to sync story reactions"
                    )
                }
            }
        }
    }

    fun openStoryCamera() {
        _pendingStoryMediaUrl.value = null
        refreshStoriesSync()
        _isStoryCameraOpen.value = true
    }

    fun openStoryCameraWithPhoto(photoUrl: String) {
        _pendingStoryMediaUrl.value = photoUrl
        refreshStoriesSync()
        _isStoryCameraOpen.value = true
    }

    fun closeStoryCamera() {
        _isStoryCameraOpen.value = false
        _pendingStoryMediaUrl.value = null
    }

    fun postStory(
        imageUrl: String,
        caption: String = "",
        mediaType: String = FirestoreStory.MEDIA_TYPE_PHOTO,
        durationSeconds: Int = FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS,
        filterName: String = "Normal"
    ) {
        val storyId = "story_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val service = firestoreStoryService
        val uid = service?.currentUserId()
        repository.addStory(
            imageUrl = imageUrl,
            caption = caption,
            mediaType = mediaType,
            durationSeconds = durationSeconds,
            filterName = filterName,
            storyId = storyId,
            userId = uid.orEmpty(),
            syncedToCloud = false
        )
        closeStoryCamera()

        if (service != null && uid != null) {
            _storiesSyncState.value = StoriesSyncState.Syncing
            val profile = userProfile.value
            viewModelScope.launch {
                val result = service.publishStory(
                    username = profile.username,
                    userAvatarUrl = profile.avatarUrl,
                    mediaUrl = imageUrl,
                    mediaType = mediaType,
                    durationSeconds = durationSeconds,
                    caption = caption,
                    filterName = filterName,
                    storyId = storyId
                )
                result.onSuccess {
                    repository.markStorySynced(storyId, uid)
                    _storiesSyncState.value = StoriesSyncState.Synced
                }.onFailure { err ->
                    _storiesSyncState.value = StoriesSyncState.Error(
                        err.message ?: "Unable to persist ephemeral story to Firestore"
                    )
                }
            }
        } else {
            _storiesSyncState.value = StoriesSyncState.AuthRequired
        }
    }

    private fun mapFirestoreStory(fs: FirestoreStory, currentUid: String?): Story {
        val isOwn = !currentUid.isNullOrBlank() && fs.userId == currentUid
        val createdMs = fs.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val expiresMs = fs.expiresAt?.toDate()?.time ?: (createdMs + FirestoreStory.TTL_24_HOURS_MS)
        val isVideo = fs.mediaType.equals(FirestoreStory.MEDIA_TYPE_VIDEO, ignoreCase = true)
        val resolvedThumbnail = fs.thumbnailUrl.ifBlank {
            if (!isVideo) fs.mediaUrl else fs.userAvatarUrl
        }
        return Story(
            id = fs.id,
            username = if (isOwn) "Your Story" else fs.username,
            avatarUrl = fs.userAvatarUrl.ifBlank {
                "https://i.pravatar.cc/150?u=${fs.username}"
            },
            storyImageUrl = resolvedThumbnail.ifBlank { fs.mediaUrl },
            storyCaption = fs.caption,
            timeAgo = formatCommentTimestamp(fs.createdAt?.toDate()),
            isSeen = false,
            isOwnStory = isOwn,
            createdAt = createdMs,
            expiresAt = expiresMs,
            mediaType = fs.mediaType,
            durationSeconds = fs.durationSeconds.toInt().coerceIn(1, 15),
            filterName = fs.filterName,
            userId = fs.userId,
            syncedToCloud = true,
            videoUrl = if (isVideo) fs.mediaUrl else "",
            thumbnailUrl = resolvedThumbnail
        )
    }

    fun refreshFollowedStories() {
        repository.pruneExpiredStories()
        val service = firestoreStoryService
        if (service == null) {
            _storiesSyncState.value = StoriesSyncState.LocalOnly
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        if (uid == null) {
            _storiesSyncState.value = StoriesSyncState.AuthRequired
            return
        }
        if (activeStoriesJob?.isActive != true) {
            startObservingActiveStories(uid)
            return
        }
        _storiesSyncState.value = StoriesSyncState.Syncing
        viewModelScope.launch {
            val followedIds = _followingUsers.value.map { it.id }.filter { it.isNotBlank() }.toSet()
            val followedNames = _followedUsernames.value
            service.fetchFollowedStoriesOnce(
                currentUid = uid,
                followedUserIds = followedIds,
                followedUsernames = followedNames
            ).onSuccess { remoteStories ->
                repository.syncRemoteStories(remoteStories.map { mapFirestoreStory(it, uid) })
                _storiesSyncState.value = StoriesSyncState.Synced
            }.onFailure { err ->
                _storiesSyncState.value = StoriesSyncState.Error(
                    err.message ?: "Failed to fetch followed stories from Firestore"
                )
            }
        }
    }

    fun refreshStoriesSync() {
        val service = firestoreStoryService
        if (service == null) {
            _storiesSyncState.value = StoriesSyncState.LocalOnly
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        if (uid == null) {
            _storiesSyncState.value = StoriesSyncState.AuthRequired
            return
        }
        if (activeStoriesJob?.isActive == true) return
        startObservingActiveStories(uid)
    }

    private fun startObservingActiveStories(currentUid: String?) {
        activeStoriesJob?.cancel()
        val service = firestoreStoryService
        if (service == null) {
            _storiesSyncState.value = StoriesSyncState.LocalOnly
            return
        }
        if (currentUid == null) {
            _storiesSyncState.value = StoriesSyncState.AuthRequired
            return
        }
        _storiesSyncState.value = StoriesSyncState.Syncing
        activeStoriesJob = viewModelScope.launch {
            service.observeActiveStories().collect { result ->
                result.onSuccess { remoteStories ->
                    val mapped = remoteStories.map { fs -> mapFirestoreStory(fs, currentUid) }
                    repository.syncRemoteStories(mapped)
                    _storiesSyncState.value = StoriesSyncState.Synced
                }.onFailure { err ->
                    _storiesSyncState.value = StoriesSyncState.Error(
                        err.message ?: "Failed to sync stories from Firestore"
                    )
                }
            }
        }
    }

    fun deleteStory(story: Story) {
        repository.deleteStory(story.id)
        if (_selectedStory.value?.id == story.id) {
            _selectedStory.value = null
        }
        val service = firestoreStoryService
        val uid = service?.currentUserId()
        if (story.syncedToCloud && service != null && uid != null) {
            viewModelScope.launch {
                service.deleteStory(story.id).onFailure { err ->
                    _storiesSyncState.value = StoriesSyncState.Error(
                        err.message ?: "Failed to delete story from Firestore"
                    )
                }
            }
        }
    }

    fun hasActiveOwnStory(): Boolean = repository.hasActiveOwnStory()

    fun markStorySeen(storyId: String) {
        repository.markStorySeen(storyId)
    }

    private fun isQuickEmojiReaction(reaction: String): Boolean {
        val trimmed = reaction.trim()
        if (trimmed.isEmpty()) return false
        if (FirestoreStoryService.QUICK_STORY_REACTION_EMOJIS.contains(trimmed)) return true
        return trimmed.length <= 8 &&
            trimmed.codePoints().count() <= 3 &&
            trimmed.none { it.isLetterOrDigit() }
    }

    fun sendStoryReaction(storyUsername: String, storyId: String, reaction: String) {
        val cleanReaction = reaction.trim()
        if (cleanReaction.isEmpty()) return

        val ownProfile = userProfile.value
        val isOwn = storyUsername.equals("Your Story", ignoreCase = true) ||
            storyUsername.equals(ownProfile.username, ignoreCase = true)
        val storyAuthor = if (storyUsername.equals("Your Story", ignoreCase = true)) {
            ownProfile.username
        } else storyUsername
        if (repository.isUserBlocked(storyAuthor)) return

        val targetStory = repository.stories.value.firstOrNull { it.id == storyId }
        val isQuickEmoji = isQuickEmojiReaction(cleanReaction)

        if (isQuickEmoji) {
            val reactionId = "sreact_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val service = firestoreStoryService
            val currentUid = service?.currentUserId()
            val candidate = resolveUserProfileCandidate(storyAuthor)
            val resolvedAuthorId = targetStory?.userId?.takeIf { it.isNotBlank() }
                ?: FirestoreUserService.canonicalTargetUserId(candidate.id, storyAuthor)

            val localReaction = StoryReaction(
                id = reactionId,
                storyId = storyId,
                storyAuthorId = resolvedAuthorId,
                storyAuthorUsername = storyAuthor,
                senderId = currentUid.orEmpty(),
                senderUsername = ownProfile.username,
                senderAvatarUrl = ownProfile.avatarUrl,
                emoji = cleanReaction,
                createdAt = System.currentTimeMillis(),
                syncedToCloud = false
            )
            repository.addLocalStoryReaction(localReaction)

            if (service != null && currentUid != null) {
                _storyReactionSyncState.value = StoryReactionSyncState.Syncing
                viewModelScope.launch {
                    service.addStoryReaction(
                        storyId = storyId,
                        storyAuthorId = resolvedAuthorId,
                        storyAuthorUsername = storyAuthor,
                        senderUsername = ownProfile.username,
                        senderAvatarUrl = ownProfile.avatarUrl,
                        emoji = cleanReaction,
                        reactionId = reactionId
                    ).onSuccess {
                        repository.markStoryReactionSynced(storyId, reactionId)
                        _storyReactionSyncState.value = StoryReactionSyncState.Synced
                        dispatchStoryReactionNotification(
                            story = targetStory,
                            storyId = storyId,
                            storyAuthorUsername = storyAuthor,
                            recipientId = resolvedAuthorId,
                            emoji = cleanReaction
                        )
                    }.onFailure { err ->
                        _storyReactionSyncState.value = StoryReactionSyncState.Error(
                            err.message ?: "Unable to save story reaction to Firestore"
                        )
                    }
                }
            } else {
                _storyReactionSyncState.value = StoryReactionSyncState.AuthRequired
            }
        }

        if (!isOwn) {
            val messageText = if (isQuickEmoji) {
                "Reacted $cleanReaction to your story"
            } else {
                cleanReaction
            }
            val candidate = resolveUserProfileCandidate(storyAuthor)
            startOrSendConversationMessage(
                user = candidate,
                initialMessage = messageText,
                openChatUi = false
            )
        }
    }

    fun openComments(post: Post) {
        if (repository.isUserBlocked(post.authorName)) return
        val resolved = repository.posts.value.firstOrNull { it.id == post.id } ?: post
        val blockedFiltered = resolved.copy(
            comments = resolved.comments.filterNot { repository.isUserBlocked(it.authorName) }
        )
        _commentingPost.value = blockedFiltered
        startObservingPostComments(post.id)
    }

    fun closeComments() {
        activePostCommentsJob?.cancel()
        activePostCommentsJob = null
        _commentingPost.value = null
        _commentsSyncState.value = CommentsSyncState.LocalOnly
    }

    fun refreshActiveCommentsSync() {
        val activePost = _commentingPost.value ?: return
        _currentAuthUserId.value = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
        startObservingPostComments(activePost.id)
    }

    private fun startObservingPostComments(postId: String) {
        activePostCommentsJob?.cancel()
        val service = firestoreCommentService
        if (service == null) {
            _commentsSyncState.value = CommentsSyncState.LocalOnly
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        if (uid == null) {
            _commentsSyncState.value = CommentsSyncState.AuthRequired
            return
        }

        _commentsSyncState.value = CommentsSyncState.Syncing
        activePostCommentsJob = viewModelScope.launch {
            service.observeComments(postId).collect { result ->
                result.onSuccess { remoteList ->
                    val mapped = remoteList
                        .filterNot { repository.isUserBlocked(it.authorName) }
                        .map { fc ->
                            Comment(
                                id = fc.id,
                                authorName = fc.authorName,
                                authorAvatarUrl = fc.authorAvatarUrl.ifBlank {
                                    "https://i.pravatar.cc/150?u=${fc.authorName}"
                                },
                                text = fc.text,
                                timeAgo = formatCommentTimestamp(fc.createdAt?.toDate()),
                                likesCount = fc.likesCount.toInt(),
                                reactions = fc.reactions,
                                userId = fc.userId,
                                syncedToCloud = true,
                                postId = fc.postId.ifBlank { postId },
                                createdAt = fc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    repository.syncRemoteComments(postId, mapped)
                    if (repository.posts.value.none { it.id == postId }) {
                        _commentingPost.update { active ->
                            if (active != null && active.id == postId) {
                                val existingById = active.comments.associateBy { it.id }
                                val remoteById = mapped.associateBy { it.id }
                                val localPreserved = active.comments.filter {
                                    !it.syncedToCloud && !remoteById.containsKey(it.id)
                                }
                                val mergedRemote = mapped.map { remote ->
                                    val existing = existingById[remote.id]
                                    remote.copy(
                                        isLiked = existing?.isLiked ?: false,
                                        userReaction = existing?.userReaction,
                                        syncedToCloud = true
                                    )
                                }
                                active.copy(comments = localPreserved + mergedRemote)
                            } else active
                        }
                    }
                    _commentsSyncState.value = CommentsSyncState.Synced
                }.onFailure { err ->
                    _commentsSyncState.value = CommentsSyncState.Error(
                        err.message ?: "Failed to sync comments from Firestore"
                    )
                }
            }
        }
    }

    private fun formatCommentTimestamp(date: java.util.Date?): String {
        if (date == null) return "Just now"
        val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = diffMs / 3_600_000L
        val days = diffMs / 86_400_000L
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            else -> java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(date)
        }
    }

    fun openCreatePost() {
        _pendingPostImageUri.value = null
        _isCreatePostOpen.value = true
    }

    fun openCreatePostWithPhoto(imageUri: String) {
        _pendingPostImageUri.value = imageUri
        _isCreatePostOpen.value = true
    }

    fun closeCreatePost() {
        _isCreatePostOpen.value = false
        _pendingPostImageUri.value = null
    }

    fun toggleFollowSuggested(suggestedId: String) {
        toggleFollowRecommendation(suggestedId)
    }

    fun toggleReelLike(reelId: String) {
        val before = repository.reels.value.firstOrNull { it.id == reelId }
        if (before != null && repository.isUserBlocked(before.authorUsername)) return
        repository.toggleReelLike(reelId)
        val after = repository.reels.value.firstOrNull { it.id == reelId }
        if (before != null && !before.isLiked && after?.isLiked == true) {
            dispatchReelLikeNotification(after)
        }
    }

    fun doubleTapReelLike(reelId: String) {
        val before = repository.reels.value.firstOrNull { it.id == reelId }
        if (before != null && repository.isUserBlocked(before.authorUsername)) return
        if (before != null && before.isLiked) return
        repository.doubleTapReelLike(reelId)
        val after = repository.reels.value.firstOrNull { it.id == reelId }
        if (before != null && !before.isLiked && after?.isLiked == true) {
            dispatchReelLikeNotification(after)
        }
    }

    fun toggleReelFollow(reelId: String) {
        repository.toggleReelFollow(reelId)
    }

    fun toggleReelSave(reelId: String) {
        repository.toggleReelSave(reelId)
    }

    fun openReelComments(reel: Reel) {
        val resolved = repository.reels.value.firstOrNull { it.id == reel.id } ?: reel
        val blockedFiltered = resolved.copy(
            comments = resolved.comments.filterNot { repository.isUserBlocked(it.authorName) }
        )
        _commentingReel.value = blockedFiltered
        startObservingReelComments(reel.id)
    }

    fun closeReelComments() {
        activeReelCommentsJob?.cancel()
        activeReelCommentsJob = null
        _commentingReel.value = null
        _reelCommentsSyncState.value = CommentsSyncState.LocalOnly
    }

    fun refreshActiveReelCommentsSync() {
        val activeReel = _commentingReel.value ?: return
        _currentAuthUserId.value = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
        startObservingReelComments(activeReel.id)
    }

    private fun startObservingReelComments(reelId: String) {
        activeReelCommentsJob?.cancel()
        val service = firestoreCommentService
        if (service == null) {
            _reelCommentsSyncState.value = CommentsSyncState.LocalOnly
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        if (uid == null) {
            _reelCommentsSyncState.value = CommentsSyncState.AuthRequired
            return
        }

        val firestoreKey = "reel_$reelId"
        _reelCommentsSyncState.value = CommentsSyncState.Syncing
        activeReelCommentsJob = viewModelScope.launch {
            service.observeComments(firestoreKey).collect { result ->
                result.onSuccess { remoteList ->
                    val mapped = remoteList
                        .filterNot { repository.isUserBlocked(it.authorName) }
                        .map { fc ->
                            Comment(
                                id = fc.id,
                                authorName = fc.authorName,
                                authorAvatarUrl = fc.authorAvatarUrl.ifBlank {
                                    "https://i.pravatar.cc/150?u=${fc.authorName}"
                                },
                                text = fc.text,
                                timeAgo = formatCommentTimestamp(fc.createdAt?.toDate()),
                                likesCount = fc.likesCount.toInt(),
                                reactions = fc.reactions,
                                userId = fc.userId,
                                syncedToCloud = true,
                                postId = fc.postId.ifBlank { firestoreKey },
                                createdAt = fc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    repository.syncRemoteReelComments(reelId, mapped)
                    val refreshed = repository.reels.value.firstOrNull { it.id == reelId }
                    if (refreshed != null) {
                        _commentingReel.value = refreshed
                    }
                    _reelCommentsSyncState.value = CommentsSyncState.Synced
                }.onFailure { err ->
                    _reelCommentsSyncState.value = CommentsSyncState.Error(
                        err.message ?: "Failed to sync reel comments from Firestore"
                    )
                }
            }
        }
    }

    fun addReelComment(reelId: String, text: String) {
        val cleanText = text.trim()
        if (cleanText.isBlank() || cleanText.length > 1000) return
        val targetReel = repository.reels.value.firstOrNull { it.id == reelId }
            ?: _commentingReel.value?.takeIf { it.id == reelId }
        val service = firestoreCommentService
        val uid = service?.currentUserId()

        if (service != null && uid != null) {
            val commentId = "cmt_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val inserted = repository.addReelComment(
                reelId = reelId,
                commentText = cleanText,
                commentId = commentId,
                userId = uid,
                syncedToCloud = false
            ) ?: return

            syncCommentingReelFromRepo(reelId, fallbackAppend = inserted)

            val firestoreKey = "reel_$reelId"
            viewModelScope.launch {
                val result = service.addComment(
                    postId = firestoreKey,
                    authorName = inserted.authorName,
                    authorAvatarUrl = inserted.authorAvatarUrl,
                    text = cleanText,
                    commentId = commentId
                )
                result.onSuccess {
                    repository.markReelCommentSynced(reelId, commentId, uid)
                    _commentingReel.update { active ->
                        if (active != null && active.id == reelId) {
                            active.copy(
                                comments = active.comments.map { c ->
                                    if (c.id == commentId) c.copy(userId = uid, syncedToCloud = true) else c
                                }
                            )
                        } else active
                    }
                    _reelCommentsSyncState.value = CommentsSyncState.Synced
                    if (targetReel != null) {
                        dispatchReelCommentNotification(targetReel, cleanText)
                    }
                }.onFailure { err ->
                    _reelCommentsSyncState.value = CommentsSyncState.Error(
                        err.message ?: "Unable to persist reel comment to Firestore"
                    )
                }
            }
        } else {
            val inserted = repository.addReelComment(reelId, cleanText) ?: return
            syncCommentingReelFromRepo(reelId, fallbackAppend = inserted)
            if (targetReel != null) {
                dispatchReelCommentNotification(targetReel, cleanText)
            }
        }
    }

    private fun syncCommentingReelFromRepo(reelId: String, fallbackAppend: Comment? = null) {
        val fromRepo = repository.reels.value.firstOrNull { it.id == reelId }
        if (fromRepo != null) {
            if (_commentingReel.value?.id == reelId) {
                _commentingReel.value = fromRepo
            }
        } else if (fallbackAppend != null) {
            _commentingReel.update { active ->
                if (active != null && active.id == reelId) {
                    active.copy(
                        comments = active.comments + fallbackAppend,
                        commentsCount = active.commentsCount + 1
                    )
                } else active
            }
        }
    }

    private val _searchedUsers = MutableStateFlow<List<FirestoreUser>>(FirestoreUserService.SEED_USERS)
    val searchedUsers: StateFlow<List<FirestoreUser>> = _searchedUsers.asStateFlow()

    private val _isSearchingFirestore = MutableStateFlow(false)
    val isSearchingFirestore: StateFlow<Boolean> = _isSearchingFirestore.asStateFlow()

    init {
        viewModelScope.launch {
            repository.conversations.collect { convList ->
                val active = _activeConversation.value
                if (active != null) {
                    val updated = convList.firstOrNull { it.id == active.id }
                    if (updated != null) {
                        _activeConversation.value = updated
                    } else if (repository.isUserBlocked(active.participantUsername)) {
                        _activeConversation.value = repository.getRawConversationById(active.id)
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.posts.collect { postList ->
                val activePost = _commentingPost.value
                if (activePost != null) {
                    val updated = postList.firstOrNull { it.id == activePost.id }
                    if (updated != null) {
                        _commentingPost.value = updated
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.blockedUsernames.collect { blocked ->
                val blockedLower = blocked.map { it.lowercase() }.toSet()
                _searchedUsers.update { list ->
                    list.filterNot { blockedLower.contains(it.username.lowercase()) }
                }
                _hashtagSearchState.update { state ->
                    if (state is HashtagSearchState.Results) {
                        state.copy(
                            posts = state.posts.filterNot { blockedLower.contains(it.authorName.lowercase()) }
                        )
                    } else state
                }
                _commentingPost.value?.let { activePost ->
                    if (blockedLower.contains(activePost.authorName.lowercase())) {
                        closeComments()
                    } else {
                        _commentingPost.value = activePost.copy(
                            comments = activePost.comments.filterNot {
                                blockedLower.contains(it.authorName.lowercase())
                            }
                        )
                    }
                }
                _commentingReel.value?.let { activeReel ->
                    if (blockedLower.contains(activeReel.authorUsername.lowercase())) {
                        closeReelComments()
                    } else {
                        _commentingReel.value = activeReel.copy(
                            comments = activeReel.comments.filterNot {
                                blockedLower.contains(it.authorName.lowercase())
                            }
                        )
                    }
                }
                _selectedStory.value?.let { story ->
                    if (blockedLower.contains(story.username.lowercase())) {
                        closeStory()
                    }
                }
            }
        }
        viewModelScope.launch {
            NotificationHelper.realtimeEvents.collect { event ->
                if (repository.isUserBlocked(event.sender)) return@collect
                val isViewingActiveChat = event.type.equals(NotificationHelper.TYPE_MESSAGE, ignoreCase = true) &&
                    _isMessagesOpen.value &&
                    !event.targetId.isNullOrBlank() &&
                    _activeConversation.value?.id == event.targetId
                if (!isViewingActiveChat) {
                    showInAppNotificationBanner(event)
                }
                if (!event.id.startsWith("cloud_")) {
                    val mappedType = when (event.type.lowercase()) {
                        NotificationHelper.TYPE_LIKE, NotificationHelper.TYPE_STORY_REACTION -> ActivityType.LIKE
                        NotificationHelper.TYPE_COMMENT -> ActivityType.COMMENT
                        NotificationHelper.TYPE_FOLLOW -> ActivityType.FOLLOW
                        else -> null
                    }
                    if (mappedType != null) {
                        val isStoryReaction = event.type.equals(NotificationHelper.TYPE_STORY_REACTION, ignoreCase = true)
                        val actionText = when {
                            isStoryReaction -> event.body.ifBlank { "reacted to your story." }
                            mappedType == ActivityType.LIKE -> "liked your post."
                            mappedType == ActivityType.COMMENT -> "commented on your post:"
                            mappedType == ActivityType.FOLLOW -> "started following you."
                            else -> "mentioned you."
                        }
                        repository.prependRealtimeActivity(
                            ActivityItem(
                                id = event.id,
                                username = event.sender,
                                userAvatarUrl = event.senderAvatarUrl.ifBlank {
                                    "https://i.pravatar.cc/150?u=${event.sender}"
                                },
                                actionText = actionText,
                                timeAgo = "Just now",
                                section = "Today",
                                type = mappedType,
                                targetPostImageUrl = event.postImageUrl,
                                commentSnippet = if (mappedType == ActivityType.COMMENT) event.body else null,
                                isFollowing = if (mappedType == ActivityType.FOLLOW) isFollowingUsername(event.sender) else false,
                                targetId = event.targetId,
                                isRead = false,
                                syncedToCloud = false
                            )
                        )
                    }
                }
            }
        }
        runCatching {
            FirebaseAuth.getInstance().addAuthStateListener { auth ->
                val uid = auth.currentUser?.uid
                _currentAuthUserId.value = uid
                _commentingPost.value?.let { activePost ->
                    startObservingPostComments(activePost.id)
                }
                startObservingActiveStories(uid)
                startObservingFollowingState(uid)
                startObservingBlockedUsers(uid)
                startObservingCloudNotifications(uid)
                startObservingPostLikes(uid)
                _viewingUserProfile.value?.let { viewed ->
                    startObservingViewedUser(viewed)
                }
                startObservingConversations(uid)
                if (uid != null) {
                    refreshTrendingHashtags()
                }
            }
        }
    }

    private var activeChatMessagesJob: Job? = null
    private var remoteConversationsJob: Job? = null
    private var activePostCommentsJob: Job? = null
    private var activeReelCommentsJob: Job? = null
    private var activeStoriesJob: Job? = null
    private var activeStoryReactionsJob: Job? = null
    private var followingRecordsJob: Job? = null
    private var hashtagSearchJob: Job? = null
    private var blockedRecordsJob: Job? = null
    private var currentUserProfileJob: Job? = null
    private var currentUserRemotePostsJob: Job? = null
    private var viewedUserJob: Job? = null
    private var viewedUserBlockedByTargetJob: Job? = null
    private var viewedUserRemotePostsJob: Job? = null
    private var cloudNotificationsJob: Job? = null
    private var userLikesJob: Job? = null
    private var postLikeCountersJob: Job? = null
    private var latestRemoteLikedMap: Map<String, Boolean> = emptyMap()
    private var latestRemoteCounters: Map<String, Int> = emptyMap()
    private var bannerDismissJob: Job? = null
    private var seenCloudNotificationIds = emptySet<String>()
    private var hasLoadedInitialCloudNotifications = false

    fun refreshMessagesSync() {
        val service = firestoreService
        if (service == null) {
            _messagesSyncState.value = MessagesSyncState.LocalOnly
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        startObservingConversations(uid)
        _activeConversation.value?.let { openChat(it) }
    }

    fun prepareForSignOut() {
        activeChatMessagesJob?.cancel()
        activeChatMessagesJob = null
        remoteConversationsJob?.cancel()
        remoteConversationsJob = null
        activePostCommentsJob?.cancel()
        activePostCommentsJob = null
        activeReelCommentsJob?.cancel()
        activeReelCommentsJob = null
        activeStoriesJob?.cancel()
        activeStoriesJob = null
        followingRecordsJob?.cancel()
        followingRecordsJob = null
        blockedRecordsJob?.cancel()
        blockedRecordsJob = null
        currentUserProfileJob?.cancel()
        currentUserProfileJob = null
        currentUserRemotePostsJob?.cancel()
        currentUserRemotePostsJob = null
        viewedUserJob?.cancel()
        viewedUserJob = null
        viewedUserBlockedByTargetJob?.cancel()
        viewedUserBlockedByTargetJob = null
        viewedUserRemotePostsJob?.cancel()
        viewedUserRemotePostsJob = null
        cloudNotificationsJob?.cancel()
        cloudNotificationsJob = null
        userLikesJob?.cancel()
        userLikesJob = null
        postLikeCountersJob?.cancel()
        postLikeCountersJob = null
        hashtagSearchJob?.cancel()
        hashtagSearchJob = null
        creatorRewardsJob?.cancel()
        creatorRewardsJob = null
        adminPanelJob?.cancel()
        adminPanelJob = null
    }

    fun dismissMessageSendError() {
        _messageSendError.value = null
    }

    private fun startObservingConversations(uid: String?) {
        remoteConversationsJob?.cancel()
        val service = firestoreService
        if (service == null) {
            _messagesSyncState.value = MessagesSyncState.LocalOnly
            return
        }
        if (uid == null) {
            _messagesSyncState.value = MessagesSyncState.AuthRequired
            return
        }
        _messagesSyncState.value = MessagesSyncState.Syncing
        remoteConversationsJob = viewModelScope.launch {
            val ownPubKey = e2eeManager.getPublicKeyBase64(uid)
            service.observeConversations(uid).collect { result ->
                result.onSuccess { remoteConvs ->
                    val knownUsers = (_searchedUsers.value + _followingUsers.value + FirestoreUserService.SEED_USERS)
                        .associateBy { it.id }
                    val knownByUsername = (_searchedUsers.value + _followingUsers.value + FirestoreUserService.SEED_USERS)
                        .associateBy { it.username.lowercase() }
                    val blockedIds = _blockedUserRecords.value.map { it.targetUserId }.toSet()
                    val mapped = remoteConvs.mapNotNull { fc ->
                        val otherIndex = fc.participantIds.indexOfFirst { it != uid }.takeIf { it >= 0 }
                            ?: if (fc.participantIds.size > 1) 1 else 0
                        val otherUid = fc.participantIds.getOrNull(otherIndex) ?: ""
                        val otherUsernameFromList = fc.participantUsernames.getOrNull(otherIndex)
                            ?: fc.participantUsernames.firstOrNull { !it.equals(userProfile.value.username, ignoreCase = true) }
                            ?: fc.participantUsernames.firstOrNull()
                            ?: "user"
                        val matchedUser = knownUsers[otherUid] ?: knownByUsername[otherUsernameFromList.lowercase()]
                        val resolvedUsername = matchedUser?.username ?: otherUsernameFromList
                        if (repository.isUserBlocked(resolvedUsername) ||
                            (otherUid.isNotBlank() && blockedIds.contains(otherUid))
                        ) {
                            return@mapNotNull null
                        }
                        val resolvedName = matchedUser?.displayName?.ifBlank { resolvedUsername } ?: resolvedUsername
                        val avatarFromList = fc.participantAvatarUrls.getOrNull(otherIndex)?.ifBlank { null }
                        val resolvedAvatar = avatarFromList
                            ?: matchedUser?.avatarUrl?.ifBlank { null }
                            ?: "https://i.pravatar.cc/150?u=$resolvedUsername"
                        val peerPubKey = fc.participantPublicKeys[otherUid]?.takeIf { it.isNotBlank() }
                            ?: matchedUser?.e2eePublicKey?.takeIf { it.isNotBlank() }
                            ?: if (otherUid.isNotBlank()) e2eeManager.getPublicKeyBase64(otherUid) else ""
                        val decryptedRaw = if (
                            fc.isEncrypted &&
                            fc.lastMessageCiphertext.isNotBlank() &&
                            fc.lastMessageIv.isNotBlank() &&
                            peerPubKey.isNotBlank()
                        ) {
                            val senderUidForLast = fc.lastMessageSenderId.ifBlank { uid }
                            e2eeManager.decryptMessage(
                                ciphertextBase64 = fc.lastMessageCiphertext,
                                ivBase64 = fc.lastMessageIv,
                                myOwnerId = uid,
                                peerPublicKeyBase64 = peerPubKey,
                                conversationId = fc.id,
                                senderId = senderUidForLast
                            ).getOrElse { EndToEndEncryptionManager.OPAQUE_CIPHER_LABEL }
                        } else {
                            fc.lastMessage
                        }
                        val (decryptedPreview, _) = SharedPostMessageCodec.decodeWirePayload(decryptedRaw)
                        val safetyNumber = if (peerPubKey.isNotBlank()) {
                            e2eeManager.computeSafetyNumber(ownPubKey, peerPubKey)
                        } else ""
                        val timeFormatted = fc.lastMessageTime?.toDate()?.let {
                            java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(it)
                        } ?: "Just now"
                        val isUnread = fc.lastMessageSenderId.isNotBlank() &&
                            fc.lastMessageSenderId != uid &&
                            _activeConversation.value?.id != fc.id &&
                            (fc.lastMessage.isNotBlank() || fc.lastMessageCiphertext.isNotBlank())
                        Conversation(
                            id = fc.id,
                            participantUsername = resolvedUsername,
                            participantName = resolvedName,
                            participantAvatarUrl = resolvedAvatar,
                            isOnline = true,
                            lastMessage = decryptedPreview,
                            lastMessageTime = timeFormatted,
                            unreadCount = if (isUnread) 1 else 0,
                            messages = emptyList(),
                            participantId = otherUid,
                            syncedToCloud = true,
                            isEncrypted = true,
                            peerPublicKey = peerPubKey,
                            safetyNumber = safetyNumber
                        )
                    }
                    repository.syncRemoteConversations(mapped)
                    _messagesSyncState.value = MessagesSyncState.Synced
                }.onFailure { err ->
                    _messagesSyncState.value = MessagesSyncState.Error(
                        err.message ?: "Failed to sync conversations from Firestore"
                    )
                }
            }
        }
    }

    fun openMessages() {
        _isMessagesOpen.value = true
        refreshMessagesSync()
    }

    fun closeMessages() {
        activeChatMessagesJob?.cancel()
        activeChatMessagesJob = null
        _isMessagesOpen.value = false
        _activeConversation.value = null
        _messageSendError.value = null
    }

    fun openChat(conversation: Conversation) {
        val currentOwnerId = firestoreService?.currentUserId() ?: "local_device"
        val ownPubKey = e2eeManager.getPublicKeyBase64(currentOwnerId)
        val initialPeerKey = conversation.peerPublicKey.ifBlank {
            val peerId = conversation.participantId.ifBlank { conversation.participantUsername }
            e2eeManager.getPublicKeyBase64(peerId)
        }
        val initialSafety = if (initialPeerKey.isNotBlank()) {
            e2eeManager.computeSafetyNumber(ownPubKey, initialPeerKey)
        } else conversation.safetyNumber
        if (initialPeerKey.isNotBlank() || initialSafety.isNotBlank()) {
            repository.updateConversationEncryptionInfo(
                conversationId = conversation.id,
                peerPublicKey = initialPeerKey,
                safetyNumber = initialSafety
            )
        }
        _activeConversation.value = repository.getRawConversationById(conversation.id) ?: conversation.copy(
            isEncrypted = true,
            peerPublicKey = initialPeerKey,
            safetyNumber = initialSafety
        )
        _messageSendError.value = null
        repository.markConversationRead(conversation.id)

        val service = firestoreService ?: return
        val currentUid = service.currentUserId() ?: return

        // Start listening to real-time Firestore encrypted messages for this conversation
        activeChatMessagesJob?.cancel()
        activeChatMessagesJob = viewModelScope.launch {
            val remotePeerKey = conversation.participantId.takeIf { it.isNotBlank() }?.let { pid ->
                firestoreUserService?.fetchUserPublicKey(pid)
            }
            val resolvedPeerKey = remotePeerKey ?: initialPeerKey
            val resolvedSafety = if (resolvedPeerKey.isNotBlank()) {
                e2eeManager.computeSafetyNumber(ownPubKey, resolvedPeerKey)
            } else initialSafety
            if (resolvedPeerKey.isNotBlank()) {
                repository.updateConversationEncryptionInfo(conversation.id, resolvedPeerKey, resolvedSafety)
                repository.getRawConversationById(conversation.id)?.let { updated ->
                    _activeConversation.value = updated
                }
            }

            var syncedCloudMessageIds = emptySet<String>()
            service.observeMessages(conversation.id).collect { result ->
                result.onSuccess { fMessages ->
                    val myUsername = userProfile.value.username
                    val unreadIncomingIds = mutableListOf<String>()
                    val latestPeerSenderKey = fMessages.lastOrNull {
                        it.senderId != currentUid &&
                            !it.senderUsername.equals(myUsername, ignoreCase = true) &&
                            it.senderPublicKey.isNotBlank()
                    }?.senderPublicKey
                    var livePeerKey = repository.getRawConversationById(conversation.id)?.peerPublicKey
                        ?.takeIf { it.isNotBlank() }
                        ?: resolvedPeerKey
                    if (!latestPeerSenderKey.isNullOrBlank() && latestPeerSenderKey != livePeerKey) {
                        livePeerKey = latestPeerSenderKey
                        val updatedSafety = e2eeManager.computeSafetyNumber(ownPubKey, livePeerKey)
                        repository.updateConversationEncryptionInfo(conversation.id, livePeerKey, updatedSafety)
                    }

                    val directMessages = fMessages.mapNotNull { fm ->
                        val senderResolved = fm.senderUsername.ifBlank { conversation.participantUsername }
                        val isMe = (fm.senderId == currentUid) ||
                            fm.senderUsername.equals(myUsername, ignoreCase = true)
                        if (!isMe && repository.isUserBlocked(senderResolved)) {
                            return@mapNotNull null
                        }
                        if (!isMe && !fm.read && fm.id.isNotBlank()) {
                            unreadIncomingIds.add(fm.id)
                        }
                        val timeStr = fm.createdAt?.toDate()?.let {
                            java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(it)
                        } ?: "Just now"

                        val hasCipher = fm.ciphertext.isNotBlank() && fm.iv.isNotBlank()
                        val rawDecoded = if (hasCipher) {
                            val peerKeyForMsg = if (isMe) {
                                livePeerKey
                            } else {
                                fm.senderPublicKey.ifBlank { livePeerKey }
                            }
                            e2eeManager.decryptMessage(
                                ciphertextBase64 = fm.ciphertext,
                                ivBase64 = fm.iv,
                                myOwnerId = currentUid,
                                peerPublicKeyBase64 = peerKeyForMsg,
                                conversationId = conversation.id,
                                senderId = fm.senderId.ifBlank { currentUid }
                            ).getOrElse {
                                "🔒 Encrypted message (unable to decrypt with current key)"
                            }
                        } else {
                            fm.text
                        }
                        val (displayText, sharedPostAttachment) = SharedPostMessageCodec.decodeWirePayload(rawDecoded)

                        val seenTimeStr = fm.readAt?.toDate()?.let {
                            java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(it)
                        } ?: if (fm.read) timeStr else ""

                        DirectMessage(
                            id = fm.id,
                            senderUsername = fm.senderUsername.ifBlank { conversation.participantUsername },
                            text = displayText,
                            timestamp = timeStr,
                            isMe = isMe,
                            isSeen = fm.read,
                            seenAt = seenTimeStr,
                            readStatus = fm.read,
                            isEncrypted = hasCipher,
                            encryptionVersion = fm.encryptionVersion.ifBlank {
                                if (hasCipher) EndToEndEncryptionManager.PROTOCOL_VERSION else ""
                            },
                            ciphertextPreview = fm.ciphertext.take(24),
                            sharedPost = sharedPostAttachment,
                            reactions = fm.reactions
                        )
                    }
                    val incomingIds = fMessages.map { it.id }.filter { it.isNotBlank() }.toSet()
                    val removedRemoteIds = syncedCloudMessageIds - incomingIds
                    for (removedId in removedRemoteIds) {
                        repository.deleteMessage(conversation.id, removedId)
                    }
                    syncedCloudMessageIds = incomingIds

                    if (directMessages.isNotEmpty()) {
                        repository.syncRemoteMessages(conversation.id, directMessages)
                        repository.markConversationRead(conversation.id)
                    }
                    if (directMessages.isNotEmpty() || removedRemoteIds.isNotEmpty()) {
                        _activeConversation.value = repository.getRawConversationById(conversation.id)
                    }
                    if (unreadIncomingIds.isNotEmpty()) {
                        launch {
                            service.markMessagesAsRead(conversation.id, unreadIncomingIds)
                        }
                    }
                }.onFailure { err ->
                    _messageSendError.value = err.message ?: "Failed to load real-time messages"
                }
            }
        }
    }

    fun closeChat() {
        activeChatMessagesJob?.cancel()
        activeChatMessagesJob = null
        _activeConversation.value = null
        _messageSendError.value = null
    }

    fun openChatWithUser(username: String) {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank()) return
        if (repository.isUserBlocked(clean)) return
        if (_viewingUserProfile.value.equals(clean, ignoreCase = true) && _isBlockedByViewedUser.value) return
        val candidate = resolveUserProfileCandidate(clean)
        startConversationWithFirestoreUser(candidate)
    }

    fun startConversationWithFirestoreUser(user: FirestoreUser) {
        startOrSendConversationMessage(
            user = user,
            initialMessage = null,
            openChatUi = true
        )
    }

    private fun startOrSendConversationMessage(
        user: FirestoreUser,
        initialMessage: String?,
        openChatUi: Boolean,
        initialSharedPost: SharedPostAttachment? = null
    ) {
        val cleanUsername = user.username.trim().removePrefix("@")
        if (cleanUsername.isBlank()) return
        if (repository.isUserBlocked(cleanUsername)) return
        if (_viewingUserProfile.value.equals(cleanUsername, ignoreCase = true) && _isBlockedByViewedUser.value) return

        val service = firestoreService
        val currentUid = service?.currentUserId()
        val targetId = FirestoreUserService.canonicalTargetUserId(user.id, cleanUsername)
        val cloudConvId = if (currentUid != null) {
            FirestoreDirectMessageService.getDeterministicConversationId(currentUid, targetId)
        } else null
        val ownOwnerId = currentUid ?: "local_device"
        val ownPubKey = e2eeManager.getPublicKeyBase64(ownOwnerId)
        val peerPubKey = user.e2eePublicKey.trim().ifBlank {
            e2eeManager.getPublicKeyBase64(targetId)
        }
        val safetyNumber = e2eeManager.computeSafetyNumber(ownPubKey, peerPubKey)

        val conv = repository.getOrCreateConversationForUser(
            username = cleanUsername,
            name = user.displayName.ifBlank { cleanUsername },
            avatarUrl = user.avatarUrl,
            participantId = targetId,
            conversationIdOverride = cloudConvId,
            peerPublicKey = peerPubKey,
            safetyNumber = safetyNumber
        )
        if (openChatUi) {
            openMessages()
            openChat(conv)
        }

        if (service == null || currentUid == null) {
            if (!initialMessage.isNullOrBlank()) {
                sendDirectMessageInternal(conv.id, initialMessage, initialSharedPost)
            }
            return
        }

        val own = userProfile.value
        viewModelScope.launch {
            val matchedRemoteUser = if (targetId.startsWith("user_")) {
                firestoreUserService?.findUserByUsername(cleanUsername)
            } else null
            val finalTargetId = matchedRemoteUser?.id?.takeIf {
                it.isNotBlank() && FirestoreUserService.isValidId(it)
            } ?: targetId
            val finalConvId = if (finalTargetId != targetId) {
                FirestoreDirectMessageService.getDeterministicConversationId(currentUid, finalTargetId)
            } else {
                conv.id
            }
            val finalPeerAvatar = matchedRemoteUser?.avatarUrl?.ifBlank { user.avatarUrl } ?: user.avatarUrl
            val finalPeerName = matchedRemoteUser?.displayName?.ifBlank { user.displayName } ?: user.displayName
            val remotePeerKey = matchedRemoteUser?.e2eePublicKey?.takeIf { it.isNotBlank() }
                ?: firestoreUserService?.fetchUserPublicKey(finalTargetId)
                ?: peerPubKey
            val refreshedSafety = e2eeManager.computeSafetyNumber(ownPubKey, remotePeerKey)
            val targetConv = if (finalConvId != conv.id) {
                val upgraded = repository.getOrCreateConversationForUser(
                    username = cleanUsername,
                    name = finalPeerName.ifBlank { cleanUsername },
                    avatarUrl = finalPeerAvatar,
                    participantId = finalTargetId,
                    conversationIdOverride = finalConvId,
                    peerPublicKey = remotePeerKey,
                    safetyNumber = refreshedSafety
                )
                if (openChatUi && _activeConversation.value?.id == conv.id) {
                    openChat(upgraded)
                }
                upgraded
            } else {
                repository.updateConversationEncryptionInfo(conv.id, remotePeerKey, refreshedSafety)
                if (openChatUi && _activeConversation.value?.id == conv.id) {
                    _activeConversation.value = repository.getRawConversationById(conv.id)
                }
                conv
            }
            val keysMap = mapOf(
                currentUid to ownPubKey,
                finalTargetId to remotePeerKey
            )
            service.ensureConversation(
                conversationId = targetConv.id,
                recipientId = finalTargetId,
                recipientUsername = cleanUsername,
                recipientAvatarUrl = finalPeerAvatar,
                senderUsernameOverride = own.username,
                senderAvatarUrl = own.avatarUrl,
                participantPublicKeys = keysMap,
                isEncrypted = true
            ).onFailure { err ->
                _messageSendError.value = err.message ?: "Unable to sync conversation with Firestore"
            }
            if (!initialMessage.isNullOrBlank()) {
                sendDirectMessageInternal(targetConv.id, initialMessage, initialSharedPost)
            }
        }
    }

    fun openSendPostToDm(post: Post) {
        _postToShareViaDm.value = post
    }

    fun closeSendPostToDm() {
        _postToShareViaDm.value = null
    }

    fun sendPostViaDirectMessage(post: Post, targetUser: FirestoreUser, note: String = "") {
        val payload = SharedPostMessageCodec.buildReadableSummary(post, note)
        val attachment = SharedPostMessageCodec.fromPost(post, note)
        _postToShareViaDm.value = null
        startOrSendConversationMessage(
            user = targetUser,
            initialMessage = payload,
            openChatUi = true,
            initialSharedPost = attachment
        )
    }

    fun sendPostInConversation(conversationId: String, post: Post, note: String = "") {
        val payload = SharedPostMessageCodec.buildReadableSummary(post, note)
        val attachment = SharedPostMessageCodec.fromPost(post, note)
        sendDirectMessageInternal(conversationId, payload, attachment)
    }

    fun getOwnPublicKeyFingerprint(): String {
        val ownerId = firestoreService?.currentUserId() ?: "local_device"
        val pubKey = e2eeManager.getPublicKeyBase64(ownerId)
        return e2eeManager.computeKeyFingerprint(pubKey)
    }

    fun verifyConversationSafetyKey(conversationId: String, verified: Boolean = true) {
        repository.markConversationKeyVerified(conversationId, verified)
        if (_activeConversation.value?.id == conversationId) {
            _activeConversation.value = repository.getRawConversationById(conversationId)
        }
    }

    fun rotateOwnEncryptionKey(conversationId: String? = null) {
        val currentUid = firestoreService?.currentUserId()
        val ownerId = currentUid ?: "local_device"
        val newPubKey = e2eeManager.rotateIdentityKeyPair(ownerId)

        val targetConvId = conversationId ?: _activeConversation.value?.id
        if (targetConvId != null) {
            val conv = repository.getRawConversationById(targetConvId)
            val peerKey = conv?.peerPublicKey?.ifBlank { null }
                ?: conv?.participantId?.ifBlank { null }?.let { e2eeManager.getPublicKeyBase64(it) }
                ?: ""
            if (peerKey.isNotBlank()) {
                val updatedSafety = e2eeManager.computeSafetyNumber(newPubKey, peerKey)
                repository.updateConversationEncryptionInfo(targetConvId, peerKey, updatedSafety)
                repository.markConversationKeyVerified(targetConvId, false)
                if (_activeConversation.value?.id == targetConvId) {
                    _activeConversation.value = repository.getRawConversationById(targetConvId)
                }
            }
        }

        if (currentUid != null) {
            val profile = userProfile.value
            viewModelScope.launch {
                firestoreUserService?.ensureCurrentUserProfile(
                    username = profile.username,
                    displayName = profile.displayName,
                    avatarUrl = profile.avatarUrl,
                    bio = profile.bio,
                    initialFollowersCount = profile.followersCount,
                    initialFollowingCount = _followedUsernames.value.size,
                    e2eePublicKey = newPubKey
                )
            }
        }
    }

    fun toggleMessageReaction(conversationId: String, messageId: String, emoji: String) {
        val service = firestoreService
        val currentUid = service?.currentUserId()
        val actorKey = currentUid ?: userProfile.value.username
        val previousEmoji = repository.getRawConversationById(conversationId)
            ?.messages?.firstOrNull { it.id == messageId }
            ?.reactions?.get(actorKey) ?: ""

        repository.toggleMessageReaction(
            conversationId = conversationId,
            messageId = messageId,
            actorKey = actorKey,
            emoji = emoji
        )
        conversations.value.firstOrNull { it.id == conversationId }?.let {
            _activeConversation.value = it
        }

        if (service != null && currentUid != null) {
            viewModelScope.launch {
                service.toggleMessageReaction(
                    conversationId = conversationId,
                    messageId = messageId,
                    emoji = emoji
                ).onFailure { err ->
                    // Revert optimistic reaction update when Firestore rejects the write
                    repository.toggleMessageReaction(
                        conversationId = conversationId,
                        messageId = messageId,
                        actorKey = actorKey,
                        emoji = previousEmoji
                    )
                    conversations.value.firstOrNull { it.id == conversationId }?.let {
                        _activeConversation.value = it
                    }
                    _messageSendError.value = err.message ?: "Unable to update message reaction"
                }
            }
        }
    }

    fun deleteDirectMessage(conversationId: String, messageId: String) {
        val removed = repository.deleteMessage(conversationId, messageId)
        if (_activeConversation.value?.id == conversationId) {
            _activeConversation.value = repository.getRawConversationById(conversationId)
        }
        val service = firestoreService
        if (removed != null && removed.isMe && service != null && service.currentUserId() != null) {
            viewModelScope.launch {
                service.deleteMessage(conversationId, messageId).onFailure { err ->
                    _messageSendError.value = err.message ?: "Failed to unsend message from Firestore"
                }
            }
        }
    }

    val firestoreUserService: FirestoreUserService? by lazy {
        runCatching {
            val app = com.example.InstagramApplication.instance
            FirestoreUserService.create(app)
        }.getOrNull()
    }

    fun refreshFollowSync() {
        val service = firestoreUserService
        if (service == null) {
            _followSyncState.value = FollowSyncState.LocalOnly
            _profileSyncState.value = ProfileSyncState.LocalOnly
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        startObservingFollowingState(uid)
    }

    fun refreshProfileSync() {
        refreshFollowSync()
    }

    private fun startObservingFollowingState(uid: String?) {
        followingRecordsJob?.cancel()
        currentUserProfileJob?.cancel()
        currentUserRemotePostsJob?.cancel()
        val service = firestoreUserService
        if (service == null) {
            _followSyncState.value = FollowSyncState.LocalOnly
            _profileSyncState.value = ProfileSyncState.LocalOnly
            return
        }
        if (uid == null) {
            _followSyncState.value = FollowSyncState.AuthRequired
            _profileSyncState.value = ProfileSyncState.AuthRequired
            _currentUserFirestorePosts.value = emptyList()
            _isLoadingProfilePosts.value = false
            return
        }
        _followSyncState.value = FollowSyncState.Syncing
        _profileSyncState.value = ProfileSyncState.Syncing
        _isLoadingProfilePosts.value = true

        viewModelScope.launch {
            service.seedInitialUsers()
            val profile = userProfile.value
            val ownPubKey = e2eeManager.getPublicKeyBase64(uid)
            service.ensureCurrentUserProfile(
                username = profile.username,
                displayName = profile.displayName,
                avatarUrl = profile.avatarUrl,
                bio = profile.bio,
                initialFollowersCount = profile.followersCount,
                initialFollowingCount = 0,
                e2eePublicKey = ownPubKey
            )
        }

        followingRecordsJob = viewModelScope.launch {
            service.observeFollowingRecords().collect { result ->
                result.onSuccess { records ->
                    val seedLookup = (FirestoreUserService.SEED_USERS + _searchedUsers.value)
                        .associateBy { it.username.lowercase() }
                    val mapped = records.map { rec ->
                        val known = seedLookup[rec.targetUsername.lowercase()]
                        FirestoreUser(
                            id = rec.targetUserId,
                            username = rec.targetUsername,
                            displayName = rec.targetDisplayName.ifBlank { known?.displayName ?: rec.targetUsername },
                            avatarUrl = rec.targetAvatarUrl.ifBlank {
                                known?.avatarUrl ?: "https://i.pravatar.cc/150?u=${rec.targetUsername}"
                            },
                            bio = known?.bio ?: "",
                            followersCount = known?.followersCount ?: 0,
                            followingCount = known?.followingCount ?: 0,
                            isFollowing = true
                        )
                    }
                    _followingUsers.value = mapped
                    val usernames = mapped.map { it.username }.toSet()
                    _followedUsernames.value = usernames
                    repository.syncSuggestedFollowingState(usernames)
                    repository.setFollowingCount(mapped.size)

                    _searchedUsers.update { list ->
                        list.map { u ->
                            u.copy(isFollowing = usernames.any { it.equals(u.username, ignoreCase = true) })
                        }
                    }
                    _viewedUserProfileData.update { current ->
                        current?.copy(
                            isFollowing = usernames.any { it.equals(current.username, ignoreCase = true) }
                        )
                    }
                    _followSyncState.value = FollowSyncState.Synced
                }.onFailure { err ->
                    _followSyncState.value = FollowSyncState.Error(
                        err.message ?: "Failed to sync following list"
                    )
                }
            }
        }

        currentUserProfileJob = viewModelScope.launch {
            service.observeCurrentUserProfile().collect { result ->
                result.onSuccess { remoteProfile ->
                    if (remoteProfile != null) {
                        repository.syncCloudUserProfile(
                            username = remoteProfile.username,
                            displayName = remoteProfile.displayName,
                            avatarUrl = remoteProfile.avatarUrl,
                            bio = remoteProfile.bio,
                            followersCount = remoteProfile.followersCount,
                            followingCount = remoteProfile.followingCount
                        )
                    }
                    _profileSyncState.value = ProfileSyncState.Synced
                }.onFailure { err ->
                    _profileSyncState.value = ProfileSyncState.Error(
                        err.message ?: "Failed to sync profile from Firestore"
                    )
                }
            }
        }

        val blockService = firestoreBlockService
        if (blockService != null && blockService.isUserSignedIn()) {
            currentUserRemotePostsJob = viewModelScope.launch {
                blockService.observeUserPosts(uid).collect { result ->
                    result.onSuccess { remoteList ->
                        val localById = repository.posts.value.associateBy { it.id }
                        val mapped = remoteList.map { rp ->
                            val localMatch = localById[rp.id]
                            val baseLiked = latestRemoteLikedMap[rp.id] ?: localMatch?.isLiked ?: false
                            val baseCount = latestRemoteCounters[rp.id] ?: rp.likesCount.toInt()
                            Post(
                                id = rp.id,
                                authorName = rp.authorName.ifBlank { userProfile.value.username },
                                authorAvatarUrl = rp.authorAvatarUrl.ifBlank {
                                    userProfile.value.avatarUrl
                                },
                                imageUrl = rp.imageUrl,
                                likesCount = baseCount.coerceAtLeast(0),
                                isLiked = baseLiked,
                                isSaved = localMatch?.isSaved ?: false,
                                caption = rp.caption,
                                comments = localMatch?.comments ?: emptyList(),
                                timeAgo = formatCommentTimestamp(rp.createdAt?.toDate()),
                                location = rp.location,
                                filterId = rp.filterId,
                                filterIntensity = rp.filterIntensity.toFloat().coerceIn(0f, 1f),
                                mediaType = rp.mediaType,
                                videoUrl = rp.videoUrl,
                                authorId = rp.userId
                            )
                        }
                        _currentUserFirestorePosts.value = mapped
                        _isLoadingProfilePosts.value = false
                        repository.syncCloudUserProfile(postsCount = mapped.size)
                    }.onFailure { err ->
                        _isLoadingProfilePosts.value = false
                        if (_profileSyncState.value !is ProfileSyncState.Error) {
                            _profileSyncState.value = ProfileSyncState.Error(
                                err.message ?: "Failed to load profile posts from Firestore"
                            )
                        }
                    }
                }
            }
        } else {
            _isLoadingProfilePosts.value = false
        }
    }

    fun searchFirestoreUsers(query: String) {
        viewModelScope.launch {
            _isSearchingFirestore.value = true
            val following = (_followedUsernames.value +
                repository.suggested.value.filter { it.isFollowing }.map { it.username }).toSet()
            firestoreUserService?.searchUsers(query, following)?.collect { list ->
                _searchedUsers.value = list.filterNot { repository.isUserBlocked(it.username) }
                _isSearchingFirestore.value = false
            } ?: run {
                val clean = query.trim().lowercase().removePrefix("@")
                val filtered = if (clean.isBlank()) {
                    FirestoreUserService.SEED_USERS
                } else {
                    FirestoreUserService.SEED_USERS.filter {
                        it.username.lowercase().contains(clean) || it.displayName.lowercase().contains(clean)
                    }
                }
                _searchedUsers.value = filtered
                    .filterNot { repository.isUserBlocked(it.username) }
                    .map { user ->
                        user.copy(isFollowing = following.any { it.equals(user.username, ignoreCase = true) })
                    }
                _isSearchingFirestore.value = false
            }
        }
    }

    fun isFollowingUsername(username: String): Boolean {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank()) return false
        return _followedUsernames.value.any { it.equals(clean, ignoreCase = true) } ||
            _searchedUsers.value.any { it.username.equals(clean, ignoreCase = true) && it.isFollowing } ||
            repository.suggested.value.any { it.username.equals(clean, ignoreCase = true) && it.isFollowing }
    }

    fun toggleFollowByUsername(username: String, candidate: FirestoreUser? = null) {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank() || clean.equals(userProfile.value.username, ignoreCase = true)) return
        if (repository.isUserBlocked(clean) || _isBlockedByViewedUser.value) return
        val resolved = candidate ?: resolveUserProfileCandidate(clean)
        toggleFollowUser(resolved)
    }

    fun toggleFollowUser(user: FirestoreUser) {
        val cleanUsername = user.username.trim().removePrefix("@")
        if (cleanUsername.isBlank() || cleanUsername.equals(userProfile.value.username, ignoreCase = true)) return
        if (repository.isUserBlocked(cleanUsername)) return
        if (_viewingUserProfile.value.equals(cleanUsername, ignoreCase = true) && _isBlockedByViewedUser.value) return

        val currentlyFollowing = user.isFollowing || isFollowingUsername(cleanUsername)
        val nextFollowing = !currentlyFollowing
        val diff = if (nextFollowing) 1 else -1

        _followedUsernames.update { current ->
            val filtered = current.filterNot { it.equals(cleanUsername, ignoreCase = true) }.toSet()
            if (nextFollowing) filtered + cleanUsername else filtered
        }

        _followingUsers.update { list ->
            val filtered = list.filterNot { it.username.equals(cleanUsername, ignoreCase = true) }
            if (nextFollowing) {
                listOf(
                    user.copy(
                        username = cleanUsername,
                        isFollowing = true,
                        followersCount = (user.followersCount + 1).coerceAtLeast(0)
                    )
                ) + filtered
            } else {
                filtered
            }
        }

        _searchedUsers.update { list ->
            list.map { u ->
                if (u.username.equals(cleanUsername, ignoreCase = true)) {
                    u.copy(
                        isFollowing = nextFollowing,
                        followersCount = (u.followersCount + diff).coerceAtLeast(0)
                    )
                } else u
            }
        }

        _viewedUserProfileData.update { current ->
            if (current != null && current.username.equals(cleanUsername, ignoreCase = true)) {
                current.copy(
                    isFollowing = nextFollowing,
                    followersCount = (current.followersCount + diff).coerceAtLeast(0)
                )
            } else current
        }

        val suggestedMatch = repository.suggested.value.firstOrNull {
            it.username.equals(cleanUsername, ignoreCase = true)
        }
        if (suggestedMatch != null) {
            if (suggestedMatch.isFollowing != nextFollowing) {
                repository.toggleFollowSuggested(suggestedMatch.id)
            }
        } else {
            repository.updateFollowingCount(diff)
        }

        val service = firestoreUserService
        if (service != null && service.isUserSignedIn()) {
            _followSyncState.value = FollowSyncState.Syncing
            val own = userProfile.value
            viewModelScope.launch {
                service.toggleFollowTransaction(
                    targetUser = user.copy(username = cleanUsername),
                    currentUsername = own.username,
                    currentDisplayName = own.displayName,
                    currentAvatarUrl = own.avatarUrl,
                    currentBio = own.bio,
                    desiredFollowingState = nextFollowing
                ).onSuccess {
                    _followSyncState.value = FollowSyncState.Synced
                    if (nextFollowing) {
                        dispatchFollowNotification(user.copy(username = cleanUsername))
                    }
                }.onFailure { err ->
                    _followSyncState.value = FollowSyncState.Error(
                        err.message ?: "Failed to sync follow state to Firestore"
                    )
                }
            }
        } else if (service != null) {
            _followSyncState.value = FollowSyncState.AuthRequired
        }
    }

    private fun resolveUserProfileCandidate(username: String): FirestoreUser {
        val clean = username.trim().removePrefix("@")
        val existing = _viewedUserProfileData.value?.takeIf { it.username.equals(clean, ignoreCase = true) }
            ?: _searchedUsers.value.firstOrNull { it.username.equals(clean, ignoreCase = true) }
            ?: _followingUsers.value.firstOrNull { it.username.equals(clean, ignoreCase = true) }
            ?: FirestoreUserService.findSeedUserByUsername(clean)
        if (existing != null) {
            return existing.copy(isFollowing = isFollowingUsername(clean))
        }
        val suggestedMatch = repository.suggested.value.firstOrNull { it.username.equals(clean, ignoreCase = true) }
        val postMatch = repository.posts.value.firstOrNull { it.authorName.equals(clean, ignoreCase = true) }
        val storyMatch = repository.stories.value.firstOrNull { it.username.equals(clean, ignoreCase = true) }
        return FirestoreUser(
            id = FirestoreUserService.canonicalTargetUserId("", clean),
            username = clean,
            displayName = suggestedMatch?.name ?: clean.replaceFirstChar { it.uppercase() },
            avatarUrl = suggestedMatch?.avatarUrl
                ?: postMatch?.authorAvatarUrl
                ?: storyMatch?.avatarUrl
                ?: "https://i.pravatar.cc/150?u=$clean",
            bio = suggestedMatch?.subtitle ?: "Visual storyteller • Photography & travel adventures 📸✨",
            followersCount = 418,
            followingCount = 265,
            isFollowing = isFollowingUsername(clean)
        )
    }

    val e2eeManager: EndToEndEncryptionManager by lazy {
        val ctx = runCatching { com.example.InstagramApplication.instance }.getOrNull()
        EndToEndEncryptionManager(ctx)
    }

    private val firestoreService: FirestoreDirectMessageService? by lazy {
        runCatching {
            val app = com.example.InstagramApplication.instance
            FirestoreDirectMessageService.create(app)
        }.getOrNull()
    }

    private val firestoreCommentService: FirestoreCommentService? by lazy {
        runCatching {
            val app = com.example.InstagramApplication.instance
            FirestoreCommentService.create(app)
        }.getOrNull()
    }

    private val firestoreStoryService: FirestoreStoryService? by lazy {
        runCatching {
            val app = com.example.InstagramApplication.instance
            FirestoreStoryService.create(app)
        }.getOrNull()
    }

    private val firestoreNotificationService: FirestoreNotificationService? by lazy {
        runCatching {
            val app = com.example.InstagramApplication.instance
            FirestoreNotificationService.create(app)
        }.getOrNull()
    }

    private val firestoreBlockService: FirestoreBlockService? by lazy {
        runCatching {
            val app = com.example.InstagramApplication.instance
            FirestoreBlockService.create(app)
        }.getOrNull()
    }

    private val firestorePostLikeService: FirestorePostLikeService? by lazy {
        runCatching {
            val app = com.example.InstagramApplication.instance
            FirestorePostLikeService.create(app)
        }.getOrNull()
    }

    private val firestoreHashtagService: FirestoreHashtagService? by lazy {
        runCatching {
            val app = com.example.InstagramApplication.instance
            FirestoreHashtagService.create(app)
        }.getOrNull()
    }

    private val creatorRewardsRepository: CreatorRewardsRepository by lazy {
        CreatorRewardsRepository()
    }

    fun sendDirectMessage(conversationId: String, text: String) {
        sendDirectMessageInternal(conversationId, text, sharedPost = null)
    }

    private fun sendDirectMessageInternal(
        conversationId: String,
        text: String,
        sharedPost: SharedPostAttachment?
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        if (cleanText.length > 2000) {
            _messageSendError.value = "Message exceeds the 2000 character limit."
            return
        }
        val currentConv = repository.conversations.value.firstOrNull { it.id == conversationId }
            ?: repository.getRawConversationById(conversationId)
        if (currentConv != null && repository.isUserBlocked(currentConv.participantUsername)) {
            // Cannot send message to blocked user
            return
        }
        _messageSendError.value = null

        val service = firestoreService
        val currentUid = service?.currentUserId()
        val isSignedInToCloud = service != null && currentUid != null
        val ownerId = currentUid ?: "local_device"
        val recipientUsername = currentConv?.participantUsername ?: "recipient"
        val candidate = resolveUserProfileCandidate(recipientUsername)
        val resolvedRecipientId = currentConv?.participantId?.ifBlank { null }
            ?: candidate.id.ifBlank { FirestoreUserService.canonicalTargetUserId("", recipientUsername) }
        val peerPubKey = currentConv?.peerPublicKey?.ifBlank { null }
            ?: candidate.e2eePublicKey.ifBlank { null }
            ?: e2eeManager.getPublicKeyBase64(resolvedRecipientId)

        val wirePlaintext = SharedPostMessageCodec.encodeWirePayload(cleanText, sharedPost)
        val encryptedPayload = e2eeManager.encryptMessage(
            plaintext = wirePlaintext,
            myOwnerId = ownerId,
            peerPublicKeyBase64 = peerPubKey,
            conversationId = conversationId,
            senderId = ownerId
        )
        val safetyNumber = e2eeManager.computeSafetyNumber(
            encryptedPayload.senderPublicKey,
            encryptedPayload.recipientPublicKey
        )

        val deterministicMessageId = "msg_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}"

        repository.sendMessage(
            conversationId = conversationId,
            text = cleanText,
            isEncrypted = true,
            encryptionVersion = encryptedPayload.version,
            ciphertextPreview = encryptedPayload.ciphertext.take(24),
            peerPublicKey = encryptedPayload.recipientPublicKey,
            safetyNumber = safetyNumber,
            messageId = deterministicMessageId,
            simulateReadReceipt = !isSignedInToCloud,
            sharedPost = sharedPost
        )
        conversations.value.firstOrNull { it.id == conversationId }?.let {
            _activeConversation.value = it
        }

        if (service != null && currentUid != null) {
            val own = userProfile.value
            viewModelScope.launch {
                val livePeerKey = firestoreUserService?.fetchUserPublicKey(resolvedRecipientId)
                    ?.takeIf { it.isNotBlank() }
                    ?: peerPubKey
                val finalPayload = if (livePeerKey != peerPubKey) {
                    e2eeManager.encryptMessage(
                        plaintext = wirePlaintext,
                        myOwnerId = currentUid,
                        peerPublicKeyBase64 = livePeerKey,
                        conversationId = conversationId,
                        senderId = currentUid
                    ).also { updatedPayload ->
                        val updatedSafety = e2eeManager.computeSafetyNumber(
                            updatedPayload.senderPublicKey,
                            updatedPayload.recipientPublicKey
                        )
                        repository.updateConversationEncryptionInfo(conversationId, livePeerKey, updatedSafety)
                    }
                } else {
                    encryptedPayload
                }
                val keysMap = mapOf(
                    currentUid to finalPayload.senderPublicKey,
                    resolvedRecipientId to finalPayload.recipientPublicKey
                )
                service.sendMessage(
                    conversationId = conversationId,
                    text = cleanText,
                    recipientId = resolvedRecipientId,
                    recipientUsername = recipientUsername,
                    senderUsernameOverride = own.username,
                    senderAvatarUrl = own.avatarUrl,
                    recipientAvatarUrl = currentConv?.participantAvatarUrl ?: candidate.avatarUrl,
                    encryptedPayload = finalPayload,
                    participantPublicKeys = keysMap,
                    messageId = deterministicMessageId
                ).onSuccess {
                    if (resolvedRecipientId.isNotBlank() && resolvedRecipientId != currentUid) {
                        dispatchDirectMessageNotification(
                            recipientId = resolvedRecipientId,
                            conversationId = conversationId,
                            messageText = cleanText,
                            isEncrypted = true
                        )
                    }
                }.onFailure { err ->
                    _messageSendError.value = err.message ?: "Failed to sync message to Firestore"
                }
            }
            return
        }

        // Local-only offline preview simulated reply (encrypted round-trip in memory)
        val replies = if (sharedPost != null) {
            listOf(
                "Love that post! 🔥",
                "So good, thanks for sharing! ✨",
                "Amazing shot! 📸",
                "Just saw it — looks awesome! 🙌"
            )
        } else {
            listOf(
                "Sounds awesome! 🙌",
                "Got it! Talk to you soon ✨",
                "Totally agree, let's do it! 🚀",
                "Haha love that! 🔥",
                "Appreciate you letting me know 😊"
            )
        }
        viewModelScope.launch {
            delay(1500)
            val conv = repository.conversations.value.firstOrNull { it.id == conversationId }
                ?: repository.getRawConversationById(conversationId)
            if (conv != null && !repository.isUserBlocked(conv.participantUsername)) {
                val replyText = replies.random()
                val simPayload = e2eeManager.encryptMessage(
                    plaintext = replyText,
                    myOwnerId = resolvedRecipientId,
                    peerPublicKeyBase64 = e2eeManager.getPublicKeyBase64("local_device"),
                    conversationId = conversationId,
                    senderId = resolvedRecipientId
                )
                val decryptedForUi = e2eeManager.decryptMessage(
                    ciphertextBase64 = simPayload.ciphertext,
                    ivBase64 = simPayload.iv,
                    myOwnerId = "local_device",
                    peerPublicKeyBase64 = simPayload.senderPublicKey,
                    conversationId = conversationId,
                    senderId = resolvedRecipientId
                ).getOrElse { replyText }
                repository.receiveMessage(
                    conversationId = conversationId,
                    senderUsername = conv.participantUsername,
                    text = decryptedForUi,
                    isEncrypted = true,
                    encryptionVersion = simPayload.version,
                    ciphertextPreview = simPayload.ciphertext.take(24)
                )
                runCatching {
                    com.example.InstagramApplication.instance.let { appCtx ->
                        com.example.notification.NotificationHelper.showMessageNotification(
                            context = appCtx,
                            senderUsername = conv.participantUsername,
                            messageText = "🔒 New encrypted message",
                            conversationId = conversationId
                        )
                    }
                }
            }
        }
    }

    fun openEditProfile() {
        _isEditProfileOpen.value = true
    }

    fun closeEditProfile() {
        _isEditProfileOpen.value = false
    }

    fun saveProfile(displayName: String, bio: String, avatarUrl: String? = null) {
        repository.updateProfile(displayName, bio, avatarUrl)
        closeEditProfile()
        val service = firestoreUserService
        if (service != null && service.isUserSignedIn()) {
            viewModelScope.launch {
                service.updateCurrentUserProfile(
                    displayName = displayName,
                    bio = bio,
                    avatarUrl = avatarUrl?.takeIf { it.isNotBlank() } ?: userProfile.value.avatarUrl,
                    fallbackUsername = userProfile.value.username
                )
            }
        }
    }

    fun completeSignUpProfile(
        username: String,
        displayName: String,
        bio: String,
        avatarUrl: String? = null
    ) {
        val cleanUsername = username.trim().removePrefix("@").lowercase()
        val cleanDisplayName = displayName.trim().ifBlank { cleanUsername }
        val cleanBio = bio.trim()
        if (cleanUsername.isBlank()) return

        repository.syncCloudUserProfile(
            username = cleanUsername,
            displayName = cleanDisplayName,
            avatarUrl = avatarUrl,
            bio = cleanBio
        )

        val service = firestoreUserService
        val uid = service?.currentUserId()
        _currentAuthUserId.value = uid
        if (service != null && uid != null) {
            viewModelScope.launch {
                val pubKey = e2eeManager.getPublicKeyBase64(uid)
                service.upsertSignUpProfile(
                    username = cleanUsername,
                    displayName = cleanDisplayName,
                    bio = cleanBio,
                    avatarUrl = avatarUrl ?: userProfile.value.avatarUrl,
                    e2eePublicKey = pubKey
                )
                refreshFollowSync()
            }
        }
    }

    fun openArchive() {
        _isArchiveOpen.value = true
    }

    fun closeArchive() {
        _isArchiveOpen.value = false
    }

    fun reshareArchivedStory(story: ArchivedStory) {
        repository.reshareArchivedStory(story)
    }

    fun shareArchivedStoryAsPost(story: ArchivedStory, caption: String = "") {
        val created = repository.shareArchivedStoryAsPost(story, caption)
        val blockService = firestoreBlockService
        val hashtagService = firestoreHashtagService
        val extractedTags = Post.extractHashtags(created.caption, created.hashtags)
        if (blockService != null && blockService.isUserSignedIn()) {
            viewModelScope.launch {
                blockService.publishPost(
                    postId = created.id,
                    authorName = created.authorName,
                    authorAvatarUrl = created.authorAvatarUrl,
                    imageUrl = created.imageUrl,
                    caption = created.caption,
                    location = created.location,
                    filterId = created.filterId,
                    filterIntensity = created.filterIntensity,
                    mediaType = created.mediaType,
                    videoUrl = created.videoUrl,
                    explicitHashtags = extractedTags
                )
            }
        }
        if (extractedTags.isNotEmpty() && hashtagService != null && hashtagService.isUserSignedIn()) {
            viewModelScope.launch {
                hashtagService.publishHashtagPost(
                    postId = created.id,
                    authorName = created.authorName,
                    authorAvatarUrl = created.authorAvatarUrl,
                    imageUrl = created.imageUrl,
                    caption = created.caption,
                    location = created.location,
                    filterId = created.filterId,
                    filterIntensity = created.filterIntensity,
                    mediaType = created.mediaType,
                    videoUrl = created.videoUrl,
                    explicitHashtags = extractedTags
                ).onSuccess {
                    refreshTrendingHashtags()
                }
            }
        }
    }

    fun archiveStory(story: Story) {
        repository.archiveStory(story)
    }

    fun openRecordReel() {
        _isRecordingReelOpen.value = true
    }

    fun closeRecordReel() {
        _isRecordingReelOpen.value = false
        _selectedReelAudio.value = null
    }

    fun selectReelAudio(
        track: AudioTrack,
        startOffsetMs: Long = 0L,
        musicVolume: Float = 1f,
        originalAudioVolume: Float = 0.25f
    ) {
        val maxOffset = ((track.durationSeconds - 15).coerceAtLeast(0)) * 1000L
        _selectedReelAudio.value = ReelAudioSelection(
            track = track,
            startOffsetMs = startOffsetMs.coerceIn(0L, maxOffset),
            musicVolume = musicVolume.coerceIn(0f, 1f),
            originalAudioVolume = originalAudioVolume.coerceIn(0f, 1f)
        )
    }

    fun updateReelAudioSync(
        startOffsetMs: Long? = null,
        musicVolume: Float? = null,
        originalAudioVolume: Float? = null
    ) {
        _selectedReelAudio.update { current ->
            current?.let { sel ->
                val maxOffset = ((sel.track.durationSeconds - 15).coerceAtLeast(0)) * 1000L
                sel.copy(
                    startOffsetMs = (startOffsetMs ?: sel.startOffsetMs).coerceIn(0L, maxOffset),
                    musicVolume = (musicVolume ?: sel.musicVolume).coerceIn(0f, 1f),
                    originalAudioVolume = (originalAudioVolume ?: sel.originalAudioVolume).coerceIn(0f, 1f)
                )
            }
        }
    }

    fun clearReelAudioSelection() {
        _selectedReelAudio.value = null
    }

    fun addLocalAudioTrack(
        title: String,
        artist: String = "Device Library",
        durationSeconds: Int = 30,
        audioUrl: String,
        genre: String = "Device Audio"
    ): AudioTrack {
        return repository.addLocalAudioTrack(
            title = title,
            artist = artist,
            durationSeconds = durationSeconds,
            audioUrl = audioUrl,
            genre = genre
        )
    }

    fun addReel(
        videoUrl: String,
        caption: String,
        audioSelection: ReelAudioSelection? = _selectedReelAudio.value
    ) {
        if (audioSelection != null) {
            repository.addReel(
                videoUrl = videoUrl,
                caption = caption,
                audioTitle = audioSelection.track.formattedTitle,
                audioUrl = audioSelection.track.audioUrl,
                audioStartOffsetMs = audioSelection.startOffsetMs,
                originalAudioVolume = audioSelection.originalAudioVolume,
                musicVolume = audioSelection.musicVolume
            )
        } else {
            repository.addReel(videoUrl = videoUrl, caption = caption)
        }
        closeRecordReel()
    }

    fun addCommentReaction(postId: String, commentId: String, emoji: String) {
        var updated = repository.addCommentReaction(postId, commentId, emoji)
        if (updated == null) {
            _commentingPost.update { active ->
                if (active != null && active.id == postId) {
                    active.copy(
                        comments = active.comments.map { comment ->
                            if (comment.id == commentId) {
                                val newReactions = if (comment.reactions.contains(emoji)) comment.reactions else comment.reactions + emoji
                                comment.copy(reactions = newReactions, userReaction = emoji).also { updated = it }
                            } else comment
                        }
                    )
                } else active
            }
        }
        val service = firestoreCommentService
        val finalComment = updated
        if (finalComment != null && finalComment.syncedToCloud && service != null && service.isUserSignedIn()) {
            viewModelScope.launch {
                service.updateCommentReactionsAndLikes(
                    postId = postId,
                    commentId = commentId,
                    likesCount = finalComment.likesCount,
                    reactions = finalComment.reactions
                )
            }
        }
    }

    fun toggleCommentLike(postId: String, commentId: String) {
        var updated = repository.toggleCommentLike(postId, commentId)
        if (updated == null) {
            _commentingPost.update { active ->
                if (active != null && active.id == postId) {
                    active.copy(
                        comments = active.comments.map { comment ->
                            if (comment.id == commentId) {
                                val nextLiked = !comment.isLiked
                                val nextCount = if (nextLiked) comment.likesCount + 1 else (comment.likesCount - 1).coerceAtLeast(0)
                                comment.copy(isLiked = nextLiked, likesCount = nextCount).also { updated = it }
                            } else comment
                        }
                    )
                } else active
            }
        }
        val service = firestoreCommentService
        val finalComment = updated
        if (finalComment != null && finalComment.syncedToCloud && service != null && service.isUserSignedIn()) {
            viewModelScope.launch {
                service.updateCommentReactionsAndLikes(
                    postId = postId,
                    commentId = commentId,
                    likesCount = finalComment.likesCount,
                    reactions = finalComment.reactions
                )
            }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        val target = repository.posts.value.firstOrNull { it.id == postId }
            ?.comments?.firstOrNull { it.id == commentId }
            ?: _commentingPost.value?.takeIf { it.id == postId }
                ?.comments?.firstOrNull { it.id == commentId }
        val wasCloudSynced = target?.syncedToCloud == true
        val uid = firestoreCommentService?.currentUserId()
        val removedFromRepo = repository.deleteComment(postId, commentId)
        if (!removedFromRepo) {
            _commentingPost.update { active ->
                if (active != null && active.id == postId) {
                    active.copy(comments = active.comments.filterNot { it.id == commentId })
                } else active
            }
        }

        val service = firestoreCommentService
        if (wasCloudSynced && service != null && uid != null && (target.userId.isBlank() || target.userId == uid)) {
            viewModelScope.launch {
                service.deleteComment(postId, commentId).onFailure { err ->
                    _commentsSyncState.value = CommentsSyncState.Error(
                        err.message ?: "Failed to delete comment from Firestore"
                    )
                }
            }
        }
    }

    fun addReelCommentReaction(reelId: String, commentId: String, emoji: String) {
        var updated = repository.addReelCommentReaction(reelId, commentId, emoji)
        if (updated == null) {
            _commentingReel.update { active ->
                if (active != null && active.id == reelId) {
                    active.copy(
                        comments = active.comments.map { comment ->
                            if (comment.id == commentId) {
                                val newReactions = if (comment.reactions.contains(emoji)) comment.reactions else comment.reactions + emoji
                                comment.copy(reactions = newReactions, userReaction = emoji).also { updated = it }
                            } else comment
                        }
                    )
                } else active
            }
        } else {
            syncCommentingReelFromRepo(reelId)
        }
        val finalComment = updated
        val service = firestoreCommentService
        if (finalComment != null && finalComment.syncedToCloud && service != null && service.isUserSignedIn()) {
            viewModelScope.launch {
                service.updateCommentReactionsAndLikes(
                    postId = "reel_$reelId",
                    commentId = commentId,
                    likesCount = finalComment.likesCount,
                    reactions = finalComment.reactions
                )
            }
        }
    }

    fun toggleReelCommentLike(reelId: String, commentId: String) {
        var updated = repository.toggleReelCommentLike(reelId, commentId)
        if (updated == null) {
            _commentingReel.update { active ->
                if (active != null && active.id == reelId) {
                    active.copy(
                        comments = active.comments.map { comment ->
                            if (comment.id == commentId) {
                                val nextLiked = !comment.isLiked
                                val nextCount = if (nextLiked) comment.likesCount + 1 else (comment.likesCount - 1).coerceAtLeast(0)
                                comment.copy(isLiked = nextLiked, likesCount = nextCount).also { updated = it }
                            } else comment
                        }
                    )
                } else active
            }
        } else {
            syncCommentingReelFromRepo(reelId)
        }
        val finalComment = updated
        val service = firestoreCommentService
        if (finalComment != null && finalComment.syncedToCloud && service != null && service.isUserSignedIn()) {
            viewModelScope.launch {
                service.updateCommentReactionsAndLikes(
                    postId = "reel_$reelId",
                    commentId = commentId,
                    likesCount = finalComment.likesCount,
                    reactions = finalComment.reactions
                )
            }
        }
    }

    fun deleteReelComment(reelId: String, commentId: String) {
        val target = repository.reels.value.firstOrNull { it.id == reelId }
            ?.comments?.firstOrNull { it.id == commentId }
            ?: _commentingReel.value?.takeIf { it.id == reelId }
                ?.comments?.firstOrNull { it.id == commentId }
        val wasCloudSynced = target?.syncedToCloud == true
        val uid = firestoreCommentService?.currentUserId()
        val removedFromRepo = repository.deleteReelComment(reelId, commentId)
        if (removedFromRepo) {
            syncCommentingReelFromRepo(reelId)
        } else {
            _commentingReel.update { active ->
                if (active != null && active.id == reelId) {
                    val filtered = active.comments.filterNot { it.id == commentId }
                    active.copy(
                        comments = filtered,
                        commentsCount = (active.commentsCount - 1).coerceAtLeast(filtered.size)
                    )
                } else active
            }
        }

        val service = firestoreCommentService
        if (wasCloudSynced && service != null && uid != null && (target?.userId.isNullOrBlank() || target?.userId == uid)) {
            viewModelScope.launch {
                service.deleteComment("reel_$reelId", commentId).onFailure { err ->
                    _reelCommentsSyncState.value = CommentsSyncState.Error(
                        err.message ?: "Failed to delete reel comment from Firestore"
                    )
                }
            }
        }
    }

    fun toggleFollowActivity(activityId: String) {
        val targetActivity = repository.activities.value.firstOrNull { it.id == activityId }
        repository.toggleFollowActivity(activityId)
        if (targetActivity != null) {
            toggleFollowByUsername(targetActivity.username)
        }
    }

    fun blockUser(username: String) {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank() || clean.equals(userProfile.value.username, ignoreCase = true)) return

        repository.blockUser(clean)

        // Automatically remove follow state locally when blocking someone
        val wasFollowing = isFollowingUsername(clean)
        if (wasFollowing) {
            _followedUsernames.update { set ->
                set.filterNot { it.equals(clean, ignoreCase = true) }.toSet()
            }
            _followingUsers.update { list ->
                list.filterNot { it.username.equals(clean, ignoreCase = true) }
            }
            val suggestedMatch = repository.suggested.value.firstOrNull {
                it.username.equals(clean, ignoreCase = true)
            }
            if (suggestedMatch != null && suggestedMatch.isFollowing) {
                repository.toggleFollowSuggested(suggestedMatch.id)
            } else {
                repository.updateFollowingCount(-1)
            }
        }

        // Remove from active search results, hashtag results, and overlays immediately
        _searchedUsers.update { list ->
            list.filterNot { it.username.equals(clean, ignoreCase = true) }
        }
        _hashtagSearchState.update { state ->
            if (state is HashtagSearchState.Results) {
                state.copy(
                    posts = state.posts.filterNot { it.authorName.equals(clean, ignoreCase = true) }
                )
            } else state
        }
        _viewedUserProfileData.update { current ->
            if (current != null && current.username.equals(clean, ignoreCase = true)) {
                current.copy(isFollowing = false)
            } else current
        }
        if (_viewingUserProfile.value.equals(clean, ignoreCase = true)) {
            viewedUserRemotePostsJob?.cancel()
            viewedUserRemotePostsJob = null
            _viewedUserRemotePosts.value = emptyList()
        }
        _commentingPost.value?.let { activePost ->
            if (activePost.authorName.equals(clean, ignoreCase = true)) {
                closeComments()
            } else {
                _commentingPost.value = activePost.copy(
                    comments = activePost.comments.filterNot { it.authorName.equals(clean, ignoreCase = true) }
                )
            }
        }
        _commentingReel.value?.let { activeReel ->
            if (activeReel.authorUsername.equals(clean, ignoreCase = true)) {
                closeReelComments()
            } else {
                _commentingReel.value = activeReel.copy(
                    comments = activeReel.comments.filterNot { it.authorName.equals(clean, ignoreCase = true) }
                )
            }
        }
        if (_selectedStory.value?.username.equals(clean, ignoreCase = true)) {
            closeStory()
        }
        if (_postToShareViaDm.value?.authorName.equals(clean, ignoreCase = true)) {
            closeSendPostToDm()
        }

        val service = firestoreBlockService
        if (service != null && service.isUserSignedIn()) {
            _blockSyncState.value = BlockSyncState.Syncing
            val candidate = resolveUserProfileCandidate(clean)
            viewModelScope.launch {
                service.blockUserTransaction(
                    targetUserId = candidate.id,
                    targetUsername = clean,
                    targetDisplayName = candidate.displayName,
                    targetAvatarUrl = candidate.avatarUrl
                ).onSuccess {
                    _blockSyncState.value = BlockSyncState.Synced
                }.onFailure { err ->
                    _blockSyncState.value = BlockSyncState.Error(
                        err.message ?: "Failed to sync blocked user to Firestore"
                    )
                }
            }
        } else if (service != null) {
            _blockSyncState.value = BlockSyncState.AuthRequired
        }
    }

    fun unblockUser(username: String) {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank()) return
        repository.unblockUser(clean)
        val following = (_followedUsernames.value +
            repository.suggested.value.filter { it.isFollowing }.map { it.username }).toSet()
        val cleanQuery = _searchQuery.value.trim().lowercase().removePrefix("@")
        val seedRestore = FirestoreUserService.SEED_USERS.filter {
            !repository.isUserBlocked(it.username) &&
                (cleanQuery.isBlank() ||
                    it.username.lowercase().contains(cleanQuery) ||
                    it.displayName.lowercase().contains(cleanQuery))
        }.map { user ->
            user.copy(isFollowing = following.any { it.equals(user.username, ignoreCase = true) })
        }
        _searchedUsers.update { current ->
            (current + seedRestore)
                .distinctBy { it.username.lowercase() }
                .filterNot { repository.isUserBlocked(it.username) }
        }
        searchFirestoreUsers(_searchQuery.value)
        _activeHashtag.value?.let { tag ->
            searchPostsByHashtag(tag)
        }
        _viewingUserProfile.value?.let { viewed ->
            if (viewed.equals(clean, ignoreCase = true)) {
                startObservingViewedUser(viewed)
            }
        }

        val service = firestoreBlockService
        if (service != null && service.isUserSignedIn()) {
            _blockSyncState.value = BlockSyncState.Syncing
            val knownTargetId = _blockedUserRecords.value
                .firstOrNull { it.targetUsername.equals(clean, ignoreCase = true) }
                ?.targetUserId
                ?: resolveUserProfileCandidate(clean).id
            viewModelScope.launch {
                service.unblockUser(
                    targetUserId = knownTargetId,
                    targetUsername = clean
                ).onSuccess {
                    _blockSyncState.value = BlockSyncState.Synced
                    _viewingUserProfile.value?.let { viewed ->
                        if (viewed.equals(clean, ignoreCase = true)) {
                            startObservingViewedUser(viewed)
                        }
                    }
                }.onFailure { err ->
                    _blockSyncState.value = BlockSyncState.Error(
                        err.message ?: "Failed to remove block from Firestore"
                    )
                }
            }
        } else if (service != null) {
            _blockSyncState.value = BlockSyncState.AuthRequired
        }
    }

    fun refreshBlockSync() {
        val service = firestoreBlockService
        if (service == null) {
            _blockSyncState.value = BlockSyncState.LocalOnly
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        startObservingBlockedUsers(uid)
    }

    private fun startObservingBlockedUsers(uid: String?) {
        blockedRecordsJob?.cancel()
        val service = firestoreBlockService
        if (service == null) {
            _blockSyncState.value = BlockSyncState.LocalOnly
            return
        }
        if (uid == null) {
            _blockSyncState.value = BlockSyncState.AuthRequired
            return
        }
        _blockSyncState.value = BlockSyncState.Syncing
        blockedRecordsJob = viewModelScope.launch {
            service.observeBlockedUsers().collect { result ->
                result.onSuccess { records ->
                    _blockedUserRecords.value = records
                    val blockedSet = records.map { it.targetUsername }.toSet()
                    repository.syncCloudBlockedUsernames(blockedSet)
                    val blockedLower = blockedSet.map { it.lowercase() }.toSet()
                    _searchedUsers.update { list ->
                        list.filterNot { blockedLower.contains(it.username.lowercase()) }
                    }
                    _hashtagSearchState.update { state ->
                        if (state is HashtagSearchState.Results) {
                            state.copy(
                                posts = state.posts.filterNot { blockedLower.contains(it.authorName.lowercase()) }
                            )
                        } else state
                    }
                    _followedUsernames.update { set ->
                        set.filterNot { blockedLower.contains(it.lowercase()) }.toSet()
                    }
                    _followingUsers.update { list ->
                        list.filterNot { blockedLower.contains(it.username.lowercase()) }
                    }
                    _viewingUserProfile.value?.let { viewed ->
                        if (blockedLower.contains(viewed.lowercase())) {
                            viewedUserRemotePostsJob?.cancel()
                            viewedUserRemotePostsJob = null
                            _viewedUserRemotePosts.value = emptyList()
                        }
                    }
                    _blockSyncState.value = BlockSyncState.Synced
                }.onFailure { err ->
                    _blockSyncState.value = BlockSyncState.Error(
                        err.message ?: "Failed to sync blocked accounts from Firestore"
                    )
                }
            }
        }
    }

    fun isUserBlocked(username: String): Boolean {
        return repository.isUserBlocked(username)
    }

    fun markMessageRead(conversationId: String, messageId: String) {
        repository.markMessageRead(conversationId, messageId)
        conversations.value.firstOrNull { it.id == conversationId }?.let {
            _activeConversation.value = it
        }
    }

    fun openHighlight(highlight: StoryHighlight) {
        _selectedHighlight.value = highlight
    }

    fun closeHighlight() {
        _selectedHighlight.value = null
    }

    fun createHighlight(title: String, coverImageUrl: String, selectedStories: List<ArchivedStory>) {
        repository.createHighlight(title, coverImageUrl, selectedStories)
    }

    fun deleteHighlight(highlightId: String) {
        if (_selectedHighlight.value?.id == highlightId) {
            _selectedHighlight.value = null
        }
        repository.deleteHighlight(highlightId)
    }

    private val _viewingUserProfile = MutableStateFlow<String?>(null)
    val viewingUserProfile: StateFlow<String?> = _viewingUserProfile.asStateFlow()

    private val _viewedUserProfileData = MutableStateFlow<FirestoreUser?>(null)
    val viewedUserProfileData: StateFlow<FirestoreUser?> = _viewedUserProfileData.asStateFlow()

    private val _isBlockedByViewedUser = MutableStateFlow(false)
    val isBlockedByViewedUser: StateFlow<Boolean> = _isBlockedByViewedUser.asStateFlow()

    private val _viewedUserRemotePosts = MutableStateFlow<List<Post>>(emptyList())
    val viewedUserRemotePosts: StateFlow<List<Post>> = _viewedUserRemotePosts.asStateFlow()

    fun openPostInsights(post: Post) {
        _selectedPostForInsightsFallback.value = post
        _selectedPostForInsightsId.value = post.id
        repository.recordPostImpression(post.id)
    }

    fun closePostInsights() {
        _selectedPostForInsightsId.value = null
        _selectedPostForInsightsFallback.value = null
    }

    fun selectPostInsightsRange(range: PostStatsRange) {
        _selectedPostInsightsRange.value = range
    }

    fun recordPostImpression(postId: String) {
        repository.recordPostImpression(postId)
    }

    fun recordProfileVisitFromPost(postId: String, authorUsername: String) {
        repository.recordProfileVisitFromPost(postId)
        openUserProfile(authorUsername)
    }

    fun openUserProfile(username: String) {
        val trimmed = username.trim().removePrefix("@")
        if (trimmed.isNotBlank() && !trimmed.equals(userProfile.value.username, ignoreCase = true)) {
            _viewingUserProfile.value = trimmed
            _isBlockedByViewedUser.value = false
            _viewedUserRemotePosts.value = emptyList()
            _viewedUserProfileData.value = resolveUserProfileCandidate(trimmed)
            startObservingViewedUser(trimmed)
        }
    }

    private fun startObservingViewedUser(username: String) {
        viewedUserJob?.cancel()
        viewedUserBlockedByTargetJob?.cancel()
        viewedUserRemotePostsJob?.cancel()

        val blockService = firestoreBlockService
        val candidate = resolveUserProfileCandidate(username)
        val userService = firestoreUserService

        if (blockService != null && blockService.isUserSignedIn() && candidate.id.isNotBlank()) {
            viewedUserBlockedByTargetJob = viewModelScope.launch {
                blockService.observeIsBlockedByTarget(candidate.id).collect { result ->
                    result.onSuccess { blockedByTarget ->
                        _isBlockedByViewedUser.value = blockedByTarget
                        if (blockedByTarget) {
                            _viewedUserRemotePosts.value = emptyList()
                        }
                    }
                }
            }
            if (!repository.isUserBlocked(username)) {
                viewedUserRemotePostsJob = viewModelScope.launch {
                    blockService.observeUserPosts(candidate.id).collect { result ->
                        result.onSuccess { remoteList ->
                            _viewedUserRemotePosts.value = remoteList.map { rp ->
                                val baseLiked = latestRemoteLikedMap[rp.id] ?: false
                                val baseCount = latestRemoteCounters[rp.id] ?: rp.likesCount.toInt()
                                Post(
                                    id = rp.id,
                                    authorName = rp.authorName,
                                    authorAvatarUrl = rp.authorAvatarUrl.ifBlank {
                                        "https://i.pravatar.cc/150?u=${rp.authorName}"
                                    },
                                    imageUrl = rp.imageUrl,
                                    likesCount = baseCount.coerceAtLeast(0),
                                    isLiked = baseLiked,
                                    caption = rp.caption,
                                    timeAgo = formatCommentTimestamp(rp.createdAt?.toDate()),
                                    location = rp.location,
                                    filterId = rp.filterId,
                                    filterIntensity = rp.filterIntensity.toFloat().coerceIn(0f, 1f),
                                    mediaType = rp.mediaType,
                                    videoUrl = rp.videoUrl,
                                    authorId = rp.userId
                                )
                            }
                        }.onFailure {
                            _viewedUserRemotePosts.value = emptyList()
                        }
                    }
                }
            }
        }

        if (userService != null && userService.isUserSignedIn()) {
            viewedUserJob = viewModelScope.launch {
                userService.observeUserByUsername(username).collect { result ->
                    result.onSuccess { remote ->
                        if (remote != null) {
                            _viewedUserProfileData.value = remote.copy(
                                isFollowing = isFollowingUsername(remote.username)
                            )
                        }
                    }
                }
            }
        }
    }

    fun closeUserProfile() {
        viewedUserJob?.cancel()
        viewedUserJob = null
        viewedUserBlockedByTargetJob?.cancel()
        viewedUserBlockedByTargetJob = null
        viewedUserRemotePostsJob?.cancel()
        viewedUserRemotePostsJob = null
        _viewingUserProfile.value = null
        _viewedUserProfileData.value = null
        _isBlockedByViewedUser.value = false
        _viewedUserRemotePosts.value = emptyList()
    }

    private val _isPushSettingsOpen = MutableStateFlow(false)
    val isPushSettingsOpen: StateFlow<Boolean> = _isPushSettingsOpen.asStateFlow()

    fun openPushSettings() {
        _isPushSettingsOpen.value = true
    }

    fun closePushSettings() {
        _isPushSettingsOpen.value = false
    }

    fun showInAppNotificationBanner(event: FcmNotificationEvent) {
        _activeInAppNotification.value = event
        bannerDismissJob?.cancel()
        bannerDismissJob = viewModelScope.launch {
            delay(4000)
            if (_activeInAppNotification.value?.id == event.id) {
                _activeInAppNotification.value = null
            }
        }
    }

    fun dismissInAppNotification() {
        bannerDismissJob?.cancel()
        _activeInAppNotification.value = null
    }

    fun handleInAppNotificationClick(event: FcmNotificationEvent) {
        dismissInAppNotification()
        markNotificationRead(event.id)
        if (repository.isUserBlocked(event.sender)) return
        handleNotificationTap(
            type = event.type,
            targetId = event.targetId,
            sender = event.sender
        )
    }

    fun handleNotificationTap(
        type: String,
        targetId: String?,
        sender: String?
    ) {
        val cleanSender = sender?.trim().orEmpty()
        if (cleanSender.isNotBlank() && repository.isUserBlocked(cleanSender)) return
        when (type.trim().lowercase()) {
            NotificationHelper.TYPE_MESSAGE -> {
                openMessages()
                val conv = targetId?.takeIf { it.isNotBlank() }?.let { id ->
                    conversations.value.firstOrNull { it.id == id }
                } ?: cleanSender.takeIf { it.isNotBlank() }?.let { senderName ->
                    conversations.value.firstOrNull {
                        it.participantUsername.equals(senderName, ignoreCase = true)
                    }
                }
                if (conv != null) {
                    openChat(conv)
                } else if (cleanSender.isNotBlank()) {
                    openChatWithUser(cleanSender)
                }
            }
            NotificationHelper.TYPE_FOLLOW -> {
                val targetUser = cleanSender.ifBlank { targetId.orEmpty() }
                if (targetUser.isNotBlank() && !targetUser.equals(userProfile.value.username, ignoreCase = true)) {
                    openUserProfile(targetUser)
                } else {
                    selectTab(NavigationTab.ACTIVITY)
                }
            }
            NotificationHelper.TYPE_COMMENT -> {
                val matchingPost = targetId?.let { postId ->
                    posts.value.firstOrNull { it.id == postId }
                        ?: currentUserFirestorePosts.value.firstOrNull { it.id == postId }
                }
                val matchingReel = targetId?.let { reelId ->
                    reels.value.firstOrNull { it.id == reelId }
                }
                when {
                    matchingPost != null -> {
                        selectTab(NavigationTab.HOME)
                        openComments(matchingPost)
                    }
                    matchingReel != null -> {
                        selectTab(NavigationTab.REELS)
                        openReelComments(matchingReel)
                    }
                    else -> selectTab(NavigationTab.ACTIVITY)
                }
            }
            NotificationHelper.TYPE_STORY_REACTION -> {
                val matchingStory = targetId?.let { storyId -> stories.value.firstOrNull { it.id == storyId } }
                when {
                    matchingStory != null -> openStory(matchingStory)
                    cleanSender.isNotBlank() -> openUserProfile(cleanSender)
                    else -> selectTab(NavigationTab.ACTIVITY)
                }
            }
            NotificationHelper.TYPE_LIKE -> {
                val matchingPost = targetId?.let { postId ->
                    posts.value.firstOrNull { it.id == postId }
                        ?: currentUserFirestorePosts.value.firstOrNull { it.id == postId }
                }
                val matchingReel = targetId?.let { reelId ->
                    reels.value.firstOrNull { it.id == reelId }
                }
                when {
                    matchingPost != null -> {
                        selectTab(NavigationTab.HOME)
                        openComments(matchingPost)
                    }
                    matchingReel != null -> {
                        selectTab(NavigationTab.REELS)
                        openReelComments(matchingReel)
                    }
                    else -> selectTab(NavigationTab.ACTIVITY)
                }
            }
            else -> {
                selectTab(NavigationTab.ACTIVITY)
            }
        }
    }

    fun handleActivityClick(activity: ActivityItem) {
        markNotificationRead(activity.id)
        when (activity.type) {
            ActivityType.FOLLOW -> openUserProfile(activity.username)
            ActivityType.COMMENT, ActivityType.LIKE, ActivityType.MENTION -> {
                val targetStory = activity.targetId?.let { id -> stories.value.firstOrNull { it.id == id } }
                val targetPost = activity.targetId?.let { id -> posts.value.firstOrNull { it.id == id } }
                val targetReel = activity.targetId?.let { id -> reels.value.firstOrNull { it.id == id } }
                when {
                    targetStory != null -> openStory(targetStory)
                    targetPost != null -> openComments(targetPost)
                    targetReel != null -> openReelComments(targetReel)
                    else -> openUserProfile(activity.username)
                }
            }
        }
    }

    fun markNotificationRead(activityId: String) {
        repository.markActivityRead(activityId)
        val service = firestoreNotificationService
        if (service != null && service.isUserSignedIn() && activityId.startsWith("notif_")) {
            viewModelScope.launch {
                service.markNotificationRead(activityId)
            }
        }
    }

    fun markAllNotificationsRead() {
        val unreadCloudIds = repository.activities.value
            .filter { !it.isRead && it.syncedToCloud }
            .map { it.id }
        repository.markAllActivitiesRead()
        val service = firestoreNotificationService
        if (service != null && service.isUserSignedIn() && unreadCloudIds.isNotEmpty()) {
            viewModelScope.launch {
                service.markAllNotificationsRead(unreadCloudIds)
            }
        }
    }

    fun setNotificationCategoryEnabled(context: Context, type: String, enabled: Boolean) {
        val updated = NotificationHelper.setPreferenceEnabled(context, type, enabled)
        _notificationPreferences.value = updated
        val service = firestoreNotificationService
        val token = NotificationHelper.getSavedFcmToken(context)
        if (service != null && service.isUserSignedIn() && !token.isNullOrBlank()) {
            viewModelScope.launch {
                service.registerFcmToken(token = token, topics = updated.enabledTopics())
            }
        }
    }

    fun triggerTestPushAlert(context: Context, type: String) {
        when (type.lowercase()) {
            NotificationHelper.TYPE_LIKE -> NotificationHelper.showLikeNotification(
                context = context,
                author = "alex_adventures",
                postCaption = "Sunday morning walk along the coastline 🌊",
                postId = posts.value.firstOrNull()?.id ?: "post-1",
                postImageUrl = posts.value.firstOrNull()?.imageUrl
            )
            NotificationHelper.TYPE_COMMENT -> NotificationHelper.showCommentNotification(
                context = context,
                author = "sarah_jenkins",
                commentText = "Incredible photography! Which camera lens was this? 📸✨",
                postId = posts.value.firstOrNull()?.id ?: "post-1",
                postImageUrl = posts.value.firstOrNull()?.imageUrl
            )
            NotificationHelper.TYPE_FOLLOW -> NotificationHelper.showFollowNotification(
                context = context,
                followerUsername = "elena.design",
                displayName = "Elena Vance"
            )
            NotificationHelper.TYPE_MESSAGE -> NotificationHelper.showMessageNotification(
                context = context,
                senderUsername = "sarah",
                messageText = "Are we still catching sunset at the bay today? 🌅",
                conversationId = "conv-sarah"
            )
        }
    }

    fun refreshNotificationsSync(context: Context? = null, forceTokenRefresh: Boolean = false) {
        val service = firestoreNotificationService
        if (service == null) {
            _notificationSyncState.value = NotificationSyncState.LocalOnly
            return
        }
        val uid = service.currentUserId()
        _currentAuthUserId.value = uid
        if (context != null) {
            NotificationHelper.syncFcmTopicSubscriptions(context)
            NotificationHelper.fetchFcmToken(context, forceRefresh = forceTokenRefresh) { token ->
                if (uid != null && !token.isNullOrBlank()) {
                    viewModelScope.launch {
                        service.registerFcmToken(
                            token = token,
                            topics = _notificationPreferences.value.enabledTopics()
                        )
                    }
                }
            }
        }
        startObservingCloudNotifications(uid)
    }

    private fun startObservingCloudNotifications(uid: String?) {
        cloudNotificationsJob?.cancel()
        seenCloudNotificationIds = emptySet()
        hasLoadedInitialCloudNotifications = false

        val service = firestoreNotificationService
        if (service == null) {
            _notificationSyncState.value = NotificationSyncState.LocalOnly
            return
        }
        if (uid == null) {
            _notificationSyncState.value = NotificationSyncState.AuthRequired
            return
        }

        _notificationSyncState.value = NotificationSyncState.Syncing

        runCatching {
            val appCtx = InstagramApplication.instance
            NotificationHelper.syncFcmTopicSubscriptions(appCtx)
            NotificationHelper.fetchFcmToken(appCtx) { token ->
                if (!token.isNullOrBlank()) {
                    viewModelScope.launch {
                        service.registerFcmToken(
                            token = token,
                            topics = _notificationPreferences.value.enabledTopics()
                        )
                    }
                }
            }
        }

        cloudNotificationsJob = viewModelScope.launch {
            service.observeNotifications().collect { result ->
                result.onSuccess { remoteList ->
                    val newlyArrived = if (hasLoadedInitialCloudNotifications) {
                        remoteList.filter { item ->
                            !seenCloudNotificationIds.contains(item.id) &&
                                !item.read &&
                                item.senderId != uid &&
                                !repository.isUserBlocked(item.senderUsername)
                        }
                    } else {
                        emptyList()
                    }
                    seenCloudNotificationIds = remoteList.map { it.id }.toSet()
                    hasLoadedInitialCloudNotifications = true

                    val mapped = remoteList
                        .filterNot { fn ->
                            repository.isUserBlocked(fn.senderUsername) ||
                                fn.type.equals(FirestoreNotification.TYPE_MESSAGE, ignoreCase = true)
                        }
                        .map { fn ->
                        val activityType = when (fn.type.lowercase()) {
                            FirestoreNotification.TYPE_LIKE,
                            FirestoreNotification.TYPE_STORY_REACTION -> ActivityType.LIKE
                            FirestoreNotification.TYPE_COMMENT -> ActivityType.COMMENT
                            FirestoreNotification.TYPE_FOLLOW -> ActivityType.FOLLOW
                            else -> ActivityType.MENTION
                        }
                        val actionText = when {
                            fn.type.equals(FirestoreNotification.TYPE_STORY_REACTION, ignoreCase = true) ->
                                fn.body.ifBlank { "reacted to your story." }
                            activityType == ActivityType.LIKE -> "liked your post."
                            activityType == ActivityType.COMMENT -> "commented on your post:"
                            activityType == ActivityType.FOLLOW -> "started following you."
                            else -> fn.body.ifBlank { "sent you a notification." }
                        }
                        val createdDate = fn.createdAt?.toDate()
                        val createdMs = createdDate?.time ?: System.currentTimeMillis()
                        ActivityItem(
                            id = fn.id,
                            username = fn.senderUsername,
                            userAvatarUrl = fn.senderAvatarUrl.ifBlank {
                                "https://i.pravatar.cc/150?u=${fn.senderUsername}"
                            },
                            actionText = actionText,
                            timeAgo = formatCommentTimestamp(createdDate),
                            section = computeActivitySection(createdMs),
                            type = activityType,
                            targetPostImageUrl = fn.targetPostImageUrl.ifBlank { null },
                            commentSnippet = if (activityType == ActivityType.COMMENT) fn.body else null,
                            isFollowing = if (activityType == ActivityType.FOLLOW) isFollowingUsername(fn.senderUsername) else false,
                            targetId = fn.targetId.ifBlank { null },
                            isRead = fn.read,
                            syncedToCloud = true,
                            timestampMillis = createdMs
                        )
                    }
                    repository.syncCloudNotificationsAsActivities(mapped)
                    _notificationSyncState.value = NotificationSyncState.Synced

                    runCatching {
                        val appCtx = InstagramApplication.instance
                        newlyArrived.take(3).forEach { latest ->
                            val isViewingActiveChat = latest.type.equals(FirestoreNotification.TYPE_MESSAGE, ignoreCase = true) &&
                                _isMessagesOpen.value &&
                                _activeConversation.value?.id == latest.targetId
                            if (isViewingActiveChat) {
                                markNotificationRead(latest.id)
                            } else {
                                NotificationHelper.showNotification(
                                    context = appCtx,
                                    type = latest.type,
                                    title = latest.title.ifBlank { "New ${latest.type}" },
                                    body = latest.body,
                                    targetId = latest.targetId.ifBlank { null },
                                    sender = latest.senderUsername,
                                    senderAvatarUrl = latest.senderAvatarUrl,
                                    postImageUrl = latest.targetPostImageUrl.ifBlank { null },
                                    emitInAppBanner = false
                                )
                                showInAppNotificationBanner(
                                    FcmNotificationEvent(
                                        id = "cloud_${latest.id}",
                                        type = latest.type,
                                        title = latest.title.ifBlank { "New ${latest.type}" },
                                        body = latest.body,
                                        sender = latest.senderUsername,
                                        targetId = latest.targetId.ifBlank { null },
                                        senderAvatarUrl = latest.senderAvatarUrl,
                                        postImageUrl = latest.targetPostImageUrl.ifBlank { null }
                                    )
                                )
                            }
                        }
                    }
                }.onFailure { err ->
                    _notificationSyncState.value = NotificationSyncState.Error(
                        err.message ?: "Unable to stream live notifications"
                    )
                }
            }
        }
    }

    private fun dispatchPostLikeNotification(post: Post) {
        val service = firestoreNotificationService ?: return
        if (!service.isUserSignedIn()) return
        val own = userProfile.value
        if (post.authorName.equals(own.username, ignoreCase = true) || repository.isUserBlocked(post.authorName)) return
        val candidate = resolveUserProfileCandidate(post.authorName)
        val recipientId = post.authorId.takeIf { it.isNotBlank() }
            ?: FirestoreUserService.canonicalTargetUserId(candidate.id, post.authorName)
        if (recipientId == service.currentUserId()) return
        viewModelScope.launch {
            service.sendNotificationEvent(
                recipientId = recipientId,
                senderUsername = own.username,
                senderAvatarUrl = own.avatarUrl,
                type = FirestoreNotification.TYPE_LIKE,
                title = "❤️ New Like",
                body = "${own.username} liked your post: \"${post.caption.take(80)}\"",
                targetId = post.id,
                targetPostImageUrl = post.imageUrl
            )
        }
    }

    private fun dispatchPostCommentNotification(post: Post, commentText: String) {
        val service = firestoreNotificationService ?: return
        if (!service.isUserSignedIn()) return
        val own = userProfile.value
        if (post.authorName.equals(own.username, ignoreCase = true) || repository.isUserBlocked(post.authorName)) return
        val candidate = resolveUserProfileCandidate(post.authorName)
        val recipientId = post.authorId.takeIf { it.isNotBlank() }
            ?: FirestoreUserService.canonicalTargetUserId(candidate.id, post.authorName)
        if (recipientId == service.currentUserId()) return
        viewModelScope.launch {
            service.sendNotificationEvent(
                recipientId = recipientId,
                senderUsername = own.username,
                senderAvatarUrl = own.avatarUrl,
                type = FirestoreNotification.TYPE_COMMENT,
                title = "💬 New Comment from ${own.username}",
                body = commentText.take(450),
                targetId = post.id,
                targetPostImageUrl = post.imageUrl
            )
        }
    }

    private fun dispatchReelLikeNotification(reel: Reel) {
        val service = firestoreNotificationService ?: return
        if (!service.isUserSignedIn()) return
        val own = userProfile.value
        if (reel.authorUsername.equals(own.username, ignoreCase = true) || repository.isUserBlocked(reel.authorUsername)) return
        val candidate = resolveUserProfileCandidate(reel.authorUsername)
        val recipientId = FirestoreUserService.canonicalTargetUserId(candidate.id, reel.authorUsername)
        if (recipientId == service.currentUserId()) return
        viewModelScope.launch {
            service.sendNotificationEvent(
                recipientId = recipientId,
                senderUsername = own.username,
                senderAvatarUrl = own.avatarUrl,
                type = FirestoreNotification.TYPE_LIKE,
                title = "❤️ New Reel Like",
                body = "${own.username} liked your reel: \"${reel.caption.take(80)}\"",
                targetId = reel.id,
                targetPostImageUrl = reel.videoThumbnailUrl
            )
        }
    }

    private fun dispatchReelCommentNotification(reel: Reel, commentText: String) {
        val service = firestoreNotificationService ?: return
        if (!service.isUserSignedIn()) return
        val own = userProfile.value
        if (reel.authorUsername.equals(own.username, ignoreCase = true) || repository.isUserBlocked(reel.authorUsername)) return
        val candidate = resolveUserProfileCandidate(reel.authorUsername)
        val recipientId = FirestoreUserService.canonicalTargetUserId(candidate.id, reel.authorUsername)
        if (recipientId == service.currentUserId()) return
        viewModelScope.launch {
            service.sendNotificationEvent(
                recipientId = recipientId,
                senderUsername = own.username,
                senderAvatarUrl = own.avatarUrl,
                type = FirestoreNotification.TYPE_COMMENT,
                title = "💬 New Comment from ${own.username}",
                body = commentText.take(450),
                targetId = reel.id,
                targetPostImageUrl = reel.videoThumbnailUrl
            )
        }
    }

    private suspend fun dispatchDirectMessageNotification(
        recipientId: String,
        conversationId: String,
        messageText: String,
        isEncrypted: Boolean = true
    ) {
        val service = firestoreNotificationService ?: return
        if (!service.isUserSignedIn()) return
        val own = userProfile.value
        if (recipientId == service.currentUserId()) return
        val privacyBody = if (isEncrypted) {
            "🔒 Sent you an end-to-end encrypted message"
        } else {
            messageText.take(140)
        }
        service.sendNotificationEvent(
            recipientId = recipientId,
            senderUsername = own.username,
            senderAvatarUrl = own.avatarUrl,
            type = FirestoreNotification.TYPE_MESSAGE,
            title = "✉️ Message from ${own.username}",
            body = privacyBody,
            targetId = conversationId
        )
    }

    private fun dispatchFollowNotification(targetUser: FirestoreUser) {
        val service = firestoreNotificationService ?: return
        if (!service.isUserSignedIn()) return
        val own = userProfile.value
        if (targetUser.username.equals(own.username, ignoreCase = true) || repository.isUserBlocked(targetUser.username)) return
        val recipientId = FirestoreUserService.canonicalTargetUserId(targetUser.id, targetUser.username)
        if (recipientId == service.currentUserId()) return
        viewModelScope.launch {
            service.sendNotificationEvent(
                recipientId = recipientId,
                senderUsername = own.username,
                senderAvatarUrl = own.avatarUrl,
                type = FirestoreNotification.TYPE_FOLLOW,
                title = "👤 New Follower",
                body = "${own.displayName} (@${own.username}) started following you.",
                targetId = own.username
            )
        }
    }

    private fun dispatchStoryReactionNotification(
        story: Story?,
        storyId: String,
        storyAuthorUsername: String,
        recipientId: String,
        emoji: String
    ) {
        val service = firestoreNotificationService ?: return
        if (!service.isUserSignedIn()) return
        val own = userProfile.value
        if (storyAuthorUsername.equals(own.username, ignoreCase = true) ||
            repository.isUserBlocked(storyAuthorUsername) ||
            recipientId.isBlank() ||
            recipientId == service.currentUserId()
        ) {
            return
        }
        val cleanEmoji = emoji.trim().ifBlank { "❤️" }
        val thumbUrl = story?.effectiveThumbnailUrl().orEmpty()
        viewModelScope.launch {
            service.sendNotificationEvent(
                recipientId = recipientId,
                senderUsername = own.username,
                senderAvatarUrl = own.avatarUrl,
                type = FirestoreNotification.TYPE_STORY_REACTION,
                title = "$cleanEmoji Story Reaction from ${own.username}",
                body = "${own.username} reacted $cleanEmoji to your story",
                targetId = storyId,
                targetPostImageUrl = thumbUrl
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { liveController.release() }
    }
}

