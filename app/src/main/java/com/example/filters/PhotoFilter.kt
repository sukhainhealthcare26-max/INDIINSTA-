package com.example.filters

import kotlin.math.abs

/**
 * Browsing categories for organizing the full filter library.
 */
enum class FilterCategory(val id: String) {
    ALL("all"),
    CLASSIC("classic"),
    WARM("warm"),
    COOL("cool"),
    CINEMA("cinema"),
    MONO("mono")
}

/**
 * Supported post-processing visual styles for photos, reels, and stories.
 */
enum class PhotoFilter(
    val id: String,
    val displayName: String,
    val badgeEmoji: String,
    val description: String,
    val category: FilterCategory
) {
    // Existing core presets (kept first in original order for compatibility)
    ORIGINAL(
        id = "original",
        displayName = "Original",
        badgeEmoji = "✨",
        description = "Unfiltered natural colors",
        category = FilterCategory.CLASSIC
    ),
    GRAYSCALE(
        id = "grayscale",
        displayName = "Grayscale",
        badgeEmoji = "🖤",
        description = "Classic monochrome black & white",
        category = FilterCategory.MONO
    ),
    SEPIA(
        id = "sepia",
        displayName = "Sepia",
        badgeEmoji = "🍂",
        description = "Warm nostalgic archival tone",
        category = FilterCategory.MONO
    ),
    HIGH_CONTRAST(
        id = "high_contrast",
        displayName = "High Contrast",
        badgeEmoji = "⚡",
        description = "Deep shadows & crisp highlights",
        category = FilterCategory.CINEMA
    ),
    WARM_SUNSET(
        id = "warm_sunset",
        displayName = "Warm",
        badgeEmoji = "🌅",
        description = "Golden hour warmth",
        category = FilterCategory.WARM
    ),
    COOL_NOIR(
        id = "cool_noir",
        displayName = "Cool Noir",
        badgeEmoji = "❄️",
        description = "Crisp cool cinema shadows",
        category = FilterCategory.COOL
    ),
    VIVID(
        id = "vivid",
        displayName = "Vivid",
        badgeEmoji = "🌈",
        description = "Punchy boosted saturation",
        category = FilterCategory.CINEMA
    ),
    FADED_FILM(
        id = "faded_film",
        displayName = "Film",
        badgeEmoji = "🎞️",
        description = "Soft analog lifted blacks",
        category = FilterCategory.CINEMA
    ),

    // Classic social presets
    CLARENDON(
        id = "clarendon",
        displayName = "Clarendon",
        badgeEmoji = "💎",
        description = "Bright highlights & crisp cyan shadows",
        category = FilterCategory.CLASSIC
    ),
    JUNO(
        id = "juno",
        displayName = "Juno",
        badgeEmoji = "🔥",
        description = "Rich vibrant colors with warm lift",
        category = FilterCategory.CLASSIC
    ),
    LARK(
        id = "lark",
        displayName = "Lark",
        badgeEmoji = "🕊️",
        description = "Airy brightness & fresh natural greens",
        category = FilterCategory.CLASSIC
    ),
    GINGHAM(
        id = "gingham",
        displayName = "Gingham",
        badgeEmoji = "🧺",
        description = "Soft vintage haze with warm tint",
        category = FilterCategory.CLASSIC
    ),
    VALENCIA(
        id = "valencia",
        displayName = "Valencia",
        badgeEmoji = "☀️",
        description = "Sunlit antique warmth & gentle fade",
        category = FilterCategory.CLASSIC
    ),

    // Warm & golden presets
    GOLDEN_HOUR(
        id = "golden_hour",
        displayName = "Golden Hour",
        badgeEmoji = "🌇",
        description = "Rich amber sunset glow",
        category = FilterCategory.WARM
    ),
    JAIPUR_ROSE(
        id = "jaipur_rose",
        displayName = "Jaipur",
        badgeEmoji = "🌸",
        description = "Pink sandstone blush & soft warmth",
        category = FilterCategory.WARM
    ),
    SAFFRON(
        id = "saffron",
        displayName = "Saffron",
        badgeEmoji = "🧡",
        description = "Festive marigold spice midtones",
        category = FilterCategory.WARM
    ),
    PEACH_GLOW(
        id = "peach_glow",
        displayName = "Peach",
        badgeEmoji = "🍑",
        description = "Soft pastel peach portrait finish",
        category = FilterCategory.WARM
    ),

    // Cool & moody presets
    MUMBAI_RAIN(
        id = "mumbai_rain",
        displayName = "Monsoon",
        badgeEmoji = "🌧️",
        description = "Moody coastal teal & misty depth",
        category = FilterCategory.COOL
    ),
    ARCTIC(
        id = "arctic",
        displayName = "Arctic",
        badgeEmoji = "🧊",
        description = "Icy blue clarity & clean whites",
        category = FilterCategory.COOL
    ),
    LAVENDER(
        id = "lavender",
        displayName = "Lavender",
        badgeEmoji = "💜",
        description = "Dreamy violet dusk tint",
        category = FilterCategory.COOL
    ),

    // Cinema & stylized presets
    CYBER_NEON(
        id = "cyber_neon",
        displayName = "Cyber Neon",
        badgeEmoji = "🌆",
        description = "Electric magenta & cyan night glow",
        category = FilterCategory.CINEMA
    ),
    TEAL_ORANGE(
        id = "teal_orange",
        displayName = "Cinema",
        badgeEmoji = "🎬",
        description = "Teal shadows & warm skin tones",
        category = FilterCategory.CINEMA
    ),

    // Monochrome & archival presets
    INKWELL(
        id = "inkwell",
        displayName = "Inkwell",
        badgeEmoji = "🖋️",
        description = "Deep high-drama velvet monochrome",
        category = FilterCategory.MONO
    ),
    SILVER_NOIR(
        id = "silver_noir",
        displayName = "Silver",
        badgeEmoji = "🌙",
        description = "Soft silver-gelatin portrait B&W",
        category = FilterCategory.MONO
    );

    companion object {
        fun fromId(id: String?): PhotoFilter {
            return entries.firstOrNull { it.id == id } ?: ORIGINAL
        }

        fun forCategory(category: FilterCategory): List<PhotoFilter> {
            if (category == FilterCategory.ALL) return entries
            val matching = entries.filter { it.category == category }
            return if (ORIGINAL in matching) matching else listOf(ORIGINAL) + matching
        }
    }
}

