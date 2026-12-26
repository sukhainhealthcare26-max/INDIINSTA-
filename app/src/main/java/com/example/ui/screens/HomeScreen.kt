package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.LiveStream
import com.example.data.model.Post
import com.example.data.model.Story
import com.example.data.model.SuggestedUser
import com.example.data.model.UserProfile
import com.example.ui.components.EphemeralStoriesBar
import com.example.ui.components.LiveStreamStrip
import com.example.ui.components.PostCard
import com.example.ui.theme.IgBlue
import com.example.ui.viewmodel.FeedSyncState
import com.example.ui.viewmodel.LikesSyncState
import com.example.ui.viewmodel.StoriesSyncState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    posts: List<Post>,
    stories: List<Story>,
    suggestedUsers: List<SuggestedUser>,
    currentUserProfile: UserProfile,
    onStoryClick: (Story) -> Unit,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onOpenComments: (Post) -> Unit,
    onToggleFollowSuggested: (String) -> Unit,
    onViewProfile: () -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onBlockUser: (String) -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onOpenDiscoverPeople: () -> Unit = {},
    onAddStoryClick: () -> Unit = {},
    onMessageAuthor: ((String) -> Unit)? = null,
    followedUsernames: Set<String>? = null,
    storiesSyncState: StoriesSyncState = StoriesSyncState.LocalOnly,
    onRefreshStories: (() -> Unit)? = null,
    likesSyncState: LikesSyncState = LikesSyncState.LocalOnly,
    onRetryLikesSync: (() -> Unit)? = null,
    onSendPostToDm: ((Post) -> Unit)? = null,
    onOpenPostInsights: ((Post) -> Unit)? = null,
    onRecordProfileVisitFromPost: ((String, String) -> Unit)? = null,
    feedSyncState: FeedSyncState = FeedSyncState.Idle,
    onDismissFeedSyncStatus: () -> Unit = {},
    onPickPhotoStory: ((String) -> Unit)? = null,
    onReportPost: ((Post, String) -> Unit)? = null,
    activeLiveStreams: List<LiveStream> = emptyList(),
    onGoLiveClick: (() -> Unit)? = null,
    onWatchLiveClick: ((LiveStream) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp

        if (isWideScreen) {
            // Tablet / Desktop layout with Side Suggestions (like HTML <aside class="right">)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                // Center Feed
                Box(
                    modifier = Modifier
                        .widthIn(max = 500.dp)
                        .fillMaxHeight()
                ) {
                    FeedContent(
                        posts = posts,
                        stories = stories,
                        currentUserProfile = currentUserProfile,
                        onStoryClick = onStoryClick,
                        onToggleLike = onToggleLike,
                        onDoubleTapLike = onDoubleTapLike,
                        onToggleSave = onToggleSave,
                        onAddComment = onAddComment,
                        onOpenComments = onOpenComments,
                        isRefreshing = isRefreshing,
                        onRefresh = onRefresh,
                        onBlockUser = onBlockUser,
                        onAuthorClick = onAuthorClick,
                        onOpenDiscoverPeople = onOpenDiscoverPeople,
                        onAddStoryClick = onAddStoryClick,
                        onMessageAuthor = onMessageAuthor,
                        followedUsernames = followedUsernames,
                        storiesSyncState = storiesSyncState,
                        onRefreshStories = onRefreshStories,
                        likesSyncState = likesSyncState,
                        onRetryLikesSync = onRetryLikesSync,
                        onSendPostToDm = onSendPostToDm,
                        onOpenPostInsights = onOpenPostInsights,
                        onRecordProfileVisitFromPost = onRecordProfileVisitFromPost,
                        feedSyncState = feedSyncState,
                        onDismissFeedSyncStatus = onDismissFeedSyncStatus,
                        onPickPhotoStory = onPickPhotoStory,
                        onReportPost = onReportPost,
                        activeLiveStreams = activeLiveStreams,
                        onGoLiveClick = onGoLiveClick,
                        onWatchLiveClick = onWatchLiveClick
                    )
                }

                Spacer(modifier = Modifier.width(36.dp))

                // Right Pane - Suggestions
                SuggestionsSidebar(
                    currentUserProfile = currentUserProfile,
                    suggestedUsers = suggestedUsers,
                    onToggleFollowSuggested = onToggleFollowSuggested,
                    onViewProfile = onViewProfile,
                    onOpenDiscoverPeople = onOpenDiscoverPeople,
                    modifier = Modifier.width(300.dp)
                )
            }
        } else {
            // Mobile layout
            FeedContent(
                posts = posts,
                stories = stories,
                currentUserProfile = currentUserProfile,
                onStoryClick = onStoryClick,
                onToggleLike = onToggleLike,
                onDoubleTapLike = onDoubleTapLike,
                onToggleSave = onToggleSave,
                onAddComment = onAddComment,
                onOpenComments = onOpenComments,
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                onBlockUser = onBlockUser,
                onAuthorClick = onAuthorClick,
                onOpenDiscoverPeople = onOpenDiscoverPeople,
                onAddStoryClick = onAddStoryClick,
                onMessageAuthor = onMessageAuthor,
                followedUsernames = followedUsernames,
                storiesSyncState = storiesSyncState,
                onRefreshStories = onRefreshStories,
                likesSyncState = likesSyncState,
                onRetryLikesSync = onRetryLikesSync,
                onSendPostToDm = onSendPostToDm,
                onOpenPostInsights = onOpenPostInsights,
                onRecordProfileVisitFromPost = onRecordProfileVisitFromPost,
                feedSyncState = feedSyncState,
                onDismissFeedSyncStatus = onDismissFeedSyncStatus,
                onPickPhotoStory = onPickPhotoStory,
                onReportPost = onReportPost,
                activeLiveStreams = activeLiveStreams,
                onGoLiveClick = onGoLiveClick,
                onWatchLiveClick = onWatchLiveClick
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedContent(
    posts: List<Post>,
    stories: List<Story>,
    currentUserProfile: UserProfile,
    onStoryClick: (Story) -> Unit,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onOpenComments: (Post) -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onBlockUser: (String) -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onOpenDiscoverPeople: () -> Unit = {},
    onAddStoryClick: () -> Unit = {},
    onMessageAuthor: ((String) -> Unit)? = null,
    followedUsernames: Set<String>? = null,
    storiesSyncState: StoriesSyncState = StoriesSyncState.LocalOnly,
    onRefreshStories: (() -> Unit)? = null,
    likesSyncState: LikesSyncState = LikesSyncState.LocalOnly,
    onRetryLikesSync: (() -> Unit)? = null,
    onSendPostToDm: ((Post) -> Unit)? = null,
    onOpenPostInsights: ((Post) -> Unit)? = null,
    onRecordProfileVisitFromPost: ((String, String) -> Unit)? = null,
    feedSyncState: FeedSyncState = FeedSyncState.Idle,
    onDismissFeedSyncStatus: () -> Unit = {},
    onPickPhotoStory: ((String) -> Unit)? = null,
    onReportPost: ((Post, String) -> Unit)? = null,
    activeLiveStreams: List<LiveStream> = emptyList(),
    onGoLiveClick: (() -> Unit)? = null,
    onWatchLiveClick: ((LiveStream) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pullToRefreshState = rememberPullToRefreshState()
    val feedListState = rememberLazyListState()
    var lastObservedTopPostId by remember { mutableStateOf(posts.firstOrNull()?.id) }

    LaunchedEffect(posts.firstOrNull()?.id) {
        val topPost = posts.firstOrNull()
        if (topPost != null && topPost.id != lastObservedTopPostId) {
            lastObservedTopPostId = topPost.id
            if (topPost.authorName == currentUserProfile.username && topPost.timeAgo == "Just now") {
                feedListState.animateScrollToItem(0)
            }
        } else if (topPost == null) {
            lastObservedTopPostId = null
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullToRefreshState,
                isRefreshing = isRefreshing,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .testTag("feed_pull_to_refresh_indicator")
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("feed_swipe_refresh")
    ) {
        LazyColumn(
            state = feedListState,
            contentPadding = PaddingValues(bottom = 88.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("feed_lazy_column")
        ) {
            // Horizontal Followed Ephemeral Stories Bar
            item(key = "stories_row") {
                EphemeralStoriesBar(
                    stories = stories,
                    currentUserAvatar = currentUserProfile.avatarUrl,
                    onStoryClick = onStoryClick,
                    onAddStoryClick = onAddStoryClick,
                    followedUsernames = followedUsernames,
                    syncState = storiesSyncState,
                    onRefreshStories = onRefreshStories,
                    onOpenDiscoverPeople = onOpenDiscoverPeople,
                    onPickPhotoStory = onPickPhotoStory
                )
                if (onGoLiveClick != null) {
                    LiveStreamStrip(
                        activeStreams = activeLiveStreams,
                        onGoLiveClick = onGoLiveClick,
                        onWatchLiveClick = { stream -> onWatchLiveClick?.invoke(stream) }
                    )
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }

            if (feedSyncState is FeedSyncState.Error || (feedSyncState is FeedSyncState.Synced && feedSyncState.syncedPostsCount > 0)) {
                item(key = "feed_sync_status_banner") {
                    FeedSyncStatusBanner(
                        feedSyncState = feedSyncState,
                        onRetry = onRefresh,
                        onDismiss = onDismissFeedSyncStatus
                    )
                }
            }

            if (likesSyncState is LikesSyncState.Error || likesSyncState is LikesSyncState.Syncing || likesSyncState is LikesSyncState.Synced) {
                item(key = "likes_sync_banner") {
                    LikesSyncStatusBanner(
                        likesSyncState = likesSyncState,
                        onRetry = onRetryLikesSync
                    )
                }
            }

            // Vertical Feed List of Post Cards or Empty State
            if (posts.isEmpty()) {
                item(key = "feed_empty_state") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp)
                            .testTag("feed_empty_state")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = "No posts yet",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Your feed is quiet",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Follow creators or refresh to see new photos and captions in your feed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.testTag("feed_empty_refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Refresh")
                                }
                                Button(
                                    onClick = onOpenDiscoverPeople,
                                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                                    modifier = Modifier.testTag("feed_empty_discover_button")
                                ) {
                                    Text("Discover People", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            } else {
                items(
                    items = posts,
                    key = { it.id }
                ) { post ->
                    PostCard(
                        post = post,
                        currentUserAvatar = currentUserProfile.avatarUrl,
                        onToggleLike = onToggleLike,
                        onDoubleTapLike = onDoubleTapLike,
                        onToggleSave = onToggleSave,
                        onAddComment = onAddComment,
                        onOpenComments = onOpenComments,
                        onBlockUser = onBlockUser,
                        onAuthorClick = { username ->
                            if (onRecordProfileVisitFromPost != null) {
                                onRecordProfileVisitFromPost(post.id, username)
                            } else {
                                onAuthorClick(username)
                            }
                        },
                        onMessageAuthor = onMessageAuthor,
                        onSendPostToDm = onSendPostToDm,
                        onOpenInsights = onOpenPostInsights,
                        onReportPost = onReportPost
                    )
                }

                item(key = "feed_end_footer") {
                    // End of feed footer
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp)
                    ) {
                        Text(
                            text = "🎉 You're all caught up",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "You've seen all new posts from the past 3 days.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("feed_footer_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Refresh", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = onOpenDiscoverPeople,
                                modifier = Modifier.testTag("feed_discover_people_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Discover People", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionsSidebar(
    currentUserProfile: UserProfile,
    suggestedUsers: List<SuggestedUser>,
    onToggleFollowSuggested: (String) -> Unit,
    onViewProfile: () -> Unit,
    onOpenDiscoverPeople: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(top = 24.dp)
            .testTag("suggestions_sidebar")
    ) {
        // User Profile Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onViewProfile)
                .padding(vertical = 8.dp)
        ) {
            AsyncImage(
                model = currentUserProfile.avatarUrl,
                contentDescription = "Your profile",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentUserProfile.username,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = currentUserProfile.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "Switch",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = IgBlue
                ),
                modifier = Modifier.clickable { }
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Suggestions Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Suggestions For You",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "See All",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clickable { onOpenDiscoverPeople() }
                    .testTag("see_all_suggestions_button")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Suggested users list
        for (user in suggestedUsers) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                AsyncImage(
                    model = user.avatarUrl,
                    contentDescription = user.username,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.username,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user.subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (user.isFollowing) {
                    OutlinedButton(
                        onClick = { onToggleFollowSuggested(user.id) },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("Following", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                } else {
                    Button(
                        onClick = { onToggleFollowSuggested(user.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("Follow", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LikesSyncStatusBanner(
    likesSyncState: LikesSyncState,
    onRetry: (() -> Unit)?
) {
    val isError = likesSyncState is LikesSyncState.Error
    Surface(
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(if (isError) "likes_sync_error_banner" else "live_likes_sync_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                when (likesSyncState) {
                    is LikesSyncState.Syncing -> {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Syncing live post likes...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is LikesSyncState.Synced -> {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = "Real-time Firestore likes synced",
                            tint = IgBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Real-time likes synced with Firestore",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is LikesSyncState.Error -> {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = "Likes sync error",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = likesSyncState.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    else -> Unit
                }
            }
            if (isError && onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("likes_sync_retry_button")
                ) {
                    Text("Retry", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FeedSyncStatusBanner(
    feedSyncState: FeedSyncState,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val isError = feedSyncState is FeedSyncState.Error
    Surface(
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("feed_sync_status_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Outlined.CloudOff else Icons.Default.CloudDone,
                contentDescription = if (isError) "Feed sync failed" else "Feed synced",
                tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = when (feedSyncState) {
                    is FeedSyncState.Error -> feedSyncState.message
                    is FeedSyncState.Synced -> "Synced ${feedSyncState.syncedPostsCount} latest post(s) • ${feedSyncState.timestampLabel}"
                    else -> ""
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isError) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("feed_sync_retry_button")
                ) {
                    Text("Retry", fontWeight = FontWeight.Bold)
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("feed_sync_dismiss_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss feed sync status",
                    tint = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
