package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.Story
import com.example.data.model.StoryReaction
import com.example.filters.PhotoFilter
import com.example.filters.StoryFilterSupport
import com.example.filters.rememberFilteredImageRequest
import com.example.ui.theme.IgHeartRed
import com.example.ui.viewmodel.StoryReactionSyncState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen interactive story viewer overlay that triggers when a user
 * clicks on a circular story avatar.
 * Features:
 * - Segmented progress bars across stories
 * - Auto-advancing timer (5 seconds) with pause-on-press
 * - Left/Right tap zones for previous/next navigation
 * - Story author header with avatar, name, and timestamp
 * - Interactive reply input and quick emoji reactions
 * - Heart like toggle with feedback
 */
@Composable
fun StoryViewerOverlay(
    stories: List<Story>,
    initialIndex: Int,
    onClose: () -> Unit,
    onStorySeen: (String) -> Unit,
    onAddStoryClick: (() -> Unit)? = null,
    onSendStoryReaction: ((storyUsername: String, storyId: String, reaction: String) -> Unit)? = null,
    onDeleteStory: ((Story) -> Unit)? = null,
    storyReactionsMap: Map<String, List<StoryReaction>> = emptyMap(),
    reactionSyncState: StoryReactionSyncState = StoryReactionSyncState.Idle,
    onActiveStoryChanged: ((Story) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentIndex by remember { mutableIntStateOf(initialIndex.coerceIn(0, (stories.size - 1).coerceAtLeast(0))) }
    LaunchedEffect(stories.size) {
        if (stories.isEmpty()) {
            onClose()
        } else if (currentIndex > stories.lastIndex) {
            currentIndex = stories.lastIndex
        }
    }
    val currentStory = stories.getOrNull(currentIndex) ?: return

    val coroutineScope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var isPaused by remember { mutableStateOf(false) }
    var isReplyFocused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    val likedStories = remember { mutableStateMapOf<String, Boolean>() }
    val isCurrentLiked = likedStories[currentStory.id] ?: false
    var burstEvent by remember { mutableStateOf<Pair<Long, String>?>(null) }
    val burstAnim = remember { Animatable(0f) }
    val currentReactions = storyReactionsMap[currentStory.id].orEmpty()
    val effectivePaused = isPaused || isReplyFocused || replyText.isNotEmpty()

    BackHandler(onBack = onClose)

    // Reset any in-progress reply draft when advancing or switching stories
    LaunchedEffect(currentIndex) {
        replyText = ""
    }

    // Notify repository that current story was seen and observe Firestore reactions
    LaunchedEffect(currentStory.id) {
        onStorySeen(currentStory.id)
        onActiveStoryChanged?.invoke(currentStory)
    }

    LaunchedEffect(burstEvent?.first) {
        if (burstEvent != null) {
            burstAnim.snapTo(0f)
            burstAnim.animateTo(1f, animationSpec = tween(durationMillis = 850))
            burstEvent = null
        }
    }

    // Story progress timer (supports 1..15s ephemeral stories)
    val storyDurationMs = (currentStory.durationSeconds.coerceIn(1, 15) * 1000)
    var activeTimerIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(currentIndex, effectivePaused) {
        if (activeTimerIndex != currentIndex) {
            progress.snapTo(0f)
            activeTimerIndex = currentIndex
        }
        if (!effectivePaused) {
            val remaining = (1f - progress.value).coerceAtLeast(0.01f)
            val duration = (storyDurationMs * remaining).toInt().coerceAtLeast(250)
            val result = progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = duration, easing = LinearEasing)
            )
            // When progress completes, advance to next story or close
            if (result.endReason == androidx.compose.animation.core.AnimationEndReason.Finished) {
                if (currentIndex < stories.lastIndex) {
                    currentIndex += 1
                } else {
                    onClose()
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("full_screen_story_viewer")
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        // Drag down to dismiss
                        if (dragAmount.y > 40) {
                            onClose()
                        }
                    }
                }
        ) {
            // Full-screen Story Media (Media3 StoryVideoPlayer for remote/local video stories, filtered AsyncImage for photos)
            val videoStreamUrl = currentStory.effectiveVideoUrl()
            val customStoryColorFilter = remember(currentStory.filterName) {
                StoryFilterSupport.colorFilterForFilterName(currentStory.filterName)
            }
            if (currentStory.isVideoStory() && videoStreamUrl.isNotBlank()) {
                StoryVideoPlayer(
                    storyId = currentStory.id,
                    videoUrl = videoStreamUrl,
                    thumbnailUrl = currentStory.effectiveThumbnailUrl(),
                    contentDescription = "Story video from ${currentStory.username}",
                    isPaused = effectivePaused,
                    isMuted = isMuted,
                    colorFilter = customStoryColorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val useCustomMatrix = remember(currentStory.filterName) {
                    StoryFilterSupport.matchesCustomStoryFilter(currentStory.filterName)
                }
                if (useCustomMatrix) {
                    AsyncImage(
                        model = currentStory.effectiveThumbnailUrl(),
                        contentDescription = "Story from ${currentStory.username}",
                        contentScale = ContentScale.Crop,
                        colorFilter = customStoryColorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("story_image_${currentStory.id}")
                    )
                } else {
                    val storyFilter = remember(currentStory.filterName) {
                        PhotoFilter.entries.firstOrNull {
                            it.displayName.equals(currentStory.filterName, ignoreCase = true) ||
                                it.id.equals(currentStory.filterName, ignoreCase = true)
                        } ?: PhotoFilter.ORIGINAL
                    }
                    val filteredStoryRequest = rememberFilteredImageRequest(
                        imageUrl = currentStory.effectiveThumbnailUrl(),
                        filter = storyFilter,
                        crossfade = false
                    )
                    AsyncImage(
                        model = filteredStoryRequest,
                        contentDescription = "Story from ${currentStory.username}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("story_image_${currentStory.id}")
                    )
                }
            }

            // Vignette Gradient Overlay (Top and Bottom dark gradient for readability)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.70f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )

            // Tap & Hold Gestures Area (Middle Screen)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 80.dp, bottom = 100.dp)
            ) {
                // Left 35% Tap Zone (Previous Story)
                Box(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxSize()
                        .testTag("story_prev_tap_zone")
                        .pointerInput(currentIndex) {
                            detectTapGestures(
                                onPress = {
                                    isPaused = true
                                    tryAwaitRelease()
                                    isPaused = false
                                },
                                onTap = {
                                    replyText = ""
                                    if (currentIndex > 0) {
                                        currentIndex -= 1
                                    } else {
                                        // Restart current story progress
                                        coroutineScope.launch {
                                            progress.snapTo(0f)
                                        }
                                    }
                                }
                            )
                        }
                )

                // Right 65% Tap Zone (Next Story)
                Box(
                    modifier = Modifier
                        .weight(0.65f)
                        .fillMaxSize()
                        .testTag("story_next_tap_zone")
                        .pointerInput(currentIndex) {
                            detectTapGestures(
                                onPress = {
                                    isPaused = true
                                    tryAwaitRelease()
                                    isPaused = false
                                },
                                onTap = {
                                    replyText = ""
                                    if (currentIndex < stories.lastIndex) {
                                        currentIndex += 1
                                    } else {
                                        onClose()
                                    }
                                }
                            )
                        }
                )
            }

            // Top Header: Segmented Progress Bars & Author Details
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // Segmented Progress Bars
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp)
                        .testTag("story_progress_segments")
                ) {
                    for (i in stories.indices) {
                        val segmentProgress = when {
                            i < currentIndex -> 1f
                            i == currentIndex -> progress.value
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { segmentProgress },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.35f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .then(
                                    if (i == currentIndex) Modifier.testTag("story_progress_bar") else Modifier
                                )
                        )
                    }
                }

                // Author Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AsyncImage(
                        model = currentStory.avatarUrl,
                        contentDescription = currentStory.username,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = currentStory.username,
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.testTag("story_viewer_username")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = currentStory.timeAgo,
                                color = Color.White.copy(alpha = 0.75f),
                                style = MaterialTheme.typography.labelSmall
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            // 24h Expiration + Duration badge
                            val remaining = currentStory.remainingHours()
                            val mediaTag = if (currentStory.isVideoStory()) "${currentStory.durationSeconds}s" else "Photo"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .border(0.5.dp, Color(0xFFFFD700).copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("story_viewer_24h_pill")
                            ) {
                                Text(
                                    text = "$mediaTag • ⏳ ${remaining}h left",
                                    color = Color(0xFFFFD700),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            AnimatedVisibility(visible = effectivePaused) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.55f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                            .testTag("story_paused_badge")
                                    ) {
                                        Text(
                                            text = "Paused",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                        if (currentStory.isOwnStory || currentStory.syncedToCloud) {
                            val subLabel = buildString {
                                if (currentStory.isOwnStory) append("Your story")
                                else append(currentStory.username)
                                append(" • 24h TTL")
                                if (currentStory.syncedToCloud) append(" ☁️")
                            }
                            Text(
                                text = subLabel,
                                color = Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Mute/Unmute Toggle for Media3 Video Stories
                    if (currentStory.isVideoStory() && videoStreamUrl.isNotBlank()) {
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .testTag("story_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = if (isMuted) "Unmute story video" else "Mute story video",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    // Delete Button (if viewing own story)
                    if (currentStory.isOwnStory && onDeleteStory != null) {
                        IconButton(
                            onClick = {
                                val deletingLastSingle = stories.size <= 1
                                if (!deletingLastSingle && currentIndex >= stories.lastIndex) {
                                    currentIndex = (stories.lastIndex - 1).coerceAtLeast(0)
                                }
                                onDeleteStory(currentStory)
                                Toast.makeText(
                                    context,
                                    "Story deleted",
                                    Toast.LENGTH_SHORT
                                ).show()
                                if (deletingLastSingle) {
                                    onClose()
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .testTag("story_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete story",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    // Add to Story Button (if viewing own story)
                    if (currentStory.isOwnStory && onAddStoryClick != null) {
                        IconButton(
                            onClick = {
                                onClose()
                                onAddStoryClick()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .testTag("viewer_add_story_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add new story",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    // Close Button (X)
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_story_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close story",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Floating Emoji Burst Feedback
            burstEvent?.let { (_, emoji) ->
                val progressVal = burstAnim.value
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            translationY = -progressVal * 220f
                            val scale = 0.85f + (1f - kotlin.math.abs(progressVal - 0.35f)) * 0.65f
                            scaleX = scale
                            scaleY = scale
                            alpha = (1f - progressVal).coerceIn(0f, 1f)
                        }
                        .testTag("story_reaction_burst")
                ) {
                    Text(
                        text = emoji,
                        fontSize = 64.sp
                    )
                }
            }

            // Bottom Section: Story Caption, Reactions Summary, Emoji Bar & Reply Input
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Caption if available
                if (currentStory.storyCaption.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.4f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("story_viewer_caption")
                    ) {
                        Text(
                            text = currentStory.storyCaption,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Live Story Emoji Reactions Tray (persisted to Firestore)
                if (currentReactions.isNotEmpty() || reactionSyncState is StoryReactionSyncState.Error) {
                    val grouped = remember(currentReactions) {
                        currentReactions
                            .groupBy { it.emoji }
                            .entries
                            .sortedByDescending { it.value.size }
                            .map { it.key to it.value.size }
                    }
                    val latestReaction = currentReactions.firstOrNull()
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("story_reactions_summary")
                    ) {
                        if (reactionSyncState is StoryReactionSyncState.Error) {
                            Text(
                                text = reactionSyncState.message,
                                color = Color(0xFFFFB4AB),
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(grouped, key = { it.first }) { (emoji, count) ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier.testTag("story_reaction_count_$emoji")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(text = emoji, fontSize = 14.sp)
                                        Text(
                                            text = "$count",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            if (latestReaction != null) {
                                item(key = "latest_react_chip") {
                                    val cloudBadge = if (latestReaction.syncedToCloud) " ☁️" else ""
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "${latestReaction.senderUsername} ${latestReaction.emoji}$cloudBadge",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick Reaction Emojis
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .testTag("story_quick_reactions_row")
                ) {
                    val emojis = listOf("❤️", "🔥", "😂", "😮", "😢", "👏")
                    for (emoji in emojis) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.25f))
                                .clickable {
                                    if (onSendStoryReaction != null) {
                                        burstEvent = System.nanoTime() to emoji
                                        onSendStoryReaction(currentStory.username, currentStory.id, emoji)
                                        Toast.makeText(
                                            context,
                                            "Reacted $emoji to ${currentStory.username}'s story!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Reactions unavailable right now.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .testTag("story_reaction_$emoji")
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 24.sp
                            )
                        }
                    }
                }

                // Reply Input Field & Actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = {
                            Text(
                                "Send message to ${currentStory.username}...",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Black.copy(alpha = 0.35f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.35f),
                            focusedBorderColor = Color.White.copy(alpha = 0.8f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { isReplyFocused = it.isFocused }
                            .testTag("story_reply_input")
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    // Heart Like Button
                    IconButton(
                        onClick = {
                            likedStories[currentStory.id] = !isCurrentLiked
                            val liked = !isCurrentLiked
                            if (liked) {
                                onSendStoryReaction?.invoke(currentStory.username, currentStory.id, "❤️")
                            }
                            Toast.makeText(
                                context,
                                if (liked) "Liked ${currentStory.username}'s story ❤️" else "Unliked story",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("story_like_button")
                    ) {
                        Icon(
                            imageVector = if (isCurrentLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Like story",
                            tint = if (isCurrentLiked) IgHeartRed else Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    // Send Button
                    AnimatedVisibility(
                        visible = replyText.isNotBlank(),
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        IconButton(
                            onClick = {
                                val textToSend = replyText.trim()
                                if (textToSend.isNotBlank()) {
                                    if (onSendStoryReaction != null) {
                                        onSendStoryReaction(currentStory.username, currentStory.id, textToSend)
                                        Toast.makeText(
                                            context,
                                            "Sent reply to ${currentStory.username}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        replyText = ""
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Replies unavailable right now.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("story_send_reply_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "Send message",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