/**
 * Aspect ratio presets supported by the Photo Editor crop tool.
 */
enum class CropAspectRatio(
    val id: String,
    val label: String,
    val ratio: Float?
) {
    ORIGINAL("original", "Free", null),
    SQUARE("1_1", "1:1", 1f),
    PORTRAIT("4_5", "4:5", 4f / 5f),
    CLASSIC("3_4", "3:4", 3f / 4f),
    LANDSCAPE("16_9", "16:9", 16f / 9f)
}

/**
 * Full non-destructive photo editing state combining color filters,
 * tonal adjustments, and crop/zoom/pan/rotation parameters.
 */
data class PhotoEditConfig(
    val filter: PhotoFilter = PhotoFilter.ORIGINAL,
    val filterIntensity: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val aspectRatio: CropAspectRatio = CropAspectRatio.ORIGINAL,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val rotationDegrees: Int = 0
) {
    val hasCropOrTransform: Boolean
        get() = aspectRatio != CropAspectRatio.ORIGINAL ||
            zoom > 1.01f ||
            abs(panX) > 0.01f ||
            abs(panY) > 0.01f ||
            (rotationDegrees % 360) != 0

    val hasColorAdjustments: Boolean
        get() = filter != PhotoFilter.ORIGINAL ||
            abs(brightness) > 0.01f ||
            abs(contrast - 1f) > 0.01f ||
            abs(saturation - 1f) > 0.01f

    val isModified: Boolean
        get() = hasCropOrTransform || hasColorAdjustments
}
