package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.data.model.Story
import com.example.data.model.StoryReaction
import com.example.ui.components.StoryViewerOverlay
import com.example.ui.viewmodel.StoryReactionSyncState

/**
 * Full-screen story viewer overlay triggered when clicking on circular story avatars.
 */
@Composable
fun StoryViewerDialog(
    story: Story,
    onClose: () -> Unit,
    onAddStoryClick: (() -> Unit)? = null,
    onSendStoryReaction: ((String, String, String) -> Unit)? = null,
    onDeleteStory: ((Story) -> Unit)? = null,
    storyReactionsMap: Map<String, List<StoryReaction>> = emptyMap(),
    reactionSyncState: StoryReactionSyncState = StoryReactionSyncState.Idle,
    onActiveStoryChanged: ((Story) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    StoryViewerOverlay(
        stories = listOf(story),
        initialIndex = 0,
        onClose = onClose,
        onStorySeen = { },
        onAddStoryClick = onAddStoryClick,
        onSendStoryReaction = onSendStoryReaction,
        onDeleteStory = onDeleteStory,
        storyReactionsMap = storyReactionsMap,
        reactionSyncState = reactionSyncState,
        onActiveStoryChanged = onActiveStoryChanged,
        modifier = modifier
    )
}

@Composable
fun StoryViewerDialog(
    stories: List<Story>,
    initialIndex: Int,
    onClose: () -> Unit,
    onStorySeen: (String) -> Unit = { },
    onAddStoryClick: (() -> Unit)? = null,
    onSendStoryReaction: ((String, String, String) -> Unit)? = null,
    onDeleteStory: ((Story) -> Unit)? = null,
    storyReactionsMap: Map<String, List<StoryReaction>> = emptyMap(),
    reactionSyncState: StoryReactionSyncState = StoryReactionSyncState.Idle,
    onActiveStoryChanged: ((Story) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    StoryViewerOverlay(
        stories = stories,
        initialIndex = initialIndex,
        onClose = onClose,
        onStorySeen = onStorySeen,
        onAddStoryClick = onAddStoryClick,
        onSendStoryReaction = onSendStoryReaction,
        onDeleteStory = onDeleteStory,
        storyReactionsMap = storyReactionsMap,
        reactionSyncState = reactionSyncState,
        onActiveStoryChanged = onActiveStoryChanged,
        modifier = modifier
    )
}
