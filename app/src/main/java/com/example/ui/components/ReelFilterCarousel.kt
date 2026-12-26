package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgGradientDeepPurple
import com.example.ui.theme.IgGradientPink

@Composable
fun ReelFilterCarousel(
    filters: List<PhotoFilter>,
    selectedFilter: PhotoFilter,
    onSelectFilter: (PhotoFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val selectedIndex = remember(filters, selectedFilter) {
        filters.indexOf(selectedFilter).coerceAtLeast(0)
    }

    LaunchedEffect(selectedIndex) {
        if (filters.isNotEmpty()) {
            val isAlreadyVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == selectedIndex }
            if (!isAlreadyVisible) {
                listState.animateScrollToItem(index = (selectedIndex - 1).coerceAtLeast(0))
            }
        }
    }

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("reel_filter_carousel")
    ) {
        itemsIndexed(filters, key = { _, filter -> filter.id }) { _, filter ->
            val isSelected = filter == selectedFilter
            ReelFilterSwatchItem(
                filter = filter,
                isSelected = isSelected,
                onClick = { onSelectFilter(filter) }
            )
        }
    }
}

@Composable
private fun ReelFilterSwatchItem(
    filter: PhotoFilter,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val swatchScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 0.96f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "reel_filter_swatch_scale"
    )
    val filterDescription = stringResource(R.string.reel_filter_item_desc, filter.displayName)

    // Precompute graded swatch palette via PhotoFilterProcessor so every item accurately reflects its color matrix
    val swatchColors = remember(filter) {
        val m = PhotoFilterProcessor.createMatrixValues(filter, 1f)
        val baseStops = intArrayOf(
            0xFFFF6B6B.toInt(), // warm coral highlight
            0xFFFECA57.toInt(), // golden midtone
            0xFF48DBFB.toInt(), // crisp sky cyan
            0xFF2E335A.toInt()  // deep shadow indigo
        )
        baseStops.map { argb ->
            Color(PhotoFilterProcessor.applyMatrixToArgbPixel(argb, m))
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 60.dp)
            .heightIn(min = 78.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                role = Role.Tab,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) {
                selected = isSelected
                contentDescription = filterDescription
            }
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("reel_filter_item_${filter.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .scale(swatchScale)
                .clip(CircleShape)
                .border(
                    width = if (isSelected) 2.5.dp else 1.5.dp,
                    brush = if (isSelected) {
                        Brush.linearGradient(listOf(IgGradientPink, IgBlue, IgGradientDeepPurple))
                    } else {
                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.2f)))
                    },
                    shape = CircleShape
                )
                .padding(3.dp)
                .clip(CircleShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = swatchColors,
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                // Soft specular sun disc graded through the filter matrix
                drawCircle(
                    color = swatchColors.first().copy(alpha = 0.55f),
                    radius = size.minDimension * 0.28f,
                    center = Offset(size.width * 0.34f, size.height * 0.34f)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.38f))
            ) {
                Text(
                    text = filter.badgeEmoji,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = filter.displayName,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ReelActiveFilterBadge(
    selectedFilter: PhotoFilter,
    onResetFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = selectedFilter != PhotoFilter.ORIGINAL,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            color = Color.Black.copy(alpha = 0.62f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, IgBlue.copy(alpha = 0.75f)),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(onClick = onResetFilter)
                .testTag("reel_active_filter_badge")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoFixHigh,
                    contentDescription = null,
                    tint = IgBlue,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${selectedFilter.badgeEmoji} ${selectedFilter.displayName} • ${stringResource(R.string.reel_filter_live_suffix)}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.reel_filter_reset_desc),
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier
                        .size(16.dp)
                        .testTag("reel_active_filter_reset_icon")
                )
            }
        }
    }
}
