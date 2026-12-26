package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.model.AudioSourceType
import com.example.data.model.ReelAudioSelection
import com.example.data.repository.InstagramRepository
import com.example.ui.components.ReelAudioPickerSheet
import com.example.ui.screens.ReelCameraStudio
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ReelsAudioPickerRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun viewModel_trendingAndLocalAudioSelectionSyncsAndPublishesToReel() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val trending = viewModel.trendingAudioTracks.value
        val local = viewModel.localAudioTracks.value
        assertTrue(trending.isNotEmpty())
        assertTrue(local.isNotEmpty())

        val chosen = trending.first()
        viewModel.selectReelAudio(
            track = chosen,
            startOffsetMs = 10_000L,
            musicVolume = 0.85f,
            originalAudioVolume = 0.15f
        )
        val activeSelection = viewModel.selectedReelAudio.value
        assertNotNull(activeSelection)
        assertEquals(chosen.id, activeSelection?.track?.id)
        assertEquals(10_000L, activeSelection?.startOffsetMs)

        viewModel.addReel(
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            caption = "Sunset rollerblade loop #reels"
        )

        val publishedReel = viewModel.reels.value.first()
        assertEquals(chosen.formattedTitle, publishedReel.audioTitle)
        assertEquals(chosen.audioUrl, publishedReel.audioUrl)
        assertEquals(10_000L, publishedReel.audioStartOffsetMs)
        assertEquals(0.85f, publishedReel.musicVolume, 0.001f)
        assertEquals(0.15f, publishedReel.originalAudioVolume, 0.001f)
        assertNull(viewModel.selectedReelAudio.value)
    }

    @Test
    fun viewModel_addLocalAudioTrackAddsTrackWithoutDuplicates() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        val initialSize = viewModel.localAudioTracks.value.size

        val imported = viewModel.addLocalAudioTrack(
            title = "Custom Studio Beat",
            artist = "User Recording",
            durationSeconds = 48,
            audioUrl = "content://media/external/audio/media/42"
        )
        assertEquals(AudioSourceType.LOCAL, imported.sourceType)
        assertEquals(initialSize + 1, viewModel.localAudioTracks.value.size)
        assertEquals(imported.id, viewModel.localAudioTracks.value.first().id)

        val duplicate = viewModel.addLocalAudioTrack(
            title = "Custom Studio Beat",
            artist = "User Recording",
            durationSeconds = 48,
            audioUrl = "content://media/external/audio/media/42"
        )
        assertEquals(imported.id, duplicate.id)
        assertEquals(initialSize + 1, viewModel.localAudioTracks.value.size)
    }

    @Test
    fun audioPickerSheet_switchesBetweenTrendingAndLocalSearchesAndAppliesSelection() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        var appliedSelection: ReelAudioSelection? = null
        var dismissed = false

        composeTestRule.setContent {
            MyApplicationTheme {
                ReelAudioPickerSheet(
                    trendingTracks = viewModel.trendingAudioTracks.value,
                    localTracks = viewModel.localAudioTracks.value,
                    currentSelection = null,
                    onImportLocalTrack = { title, artist, dur, uri ->
                        viewModel.addLocalAudioTrack(title, artist, dur, uri)
                    },
                    onSelectAudio = { appliedSelection = it },
                    onClearAudio = {},
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_audio_picker_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_picker_tab_trending").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_picker_tab_local").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_track_item_trend-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_sync_controls_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_sync_waveform").assertIsDisplayed()

        // Search inside trending tracks
        composeTestRule.onNodeWithTag("audio_picker_search_input").performTextInput("Tokyo")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_track_item_trend-3").assertIsDisplayed()

        // Clear search and switch to Local Library tab
        composeTestRule.onNodeWithTag("audio_picker_search_input").performTextClearance()
        composeTestRule.onNodeWithTag("audio_picker_tab_local").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_picker_browse_device_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_track_item_local-studio-1").assertIsDisplayed()

        // Preview and select a local library track
        composeTestRule.onNodeWithTag("audio_preview_btn_local-studio-1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_track_item_local-studio-1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_picker_apply_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(dismissed)
        assertNotNull(appliedSelection)
        assertEquals("local-studio-1", appliedSelection?.track?.id)
        assertEquals(AudioSourceType.LOCAL, appliedSelection?.track?.sourceType)
    }

    @Test
    fun reelCameraStudio_displaysMusicSelectorAndOpensAudioPickerAndPublishesSyncedReel() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        var publishedAudio: ReelAudioSelection? = null
        var publishedCaption: String? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                ReelCameraStudio(
                    onDismiss = {},
                    onPostReel = { _, _ -> },
                    trendingTracks = viewModel.trendingAudioTracks.value,
                    localTracks = viewModel.localAudioTracks.value,
                    selectedAudio = null,
                    onSelectAudio = { sel ->
                        viewModel.selectReelAudio(
                            track = sel.track,
                            startOffsetMs = sel.startOffsetMs,
                            musicVolume = sel.musicVolume,
                            originalAudioVolume = sel.originalAudioVolume
                        )
                    },
                    onClearAudio = { viewModel.clearReelAudioSelection() },
                    onImportLocalAudio = { title, artist, dur, uri ->
                        viewModel.addLocalAudioTrack(title, artist, dur, uri)
                    },
                    onPostReelWithAudio = { videoUrl, caption, audioSelection ->
                        publishedCaption = caption
                        publishedAudio = audioSelection
                        viewModel.addReel(videoUrl, caption, audioSelection)
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_camera_music_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_camera_music_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reel_audio_picker_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_select_btn_trend-2").performClick()
        composeTestRule.onNodeWithTag("audio_picker_apply_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reel_camera_music_button")
            .assertTextContains("Midnight Skyline", substring = true)

        // Start then stop video capture to open review screen
        composeTestRule.onNodeWithTag("record_reel_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("record_reel_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reel_review_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_review_selected_audio_title", useUnmergedTree = true)
            .assertTextContains("Midnight Skyline • Kai & The Waves", substring = true)

        composeTestRule.onNodeWithTag("reel_caption_input").performTextInput("Late night skate clip")
        composeTestRule.onNodeWithTag("post_reel_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Late night skate clip", publishedCaption)
        assertEquals("trend-2", publishedAudio?.track?.id)
        assertEquals("Midnight Skyline • Kai & The Waves", viewModel.reels.value.first().audioTitle)
    }
}
