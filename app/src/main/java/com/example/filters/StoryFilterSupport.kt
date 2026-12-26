package com.example.filters

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

/**
 * Shared filter matrix definitions used by both StoryCameraStudio (creation)
 * and StoryViewerOverlay (playback) so every selected story filter renders
 * identically for photo and video stories.
 */
object StoryFilterSupport {
    private val vintageMatrix = floatArrayOf(
        0.393f, 0.769f, 0.189f, 0f, 0f,
        0.349f, 0.686f, 0.168f, 0f, 0f,
        0.272f, 0.534f, 0.131f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    private val cyberpunkMatrix = floatArrayOf(
        1.2f, 0.1f, 0.3f, 0f, 0f,
        0.0f, 1.1f, 0.4f, 0f, 0f,
        0.2f, 0.2f, 1.4f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    fun colorMatrixForFilterName(filterName: String?): ColorMatrix? {
        val normalized = filterName?.trim()?.lowercase().orEmpty()
        return when (normalized) {
            "", "normal", "original" -> null
            "warm sunset", "warm", "warm_sunset" -> ColorMatrix().apply {
                setToScale(1.15f, 1.05f, 0.90f, 1f)
            }
            "vintage", "sepia" -> ColorMatrix(vintageMatrix)
            "b&w", "monochrome", "grayscale" -> ColorMatrix().apply {
                setToSaturation(0f)
            }
            "cyber neon", "cyberpunk", "cyber_neon" -> ColorMatrix(cyberpunkMatrix)
            else -> {
                val match = PhotoFilter.entries.firstOrNull {
                    it.id.equals(normalized, ignoreCase = true) ||
                        it.displayName.equals(normalized, ignoreCase = true)
                }
                if (match != null && match != PhotoFilter.ORIGINAL) {
                    PhotoFilterProcessor.createComposeColorMatrix(match, 1f)
                } else {
                    null
                }
            }
        }
    }

    fun colorFilterForFilterName(filterName: String?): ColorFilter? {
        return colorMatrixForFilterName(filterName)?.let { ColorFilter.colorMatrix(it) }
    }

    fun matchesCustomStoryFilter(filterName: String?): Boolean {
        val normalized = filterName?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty() || normalized == "normal" || normalized == "original") return false
        return normalized in setOf(
            "warm sunset", "warm", "warm_sunset",
            "vintage", "sepia",
            "b&w", "monochrome", "grayscale",
            "cyber neon", "cyberpunk", "cyber_neon"
        ) || PhotoFilter.entries.any {
            it != PhotoFilter.ORIGINAL && (
                it.id.equals(normalized, ignoreCase = true) ||
                    it.displayName.equals(normalized, ignoreCase = true)
                )
        }
    }
}
