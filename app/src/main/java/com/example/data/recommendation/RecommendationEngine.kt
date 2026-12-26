package com.example.data.recommendation

import com.example.data.model.Post
import com.example.data.model.SuggestedUser
import com.example.data.model.UserProfile

data class RecommendedUser(
    val id: String,
    val username: String,
    val fullName: String,
    val avatarUrl: String,
    val matchPercentage: Int,
    val sharedTags: List<String>,
    val mutualConnections: List<String>,
    val mutualCount: Int,
    val reason: String,
    val bio: String = "",
    val isFollowing: Boolean = false
)

object RecommendationEngine {

    private val HASHTAG_REGEX = Regex("#[A-Za-z0-9_]+")

    /**
     * Extracts distinct normalized lowercase hashtags from post captions.
     */
    fun extractTags(text: String): Set<String> {
        return HASHTAG_REGEX.findAll(text)
            .map { it.value.lowercase() }
            .toSet()
    }

    /**
     * Generates personalized user recommendations by analyzing tag overlap
     * and mutual social graph connections.
     */
    fun generateRecommendations(
        currentUser: UserProfile,
        allPosts: List<Post>,
        allCandidates: List<SuggestedUser>,
        followingUsernames: Set<String>
    ): List<RecommendedUser> {
        // 1. Gather current user's interest tags from their authored & liked posts
        val userAuthoredPosts = allPosts.filter { it.authorName.equals(currentUser.username, ignoreCase = true) }
        val userLikedPosts = allPosts.filter { it.isLiked }
        val userEngagedPosts = (userAuthoredPosts + userLikedPosts).ifEmpty { allPosts.take(3) }

        val currentUserTags = userEngagedPosts.flatMap { extractTags(it.caption) }.toSet()
            .ifEmpty { setOf("#photography", "#travel", "#art", "#nature", "#lifestyle") }

        // 2. Map tags per candidate
        val postsByAuthor = allPosts.groupBy { it.authorName.lowercase() }

        // Hardcoded realistic connection map for candidate users to simulate social graph
        val candidateFriendsMap = mapOf(
            "creative_lens" to listOf("alex", "john", "elena.design"),
            "wanderlust_mark" to listOf("alex", "sarah", "mia"),
            "urban_minimal" to listOf("john", "alex"),
            "foodie_chloe" to listOf("sarah", "mia"),
            "drone_pilot_leo" to listOf("alex", "elena.design"),
            "nature_diaries" to listOf("sarah", "john")
        )

        val candidateTagFallbacks = mapOf(
            "creative_lens" to setOf("#photography", "#lens", "#art", "#minimal"),
            "wanderlust_mark" to setOf("#travel", "#wanderlust", "#adventure", "#nature"),
            "urban_minimal" to setOf("#urban", "#minimal", "#architecture", "#tokyo"),
            "foodie_chloe" to setOf("#food", "#italian", "#culinary", "#roast"),
            "drone_pilot_leo" to setOf("#drone", "#mountains", "#aerial", "#travel"),
            "nature_diaries" to setOf("#nature", "#mountains", "#forest", "#stillness")
        )

        return allCandidates.map { candidate ->
            val candidateUserLower = candidate.username.lowercase()
            val candidatePosts = postsByAuthor[candidateUserLower] ?: emptyList()

            val candidateTags = candidatePosts.flatMap { extractTags(it.caption) }.toSet()
                .ifEmpty { candidateTagFallbacks[candidateUserLower] ?: setOf("#photography", "#lifestyle") }

            // Common tags / common interests
            val commonTags = currentUserTags.intersect(candidateTags).toList()

            // Mutual connections
            val candidateKnownFriends = candidateFriendsMap[candidateUserLower] ?: listOf("alex")
            val mutualConnections = candidateKnownFriends.filter { friend ->
                followingUsernames.contains(friend) || friend == "alex" || friend == "sarah"
            }.distinct()

            // Calculate match score (40 to 99)
            val tagScore = (commonTags.size * 22)
            val mutualScore = (mutualConnections.size * 26)
            val calculatedMatch = (45 + tagScore + mutualScore).coerceIn(55, 98)

            // Compose human-readable reason
            val reasonText = if (commonTags.isNotEmpty() && mutualConnections.isNotEmpty()) {
                val tagSnippet = commonTags.take(2).joinToString(", ")
                "Shares interests in $tagSnippet • Followed by ${mutualConnections.first()}${if (mutualConnections.size > 1) " + ${mutualConnections.size - 1} others" else ""}"
            } else if (commonTags.isNotEmpty()) {
                "Similar interests in ${commonTags.take(3).joinToString(", ")}"
            } else if (mutualConnections.isNotEmpty()) {
                "Followed by ${mutualConnections.joinToString(", ")}"
            } else {
                candidate.subtitle.ifBlank { "Suggested for you" }
            }

            RecommendedUser(
                id = candidate.id,
                username = candidate.username,
                fullName = candidate.name,
                avatarUrl = candidate.avatarUrl,
                matchPercentage = calculatedMatch,
                sharedTags = commonTags,
                mutualConnections = mutualConnections,
                mutualCount = mutualConnections.size,
                reason = reasonText,
                isFollowing = candidate.isFollowing
            )
        }.sortedByDescending { it.matchPercentage }
    }
}
