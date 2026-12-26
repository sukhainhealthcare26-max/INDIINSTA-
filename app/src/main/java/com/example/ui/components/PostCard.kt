package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.automirrored.outlined.Send
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Post
import com.example.filters.PhotoFilter
import com.example.filters.rememberFilteredImageRequest
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgHeartRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PostCard(
    post: Post,
    currentUserAvatar: String,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onOpenComments: (Post) -> Unit,
    onBlockUser: (String) -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onMessageAuthor: ((String) -> Unit)? = null,
    onSendPostToDm: ((Post) -> Unit)? = null,
    onOpenInsights: ((Post) -> Unit)? = null,
    onReportPost: ((Post, String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var commentInput by remember { mutableStateOf("") }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showHeartAnimation by remember { mutableStateOf(false) }

    // Heart burst scale animation for double-tap & button toggle
    val heartScale = remember { Animatable(0f) }
    val likeButtonScale by animateFloatAsState(
        targetValue = if (post.isLiked) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "likeButtonScale"
    )
    val userHandle = remember(post.authorName) {
        val clean = post.authorName.trim().removePrefix("@")
        if (clean.isEmpty()) "@user" else "@$clean"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("post_card_${post.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        // 1. Post Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onAuthorClick(post.authorName) }
                    .padding(vertical = 4.dp)
                    .testTag("post_author_header_${post.id}")
            ) {
                AsyncImage(
                    model = post.authorAvatarUrl,
                    contentDescription = "$userHandle's avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Text(
                        text = userHandle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("post_author_handle_${post.id}")
                    )
                    if (!post.location.isNullOrBlank()) {
                        Text(
                            text = post.location,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { showMoreMenu = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Post options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Share to...") },
                        onClick = {
                            showMoreMenu = false
                            sharePost(context, post)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (post.isSaved) "Remove from Saved" else "Save Post") },
                        onClick = {
                            showMoreMenu = false
                            onToggleSave(post.id)
                        }
                    )
                    if (onMessageAuthor != null) {
                        DropdownMenuItem(
                            text = { Text("Message @${post.authorName}") },
                            onClick = {
                                showMoreMenu = false
                                onMessageAuthor(post.authorName)
                            },
                            modifier = Modifier.testTag("message_author_menu_item_${post.id}")
                        )
                    }
                    if (onOpenInsights != null) {
                        DropdownMenuItem(
                            text = { Text("View Post Insights") },
                            onClick = {
                                showMoreMenu = false
                                onOpenInsights(post)
                            },
                            modifier = Modifier.testTag("post_insights_menu_item_${post.id}")
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("About this account") },
                        onClick = { showMoreMenu = false }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Block @${post.authorName}",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        onClick = {
                            showMoreMenu = false
                            showBlockDialog = true
                        },
                        modifier = Modifier.testTag("block_user_menu_item")
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Report",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        onClick = {
                            showMoreMenu = false
                            showReportDialog = true
                        },
                        modifier = Modifier.testTag("report_post_menu_item")
                    )
                }
            }
        }

        // 2. Post Image with Double-Tap to Like
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(Color(0xFF1E1E1E))
                .pointerInput(post.id) {
                    detectTapGestures(
                        onDoubleTap = {
                            onDoubleTapLike(post.id)
                            coroutineScope.launch {
                                showHeartAnimation = true
                                heartScale.snapTo(0.2f)
                                heartScale.animateTo(
                                    targetValue = 1.2f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessLow
                                    )
                                )
                                delay(400)
                                heartScale.animateTo(0f, animationSpec = tween(200, easing = LinearEasing))
                                showHeartAnimation = false
                            }
                        }
                    )
                }
        ) {
            val isVideo = post.isVideoPost()
            var isVideoMuted by remember(post.id) { mutableStateOf(true) }

            if (isVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("post_video_${post.id}")
                ) {
                    ReelVideoPlayer(
                        videoUrl = post.effectiveVideoUrl(),
                        thumbnailUrl = post.imageUrl,
                        contentDescription = "Video post by ${post.authorName}",
                        isActive = true,
                        isPlaying = true,
                        isMuted = isVideoMuted,
                        onProgressChanged = {},
                        modifier = Modifier.fillMaxSize()
                    )

                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .testTag("post_video_badge_${post.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "VIDEO",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = { isVideoMuted = !isVideoMuted },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .testTag("post_video_mute_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (isVideoMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isVideoMuted) "Unmute video" else "Mute video",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                val filteredRequest = rememberFilteredImageRequest(
                    imageUrl = post.imageUrl,
                    filter = post.photoFilter,
                    intensity = post.filterIntensity
                )
                AsyncImage(
                    model = filteredRequest,
                    contentDescription = if (post.photoFilter != PhotoFilter.ORIGINAL) {
                        "Post by ${post.authorName} with ${post.photoFilter.displayName} filter"
                    } else {
                        "Post by ${post.authorName}"
                    },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .testTag("post_image_${post.id}")
                )
            }

            // Animated Heart Pop
            if (showHeartAnimation) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.95f),
                    modifier = Modifier
                        .size(110.dp)
                        .scale(heartScale.value)
                )
            }
        }

        // 3. Actions Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            // Like Button with Spring Scale
            IconButton(
                onClick = { onToggleLike(post.id) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("like_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (post.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (post.isLiked) "Unlike post" else "Like post",
                    tint = if (post.isLiked) IgHeartRed else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(26.dp)
                        .scale(likeButtonScale)
                )
            }

            // Comment Button
            IconButton(
                onClick = { onOpenComments(post) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("comment_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Comment on post",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }

            if (post.comments.isNotEmpty()) {
                Text(
                    text = "${post.comments.size}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            // Share / Send to Direct Message Button
            IconButton(
                onClick = {
                    if (onSendPostToDm != null) {
                        onSendPostToDm(post)
                    } else {
                        sharePost(context, post)
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("share_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = if (onSendPostToDm != null) "Send via Direct Message" else "Share post",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }

            // View Post Statistics / Insights Button
            if (onOpenInsights != null) {
                IconButton(
                    onClick = { onOpenInsights(post) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("post_insights_button_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.BarChart,
                        contentDescription = "View post statistics",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Save / Bookmark Button
            IconButton(
                onClick = { onToggleSave(post.id) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("save_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (post.isSaved) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (post.isSaved) "Remove bookmark" else "Save bookmark",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(25.dp)
                )
            }
        }

        // 4. Likes Counter
        Text(
            text = "${post.likesCount} likes",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .testTag("likes_count_${post.id}")
        )

        Spacer(modifier = Modifier.height(4.dp))

        // 5. Caption with user handle & highlighted @mentions
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                    append(userHandle)
                    append(" ")
                }
                append(formatMentionedText(post.caption))
            },
            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .testTag("post_caption_${post.id}")
        )

        // 6. Comments Summary & List
        if (post.comments.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "View all ${post.comments.size} comments",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .clickable { onOpenComments(post) }
            )

            // Show latest 1-2 comments inline with highlighted @mentions
            val displayComments = post.comments.takeLast(2)
            for (comment in displayComments) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                            append(comment.authorName)
                            append(" ")
                        }
                        append(formatMentionedText(comment.text))
                    },
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 1.dp)
                )
            }
        }

        // Timestamp & applied filter indicator
        val metaText = if (post.photoFilter != PhotoFilter.ORIGINAL) {
            "${post.timeAgo} • ${post.photoFilter.badgeEmoji} ${post.photoFilter.displayName}"
        } else {
            post.timeAgo
        }
        Text(
            text = metaText,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        )

        // Mention suggestions dropdown for inline comment box
        val inlineMentionQuery = remember(commentInput) { getActiveMentionQuery(commentInput) }
        if (inlineMentionQuery != null) {
            MentionSuggestionsMenu(
                query = inlineMentionQuery,
                onSelectFriend = { username ->
                    commentInput = insertMentionIntoText(commentInput, username)
                }
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            AsyncImage(
                model = currentUserAvatar,
                contentDescription = "Your avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Box(modifier = Modifier.weight(1f)) {
                if (commentInput.isEmpty()) {
                    Text(
                        text = "Add a comment...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(IgBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("comment_input_${post.id}")
                )
            }

            AnimatedVisibility(
                visible = commentInput.isNotBlank(),
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                Text(
                    text = "Post",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = IgBlue,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier
                        .clickable {
                            if (commentInput.isNotBlank()) {
                                onAddComment(post.id, commentInput)
                                commentInput = ""
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("post_comment_btn_${post.id}")
                )
            }
        }

        // Bottom space inside card
        Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showReportDialog) {
        ReportPostDialog(
            authorName = post.authorName,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason ->
                showReportDialog = false
                if (onReportPost != null) {
                    onReportPost(post, reason)
                } else {
                    Toast.makeText(
                        context,
                        "Unable to submit report right now. Please sign in and try again.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = {
                Text(
                    text = "Block @${post.authorName}?",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "They won't be able to find your profile, posts, or story on InstaIndi. InstaIndi won't let them know that you blocked them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockDialog = false
                        onBlockUser(post.authorName)
                        Toast.makeText(context, "Blocked @${post.authorName}", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_block_user_button")
                ) {
                    Text("Block", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBlockDialog = false },
                    modifier = Modifier.testTag("cancel_block_user_button")
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            modifier = Modifier.testTag("block_user_dialog")
        )
    }
}

fun sharePost(context: Context, post: Post) {
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(
            Intent.EXTRA_TEXT,
            "Check out this post by ${post.authorName} on InstaIndi:\n\"${post.caption}\"\n${post.imageUrl}"
        )
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, "Share Post")
    context.startActivity(shareIntent)
}

@Composable
fun ReportPostDialog(
    authorName: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val reasons = listOf(
        "It's spam",
        "Inappropriate behavior or content",
        "Hate speech or symbols",
        "Harassment or bullying",
        "Violence or dangerous content",
        "Scam or fraud",
        "False information",
        "I just don't like it"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Report Post",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Text(
                    text = "Why are you reporting this post by @$authorName?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                reasons.forEachIndexed { index, reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = (reason == selectedReason),
                                onClick = { selectedReason = reason }
                            )
                            .padding(vertical = 4.dp)
                            .testTag("report_reason_$index")
                    ) {
                        RadioButton(
                            selected = (reason == selectedReason),
                            onClick = { selectedReason = reason },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MaterialTheme.colorScheme.error
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("report_submit_button")
            ) {
                Text("Submit Report", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("report_cancel_button")
            ) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
            }
        },
        modifier = Modifier.testTag("report_dialog")
    )
}
