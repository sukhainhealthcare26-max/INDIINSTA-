package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.IgHeartRed
import com.example.ui.viewmodel.NavigationTab

@Composable
fun InstagramBottomNav(
    currentTab: NavigationTab,
    userAvatarUrl: String,
    onTabSelected: (NavigationTab) -> Unit,
    unreadNotificationsCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val isImmersiveReels = currentTab == NavigationTab.REELS
    val barSurfaceColor = if (isImmersiveReels) Color(0xFF0A0A0A) else MaterialTheme.colorScheme.surface
    val barContentColor = if (isImmersiveReels) Color.White else MaterialTheme.colorScheme.onSurface
    val barMutedColor = if (isImmersiveReels) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
    val barIndicatorColor = if (isImmersiveReels) {
        Color.White.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    }
    val barDividerColor = if (isImmersiveReels) {
        Color.White.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = barContentColor,
        unselectedIconColor = barMutedColor,
        selectedTextColor = barContentColor,
        unselectedTextColor = barMutedColor,
        indicatorColor = barIndicatorColor
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("instagram_bottom_nav")
    ) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = barDividerColor
        )

        NavigationBar(
            containerColor = barSurfaceColor,
            contentColor = barContentColor,
            tonalElevation = 0.dp,
            windowInsets = NavigationBarDefaults.windowInsets
        ) {
            // 1. Feed (Home)
            val isHome = currentTab == NavigationTab.HOME
            NavigationBarItem(
                selected = isHome,
                onClick = { onTabSelected(NavigationTab.HOME) },
                colors = itemColors,
                icon = {
                    Icon(
                        imageVector = if (isHome) Icons.Filled.Home else Icons.Outlined.Home,
                        contentDescription = stringResource(R.string.nav_feed_desc),
                        modifier = Modifier.size(24.dp)
                    )
                },
                label = {
                    NavTabLabel(
                        text = stringResource(R.string.nav_feed_label),
                        selected = isHome
                    )
                },
                modifier = Modifier.testTag("nav_home")
            )

            // 2. Search
            val isSearch = currentTab == NavigationTab.SEARCH
            NavigationBarItem(
                selected = isSearch,
                onClick = { onTabSelected(NavigationTab.SEARCH) },
                colors = itemColors,
                icon = {
                    Icon(
                        imageVector = if (isSearch) Icons.Filled.Search else Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.nav_search_desc),
                        modifier = Modifier.size(24.dp)
                    )
                },
                label = {
                    NavTabLabel(
                        text = stringResource(R.string.nav_search_label),
                        selected = isSearch
                    )
                },
                modifier = Modifier.testTag("nav_search")
            )

            // 3. Reels
            val isReels = currentTab == NavigationTab.REELS
            NavigationBarItem(
                selected = isReels,
                onClick = { onTabSelected(NavigationTab.REELS) },
                colors = itemColors,
                icon = {
                    Icon(
                        imageVector = if (isReels) Icons.Filled.Movie else Icons.Outlined.Movie,
                        contentDescription = stringResource(R.string.nav_reels_desc),
                        modifier = Modifier.size(24.dp)
                    )
                },
                label = {
                    NavTabLabel(
                        text = stringResource(R.string.nav_reels_label),
                        selected = isReels
                    )
                },
                modifier = Modifier.testTag("nav_reels")
            )

            // 4. Create Post (+)
            val isCreate = currentTab == NavigationTab.CREATE
            NavigationBarItem(
                selected = isCreate,
                onClick = { onTabSelected(NavigationTab.CREATE) },
                colors = itemColors,
                icon = {
                    Icon(
                        imageVector = if (isCreate) Icons.Filled.AddBox else Icons.Outlined.AddBox,
                        contentDescription = stringResource(R.string.nav_create_desc),
                        modifier = Modifier.size(24.dp)
                    )
                },
                label = {
                    NavTabLabel(
                        text = stringResource(R.string.nav_create_label),
                        selected = isCreate
                    )
                },
                modifier = Modifier.testTag("nav_create")
            )

            // 5. Activity / Notifications
            val isActivity = currentTab == NavigationTab.ACTIVITY
            NavigationBarItem(
                selected = isActivity,
                onClick = { onTabSelected(NavigationTab.ACTIVITY) },
                colors = itemColors,
                icon = {
                    BadgedBox(
                        badge = {
                            if (unreadNotificationsCount > 0) {
                                Badge(
                                    containerColor = IgHeartRed,
                                    contentColor = Color.White,
                                    modifier = Modifier.testTag("bottom_nav_activity_badge")
                                ) {
                                    Text(
                                        text = if (unreadNotificationsCount > 99) "99+" else unreadNotificationsCount.toString(),
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isActivity) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(R.string.nav_alerts_desc),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                },
                label = {
                    NavTabLabel(
                        text = stringResource(R.string.nav_alerts_label),
                        selected = isActivity
                    )
                },
                modifier = Modifier.testTag("nav_activity")
            )

            // 6. Profile
            val isProfile = currentTab == NavigationTab.PROFILE
            NavigationBarItem(
                selected = isProfile,
                onClick = { onTabSelected(NavigationTab.PROFILE) },
                colors = itemColors,
                icon = {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .then(
                                if (isProfile) {
                                    Modifier.border(
                                        width = 1.5.dp,
                                        color = barContentColor,
                                        shape = CircleShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .padding(if (isProfile) 2.dp else 0.dp)
                            .clip(CircleShape)
                    ) {
                        if (userAvatarUrl.isNotBlank()) {
                            AsyncImage(
                                model = userAvatarUrl,
                                contentDescription = stringResource(R.string.nav_profile_desc),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = if (isProfile) Icons.Filled.Person else Icons.Outlined.Person,
                                contentDescription = stringResource(R.string.nav_profile_desc),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                },
                label = {
                    NavTabLabel(
                        text = stringResource(R.string.nav_profile_label),
                        selected = isProfile
                    )
                },
                modifier = Modifier.testTag("nav_profile")
            )
        }
    }
}

@Composable
private fun NavTabLabel(
    text: String,
    selected: Boolean
) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}
