package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.room.Room
import coil.size.Size
import com.example.data.local.AppDatabase
import com.example.data.local.HighlightEntity
import com.example.data.local.SavedPostEntity
import com.example.data.firestore.BlockedUserRecord
import com.example.data.firestore.FcmTokenRegistration
import com.example.data.firestore.FirestoreBlockService
import com.example.data.firestore.FirestoreCommentService
import com.example.data.firestore.FirestoreDirectMessageService
import com.example.data.firestore.FirestoreNotification
import com.example.data.firestore.FirestoreNotificationService
import com.example.data.firestore.FirestorePostComment
import com.example.data.firestore.FirestoreStory
import com.example.data.firestore.FirestoreStoryService
import com.example.data.firestore.FirestoreUser
import com.example.data.firestore.FirestoreUserPost
import com.example.data.firestore.FirestoreUserService
import com.example.data.firestore.FollowingRecord
import com.example.data.model.ActivityItem
import com.example.data.model.ActivityType
import com.example.data.model.ArchivedStory
import com.example.data.model.Comment
import com.example.data.model.DirectMessage
import com.example.data.model.Story
import com.example.data.model.StoryHighlight
import com.example.filters.CoilPhotoFilterTransformation
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import android.app.NotificationManager
import com.example.data.manager.TimeSpentTracker
import com.example.data.recommendation.RecommendationEngine
import com.example.data.repository.InstagramRepository
import com.example.notification.NotificationHelper
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.NavigationTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runCatching {
            AppDatabase.getInstance(context).clearAllTables()
        }
    }

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("InstaIndi", appName)
    }

    @Test
    fun `test toggle like on post`() = runBlocking {
        val repository = InstagramRepository()
        val initialPosts = repository.posts.first()
        val firstPost = initialPosts.first()
        val initialLikes = firstPost.likesCount

        repository.toggleLike(firstPost.id)
        val updatedPostLiked = repository.posts.first().first { it.id == firstPost.id }
        assertTrue(updatedPostLiked.isLiked)
        assertEquals(initialLikes + 1, updatedPostLiked.likesCount)

        repository.toggleLike(firstPost.id)
        val updatedPostUnliked = repository.posts.first().first { it.id == firstPost.id }
        assertFalse(updatedPostUnliked.isLiked)
        assertEquals(initialLikes, updatedPostUnliked.likesCount)
    }

    @Test
    fun `test add comment to post`() = runBlocking {
        val repository = InstagramRepository()
        val initialPosts = repository.posts.first()
        val firstPost = initialPosts.first()
        val commentCountBefore = firstPost.comments.size

        repository.addComment(firstPost.id, "Stunning picture!")
        val updatedPost = repository.posts.first().first { it.id == firstPost.id }
        assertEquals(commentCountBefore + 1, updatedPost.comments.size)
        assertEquals("Stunning picture!", updatedPost.comments.last().text)
    }

    @Test
    fun `test add new post`() = runBlocking {
        val repository = InstagramRepository()
        val countBefore = repository.posts.first().size

        repository.addPost(
            imageUrl = "https://example.com/sunset.jpg",
            caption = "Magical golden hour ✨",
            location = "Santorini"
        )

        val updatedPosts = repository.posts.first()
        assertEquals(countBefore + 1, updatedPosts.size)
        val newestPost = updatedPosts.first()
        assertEquals("Magical golden hour ✨", newestPost.caption)
        assertEquals("Santorini", newestPost.location)
    }

    @Test
    fun `test viewModel navigation and story state`() {
        val viewModel = InstagramViewModel()
        assertEquals(NavigationTab.HOME, viewModel.currentTab.value)

        viewModel.selectTab(NavigationTab.SEARCH)
        assertEquals(NavigationTab.SEARCH, viewModel.currentTab.value)

        val story = viewModel.stories.value.first()
        viewModel.openStory(story)
        assertEquals(story.id, viewModel.selectedStory.value?.id)

        viewModel.closeStory()
        assertEquals(null, viewModel.selectedStory.value)

        viewModel.selectTab(NavigationTab.REELS)
        assertEquals(NavigationTab.REELS, viewModel.currentTab.value)
    }

    @Test
    fun `test reels repository actions`() = runBlocking {
        val repository = InstagramRepository()
        val initialReels = repository.reels.first()
        assertTrue(initialReels.isNotEmpty())

        val firstReel = initialReels.first()
        val initialLikes = firstReel.likesCount

        repository.toggleReelLike(firstReel.id)
        val likedReel = repository.reels.first().first { it.id == firstReel.id }
        assertTrue(likedReel.isLiked)
        assertEquals(initialLikes + 1, likedReel.likesCount)

        val followingBefore = firstReel.isFollowing
        repository.toggleReelFollow(firstReel.id)
        val toggledFollowReel = repository.reels.first().first { it.id == firstReel.id }
        assertEquals(!followingBefore, toggledFollowReel.isFollowing)

        val commentsCountBefore = firstReel.commentsCount
        repository.addReelComment(firstReel.id, "Incredible reel! 🔥")
        val commentedReel = repository.reels.first().first { it.id == firstReel.id }
        assertEquals(commentsCountBefore + 1, commentedReel.commentsCount)
        assertEquals("Incredible reel! 🔥", commentedReel.comments.last().text)
    }

    @Test
    fun `test direct message sending and conversations`() = runBlocking {
        val repository = InstagramRepository()
        val initialConversations = repository.conversations.first()
        assertTrue(initialConversations.isNotEmpty())

        val firstConv = initialConversations.first()
        val messagesCountBefore = firstConv.messages.size

        repository.sendMessage(firstConv.id, "Hello from test!")
        val updatedConv = repository.conversations.first().first { it.id == firstConv.id }
        assertEquals(messagesCountBefore + 1, updatedConv.messages.size)
        assertEquals("Hello from test!", updatedConv.lastMessage)
        assertEquals("Hello from test!", updatedConv.messages.last().text)
        assertTrue(updatedConv.messages.last().isMe)
    }

    @Test
    fun `test room database persistence for liked posts and private messages`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            // Test LikedPostDao
            val likedDao = db.likedPostDao()
            likedDao.insertLikedPost(com.example.data.local.LikedPostEntity("post-1"))
            assertTrue(likedDao.isPostLiked("post-1"))
            assertEquals(listOf("post-1"), likedDao.getLikedPostIds().first())

            likedDao.deleteLikedPost("post-1")
            assertFalse(likedDao.isPostLiked("post-1"))
            assertTrue(likedDao.getLikedPostIds().first().isEmpty())

            // Test MessageDao
            val messageDao = db.messageDao()
            val msgEntity = com.example.data.local.MessageEntity(
                id = "test-msg-1",
                conversationId = "conv-sarah",
                senderUsername = "user",
                text = "Hey Sarah!",
                timestamp = System.currentTimeMillis(),
                timeFormatted = "Just now",
                isMe = true
            )
            messageDao.insertMessage(msgEntity)

            val convMessages = messageDao.getMessagesForConversation("conv-sarah").first()
            assertEquals(1, convMessages.size)
            assertEquals("Hey Sarah!", convMessages.first().text)
            assertEquals("user", convMessages.first().senderUsername)
            assertTrue(convMessages.first().isMe)
        } finally {
            db.close()
        }
    }

    @Test
    fun `test feed refresh action`() = runBlocking {
        val repository = InstagramRepository()
        repository.addPost(imageUrl = "https://example.com/test.jpg", caption = "Testing refresh")
        val postsBefore = repository.posts.first()
        assertEquals("Just now", postsBefore.first().timeAgo)

        repository.refreshFeed()
        val postsAfter = repository.posts.first()
        assertEquals("1m ago", postsAfter.first().timeAgo)
    }

    @Test
    fun `test update user profile in repository and view model`() = runBlocking {
        val repository = InstagramRepository()
        repository.updateProfile(
            displayName = "Alex Voyager",
            bio = "Minimalist adventurer & photographer 📷✨"
        )

        val updatedProfile = repository.userProfile.first()
        assertEquals("Alex Voyager", updatedProfile.displayName)
        assertEquals("Minimalist adventurer & photographer 📷✨", updatedProfile.bio)

        val viewModel = InstagramViewModel(repository)
        viewModel.openEditProfile()
        assertTrue(viewModel.isEditProfileOpen.value)

        viewModel.saveProfile("Alex Nomad", "Living life on the road 🚐")
        assertFalse(viewModel.isEditProfileOpen.value)
        assertEquals("Alex Nomad", viewModel.userProfile.value.displayName)
        assertEquals("Living life on the road 🚐", viewModel.userProfile.value.bio)
    }

    @Test
    fun `test room database user profile persistence`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val profileDao = db.userProfileDao()
            profileDao.saveUserProfile(
                com.example.data.local.UserProfileEntity(
                    username = "your_username",
                    displayName = "Test Creator",
                    bio = "Building awesome Android apps with Compose 🚀"
                )
            )

            val loaded = profileDao.getUserProfile("your_username").first()
            assertNotNull(loaded)
            assertEquals("Test Creator", loaded?.displayName)
            assertEquals("Building awesome Android apps with Compose 🚀", loaded?.bio)
        } finally {
            db.close()
        }
    }

    @Test
    fun `test category tag filtering for Nature, Fashion, Travel, and Food`() = runBlocking {
        val repository = InstagramRepository()
        val allPosts = repository.posts.first()

        // Nature tag test
        val naturePosts = allPosts.filter {
            val text = "${it.caption} ${it.location.orEmpty()}".lowercase()
            listOf("nature", "mountain", "lake").any { kw -> text.contains(kw) }
        }
        assertTrue("Nature posts should not be empty", naturePosts.isNotEmpty())

        // Fashion tag test
        val fashionPosts = allPosts.filter {
            val text = "${it.caption} ${it.location.orEmpty()}".lowercase()
            listOf("fashion", "style", "design").any { kw -> text.contains(kw) }
        }
        assertTrue("Fashion posts should not be empty", fashionPosts.isNotEmpty())

        // Travel tag test
        val travelPosts = allPosts.filter {
            val text = "${it.caption} ${it.location.orEmpty()}".lowercase()
            listOf("travel", "dolomites", "yosemite").any { kw -> text.contains(kw) }
        }
        assertTrue("Travel posts should not be empty", travelPosts.isNotEmpty())

        // Food tag test
        val foodPosts = allPosts.filter {
            val text = "${it.caption} ${it.location.orEmpty()}".lowercase()
            listOf("food", "focaccia", "culinary").any { kw -> text.contains(kw) }
        }
        assertTrue("Food posts should not be empty", foodPosts.isNotEmpty())
    }

    @Test
    fun `test dynamic theme switcher toggle`() {
        val viewModel = InstagramViewModel()
        assertFalse(viewModel.isDarkTheme.value)

        viewModel.toggleTheme()
        assertTrue(viewModel.isDarkTheme.value)

        viewModel.toggleTheme()
        assertFalse(viewModel.isDarkTheme.value)

        viewModel.setDarkTheme(true)
        assertTrue(viewModel.isDarkTheme.value)
    }

    @Test
    fun `test story viewer opening and marking as seen`() = runBlocking {
        val repository = InstagramRepository()
        val viewModel = InstagramViewModel(repository)

        val story = viewModel.stories.value.first()
        viewModel.openStory(story)
        assertEquals(story.id, viewModel.selectedStory.value?.id)

        viewModel.markStorySeen(story.id)
        val seenStory = viewModel.stories.value.first { it.id == story.id }
        assertTrue(seenStory.isSeen)

        viewModel.closeStory()
        assertEquals(null, viewModel.selectedStory.value)
    }

    @Test
    fun `test report post reasons and flow`() {
        val reasons = listOf(
            "It's spam",
            "Inappropriate behavior or content",
            "Hate speech or symbols",
            "Harassment or bullying",
            "Violence or dangerous content",
            "Scam or fraud",
            "False information",
            "I just don't like it"
        )
        assertTrue(reasons.contains("It's spam"))
        assertTrue(reasons.contains("Inappropriate behavior or content"))
        assertTrue(reasons.size >= 8)
    }

    @Test
    fun `test room database version 2 schema initialization`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.AppDatabase.getInstance(context)
        assertNotNull(db.likedPostDao())
        assertNotNull(db.messageDao())
        assertNotNull(db.userProfileDao())
    }

    @Test
    fun `test active mention query detection and text insertion`() {
        assertEquals("", com.example.ui.components.getActiveMentionQuery("Hello @"))
        assertEquals("sar", com.example.ui.components.getActiveMentionQuery("Hey @sar"))
        assertNull(com.example.ui.components.getActiveMentionQuery("Hello @sarah welcome"))
        assertNull(com.example.ui.components.getActiveMentionQuery("email@domain.com"))

        val inserted = com.example.ui.components.insertMentionIntoText("Hey @sa", "sarah")
        assertEquals("Hey @sarah ", inserted)

        val formatted = com.example.ui.components.formatMentionedText("Amazing picture @alex and @sarah!")
        assertEquals("Amazing picture @alex and @sarah!", formatted.text)
        assertTrue(formatted.spanStyles.isNotEmpty())
    }

    @Test
    fun `test story archive and reshare mechanisms`() = runBlocking {
        val repository = InstagramRepository()
        val viewModel = InstagramViewModel(repository)

        val initialArchive = viewModel.archivedStories.value
        assertTrue("Archive should have initial preserved stories", initialArchive.isNotEmpty())

        val testStory = com.example.data.model.Story(
            id = "test-expired-story",
            username = "Your Story",
            avatarUrl = "https://example.com/avatar.jpg",
            storyImageUrl = "https://example.com/expired.jpg",
            storyCaption = "Memories in the mountains",
            timeAgo = "24h"
        )
        viewModel.archiveStory(testStory)
        val afterArchive = viewModel.archivedStories.value
        assertEquals("https://example.com/expired.jpg", afterArchive.first().imageUrl)
        assertEquals("Memories in the mountains", afterArchive.first().caption)

        // Test re-share archived story to active story tray
        val archivedToReshare = afterArchive.first()
        viewModel.reshareArchivedStory(archivedToReshare)
        val activeStories = viewModel.stories.value
        assertEquals("https://example.com/expired.jpg", activeStories.first().storyImageUrl)
        assertTrue(activeStories.first().isOwnStory)

        // Test share archived story as post
        val postsCountBefore = viewModel.posts.value.size
        viewModel.shareArchivedStoryAsPost(archivedToReshare, "Throwback to mountain hike!")
        val postsAfter = viewModel.posts.value
        assertEquals(postsCountBefore + 1, postsAfter.size)
        assertEquals("https://example.com/expired.jpg", postsAfter.first().imageUrl)
        assertEquals("Throwback to mountain hike!", postsAfter.first().caption)
    }

    @Test
    fun `test viewModel direct messaging flow`() = runBlocking {
        val repository = InstagramRepository()
        val viewModel = InstagramViewModel(repository)

        // Open messages
        assertFalse(viewModel.isMessagesOpen.value)
        viewModel.openMessages()
        assertTrue(viewModel.isMessagesOpen.value)

        val conv = viewModel.conversations.value.first()
        viewModel.openChat(conv)
        assertEquals(conv.id, viewModel.activeConversation.value?.id)

        val countBefore = viewModel.activeConversation.value?.messages?.size ?: 0
        viewModel.sendDirectMessage(conv.id, "Testing DM from ViewModel!")
        val updatedConv = viewModel.activeConversation.value
        assertEquals(countBefore + 1, updatedConv?.messages?.size)
        assertEquals("Testing DM from ViewModel!", updatedConv?.messages?.last()?.text)

        viewModel.closeChat()
        assertNull(viewModel.activeConversation.value)

        viewModel.closeMessages()
        assertFalse(viewModel.isMessagesOpen.value)
    }

    @Test
    fun `test create post with device gallery content uri`() = runBlocking {
        val repository = InstagramRepository()
        val viewModel = InstagramViewModel(repository)

        val galleryUri = "content://media/external/images/media/98765"
        val postsBefore = viewModel.posts.value.size

        viewModel.addPost(
            imageUrl = galleryUri,
            caption = "Shot on my phone gallery 📱✨",
            location = "Device Photos"
        )

        val postsAfter = viewModel.posts.value
        assertEquals(postsBefore + 1, postsAfter.size)
        val createdPost = postsAfter.first()
        assertEquals(galleryUri, createdPost.imageUrl)
        assertEquals("Shot on my phone gallery 📱✨", createdPost.caption)
        assertEquals("Device Photos", createdPost.location)
    }

    @Test
    fun `test block user prevents interacting with user content and unblock restores it`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val targetUser = "alex"
        // Initially, alex's posts and reels are visible
        assertTrue(viewModel.posts.value.any { it.authorName == targetUser })
        assertTrue(viewModel.reels.value.any { it.authorUsername == targetUser })
        assertTrue(viewModel.activities.value.any { it.username == targetUser })

        // Block alex
        viewModel.blockUser(targetUser)
        assertTrue(viewModel.isUserBlocked(targetUser))
        assertTrue(viewModel.blockedUsernames.value.contains(targetUser))

        // Ensure alex's content is completely filtered out from interaction
        assertFalse(viewModel.posts.value.any { it.authorName == targetUser })
        assertFalse(viewModel.reels.value.any { it.authorUsername == targetUser })
        assertFalse(viewModel.activities.value.any { it.username == targetUser })
        // Also verify any comments from alex on remaining posts are filtered
        viewModel.posts.value.forEach { post ->
            assertFalse(post.comments.any { it.authorName == targetUser })
        }

        // Unblock alex
        viewModel.unblockUser(targetUser)
        assertFalse(viewModel.isUserBlocked(targetUser))
        assertFalse(viewModel.blockedUsernames.value.contains(targetUser))

        // Content is restored
        assertTrue(viewModel.posts.value.any { it.authorName == targetUser })
        assertTrue(viewModel.reels.value.any { it.authorUsername == targetUser })
    }

    @Test
    fun `test Room database message entity schema has readStatus and supports read receipts`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.AppDatabase.getInstance(context)

        val msg = com.example.data.local.MessageEntity(
            id = "test-msg-receipt-1",
            conversationId = "conv-sarah",
            senderUsername = "sarah",
            text = "Are you available for coffee?",
            timestamp = System.currentTimeMillis(),
            timeFormatted = "10:00 AM",
            isMe = false,
            readStatus = false
        )
        db.messageDao().insertMessage(msg)

        val retrieved = db.messageDao().getMessagesForConversation("conv-sarah").first()
        val target = retrieved.firstOrNull { it.id == "test-msg-receipt-1" }
        assertNotNull(target)
        assertFalse(target!!.readStatus)

        // Mark as read in Room database
        db.messageDao().updateMessageReadStatus("test-msg-receipt-1", true)
        val updatedList = db.messageDao().getMessagesForConversation("conv-sarah").first()
        val updatedTarget = updatedList.first { it.id == "test-msg-receipt-1" }
        assertTrue(updatedTarget.readStatus)
    }

    @Test
    fun `test direct messaging mark read status updates checkmark and receipt`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val conv = viewModel.conversations.value.first()
        viewModel.openChat(conv)

        viewModel.sendDirectMessage(conv.id, "Testing read receipt checkmark")
        val active = viewModel.activeConversation.value
        assertNotNull(active)
        val sentMsg = active!!.messages.last()
        assertEquals("Testing read receipt checkmark", sentMsg.text)
        assertTrue(sentMsg.isMe)

        // Mark message as read
        viewModel.markMessageRead(conv.id, sentMsg.id)
        val updatedConv = viewModel.activeConversation.value
        val readMsg = updatedConv?.messages?.firstOrNull { it.id == sentMsg.id }
        assertNotNull(readMsg)
        assertTrue(readMsg!!.readStatus)
        assertTrue(readMsg.isSeen)
    }

    @Test
    fun `test comment and reel emoji reactions`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val firstPost = viewModel.posts.value.first()
        val comment = firstPost.comments.first()

        viewModel.addCommentReaction(firstPost.id, comment.id, "🔥")
        val updatedPost = viewModel.posts.value.first { it.id == firstPost.id }
        val updatedComment = updatedPost.comments.first { it.id == comment.id }
        assertTrue(updatedComment.reactions.contains("🔥"))
        assertEquals("🔥", updatedComment.userReaction)

        val firstReel = viewModel.reels.value.first()
        val reelComment = firstReel.comments.first()
        viewModel.addReelCommentReaction(firstReel.id, reelComment.id, "❤️")
        val updatedReel = viewModel.reels.value.first { it.id == firstReel.id }
        val updatedReelComment = updatedReel.comments.first { it.id == reelComment.id }
        assertTrue(updatedReelComment.reactions.contains("❤️"))
        assertEquals("❤️", updatedReelComment.userReaction)
    }

    @Test
    fun `test story highlights initial state and profile integration`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val highlights = repository.highlights.value
        assertTrue("Highlights list should not be empty", highlights.isNotEmpty())

        val firstHighlight = highlights.first()
        assertTrue("Highlight title should not be blank", firstHighlight.title.isNotBlank())
        assertTrue("Highlight cover image should not be blank", firstHighlight.coverImageUrl.isNotBlank())
        assertTrue("Highlight should have associated stories", firstHighlight.stories.isNotEmpty())

        val profileHighlights = repository.userProfile.value.highlights
        assertEquals(highlights.size, profileHighlights.size)
    }

    @Test
    fun `test create story highlight groups past stories and pins to profile`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val countBefore = viewModel.highlights.value.size
        val archivedStories = viewModel.archivedStories.value
        assertTrue("Archived stories must be available for highlighting", archivedStories.size >= 2)

        val selectedStories = listOf(archivedStories[0], archivedStories[1])
        viewModel.createHighlight(
            title = "Tokyo Memories 🗾",
            coverImageUrl = selectedStories[0].imageUrl,
            selectedStories = selectedStories
        )

        val updatedHighlights = viewModel.highlights.value
        assertEquals(countBefore + 1, updatedHighlights.size)

        val newlyCreated = updatedHighlights.last()
        assertEquals("Tokyo Memories 🗾", newlyCreated.title)
        assertEquals(selectedStories[0].imageUrl, newlyCreated.coverImageUrl)
        assertEquals(2, newlyCreated.stories.size)
        assertEquals(listOf(archivedStories[0].id, archivedStories[1].id), newlyCreated.storyIds)

        // Check pinned to user profile
        val profileHighlights = viewModel.userProfile.value.highlights
        assertTrue(profileHighlights.any { it.title == "Tokyo Memories 🗾" })
    }

    @Test
    fun `test story highlight viewer open and close state`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        assertNull(viewModel.selectedHighlight.value)

        val targetHighlight = viewModel.highlights.value.first()
        viewModel.openHighlight(targetHighlight)
        assertEquals(targetHighlight.id, viewModel.selectedHighlight.value?.id)
        assertEquals(targetHighlight.title, viewModel.selectedHighlight.value?.title)

        viewModel.closeHighlight()
        assertNull(viewModel.selectedHighlight.value)
    }

    @Test
    fun `test delete story highlight removes from profile`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val initialHighlights = viewModel.highlights.value
        val toDelete = initialHighlights.first()

        viewModel.deleteHighlight(toDelete.id)

        val updatedHighlights = viewModel.highlights.value
        assertFalse(updatedHighlights.any { it.id == toDelete.id })
        assertFalse(viewModel.userProfile.value.highlights.any { it.id == toDelete.id })
    }

    @Test
    fun `test room persistence for story highlights`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val dao = db.highlightDao()

        assertEquals(0, dao.getHighlightCount())

        val entity = HighlightEntity(
            id = "hl-test-1",
            title = "Summer Roadtrip 🚗",
            coverImageUrl = "https://example.com/cover.jpg",
            storyIdsCsv = "arch-1,arch-2",
            createdAt = 1000L
        )
        dao.insertHighlight(entity)

        assertEquals(1, dao.getHighlightCount())
        val allHighlights = dao.getAllHighlights().first()
        assertEquals(1, allHighlights.size)
        assertEquals("Summer Roadtrip 🚗", allHighlights[0].title)
        assertEquals("arch-1,arch-2", allHighlights[0].storyIdsCsv)

        dao.deleteHighlight("hl-test-1")
        assertEquals(0, dao.getHighlightCount())

        db.close()
    }

    @Test
    fun `test blocked user cannot send messages and receiveMessage drops them`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val conv = repository.conversations.first().first { it.participantUsername == "sarah" }
        val messagesCountBefore = conv.messages.size

        // Block sarah
        repository.blockUser("sarah")
        assertTrue(repository.isUserBlocked("sarah"))

        // Attempt receiving a message from sarah (should be dropped / ignored)
        repository.receiveMessage(
            conversationId = conv.id,
            text = "Hey, are you there?",
            senderUsername = "sarah"
        )

        val updatedConv = repository.getRawConversationById(conv.id)
        assertNotNull(updatedConv)
        assertEquals(messagesCountBefore, updatedConv!!.messages.size)

        // Unblock sarah
        repository.unblockUser("sarah")
        assertFalse(repository.isUserBlocked("sarah"))

        // Now receiving message from sarah succeeds
        repository.receiveMessage(
            conversationId = conv.id,
            text = "Hey, unblocked now!",
            senderUsername = "sarah"
        )
        val convAfterUnblock = repository.getRawConversationById(conv.id)
        assertEquals(messagesCountBefore + 1, convAfterUnblock!!.messages.size)
        assertEquals("Hey, unblocked now!", convAfterUnblock.messages.last().text)
    }

    @Test
    fun `test cannot send direct message to blocked user`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        val conv = repository.conversations.first().first { it.participantUsername == "sarah" }
        val messagesCountBefore = conv.messages.size

        // Block sarah
        viewModel.blockUser("sarah")
        assertTrue(viewModel.isUserBlocked("sarah"))

        // Attempt sending direct message to sarah via viewModel
        viewModel.sendDirectMessage(conv.id, "Attempting to message blocked user")

        val rawConv = repository.getRawConversationById(conv.id)
        assertNotNull(rawConv)
        assertEquals(messagesCountBefore, rawConv!!.messages.size)

        // Unblock sarah and send message
        viewModel.unblockUser("sarah")
        viewModel.sendDirectMessage(conv.id, "Hello again after unblock!")
        val rawConvAfter = repository.getRawConversationById(conv.id)
        assertEquals(messagesCountBefore + 1, rawConvAfter!!.messages.size)
        assertEquals("Hello again after unblock!", rawConvAfter.messages.last().text)
    }

    @Test
    fun `test cannot comment on or like blocked user post`() = runBlocking {
        val repository = InstagramRepository(database = null)
        // Find a post by alex
        val alexPost = repository.posts.first().first { it.authorName == "alex" }
        val initialLikes = alexPost.likesCount
        val initialComments = alexPost.comments.size

        // Block alex
        repository.blockUser("alex")
        assertTrue(repository.isUserBlocked("alex"))

        // Attempt liking alex's post
        repository.toggleLike(alexPost.id)
        repository.doubleTapLike(alexPost.id)
        repository.addComment(alexPost.id, "Should not be added")

        // In active posts, alex is filtered out
        assertFalse(repository.posts.first().any { it.authorName == "alex" })

        // Check raw posts via unblocking alex
        repository.unblockUser("alex")
        val restoredPost = repository.posts.first().first { it.id == alexPost.id }
        assertEquals(initialLikes, restoredPost.likesCount)
        assertEquals(initialComments, restoredPost.comments.size)
        assertFalse(restoredPost.isLiked)
    }

    @Test
    fun `test view user profile modal state in ViewModel`() {
        val viewModel = InstagramViewModel()
        assertNull(viewModel.viewingUserProfile.value)

        viewModel.openUserProfile("travel_junkie")
        assertEquals("travel_junkie", viewModel.viewingUserProfile.value)

        viewModel.closeUserProfile()
        assertNull(viewModel.viewingUserProfile.value)
    }

    @Test
    fun `test NotificationHelper creates required notification channels`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NotificationHelper.createNotificationChannels(context)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val likesChannel = notificationManager.getNotificationChannel(NotificationHelper.CHANNEL_ID_LIKES)
        assertNotNull("Likes notification channel should exist", likesChannel)
        assertEquals("Likes & Reactions", likesChannel.name)

        val commentsChannel = notificationManager.getNotificationChannel(NotificationHelper.CHANNEL_ID_COMMENTS)
        assertNotNull("Comments notification channel should exist", commentsChannel)
        assertEquals("Comments & Mentions", commentsChannel.name)

        val messagesChannel = notificationManager.getNotificationChannel(NotificationHelper.CHANNEL_ID_MESSAGES)
        assertNotNull("Messages notification channel should exist", messagesChannel)
        assertEquals("Direct Messages", messagesChannel.name)
    }

    @Test
    fun `test NotificationHelper saves and retrieves FCM token`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testToken = "test_fcm_token_sample_123456"
        NotificationHelper.saveFcmToken(context, testToken)

        val retrieved = NotificationHelper.getSavedFcmToken(context)
        assertEquals(testToken, retrieved)
    }

    @Test
    fun `test NotificationHelper builds like comment and message notifications`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val likeId = NotificationHelper.showLikeNotification(context, "alex", "Sunday walk", "post-1")
        assertTrue(likeId > 0)

        val commentId = NotificationHelper.showCommentNotification(context, "sarah", "Incredible view!", "post-1")
        assertTrue(commentId > 0)

        val messageId = NotificationHelper.showMessageNotification(context, "sarah", "Hey there!", "conv-sarah")
        assertTrue(messageId > 0)
    }

    @Test
    fun `test push notification settings sheet state in ViewModel`() {
        val viewModel = InstagramViewModel()
        assertFalse(viewModel.isPushSettingsOpen.value)

        viewModel.openPushSettings()
        assertTrue(viewModel.isPushSettingsOpen.value)

        viewModel.closePushSettings()
        assertFalse(viewModel.isPushSettingsOpen.value)
    }

    @Test
    fun `test RecommendationEngine hashtag extraction and match calculations`() {
        val caption = "Exploring the deep #nature and #mountains with #photography vibe!"
        val tags = RecommendationEngine.extractTags(caption)
        assertTrue(tags.contains("#nature"))
        assertTrue(tags.contains("#mountains"))
        assertTrue(tags.contains("#photography"))
        assertFalse(tags.contains("exploring"))

        val user = com.example.data.model.UserProfile(
            username = "testuser",
            displayName = "Test User",
            avatarUrl = "https://example.com/avatar.jpg",
            bio = "Photography & nature lover"
        )
        val posts = listOf(
            com.example.data.model.Post(
                id = "p-1",
                authorName = "testuser",
                authorAvatarUrl = "https://example.com/avatar.jpg",
                imageUrl = "https://example.com/img1.jpg",
                likesCount = 10,
                isLiked = true,
                caption = "Sunset at the #mountains #nature",
                comments = emptyList(),
                timeAgo = "1h ago"
            )
        )
        val candidates = listOf(
            com.example.data.model.SuggestedUser(
                id = "s-1",
                username = "drone_pilot_leo",
                name = "Leo Drone",
                avatarUrl = "https://example.com/leo.jpg",
                subtitle = "Followed by alex",
                isFollowing = false
            )
        )
        val recommendations = RecommendationEngine.generateRecommendations(
            currentUser = user,
            allPosts = posts,
            allCandidates = candidates,
            followingUsernames = setOf("alex")
        )
        assertTrue(recommendations.isNotEmpty())
        val firstRec = recommendations.first()
        assertEquals("drone_pilot_leo", firstRec.username)
        assertTrue(firstRec.matchPercentage >= 55)
        assertTrue(firstRec.mutualConnections.contains("alex"))
    }

    @Test
    fun `test TimeSpentTracker recording and weekly history`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tracker = TimeSpentTracker.getInstance(context)

        tracker.setDailyReminderEnabled(true)
        tracker.setDailyReminderMinutes(45)
        assertTrue(tracker.isDailyReminderEnabled())
        assertEquals(45, tracker.getDailyReminderMinutes())

        val history = tracker.getWeeklyHistory()
        assertEquals(7, history.size)
        assertTrue(history.any { it.isToday })

        val avg = tracker.getDailyAverageMinutes()
        assertTrue(avg > 0)
    }

    @Test
    fun `test ThemeMode state transitions and dynamic colors toggle in ViewModel`() {
        val viewModel = InstagramViewModel()
        assertEquals(ThemeMode.SYSTEM, viewModel.themeMode.value)
        assertFalse(viewModel.useDynamicColor.value)

        viewModel.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, viewModel.themeMode.value)
        assertTrue(viewModel.isDarkTheme.value)

        viewModel.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, viewModel.themeMode.value)
        assertFalse(viewModel.isDarkTheme.value)

        viewModel.setUseDynamicColor(true)
        assertTrue(viewModel.useDynamicColor.value)

        assertFalse(viewModel.isThemeSettingsOpen.value)
        viewModel.openThemeSettings()
        assertTrue(viewModel.isThemeSettingsOpen.value)
        viewModel.closeThemeSettings()
        assertFalse(viewModel.isThemeSettingsOpen.value)
    }

    @Test
    fun `test TimeSpent and DiscoverPeople dialog sheet state in ViewModel`() {
        val viewModel = InstagramViewModel()
        assertFalse(viewModel.isTimeSpentOpen.value)
        viewModel.openTimeSpent()
        assertTrue(viewModel.isTimeSpentOpen.value)
        viewModel.closeTimeSpent()
        assertFalse(viewModel.isTimeSpentOpen.value)

        assertFalse(viewModel.isDiscoverPeopleOpen.value)
        viewModel.openDiscoverPeople()
        assertTrue(viewModel.isDiscoverPeopleOpen.value)
        viewModel.closeDiscoverPeople()
        assertFalse(viewModel.isDiscoverPeopleOpen.value)
    }

    @Test
    fun `test 24h temporary story expiration and remaining hours`() {
        val now = 1000000000L
        val activeStory = Story(
            id = "story_active",
            username = "alex_adventures",
            avatarUrl = "https://example.com/alex.jpg",
            storyImageUrl = "https://example.com/alex_story.jpg",
            createdAt = now,
            expiresAt = now + 6 * 3600 * 1000L // 6 hours remaining
        )

        assertFalse(activeStory.isExpired(now))
        assertEquals(6, activeStory.remainingHours(now))

        val expiredStory = Story(
            id = "story_expired",
            username = "elena.design",
            avatarUrl = "https://example.com/elena.jpg",
            storyImageUrl = "https://example.com/elena_story.jpg",
            createdAt = now - 25 * 3600 * 1000L,
            expiresAt = now - 1 * 3600 * 1000L
        )

        assertTrue(expiredStory.isExpired(now))
        assertEquals(0, expiredStory.remainingHours(now))
    }

    @Test
    fun `test addStory creates 24h temporary story and marks active own story`() = runBlocking {
        val repository = InstagramRepository(database = null)

        val story = repository.addStory(
            imageUrl = "https://example.com/my_new_story.jpg",
            caption = "Capturing the city lights 🌆"
        )

        assertTrue(story.isOwnStory)
        assertEquals("Capturing the city lights 🌆", story.storyCaption)
        assertTrue(story.expiresAt > story.createdAt)
        assertEquals(24 * 60 * 60 * 1000L, story.expiresAt - story.createdAt)
        assertTrue(repository.hasActiveOwnStory())
        val latestStory = repository.stories.first().first { it.id == story.id }
        assertEquals("Capturing the city lights 🌆", latestStory.storyCaption)
    }

    @Test
    fun `test Room SavedPostDao save and delete persistence`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val dao = db.savedPostDao()

        assertEquals(0, dao.getSavedPostIds().first().size)
        assertFalse(dao.isPostSaved("post_101").first())

        dao.insertSavedPost(SavedPostEntity(postId = "post_101", savedAt = 12345L))
        assertTrue(dao.isPostSaved("post_101").first())
        val savedList = dao.getSavedPostIds().first()
        assertEquals(1, savedList.size)
        assertEquals("post_101", savedList.first())

        dao.deleteSavedPost("post_101")
        assertFalse(dao.isPostSaved("post_101").first())
        assertEquals(0, dao.getSavedPostIds().first().size)
        db.close()
    }

    @Test
    fun `test story reaction sends direct message to story creator`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        // Elena is a creator with existing conversation
        viewModel.sendStoryReaction(
            storyUsername = "elena.design",
            storyId = "story_elena_1",
            reaction = "🔥"
        )

        val conv = repository.conversations.first().first { it.participantUsername == "elena.design" }
        assertNotNull(conv)
        val lastMessage = conv.messages.last()
        assertEquals("Reacted 🔥 to your story", lastMessage.text)
        assertTrue(lastMessage.isMe)

        // Creator without prior conversation (e.g. clara_travels)
        viewModel.sendStoryReaction(
            storyUsername = "clara_travels",
            storyId = "story_clara_1",
            reaction = "Love this view! ✨"
        )

        val claraConv = repository.conversations.first().firstOrNull { it.participantUsername == "clara_travels" }
        assertNotNull(claraConv)
        assertEquals("Love this view! ✨", claraConv!!.messages.last().text)
    }

    @Test
    fun `test Firestore user search and toggle follow`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        viewModel.searchFirestoreUsers("alex")
        val users = viewModel.searchedUsers.value
        assertTrue(users.any { it.username.contains("alex") })

        val targetUser = users.first { it.username == "alex_adventures" }
        val initialFollowers = targetUser.followersCount
        val wasFollowing = targetUser.isFollowing

        viewModel.toggleFollowUser(targetUser)
        val updatedUser = viewModel.searchedUsers.value.first { it.username == "alex_adventures" }
        assertEquals(!wasFollowing, updatedUser.isFollowing)
        val expectedFollowers = if (wasFollowing) initialFollowers - 1 else initialFollowers + 1
        assertEquals(expectedFollowers, updatedUser.followersCount)
    }

    @Test
    fun `test deterministic conversation ID generation for private chats`() {
        val convId1 = FirestoreDirectMessageService.getDeterministicConversationId("alex_adventures", "sarah_jenkins")
        val convId2 = FirestoreDirectMessageService.getDeterministicConversationId("sarah_jenkins", "alex_adventures")

        assertEquals(convId1, convId2)
        assertEquals("conv_alex_adventures_sarah_jenkins", convId1)
    }

    @Test
    fun `test syncRemoteMessages merges Firestore messages and updates active conversation`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val initialConv = repository.conversations.first().first { it.participantUsername == "elena.design" }

        val remoteMsg = DirectMessage(
            id = "msg_remote_firestore_123",
            senderUsername = "elena.design",
            text = "Hey! Check out this real-time message from Firestore 🚀",
            timestamp = "Just now",
            isMe = false,
            readStatus = true
        )

        repository.syncRemoteMessages(initialConv.id, listOf(remoteMsg))

        val updatedConv = repository.conversations.first().first { it.id == initialConv.id }
        assertTrue(updatedConv.messages.any { it.id == "msg_remote_firestore_123" })
        assertEquals("Hey! Check out this real-time message from Firestore 🚀", updatedConv.lastMessage)
    }

    @Test
    fun `test openChatWithUser creates conversation and opens chat in ViewModel`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        assertNull(viewModel.activeConversation.value)
        assertFalse(viewModel.isMessagesOpen.value)

        viewModel.openChatWithUser("alex_adventures")

        assertTrue(viewModel.isMessagesOpen.value)
        val activeConv = viewModel.activeConversation.value
        assertNotNull(activeConv)
        assertEquals("alex_adventures", activeConv?.participantUsername)
    }

    @Test
    fun `test PhotoFilterProcessor Canvas applies Grayscale, Sepia, and High-Contrast to Bitmap`() {
        // Create a 2x2 test bitmap with vibrant red/green/blue & mid-tone pixels
        val source = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
            setPixel(0, 0, Color.rgb(220, 80, 40))   // Warm red-orange
            setPixel(1, 0, Color.rgb(40, 180, 220))  // Cool cyan
            setPixel(0, 1, Color.rgb(60, 60, 60))    // Dark gray
            setPixel(1, 1, Color.rgb(200, 200, 200)) // Bright gray
        }

        // 1. Grayscale: all RGB channels converge to equal luminance
        val grayBitmap = PhotoFilterProcessor.applyFilterWithCanvas(source, PhotoFilter.GRAYSCALE, 1f)
        val grayPixel = grayBitmap.getPixel(0, 0)
        assertEquals(Color.red(grayPixel), Color.green(grayPixel))
        assertEquals(Color.green(grayPixel), Color.blue(grayPixel))

        // 2. Sepia: produces warm amber tone (R >= G >= B) on neutral/colored pixels
        val sepiaBitmap = PhotoFilterProcessor.applyFilterWithCanvas(source, PhotoFilter.SEPIA, 1f)
        val sepiaPixel = sepiaBitmap.getPixel(1, 1)
        assertTrue(Color.red(sepiaPixel) >= Color.green(sepiaPixel))
        assertTrue(Color.green(sepiaPixel) > Color.blue(sepiaPixel))

        // 3. High Contrast: dark gets darker, bright gets brighter
        val hcBitmap = PhotoFilterProcessor.applyFilterWithCanvas(source, PhotoFilter.HIGH_CONTRAST, 1f)
        assertTrue(Color.red(hcBitmap.getPixel(0, 1)) < 60)
        assertTrue(Color.red(hcBitmap.getPixel(1, 1)) > 200)

        source.recycle()
        grayBitmap.recycle()
        sepiaBitmap.recycle()
        hcBitmap.recycle()
    }

    @Test
    fun `test PhotoFilterProcessor intensity interpolation preserves original at zero`() {
        val source = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
            setPixel(0, 0, Color.rgb(200, 100, 50))
        }

        val zeroIntensity = PhotoFilterProcessor.applyFilterWithCanvas(source, PhotoFilter.GRAYSCALE, 0f)
        val p0 = zeroIntensity.getPixel(0, 0)
        assertEquals(200, Color.red(p0))
        assertEquals(100, Color.green(p0))
        assertEquals(50, Color.blue(p0))

        val halfIntensity = PhotoFilterProcessor.applyFilterWithCanvas(source, PhotoFilter.GRAYSCALE, 0.5f)
        val pHalf = halfIntensity.getPixel(0, 0)
        // Partially desaturated compared to original (diff R-B shrinks from 150)
        assertTrue((Color.red(pHalf) - Color.blue(pHalf)) < 150)
        assertTrue((Color.red(pHalf) - Color.blue(pHalf)) > 0)

        source.recycle()
        zeroIntensity.recycle()
        halfIntensity.recycle()
    }

    @Test
    fun `test CoilPhotoFilterTransformation transforms bitmap and exposes unique cache keys`() = runBlocking {
        val sepiaTransform = CoilPhotoFilterTransformation(PhotoFilter.SEPIA, 0.8f)
        val grayTransform = CoilPhotoFilterTransformation(PhotoFilter.GRAYSCALE, 1f)

        assertTrue(sepiaTransform.cacheKey != grayTransform.cacheKey)
        assertEquals("photo_filter_sepia_80", sepiaTransform.cacheKey)

        val source = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
            setPixel(0, 0, Color.rgb(150, 150, 150))
        }
        val transformed = sepiaTransform.transform(source, Size.ORIGINAL)
        val pixel = transformed.getPixel(0, 0)
        assertTrue(Color.red(pixel) > Color.blue(pixel))

        source.recycle()
        if (transformed !== source) transformed.recycle()
    }

    @Test
    fun `test addPost stores chosen PhotoFilter and intensity on created Post`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        viewModel.addPost(
            imageUrl = "https://example.com/filtered_shot.jpg",
            caption = "Moody high-contrast street shot",
            location = "Tokyo",
            filter = PhotoFilter.HIGH_CONTRAST,
            filterIntensity = 0.75f
        )

        val latestPost = repository.posts.first().first()
        assertEquals("high_contrast", latestPost.filterId)
        assertEquals(PhotoFilter.HIGH_CONTRAST, latestPost.photoFilter)
        assertEquals(0.75f, latestPost.filterIntensity, 0.001f)
    }

    @Test
    fun `test FirestorePostComment toCreateMap excludes DocumentId key and validates IDs`() {
        val comment = FirestorePostComment(
            id = "cmt_abc123",
            postId = "post-1",
            userId = "uid_alice",
            authorName = "alice",
            authorAvatarUrl = "https://example.com/a.jpg",
            text = "Amazing sunset shot!",
            likesCount = 2L,
            reactions = listOf("🔥", "❤️")
        )
        val map = comment.toCreateMap()
        assertFalse("DocumentId key 'id' must not be serialized in Firestore write payload", map.containsKey("id"))
        assertEquals("post-1", map["postId"])
        assertEquals("uid_alice", map["userId"])
        assertEquals("alice", map["authorName"])
        assertEquals("Amazing sunset shot!", map["text"])
        assertEquals(2L, map["likesCount"])
        assertTrue(FirestoreCommentService.isValidId("post-1"))
        assertTrue(FirestoreCommentService.isValidId("cmt_abc_123"))
        assertFalse(FirestoreCommentService.isValidId("bad/id"))
        assertFalse(FirestoreCommentService.isValidId(""))
    }

    @Test
    fun `test syncRemoteComments merges Firestore comments and preserves seed comments and like state`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val post = repository.posts.first().first { it.id == "post-1" }
        val seedCount = post.comments.size

        val remoteComment = Comment(
            id = "cmt_cloud_99",
            authorName = "elena.design",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=20",
            text = "Persisted via Cloud Firestore!",
            timeAgo = "Just now",
            likesCount = 4,
            reactions = listOf("👏"),
            userId = "uid_elena",
            syncedToCloud = true
        )
        repository.syncRemoteComments("post-1", listOf(remoteComment))

        val afterSync = repository.posts.first().first { it.id == "post-1" }
        assertEquals(seedCount + 1, afterSync.comments.size)
        assertTrue(afterSync.comments.any { it.id == "cmt_cloud_99" && it.syncedToCloud })

        // Toggle local like on the synced comment, then re-sync snapshot -> local isLiked preserved
        val liked = repository.toggleCommentLike("post-1", "cmt_cloud_99")
        assertNotNull(liked)
        assertTrue(liked!!.isLiked)
        assertEquals(5, liked.likesCount)

        repository.syncRemoteComments("post-1", listOf(remoteComment.copy(likesCount = 5)))
        val afterSecondSync = repository.posts.first().first { it.id == "post-1" }
        val preserved = afterSecondSync.comments.first { it.id == "cmt_cloud_99" }
        assertTrue(preserved.isLiked)
        assertEquals(5, preserved.likesCount)

        // When remote deletes the comment and emits empty list, cloud comment disappears while seed comments remain
        repository.syncRemoteComments("post-1", emptyList())
        val afterDeleteSync = repository.posts.first().first { it.id == "post-1" }
        assertEquals(seedCount, afterDeleteSync.comments.size)
        assertFalse(afterDeleteSync.comments.any { it.id == "cmt_cloud_99" })
    }

    @Test
    fun `test openComments keeps commentingPost live during addComment, toggleCommentLike, and deleteComment`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        val targetPost = viewModel.posts.value.first()
        val initialCount = targetPost.comments.size

        viewModel.openComments(targetPost)
        assertEquals(targetPost.id, viewModel.commentingPost.value?.id)

        viewModel.addComment(targetPost.id, "Live comment update check! 🔥")
        // Allow viewModelScope repository.posts collector to deliver update
        kotlinx.coroutines.yield()

        val activeAfterAdd = viewModel.commentingPost.value
        assertNotNull(activeAfterAdd)
        assertEquals(initialCount + 1, activeAfterAdd!!.comments.size)
        val newComment = activeAfterAdd.comments.last()
        assertEquals("Live comment update check! 🔥", newComment.text)

        viewModel.toggleCommentLike(targetPost.id, newComment.id)
        kotlinx.coroutines.yield()
        val likedComment = viewModel.commentingPost.value!!.comments.first { it.id == newComment.id }
        assertTrue(likedComment.isLiked)
        assertEquals(1, likedComment.likesCount)

        viewModel.deleteComment(targetPost.id, newComment.id)
        kotlinx.coroutines.yield()
        assertEquals(initialCount, viewModel.commentingPost.value!!.comments.size)
        assertFalse(viewModel.commentingPost.value!!.comments.any { it.id == newComment.id })

        viewModel.closeComments()
        assertNull(viewModel.commentingPost.value)
    }

    @Test
    fun `test FirestoreStory toCreateMap excludes DocumentId, clamps 15s duration, and sets 24h TTL expiresAt`() {
        val nowMs = 1_700_000_000_000L
        val story = FirestoreStory(
            id = "story_abc123",
            userId = "uid_alice",
            username = "alice_adventures",
            userAvatarUrl = "https://example.com/alice.jpg",
            mediaUrl = "file:///data/user/0/app/files/stories/story_15s.mp4",
            mediaType = "video",
            durationSeconds = 22L, // Should clamp to max 15s
            caption = "15s ephemeral clip",
            filterName = "Warm Sunset"
        )

        val payload = story.toCreateMap(nowMs)
        assertFalse("DocumentId key 'id' must not be serialized in Firestore write payload", payload.containsKey("id"))
        assertEquals("uid_alice", payload["userId"])
        assertEquals("video", payload["mediaType"])
        assertEquals(15L, payload["durationSeconds"])
        val expiresTs = payload["expiresAt"] as com.google.firebase.Timestamp
        assertEquals(nowMs + FirestoreStory.TTL_24_HOURS_MS, expiresTs.toDate().time)

        assertEquals(15, FirestoreStoryService.clampDurationSeconds(30, "video"))
        assertEquals(5, FirestoreStoryService.clampDurationSeconds(0, "photo"))
        assertEquals("photo", FirestoreStoryService.normalizeMediaType("gif"))
        assertTrue(FirestoreStoryService.isValidId("story_abc_123"))
        assertFalse(FirestoreStoryService.isValidId("story/bad"))
    }

    @Test
    fun `test syncRemoteStories merges active stories and pruneExpiredStories removes stale TTL entries`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val now = System.currentTimeMillis()

        val activeRemote = Story(
            id = "story_cloud_live",
            username = "sarah_jenkins",
            avatarUrl = "https://example.com/sarah.jpg",
            storyImageUrl = "https://example.com/sarah_vid.mp4",
            storyCaption = "Sunset clip",
            createdAt = now - 3600_000L,
            expiresAt = now + 20 * 3600_000L,
            mediaType = "video",
            durationSeconds = 12,
            userId = "uid_sarah",
            syncedToCloud = true
        )
        val expiredRemote = Story(
            id = "story_cloud_expired",
            username = "old_user",
            avatarUrl = "https://example.com/old.jpg",
            storyImageUrl = "https://example.com/old.jpg",
            createdAt = now - 26 * 3600_000L,
            expiresAt = now - 2 * 3600_000L,
            mediaType = "photo",
            durationSeconds = 5,
            userId = "uid_old",
            syncedToCloud = true
        )

        repository.syncRemoteStories(listOf(activeRemote, expiredRemote))
        val afterSync = repository.stories.first()
        assertTrue(afterSync.any { it.id == "story_cloud_live" && it.isVideoStory() && it.durationSeconds == 12 })
        assertFalse(afterSync.any { it.id == "story_cloud_expired" })

        // Fast-forward time past the active story's 24h TTL
        repository.pruneExpiredStories(now + 21 * 3600_000L)
        assertFalse(repository.stories.first().any { it.id == "story_cloud_live" })
    }

    @Test
    fun `test ViewModel postStory records 15s video story with filter and closes camera studio`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        viewModel.openStoryCamera()
        assertTrue(viewModel.isStoryCameraOpen.value)

        viewModel.postStory(
            imageUrl = "file:///stories/clip_15s.mp4",
            caption = "Golden hour capture 🌅",
            mediaType = "video",
            durationSeconds = 15,
            filterName = "Cyber Neon"
        )

        assertFalse(viewModel.isStoryCameraOpen.value)
        val ownStory = viewModel.stories.value.first { it.isOwnStory }
        assertTrue(ownStory.isVideoStory())
        assertEquals(15, ownStory.durationSeconds)
        assertEquals("Cyber Neon", ownStory.filterName)
        assertEquals("Golden hour capture 🌅", ownStory.storyCaption)
        assertEquals(24 * 60 * 60 * 1000L, ownStory.expiresAt - ownStory.createdAt)
    }

    @Test
    fun `test FirestoreUser and FollowingRecord write maps exclude DocumentId and enforce bounds`() {
        val user = FirestoreUser(
            id = "user_alex",
            username = "  alex_adventures  ",
            displayName = "Alex Rivers",
            avatarUrl = "https://example.com/alex.jpg",
            bio = "Trail photographer",
            followersCount = -5,
            followingCount = 12,
            isFollowing = true
        )
        val userMap = user.toProfileWriteMap()
        assertFalse("DocumentId key 'id' must not be serialized in /users write payload", userMap.containsKey("id"))
        assertFalse("UI-only 'isFollowing' must not be serialized in /users write payload", userMap.containsKey("isFollowing"))
        assertEquals("alex_adventures", userMap["username"])
        assertEquals(0, userMap["followersCount"])
        assertEquals(12, userMap["followingCount"])
        assertTrue(userMap.containsKey("updatedAt"))

        val record = FollowingRecord(
            id = "user_alex",
            targetUserId = "user_alex",
            targetUsername = "alex_adventures",
            targetDisplayName = "Alex Rivers",
            targetAvatarUrl = "https://example.com/alex.jpg"
        )
        val followMap = record.toCreateMap()
        assertFalse("DocumentId key 'id' must not be serialized in /following write payload", followMap.containsKey("id"))
        assertEquals("user_alex", followMap["targetUserId"])
        assertEquals("alex_adventures", followMap["targetUsername"])
        assertEquals("Alex Rivers", followMap["targetDisplayName"])
        assertTrue(followMap.containsKey("followedAt"))

        assertEquals("user_alex", FirestoreUserService.canonicalTargetUserId("user_alex", "alex_adventures"))
        assertEquals("user_elena_design", FirestoreUserService.canonicalTargetUserId("", "elena.design"))
    }

    @Test
    fun `test ViewModel openUserProfile and toggleFollowByUsername updates Following count and profile data`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val initialFollowingCount = viewModel.userProfile.value.followingCount
        viewModel.openUserProfile("elena.design")

        val openedProfile = viewModel.viewedUserProfileData.value
        assertNotNull(openedProfile)
        assertEquals("elena.design", openedProfile?.username)
        assertFalse(openedProfile!!.isFollowing)
        val initialFollowers = openedProfile.followersCount

        // Follow Elena from her profile dialog
        viewModel.toggleFollowByUsername("elena.design", openedProfile)
        val afterFollow = viewModel.viewedUserProfileData.value
        assertNotNull(afterFollow)
        assertTrue(afterFollow!!.isFollowing)
        assertEquals(initialFollowers + 1, afterFollow.followersCount)
        assertEquals(initialFollowingCount + 1, viewModel.userProfile.value.followingCount)
        assertTrue(viewModel.followedUsernames.value.contains("elena.design"))
        assertTrue(viewModel.followingUsers.value.any { it.username == "elena.design" })

        // Unfollow Elena from her profile dialog
        viewModel.toggleFollowByUsername("elena.design", afterFollow)
        val afterUnfollow = viewModel.viewedUserProfileData.value
        assertNotNull(afterUnfollow)
        assertFalse(afterUnfollow!!.isFollowing)
        assertEquals(initialFollowers, afterUnfollow.followersCount)
        assertEquals(initialFollowingCount, viewModel.userProfile.value.followingCount)
        assertFalse(viewModel.followedUsernames.value.contains("elena.design"))
        assertFalse(viewModel.followingUsers.value.any { it.username == "elena.design" })

        viewModel.closeUserProfile()
        assertNull(viewModel.viewedUserProfileData.value)
    }

    @Test
    fun `test Repository setFollowingCount and syncSuggestedFollowingState sync profile header count`() = runBlocking {
        val repository = InstagramRepository(database = null)

        repository.setFollowingCount(42)
        assertEquals(42, repository.userProfile.first().followingCount)

        repository.syncCloudProfileCounts(followersCount = 2500, followingCount = 19)
        assertEquals(2500, repository.userProfile.first().followersCount)
        assertEquals(19, repository.userProfile.first().followingCount)

        repository.syncSuggestedFollowingState(setOf("creative_lens", "urban_minimal"))
        val suggested = repository.suggested.first()
        assertTrue(suggested.first { it.username == "creative_lens" }.isFollowing)
        assertTrue(suggested.first { it.username == "urban_minimal" }.isFollowing)
        assertFalse(suggested.first { it.username == "wanderlust_mark" }.isFollowing)
    }

    @Test
    fun `test FirestoreNotification and FcmTokenRegistration maps exclude DocumentId and normalize payloads`() {
        val notif = FirestoreNotification(
            id = "notif_xyz",
            recipientId = "user_elena_design",
            senderId = "uid_sender",
            senderUsername = "  alex_adventures  ",
            senderAvatarUrl = "https://example.com/alex.jpg",
            type = "FOLLOW",
            title = "New Follower",
            body = "Alex started following you",
            targetId = "alex_adventures",
            targetPostImageUrl = "",
            read = false
        )
        val notifMap = notif.toCreateMap()
        assertFalse("DocumentId 'id' must not be serialized in notification payload", notifMap.containsKey("id"))
        assertEquals("follow", notifMap["type"])
        assertEquals("alex_adventures", notifMap["senderUsername"])
        assertEquals("user_elena_design", notifMap["recipientId"])
        assertEquals(false, notifMap["read"])
        assertTrue(notifMap.containsKey("createdAt"))
        assertEquals("like", FirestoreNotification.normalizeType("unknown_type"))

        val tokenReg = FcmTokenRegistration(
            id = "android_123",
            token = "  fcm_sample_token_abc  ",
            platform = "android",
            topics = listOf("likes", "comments", "follows", "likes", "")
        )
        val tokenMap = tokenReg.toWriteMap()
        assertFalse("DocumentId 'id' must not be serialized in fcmTokens payload", tokenMap.containsKey("id"))
        assertEquals("fcm_sample_token_abc", tokenMap["token"])
        assertEquals("android", tokenMap["platform"])
        assertEquals(listOf("likes", "comments", "follows"), tokenMap["topics"])
        assertTrue(tokenMap.containsKey("updatedAt"))
        assertTrue(FirestoreNotificationService.canonicalTokenDocId("abc").startsWith("android_"))
    }

    @Test
    fun `test NotificationHelper follow channel, category preferences, and realtime follow event emission`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NotificationHelper.createNotificationChannels(context)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val followsChannel = nm.getNotificationChannel(NotificationHelper.CHANNEL_ID_FOLLOWS)
        assertNotNull("Follows notification channel should exist", followsChannel)
        assertEquals("New Followers", followsChannel.name)

        // Reset follow pref to enabled and verify toggle persistence
        val enabledPrefs = NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_FOLLOW, true)
        assertTrue(enabledPrefs.followsEnabled)
        assertTrue(enabledPrefs.enabledTopics().contains("follows"))

        val disabledPrefs = NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_FOLLOW, false)
        assertFalse(disabledPrefs.followsEnabled)
        assertFalse(NotificationHelper.isCategoryEnabled(context, NotificationHelper.TYPE_FOLLOW))
        assertFalse(disabledPrefs.enabledTopics().contains("follows"))

        // Re-enable and verify follow alert builds notification ID cleanly
        NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_FOLLOW, true)
        val id = NotificationHelper.showFollowNotification(
            context = context,
            followerUsername = "elena.design",
            displayName = "Elena Vance"
        )
        assertTrue(id > 0)
    }

    @Test
    fun `test Repository cloud notifications sync, prepend, and read state transitions`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val initialSize = repository.activities.first().size

        val cloudFollow = ActivityItem(
            id = "notif_cloud_1",
            username = "elena.design",
            userAvatarUrl = "https://example.com/elena.jpg",
            actionText = "started following you.",
            timeAgo = "Just now",
            section = "Today",
            type = ActivityType.FOLLOW,
            targetId = "elena.design",
            isRead = false,
            syncedToCloud = true
        )
        repository.syncCloudNotificationsAsActivities(listOf(cloudFollow))
        val afterCloudSync = repository.activities.first()
        assertEquals(initialSize + 1, afterCloudSync.size)
        assertEquals("notif_cloud_1", afterCloudSync.first().id)
        assertFalse(afterCloudSync.first().isRead)

        repository.prependRealtimeActivity(
            ActivityItem(
                id = "fcm_local_1",
                username = "alex_adventures",
                userAvatarUrl = "https://example.com/alex.jpg",
                actionText = "liked your post.",
                timeAgo = "Just now",
                section = "Today",
                type = ActivityType.LIKE,
                targetId = "post-1",
                isRead = false,
                syncedToCloud = false
            )
        )
        assertEquals(2, repository.activities.first().count { !it.isRead })

        repository.markActivityRead("fcm_local_1")
        assertEquals(1, repository.activities.first().count { !it.isRead })

        repository.markAllActivitiesRead()
        assertEquals(0, repository.activities.first().count { !it.isRead })
    }

    @Test
    fun `test ViewModel real-time FCM alert banner, unread badge counter, and markAllNotificationsRead`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_LIKE, true)
        NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_FOLLOW, true)

        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        assertEquals(0, viewModel.unreadNotificationCount.value)
        assertNull(viewModel.activeInAppNotification.value)

        // Trigger Follow push alert and yield for SharedFlow collector
        viewModel.triggerTestPushAlert(context, NotificationHelper.TYPE_FOLLOW)
        kotlinx.coroutines.delay(50)

        val banner = viewModel.activeInAppNotification.value
        assertNotNull("In-app banner should be shown for real-time FCM follow alert", banner)
        assertEquals(NotificationHelper.TYPE_FOLLOW, banner?.type)
        assertEquals("elena.design", banner?.sender)
        assertEquals(1, viewModel.unreadNotificationCount.value)
        assertTrue(viewModel.activities.value.any { it.type == ActivityType.FOLLOW && !it.isRead && it.username == "elena.design" })

        // Dismiss banner & verify click-free clearing vs markAllNotificationsRead
        viewModel.dismissInAppNotification()
        assertNull(viewModel.activeInAppNotification.value)

        viewModel.markAllNotificationsRead()
        kotlinx.coroutines.delay(50)
        assertEquals(0, viewModel.unreadNotificationCount.value)
    }

    @Test
    fun `test BlockedUserRecord and FirestoreUserPost write maps exclude DocumentId and enforce bounds`() {
        val blockRecord = BlockedUserRecord(
            id = "user_bob",
            targetUserId = "user_bob",
            targetUsername = "  @bob_hiker  ",
            targetDisplayName = "Bob Hiker",
            targetAvatarUrl = "https://example.com/bob.jpg"
        )
        val blockMap = blockRecord.toCreateMap()
        assertFalse("DocumentId key 'id' must not be serialized in /blocked write payload", blockMap.containsKey("id"))
        assertEquals("user_bob", blockMap["targetUserId"])
        assertEquals("bob_hiker", blockMap["targetUsername"])
        assertEquals("Bob Hiker", blockMap["targetDisplayName"])
        assertTrue(blockMap.containsKey("blockedAt"))
        assertTrue(FirestoreBlockService.isValidId("user_bob"))
        assertFalse(FirestoreBlockService.isValidId("user/bob"))

        val post = FirestoreUserPost(
            id = "post_123",
            userId = "uid_alice",
            authorName = "alice",
            authorAvatarUrl = "https://example.com/alice.jpg",
            imageUrl = "https://example.com/shot.jpg",
            caption = "Canyon ridge",
            location = "  ",
            likesCount = -2L,
            filterId = "sepia",
            filterIntensity = 1.5
        )
        val postMap = post.toCreateMap()
        assertFalse("DocumentId key 'id' must not be serialized in /posts write payload", postMap.containsKey("id"))
        assertFalse("Blank optional location should be omitted from write payload", postMap.containsKey("location"))
        assertEquals(0L, postMap["likesCount"])
        assertEquals(1.0, postMap["filterIntensity"] as Double, 0.001)
        assertTrue(postMap.containsKey("createdAt"))
        assertTrue(postMap.containsKey("updatedAt"))
    }

    @Test
    fun `test ViewModel blocking removes follow relationship, hides from search, and prevents interactions`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val elena = viewModel.searchedUsers.value.first { it.username == "elena.design" }
        val baseFollowing = viewModel.userProfile.value.followingCount
        viewModel.toggleFollowUser(elena)
        assertTrue(viewModel.isFollowingUsername("elena.design"))
        assertEquals(baseFollowing + 1, viewModel.userProfile.value.followingCount)

        // Blocking elena automatically unfollows her, hides her from search, and denies follow/DM actions
        viewModel.blockUser("elena.design")
        assertTrue(viewModel.isUserBlocked("elena.design"))
        assertFalse(viewModel.isFollowingUsername("elena.design"))
        assertEquals(baseFollowing, viewModel.userProfile.value.followingCount)
        assertFalse(viewModel.searchedUsers.value.any { it.username == "elena.design" })
        assertFalse(viewModel.posts.value.any { it.authorName.equals("elena.design", ignoreCase = true) })

        // Attempting to re-follow or open chat with blocked user is ignored
        viewModel.toggleFollowByUsername("elena.design")
        assertFalse(viewModel.isFollowingUsername("elena.design"))
        viewModel.openChatWithUser("elena.design")
        assertFalse(viewModel.isMessagesOpen.value)

        // Unblocking restores search visibility
        viewModel.unblockUser("elena.design")
        kotlinx.coroutines.delay(50)
        assertFalse(viewModel.isUserBlocked("elena.design"))
        assertTrue(viewModel.searchedUsers.value.any { it.username == "elena.design" })
    }

    @Test
    fun `test Repository syncCloudBlockedUsernames updates filtered content case-insensitively`() = runBlocking {
        val repository = InstagramRepository(database = null)
        assertTrue(repository.posts.first().any { it.authorName == "alex" })

        repository.syncCloudBlockedUsernames(setOf("@Alex", "Sarah"))
        assertTrue(repository.isUserBlocked("alex"))
        assertTrue(repository.isUserBlocked("SARAH"))
        assertFalse(repository.posts.first().any { it.authorName.equals("alex", ignoreCase = true) })
        assertFalse(repository.stories.first().any { it.username.equals("sarah", ignoreCase = true) })

        repository.syncCloudBlockedUsernames(emptySet())
        assertFalse(repository.isUserBlocked("alex"))
        assertTrue(repository.posts.first().any { it.authorName == "alex" })
    }
}
