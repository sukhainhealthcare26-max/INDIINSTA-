package com.example.data.repository

import com.example.InstagramApplication
import com.example.data.local.AppDatabase
import com.example.data.local.BlockedUserEntity
import com.example.data.local.HighlightEntity
import com.example.data.local.LikedPostEntity
import com.example.data.local.MessageEntity
import com.example.data.local.SavedPostEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.ActivityItem
import com.example.data.model.ActivityType
import com.example.data.model.ArchivedStory
import com.example.data.model.AudioSourceType
import com.example.data.model.AudioTrack
import com.example.data.model.Comment
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Post
import com.example.data.model.PostInsightsData
import com.example.data.model.PostStatsRange
import com.example.data.model.PostTrendPoint
import com.example.data.model.Reel
import com.example.data.model.ReelAudioSelection
import com.example.data.model.SharedPostAttachment
import com.example.data.model.SharedPostMessageCodec
import com.example.data.model.Story
import com.example.data.model.StoryHighlight
import com.example.data.model.StoryReaction
import com.example.data.model.SuggestedUser
import com.example.data.model.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class InstagramRepository(
    private val database: AppDatabase? = runCatching { InstagramApplication.database }.getOrNull(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    private val initialPosts = listOf(
        Post(
            id = "post-1",
            authorName = "alex",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=15",
            imageUrl = "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=1080&q=80",
            likesCount = 128,
            isLiked = false,
            caption = "Beautiful day! ☀️ Lost in the serene mountain horizons and chasing golden hour.",
            comments = listOf(
                Comment("c1-1", "sarah", "https://i.pravatar.cc/150?img=44", "Incredible view! Where is this? 😍", "1h ago", 4),
                Comment("c1-2", "mia", "https://i.pravatar.cc/150?img=47", "Colors are mesmerizing ✨", "45m ago", 2)
            ),
            timeAgo = "2h ago",
            location = "Yosemite National Park",
            hashtags = listOf("nature", "goldenhour", "yosemite", "travel")
        ),
        Post(
            id = "post-2",
            authorName = "sarah",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=44",
            imageUrl = "https://images.unsplash.com/photo-1493246507139-91e8fad9978e?auto=format&fit=crop&w=1080&q=80",
            likesCount = 165,
            isLiked = false,
            caption = "Nature is amazing 🌿 Finding quiet stillness by the crystal lake reflection.",
            comments = listOf(
                Comment("c2-1", "john", "https://i.pravatar.cc/150?img=33", "Peaceful vibes! 🌊", "3h ago", 3)
            ),
            timeAgo = "4h ago",
            location = "Lake Louise, Alberta",
            hashtags = listOf("nature", "lake", "photography")
        ),
        Post(
            id = "post-3",
            authorName = "john",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=33",
            imageUrl = "https://images.unsplash.com/photo-1517841905240-472988babdf9?auto=format&fit=crop&w=1080&q=80",
            likesCount = 202,
            isLiked = false,
            caption = "Good vibes only ✨ Coffee, street strolls, and architectural inspirations.",
            comments = listOf(
                Comment("c3-1", "alex", "https://i.pravatar.cc/150?img=15", "That jacket is fire 🔥", "2h ago", 1)
            ),
            timeAgo = "6h ago",
            location = "SoHo, New York",
            hashtags = listOf("architecture", "streetstyle", "coffee")
        ),
        Post(
            id = "post-4",
            authorName = "mia",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=47",
            imageUrl = "https://images.unsplash.com/photo-1470770841072-f978cf4d019e?auto=format&fit=crop&w=1080&q=80",
            likesCount = 239,
            isLiked = false,
            caption = "Travel and explore 🌍 Cozy wooden cabins tucked away in the deep alpine valleys.",
            comments = listOf(
                Comment("c4-1", "sarah", "https://i.pravatar.cc/150?img=44", "Take me there! 🏔️", "5h ago", 5),
                Comment("c4-2", "alex", "https://i.pravatar.cc/150?img=15", "Bucket list checked! ✅", "4h ago", 2)
            ),
            timeAgo = "8h ago",
            location = "Dolomites, Italy",
            hashtags = listOf("travel", "dolomites", "explore", "nature")
        ),
        Post(
            id = "post-5",
            authorName = "elena.design",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=20",
            imageUrl = "https://images.unsplash.com/photo-1515886657613-9f3515b0c78f?auto=format&fit=crop&w=1080&q=80",
            likesCount = 312,
            isLiked = false,
            caption = "Autumn silhouette & minimal street fashion #fashion #style #design",
            comments = listOf(
                Comment("c5-1", "mia", "https://i.pravatar.cc/150?img=47", "Obsessed with this palette! 🍂", "2h ago", 3)
            ),
            timeAgo = "10h ago",
            location = "Milan, Italy"
        ),
        Post(
            id = "post-6",
            authorName = "john",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=33",
            imageUrl = "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=1080&q=80",
            likesCount = 428,
            isLiked = false,
            caption = "Artisanal stone-baked Margherita & olive focaccia #food #italian #culinary",
            comments = listOf(
                Comment("c6-1", "sarah", "https://i.pravatar.cc/150?img=44", "Now I'm starving 🤤🍕", "1h ago", 6)
            ),
            timeAgo = "12h ago",
            location = "Naples, Italy"
        ),
        Post(
            id = "post-self-1",
            authorName = "your_username",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=12",
            imageUrl = "https://images.unsplash.com/photo-1493976040374-85c8e12f0c0e?auto=format&fit=crop&w=1080&q=80",
            likesCount = 284,
            isLiked = false,
            caption = "Lantern glow through Kyoto's historic alleys 🏮✨",
            comments = listOf(
                Comment("cs1-1", "elena.design", "https://i.pravatar.cc/150?img=20", "Timeless framing!", "1d ago", 4)
            ),
            timeAgo = "2d ago",
            location = "Kyoto, Japan"
        ),
        Post(
            id = "post-self-2",
            authorName = "your_username",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=12",
            imageUrl = "https://images.unsplash.com/photo-1540959733332-eab4deabeeaf?auto=format&fit=crop&w=1080&q=80",
            likesCount = 342,
            isLiked = true,
            caption = "Neon reflections after evening rain in Shibuya ☔🌃",
            comments = listOf(
                Comment("cs2-1", "alex", "https://i.pravatar.cc/150?img=15", "Love the contrast!", "2d ago", 3)
            ),
            timeAgo = "4d ago",
            location = "Tokyo, Japan"
        ),
        Post(
            id = "post-self-3",
            authorName = "your_username",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=12",
            imageUrl = "https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=1080&q=80",
            likesCount = 419,
            isLiked = false,
            caption = "First light spilling over emerald valley ridges 🏔️☀️",
            comments = emptyList(),
            timeAgo = "1w ago",
            location = "Sierra Nevada"
        ),
        Post(
            id = "post-self-4",
            authorName = "your_username",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=12",
            imageUrl = "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?auto=format&fit=crop&w=1080&q=80",
            likesCount = 198,
            isLiked = false,
            caption = "Morning pour-over & sketchbook warmups ☕📓",
            comments = emptyList(),
            timeAgo = "2w ago",
            location = "Studio Cafe"
        ),
        Post(
            id = "post-self-5",
            authorName = "your_username",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=12",
            imageUrl = "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=1080&q=80",
            likesCount = 267,
            isLiked = false,
            caption = "Warm afternoon geometry & minimalist interior light 🪴",
            comments = emptyList(),
            timeAgo = "3w ago",
            location = "Barcelona, Spain"
        ),
        Post(
            id = "post-self-6",
            authorName = "your_username",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=12",
            imageUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1080&q=80",
            likesCount = 391,
            isLiked = false,
            caption = "Salt breeze and pastel tides at dusk 🌊🌅",
            comments = emptyList(),
            timeAgo = "1mo ago",
            location = "Malibu Coast"
        )
    )

    private val initialStories = listOf(
        Story(
            id = "story-self",
            username = "Your Story",
            avatarUrl = "https://i.pravatar.cc/150?img=12",
            storyImageUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1080&q=80",
            storyCaption = "Sunday morning walk along the coastline 🌊",
            timeAgo = "Just now",
            isSeen = true,
            isOwnStory = true
        ),
        Story(
            id = "story-alex",
            username = "alex",
            avatarUrl = "https://i.pravatar.cc/150?img=15",
            storyImageUrl = "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=1080&q=80",
            storyCaption = "Catching early sunrise above the clouds ☁️✨",
            timeAgo = "1h",
            isSeen = false
        ),
        Story(
            id = "story-sarah",
            username = "sarah",
            avatarUrl = "https://i.pravatar.cc/150?img=44",
            storyImageUrl = "https://images.unsplash.com/photo-1493246507139-91e8fad9978e?auto=format&fit=crop&w=1080&q=80",
            storyCaption = "Reflections and morning tea by the bay 🍵🌊",
            timeAgo = "2h",
            isSeen = false,
            mediaType = "video",
            durationSeconds = 15,
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            thumbnailUrl = "https://images.unsplash.com/photo-1493246507139-91e8fad9978e?auto=format&fit=crop&w=1080&q=80"
        ),
        Story(
            id = "story-john",
            username = "john",
            avatarUrl = "https://i.pravatar.cc/150?img=33",
            storyImageUrl = "https://images.unsplash.com/photo-1517841905240-472988babdf9?auto=format&fit=crop&w=1080&q=80",
            storyCaption = "New gallery exhibition opening tonight! 🎨",
            timeAgo = "4h",
            isSeen = false
        ),
        Story(
            id = "story-mia",
            username = "mia",
            avatarUrl = "https://i.pravatar.cc/150?img=47",
            storyImageUrl = "https://images.unsplash.com/photo-1470770841072-f978cf4d019e?auto=format&fit=crop&w=1080&q=80",
            storyCaption = "Cabin fires and cozy wool blankets 🪵🔥",
            timeAgo = "5h",
            isSeen = false,
            mediaType = "video",
            durationSeconds = 15,
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
            thumbnailUrl = "https://images.unsplash.com/photo-1470770841072-f978cf4d019e?auto=format&fit=crop&w=1080&q=80"
        ),
        Story(
            id = "story-elena",
            username = "elena.design",
            avatarUrl = "https://i.pravatar.cc/150?img=20",
            storyImageUrl = "https://images.unsplash.com/photo-1469474968028-56623f02e42e?auto=format&fit=crop&w=1080&q=80",
            storyCaption = "Wildflowers in the canyon 🌸",
            timeAgo = "7h",
            isSeen = false
        )
    )

    private val initialSuggested = listOf(
        SuggestedUser("s1", "creative_lens", "Elena Rostova", "https://i.pravatar.cc/150?img=20", "Suggested for you"),
        SuggestedUser("s2", "wanderlust_mark", "Mark Stevens", "https://i.pravatar.cc/150?img=60", "Followed by alex + 3 others"),
        SuggestedUser("s3", "urban_minimal", "Kai Tanaka", "https://i.pravatar.cc/150?img=68", "New to InstaIndi"),
        SuggestedUser("s4", "foodie_chloe", "Chloe Martin", "https://i.pravatar.cc/150?img=32", "Popular creator")
    )

    private val initialArchivedStories = listOf(
        ArchivedStory("arch-1", "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=800&q=80", "Sunday morning walk along the coastline 🌊", "Oct 24"),
        ArchivedStory("arch-2", "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&w=800&q=80", "Sunrise over mountain horizons 🏔️", "Oct 20"),
        ArchivedStory("arch-3", "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?auto=format&fit=crop&w=800&q=80", "Artisanal roast & slow mornings ☕", "Oct 15"),
        ArchivedStory("arch-4", "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=800&q=80", "Hidden courtyard architectural views 🏛️", "Oct 10"),
        ArchivedStory("arch-5", "https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=800&q=80", "Deep into the misty evergreen forest 🌲", "Sep 28")
    )

    private val initialHighlights = listOf(
        StoryHighlight(
            id = "hl-1",
            title = "Travel ✈️",
            coverImageUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=300&q=80",
            storyIds = listOf("arch-1", "arch-2"),
            stories = listOf(initialArchivedStories[0], initialArchivedStories[1])
        ),
        StoryHighlight(
            id = "hl-2",
            title = "Nature 🌿",
            coverImageUrl = "https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=300&q=80",
            storyIds = listOf("arch-5", "arch-2"),
            stories = listOf(initialArchivedStories[4], initialArchivedStories[1])
        ),
        StoryHighlight(
            id = "hl-3",
            title = "Vibes ✨",
            coverImageUrl = "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?auto=format&fit=crop&w=300&q=80",
            storyIds = listOf("arch-3", "arch-4"),
            stories = listOf(initialArchivedStories[2], initialArchivedStories[3])
        ),
        StoryHighlight(
            id = "hl-4",
            title = "City 🏙️",
            coverImageUrl = "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=300&q=80",
            storyIds = listOf("arch-4", "arch-1"),
            stories = listOf(initialArchivedStories[3], initialArchivedStories[0])
        )
    )

    private val initialActivities: List<ActivityItem>
        get() {
            val now = System.currentTimeMillis()
            val hour = 3_600_000L
            val day = 86_400_000L
            return listOf(
                ActivityItem("act-1", ActivityType.LIKE, "sarah", "https://i.pravatar.cc/150?img=44", "liked your photo.", "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=300&q=80", null, "2h ago", "Today", timestampMillis = now - 2 * hour),
                ActivityItem("act-2", ActivityType.MENTION, "alex", "https://i.pravatar.cc/150?img=15", "mentioned you in a comment:", "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&w=300&q=80", "@your_username this perspective is breathtaking! 🏔️", "4h ago", "Today", timestampMillis = now - 4 * hour),
                ActivityItem("act-3", ActivityType.COMMENT, "elena.design", "https://i.pravatar.cc/150?img=20", "commented: 'Love the subtle natural lighting ✨'", "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?auto=format&fit=crop&w=300&q=80", "Love the subtle natural lighting ✨", "5h ago", "Today", timestampMillis = now - 5 * hour),
                ActivityItem("act-4", ActivityType.FOLLOW, "wanderlust_mark", "https://i.pravatar.cc/150?img=60", "started following you.", null, null, "1d ago", "Yesterday", isFollowing = false, timestampMillis = now - 26 * hour),
                ActivityItem("act-5", ActivityType.LIKE, "foodie_chloe", "https://i.pravatar.cc/150?img=32", "liked your reel.", "https://images.unsplash.com/photo-1469474968028-56623f02e42e?auto=format&fit=crop&w=300&q=80", null, "1d ago", "Yesterday", timestampMillis = now - 30 * hour),
                ActivityItem("act-6", ActivityType.MENTION, "mia", "https://i.pravatar.cc/150?img=47", "tagged you in a post: 'Exploring with @your_username'", "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=300&q=80", null, "3d ago", "This week", timestampMillis = now - 3 * day),
                ActivityItem("act-7", ActivityType.LIKE, "urban_minimal", "https://i.pravatar.cc/150?img=68", "liked your comment: 'Incredible angles!'", null, null, "4d ago", "This week", timestampMillis = now - 4 * day),
                ActivityItem("act-8", ActivityType.FOLLOW, "creative_lens", "https://i.pravatar.cc/150?img=20", "started following you.", null, null, "2w ago", "Earlier", isFollowing = true, timestampMillis = now - 14 * day)
            )
        }

    private val initialReels = listOf(
        Reel(
            id = "reel-1",
            authorUsername = "sarah",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=44",
            videoThumbnailUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1080&q=80",
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            durationSeconds = 15,
            caption = "Sunset cliff jump in Amalfi 🌊 Wait for the splash! #travel #reels #ocean",
            audioTitle = "Original Audio - sarah • Trending",
            likesCount = 2450,
            commentsCount = 84,
            isLiked = false,
            isFollowing = true,
            comments = listOf(
                Comment("rc1", "alex", "https://i.pravatar.cc/150?img=15", "That water looks insane! 🌊🔥", "20m ago", 12),
                Comment("rc2", "john", "https://i.pravatar.cc/150?img=33", "Timing was absolute perfection 👏", "10m ago", 5)
            )
        ),
        Reel(
            id = "reel-2",
            authorUsername = "alex",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=15",
            videoThumbnailUrl = "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&w=1080&q=80",
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            durationSeconds = 15,
            caption = "Epic drone flight through alpine fog 🏔️☁️ #drone #mountains #wanderlust",
            audioTitle = "Hans Zimmer - Interstellar Theme (Aesthetic Remix)",
            likesCount = 18900,
            commentsCount = 412,
            isLiked = false,
            isFollowing = false,
            comments = listOf(
                Comment("rc3", "sarah", "https://i.pravatar.cc/150?img=44", "Cinematography on point! What drone? 🛸", "1h ago", 34),
                Comment("rc4", "mia", "https://i.pravatar.cc/150?img=47", "Literally gave me goosebumps ✨", "40m ago", 19)
            )
        ),
        Reel(
            id = "reel-3",
            authorUsername = "mia",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=47",
            videoThumbnailUrl = "https://images.unsplash.com/photo-1470770841072-f978cf4d019e?auto=format&fit=crop&w=1080&q=80",
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
            durationSeconds = 60,
            caption = "Cozy cabin life during first winter snowfall ❄️🪵☕ #cozy #winter #cabin",
            audioTitle = "Lofi Beats - Snowfall Nights (Loop)",
            likesCount = 8320,
            commentsCount = 195,
            isLiked = false,
            isFollowing = true,
            comments = listOf(
                Comment("rc5", "elena.design", "https://i.pravatar.cc/150?img=20", "Dream cabin setup! 🪵☕", "3h ago", 8)
            )
        ),
        Reel(
            id = "reel-4",
            authorUsername = "john",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=33",
            videoThumbnailUrl = "https://images.unsplash.com/photo-1517841905240-472988babdf9?auto=format&fit=crop&w=1080&q=80",
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoy.mp4",
            durationSeconds = 15,
            caption = "Street photography in Shinjuku, Tokyo 🇯🇵 neon glow reflections #tokyo #streetphotography",
            audioTitle = "City Pop Tokyo - Midnight Runner",
            likesCount = 31200,
            commentsCount = 640,
            isLiked = false,
            isFollowing = false,
            comments = listOf(
                Comment("rc6", "alex", "https://i.pravatar.cc/150?img=15", "Tokyo night rain hits different 🌧️", "2h ago", 45)
            )
        ),
        Reel(
            id = "reel-5",
            authorUsername = "elena.design",
            authorAvatarUrl = "https://i.pravatar.cc/150?img=20",
            videoThumbnailUrl = "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=1080&q=80",
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerMeltdowns.mp4",
            durationSeconds = 15,
            caption = "3 minimal workspace upgrades that transformed my productivity ✨💻 #desksetup #workspace",
            audioTitle = "Chill Lo-Fi - Morning Study Session",
            likesCount = 14200,
            commentsCount = 329,
            isLiked = false,
            isFollowing = false,
            comments = listOf(
                Comment("rc7", "sarah", "https://i.pravatar.cc/150?img=44", "Where is the lamp from? 😍", "5h ago", 14)
            )
        )
    )

    private val initialConversations = listOf(
        Conversation(
            id = "conv-sarah",
            participantUsername = "sarah",
            participantName = "Sarah Jenkins",
            participantAvatarUrl = "https://i.pravatar.cc/150?img=44",
            isOnline = true,
            lastMessage = "Are we still catching sunset at the bay today? 🌅",
            lastMessageTime = "12m ago",
            unreadCount = 2,
            messages = listOf(
                DirectMessage("m1", "sarah", "Hey! How was your weekend trip?", "10:30 AM", false, isSeen = true, readStatus = true),
                DirectMessage("m2", "your_username", "It was incredible! Took so many mountain photos 🏔️", "10:32 AM", true, isSeen = true, readStatus = true),
                DirectMessage("m3", "sarah", "Saw the story, looked surreal ✨", "10:35 AM", false, isSeen = true, readStatus = true),
                DirectMessage("m4", "sarah", "Are we still catching sunset at the bay today? 🌅", "12m ago", false, isSeen = false, readStatus = false)
            )
        ),
        Conversation(
            id = "conv-alex",
            participantUsername = "alex",
            participantName = "Alex Rivera",
            participantAvatarUrl = "https://i.pravatar.cc/150?img=15",
            isOnline = true,
            lastMessage = "Let's plan the photography trip next month! 📷",
            lastMessageTime = "1h ago",
            unreadCount = 0,
            messages = listOf(
                DirectMessage("m5", "alex", "Yo! Did you see the new drone footage?", "Yesterday", false, isSeen = true, readStatus = true),
                DirectMessage("m6", "your_username", "Yeah that perspective over the ridge is insane 🔥", "Yesterday", true, isSeen = true, readStatus = true),
                DirectMessage("m7", "alex", "Let's plan the photography trip next month! 📷", "1h ago", false, isSeen = true, readStatus = true)
            )
        ),
        Conversation(
            id = "conv-john",
            participantUsername = "john",
            participantName = "John Miller",
            participantAvatarUrl = "https://i.pravatar.cc/150?img=33",
            isOnline = false,
            lastMessage = "Did you check out the new photo gallery downtown?",
            lastMessageTime = "2h ago",
            unreadCount = 0,
            messages = listOf(
                DirectMessage("m8", "john", "Hey! There's an urban minimalism exhibit opening Thursday", "2h ago", false, isSeen = true, readStatus = true),
                DirectMessage("m9", "john", "Did you check out the new photo gallery downtown?", "2h ago", false, isSeen = true, readStatus = true)
            )
        ),
        Conversation(
            id = "conv-mia",
            participantUsername = "mia",
            participantName = "Mia Thorne",
            participantAvatarUrl = "https://i.pravatar.cc/150?img=47",
            isOnline = true,
            lastMessage = "Sending the alpine cabin coordinates now 📍🌲",
            lastMessageTime = "5h ago",
            unreadCount = 0,
            messages = listOf(
                DirectMessage("m10", "your_username", "Mia, which cabin in Dolomites did you stay at?", "6h ago", true, isSeen = true, readStatus = true),
                DirectMessage("m11", "mia", "Sending the alpine cabin coordinates now 📍🌲", "5h ago", false, isSeen = true, readStatus = true)
            )
        ),
        Conversation(
            id = "conv-elena",
            participantUsername = "elena.design",
            participantName = "Elena Rostova",
            participantAvatarUrl = "https://i.pravatar.cc/150?img=20",
            isOnline = false,
            lastMessage = "Thanks for the feedback on the minimal setup! ✨",
            lastMessageTime = "1d ago",
            unreadCount = 0,
            messages = listOf(
                DirectMessage("m12", "elena.design", "Thanks for the feedback on the minimal setup! ✨", "1d ago", false, isSeen = true, readStatus = true)
            )
        )
    )

    private val allPostsRaw = MutableStateFlow(initialPosts)
    private val allStoriesRaw = MutableStateFlow(initialStories)
    private val allReelsRaw = MutableStateFlow(initialReels)
    private val allActivitiesRaw = MutableStateFlow(initialActivities)
    private val allConversationsRaw = MutableStateFlow(initialConversations)
    private val allSuggestedRaw = MutableStateFlow(initialSuggested)

    private val _posts = MutableStateFlow(initialPosts)
    val posts: StateFlow<List<Post>> = _posts.asStateFlow()

    private val _stories = MutableStateFlow(initialStories)
    val stories: StateFlow<List<Story>> = _stories.asStateFlow()

    private val _archivedStories = MutableStateFlow(initialArchivedStories)
    val archivedStories: StateFlow<List<ArchivedStory>> = _archivedStories.asStateFlow()

    private val _suggested = MutableStateFlow(initialSuggested)
    val suggested: StateFlow<List<SuggestedUser>> = _suggested.asStateFlow()

    private val _activities = MutableStateFlow(initialActivities)
    val activities: StateFlow<List<ActivityItem>> = _activities.asStateFlow()

    private val _reels = MutableStateFlow(initialReels)
    val reels: StateFlow<List<Reel>> = _reels.asStateFlow()

    private val _conversations = MutableStateFlow(initialConversations)
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _blockedUsernames = MutableStateFlow<Set<String>>(emptySet())
    val blockedUsernames: StateFlow<Set<String>> = _blockedUsernames.asStateFlow()

    private val allStoryReactionsRaw = MutableStateFlow<Map<String, List<StoryReaction>>>(emptyMap())
    private val _storyReactionsByStoryId = MutableStateFlow<Map<String, List<StoryReaction>>>(emptyMap())
    val storyReactionsByStoryId: StateFlow<Map<String, List<StoryReaction>>> = _storyReactionsByStoryId.asStateFlow()

    private val _postProfileVisits = MutableStateFlow<Map<String, Int>>(emptyMap())
    val postProfileVisits: StateFlow<Map<String, Int>> = _postProfileVisits.asStateFlow()

    private val _postImpressionDeltas = MutableStateFlow<Map<String, Int>>(emptyMap())
    val postImpressionDeltas: StateFlow<Map<String, Int>> = _postImpressionDeltas.asStateFlow()

    private val _highlights = MutableStateFlow(initialHighlights)
    val highlights: StateFlow<List<StoryHighlight>> = _highlights.asStateFlow()

    private val _trendingAudioTracks = MutableStateFlow(DEFAULT_TRENDING_AUDIO_TRACKS)
    val trendingAudioTracks: StateFlow<List<AudioTrack>> = _trendingAudioTracks.asStateFlow()

    private val _localAudioTracks = MutableStateFlow(DEFAULT_LOCAL_AUDIO_TRACKS)
    val localAudioTracks: StateFlow<List<AudioTrack>> = _localAudioTracks.asStateFlow()

    private val _userProfile = MutableStateFlow(UserProfile(highlights = initialHighlights))
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private fun refreshFilteredContent() {
        val blockedLower = _blockedUsernames.value.map { it.lowercase() }.toSet()
        _posts.value = allPostsRaw.value
            .filterNot { blockedLower.contains(it.authorName.lowercase()) }
            .map { post ->
                post.copy(comments = post.comments.filterNot { blockedLower.contains(it.authorName.lowercase()) })
            }
        val now = System.currentTimeMillis()
        _stories.value = allStoriesRaw.value
            .filterNot { blockedLower.contains(it.username.lowercase()) }
            .filter { !it.isExpired(now) }
        _reels.value = allReelsRaw.value
            .filterNot { blockedLower.contains(it.authorUsername.lowercase()) }
            .map { reel ->
                reel.copy(comments = reel.comments.filterNot { blockedLower.contains(it.authorName.lowercase()) })
            }
        _activities.value = allActivitiesRaw.value.filterNot { blockedLower.contains(it.username.lowercase()) }
        _suggested.value = allSuggestedRaw.value.filterNot { blockedLower.contains(it.username.lowercase()) }
        _conversations.value = allConversationsRaw.value.filterNot { blockedLower.contains(it.participantUsername.lowercase()) }
        _storyReactionsByStoryId.value = allStoryReactionsRaw.value.mapValues { (_, reactions) ->
            reactions.filterNot { blockedLower.contains(it.senderUsername.trim().lowercase()) }
        }
    }

    @Volatile
    private var remoteLikedMap: Map<String, Boolean> = emptyMap()

    @Volatile
    private var remoteCounterMap: Map<String, Int> = emptyMap()

    init {
        // Observe Room liked posts to keep liked posts state in sync across app launches
        scope.launch {
            database?.likedPostDao()?.getLikedPostIds()?.collect { likedIds ->
                val set = likedIds.toSet()
                val likedOverride = remoteLikedMap
                val counterOverride = remoteCounterMap
                allPostsRaw.update { posts ->
                    posts.map { post ->
                        val shouldBeLiked = likedOverride[post.id] ?: set.contains(post.id)
                        val remoteCount = counterOverride[post.id]
                        val nextCount = when {
                            remoteCount != null -> remoteCount.coerceAtLeast(0)
                            post.isLiked != shouldBeLiked -> {
                                val diff = if (shouldBeLiked) 1 else -1
                                (post.likesCount + diff).coerceAtLeast(0)
                            }
                            else -> post.likesCount
                        }
                        if (post.isLiked != shouldBeLiked || post.likesCount != nextCount) {
                            post.copy(
                                isLiked = shouldBeLiked,
                                likesCount = nextCount
                            )
                        } else post
                    }
                }
                refreshFilteredContent()
            }
        }

        // Observe Room saved posts to keep bookmarks persistent in Room across app launches
        scope.launch {
            database?.savedPostDao()?.getSavedPostIds()?.collect { savedIds ->
                val set = savedIds.toSet()
                allPostsRaw.update { posts ->
                    posts.map { post ->
                        val shouldBeSaved = set.contains(post.id)
                        if (post.isSaved != shouldBeSaved) {
                            post.copy(isSaved = shouldBeSaved)
                        } else post
                    }
                }
                refreshFilteredContent()
            }
        }

        // Observe Room blocked users to keep blocked users state in sync
        scope.launch {
            database?.blockedUserDao()?.getBlockedUsernames()?.collect { blockedList ->
                _blockedUsernames.value = blockedList.toSet()
                refreshFilteredContent()
            }
        }

        // Observe Room private messages to keep conversations in sync and seed initial messages
        scope.launch {
            val db = database ?: return@launch
            db.messageDao().getAllMessages().collect { entities ->
                if (entities.isEmpty()) {
                    val initialEntities = initialConversations.flatMap { conv ->
                        conv.messages.map { msg ->
                            MessageEntity(
                                id = msg.id,
                                conversationId = conv.id,
                                senderUsername = msg.senderUsername,
                                text = msg.text,
                                timestamp = System.currentTimeMillis(),
                                timeFormatted = msg.timestamp,
                                isMe = msg.isMe,
                                readStatus = msg.readStatus
                            )
                        }
                    }
                    db.messageDao().insertMessages(initialEntities)
                } else {
                    val grouped = entities.groupBy { it.conversationId }
                    allConversationsRaw.update { list ->
                        list.map { conv ->
                            val convMsgs = grouped[conv.id]?.sortedBy { it.timestamp }
                            if (!convMsgs.isNullOrEmpty()) {
                                val existingById = conv.messages.associateBy { it.id }
                                val mappedMsgs = convMsgs.map { entity ->
                                    val (decodedText, decodedSharedPost) = SharedPostMessageCodec.decodeWirePayload(entity.text)
                                    val existing = existingById[entity.id]
                                    DirectMessage(
                                        id = entity.id,
                                        senderUsername = entity.senderUsername,
                                        text = decodedText,
                                        timestamp = entity.timeFormatted,
                                        isMe = entity.isMe,
                                        isSeen = entity.readStatus,
                                        readStatus = entity.readStatus,
                                        isEncrypted = existing?.isEncrypted ?: true,
                                        encryptionVersion = existing?.encryptionVersion ?: "e2ee-v1",
                                        ciphertextPreview = existing?.ciphertextPreview ?: "",
                                        sharedPost = decodedSharedPost ?: existing?.sharedPost,
                                        reactions = existing?.reactions ?: emptyMap()
                                    )
                                }
                                val lastMapped = mappedMsgs.last()
                                conv.copy(
                                    lastMessage = lastMapped.text,
                                    lastMessageTime = lastMapped.timestamp,
                                    messages = mappedMsgs
                                )
                            } else conv
                        }
                    }
                    refreshFilteredContent()
                }
            }
        }

        // Observe Room user profile changes to keep profile state in sync across app launches
        scope.launch {
            database?.userProfileDao()?.getUserProfile()?.collect { entity ->
                if (entity != null) {
                    _userProfile.update { current ->
                        current.copy(
                            displayName = entity.displayName,
                            bio = entity.bio,
                            avatarUrl = entity.avatarUrl,
                            website = entity.website
                        )
                    }
                }
            }
        }

        // Observe Room story highlights to keep pinned highlights permanently in sync across app launches
        scope.launch {
            val db = database ?: return@launch
            db.highlightDao().getAllHighlights().collect { entities ->
                if (entities.isEmpty()) {
                    val defaultEntities = initialHighlights.map { hl ->
                        HighlightEntity(
                            id = hl.id,
                            title = hl.title,
                            coverImageUrl = hl.coverImageUrl,
                            storyIdsCsv = hl.storyIds.joinToString(","),
                            createdAt = hl.createdAt
                        )
                    }
                    db.highlightDao().insertHighlights(defaultEntities)
                } else {
                    val archivedMap = _archivedStories.value.associateBy { it.id }
                    val mapped = entities.map { entity ->
                        val ids = entity.storyIdsCsv.split(",").filter { it.isNotBlank() }
                        val matchedStories = ids.mapNotNull { archivedMap[it] }.ifEmpty {
                            listOf(ArchivedStory(id = "arch-${entity.id}", imageUrl = entity.coverImageUrl, caption = entity.title))
                        }
                        StoryHighlight(
                            id = entity.id,
                            title = entity.title,
                            coverImageUrl = entity.coverImageUrl,
                            storyIds = ids,
                            stories = matchedStories,
                            createdAt = entity.createdAt
                        )
                    }
                    _highlights.value = mapped
                    _userProfile.update { it.copy(highlights = mapped) }
                }
            }
        }
    }

    fun updateProfile(displayName: String, bio: String, avatarUrl: String? = null) {
        val trimmedName = displayName.trim().ifBlank { _userProfile.value.displayName }
        val trimmedBio = bio.trim()
        val resolvedAvatar = avatarUrl?.trim()?.takeIf { it.isNotBlank() } ?: _userProfile.value.avatarUrl
        _userProfile.update { current ->
            current.copy(
                displayName = trimmedName,
                bio = trimmedBio,
                avatarUrl = resolvedAvatar
            )
        }
        scope.launch {
            database?.userProfileDao()?.saveUserProfile(
                UserProfileEntity(
                    username = _userProfile.value.username,
                    displayName = trimmedName,
                    bio = trimmedBio,
                    avatarUrl = resolvedAvatar,
                    website = _userProfile.value.website
                )
            )
        }
    }

    fun refreshFeed() {
        allPostsRaw.update { current ->
            current.map { post ->
                if (post.timeAgo == "Just now") post.copy(timeAgo = "1m ago") else post
            }
        }
        refreshFilteredContent()
    }

    fun syncRemoteFeedPosts(remotePosts: List<Post>): Int {
        if (remotePosts.isEmpty()) {
            refreshFilteredContent()
            return 0
        }
        var addedOrUpdatedCount = 0
        allPostsRaw.update { current ->
            val currentById = current.associateBy { it.id }
            val remoteIds = remotePosts.map { it.id }.toSet()
            val mergedRemote = remotePosts.map { remote ->
                val existing = currentById[remote.id]
                if (existing == null) {
                    addedOrUpdatedCount++
                    remote
                } else {
                    val merged = remote.copy(
                        isSaved = existing.isSaved,
                        comments = existing.comments.ifEmpty { remote.comments }
                    )
                    if (merged != existing) addedOrUpdatedCount++
                    merged
                }
            }
            val remainingLocal = current.filterNot { remoteIds.contains(it.id) }
            mergedRemote + remainingLocal
        }
        refreshFilteredContent()
        return addedOrUpdatedCount
    }

    fun searchPostsByHashtag(rawHashtag: String): List<Post> {
        val cleanTag = Post.normalizeHashtag(rawHashtag)
        if (cleanTag.isEmpty()) return emptyList()
        return _posts.value.filter { post ->
            post.effectiveHashtags().any { it == cleanTag }
        }
    }

    fun archiveStory(story: Story, dateFormatted: String = "Today") {
        val archived = ArchivedStory(
            id = "arch-${UUID.randomUUID().toString().take(6)}",
            imageUrl = story.storyImageUrl,
            caption = story.storyCaption,
            dateFormatted = dateFormatted,
            timestamp = System.currentTimeMillis()
        )
        _archivedStories.update { listOf(archived) + it }
    }

    fun reshareArchivedStory(archivedStory: ArchivedStory) {
        val newStory = Story(
            id = "story-user-${System.currentTimeMillis()}",
            username = "Your Story",
            avatarUrl = _userProfile.value.avatarUrl,
            storyImageUrl = archivedStory.imageUrl,
            storyCaption = archivedStory.caption.ifBlank { "Memory from ${archivedStory.dateFormatted} ✨" },
            timeAgo = "Just now",
            isSeen = false,
            isOwnStory = true
        )
        val now = System.currentTimeMillis()
        allStoriesRaw.update { current ->
            listOf(newStory) + current.filter { !it.isExpired(now) }
        }
        refreshFilteredContent()
    }

    fun addStory(
        imageUrl: String,
        caption: String = "",
        mediaType: String = "photo",
        durationSeconds: Int = 5,
        filterName: String = "Normal",
        storyId: String = "story-user-${System.currentTimeMillis()}",
        userId: String = "",
        syncedToCloud: Boolean = false
    ): Story {
        val now = System.currentTimeMillis()
        val normalizedType = if (mediaType.equals("video", ignoreCase = true)) "video" else "photo"
        val clampedDuration = durationSeconds.coerceIn(1, 15)
        val newStory = Story(
            id = storyId,
            username = "Your Story",
            avatarUrl = _userProfile.value.avatarUrl,
            storyImageUrl = imageUrl,
            storyCaption = caption,
            timeAgo = "Just now",
            isSeen = false,
            isOwnStory = true,
            createdAt = now,
            expiresAt = now + 24 * 60 * 60 * 1000L,
            mediaType = normalizedType,
            durationSeconds = clampedDuration,
            filterName = filterName,
            userId = userId,
            syncedToCloud = syncedToCloud,
            videoUrl = if (normalizedType == "video") imageUrl else "",
            thumbnailUrl = if (normalizedType == "video") "" else imageUrl
        )
        allStoriesRaw.update { current ->
            listOf(newStory) + current.filter { !it.isExpired(now) }
        }
        archiveStory(newStory, "Today")
        refreshFilteredContent()
        return newStory
    }

    fun markStorySynced(storyId: String, userId: String) {
        allStoriesRaw.update { list ->
            list.map { story ->
                if (story.id == storyId) story.copy(userId = userId, syncedToCloud = true) else story
            }
        }
        refreshFilteredContent()
    }

    fun syncRemoteStories(remoteStories: List<Story>) {
        val now = System.currentTimeMillis()
        val activeRemote = remoteStories.filter { !it.isExpired(now) }
        val existingById = allStoriesRaw.value.associateBy { it.id }
        val remoteIds = activeRemote.map { it.id }.toSet()

        val mergedRemote = activeRemote.map { remote ->
            val existing = existingById[remote.id]
            remote.copy(
                isSeen = existing?.isSeen ?: remote.isSeen,
                syncedToCloud = true
            )
        }

        // Preserve local seed stories and unsynced local captures that aren't superseded by remote IDs
        val localPreserved = allStoriesRaw.value.filter { local ->
            !local.isExpired(now) &&
                !local.syncedToCloud &&
                !remoteIds.contains(local.id) &&
                !(local.isOwnStory && mergedRemote.any { it.isOwnStory })
        }

        allStoriesRaw.value = (mergedRemote + localPreserved)
            .sortedWith(compareByDescending<Story> { it.isOwnStory }.thenByDescending { it.createdAt })
        refreshFilteredContent()
    }

    fun pruneExpiredStories(now: Long = System.currentTimeMillis()) {
        allStoriesRaw.update { current ->
            current.filterNot { it.isExpired(now) }
        }
        refreshFilteredContent()
    }

    fun deleteStory(storyId: String) {
        allStoriesRaw.update { current ->
            current.filterNot { it.id == storyId }
        }
        refreshFilteredContent()
    }

    fun hasActiveOwnStory(): Boolean {
        val now = System.currentTimeMillis()
        return _stories.value.any { it.isOwnStory && !it.isExpired(now) }
    }

    fun addLocalStoryReaction(reaction: StoryReaction) {
        if (isUserBlocked(reaction.senderUsername)) return
        allStoryReactionsRaw.update { current ->
            val existing = current[reaction.storyId].orEmpty()
            val updated = (listOf(reaction) + existing.filterNot { it.id == reaction.id })
                .sortedByDescending { it.createdAt }
            current + (reaction.storyId to updated)
        }
        refreshFilteredContent()
    }

    fun markStoryReactionSynced(storyId: String, reactionId: String) {
        allStoryReactionsRaw.update { current ->
            val list = current[storyId] ?: return@update current
            current + (storyId to list.map { if (it.id == reactionId) it.copy(syncedToCloud = true) else it })
        }
        refreshFilteredContent()
    }

    fun syncRemoteStoryReactions(storyId: String, remoteReactions: List<StoryReaction>) {
        allStoryReactionsRaw.update { current ->
            val remoteIds = remoteReactions.map { it.id }.toSet()
            val unsyncedLocal = current[storyId].orEmpty()
                .filter { !it.syncedToCloud && !remoteIds.contains(it.id) }
            val merged = (remoteReactions.map { it.copy(syncedToCloud = true) } + unsyncedLocal)
                .sortedByDescending { it.createdAt }
            current + (storyId to merged)
        }
        refreshFilteredContent()
    }

    fun shareArchivedStoryAsPost(archivedStory: ArchivedStory, caption: String = ""): Post {
        val finalCaption = if (caption.isNotBlank()) caption else "Memory from ${archivedStory.dateFormatted} ✨ #archive #memories"
        return addPost(
            imageUrl = archivedStory.imageUrl,
            caption = finalCaption,
            location = "Archive Memories"
        )
    }

    fun toggleLike(postId: String) {
        val target = allPostsRaw.value.firstOrNull { it.id == postId }
        if (target != null && isUserBlocked(target.authorName)) return
        val newLiked = target?.isLiked?.not() ?: true
        val newCount = if (target != null) {
            if (newLiked) target.likesCount + 1 else (target.likesCount - 1).coerceAtLeast(0)
        } else 1
        if (remoteLikedMap.containsKey(postId)) {
            remoteLikedMap = remoteLikedMap + (postId to newLiked)
        }
        if (remoteCounterMap.containsKey(postId)) {
            remoteCounterMap = remoteCounterMap + (postId to newCount)
        }
        allPostsRaw.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    val updatedCount = if (newLiked) post.likesCount + 1 else (post.likesCount - 1).coerceAtLeast(0)
                    post.copy(isLiked = newLiked, likesCount = updatedCount)
                } else post
            }
        }
        refreshFilteredContent()
        scope.launch {
            if (newLiked) {
                database?.likedPostDao()?.insertLikedPost(LikedPostEntity(postId = postId))
            } else {
                database?.likedPostDao()?.deleteLikedPost(postId)
            }
        }
    }

    fun doubleTapLike(postId: String) {
        val target = allPostsRaw.value.firstOrNull { it.id == postId }
        if (target != null && isUserBlocked(target.authorName)) return
        if (target != null && !target.isLiked) {
            val newCount = target.likesCount + 1
            if (remoteLikedMap.containsKey(postId)) {
                remoteLikedMap = remoteLikedMap + (postId to true)
            }
            if (remoteCounterMap.containsKey(postId)) {
                remoteCounterMap = remoteCounterMap + (postId to newCount)
            }
            allPostsRaw.update { list ->
                list.map { post ->
                    if (post.id == postId) {
                        post.copy(isLiked = true, likesCount = post.likesCount + 1)
                    } else post
                }
            }
            refreshFilteredContent()
            scope.launch {
                database?.likedPostDao()?.insertLikedPost(LikedPostEntity(postId = postId))
            }
        }
    }

    fun reconcileRemoteLikes(
        likedMap: Map<String, Boolean>,
        counterMap: Map<String, Int>
    ) {
        remoteLikedMap = likedMap
        remoteCounterMap = counterMap
        allPostsRaw.update { list ->
            list.map { post ->
                val remoteLiked = likedMap[post.id]
                val remoteCount = counterMap[post.id]
                if (remoteLiked == null && remoteCount == null) {
                    post
                } else {
                    val nextLiked = remoteLiked ?: post.isLiked
                    val nextCount = when {
                        remoteCount != null -> remoteCount.coerceAtLeast(0)
                        remoteLiked != null && remoteLiked != post.isLiked -> {
                            val diff = if (remoteLiked) 1 else -1
                            (post.likesCount + diff).coerceAtLeast(0)
                        }
                        else -> post.likesCount
                    }
                    if (post.isLiked != nextLiked || post.likesCount != nextCount) {
                        post.copy(isLiked = nextLiked, likesCount = nextCount)
                    } else post
                }
            }
        }
        refreshFilteredContent()
        if (likedMap.isNotEmpty() && database != null) {
            scope.launch {
                val dao = database.likedPostDao()
                for ((pid, liked) in likedMap) {
                    if (liked) {
                        dao.insertLikedPost(LikedPostEntity(postId = pid))
                    } else {
                        dao.deleteLikedPost(pid)
                    }
                }
            }
        }
    }

    fun toggleSave(postId: String) {
        val target = allPostsRaw.value.firstOrNull { it.id == postId }
        val newSaved = target?.isSaved?.not() ?: true
        allPostsRaw.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    post.copy(isSaved = newSaved)
                } else post
            }
        }
        refreshFilteredContent()
        scope.launch {
            if (newSaved) {
                database?.savedPostDao()?.insertSavedPost(SavedPostEntity(postId = postId))
            } else {
                database?.savedPostDao()?.deleteSavedPost(postId)
            }
        }
    }

    fun addComment(
        postId: String,
        commentText: String,
        commentId: String = UUID.randomUUID().toString(),
        userId: String = "",
        syncedToCloud: Boolean = false
    ): Comment? {
        if (commentText.isBlank()) return null
        val target = allPostsRaw.value.firstOrNull { it.id == postId }
        if (target != null && isUserBlocked(target.authorName)) return null
        val newComment = Comment(
            id = commentId,
            authorName = _userProfile.value.username,
            authorAvatarUrl = _userProfile.value.avatarUrl,
            text = commentText.trim(),
            timeAgo = "Just now",
            userId = userId,
            syncedToCloud = syncedToCloud,
            postId = postId
        )
        allPostsRaw.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    post.copy(comments = post.comments + newComment)
                } else post
            }
        }
        refreshFilteredContent()
        return newComment
    }

    fun markCommentSynced(postId: String, commentId: String, userId: String) {
        allPostsRaw.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    post.copy(
                        comments = post.comments.map { c ->
                            if (c.id == commentId) c.copy(userId = userId, syncedToCloud = true) else c
                        }
                    )
                } else post
            }
        }
        refreshFilteredContent()
    }

    fun syncRemoteComments(postId: String, remoteComments: List<Comment>) {
        allPostsRaw.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    val existingById = post.comments.associateBy { it.id }
                    val remoteById = remoteComments.associateBy { it.id }
                    val localPreserved = post.comments.filter {
                        !it.syncedToCloud && !remoteById.containsKey(it.id)
                    }
                    val mergedRemote = remoteComments.map { remote ->
                        val existing = existingById[remote.id]
                        remote.copy(
                            isLiked = existing?.isLiked ?: false,
                            userReaction = existing?.userReaction,
                            syncedToCloud = true,
                            postId = remote.postId.ifBlank { postId }
                        )
                    }
                    post.copy(comments = localPreserved + mergedRemote)
                } else post
            }
        }
        refreshFilteredContent()
    }

    fun toggleCommentLike(postId: String, commentId: String): Comment? {
        var updatedComment: Comment? = null
        allPostsRaw.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    val updated = post.comments.map { comment ->
                        if (comment.id == commentId) {
                            val nextLiked = !comment.isLiked
                            val nextCount = if (nextLiked) comment.likesCount + 1 else (comment.likesCount - 1).coerceAtLeast(0)
                            val next = comment.copy(isLiked = nextLiked, likesCount = nextCount)
                            updatedComment = next
                            next
                        } else comment
                    }
                    post.copy(comments = updated)
                } else post
            }
        }
        refreshFilteredContent()
        return updatedComment
    }

    fun deleteComment(postId: String, commentId: String): Boolean {
        var removed = false
        allPostsRaw.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    val filtered = post.comments.filterNot {
                        val match = it.id == commentId
                        if (match) removed = true
                        match
                    }
                    post.copy(comments = filtered)
                } else post
            }
        }
        if (removed) refreshFilteredContent()
        return removed
    }

    fun addCommentReaction(postId: String, commentId: String, emoji: String): Comment? {
        var updatedComment: Comment? = null
        allPostsRaw.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    val updated = post.comments.map { comment ->
                        if (comment.id == commentId) {
                            val newReactions = if (comment.reactions.contains(emoji)) comment.reactions else comment.reactions + emoji
                            val next = comment.copy(reactions = newReactions, userReaction = emoji)
                            updatedComment = next
                            next
                        } else comment
                    }
                    post.copy(comments = updated)
                } else post
            }
        }
        refreshFilteredContent()
        return updatedComment
    }

    fun addReelCommentReaction(reelId: String, commentId: String, emoji: String): Comment? {
        var updatedComment: Comment? = null
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId) {
                    val updated = reel.comments.map { comment ->
                        if (comment.id == commentId) {
                            val newReactions = if (comment.reactions.contains(emoji)) comment.reactions else comment.reactions + emoji
                            val next = comment.copy(reactions = newReactions, userReaction = emoji)
                            updatedComment = next
                            next
                        } else comment
                    }
                    reel.copy(comments = updated)
                } else reel
            }
        }
        refreshFilteredContent()
        return updatedComment
    }

    fun toggleReelCommentLike(reelId: String, commentId: String): Comment? {
        var updatedComment: Comment? = null
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId) {
                    val updated = reel.comments.map { comment ->
                        if (comment.id == commentId) {
                            val nextLiked = !comment.isLiked
                            val nextCount = if (nextLiked) comment.likesCount + 1 else (comment.likesCount - 1).coerceAtLeast(0)
                            val next = comment.copy(isLiked = nextLiked, likesCount = nextCount)
                            updatedComment = next
                            next
                        } else comment
                    }
                    reel.copy(comments = updated)
                } else reel
            }
        }
        refreshFilteredContent()
        return updatedComment
    }

    fun deleteReelComment(reelId: String, commentId: String): Boolean {
        var removed = false
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId) {
                    val filtered = reel.comments.filterNot {
                        val match = it.id == commentId
                        if (match) removed = true
                        match
                    }
                    if (filtered.size != reel.comments.size) {
                        val removedDelta = reel.comments.size - filtered.size
                        reel.copy(
                            comments = filtered,
                            commentsCount = (reel.commentsCount - removedDelta).coerceAtLeast(filtered.size)
                        )
                    } else reel
                } else reel
            }
        }
        if (removed) refreshFilteredContent()
        return removed
    }

    fun toggleFollowActivity(activityId: String) {
        allActivitiesRaw.update { list ->
            list.map { item ->
                if (item.id == activityId) item.copy(isFollowing = !item.isFollowing) else item
            }
        }
        refreshFilteredContent()
    }

    fun prependRealtimeActivity(item: ActivityItem) {
        allActivitiesRaw.update { current ->
            (listOf(item) + current.filterNot { it.id == item.id })
                .sortedByDescending { it.timestampMillis }
        }
        refreshFilteredContent()
    }

    fun syncCloudNotificationsAsActivities(cloudItems: List<ActivityItem>) {
        allActivitiesRaw.update { current ->
            val cloudIds = cloudItems.map { it.id }.toSet()
            val localPreserved = current.filter { !it.syncedToCloud && !cloudIds.contains(it.id) }
            (cloudItems + localPreserved).sortedByDescending { it.timestampMillis }
        }
        refreshFilteredContent()
    }

    fun markAllActivitiesRead() {
        allActivitiesRaw.update { list ->
            list.map { if (!it.isRead) it.copy(isRead = true) else it }
        }
        refreshFilteredContent()
    }

    fun markActivityRead(activityId: String) {
        allActivitiesRaw.update { list ->
            list.map { if (it.id == activityId && !it.isRead) it.copy(isRead = true) else it }
        }
        refreshFilteredContent()
    }

    fun addLocalAudioTrack(
        title: String,
        artist: String = "Local Library",
        durationSeconds: Int = 30,
        audioUrl: String,
        genre: String = "Device Audio"
    ): AudioTrack {
        val cleanTitle = title.trim().ifBlank { "Imported Audio" }
        val existing = _localAudioTracks.value.firstOrNull {
            it.audioUrl.isNotBlank() && it.audioUrl == audioUrl
        }
        if (existing != null) return existing
        val track = AudioTrack(
            id = "local-${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            artist = artist.trim().ifBlank { "Device Library" },
            durationSeconds = durationSeconds.coerceIn(5, 600),
            audioUrl = audioUrl,
            coverUrl = _userProfile.value.avatarUrl,
            genre = genre,
            isTrending = false,
            sourceType = AudioSourceType.LOCAL,
            bpm = 110,
            usageCountLabel = "On this device"
        )
        _localAudioTracks.update { listOf(track) + it }
        return track
    }

    fun addReel(
        videoUrl: String,
        caption: String,
        audioTitle: String = "Original Audio - ${_userProfile.value.username}",
        audioUrl: String = "",
        audioStartOffsetMs: Long = 0L,
        originalAudioVolume: Float = if (audioUrl.isBlank()) 1f else 0.25f,
        musicVolume: Float = 1f
    ): Reel {
        val newReel = Reel(
            id = "reel-${UUID.randomUUID().toString().take(6)}",
            authorUsername = _userProfile.value.username,
            authorAvatarUrl = _userProfile.value.avatarUrl,
            videoThumbnailUrl = videoUrl,
            videoUrl = videoUrl,
            caption = caption,
            audioTitle = audioTitle.ifBlank { "Original Audio - ${_userProfile.value.username}" },
            likesCount = 0,
            commentsCount = 0,
            isLiked = false,
            isFollowing = true,
            audioUrl = audioUrl,
            audioStartOffsetMs = audioStartOffsetMs.coerceAtLeast(0L),
            originalAudioVolume = originalAudioVolume.coerceIn(0f, 1f),
            musicVolume = musicVolume.coerceIn(0f, 1f)
        )
        allReelsRaw.update { listOf(newReel) + it }
        refreshFilteredContent()
        return newReel
    }

    fun addPost(
        imageUrl: String,
        caption: String,
        location: String? = null,
        filter: com.example.filters.PhotoFilter = com.example.filters.PhotoFilter.ORIGINAL,
        filterIntensity: Float = 1f,
        mediaType: String = "photo",
        videoUrl: String = ""
    ): Post {
        val normalizedMedia = if (mediaType.equals("video", ignoreCase = true)) "video" else "photo"
        val resolvedVideoUrl = if (normalizedMedia == "video") videoUrl.ifBlank { imageUrl } else ""
        val resolvedCaption = caption.ifBlank { if (normalizedMedia == "video") "New video clip captured 🎥" else "New moment captured 📸" }
        val newPost = Post(
            id = "post_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            authorName = _userProfile.value.username,
            authorAvatarUrl = _userProfile.value.avatarUrl,
            imageUrl = imageUrl,
            likesCount = 0,
            isLiked = false,
            isSaved = false,
            caption = resolvedCaption,
            comments = emptyList(),
            timeAgo = "Just now",
            location = location,
            filterId = filter.id,
            filterIntensity = filterIntensity.coerceIn(0f, 1f),
            mediaType = normalizedMedia,
            videoUrl = resolvedVideoUrl,
            hashtags = Post.extractHashtags(resolvedCaption)
        )
        allPostsRaw.update { listOf(newPost) + it }
        refreshFilteredContent()
        _userProfile.update { it.copy(postsCount = it.postsCount + 1) }
        return newPost
    }

    fun markStorySeen(storyId: String) {
        allStoriesRaw.update { list ->
            list.map { story ->
                if (story.id == storyId) story.copy(isSeen = true) else story
            }
        }
        refreshFilteredContent()
    }

    fun toggleReelLike(reelId: String) {
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId) {
                    val newLiked = !reel.isLiked
                    val newLikes = if (newLiked) reel.likesCount + 1 else (reel.likesCount - 1).coerceAtLeast(0)
                    reel.copy(isLiked = newLiked, likesCount = newLikes)
                } else reel
            }
        }
        refreshFilteredContent()
    }

    fun doubleTapReelLike(reelId: String) {
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId && !reel.isLiked) {
                    reel.copy(isLiked = true, likesCount = reel.likesCount + 1)
                } else reel
            }
        }
        refreshFilteredContent()
    }

    fun toggleReelFollow(reelId: String) {
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId) {
                    reel.copy(isFollowing = !reel.isFollowing)
                } else reel
            }
        }
        refreshFilteredContent()
    }

    fun toggleReelSave(reelId: String) {
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId) {
                    reel.copy(isSaved = !reel.isSaved)
                } else reel
            }
        }
        refreshFilteredContent()
    }

    fun addReelComment(
        reelId: String,
        commentText: String,
        commentId: String = UUID.randomUUID().toString(),
        userId: String = "",
        syncedToCloud: Boolean = false
    ): Comment? {
        if (commentText.isBlank()) return null
        val targetReel = allReelsRaw.value.firstOrNull { it.id == reelId }
        if (targetReel != null && isUserBlocked(targetReel.authorUsername)) return null
        val newComment = Comment(
            id = commentId,
            authorName = _userProfile.value.username,
            authorAvatarUrl = _userProfile.value.avatarUrl,
            text = commentText.trim(),
            timeAgo = "Just now",
            userId = userId,
            syncedToCloud = syncedToCloud,
            postId = "reel_$reelId"
        )
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId) {
                    reel.copy(
                        comments = reel.comments + newComment,
                        commentsCount = reel.commentsCount + 1
                    )
                } else reel
            }
        }
        refreshFilteredContent()
        return newComment
    }

    fun markReelCommentSynced(reelId: String, commentId: String, userId: String) {
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId) {
                    reel.copy(
                        comments = reel.comments.map { c ->
                            if (c.id == commentId) c.copy(userId = userId, syncedToCloud = true) else c
                        }
                    )
                } else reel
            }
        }
        refreshFilteredContent()
    }

    fun syncRemoteReelComments(reelId: String, remoteComments: List<Comment>) {
        allReelsRaw.update { list ->
            list.map { reel ->
                if (reel.id == reelId) {
                    val existingById = reel.comments.associateBy { it.id }
                    val remoteById = remoteComments.associateBy { it.id }
                    val localPreserved = reel.comments.filter {
                        !it.syncedToCloud && !remoteById.containsKey(it.id)
                    }
                    val mergedRemote = remoteComments.map { remote ->
                        val existing = existingById[remote.id]
                        remote.copy(
                            isLiked = existing?.isLiked ?: false,
                            userReaction = existing?.userReaction,
                            syncedToCloud = true,
                            postId = remote.postId.ifBlank { "reel_$reelId" }
                        )
                    }
                    val mergedComments = localPreserved + mergedRemote
                    reel.copy(
                        comments = mergedComments,
                        commentsCount = maxOf(reel.commentsCount, mergedComments.size)
                    )
                } else reel
            }
        }
        refreshFilteredContent()
    }

    fun sendMessage(
        conversationId: String,
        text: String,
        isEncrypted: Boolean = true,
        encryptionVersion: String = "e2ee-v1",
        ciphertextPreview: String = "",
        peerPublicKey: String = "",
        safetyNumber: String = "",
        messageId: String = UUID.randomUUID().toString(),
        simulateReadReceipt: Boolean = true,
        sharedPost: SharedPostAttachment? = null
    ) {
        if (text.isBlank() && sharedPost == null) return
        val targetConv = allConversationsRaw.value.firstOrNull { it.id == conversationId }
        if (targetConv != null && isUserBlocked(targetConv.participantUsername)) {
            // Cannot send messages to a blocked user
            return
        }
        val cleanText = text.trim()
        val newMsg = DirectMessage(
            id = messageId,
            senderUsername = _userProfile.value.username,
            text = cleanText,
            timestamp = "Just now",
            isMe = true,
            isSeen = false,
            readStatus = false,
            isEncrypted = isEncrypted,
            encryptionVersion = encryptionVersion,
            ciphertextPreview = ciphertextPreview,
            sharedPost = sharedPost
        )
        allConversationsRaw.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(
                        lastMessage = newMsg.text,
                        lastMessageTime = "Just now",
                        messages = conv.messages + newMsg,
                        isEncrypted = isEncrypted,
                        peerPublicKey = peerPublicKey.ifBlank { conv.peerPublicKey },
                        safetyNumber = safetyNumber.ifBlank { conv.safetyNumber }
                    )
                } else conv
            }
        }
        refreshFilteredContent()
        scope.launch {
            database?.messageDao()?.insertMessage(
                MessageEntity(
                    id = newMsg.id,
                    conversationId = conversationId,
                    senderUsername = newMsg.senderUsername,
                    text = SharedPostMessageCodec.encodeWirePayload(newMsg.text, sharedPost),
                    timestamp = System.currentTimeMillis(),
                    timeFormatted = "Just now",
                    isMe = true,
                    readStatus = false
                )
            )
            if (simulateReadReceipt) {
                // Simulate friend viewing the message in local offline mode to demonstrate live read receipt
                kotlinx.coroutines.delay(1200)
                database?.messageDao()?.updateMessageReadStatus(newMsg.id, true)
                allConversationsRaw.update { list ->
                    list.map { conv ->
                        if (conv.id == conversationId) {
                            conv.copy(
                                messages = conv.messages.map { m ->
                                    if (m.id == newMsg.id) {
                                        m.copy(isSeen = true, readStatus = true, seenAt = "Just now")
                                    } else m
                                }
                            )
                        } else conv
                    }
                }
                refreshFilteredContent()
            }
        }
    }

    /**
     * Toggles [actorKey]'s emoji reaction on a direct message.
     * Selecting the same emoji already applied removes the reaction.
     */
    fun toggleMessageReaction(
        conversationId: String,
        messageId: String,
        actorKey: String,
        emoji: String
    ) {
        val cleanActor = actorKey.trim()
        val cleanEmoji = emoji.trim()
        if (cleanActor.isEmpty()) return
        allConversationsRaw.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(
                        messages = conv.messages.map { msg ->
                            if (msg.id == messageId) {
                                val nextReactions = msg.reactions.toMutableMap()
                                if (cleanEmoji.isEmpty() || nextReactions[cleanActor] == cleanEmoji) {
                                    nextReactions.remove(cleanActor)
                                } else {
                                    nextReactions[cleanActor] = cleanEmoji
                                }
                                msg.copy(reactions = nextReactions)
                            } else msg
                        }
                    )
                } else conv
            }
        }
        refreshFilteredContent()
    }

    fun receiveMessage(
        conversationId: String,
        senderUsername: String,
        text: String,
        isEncrypted: Boolean = true,
        encryptionVersion: String = "e2ee-v1",
        ciphertextPreview: String = "",
        sharedPost: SharedPostAttachment? = null
    ) {
        if (text.isBlank() && sharedPost == null) return
        if (isUserBlocked(senderUsername)) {
            // Prevent blocked users from interacting with or sending messages to current user
            return
        }
        val cleanText = text.trim()
        val newMsg = DirectMessage(
            id = UUID.randomUUID().toString(),
            senderUsername = senderUsername,
            text = cleanText,
            timestamp = "Just now",
            isMe = false,
            isSeen = false,
            readStatus = false,
            isEncrypted = isEncrypted,
            encryptionVersion = encryptionVersion,
            ciphertextPreview = ciphertextPreview,
            sharedPost = sharedPost
        )
        allConversationsRaw.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(
                        lastMessage = newMsg.text,
                        lastMessageTime = "Just now",
                        unreadCount = conv.unreadCount + 1,
                        messages = conv.messages + newMsg,
                        isEncrypted = isEncrypted
                    )
                } else conv
            }
        }
        refreshFilteredContent()
        scope.launch {
            database?.messageDao()?.insertMessage(
                MessageEntity(
                    id = newMsg.id,
                    conversationId = conversationId,
                    senderUsername = newMsg.senderUsername,
                    text = SharedPostMessageCodec.encodeWirePayload(newMsg.text, sharedPost),
                    timestamp = System.currentTimeMillis(),
                    timeFormatted = "Just now",
                    isMe = false,
                    readStatus = false
                )
            )
        }
    }

    fun getRawConversationById(id: String): Conversation? {
        return allConversationsRaw.value.firstOrNull { it.id == id }
    }

    fun getOrCreateConversationForUser(
        username: String,
        name: String = username,
        avatarUrl: String = "https://i.pravatar.cc/150?u=$username",
        participantId: String = "",
        conversationIdOverride: String? = null,
        peerPublicKey: String = "",
        safetyNumber: String = ""
    ): Conversation {
        val existing = allConversationsRaw.value.firstOrNull {
            it.participantUsername.equals(username, ignoreCase = true) ||
                (participantId.isNotBlank() && it.participantId == participantId)
        }
        if (existing != null) {
            val needsUpdate = (participantId.isNotBlank() && existing.participantId.isBlank()) ||
                (peerPublicKey.isNotBlank() && existing.peerPublicKey != peerPublicKey) ||
                (safetyNumber.isNotBlank() && existing.safetyNumber != safetyNumber)
            if (needsUpdate) {
                val updated = existing.copy(
                    participantId = participantId.ifBlank { existing.participantId },
                    participantAvatarUrl = avatarUrl.ifBlank { existing.participantAvatarUrl },
                    participantName = name.ifBlank { existing.participantName },
                    peerPublicKey = peerPublicKey.ifBlank { existing.peerPublicKey },
                    safetyNumber = safetyNumber.ifBlank { existing.safetyNumber },
                    isEncrypted = true
                )
                allConversationsRaw.update { list ->
                    list.map { if (it.id == existing.id) updated else it }
                }
                refreshFilteredContent()
                return updated
            }
            return existing
        }

        val safeId = conversationIdOverride?.takeIf { it.isNotBlank() }
            ?: com.example.data.firestore.FirestoreDirectMessageService.getDeterministicConversationId(
                _userProfile.value.username,
                username
            )
        val newConv = Conversation(
            id = safeId,
            participantUsername = username,
            participantName = name.ifBlank { username },
            participantAvatarUrl = avatarUrl.ifBlank { "https://i.pravatar.cc/150?u=$username" },
            isOnline = true,
            lastMessage = "",
            lastMessageTime = "Just now",
            unreadCount = 0,
            messages = emptyList(),
            participantId = participantId,
            syncedToCloud = participantId.isNotBlank(),
            isEncrypted = true,
            peerPublicKey = peerPublicKey,
            safetyNumber = safetyNumber
        )
        allConversationsRaw.update { listOf(newConv) + it.filterNot { c -> c.id == newConv.id } }
        refreshFilteredContent()
        return newConv
    }

    fun updateConversationEncryptionInfo(
        conversationId: String,
        peerPublicKey: String,
        safetyNumber: String
    ) {
        if (peerPublicKey.isBlank() && safetyNumber.isBlank()) return
        allConversationsRaw.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    val keyChanged = conv.peerPublicKey.isNotBlank() &&
                        peerPublicKey.isNotBlank() &&
                        conv.peerPublicKey != peerPublicKey
                    conv.copy(
                        isEncrypted = true,
                        peerPublicKey = peerPublicKey.ifBlank { conv.peerPublicKey },
                        safetyNumber = safetyNumber.ifBlank { conv.safetyNumber },
                        isKeyVerified = if (keyChanged) false else conv.isKeyVerified
                    )
                } else conv
            }
        }
        refreshFilteredContent()
    }

    fun markConversationKeyVerified(conversationId: String, verified: Boolean = true) {
        allConversationsRaw.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) conv.copy(isKeyVerified = verified) else conv
            }
        }
        refreshFilteredContent()
    }

    fun syncRemoteMessages(conversationId: String, remoteMessages: List<DirectMessage>) {
        if (remoteMessages.isEmpty()) return
        allConversationsRaw.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    val localMap = conv.messages.associateBy { it.id }.toMutableMap()
                    for (remote in remoteMessages) {
                        localMap[remote.id] = remote
                    }
                    val sorted = localMap.values.toList()
                    val latest = sorted.lastOrNull()
                    val unreadIncoming = sorted.count { !it.isMe && !it.readStatus }
                    conv.copy(
                        lastMessage = latest?.text ?: conv.lastMessage,
                        lastMessageTime = latest?.timestamp ?: conv.lastMessageTime,
                        unreadCount = unreadIncoming,
                        messages = sorted,
                        syncedToCloud = true,
                        isEncrypted = conv.isEncrypted || sorted.any { it.isEncrypted }
                    )
                } else conv
            }
        }
        refreshFilteredContent()
    }

    fun syncRemoteConversations(remoteConversations: List<Conversation>) {
        if (remoteConversations.isEmpty()) return
        allConversationsRaw.update { currentList ->
            val map = currentList.associateBy { it.id }.toMutableMap()
            for (remote in remoteConversations) {
                val existing = map[remote.id]
                if (existing != null) {
                    val keyChanged = existing.peerPublicKey.isNotBlank() &&
                        remote.peerPublicKey.isNotBlank() &&
                        existing.peerPublicKey != remote.peerPublicKey
                    val resolvedLastMessage = if (remote.lastMessage.isNotBlank()) {
                        remote.lastMessage
                    } else if (existing.messages.isEmpty()) {
                        ""
                    } else {
                        existing.lastMessage
                    }
                    val resolvedUnread = if (remote.unreadCount > 0) {
                        maxOf(remote.unreadCount, existing.unreadCount)
                    } else if (existing.messages.isEmpty()) {
                        0
                    } else {
                        existing.unreadCount
                    }
                    map[remote.id] = existing.copy(
                        participantId = remote.participantId.ifBlank { existing.participantId },
                        participantName = remote.participantName.ifBlank { existing.participantName },
                        participantAvatarUrl = remote.participantAvatarUrl.ifBlank { existing.participantAvatarUrl },
                        lastMessage = resolvedLastMessage,
                        lastMessageTime = remote.lastMessageTime.ifBlank { existing.lastMessageTime },
                        unreadCount = resolvedUnread,
                        syncedToCloud = true,
                        isEncrypted = existing.isEncrypted || remote.isEncrypted,
                        peerPublicKey = remote.peerPublicKey.ifBlank { existing.peerPublicKey },
                        safetyNumber = remote.safetyNumber.ifBlank { existing.safetyNumber },
                        isKeyVerified = if (keyChanged) false else existing.isKeyVerified
                    )
                } else {
                    map[remote.id] = remote.copy(syncedToCloud = true)
                }
            }
            // Place cloud-synced conversations at top while preserving order
            val synced = map.values.filter { it.syncedToCloud }
            val localOnly = map.values.filterNot { it.syncedToCloud }
            synced + localOnly
        }
        refreshFilteredContent()
    }

    fun markConversationRead(conversationId: String) {
        allConversationsRaw.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(
                        unreadCount = 0,
                        messages = conv.messages.map { if (!it.isMe) it.copy(readStatus = true, isSeen = true) else it }
                    )
                } else conv
            }
        }
        refreshFilteredContent()
        scope.launch {
            database?.messageDao()?.markMessagesAsRead(conversationId)
        }
    }

    fun markMessageRead(conversationId: String, messageId: String) {
        allConversationsRaw.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(
                        messages = conv.messages.map { if (it.id == messageId) it.copy(readStatus = true, isSeen = true) else it }
                    )
                } else conv
            }
        }
        refreshFilteredContent()
        scope.launch {
            database?.messageDao()?.updateMessageReadStatus(messageId, true)
        }
    }

    fun deleteMessage(conversationId: String, messageId: String): DirectMessage? {
        var removed: DirectMessage? = null
        allConversationsRaw.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    val target = conv.messages.firstOrNull { it.id == messageId }
                    if (target != null) {
                        removed = target
                        val remaining = conv.messages.filterNot { it.id == messageId }
                        val latest = remaining.lastOrNull()
                        conv.copy(
                            lastMessage = latest?.text ?: "",
                            lastMessageTime = latest?.timestamp ?: "Just now",
                            unreadCount = remaining.count { !it.isMe && !it.readStatus },
                            messages = remaining
                        )
                    } else conv
                } else conv
            }
        }
        if (removed != null) {
            refreshFilteredContent()
            scope.launch {
                database?.messageDao()?.deleteMessage(messageId)
            }
        }
        return removed
    }

    private fun syncBlockedSendersToNotificationPrefs(blocked: Set<String>) {
        runCatching {
            val appCtx = InstagramApplication.instance
            com.example.notification.NotificationHelper.syncBlockedSenders(appCtx, blocked)
        }
    }

    fun blockUser(username: String) {
        val trimmed = username.trim().removePrefix("@")
        if (trimmed.isBlank() || trimmed.equals(_userProfile.value.username, ignoreCase = true)) return
        _blockedUsernames.update { current ->
            if (current.any { it.equals(trimmed, ignoreCase = true) }) current else current + trimmed
        }
        syncBlockedSendersToNotificationPrefs(_blockedUsernames.value)
        refreshFilteredContent()
        scope.launch {
            database?.blockedUserDao()?.blockUser(BlockedUserEntity(username = trimmed))
        }
    }

    fun unblockUser(username: String) {
        val trimmed = username.trim().removePrefix("@")
        _blockedUsernames.update { current ->
            current.filterNot { it.equals(trimmed, ignoreCase = true) }.toSet()
        }
        syncBlockedSendersToNotificationPrefs(_blockedUsernames.value)
        refreshFilteredContent()
        scope.launch {
            database?.blockedUserDao()?.unblockUser(trimmed)
        }
    }

    fun syncCloudBlockedUsernames(cloudUsernames: Set<String>) {
        val normalized = cloudUsernames.map { it.trim().removePrefix("@") }
            .filter { it.isNotBlank() && !it.equals(_userProfile.value.username, ignoreCase = true) }
            .toSet()
        _blockedUsernames.value = normalized
        syncBlockedSendersToNotificationPrefs(normalized)
        refreshFilteredContent()
        scope.launch {
            val dao = database?.blockedUserDao() ?: return@launch
            val existing = dao.getBlockedUsernames().first().toSet()
            for (removed in existing - normalized) {
                dao.unblockUser(removed)
            }
            for (added in normalized - existing) {
                dao.blockUser(BlockedUserEntity(username = added))
            }
        }
    }

    fun isUserBlocked(username: String): Boolean {
        val trimmed = username.trim().removePrefix("@")
        if (trimmed.isBlank()) return false
        return _blockedUsernames.value.any { it.equals(trimmed, ignoreCase = true) }
    }

    fun toggleFollowSuggested(suggestedId: String) {
        allSuggestedRaw.update { list ->
            list.map { user ->
                if (user.id == suggestedId) {
                    val newFollowing = !user.isFollowing
                    _userProfile.update { profile ->
                        val diff = if (newFollowing) 1 else -1
                        profile.copy(followingCount = (profile.followingCount + diff).coerceAtLeast(0))
                    }
                    user.copy(isFollowing = newFollowing)
                } else user
            }
        }
        refreshFilteredContent()
    }

    fun updateFollowingCount(diff: Int) {
        _userProfile.update { profile ->
            profile.copy(followingCount = (profile.followingCount + diff).coerceAtLeast(0))
        }
    }

    fun setFollowingCount(count: Int) {
        _userProfile.update { profile ->
            profile.copy(followingCount = count.coerceAtLeast(0))
        }
    }

    fun syncCloudProfileCounts(followersCount: Int? = null, followingCount: Int? = null) {
        _userProfile.update { profile ->
            profile.copy(
                followersCount = followersCount?.coerceAtLeast(0) ?: profile.followersCount,
                followingCount = followingCount?.coerceAtLeast(0) ?: profile.followingCount
            )
        }
    }

    fun syncCloudUserProfile(
        username: String? = null,
        displayName: String? = null,
        avatarUrl: String? = null,
        bio: String? = null,
        followersCount: Int? = null,
        followingCount: Int? = null,
        postsCount: Int? = null
    ) {
        _userProfile.update { current ->
            current.copy(
                username = username?.trim()?.takeIf { it.isNotBlank() } ?: current.username,
                displayName = displayName?.trim()?.takeIf { it.isNotBlank() } ?: current.displayName,
                avatarUrl = avatarUrl?.trim()?.takeIf { it.isNotBlank() } ?: current.avatarUrl,
                bio = bio ?: current.bio,
                followersCount = followersCount?.coerceAtLeast(0) ?: current.followersCount,
                followingCount = followingCount?.coerceAtLeast(0) ?: current.followingCount,
                postsCount = postsCount?.coerceAtLeast(0) ?: current.postsCount
            )
        }
    }

    fun syncSuggestedFollowingState(followedUsernames: Set<String>) {
        allSuggestedRaw.update { list ->
            list.map { user ->
                val isFollowed = followedUsernames.any { it.equals(user.username, ignoreCase = true) }
                if (user.isFollowing != isFollowed) user.copy(isFollowing = isFollowed) else user
            }
        }
        refreshFilteredContent()
    }

    fun createHighlight(title: String, coverImageUrl: String, selectedStories: List<ArchivedStory>): StoryHighlight {
        val id = "hl-${UUID.randomUUID().toString().take(8)}"
        val cover = if (coverImageUrl.isNotBlank()) coverImageUrl else (selectedStories.firstOrNull()?.imageUrl ?: "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=300&q=80")
        val cleanTitle = title.trim().ifEmpty { "Highlights" }
        val newHighlight = StoryHighlight(
            id = id,
            title = cleanTitle,
            coverImageUrl = cover,
            storyIds = selectedStories.map { it.id },
            stories = selectedStories,
            createdAt = System.currentTimeMillis()
        )
        _highlights.update { it + newHighlight }
        _userProfile.update { it.copy(highlights = _highlights.value) }

        scope.launch {
            database?.highlightDao()?.insertHighlight(
                HighlightEntity(
                    id = newHighlight.id,
                    title = newHighlight.title,
                    coverImageUrl = newHighlight.coverImageUrl,
                    storyIdsCsv = newHighlight.storyIds.joinToString(","),
                    createdAt = newHighlight.createdAt
                )
            )
        }
        return newHighlight
    }

    fun deleteHighlight(highlightId: String) {
        _highlights.update { list -> list.filterNot { it.id == highlightId } }
        _userProfile.update { it.copy(highlights = _highlights.value) }

        scope.launch {
            database?.highlightDao()?.deleteHighlight(highlightId)
        }
    }

    fun recordPostImpression(postId: String) {
        if (postId.isBlank()) return
        _postImpressionDeltas.update { current ->
            current + (postId to ((current[postId] ?: 0) + 1))
        }
    }

    fun recordProfileVisitFromPost(postId: String) {
        if (postId.isBlank()) return
        _postProfileVisits.update { current ->
            current + (postId to ((current[postId] ?: 0) + 1))
        }
        _postImpressionDeltas.update { current ->
            current + (postId to ((current[postId] ?: 0) + 1))
        }
    }

    fun computePostInsights(
        post: Post,
        range: PostStatsRange = PostStatsRange.SEVEN_DAYS
    ): PostInsightsData {
        val seed = kotlin.math.abs(post.id.hashCode())
        val likes = post.likesCount.coerceAtLeast(0)
        val comments = post.comments.size
        val savedBonus = if (post.isSaved) 18 else 0
        val liveImpressionsDelta = _postImpressionDeltas.value[post.id] ?: 0
        val liveProfileVisitsDelta = _postProfileVisits.value[post.id] ?: 0

        val engagementCount = likes + comments + (if (post.isSaved) 1 else 0)
        val rangeScale = when (range) {
            PostStatsRange.SEVEN_DAYS -> 1.0
            PostStatsRange.FOURTEEN_DAYS -> 1.45
            PostStatsRange.THIRTY_DAYS -> 2.15
        }

        val baseReach = ((likes * 6) + (comments * 14) + savedBonus + 240 + (seed % 180))
            .coerceAtLeast(likes + 60)
        val reachCount = (baseReach * rangeScale).toInt() + liveImpressionsDelta
        val multiplier = 1.24 + ((seed % 19) * 0.01)
        val totalImpressions = (reachCount * multiplier).toInt().coerceAtLeast(reachCount + 25) + liveImpressionsDelta
        val baseVisits = ((reachCount * (5 + (seed % 4))) / 100).coerceAtLeast(8)
        val profileVisits = baseVisits + liveProfileVisitsDelta

        val followerPct = (46 + (seed % 28)).coerceIn(35, 82)
        val nonFollowerPct = (100 - followerPct).coerceIn(18, 65)

        val days = range.days
        val labels = buildTrendLabels(days)
        val weights = List(days) { idx ->
            val progress = if (days <= 1) 1.0 else idx.toDouble() / (days - 1).toDouble()
            val wave = kotlin.math.sin((progress * Math.PI * 1.65) + ((seed % 7) * 0.35)) * 0.28
            val recencyLift = 0.55 + (progress * 0.85)
            val baseWeight = (recencyLift + wave).coerceAtLeast(0.22)
            if (idx == days - 1) baseWeight + 0.18 else baseWeight
        }
        val weightSum = weights.sum().coerceAtLeast(1.0)

        val rawReachPoints = weights.map { ((reachCount * (it / weightSum)).toInt()).coerceAtLeast(1) }.toMutableList()
        val rawImpressionPoints = weights.map { ((totalImpressions * (it / weightSum)).toInt()).coerceAtLeast(1) }.toMutableList()
        val rawVisitPoints = weights.map { ((profileVisits * (it / weightSum)).toInt()).coerceAtLeast(0) }.toMutableList()

        // Ensure exact totals match KPI summary cards
        val reachDiff = reachCount - rawReachPoints.sum()
        rawReachPoints[days - 1] = (rawReachPoints[days - 1] + reachDiff).coerceAtLeast(1)

        val impDiff = totalImpressions - rawImpressionPoints.sum()
        rawImpressionPoints[days - 1] = (rawImpressionPoints[days - 1] + impDiff).coerceAtLeast(rawReachPoints[days - 1])

        val visitDiff = profileVisits - rawVisitPoints.sum()
        rawVisitPoints[days - 1] = (rawVisitPoints[days - 1] + visitDiff).coerceAtLeast(0)

        val dailyTrends = List(days) { idx ->
            val r = rawReachPoints[idx]
            val imp = rawImpressionPoints[idx].coerceAtLeast(r)
            val v = rawVisitPoints[idx].coerceAtMost(r)
            PostTrendPoint(
                label = labels[idx],
                reach = r,
                impressions = imp,
                profileVisits = v
            )
        }

        val firstHalfReach = dailyTrends.take((days / 2).coerceAtLeast(1)).sumOf { it.reach }.coerceAtLeast(1)
        val secondHalfReach = dailyTrends.drop((days / 2).coerceAtLeast(1)).sumOf { it.reach }.coerceAtLeast(1)
        val reachDelta = (((secondHalfReach - firstHalfReach).toDouble() / firstHalfReach) * 100).toInt().coerceIn(-35, 180)
        val impressionsDelta = (reachDelta + 4 + (seed % 7)).coerceIn(-30, 195)
        val visitsDelta = (reachDelta + 2 + (liveProfileVisitsDelta * 3)).coerceIn(-25, 210)

        return PostInsightsData(
            postId = post.id,
            totalImpressions = totalImpressions,
            reachCount = reachCount,
            profileVisits = profileVisits,
            impressionsDeltaPercent = impressionsDelta,
            reachDeltaPercent = reachDelta,
            profileVisitsDeltaPercent = visitsDelta,
            followerReachPercent = followerPct,
            nonFollowerReachPercent = nonFollowerPct,
            engagementCount = engagementCount,
            dailyTrends = dailyTrends
        )
    }

    private fun buildTrendLabels(days: Int): List<String> {
        if (days == 7) {
            val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            val cal = java.util.Calendar.getInstance()
            val todayDay = cal.get(java.util.Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
            val todayIndex = when (todayDay) {
                java.util.Calendar.MONDAY -> 0
                java.util.Calendar.TUESDAY -> 1
                java.util.Calendar.WEDNESDAY -> 2
                java.util.Calendar.THURSDAY -> 3
                java.util.Calendar.FRIDAY -> 4
                java.util.Calendar.SATURDAY -> 5
                else -> 6
            }
            return List(7) { offset ->
                val idx = (todayIndex - (6 - offset) + 7) % 7
                if (offset == 6) "Today" else weekdays[idx]
            }
        }
        return List(days) { idx ->
            if (idx == days - 1) "Today" else "D-${days - 1 - idx}"
        }
    }

    companion object {
        val DEFAULT_TRENDING_AUDIO_TRACKS = listOf(
            AudioTrack(
                id = "trend-1",
                title = "Golden Hour Echoes",
                artist = "Nova Pulse",
                durationSeconds = 42,
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                coverUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?auto=format&fit=crop&w=300&q=80",
                genre = "Indie Synth",
                isTrending = true,
                sourceType = AudioSourceType.TRENDING,
                bpm = 118,
                usageCountLabel = "142K reels"
            ),
            AudioTrack(
                id = "trend-2",
                title = "Midnight Skyline",
                artist = "Kai & The Waves",
                durationSeconds = 36,
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                coverUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?auto=format&fit=crop&w=300&q=80",
                genre = "Lo-Fi Chill",
                isTrending = true,
                sourceType = AudioSourceType.TRENDING,
                bpm = 96,
                usageCountLabel = "98.5K reels"
            ),
            AudioTrack(
                id = "trend-3",
                title = "Tokyo Neon Drift",
                artist = "Sora Beats",
                durationSeconds = 30,
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                coverUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?auto=format&fit=crop&w=300&q=80",
                genre = "Electronic",
                isTrending = true,
                sourceType = AudioSourceType.TRENDING,
                bpm = 124,
                usageCountLabel = "76.1K reels"
            ),
            AudioTrack(
                id = "trend-4",
                title = "Sunlit Espresso",
                artist = "Milo Acoustic",
                durationSeconds = 45,
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
                coverUrl = "https://images.unsplash.com/photo-1493225457124-a3eb161ffa5f?auto=format&fit=crop&w=300&q=80",
                genre = "Acoustic",
                isTrending = true,
                sourceType = AudioSourceType.TRENDING,
                bpm = 102,
                usageCountLabel = "54.8K reels"
            ),
            AudioTrack(
                id = "trend-5",
                title = "Velocity Run",
                artist = "Apex Rhythm",
                durationSeconds = 38,
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3",
                coverUrl = "https://images.unsplash.com/photo-1508700115892-45ecd05ae2ad?auto=format&fit=crop&w=300&q=80",
                genre = "Upbeat Pop",
                isTrending = true,
                sourceType = AudioSourceType.TRENDING,
                bpm = 132,
                usageCountLabel = "41.2K reels"
            )
        )

        val DEFAULT_LOCAL_AUDIO_TRACKS = listOf(
            AudioTrack(
                id = "local-studio-1",
                title = "Studio Warmup Loop.mp3",
                artist = "Saved Recordings",
                durationSeconds = 28,
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-6.mp3",
                coverUrl = "https://images.unsplash.com/photo-1598488035139-bdbb2231ce04?auto=format&fit=crop&w=300&q=80",
                genre = "Local Demo",
                isTrending = false,
                sourceType = AudioSourceType.LOCAL,
                bpm = 108,
                usageCountLabel = "Local library"
            ),
            AudioTrack(
                id = "local-studio-2",
                title = "Rainy Cafe Guitar.wav",
                artist = "Voice Memos",
                durationSeconds = 35,
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-7.mp3",
                coverUrl = "https://images.unsplash.com/photo-1511379938547-c1f69419868d?auto=format&fit=crop&w=300&q=80",
                genre = "Local Acoustic",
                isTrending = false,
                sourceType = AudioSourceType.LOCAL,
                bpm = 92,
                usageCountLabel = "Local library"
            )
        )
    }
}


