package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Reel
import com.example.data.repository.InstagramRepository
import com.example.ui.components.ReelPlaybackPolicy
import com.example.ui.screens.ReelsScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ReelsComposeRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleReels = listOf(
        Reel(
            id = "reel-1",
            authorUsername = "sarah",
            authorAvatarUrl = "",
            videoThumbnailUrl = "",
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            durationSeconds = 15,
            caption = "Cliff dive in Amalfi",
            audioTitle = "Original Audio - sarah",
            likesCount = 2450,
            commentsCount = 84,
            isLiked = false,
            isFollowing = false
        ),
        Reel(
            id = "reel-2",
            authorUsername = "alex",
            authorAvatarUrl = "",
            videoThumbnailUrl = "",
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            durationSeconds = 15,
            caption = "Alpine fog drone flight",
            audioTitle = "Mountain Echoes",
            likesCount = 18900,
            commentsCount = 412,
            isLiked = true,
            isFollowing = true
        )
    )

    @Test
    fun reelPlaybackPolicy_configuresMedia3LoopingExoPlayerAndAutoplayGating() {
        assertEquals(Player.REPEAT_MODE_ONE, ReelPlaybackPolicy.REELS_REPEAT_MODE)

        assertTrue(
            ReelPlaybackPolicy.shouldAutoPlay(
                isActivePage = true,
                isFeedActive = true,
                isPlaying = true,
                isLifecyclePaused = false
            )
        )
        assertFalse(
            ReelPlaybackPolicy.shouldAutoPlay(
                isActivePage = false,
                isFeedActive = true,
                isPlaying = true,
                isLifecyclePaused = false
            )
        )
        assertFalse(
            ReelPlaybackPolicy.shouldAutoPlay(
                isActivePage = true,
                isFeedActive = false,
                isPlaying = true,
                isLifecyclePaused = false
            )
        )
        assertFalse(
            ReelPlaybackPolicy.shouldAutoPlay(
                isActivePage = true,
                isFeedActive = true,
                isPlaying = false,
                isLifecyclePaused = false
            )
        )
        assertFalse(
            ReelPlaybackPolicy.shouldAutoPlay(
                isActivePage = true,
                isFeedActive = true,
                isPlaying = true,
                isLifecyclePaused = true
            )
        )

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val player = ReelPlaybackPolicy.buildLoopingExoPlayer(
            context = context,
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
        )
        try {
            assertEquals(Player.REPEAT_MODE_ONE, player.repeatMode)
            assertEquals(1, player.mediaItemCount)
        } finally {
            player.release()
        }
    }

    @Test
    fun reelModel_effectiveVideoUrlResolvesMp4AndLocalUris() {
        val directMp4 = sampleReels.first()
        assertEquals(
            "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            directMp4.effectiveVideoUrl()
        )

        val localRecorded = Reel(
            id = "r-local",
            authorUsername = "you",
            authorAvatarUrl = "",
            videoThumbnailUrl = "file:///tmp/recorded_reel.mp4",
            caption = "Recorded",
            audioTitle = "Original",
            likesCount = 0,
            commentsCount = 0
        )
        assertEquals("file:///tmp/recorded_reel.mp4", localRecorded.effectiveVideoUrl())

        val imageOnly = Reel(
            id = "r-img",
            authorUsername = "you",
            authorAvatarUrl = "",
            videoThumbnailUrl = "https://example.com/cover.jpg",
            caption = "Cover",
            audioTitle = "Original",
            likesCount = 0,
            commentsCount = 0
        )
        assertEquals("", imageOnly.effectiveVideoUrl())
    }

    @Test
    fun repository_initialReelsHaveLoopingVideoUrlsAndAddReelPreservesVideoUrl() {
        val repo = InstagramRepository(database = null)
        assertTrue(repo.reels.value.isNotEmpty())
        assertTrue(repo.reels.value.all { it.effectiveVideoUrl().isNotBlank() })

        repo.addReel("file:///tmp/new_clip.mp4", "Quick skateboarding loop")
        val added = repo.reels.value.first()
        assertEquals("file:///tmp/new_clip.mp4", added.videoUrl)
        assertEquals("file:///tmp/new_clip.mp4", added.effectiveVideoUrl())
        assertFalse(added.isSaved)

        repo.toggleReelSave(added.id)
        assertTrue(repo.reels.value.first { it.id == added.id }.isSaved)
        repo.toggleReelSave(added.id)
        assertFalse(repo.reels.value.first { it.id == added.id }.isSaved)
    }

    @Test
    fun reelsScreen_displaysFullScreenVerticalPagerLoopBadgeAndSwipesBetweenClips() {
        var likedId: String? = null
        var followedId: String? = null
        var commentedId: String? = null
        var sharedId: String? = null
        var savedId: String? = null
        var clickedAuthor: String? = null
        var recordClicked = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelsScreen(
                    reels = sampleReels,
                    onToggleLike = { likedId = it },
                    onDoubleTapLike = {},
                    onToggleFollow = { followedId = it },
                    onOpenComments = { commentedId = it.id },
                    onRecordReelClick = { recordClicked = true },
                    onAuthorClick = { clickedAuthor = it },
                    onToggleSave = { savedId = it },
                    onShareReel = { sharedId = it.id }
                )
            }
        }

        composeTestRule.onNodeWithTag("reels_header_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reels_vertical_pager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_video_item_reel-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_video_player_reel-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_author_reel-1").assertTextEquals("@sarah")
        composeTestRule.onNodeWithTag("reel_loop_badge_reel-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_playback_progress_reel-1").assertIsDisplayed()

        // Tapping author opens creator profile
        composeTestRule.onNodeWithTag("reel_author_reel-1").performClick()
        assertEquals("sarah", clickedAuthor)

        // Interactive overlay actions: like, follow, comment, share, bookmark
        composeTestRule.onNodeWithTag("reel_like_button_reel-1").performClick()
        assertEquals("reel-1", likedId)

        composeTestRule.onNodeWithTag("reel_follow_button_reel-1").performClick()
        assertEquals("reel-1", followedId)

        composeTestRule.onNodeWithTag("reel_comment_button_reel-1").performClick()
        assertEquals("reel-1", commentedId)

        composeTestRule.onNodeWithTag("reel_share_button_reel-1").performClick()
        assertEquals("reel-1", sharedId)

        composeTestRule.onNodeWithTag("reel_save_button_reel-1").performClick()
        assertEquals("reel-1", savedId)

        // Mute / Unmute toggle and Record Reel trigger
        composeTestRule.onNodeWithContentDescription("Mute reels audio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_mute_button").performClick()
        composeTestRule.onNodeWithContentDescription("Unmute reels audio").assertIsDisplayed()

        composeTestRule.onNodeWithTag("record_reel_button").performClick()
        assertTrue(recordClicked)

        // Vertical swipe advances to second looping clip
        composeTestRule.onNodeWithTag("reels_vertical_pager").performTouchInput {
            swipeUp()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_video_item_reel-2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_video_player_reel-2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_author_reel-2").assertTextEquals("@alex")
        composeTestRule.onNodeWithTag("reel_loop_badge_reel-2").assertIsDisplayed()
    }

    @Test
    fun reelsScreen_bookmarkTogglePersistsAndOptionsMenuOpensProfile() {
        var reelsState by mutableStateOf(sampleReels)
        var openedProfileUser: String? = null

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelsScreen(
                    reels = reelsState,
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleFollow = {},
                    onOpenComments = {},
                    onAuthorClick = { openedProfileUser = it },
                    onToggleSave = { id ->
                        reelsState = reelsState.map { reel ->
                            if (reel.id == id) reel.copy(isSaved = !reel.isSaved) else reel
                        }
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("reel_save_button_reel-1")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Bookmark reel")
        composeTestRule.onNodeWithTag("reel_save_button_reel-1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_save_button_reel-1")
            .assertContentDescriptionEquals("Remove bookmark")

        // Expand caption and open options menu to view creator profile
        composeTestRule.onNodeWithTag("reel_caption_reel-1").performClick()
        composeTestRule.onNodeWithTag("reel_options_button_reel-1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_view_profile_menu_item_reel-1").performClick()
        assertEquals("sarah", openedProfileUser)
    }

    @Test
    fun reelsScreen_tapTogglesPersistentPauseIndicatorAndFeedActiveResetsCleanly() {
        var isFeedActive by mutableStateOf(true)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelsScreen(
                    reels = sampleReels,
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleFollow = {},
                    onOpenComments = {},
                    isFeedActive = isFeedActive
                )
            }
        }

        composeTestRule.onNodeWithTag("reel_paused_overlay_reel-1").assertDoesNotExist()

        // Single tap pauses clip and reveals persistent center play indicator
        composeTestRule.onNodeWithTag("reel_video_player_reel-1").performClick()
        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_paused_overlay_reel-1").assertIsDisplayed()

        // Tapping again resumes playback
        composeTestRule.onNodeWithTag("reel_video_player_reel-1").performClick()
        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_paused_overlay_reel-1").assertDoesNotExist()

        // Switching away and returning via isFeedActive keeps UI stable
        isFeedActive = false
        composeTestRule.waitForIdle()
        isFeedActive = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_video_item_reel-1").assertIsDisplayed()
    }

    @Test
    fun reelsScreen_displaysEmptyStateWhenNoReels() {
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelsScreen(
                    reels = emptyList(),
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleFollow = {},
                    onOpenComments = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("reels_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("No reels yet").assertIsDisplayed()
    }

    @Test
    fun reelsScreen_soundToggleShowsFeedbackPillAndPersistsAcrossVerticalSwipe() {
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelsScreen(
                    reels = sampleReels,
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleFollow = {},
                    onOpenComments = {}
                )
            }
        }

        // Initial state: unmuted
        composeTestRule.onNodeWithTag("reel_mute_button")
            .assertContentDescriptionEquals("Mute reels audio")

        // Mute triggers feedback pill with "Muted"
        composeTestRule.onNodeWithTag("reel_mute_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(150L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_sound_feedback_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("Muted").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_mute_button")
            .assertContentDescriptionEquals("Unmute reels audio")

        // Feedback pill auto-dismisses
        composeTestRule.mainClock.advanceTimeBy(1000L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_sound_feedback_pill").assertDoesNotExist()

        // Swipe vertically to reel-2: mute state stays muted
        composeTestRule.onNodeWithTag("reels_vertical_pager").performTouchInput {
            swipeUp()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_video_item_reel-2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_mute_button")
            .assertContentDescriptionEquals("Unmute reels audio")

        // Unmute triggers feedback pill with "Sound on"
        composeTestRule.onNodeWithTag("reel_mute_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(150L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_sound_feedback_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sound on").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_mute_button")
            .assertContentDescriptionEquals("Mute reels audio")
    }

    @Test
    fun reelPlaybackPolicy_formatsDurationAndScrubberAcceptsTapSeek() {
        assertEquals("0:00", ReelPlaybackPolicy.formatDurationSeconds(0L))
        assertEquals("0:00", ReelPlaybackPolicy.formatDurationSeconds(-5L))
        assertEquals("0:15", ReelPlaybackPolicy.formatDurationSeconds(15L))
        assertEquals("1:05", ReelPlaybackPolicy.formatDurationSeconds(65L))

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelsScreen(
                    reels = sampleReels,
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleFollow = {},
                    onOpenComments = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("reel_playback_scrubber_reel-1").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_playback_progress_reel-1").assertIsDisplayed()
    }
}
