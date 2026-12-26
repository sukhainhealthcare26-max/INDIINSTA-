package com.example.data.model

import androidx.annotation.StringRes
import com.example.R

/**
 * Virtual tipping / appreciation gift item for live broadcasts.
 *
 * Payments policy: Real-money purchases and creator payouts remain gated behind
 * `BuildConfig.CREATOR_REWARDS_PAYOUTS_ENABLED`. When disabled, sending a gift records
 * a free virtual shout-out (`isDemoShoutout = true`) with no financial charge.
 */
data class LiveVirtualGift(
    val id: String,
    val emoji: String,
    @StringRes val nameRes: Int,
    val coinCost: Int,
    val displayAmountInr: Int,
    val accentHex: Long,
    val burstCount: Int = 5
)

data class LiveGiftEvent(
    val id: String,
    val liveStreamId: String,
    val senderId: String = "",
    val senderUsername: String,
    val senderAvatarUrl: String = "",
    val giftId: String,
    val giftEmoji: String,
    val giftName: String,
    val coinValue: Int,
    val quantity: Int = 1,
    val message: String = "",
    val isDemoShoutout: Boolean = true,
    val comboCount: Int = 1,
    val createdAt: Long = System.currentTimeMillis()
)

data class LiveGifterStanding(
    val rank: Int,
    val userId: String,
    val username: String,
    val avatarUrl: String,
    val totalCoins: Int,
    val totalGifts: Int,
    val topGiftEmoji: String
)

/**
 * Tracks consecutive identical gifts from the same viewer within a sliding window
 * so live streams can celebrate combo streaks (x2, x3, x4...).
 */
class LiveGiftComboTracker(
    private val windowMillis: Long = DEFAULT_COMBO_WINDOW_MS
) {
    companion object {
        const val DEFAULT_COMBO_WINDOW_MS = 6_000L
    }

    private data class StreakEntry(
        val giftId: String,
        val count: Int,
        val lastTimestampMs: Long
    )

    private val entries = mutableMapOf<String, StreakEntry>()

    fun recordGift(
        senderKey: String,
        giftId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val key = senderKey.trim().lowercase().ifBlank { "anonymous" }
        val prev = entries[key]
        val nextCount = if (
            prev != null &&
            prev.giftId == giftId &&
            (nowMillis - prev.lastTimestampMs) in 0L..windowMillis
        ) {
            prev.count + 1
        } else {
            1
        }
        entries[key] = StreakEntry(giftId = giftId, count = nextCount, lastTimestampMs = nowMillis)
        return nextCount
    }

    fun reset() {
        entries.clear()
    }
}

object LiveTopGiftersCalculator {
    fun computeTopGifters(
        gifts: List<LiveGiftEvent>,
        limit: Int = 10
    ): List<LiveGifterStanding> {
        if (gifts.isEmpty()) return emptyList()
        val grouped = gifts.groupBy { event ->
            event.senderId.ifBlank { event.senderUsername.lowercase() }
        }
        return grouped.entries
            .map { (key, events) ->
                val latest = events.maxByOrNull { it.createdAt } ?: events.first()
                val totalCoins = events.sumOf { it.coinValue.coerceAtLeast(0) }
                val totalGifts = events.sumOf { it.quantity.coerceAtLeast(1) }
                val topGiftEmoji = events
                    .groupBy { it.giftEmoji }
                    .maxByOrNull { (_, list) -> list.sumOf { it.coinValue } }
                    ?.key
                    ?: latest.giftEmoji
                LiveGifterStanding(
                    rank = 0,
                    userId = key,
                    username = latest.senderUsername,
                    avatarUrl = latest.senderAvatarUrl,
                    totalCoins = totalCoins,
                    totalGifts = totalGifts,
                    topGiftEmoji = topGiftEmoji
                )
            }
            .sortedWith(
                compareByDescending<LiveGifterStanding> { it.totalCoins }
                    .thenByDescending { it.totalGifts }
                    .thenBy { it.username.lowercase() }
            )
            .take(limit.coerceAtLeast(1))
            .mapIndexed { index, standing -> standing.copy(rank = index + 1) }
    }
}

