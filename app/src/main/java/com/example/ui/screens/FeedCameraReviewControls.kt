package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.filters.PhotoEditConfig
import com.example.filters.PhotoFilter
import com.example.ui.components.MentionSuggestionsMenu
import com.example.ui.components.PostPhotoAdjustmentsSection
import com.example.ui.components.getActiveMentionQuery
import com.example.ui.components.insertMentionIntoText
import com.example.ui.theme.IgBlue

@Composable
internal fun FeedCameraReviewControls(
    mediaPreviewUrl: String,
    capturedMediaType: String,
    captionText: String,
    locationText: String,
    selectedFilter: PhotoFilter,
    editConfig: PhotoEditConfig,
    onOpenFilterEditor: () -> Unit,
    onSelectFilter: (PhotoFilter) -> Unit,
    onFilterIntensityChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onContrastChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onAutoTone: () -> Unit,
    onResetTone: () -> Unit,
    onResetAllEdits: () -> Unit,
    onCaptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onRetake: () -> Unit
) {
    if (capturedMediaType == "photo") {
        Spacer(modifier = Modifier.height(12.dp))
        PostPhotoAdjustmentsSection(
            selectedImageUrl = mediaPreviewUrl,
            selectedFilter = selectedFilter,
            filterIntensity = editConfig.filterIntensity,
            editConfig = editConfig,
            onSelectFilter = onSelectFilter,
            onIntensityChanged = onFilterIntensityChange,
            onBrightnessChanged = onBrightnessChange,
            onContrastChanged = onContrastChange,
            onSaturationChanged = onSaturationChange,
            onAutoTone = onAutoTone,
            onResetTone = onResetTone,
            onResetAll = onResetAllEdits,
            onOpenEditor = onOpenFilterEditor,
            useThumbnailStrip = false,
            showBottomDivider = false,
            openEditorButtonTag = "feed_camera_open_editor_button",
            intensitySliderTag = "feed_camera_filter_intensity_slider",
            filterItemTagPrefix = "feed_camera_filter_chip_",
            modifier = Modifier.clip(RoundedCornerShape(14.dp))
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    OutlinedTextField(
        value = captionText,
        onValueChange = { if (it.length <= MAX_POST_CAPTION_LENGTH) onCaptionChange(it) },
        label = { Text(stringResource(R.string.feed_camera_caption_label)) },
        placeholder = { Text(stringResource(R.string.feed_camera_caption_placeholder)) },
        minLines = 3,
        maxLines = 5,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = IgBlue,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_camera_caption_input")
    )

    if (captionText.isNotEmpty()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.create_post_caption_counter_fmt, captionText.length),
            style = MaterialTheme.typography.labelSmall,
            color = if (captionText.length >= MAX_POST_CAPTION_LENGTH - 100) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.End,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("feed_camera_caption_counter")
        )
    }

    val mentionQuery = remember(captionText) { getActiveMentionQuery(captionText) }
    if (mentionQuery != null) {
        MentionSuggestionsMenu(
            query = mentionQuery,
            onSelectFriend = { username ->
                val updated = insertMentionIntoText(captionText, username)
                if (updated.length <= MAX_POST_CAPTION_LENGTH) {
                    onCaptionChange(updated)
                }
            }
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf("#instaindi", "#camerax", "#goldenhour", "#dailycapture")) { tag ->
            Surface(
                onClick = {
                    val next = if (captionText.isBlank()) tag else "$captionText $tag"
                    if (next.length <= MAX_POST_CAPTION_LENGTH) onCaptionChange(next)
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = tag,
                    fontSize = 12.sp,
                    color = IgBlue,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    OutlinedTextField(
        value = locationText,
        onValueChange = onLocationChange,
        label = { Text(stringResource(R.string.feed_camera_location_label)) },
        placeholder = { Text(stringResource(R.string.feed_camera_location_placeholder)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = IgBlue,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_camera_location_input")
    )

    Spacer(modifier = Modifier.height(18.dp))

    OutlinedButton(
        onClick = onRetake,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("feed_camera_retake_action_button")
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.feed_camera_retake_button))
    }
}
