package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.data.model.Post
import com.example.data.model.UserProfile
import com.example.data.repository.InstagramRepository
import com.example.ui.screens.EditProfileSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ProfileSyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ProfileFirestoreRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun repository_syncCloudUserProfileUpdatesFieldsAndPreservesHighlights() {
        val repo = InstagramRepository(database = null)
        val initialHighlights = repo.userProfile.value.highlights

        repo.syncCloudUserProfile(
            username = "cloud_creator",
            displayName = "Aria Cloud",
            avatarUrl = "https://example.com/avatar.jpg",
            bio = "Synced directly from Firestore",
            followersCount = 2450,
            followingCount = 185,
            postsCount = 12
        )

        val updated = repo.userProfile.value
        assertEquals("cloud_creator", updated.username)
        assertEquals("Aria Cloud", updated.displayName)
        assertEquals("https://example.com/avatar.jpg", updated.avatarUrl)
        assertEquals("Synced directly from Firestore", updated.bio)
        assertEquals(2450, updated.followersCount)
        assertEquals(185, updated.followingCount)
        assertEquals(12, updated.postsCount)
        assertEquals(initialHighlights, updated.highlights)
    }

    @Test
    fun profileScreen_displaysFirestoreUserDataAndPostedPhotosGrid() {
        val cloudProfile = UserProfile(
            username = "aria_studio",
            displayName = "Aria Vance",
            avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=300",
            bio = "Architectural lens • Synced via Firestore",
            followersCount = 1840,
            followingCount = 312,
            postsCount = 3
        )
        val firestorePosts = listOf(
            Post(
                id = "fs_post_1",
                authorName = "aria_studio",
                authorAvatarUrl = cloudProfile.avatarUrl,
                imageUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=600",
                likesCount = 42,
                caption = "Sunset coast shot"
            ),
            Post(
                id = "fs_post_2",
                authorName = "aria_studio",
                authorAvatarUrl = cloudProfile.avatarUrl,
                imageUrl = "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?w=600",
                likesCount = 19,
                caption = "Alpine ridge"
            ),
            Post(
                id = "fs_post_3",
                authorName = "aria_studio",
                authorAvatarUrl = cloudProfile.avatarUrl,
                imageUrl = "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?w=600",
                likesCount = 67,
                caption = "Morning espresso"
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                ProfileScreen(
                    userProfile = cloudProfile,
                    allPosts = emptyList(),
                    savedPosts = emptyList(),
                    firestoreUserPosts = firestorePosts,
                    profileSyncState = ProfileSyncState.Synced,
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_header_handle").assertTextContains("@aria_studio")
        composeTestRule.onNodeWithTag("profile_header_display_name").assertTextContains("Aria Vance")
        composeTestRule.onNodeWithTag("profile_header_bio").assertTextContains("Architectural lens • Synced via Firestore")
        composeTestRule.onNodeWithTag("profile_header_posts_count").assertTextContains("3")
        composeTestRule.onNodeWithTag("profile_header_followers_count").assertTextContains("1,840")
        composeTestRule.onNodeWithTag("profile_header_following_count", useUnmergedTree = true).assertTextContains("312")
        composeTestRule.onNodeWithTag("profile_firestore_synced_badge").assertIsDisplayed()

        // Verify all 3 Firestore-fetched photos render in the 3-column grid
        composeTestRule.onNodeWithTag("profile_post_grid_item_fs_post_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_post_grid_item_fs_post_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_post_grid_item_fs_post_3").assertIsDisplayed()

        // Tapping a Firestore post tile opens the Post Detail dialog
        composeTestRule.onNodeWithTag("profile_post_grid_item_fs_post_1").performClick()
        composeTestRule.onNodeWithTag("profile_post_detail_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sunset coast shot", substring = true).assertIsDisplayed()
    }

    @Test
    fun profileScreen_showsGoogleSignInCardWhenAuthRequiredAndRetryOnError() {
        var retried = false
        var syncState by androidx.compose.runtime.mutableStateOf<ProfileSyncState>(ProfileSyncState.AuthRequired)

        composeTestRule.setContent {
            MyApplicationTheme {
                ProfileScreen(
                    userProfile = UserProfile(
                        username = "your_username",
                        displayName = "Creative Explorer",
                        avatarUrl = "https://i.pravatar.cc/150?img=1",
                        bio = "Bio",
                        followersCount = 100,
                        followingCount = 50,
                        postsCount = 0
                    ),
                    allPosts = emptyList(),
                    savedPosts = emptyList(),
                    profileSyncState = syncState,
                    onRefreshProfile = { retried = true },
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_google_signin_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_google_signin_button").assertIsDisplayed()

        syncState = ProfileSyncState.Error("Firestore connection timed out")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_firestore_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_firestore_retry_button").performClick()
        assertTrue(retried)
    }

    @Test
    fun profileScreen_showsMonogramAndBioPromptWhenBlankAndOpensAvatarPreview() {
        var editProfileOpened = false

        composeTestRule.setContent {
            MyApplicationTheme {
                ProfileScreen(
                    userProfile = UserProfile(
                        username = "maya_lens",
                        displayName = "Maya Chen",
                        avatarUrl = "",
                        bio = "",
                        followersCount = 120,
                        followingCount = 80,
                        postsCount = 0
                    ),
                    allPosts = emptyList(),
                    savedPosts = emptyList(),
                    profileSyncState = ProfileSyncState.Synced,
                    onEditProfileClick = { editProfileOpened = true },
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {}
                )
            }
        }

        // Blank avatar shows monogram fallback inside profile_header_avatar
        composeTestRule.onNodeWithTag("profile_header_avatar", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("M", useUnmergedTree = true).assertIsDisplayed()

        // Blank bio shows actionable prompt
        composeTestRule.onNodeWithTag("profile_header_bio").assertTextContains("Add a bio to tell people about yourself")

        // Clicking avatar opens enlarged preview dialog with Edit Photo CTA
        composeTestRule.onNodeWithTag("profile_header_avatar").performClick()
        composeTestRule.onNodeWithTag("profile_avatar_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_avatar_preview_edit_button").performClick()
        assertTrue(editProfileOpened)
    }

    @Test
    fun profileScreen_showsLoadingGridThenEmptyCtaAndDetailCloseButton() {
        var createPostClicked = false
        var syncState by mutableStateOf<ProfileSyncState>(ProfileSyncState.Syncing)
        var posts by mutableStateOf<List<Post>>(emptyList())

        composeTestRule.setContent {
            MyApplicationTheme {
                ProfileScreen(
                    userProfile = UserProfile(
                        username = "aria_studio",
                        displayName = "Aria Vance",
                        avatarUrl = "",
                        bio = "Studio creator",
                        followersCount = 50,
                        followingCount = 25,
                        postsCount = 0
                    ),
                    allPosts = emptyList(),
                    savedPosts = emptyList(),
                    firestoreUserPosts = posts,
                    profileSyncState = syncState,
                    isLoadingPosts = syncState is ProfileSyncState.Syncing,
                    onCreatePost = { createPostClicked = true },
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {}
                )
            }
        }

        // Loading skeleton grid shown while Firestore fetch is in progress
        composeTestRule.onNodeWithTag("profile_posts_loading_grid").assertIsDisplayed()

        // Transition to synced empty state with Share CTA
        syncState = ProfileSyncState.Synced
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_posts_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_empty_share_photo_button").performClick()
        assertTrue(createPostClicked)

        // Populate a posted photo from Firestore and verify detail dialog opens & closes
        posts = listOf(
            Post(
                id = "fs_photo_99",
                authorName = "aria_studio",
                authorAvatarUrl = "",
                imageUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=600",
                likesCount = 12,
                caption = "Ocean horizon"
            )
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_post_grid_item_fs_photo_99").performClick()
        composeTestRule.onNodeWithTag("profile_post_detail_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_post_detail_close_button").performClick()
        composeTestRule.onNodeWithTag("profile_post_detail_dialog").assertDoesNotExist()
    }

    @Test
    fun editProfileSheet_savesUpdatedNameBioAndAvatar() {
        var savedName = ""
        var savedBio = ""
        var savedAvatar = ""

        val repo = InstagramRepository(database = null)
        repo.updateProfile("Nora Sky", "Film & daylight", "https://example.com/nora.jpg")
        assertEquals("Nora Sky", repo.userProfile.value.displayName)
        assertEquals("Film & daylight", repo.userProfile.value.bio)
        assertEquals("https://example.com/nora.jpg", repo.userProfile.value.avatarUrl)

        composeTestRule.setContent {
            MyApplicationTheme {
                EditProfileSheet(
                    userProfile = UserProfile(
                        username = "nora_sky",
                        displayName = "Nora",
                        avatarUrl = "https://example.com/nora.jpg",
                        bio = "Old bio"
                    ),
                    onDismiss = {},
                    onSaveProfile = { _, _ -> },
                    onSaveProfileWithAvatar = { name, bio, avatar ->
                        savedName = name
                        savedBio = bio
                        savedAvatar = avatar
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("edit_profile_name_input").performTextReplacement("Nora Updated")
        composeTestRule.onNodeWithTag("edit_profile_bio_input").performTextReplacement("Synced bio from profile")
        composeTestRule.onNodeWithTag("edit_profile_primary_save_button").performClick()

        assertEquals("Nora Updated", savedName)
        assertEquals("Synced bio from profile", savedBio)
        assertEquals("https://example.com/nora.jpg", savedAvatar)
    }
}