data class FloatingReactionParticle(
    val id: String,
    val emoji: String,
    val horizontalBias: Float,
    val driftAmplitude: Float,
    val scale: Float,
    val rotationDegrees: Float,
    val durationMillis: Int,
    val delayMillis: Int = 0
)

object LiveReactionPalette {
    val quickEmojis: List<String> = listOf("❤️", "💖", "🔥", "👏", "⭐")
    private val heartVariants: List<String> = listOf("❤️", "💖", "💕", "💗")

    const val MAX_CONCURRENT_PARTICLES = 28

    fun createBurst(
        emoji: String,
        count: Int,
        seedBase: Int,
        isHeartBurst: Boolean = emoji == "❤️"
    ): List<FloatingReactionParticle> {
        val safeCount = count.coerceIn(1, 10)
        return List(safeCount) { index ->
            val seed = seedBase * 31 + index * 17
            val absSeed = if (seed == Int.MIN_VALUE) 0 else kotlin.math.abs(seed)
            val resolvedEmoji = if (isHeartBurst) {
                heartVariants[absSeed % heartVariants.size]
            } else {
                emoji
            }
            FloatingReactionParticle(
                id = "rx_${seedBase}_${index}_${absSeed % 10000}",
                emoji = resolvedEmoji,
                horizontalBias = ((absSeed % 100) / 100f) * 0.72f + 0.14f,
                driftAmplitude = 14f + (absSeed % 28).toFloat(),
                scale = 0.85f + ((absSeed % 35) / 100f),
                rotationDegrees = ((absSeed % 32) - 16).toFloat(),
                durationMillis = 1900 + (absSeed % 850),
                delayMillis = index * 75
            )
        }
    }

    fun appendWithCap(
        existing: List<FloatingReactionParticle>,
        incoming: List<FloatingReactionParticle>,
        maxCount: Int = MAX_CONCURRENT_PARTICLES
    ): List<FloatingReactionParticle> {
        val merged = existing + incoming
        return if (merged.size > maxCount) merged.takeLast(maxCount) else merged
    }
}

object LiveVirtualGiftCatalog {
    val items: List<LiveVirtualGift> = listOf(
        LiveVirtualGift(
            id = "chai",
            emoji = "☕",
            nameRes = R.string.live_gift_chai,
            coinCost = 10,
            displayAmountInr = 10,
            accentHex = 0xFFD97706L,
            burstCount = 4
        ),
        LiveVirtualGift(
            id = "marigold",
            emoji = "🌼",
            nameRes = R.string.live_gift_marigold,
            coinCost = 25,
            displayAmountInr = 25,
            accentHex = 0xFFF59E0BL,
            burstCount = 5
        ),
        LiveVirtualGift(
            id = "diya",
            emoji = "🪔",
            nameRes = R.string.live_gift_diya,
            coinCost = 50,
            displayAmountInr = 50,
            accentHex = 0xFFEA580CL,
            burstCount = 6
        ),
        LiveVirtualGift(
            id = "applaud",
            emoji = "👏",
            nameRes = R.string.live_gift_applaud,
            coinCost = 100,
            displayAmountInr = 100,
            accentHex = 0xFFE11D48L,
            burstCount = 6
        ),
        LiveVirtualGift(
            id = "lotus",
            emoji = "🪷",
            nameRes = R.string.live_gift_lotus,
            coinCost = 250,
            displayAmountInr = 250,
            accentHex = 0xFFC026D3L,
            burstCount = 7
        ),
        LiveVirtualGift(
            id = "crown",
            emoji = "👑",
            nameRes = R.string.live_gift_crown,
            coinCost = 500,
            displayAmountInr = 500,
            accentHex = 0xFFEAB308L,
            burstCount = 8
        )
    )

    val validIds: Set<String> = items.map { it.id }.toSet()

    fun findById(giftId: String): LiveVirtualGift? = items.firstOrNull { it.id == giftId }

    fun isValidGiftId(giftId: String): Boolean = giftId in validIds
}
