package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.firestore.FirestoreUser
import com.example.data.model.Post
import com.example.filters.rememberFilteredImageRequest
import com.example.ui.components.PostCard
import com.example.ui.theme.IgBlue
import com.example.ui.viewmodel.HashtagSearchState

data class ExploreCategoryTag(
    val name: String,
    val emoji: String,
    val keywords: List<String>
)

@Composable
fun SearchScreen(
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    filteredPosts: List<Post>,
    allPosts: List<Post>,
    currentUserAvatar: String,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onOpenComments: (Post) -> Unit,
    onBlockUser: (String) -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onOpenDiscoverPeople: () -> Unit = {},
    firestoreUsers: List<FirestoreUser> = emptyList(),
    isSearchingUsers: Boolean = false,
    onToggleFollowUser: (FirestoreUser) -> Unit = {},
    onMessageUser: (FirestoreUser) -> Unit = {},
    unreadMessagesCount: Int = 0,
    onOpenMessages: (() -> Unit)? = null,
    onSendPostToDm: ((Post) -> Unit)? = null,
    hashtagSearchState: HashtagSearchState = HashtagSearchState.Idle,
    activeHashtag: String? = null,
    trendingHashtags: List<Pair<String, Int>> = emptyList(),
    onSelectHashtag: (String) -> Unit = {},
    onClearHashtag: () -> Unit = {},
    onRetryHashtagSearch: () -> Unit = {},
    onOpenPostInsights: ((Post) -> Unit)? = null,
    onRecordProfileVisitFromPost: ((String, String) -> Unit)? = null,
    onReportPost: ((Post, String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedGridPostId by remember { mutableStateOf<String?>(null) }

    val categories = remember {
        listOf(
            ExploreCategoryTag("All", "✨", emptyList()),
            ExploreCategoryTag("Accounts", "👤", emptyList()),
            ExploreCategoryTag("Nature", "🌿", listOf("nature", "lake", "mountain", "yosemite", "dolomites", "alberta", "forest", "horizon")),
            ExploreCategoryTag("Fashion", "👗", listOf("fashion", "style", "jacket", "streetwear", "silhouette", "design", "wardrobe", "milan")),
            ExploreCategoryTag("Travel", "✈️", listOf("travel", "yosemite", "dolomites", "explore", "santorini", "lake", "trip", "alps", "wanderlust")),
            ExploreCategoryTag("Food", "🍕", listOf("food", "coffee", "focaccia", "margherita", "cafe", "croissant", "culinary", "restaurant")),
            ExploreCategoryTag("Architecture", "🏛️", listOf("architecture", "architectural", "minimal", "street", "soho", "city")),
            ExploreCategoryTag("Photography", "📷", listOf("photo", "camera", "perspective", "golden hour", "frame", "visual", "shot"))
        )
    }

    val displayedPosts = remember(allPosts, filteredPosts, selectedCategory, searchQuery) {
        val baseList = if (searchQuery.isNotBlank()) filteredPosts else allPosts
        if (selectedCategory == "All") {
            baseList
        } else {
            val tag = categories.firstOrNull { it.name == selectedCategory }
            val keywords = tag?.keywords ?: listOf(selectedCategory.lowercase())
            baseList.filter { post ->
                val text = "${post.caption} ${post.location.orEmpty()} ${post.authorName} ${post.effectiveHashtags().joinToString(" ")}".lowercase()
                keywords.any { keyword -> text.contains(keyword) }
            }
        }
    }

    val hashtagPosts = remember(hashtagSearchState) {
        (hashtagSearchState as? HashtagSearchState.Results)?.posts ?: emptyList()
    }

    val selectedGridPost = remember(selectedGridPostId, hashtagPosts, displayedPosts, allPosts) {
        val targetId = selectedGridPostId ?: return@remember null
        hashtagPosts.firstOrNull { it.id == targetId }
            ?: displayedPosts.firstOrNull { it.id == targetId }
            ?: allPosts.firstOrNull { it.id == targetId }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
                .testTag("search_screen")
        ) {
            // Search Bar Input + Quick Direct Messages Entry
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { next ->
                        if (next.trim().startsWith("#") && selectedCategory == "Accounts") {
                            selectedCategory = "All"
                        }
                        onSearchQueryChanged(next)
                    },
                    placeholder = {
                        Text(
                            text = "Search #hashtag, @handle, or posts...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty() || activeHashtag != null) {
                            IconButton(
                                onClick = {
                                    onSearchQueryChanged("")
                                    onClearHashtag()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = IgBlue
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            val trimmed = searchQuery.trim()
                            if (trimmed.startsWith("#")) {
                                onSelectHashtag(trimmed)
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_input_field")
                )

                if (onOpenMessages != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onOpenMessages,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("search_messages_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadMessagesCount > 0) {
                                    Badge {
                                        Text(
                                            text = if (unreadMessagesCount > 99) "99+" else "$unreadMessagesCount",
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = "Direct Messages",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Category Filter Chips (All, Accounts, Nature, etc.)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("search_category_tags_row")
            ) {
                item {
                    SuggestionChip(
                        onClick = onOpenDiscoverPeople,
                        label = { Text("Discover People", fontWeight = FontWeight.Bold) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = IgBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("search_discover_people_chip")
                    )
                }
                items(categories) { tag ->
                    val isSelected = tag.name == selectedCategory && activeHashtag == null
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (activeHashtag != null && tag.name != "Accounts") {
                                onClearHashtag()
                            }
                            selectedCategory = if (isSelected && tag.name != "All") "All" else tag.name
                        },
                        leadingIcon = {
                            Text(tag.emoji, fontSize = 14.sp)
                        },
                        label = {
                            Text(
                                text = tag.name,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("filter_tag_${tag.name.lowercase()}")
                    )
                }
            }

            // Trending Firestore #Hashtags Chip Bar
            if (trendingHashtags.isNotEmpty() && selectedCategory != "Accounts") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .testTag("search_trending_hashtags_row")
                ) {
                    items(trendingHashtags, key = { it.first }) { (tag, count) ->
                        val isTagActive = activeHashtag == tag
                        FilterChip(
                            selected = isTagActive,
                            onClick = {
                                focusManager.clearFocus()
                                if (isTagActive) {
                                    onClearHashtag()
                                } else {
                                    selectedCategory = "All"
                                    onSelectHashtag(tag)
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Tag,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (count > 0) "$tag · $count" else tag,
                                    fontSize = 12.sp,
                                    fontWeight = if (isTagActive) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IgBlue,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("hashtag_chip_$tag")
                        )
                    }
                }
            }

            // Active Category Banner / Summary (when filtered by category)
            if (selectedCategory != "All" && (activeHashtag == null || selectedCategory == "Accounts")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tag,
                            contentDescription = null,
                            tint = IgBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (selectedCategory == "Accounts") "Firestore Profiles (${firestoreUsers.size})" else "$selectedCategory (${displayedPosts.size} posts)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    TextButton(
                        onClick = { selectedCategory = "All" },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear tag",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reset",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Loading indicator for Firestore user searches
            if (isSearchingUsers) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_users_loading"),
                    color = IgBlue
                )
            }

            // Content Area: Accounts List vs. Hashtag Search Grid vs. Explore Grid
            if (selectedCategory == "Accounts") {
                if (firestoreUsers.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) "No accounts matching \"$searchQuery\" in Firestore" else "No accounts found in Firestore",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Search by @handle or full name (e.g. elena.design or Elena Rostova)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("search_user_results_list")
                    ) {
                        items(firestoreUsers, key = { it.username }) { user ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAuthorClick(user.username) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("search_user_item_${user.username}")
                            ) {
                                AsyncImage(
                                    model = user.avatarUrl,
                                    contentDescription = user.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${user.username}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = user.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (user.bio.isNotBlank()) {
                                        Text(
                                            text = user.bio,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${user.followersCount} followers",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IgBlue
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                OutlinedButton(
                                    onClick = { onMessageUser(user) },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("search_message_user_${user.username}")
                                ) {
                                    Text(
                                        text = "Message",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = { onToggleFollowUser(user) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (user.isFollowing) MaterialTheme.colorScheme.surfaceVariant else IgBlue,
                                        contentColor = if (user.isFollowing) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("search_follow_user_${user.username}")
                                ) {
                                    Text(
                                        text = if (user.isFollowing) "Following" else "Follow",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (activeHashtag != null) {
                // Dedicated Firestore Hashtag Post Search Results Grid
                val sourceLabel = when (hashtagSearchState) {
                    is HashtagSearchState.Results -> hashtagSearchState.sourceLabel
                    is HashtagSearchState.Loading -> "Querying"
                    is HashtagSearchState.Error -> "Offline"
                    HashtagSearchState.Idle -> "Local"
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("hashtag_results_header"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tag,
                                contentDescription = null,
                                tint = IgBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "#$activeHashtag",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${hashtagPosts.size} posts · $sourceLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        TextButton(
                            onClick = onClearHashtag,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hashtag_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear hashtag",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Clear",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (hashtagSearchState is HashtagSearchState.Loading) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hashtag_search_loading"),
                            color = IgBlue
                        )
                    }

                    if (hashtagSearchState is HashtagSearchState.Error) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("hashtag_search_error_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = hashtagSearchState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                TextButton(
                                    onClick = onRetryHashtagSearch,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("hashtag_search_retry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Retry hashtag search",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (hashtagSearchState !is HashtagSearchState.Loading &&
                        hashtagSearchState !is HashtagSearchState.Error &&
                        hashtagPosts.isEmpty()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp)
                                .testTag("hashtag_empty_state")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Tag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No posts found for #$activeHashtag",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Posts tagged with #$activeHashtag in their caption will appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else if (hashtagPosts.isNotEmpty()) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val columns = if (maxWidth >= 600.dp) 4 else 3
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("hashtag_results_grid")
                            ) {
                                items(hashtagPosts, key = { it.id }) { post ->
                                    val filteredRequest = rememberFilteredImageRequest(
                                        imageUrl = post.imageUrl,
                                        filter = post.photoFilter,
                                        intensity = post.filterIntensity
                                    )
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .padding(1.5.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable { selectedGridPostId = post.id }
                                            .testTag("hashtag_grid_post_${post.id}")
                                    ) {
                                        AsyncImage(
                                            model = filteredRequest,
                                            contentDescription = post.caption.ifBlank { "Post by ${post.authorName}" },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (post.isVideoPost()) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black.copy(alpha = 0.65f))
                                                    .padding(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = "Video post",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                                    )
                                                )
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "@${post.authorName}",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.Favorite,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(2.dp))
                                                    Text(
                                                        text = "${post.likesCount}",
                                                        color = Color.White,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // General Explore System (Posts Grid + Matching Accounts Banner when searching)
                Column(modifier = Modifier.fillMaxSize()) {
                    if (searchQuery.isNotBlank() && firestoreUsers.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("search_accounts_preview_section")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Accounts (${firestoreUsers.size})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = { selectedCategory = "Accounts" },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("See All", fontSize = 12.sp, color = IgBlue)
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(firestoreUsers.take(6), key = { it.username }) { user ->
                                    Card(
                                        modifier = Modifier
                                            .width(160.dp)
                                            .testTag("search_preview_user_${user.username}"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onAuthorClick(user.username) }
                                                .padding(10.dp)
                                        ) {
                                            AsyncImage(
                                                model = user.avatarUrl,
                                                contentDescription = user.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(CircleShape)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "@${user.username}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = user.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Button(
                                                    onClick = { onToggleFollowUser(user) },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (user.isFollowing) MaterialTheme.colorScheme.surface else IgBlue,
                                                        contentColor = if (user.isFollowing) MaterialTheme.colorScheme.onSurface else Color.White
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("search_follow_user_${user.username}")
                                                ) {
                                                    Text(
                                                        text = if (user.isFollowing) "Following" else "Follow",
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 11.sp,
                                                        maxLines = 1
                                                    )
                                                }
                                                Surface(
                                                    onClick = { onMessageUser(user) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.surface,
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("search_preview_message_${user.username}")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.ChatBubbleOutline,
                                                            contentDescription = "Message ${user.username}",
                                                            tint = IgBlue,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (displayedPosts.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (selectedCategory != "All") "No posts found in #$selectedCategory" else "No results found for \"$searchQuery\"",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Try searching #travel, #fashion, or switching category tags",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val columns = if (maxWidth >= 600.dp) 4 else 3
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("explore_grid")
                            ) {
                                items(displayedPosts, key = { it.id }) { post ->
                                    val filteredRequest = rememberFilteredImageRequest(
                                        imageUrl = post.imageUrl,
                                        filter = post.photoFilter,
                                        intensity = post.filterIntensity
                                    )
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .padding(1.dp)
                                            .clickable { selectedGridPostId = post.id }
                                            .testTag("explore_post_${post.id}")
                                    ) {
                                        AsyncImage(
                                            model = filteredRequest,
                                            contentDescription = post.caption,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (post.isVideoPost()) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black.copy(alpha = 0.65f))
                                                    .padding(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = "Video post",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Post Detail Dialog if clicked from explore or hashtag grid
            selectedGridPost?.let { post ->
                Dialog(
                    onDismissRequest = { selectedGridPostId = null }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .testTag("search_post_detail_dialog")
                    ) {
                        PostCard(
                            post = post,
                            currentUserAvatar = currentUserAvatar,
                            onToggleLike = onToggleLike,
                            onDoubleTapLike = onDoubleTapLike,
                            onToggleSave = onToggleSave,
                            onAddComment = onAddComment,
                            onOpenComments = onOpenComments,
                            onBlockUser = { username ->
                                selectedGridPostId = null
                                onBlockUser(username)
                            },
                            onAuthorClick = { username ->
                                selectedGridPostId = null
                                if (onRecordProfileVisitFromPost != null) {
                                    onRecordProfileVisitFromPost(post.id, username)
                                } else {
                                    onAuthorClick(username)
                                }
                            },
                            onSendPostToDm = onSendPostToDm,
                            onOpenInsights = onOpenPostInsights,
                            onReportPost = onReportPost
                        )
                    }
                }
            }
        }
    }
}

