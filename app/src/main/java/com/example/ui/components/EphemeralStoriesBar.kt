package com.example.ui.components

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Story
import com.example.ui.viewmodel.StoriesSyncState
import com.example.utils.CameraPhotoHelper

private data class StoryAvatarGroup(
    val userKey: String,
    val representative: Story,
    val totalCount: Int,
    val hasVideoStory: Boolean
)

/**
 * Horizontal list component at the top of the feed that displays circular avatars for active
 * (non-expired 24h) ephemeral photo & video Stories alongside the user's own Story.
 * Video stories launch into the full-screen Media3 ExoPlayer viewer when tapped.
 */
@Composable
fun EphemeralStoriesBar(
    stories: List<Story>,
    currentUserAvatar: String,
    onStoryClick: (Story) -> Unit,
    onAddStoryClick: () -> Unit = {},
    followedUsernames: Set<String>? = null,
    syncState: StoriesSyncState = StoriesSyncState.LocalOnly,
    onRefreshStories: (() -> Unit)? = null,
    onOpenDiscoverPeople: (() -> Unit)? = null,
    onPickPhotoStory: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context: Context = LocalContext.current
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val persistedUrl = CameraPhotoHelper.persistUriToStoryStorage(
                context = context,
                sourceUri = uri,
                isVideo = false
            )
            if (onPickPhotoStory != null) {
                onPickPhotoStory(persistedUrl)
            } else {
                onAddStoryClick()
            }
        }
    }
    val activeStories = remember(stories, followedUsernames) {
        val now = System.currentTimeMillis()
        val followedLower = followedUsernames?.map { it.trim().lowercase() }?.toSet()
        stories
            .filter { !it.isExpired(now) }
            .filter { story ->
                followedLower == null ||
                    story.isOwnStory ||
                    followedLower.contains(story.username.trim().lowercase())
            }
            .sortedWith(
                compareByDescending<Story> { it.isOwnStory }
                    .thenBy { it.isSeen }
                    .thenByDescending { it.createdAt }
            )
    }

    val avatarGroups = remember(activeStories) {
        val grouped = LinkedHashMap<String, MutableList<Story>>()
        activeStories.forEach { story ->
            val key = if (story.isOwnStory) {
                "own:${story.username.trim().lowercase()}"
            } else {
                story.username.trim().lowercase()
            }
            grouped.getOrPut(key) { mutableListOf() }.add(story)
        }
        grouped.entries.map { (key, userStories) ->
            // Prefer first unseen story, otherwise newest story
            val representative = userStories.firstOrNull { !it.isSeen } ?: userStories.first()
            val allSeen = userStories.all { it.isSeen }
            StoryAvatarGroup(
                userKey = key,
                representative = if (representative.isSeen != allSeen) {
                    representative.copy(isSeen = allSeen)
                } else {
                    representative
                },
                totalCount = userStories.size,
                hasVideoStory = userStories.any { it.isVideoStory() && it.effectiveVideoUrl().isNotBlank() }
            )
        }
    }

    val hasOwnStory = avatarGroups.any { it.representative.isOwnStory }
    val followedCreatorGroups = remember(avatarGroups) {
        avatarGroups.filterNot { it.representative.isOwnStory }
    }
    val videoStoriesCount = remember(activeStories) {
        activeStories.count { it.isVideoStory() && it.effectiveVideoUrl().isNotBlank() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .testTag("ephemeral_stories_bar")
    ) {
        // Row 1: Title, Following count pill, and right-aligned live sync indicator
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 4.dp)
        ) {
            Text(
                text = stringResource(R.string.stories_title),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.testTag("stories_following_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (followedCreatorGroups.isNotEmpty()) {
                            "Following • ${followedCreatorGroups.size}"
                        } else {
                            "Following"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (videoStoriesCount > 0) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = "$videoStoriesCount video stories available",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            when (syncState) {
                is StoriesSyncState.Syncing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("stories_syncing_indicator")
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 1.8.dp,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Syncing",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is StoriesSyncState.Synced -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                enabled = onRefreshStories != null,
                                role = Role.Button
                            ) { onRefreshStories?.invoke() }
                            .padding(horizontal = 6.dp)
                            .testTag("stories_synced_badge")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = "Stories synced with Firestore",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "24h live",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is StoriesSyncState.Error -> {
                    if (onRefreshStories != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { onRefreshStories() }
                                .padding(horizontal = 6.dp)
                                .testTag("stories_retry_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudOff,
                                    contentDescription = "Retry syncing stories",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                else -> {
                    if (onRefreshStories != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { onRefreshStories() }
                                .padding(horizontal = 6.dp)
                                .testTag("stories_refresh_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh followed stories",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "24h",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Row 2: Scrollable quick creation chips (prevents overflow on compact/Hindi screens)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = onAddStoryClick)
                    .padding(horizontal = 2.dp)
                    .testTag("stories_add_story_button")
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = stringResource(R.string.stories_add_story_desc),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.stories_add_story_label),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            }

            if (onPickPhotoStory != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .padding(horizontal = 2.dp)
                        .testTag("stories_pick_photo_button")
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = stringResource(R.string.stories_photo_pick_desc),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.stories_photo_pick_label),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Horizontal Stories Tray
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stories_tray")
        ) {
            if (!hasOwnStory) {
                item(key = "own_story_empty_placeholder") {
                    StoryAvatar(
                        story = Story(
                            id = "own_story_empty",
                            username = "Your Story",
                            avatarUrl = currentUserAvatar,
                            storyImageUrl = "",
                            isSeen = true,
                            isOwnStory = true
                        ),
                        onClick = onAddStoryClick,
                        onAddStoryClick = onAddStoryClick
                    )
                }
            }

            items(
                items = avatarGroups,
                key = { "story_user_${it.userKey}" }
            ) { group ->
                val story = group.representative
                StoryAvatar(
                    story = story,
                    onClick = { onStoryClick(story) },
                    onAddStoryClick = if (story.isOwnStory) onAddStoryClick else null,
                    storyCount = group.totalCount,
                    hasVideoStory = group.hasVideoStory
                )
            }

            if (followedCreatorGroups.isEmpty() && onOpenDiscoverPeople != null) {
                item(key = "stories_discover_prompt") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .width(196.dp)
                            .height(88.dp)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button) { onOpenDiscoverPeople() }
                            .minimumInteractiveComponentSize()
                            .testTag("stories_empty_following_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Discover creators",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Follow creators",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Watch 24h video & photo stories here",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

