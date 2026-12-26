package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.IgBlue

data class MentionFriend(
    val username: String,
    val name: String,
    val avatarUrl: String
)

val defaultFriendsList = listOf(
    MentionFriend("alex", "Alex Rivera", "https://i.pravatar.cc/150?img=15"),
    MentionFriend("sarah", "Sarah Jenkins", "https://i.pravatar.cc/150?img=44"),
    MentionFriend("john", "John Doe", "https://i.pravatar.cc/150?img=33"),
    MentionFriend("mia", "Mia Chen", "https://i.pravatar.cc/150?img=47"),
    MentionFriend("elena.design", "Elena Rostova", "https://i.pravatar.cc/150?img=20"),
    MentionFriend("foodie_chloe", "Chloe Martin", "https://i.pravatar.cc/150?img=32"),
    MentionFriend("wanderlust_mark", "Mark Stevens", "https://i.pravatar.cc/150?img=60"),
    MentionFriend("urban_minimal", "Kai Tanaka", "https://i.pravatar.cc/150?img=68")
)

/**
 * Returns the current active mention query if the text ends with an open '@username' token.
 * E.g.: "Hello @" -> ""
 *       "Hey @sa" -> "sa"
 *       "Hello @sarah welcome" -> null
 */
fun getActiveMentionQuery(text: String): String? {
    val atIndex = text.lastIndexOf('@')
    if (atIndex == -1) return null
    if (atIndex > 0 && !text[atIndex - 1].isWhitespace()) return null
    val afterAt = text.substring(atIndex + 1)
    if (afterAt.contains(" ") || afterAt.contains("\n")) return null
    return afterAt
}

/**
 * Inserts the selected username replacing the active '@query' at the end of the text.
 */
fun insertMentionIntoText(text: String, username: String): String {
    val atIndex = text.lastIndexOf('@')
    if (atIndex == -1) return "$text@$username "
    val prefix = text.substring(0, atIndex)
    return "$prefix@$username "
}

/**
 * Highlights all '@username' occurrences with IgBlue and bold font weight in text.
 */
fun formatMentionedText(
    text: String,
    mentionColor: Color = IgBlue
): AnnotatedString {
    val regex = Regex("(@[A-Za-z0-9_.]+)")
    var lastIndex = 0
    val matches = regex.findAll(text)
    return buildAnnotatedString {
        for (match in matches) {
            if (match.range.first > lastIndex) {
                append(text.substring(lastIndex, match.range.first))
            }
            pushStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.Bold))
            append(match.value)
            pop()
            lastIndex = match.range.last + 1
        }
        if (lastIndex < text.length) {
            append(text.substring(lastIndex))
        }
    }
}

/**
 * Mention suggestion popup/dropdown card that appears when '@' is typed in comments or captions.
 */
@Composable
fun MentionSuggestionsMenu(
    query: String,
    onSelectFriend: (String) -> Unit,
    modifier: Modifier = Modifier,
    friends: List<MentionFriend> = defaultFriendsList
) {
    val filtered = friends.filter {
        it.username.contains(query, ignoreCase = true) ||
                it.name.contains(query, ignoreCase = true)
    }

    if (filtered.isEmpty()) return

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("mention_suggestions_menu")
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Text(
                text = "Mention a friend:",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )

            filtered.take(4).forEachIndexed { index, friend ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFriend(friend.username) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("mention_user_${friend.username}")
                ) {
                    AsyncImage(
                        model = friend.avatarUrl,
                        contentDescription = friend.username,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "@${friend.username}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = friend.name,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (index < filtered.take(4).lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}
