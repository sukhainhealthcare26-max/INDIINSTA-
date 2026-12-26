package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.firestore.FirestoreLiveService
import com.example.data.firestore.LiveBroadcastSummary
import com.example.data.firestore.LiveConnectionState
import com.example.data.firestore.LivePresenceUtils
import com.example.data.firestore.LiveViewerPresence
import com.example.data.model.LiveComment
import com.example.data.model.LiveGiftComboTracker
import com.example.data.model.LiveGiftEvent
import com.example.data.model.LiveReactionPalette
import com.example.data.model.LiveStream
import com.example.data.model.LiveTopGiftersCalculator
import com.example.data.model.LiveVirtualGift
import com.example.data.model.LiveVirtualGiftCatalog
import com.example.ui.components.LiveStreamStrip
import com.example.ui.screens.LiveBroadcastScreen
import com.example.ui.screens.LiveViewerScreen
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
class LiveStreamingRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun presenceUtils_deduplicatesAndFiltersStaleViewers() {
        val now = 100_000L
        val viewers = listOf(
            LiveViewerPresence(userId = "u1", username = "aarti", lastHeartbeatAtMillis = now - 5_000L),
            LiveViewerPresence(userId = "u1", username = "aarti", lastHeartbeatAtMillis = now - 2_000L),
            LiveViewerPresence(userId = "u2", username = "kabir", lastHeartbeatAtMillis = now - 20_000L),
            LiveViewerPresence(userId = "u3", username = "ghost", lastHeartbeatAtMillis = now - 60_000L),
            LiveViewerPresence(userId = "", username = "invalid", lastHeartbeatAtMillis = now)
        )

