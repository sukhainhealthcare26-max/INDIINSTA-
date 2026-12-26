package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.data.model.AudioSourceType
import com.example.data.model.AudioTrack
import com.example.data.model.ReelAudioSelection
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgGradientDeepPurple
import com.example.ui.theme.IgGradientPink
import com.example.ui.theme.IgHeartRed
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun ReelAudioPickerSheet(
    trendingTracks: List<AudioTrack>,
    localTracks: List<AudioTrack>,
    currentSelection: ReelAudioSelection?,
    reelDurationSeconds: Int = 15,
    onImportLocalTrack: (title: String, artist: String, durationSeconds: Int, uriString: String) -> AudioTrack,
    onSelectAudio: (ReelAudioSelection) -> Unit,
    onClearAudio: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }

    var selectedTab by remember(currentSelection) {
        mutableIntStateOf(
            if (currentSelection?.track?.sourceType == AudioSourceType.LOCAL) 1 else 0
        )
    }
    var searchQuery by remember { mutableStateOf("") }

    var draftTrack by remember(currentSelection) {
        mutableStateOf(
            currentSelection?.track ?: trendingTracks.firstOrNull()
        )
    }
    var startOffsetMs by remember(currentSelection) {
        mutableLongStateOf(currentSelection?.startOffsetMs ?: 0L)
    }
    var musicVolume by remember(currentSelection) {
        mutableFloatStateOf(currentSelection?.musicVolume ?: 1f)
    }
    var originalAudioVolume by remember(currentSelection) {
        mutableFloatStateOf(currentSelection?.originalAudioVolume ?: 0.25f)
    }

    var previewingTrackId by remember { mutableStateOf<String?>(null) }

    val previewPlayer = remember(isRobolectric) {
        if (isRobolectric) {
            null
        } else {
            runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build()
                ExoPlayer.Builder(context).build().apply {
                    setAudioAttributes(attrs, true)
                    repeatMode = Player.REPEAT_MODE_ONE
                }
            }.getOrNull()
        }
    }

    DisposableEffect(previewPlayer) {
        onDispose {
            runCatching { previewPlayer?.release() }
        }
    }

    fun toggleTrackPreview(track: AudioTrack, offsetMs: Long = 0L) {
        if (previewingTrackId == track.id) {
            previewingTrackId = null
            runCatching { previewPlayer?.pause() }
        } else {
            previewingTrackId = track.id
            previewPlayer?.let { player ->
                runCatching {
                    player.stop()
                    player.setMediaItem(MediaItem.fromUri(track.audioUrl))
                    player.prepare()
                    if (offsetMs > 0L) {
                        player.seekTo(offsetMs)
                    }
                    player.playWhenReady = true
                }
            }
        }
    }

    LaunchedEffect(draftTrack?.id, startOffsetMs, previewingTrackId) {
        val activeDraft = draftTrack
        if (activeDraft != null && previewingTrackId == activeDraft.id) {
            runCatching {
                previewPlayer?.seekTo(startOffsetMs)
            }
        }
    }

    val openAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val metadata = resolveLocalAudioMetadata(context, uri)
            val imported = onImportLocalTrack(
                metadata.title,
                metadata.artist,
                metadata.durationSeconds,
                uri.toString()
            )
            selectedTab = 1
            draftTrack = imported
            startOffsetMs = 0L
            toggleTrackPreview(imported, 0L)
        }
    }

    val displayedTracks = remember(selectedTab, trendingTracks, localTracks, searchQuery) {
        val pool = if (selectedTab == 0) trendingTracks else localTracks
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            pool
        } else {
            pool.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.genre.lowercase().contains(q)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF141416),
                contentColor = Color.White,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .heightIn(min = 520.dp, max = 780.dp)
                    .testTag("reel_audio_picker_sheet")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(IgGradientPink, IgGradientDeepPurple)
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Reel Audio & Music",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                                Text(
                                    text = "Pick trending or local tracks & sync to your clip",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFB0B3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_audio_picker_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close audio picker",
                                tint = Color.White
                            )
                        }
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "Search tracks, artists, or genres...",
                                color = Color(0xFF8E8E93),
                                fontSize = 13.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search audio",
                                tint = Color(0xFF8E8E93)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear search",
                                        tint = Color(0xFF8E8E93)
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color(0xFF222226),
                            unfocusedContainerColor = Color(0xFF222226),
                            focusedBorderColor = IgBlue,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("audio_picker_search_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Tabs: Trending / Local Library
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color(0xFF141416),
                        contentColor = Color.White,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = IgBlue,
                                height = 2.5.dp
                            )
                        },
                        divider = {
                            HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF2C2C30))
                        }
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("audio_picker_tab_trending"),
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Trending (${trendingTracks.size})",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        )

                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("audio_picker_tab_local"),
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.LibraryMusic,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Local Library (${localTracks.size})",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        )
                    }

                    // Local Library Device Browse Banner
                    if (selectedTab == 1) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E242B)),
                            border = BorderStroke(0.5.dp, IgBlue.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AudioFile,
                                        contentDescription = null,
                                        tint = IgBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Import from Device Storage",
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "Pick an MP3, WAV, or M4A file",
                                            color = Color(0xFFB0B3B8),
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        openAudioLauncher.launch(arrayOf("audio/*"))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("audio_picker_browse_device_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Browse", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Track List
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("audio_picker_track_list")
                    ) {
                        if (displayedTracks.isEmpty()) {
                            item {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp)
                                        .testTag("audio_picker_empty_state")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = Color(0xFF6B6F76),
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "No matching tracks found",
                                        color = Color(0xFFB0B3B8),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else {
                            items(
                                items = displayedTracks,
                                key = { it.id }
                            ) { track ->
                                val isSelected = draftTrack?.id == track.id
                                val isPreviewing = previewingTrackId == track.id
                                AudioTrackRow(
                                    track = track,
                                    isSelected = isSelected,
                                    isPreviewing = isPreviewing,
                                    onSelect = {
                                        draftTrack = track
                                        startOffsetMs = 0L
                                    },
                                    onTogglePreview = {
                                        draftTrack = track
                                        toggleTrackPreview(track, if (isSelected) startOffsetMs else 0L)
                                    }
                                )
                            }
                        }
                    }

                    // Sync & Mix Controls Footer
                    draftTrack?.let { selected ->
                        val maxOffsetSec = (selected.durationSeconds - reelDurationSeconds).coerceAtLeast(0)
                        val startSec = (startOffsetMs / 1000L).toInt().coerceIn(0, maxOffsetSec)
                        val endSec = (startSec + reelDurationSeconds).coerceAtMost(selected.durationSeconds)

                        Surface(
                            color = Color(0xFF1D1D22),
                            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                            tonalElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("audio_sync_controls_panel")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.GraphicEq,
                                            contentDescription = null,
                                            tint = IgBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Sync: ${selected.title}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${formatSeconds(startSec)} – ${formatSeconds(endSec)}",
                                        color = IgBlue,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.testTag("audio_sync_window_label")
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                AudioSyncWaveformBar(
                                    trackId = selected.id,
                                    totalSeconds = selected.durationSeconds.coerceAtLeast(1),
                                    windowStartSeconds = startSec,
                                    windowLengthSeconds = reelDurationSeconds,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .testTag("audio_sync_waveform")
                                )

                                if (maxOffsetSec > 0) {
                                    Slider(
                                        value = startSec.toFloat(),
                                        onValueChange = { newSec ->
                                            startOffsetMs = (newSec.roundToInt() * 1000L)
                                        },
                                        valueRange = 0f..maxOffsetSec.toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = IgBlue,
                                            activeTrackColor = IgBlue,
                                            inactiveTrackColor = Color(0xFF3A3A40)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("audio_sync_offset_slider")
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                // Mix Balance Sliders
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Music ${(musicVolume * 100).roundToInt()}%",
                                            color = Color(0xFFD0D3D8),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Slider(
                                            value = musicVolume,
                                            onValueChange = { musicVolume = it },
                                            colors = SliderDefaults.colors(
                                                thumbColor = IgGradientPink,
                                                activeTrackColor = IgGradientPink,
                                                inactiveTrackColor = Color(0xFF3A3A40)
                                            ),
                                            modifier = Modifier.testTag("audio_music_volume_slider")
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Camera Audio ${(originalAudioVolume * 100).roundToInt()}%",
                                            color = Color(0xFFD0D3D8),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Slider(
                                            value = originalAudioVolume,
                                            onValueChange = { originalAudioVolume = it },
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color(0xFF3A3A40)
                                            ),
                                            modifier = Modifier.testTag("audio_original_volume_slider")
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (currentSelection != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onClearAudio()
                                                onDismiss()
                                            },
                                            border = BorderStroke(1.dp, Color(0xFF4A4A52)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("audio_picker_clear_button")
                                        ) {
                                            Text(
                                                text = "Original Audio",
                                                color = Color.White,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            onSelectAudio(
                                                ReelAudioSelection(
                                                    track = selected,
                                                    startOffsetMs = startOffsetMs,
                                                    musicVolume = musicVolume,
                                                    originalAudioVolume = originalAudioVolume
                                                )
                                            )
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .heightIn(min = 48.dp)
                                            .testTag("audio_picker_apply_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Sync Audio to Reel",
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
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
}

@Composable
private fun AudioTrackRow(
    track: AudioTrack,
    isSelected: Boolean,
    isPreviewing: Boolean,
    onSelect: () -> Unit,
    onTogglePreview: () -> Unit
) {
    val containerColor = if (isSelected) Color(0xFF1F2B38) else Color(0xFF1D1D22)
    val borderColor = if (isSelected) IgBlue else Color(0xFF2B2B32)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("audio_track_item_${track.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF2C2C34))
        ) {
            if (track.coverUrl.isNotBlank()) {
                AsyncImage(
                    model = track.coverUrl,
                    contentDescription = "${track.title} cover art",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.isTrending) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = IgHeartRed.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Trending",
                            color = IgHeartRed,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${track.artist} • ${track.genre}",
                color = Color(0xFFB0B3B8),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatSeconds(track.durationSeconds)} • ${track.usageCountLabel}",
                color = Color(0xFF8E8E93),
                fontSize = 11.sp
            )
        }

        IconButton(
            onClick = onTogglePreview,
            modifier = Modifier
                .size(48.dp)
                .testTag("audio_preview_btn_${track.id}")
        ) {
            Icon(
                imageVector = if (isPreviewing) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPreviewing) "Pause ${track.title}" else "Preview ${track.title}",
                tint = if (isPreviewing) IgBlue else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        Surface(
            color = if (isSelected) IgBlue else Color(0xFF2B2B32),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clickable(onClick = onSelect)
                .testTag("audio_select_btn_${track.id}")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (isSelected) "Selected" else "Use",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AudioSyncWaveformBar(
    trackId: String,
    totalSeconds: Int,
    windowStartSeconds: Int,
    windowLengthSeconds: Int,
    modifier: Modifier = Modifier
) {
    val barCount = 36
    val heights = remember(trackId) {
        val seed = abs(trackId.hashCode())
        List(barCount) { idx ->
            val raw = ((seed * (idx + 3)) xor (idx * 97)) % 100
            0.25f + (abs(raw) % 75) / 100f
        }
    }

    Canvas(modifier = modifier) {
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        val startFraction = (windowStartSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
        val endFraction = ((windowStartSeconds + windowLengthSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

        heights.forEachIndexed { idx, fraction ->
            val pos = idx.toFloat() / barCount.toFloat()
            val inSyncWindow = pos in startFraction..endFraction
            val barHeight = size.height * fraction
            val top = (size.height - barHeight) / 2f
            drawRoundRect(
                color = if (inSyncWindow) IgBlue else Color(0xFF45474F),
                topLeft = Offset(idx * (barWidth + gap), top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

private data class LocalAudioMetadata(
    val title: String,
    val artist: String,
    val durationSeconds: Int
)

private fun resolveLocalAudioMetadata(context: Context, uri: Uri): LocalAudioMetadata {
    var displayName = "Local Track"
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val raw = cursor.getString(idx)
                    if (!raw.isNullOrBlank()) displayName = raw.substringBeforeLast('.')
                }
            }
        }
    }

    var artist = "Device Library"
    var durationSeconds = 30
    val retriever = MediaMetadataRetriever()
    runCatching {
        retriever.setDataSource(context, uri)
        val metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
        val metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
        val metaDurationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        if (!metaTitle.isNullOrBlank()) displayName = metaTitle
        if (!metaArtist.isNullOrBlank()) artist = metaArtist
        if (metaDurationMs != null && metaDurationMs > 0L) {
            durationSeconds = (metaDurationMs / 1000L).toInt().coerceIn(5, 600)
        }
    }
    runCatching { retriever.release() }

    return LocalAudioMetadata(
        title = displayName,
        artist = artist,
        durationSeconds = durationSeconds
    )
}

private fun formatSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return "$m:${s.toString().padStart(2, '0')}"
}
