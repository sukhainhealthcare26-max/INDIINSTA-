package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.MentionSuggestionsMenu
import com.example.ui.components.getActiveMentionQuery
import com.example.ui.components.insertMentionIntoText
import com.example.ui.theme.IgBlue

internal const val MAX_POST_CAPTION_LENGTH = 2200

internal data class PresetPhoto(
    val title: String,
    val url: String,
    val location: String
)

@Composable
internal fun CreatePostMediaSourceSection(
    presets: List<PresetPhoto>,
    selectedImageUrl: String,
    urlInputMode: Boolean,
    customUrlInput: String,
    urlError: String?,
    onOpenCameraXStudio: (() -> Unit)?,
    onOpenStoryCamera: (() -> Unit)?,
    onCapturePhotoClick: () -> Unit,
    onChooseGalleryClick: () -> Unit,
    onToggleUrlInput: () -> Unit,
    onCustomUrlChange: (String) -> Unit,
    onApplyCustomUrl: () -> Unit,
    onSelectPreset: (PresetPhoto) -> Unit
) {
    if (onOpenCameraXStudio != null) {
        Surface(
            onClick = onOpenCameraXStudio,
            color = IgBlue.copy(alpha = 0.12f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .heightIn(min = 48.dp)
                .testTag("create_post_open_camerax_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    tint = IgBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.create_post_open_camerax_studio),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = IgBlue
                )
            }
        }
    }

    if (onOpenStoryCamera != null) {
        Surface(
            onClick = onOpenStoryCamera,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .heightIn(min = 48.dp)
                .testTag("create_post_open_story_camera_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HourglassEmpty,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.create_post_open_story_camera),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = 12.dp)
    ) {
        Button(
            onClick = onCapturePhotoClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = IgBlue,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("create_post_take_photo_button")
        ) {
            Icon(imageVector = Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.create_post_camera_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Button(
            onClick = onChooseGalleryClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("create_post_choose_gallery_button")
        ) {
            Icon(imageVector = Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.create_post_gallery_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Button(
            onClick = onToggleUrlInput,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (urlInputMode) IgBlue.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (urlInputMode) IgBlue else MaterialTheme.colorScheme.onSurface
            ),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("create_post_url_toggle_button")
        ) {
            Icon(imageVector = Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.create_post_url_button), maxLines = 1)
        }
    }

    if (urlInputMode) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = customUrlInput,
                    onValueChange = onCustomUrlChange,
                    placeholder = { Text(stringResource(R.string.create_post_url_placeholder)) },
                    singleLine = true,
                    isError = urlError != null,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_post_url_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onApplyCustomUrl,
                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("create_post_url_apply_button")
                ) {
                    Text(stringResource(R.string.create_post_url_apply))
                }
            }
            if (urlError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = urlError,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("create_post_url_error")
                )
            }
        }
    }

    Text(
        text = stringResource(R.string.create_post_sample_shots_label),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(presets) { preset ->
            val isSelected = selectedImageUrl == preset.url
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clickable { onSelectPreset(preset) }
            ) {
                AsyncImage(
                    model = preset.url,
                    contentDescription = preset.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (isSelected) {
                                Modifier.border(2.dp, IgBlue, RoundedCornerShape(8.dp))
                            } else Modifier
                        )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun CreatePostCaptionAndLocationSection(
    captionText: String,
    locationText: String,
    onCaptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit
) {
    Spacer(modifier = Modifier.height(14.dp))
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

    OutlinedTextField(
        value = captionText,
        onValueChange = { if (it.length <= MAX_POST_CAPTION_LENGTH) onCaptionChange(it) },
        placeholder = { Text(stringResource(R.string.create_post_caption_placeholder)) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("create_post_caption_input"),
        maxLines = 4,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = Color.Transparent
        )
    )

    if (captionText.isNotEmpty()) {
        Text(
            text = stringResource(R.string.create_post_caption_counter_fmt, captionText.length),
            style = MaterialTheme.typography.labelSmall,
            color = if (captionText.length >= MAX_POST_CAPTION_LENGTH - 100) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("create_post_caption_counter"),
            textAlign = TextAlign.End
        )
    }

    val captionMentionQuery = remember(captionText) { getActiveMentionQuery(captionText) }
    if (captionMentionQuery != null) {
        MentionSuggestionsMenu(
            query = captionMentionQuery,
            onSelectFriend = { username ->
                val updated = insertMentionIntoText(captionText, username)
                if (updated.length <= MAX_POST_CAPTION_LENGTH) {
                    onCaptionChange(updated)
                }
            }
        )
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        val emojis = listOf("📸", "✨", "☀️", "🌿", "🏔️", "☕", "❤️", "🌊")
        items(emojis) { emoji ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable {
                        val next = if (captionText.isBlank()) emoji else "$captionText $emoji"
                        if (next.length <= MAX_POST_CAPTION_LENGTH) onCaptionChange(next)
                    }
                    .padding(6.dp)
            ) {
                Text(text = emoji, fontSize = 20.sp)
            }
        }
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("create_post_hashtag_suggestions")
    ) {
        val hashtags = listOf("#instaindi", "#photography", "#goldenhour", "#travelindia", "#dailycapture")
        items(hashtags) { tag ->
            Surface(
                onClick = {
                    val next = if (captionText.isBlank()) tag else "$captionText $tag"
                    if (next.length <= MAX_POST_CAPTION_LENGTH) onCaptionChange(next)
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("create_post_hashtag_chip_${tag.removePrefix("#")}")
            ) {
                Text(
                    text = tag,
                    fontSize = 12.sp,
                    color = IgBlue,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }

    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

    OutlinedTextField(
        value = locationText,
        onValueChange = onLocationChange,
        placeholder = { Text(stringResource(R.string.create_post_location_placeholder)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = stringResource(R.string.create_post_location_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("create_post_location_input"),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = Color.Transparent
        )
    )
}