        val active = LivePresenceUtils.filterActiveViewers(viewers, nowMillis = now, staleThresholdMs = 35_000L)
        assertEquals(2, active.size)
        assertEquals(listOf("u1", "u2"), active.map { it.userId })
        assertEquals(2, LivePresenceUtils.computeActiveViewerCount(viewers, nowMillis = now))
        assertEquals("01:05", LivePresenceUtils.formatDuration(65L))
        assertEquals("1:02:03", LivePresenceUtils.formatDuration(3723L))
    }

    @Test
    fun firestoreLiveService_validatesStreamIds() {
        assertTrue(FirestoreLiveService.isValidId("live_abc123-XYZ"))
        assertFalse(FirestoreLiveService.isValidId(""))
        assertFalse(FirestoreLiveService.isValidId("bad/id"))
        assertFalse(FirestoreLiveService.isValidId("a".repeat(129)))
    }

    @Test
    fun liveStreamStrip_rendersGoLiveAndActiveStreams() {
        var goLiveClicks = 0
        var watchedId: String? = null
        val stream = LiveStream(
            id = "live_1",
            hostUsername = "meera.live",
            hostAvatarUrl = "",
            title = "Evening Q&A",
            isLive = true,
            viewerCount = 42
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                LiveStreamStrip(
                    activeStreams = listOf(stream),
                    onGoLiveClick = { goLiveClicks++ },
                    onWatchLiveClick = { watchedId = it.id }
                )
            }
        }

        composeTestRule.onNodeWithTag("go_live_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("live_stream_chip_live_1").assertIsDisplayed().performClick()
        assertEquals(1, goLiveClicks)
        assertEquals("live_1", watchedId)
    }

    @Test
    fun liveBroadcastScreen_preLiveRequiresSignInAndStartsWithTitle() {
        var startedTitle: String? = null
        composeTestRule.setContent {
            MyApplicationTheme {
                var signedIn by remember { mutableStateOf(false) }
                LiveBroadcastScreen(
                    activeStream = null,
                    comments = emptyList(),
                    viewers = emptyList(),
                    viewerCount = 0,
                    connectionState = LiveConnectionState.IDLE,
                    summary = null,
                    isCloudSignedIn = signedIn,
                    isMicMuted = false,
                    isCameraEnabled = true,
                    isFrontCamera = true,
                    errorMessage = null,
                    onStartPreview = {},
                    onAttachLocalRenderer = {},
                    onStartBroadcast = { startedTitle = it },
                    onEndBroadcast = {},
                    onSendComment = {},
                    onToggleMic = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onDismissError = {},
                    onClose = { signedIn = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("live_sign_in_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_go_live_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("live_close_button").performClick()

        composeTestRule.onNodeWithTag("live_title_input").performTextInput("Studio Session")
        composeTestRule.onNodeWithTag("live_go_live_button").assertIsEnabled().performClick()
        assertEquals("Studio Session", startedTitle)
    }

    @Test
    fun liveBroadcastScreen_studioControlsAndEndConfirmationFlow() {
        var ended = false
        var sentComment: String? = null
        var micToggled = false
        var cameraToggled = false
        var switched = false

        val active = LiveStream(
            id = "live_host_1",
            hostUsername = "ananya.creates",
            hostAvatarUrl = "",
            title = "Live Jam",
            isLive = true,
            viewerCount = 12,
            likesCount = 34
        )
        val comments = listOf(
            LiveComment(id = "c1", liveStreamId = "live_host_1", senderUsername = "rohit", text = "Audio sounds great!")
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                var showSummary by remember { mutableStateOf(false) }
                LiveBroadcastScreen(
                    activeStream = if (showSummary) null else active,
                    comments = comments,
                    viewers = listOf(
                        LiveViewerPresence(userId = "v1", username = "rohit", lastHeartbeatAtMillis = System.currentTimeMillis())
                    ),
                    viewerCount = 12,
                    connectionState = LiveConnectionState.LIVE,
                    summary = if (showSummary) {
                        LiveBroadcastSummary(
                            title = "Live Jam",
                            durationSeconds = 125L,
                            peakViewers = 18,
                            likesCount = 34,
                            commentsCount = 7
                        )
                    } else null,
                    isCloudSignedIn = true,
                    isMicMuted = false,
                    isCameraEnabled = true,
                    isFrontCamera = true,
                    errorMessage = null,
                    onStartPreview = {},
                    onAttachLocalRenderer = {},
                    onStartBroadcast = {},
                    onEndBroadcast = {
                        ended = true
                        showSummary = true
                    },
                    onSendComment = { sentComment = it },
                    onToggleMic = { micToggled = true },
                    onToggleCamera = { cameraToggled = true },
                    onSwitchCamera = { switched = true },
                    onDismissError = {},
                    onClose = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("live_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_viewer_count_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("12").assertIsDisplayed()
        composeTestRule.onNodeWithText("Audio sounds great!").assertIsDisplayed()

        composeTestRule.onNodeWithTag("live_toggle_mic_button").performClick()
        composeTestRule.onNodeWithTag("live_toggle_camera_button").performClick()
        composeTestRule.onNodeWithTag("live_switch_camera_button").performClick()
        assertTrue(micToggled)
        assertTrue(cameraToggled)
        assertTrue(switched)

        composeTestRule.onNodeWithTag("live_host_comment_input").performTextInput("Welcome everyone")
        composeTestRule.onNodeWithTag("live_host_send_comment_button").performClick()
        assertEquals("Welcome everyone", sentComment)

        composeTestRule.onNodeWithTag("live_end_button").performClick()
        composeTestRule.onNodeWithTag("live_end_confirm_button").assertIsDisplayed().performClick()
        assertTrue(ended)
        composeTestRule.onNodeWithTag("live_summary_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("02:05").assertIsDisplayed()
        composeTestRule.onNodeWithText("18").assertIsDisplayed()
    }

    @Test
    fun liveViewerScreen_displaysViewerCountCommentsAndReactions() {
        var sentComment: String? = null
        var hearts = 0
        var closed = false

        val stream = LiveStream(
            id = "live_watch_1",
            hostUsername = "ravi.photography",
            hostAvatarUrl = "",
            title = "Night Street Walk",
            isLive = true,
            viewerCount = 27,
            likesCount = 15
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                LiveViewerScreen(
                    stream = stream,
                    comments = listOf(
                        LiveComment(id = "lc1", liveStreamId = stream.id, senderUsername = "priya", text = "Amazing lighting!")
                    ),
                    viewers = listOf(
                        LiveViewerPresence(userId = "v1", username = "priya", lastHeartbeatAtMillis = System.currentTimeMillis())
                    ),
                    viewerCount = 27,
                    connectionState = LiveConnectionState.LIVE,
                    errorMessage = null,
                    onAttachRemoteRenderer = {},
                    onSendComment = { sentComment = it },
                    onSendHeart = { hearts++ },
                    onClose = { closed = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("live_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_viewer_count_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("27").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_connection_state_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("Amazing lighting!").assertIsDisplayed()

        composeTestRule.onNodeWithTag("live_viewer_comment_input").performTextInput("Hello from Mumbai")
        composeTestRule.onNodeWithTag("live_viewer_send_comment_button").performClick()
        assertEquals("Hello from Mumbai", sentComment)

        composeTestRule.onNodeWithTag("live_viewer_heart_button").performClick()
        assertEquals(1, hearts)

        composeTestRule.onNodeWithTag("live_viewer_close_button").performClick()
        assertTrue(closed)
    }

    @Test
    fun virtualGiftCatalog_validatesIdsAndCapsParticleBursts() {
        assertEquals(6, LiveVirtualGiftCatalog.items.size)
        assertTrue(LiveVirtualGiftCatalog.isValidGiftId("chai"))
        assertTrue(LiveVirtualGiftCatalog.isValidGiftId("diya"))
        assertFalse(LiveVirtualGiftCatalog.isValidGiftId("unknown_gift"))
        assertEquals("👑", LiveVirtualGiftCatalog.findById("crown")?.emoji)

        val initial = LiveReactionPalette.createBurst("❤️", count = 8, seedBase = 1)
        val more = LiveReactionPalette.createBurst("🔥", count = 10, seedBase = 2)
        val more2 = LiveReactionPalette.createBurst("👏", count = 10, seedBase = 3)
        val more3 = LiveReactionPalette.createBurst("⭐", count = 10, seedBase = 4)
        var list = LiveReactionPalette.appendWithCap(emptyList(), initial)
        list = LiveReactionPalette.appendWithCap(list, more)
        list = LiveReactionPalette.appendWithCap(list, more2)
        list = LiveReactionPalette.appendWithCap(list, more3)
        assertEquals(LiveReactionPalette.MAX_CONCURRENT_PARTICLES, list.size)
    }

    @Test
    fun liveViewerScreen_reactionPickerAndGiftSheetSendShoutout() {
        var pickedEmoji: String? = null
        var sentGift: LiveVirtualGift? = null
        var sentQty = 0
        var sentNote = ""
        var sentName = ""

        val stream = LiveStream(
            id = "live_gift_test",
            hostUsername = "dev.creator",
            hostAvatarUrl = "",
            title = "Evening Acoustic Set",
            isLive = true,
            viewerCount = 54,
            likesCount = 19
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                var banner by remember { mutableStateOf<LiveGiftEvent?>(null) }
                LiveViewerScreen(
                    stream = stream,
                    comments = emptyList(),
                    viewers = emptyList(),
                    viewerCount = 54,
                    connectionState = LiveConnectionState.LIVE,
                    errorMessage = null,
                    activeGiftBanner = banner,
                    onAttachRemoteRenderer = {},
                    onSendComment = {},
                    onSendHeart = {},
                    onSendEmojiReaction = { pickedEmoji = it },
                    onSendGift = { gift, qty, note, name ->
                        sentGift = gift
                        sentQty = qty
                        sentNote = note
                        sentName = name
                        banner = LiveGiftEvent(
                            id = "tip_1",
                            liveStreamId = stream.id,
                            senderUsername = "ananya",
                            giftId = gift.id,
                            giftEmoji = gift.emoji,
                            giftName = name,
                            coinValue = gift.coinCost * qty,
                            quantity = qty,
                            message = note,
                            isDemoShoutout = true
                        )
                    },
                    onClose = {}
                )
            }
        }

        // Quick reaction emoji picker flow
        composeTestRule.onNodeWithTag("live_reaction_picker_toggle").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("live_reaction_picker_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_quick_emoji_🔥").assertIsDisplayed().performClick()
        assertEquals("🔥", pickedEmoji)

        // Heart button spawns floating reaction overlay
        composeTestRule.onNodeWithTag("live_viewer_heart_button").performClick()
        composeTestRule.onNodeWithTag("live_floating_reactions_overlay").assertIsDisplayed()

        // Open virtual tipping sheet, verify disabled-payment notice, pick Diya x2 with note
        composeTestRule.onNodeWithTag("live_gift_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("live_gift_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_gift_preview_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_gift_item_diya").performClick()
        composeTestRule.onNodeWithTag("live_gift_qty_2").performClick()
        composeTestRule.onNodeWithTag("live_gift_note_input").performTextInput("Keep shining!")
        composeTestRule.onNodeWithTag("live_send_gift_button").performClick()

        assertEquals("diya", sentGift?.id)
        assertEquals(2, sentQty)
        assertEquals("Keep shining!", sentNote)
        assertEquals("Diya", sentName)
        composeTestRule.onNodeWithTag("live_gift_banner").assertIsDisplayed()
    }

    @Test
    fun liveBroadcastScreen_displaysIncomingGiftBanner() {
        val stream = LiveStream(
            id = "live_host_gift",
            hostUsername = "ananya.creates",
            hostAvatarUrl = "",
            title = "Live Painting",
            isLive = true,
            viewerCount = 9,
            likesCount = 14
        )
        val banner = LiveGiftEvent(
            id = "tip_live_1",
            liveStreamId = stream.id,
            senderUsername = "rohit",
            giftId = "chai",
            giftEmoji = "☕",
            giftName = "Chai",
            coinValue = 10,
            quantity = 1,
            message = "Great session!",
            isDemoShoutout = true
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                LiveBroadcastScreen(
                    activeStream = stream,
                    comments = emptyList(),
                    viewers = emptyList(),
                    viewerCount = 9,
                    connectionState = LiveConnectionState.LIVE,
                    summary = null,
                    isCloudSignedIn = true,
                    isMicMuted = false,
                    isCameraEnabled = true,
                    isFrontCamera = true,
                    errorMessage = null,
                    activeGiftBanner = banner,
                    onStartPreview = {},
                    onAttachLocalRenderer = {},
                    onStartBroadcast = {},
                    onEndBroadcast = {},
                    onSendComment = {},
                    onToggleMic = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onDismissError = {},
                    onClose = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("live_gift_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("\"Great session!\"").assertIsDisplayed()
    }

    @Test
    fun giftComboTracker_andTopGiftersCalculator_workAccurately() {
        val tracker = LiveGiftComboTracker(windowMillis = 6_000L)
        assertEquals(1, tracker.recordGift("u1", "chai", nowMillis = 1_000L))
        assertEquals(2, tracker.recordGift("u1", "chai", nowMillis = 4_000L))
        assertEquals(3, tracker.recordGift("u1", "chai", nowMillis = 9_500L))
        // Different gift resets streak
        assertEquals(1, tracker.recordGift("u1", "diya", nowMillis = 10_000L))
        // Expired window resets streak
        assertEquals(1, tracker.recordGift("u1", "diya", nowMillis = 17_000L))
        // Independent viewer streak
        assertEquals(1, tracker.recordGift("u2", "diya", nowMillis = 17_500L))

        val events = listOf(
            LiveGiftEvent(id = "g1", liveStreamId = "l1", senderId = "u1", senderUsername = "aarti", giftId = "chai", giftEmoji = "☕", giftName = "Chai", coinValue = 20, quantity = 2, createdAt = 1L),
            LiveGiftEvent(id = "g2", liveStreamId = "l1", senderId = "u2", senderUsername = "kabir", giftId = "lotus", giftEmoji = "🪷", giftName = "Lotus", coinValue = 250, quantity = 1, createdAt = 2L),
            LiveGiftEvent(id = "g3", liveStreamId = "l1", senderId = "u1", senderUsername = "aarti", giftId = "diya", giftEmoji = "🪔", giftName = "Diya", coinValue = 100, quantity = 2, createdAt = 3L)
        )
        val ranked = LiveTopGiftersCalculator.computeTopGifters(events)
        assertEquals(2, ranked.size)
        assertEquals("kabir", ranked[0].username)
        assertEquals(1, ranked[0].rank)
        assertEquals(250, ranked[0].totalCoins)
        assertEquals("aarti", ranked[1].username)
        assertEquals(2, ranked[1].rank)
        assertEquals(120, ranked[1].totalCoins)
        assertEquals(4, ranked[1].totalGifts)
        assertEquals("🪔", ranked[1].topGiftEmoji)
        assertTrue(LiveTopGiftersCalculator.computeTopGifters(emptyList()).isEmpty())
    }

    @Test
    fun liveBroadcastScreen_moderationSheetPinMuteDeleteAndBlockFlow() {
        var pinnedId: String? = null
        var unpinned = false
        var deletedId: String? = null
        var mutedUid: String? = null
        var blockedUid: String? = null

        val comment = LiveComment(
            id = "c_mod_1",
            liveStreamId = "live_mod_1",
            senderId = "viewer_42",
            senderUsername = "troll_user",
            text = "Check this link"
        )
        val stream = LiveStream(
            id = "live_mod_1",
            hostUserId = "host_1",
            hostUsername = "ananya.creates",
            hostAvatarUrl = "",
            title = "Q&A Session",
            isLive = true,
            viewerCount = 11,
            likesCount = 20,
            pinnedCommentId = "c_mod_1",
            pinnedCommentAuthor = "troll_user",
            pinnedCommentText = "Check this link"
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                LiveBroadcastScreen(
                    activeStream = stream,
                    comments = listOf(comment),
                    viewers = listOf(
                        LiveViewerPresence(userId = "viewer_42", username = "troll_user", lastHeartbeatAtMillis = System.currentTimeMillis())
                    ),
                    viewerCount = 11,
                    connectionState = LiveConnectionState.LIVE,
                    summary = null,
                    isCloudSignedIn = true,
                    isMicMuted = false,
                    isCameraEnabled = true,
                    isFrontCamera = true,
                    errorMessage = null,
                    gifts = listOf(
                        LiveGiftEvent(id = "t1", liveStreamId = "live_mod_1", senderId = "v2", senderUsername = "maya", giftId = "crown", giftEmoji = "👑", giftName = "Crown", coinValue = 500, quantity = 1)
                    ),
                    onStartPreview = {},
                    onAttachLocalRenderer = {},
                    onStartBroadcast = {},
                    onEndBroadcast = {},
                    onSendComment = {},
                    onToggleMic = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onDismissError = {},
                    onClose = {},
                    onPinComment = { pinnedId = it.id },
                    onUnpinComment = { unpinned = true },
                    onDeleteComment = { deletedId = it },
                    onToggleMuteViewer = { uid, _ -> mutedUid = uid },
                    onBlockViewer = { uid, _ -> blockedUid = uid }
                )
            }
        }

        // Pinned comment banner shown and unpinnable
        composeTestRule.onNodeWithTag("live_pinned_comment_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_unpin_comment_button").performClick()
        assertTrue(unpinned)

        // Open comment moderation sheet -> mute
        composeTestRule.onNodeWithTag("live_comment_item_c_mod_1").performClick()
        composeTestRule.onNodeWithTag("live_moderation_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_mod_mute_button").performClick()
        assertEquals("viewer_42", mutedUid)

        // Re-open -> delete
        composeTestRule.onNodeWithTag("live_comment_item_c_mod_1").performClick()
        composeTestRule.onNodeWithTag("live_mod_delete_button").performClick()
        assertEquals("c_mod_1", deletedId)

        // Re-open -> block with confirmation
        composeTestRule.onNodeWithTag("live_comment_item_c_mod_1").performClick()
        composeTestRule.onNodeWithTag("live_mod_block_button").performClick()
        composeTestRule.onNodeWithTag("live_mod_block_confirm_button").assertIsDisplayed().performClick()
        assertEquals("viewer_42", blockedUid)

        // Top gifters leaderboard opens and shows #1 supporter
        composeTestRule.onNodeWithTag("live_top_gifters_button").performClick()
        composeTestRule.onNodeWithTag("live_top_gifters_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_top_gifter_row_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("@maya").assertIsDisplayed()
        assertEquals(null, pinnedId)
    }

    @Test
    fun liveViewerScreen_showsMutedBannerComboBadgeAndTopGifters() {
        val stream = LiveStream(
            id = "live_v_extra",
            hostUsername = "ravi.live",
            hostAvatarUrl = "",
            title = "City Ride",
            isLive = true,
            viewerCount = 31,
            likesCount = 12,
            pinnedCommentId = "pin_1",
            pinnedCommentAuthor = "ravi.live",
            pinnedCommentText = "Drop your city below!"
        )
        val gifts = listOf(
            LiveGiftEvent(
                id = "tg1",
                liveStreamId = stream.id,
                senderId = "s1",
                senderUsername = "meera",
                giftId = "diya",
                giftEmoji = "🪔",
                giftName = "Diya",
                coinValue = 150,
                quantity = 3,
                comboCount = 3
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                LiveViewerScreen(
                    stream = stream,
                    comments = emptyList(),
                    viewers = emptyList(),
                    viewerCount = 31,
                    connectionState = LiveConnectionState.LIVE,
                    errorMessage = null,
                    activeGiftBanner = gifts.first(),
                    gifts = gifts,
                    isCurrentUserMuted = true,
                    onAttachRemoteRenderer = {},
                    onSendComment = {},
                    onSendHeart = {},
                    onClose = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("live_pinned_comment_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Drop your city below!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_gift_combo_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("×3 COMBO!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_viewer_muted_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_viewer_comment_input").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("live_viewer_send_comment_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("live_top_gifters_button").performClick()
        composeTestRule.onNodeWithTag("live_top_gifters_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_top_gifter_row_1").assertIsDisplayed()
    }
}
