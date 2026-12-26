package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.model.Reel
import com.example.ui.components.MentionSuggestionsMenu
import com.example.ui.components.ReelCommentAvatar
import com.example.ui.components.ReelCommentRow
import com.example.ui.components.ReelCommentsHeader
import com.example.ui.components.ReelCommentsSyncBanner
import com.example.ui.components.formatMentionedText
import com.example.ui.components.getActiveMentionQuery
import com.example.ui.components.insertMentionIntoText
import com.example.ui.components.onGoogleSignInClicked
import com.example.ui.theme.IgBlue
import com.example.ui.viewmodel.CommentsSyncState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelCommentsBottomSheet(
    reel: Reel,
    currentUserAvatar: String,
    onDismiss: () -> Unit,
    onAddComment: (reelId: String, text: String) -> Unit,
    onReactComment: (commentId: String, emoji: String) -> Unit = { _, _ -> },
    onBlockUser: (String) -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    currentUsername: String = "your_username",
    modifier: Modifier = Modifier,
    currentAuthUserId: String? = null,
    syncState: CommentsSyncState = CommentsSyncState.LocalOnly,
    onToggleCommentLike: (commentId: String) -> Unit = {},
    onDeleteComment: (commentId: String) -> Unit = {},
    onGoogleAuthSuccess: () -> Unit = {},
    onRetrySync: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var newCommentText by remember { mutableStateOf("") }
    var isSigningIn by remember { mutableStateOf(false) }
    var previousCommentCount by remember(reel.id) { mutableIntStateOf(reel.comments.size) }

    BackHandler(onBack = onDismiss)

    LaunchedEffect(reel.id, reel.comments.size) {
        if (reel.comments.size > previousCommentCount && reel.comments.isNotEmpty()) {
            listState.animateScrollToItem(reel.comments.size)
        }
        previousCommentCount = reel.comments.size
    }

    val displayCount = maxOf(reel.commentsCount, reel.comments.size)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
                .testTag("reel_comments_sheet")
        ) {
            ReelCommentsHeader(
                commentsCount = displayCount,
                syncState = syncState,
                onDismiss = onDismiss
            )

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            ReelCommentsSyncBanner(
                syncState = syncState,
                isSigningIn = isSigningIn,
                onSignInClick = {
                    isSigningIn = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isSigningIn = false
                            onGoogleAuthSuccess()
                            Toast.makeText(
                                context,
                                "Google connected! Syncing comments...",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onAuthError = { err ->
                            isSigningIn = false
                            Toast.makeText(
                                context,
                                "Sign-in error: $err",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        scope = scope,
                        onAuthCancelled = { isSigningIn = false }
                    )
                },
                onRetrySync = onRetrySync
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 140.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("reel_comments_list")
            ) {
                item(key = "reel_caption_${reel.id}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                    ) {
                        ReelCommentAvatar(
                            avatarUrl = reel.authorAvatarUrl,
                            username = reel.authorUsername,
                            contentDescription = reel.authorUsername,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { onAuthorClick(reel.authorUsername) }
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reel.authorUsername,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.clickable { onAuthorClick(reel.authorUsername) }
                            )
                            Text(
                                text = formatMentionedText(reel.caption),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                if (reel.comments.isEmpty()) {
                    item(key = "reel_empty_comments") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 24.dp)
                                .testTag("reel_comments_empty_state")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.reel_comments_empty_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.reel_comments_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(reel.comments, key = { it.id }) { comment ->
                        ReelCommentRow(
                            comment = comment,
                            currentUsername = currentUsername,
                            currentAuthUserId = currentAuthUserId,
                            onToggleLike = { onToggleCommentLike(comment.id) },
                            onReply = { mentionPrefix ->
                                if (!newCommentText.startsWith(mentionPrefix)) {
                                    newCommentText = mentionPrefix + newCommentText.trimStart()
                                }
                            },
                            onReact = { emoji -> onReactComment(comment.id, emoji) },
                            onDelete = { onDeleteComment(comment.id) },
                            onBlockUser = onBlockUser,
                            onAuthorClick = onAuthorClick
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                val emojis = listOf("❤️", "🔥", "👏", "🙌", "😍", "😮", "😂", "🚀")
                for (emoji in emojis) {
                    Text(
                        text = emoji,
                        fontSize = 22.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { newCommentText += emoji }
                            .padding(6.dp)
                            .testTag("reel_quick_comment_emoji_$emoji")
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            val reelMentionQuery = remember(newCommentText) { getActiveMentionQuery(newCommentText) }
            if (reelMentionQuery != null) {
                MentionSuggestionsMenu(
                    query = reelMentionQuery,
                    onSelectFriend = { username ->
                        newCommentText = insertMentionIntoText(newCommentText, username)
                    }
                )
            }

            val trimmedComment = newCommentText.trim()
            val canSubmitComment = trimmedComment.isNotEmpty() && trimmedComment.length <= 1000
            val submitCommentAction = {
                if (canSubmitComment) {
                    onAddComment(reel.id, trimmedComment)
                    newCommentText = ""
                }
            }

            if (newCommentText.length > 850) {
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.reel_comments_char_counter_fmt, trimmedComment.length),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (trimmedComment.length > 1000) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("reel_comment_char_counter")
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                ReelCommentAvatar(
                    avatarUrl = currentUserAvatar,
                    username = currentUsername,
                    contentDescription = stringResource(R.string.reel_comments_your_avatar),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                )

                Spacer(modifier = Modifier.width(10.dp))

                OutlinedTextField(
                    value = newCommentText,
                    onValueChange = { if (it.length <= 1050) newCommentText = it },
                    placeholder = {
                        Text(stringResource(R.string.reel_comments_input_hint_fmt, reel.authorUsername))
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = { submitCommentAction() }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reel_comment_input_field")
                )

                Spacer(modifier = Modifier.width(8.dp))

                TextButton(
                    onClick = submitCommentAction,
                    enabled = canSubmitComment,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("reel_post_comment_btn")
                ) {
                    Text(
                        text = stringResource(R.string.reel_comments_post),
                        color = if (canSubmitComment) IgBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
