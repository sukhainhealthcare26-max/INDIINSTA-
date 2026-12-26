package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.data.model.Reel
import com.example.ui.components.ReelsComponent

/**
 * Dedicated Reels video feed screen with vertical paging, Media3 ExoPlayer autoplay,
 * and interactive overlay like, comment, share, and bookmark controls.
 */
@Composable
fun ReelsScreen(
    reels: List<Reel>,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenComments: (Reel) -> Unit,
    onRecordReelClick: () -> Unit = {},
    isFeedActive: Boolean = true,
    onAuthorClick: (String) -> Unit = {},
    onBlockUser: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    onToggleSave: ((String) -> Unit)? = null,
    onShareReel: ((Reel) -> Unit)? = null,
    onReportReel: ((Reel, String) -> Unit)? = null
) {
    ReelsComponent(
        reels = reels,
        onToggleLike = onToggleLike,
        onDoubleTapLike = onDoubleTapLike,
        onToggleFollow = onToggleFollow,
        onOpenComments = onOpenComments,
        onRecordReelClick = onRecordReelClick,
        isFeedActive = isFeedActive,
        onAuthorClick = onAuthorClick,
        onBlockUser = onBlockUser,
        modifier = modifier,
        onToggleSave = onToggleSave,
        onShareReel = onShareReel,
        onReportReel = onReportReel
    )
}
