package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.viewmodel.NavigationTab

@Composable
fun InstagramNavRail(
    currentTab: NavigationTab,
    userAvatarUrl: String,
    onTabSelected: (NavigationTab) -> Unit,
    onMessagesClick: () -> Unit = { },
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = { },
    unreadMessagesCount: Int = 0,
    unreadNotificationsCount: Int = 0,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(220.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
            .testTag("instagram_nav_rail")
    ) {
        // Logo
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_instaindi_logo_1794899885517),
                contentDescription = "InstaIndi logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .testTag("nav_rail_logo_icon")
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "InstaIndi",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Cursive,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        NavRailItem(
            label = stringResource(R.string.nav_feed_label),
            icon = if (currentTab == NavigationTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
            selected = currentTab == NavigationTab.HOME,
            onClick = { onTabSelected(NavigationTab.HOME) }
        )

        NavRailItem(
            label = stringResource(R.string.nav_search_label),
            icon = if (currentTab == NavigationTab.SEARCH) Icons.Filled.Search else Icons.Outlined.Search,
            selected = currentTab == NavigationTab.SEARCH,
            onClick = { onTabSelected(NavigationTab.SEARCH) }
        )

        NavRailItem(
            label = stringResource(R.string.nav_reels_label),
            icon = if (currentTab == NavigationTab.REELS) Icons.Filled.Movie else Icons.Outlined.Movie,
            selected = currentTab == NavigationTab.REELS,
            onClick = { onTabSelected(NavigationTab.REELS) }
        )

        val messagesLabel = stringResource(R.string.nav_messages_label)
        NavRailItem(
            label = if (unreadMessagesCount > 0) "$messagesLabel ($unreadMessagesCount)" else messagesLabel,
            icon = Icons.AutoMirrored.Outlined.Send,
            selected = false,
            onClick = onMessagesClick
        )

        NavRailItem(
            label = stringResource(R.string.nav_create_label),
            icon = if (currentTab == NavigationTab.CREATE) Icons.Filled.AddBox else Icons.Outlined.AddBox,
            selected = currentTab == NavigationTab.CREATE,
            onClick = { onTabSelected(NavigationTab.CREATE) }
        )

        val alertsLabel = stringResource(R.string.nav_alerts_desc)
        NavRailItem(
            label = if (unreadNotificationsCount > 0) "$alertsLabel ($unreadNotificationsCount)" else alertsLabel,
            icon = if (currentTab == NavigationTab.ACTIVITY) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            selected = currentTab == NavigationTab.ACTIVITY,
            onClick = { onTabSelected(NavigationTab.ACTIVITY) }
        )

        // Profile Item
        val isProfileSel = currentTab == NavigationTab.PROFILE
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onTabSelected(NavigationTab.PROFILE) }
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .then(
                        if (isProfileSel) {
                            Modifier.border(1.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        } else Modifier
                    )
                    .padding(if (isProfileSel) 2.dp else 0.dp)
                    .clip(CircleShape)
            ) {
                AsyncImage(
                    model = userAvatarUrl,
                    contentDescription = stringResource(R.string.nav_profile_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = stringResource(R.string.nav_profile_label),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isProfileSel) FontWeight.Bold else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Dynamic Theme Switcher
        NavRailItem(
            label = stringResource(if (isDarkTheme) R.string.nav_theme_light else R.string.nav_theme_dark),
            icon = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
            selected = false,
            onClick = onToggleTheme
        )
    }
}

@Composable
private fun NavRailItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(26.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
