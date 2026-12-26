package com.example.ui.components

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Story
import com.example.filters.PhotoFilter
import com.example.ui.screens.CommentsBottomSheet
import com.example.ui.screens.CreatePostSheet
import com.example.ui.screens.FeedCameraStudio
import com.example.ui.screens.ReelCameraStudio
import com.example.ui.screens.ReelCommentsBottomSheet
import com.example.ui.screens.StoryCameraStudio
import com.example.ui.screens.StoryCaptureMode
import com.example.ui.screens.StoryViewerDialog
import com.example.ui.viewmodel.InstagramViewModel

@Composable
internal fun MainMediaAndFeedOverlays(viewModel: InstagramViewModel) {
    val context = LocalContext.current
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val followedStories by viewModel.followedStories.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val selectedStory by viewModel.selectedStory.collectAsStateWithLifecycle()
    val selectedHighlight by viewModel.selectedHighlight.collectAsStateWithLifecycle()
    val commentingPost by viewModel.commentingPost.collectAsStateWithLifecycle()
    val commentsSyncState by viewModel.commentsSyncState.collectAsStateWithLifecycle()
    val commentingReel by viewModel.commentingReel.collectAsStateWithLifecycle()
    val reelCommentsSyncState by viewModel.reelCommentsSyncState.collectAsStateWithLifecycle()
    val currentAuthUserId by viewModel.currentAuthUserId.collectAsStateWithLifecycle()
    val isCreatePostOpen by viewModel.isCreatePostOpen.collectAsStateWithLifecycle()
    val pendingPostImageUri by viewModel.pendingPostImageUri.collectAsStateWithLifecycle()
    val isStoryCameraOpen by viewModel.isStoryCameraOpen.collectAsStateWithLifecycle()
    val pendingStoryMediaUrl by viewModel.pendingStoryMediaUrl.collectAsStateWithLifecycle()
    val isRecordingReelOpen by viewModel.isRecordingReelOpen.collectAsStateWithLifecycle()
    val isFeedCameraOpen by viewModel.isFeedCameraOpen.collectAsStateWithLifecycle()
    val storiesSyncState by viewModel.storiesSyncState.collectAsStateWithLifecycle()
    val storyReactionsByStoryId by viewModel.storyReactionsByStoryId.collectAsStateWithLifecycle()
    val storyReactionSyncState by viewModel.storyReactionSyncState.collectAsStateWithLifecycle()
    val trendingAudioTracks by viewModel.trendingAudioTracks.collectAsStateWithLifecycle()
    val localAudioTracks by viewModel.localAudioTracks.collectAsStateWithLifecycle()
    val selectedReelAudio by viewModel.selectedReelAudio.collectAsStateWithLifecycle()

    selectedStory?.let { story ->
        val rawPool = if (followedStories.any { it.id == story.id }) followedStories else stories
        val orderedSessionStoryIds = remember(story.id) {
            val now = System.currentTimeMillis()
            val active = rawPool.filter { !it.isExpired(now) }
                .sortedWith(
                    compareByDescending<Story> { it.isOwnStory }
                        .thenBy { it.isSeen }
                        .thenByDescending { it.createdAt }
                )
            val grouped = LinkedHashMap<String, MutableList<Story>>()
            active.forEach { s ->
                val key = if (s.isOwnStory) "own:${s.username.trim().lowercase()}" else s.username.trim().lowercase()
                grouped.getOrPut(key) { mutableListOf() }.add(s)
            }
            grouped.values.flatten().map { it.id }
        }
        val viewerStories = remember(orderedSessionStoryIds, rawPool) {
            val byId = rawPool.associateBy { it.id }
            val resolved = orderedSessionStoryIds.mapNotNull { byId[it] }
            resolved.ifEmpty { listOf(story) }
        }
        val initialIdx = remember(story.id, viewerStories) {
            viewerStories.indexOfFirst { it.id == story.id }.takeIf { it >= 0 } ?: 0
        }
        StoryViewerDialog(
            stories = viewerStories,
            initialIndex = initialIdx,
            onClose = { viewModel.closeStory() },
            onStorySeen = { viewModel.markStorySeen(it) },
            onAddStoryClick = { viewModel.openStoryCamera() },
            onSendStoryReaction = { username, storyId, reaction ->
                viewModel.sendStoryReaction(username, storyId, reaction)
            },
            onDeleteStory = { viewModel.deleteStory(it) },
            storyReactionsMap = storyReactionsByStoryId,
            reactionSyncState = storyReactionSyncState,
            onActiveStoryChanged = { viewModel.observeStoryReactions(it.id) }
        )
    }

    selectedHighlight?.let { highlight ->
        HighlightViewerDialog(
            highlight = highlight,
            onClose = { viewModel.closeHighlight() }
        )
    }

    commentingPost?.let { post ->
        CommentsBottomSheet(
            post = post,
            currentUserAvatar = userProfile.avatarUrl,
            currentUsername = userProfile.username,
            currentAuthUserId = currentAuthUserId,
            syncState = commentsSyncState,
            onDismiss = { viewModel.closeComments() },
            onAddComment = { postId, text -> viewModel.addComment(postId, text) },
            onReactComment = { commentId, emoji ->
                viewModel.addCommentReaction(post.id, commentId, emoji)
            },
            onToggleCommentLike = { commentId ->
                viewModel.toggleCommentLike(post.id, commentId)
            },
            onDeleteComment = { commentId ->
                viewModel.deleteComment(post.id, commentId)
            },
            onBlockUser = { viewModel.blockUser(it) },
            onAuthorClick = { viewModel.openUserProfile(it) },
            onGoogleAuthSuccess = { viewModel.refreshActiveCommentsSync() },
            onRetrySync = { viewModel.refreshActiveCommentsSync() }
        )
    }

    commentingReel?.let { reel ->
        ReelCommentsBottomSheet(
            reel = reel,
            currentUserAvatar = userProfile.avatarUrl,
            currentUsername = userProfile.username,
            currentAuthUserId = currentAuthUserId,
            syncState = reelCommentsSyncState,
            onDismiss = { viewModel.closeReelComments() },
            onAddComment = { reelId, text -> viewModel.addReelComment(reelId, text) },
            onReactComment = { commentId, emoji ->
                viewModel.addReelCommentReaction(reel.id, commentId, emoji)
            },
            onToggleCommentLike = { commentId ->
                viewModel.toggleReelCommentLike(reel.id, commentId)
            },
            onDeleteComment = { commentId ->
                viewModel.deleteReelComment(reel.id, commentId)
            },
            onBlockUser = { viewModel.blockUser(it) },
            onAuthorClick = { viewModel.openUserProfile(it) },
            onGoogleAuthSuccess = { viewModel.refreshActiveReelCommentsSync() },
            onRetrySync = { viewModel.refreshActiveReelCommentsSync() }
        )
    }

    if (isStoryCameraOpen) {
        StoryCameraStudio(
            storiesSyncState = storiesSyncState,
            initialCapturedMediaUrl = pendingStoryMediaUrl,
            initialCaptureMode = if (!pendingStoryMediaUrl.isNullOrBlank()) {
                StoryCaptureMode.PHOTO
            } else {
                StoryCaptureMode.VIDEO_15S
            },
            onGoogleAuthSuccess = { viewModel.refreshStoriesSync() },
            onDismiss = { viewModel.closeStoryCamera() },
            onPostStory = { mediaUrl, caption, mediaType, durationSeconds, filterName ->
                viewModel.postStory(mediaUrl, caption, mediaType, durationSeconds, filterName)
                val suffix = if (mediaType == "video") "${durationSeconds}s video " else ""
                val statusMsg = if (currentAuthUserId != null) {
                    "${suffix}Story uploaded to Firestore • Expires in 24h ⏳"
                } else {
                    "${suffix}Story saved for 24h • Sign in to sync to cloud"
                }
                Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (isRecordingReelOpen) {
        ReelCameraStudio(
            onDismiss = { viewModel.closeRecordReel() },
            onPostReel = { videoUrl, caption ->
                viewModel.addReel(videoUrl, caption)
                Toast.makeText(context, "Reel posted successfully! 🎬", Toast.LENGTH_SHORT).show()
            },
            trendingTracks = trendingAudioTracks,
            localTracks = localAudioTracks,
            selectedAudio = selectedReelAudio,
            onSelectAudio = { selection ->
                viewModel.selectReelAudio(
                    track = selection.track,
                    startOffsetMs = selection.startOffsetMs,
                    musicVolume = selection.musicVolume,
                    originalAudioVolume = selection.originalAudioVolume
                )
            },
            onClearAudio = { viewModel.clearReelAudioSelection() },
            onImportLocalAudio = { title, artist, duration, uri ->
                viewModel.addLocalAudioTrack(
                    title = title,
                    artist = artist,
                    durationSeconds = duration,
                    audioUrl = uri
                )
            },
            onPostReelWithAudio = { videoUrl, caption, audioSelection ->
                viewModel.addReel(videoUrl, caption, audioSelection)
                Toast.makeText(context, "Reel posted successfully! 🎬", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (isFeedCameraOpen) {
        FeedCameraStudio(
            onDismiss = { viewModel.closeFeedCamera() },
            onPublishPost = { imageUrl, caption, location, filter, intensity, mediaType, videoUrl ->
                viewModel.addPost(
                    imageUrl = imageUrl,
                    caption = caption,
                    location = location,
                    filter = filter,
                    filterIntensity = intensity,
                    mediaType = mediaType,
                    videoUrl = videoUrl
                )
                val label = if (mediaType == "video") "Video post" else "Photo post"
                Toast.makeText(context, "$label published to your feed! 🎥", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (isCreatePostOpen) {
        CreatePostSheet(
            initialImageUrl = pendingPostImageUri,
            onDismiss = { viewModel.closeCreatePost() },
            onOpenCameraXStudio = { viewModel.openFeedCamera() },
            onOpenStoryCamera = {
                viewModel.closeCreatePost()
                viewModel.openStoryCamera()
            },
            onPostCreated = { imageUrl, caption, location, filter, intensity ->
                viewModel.addPost(imageUrl, caption, location, filter, intensity)
                val suffix = if (filter != PhotoFilter.ORIGINAL) " (${filter.displayName})" else ""
                Toast.makeText(context, "Post shared$suffix to your profile and feed! 📸", Toast.LENGTH_SHORT).show()
            }
        )
    }
}
