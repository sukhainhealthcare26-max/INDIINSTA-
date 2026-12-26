package com.example.filters

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import coil.size.Size
import coil.transform.Transformation

/**
 * Coil [Transformation] that applies a [PhotoFilter] at [intensity] using
 * [PhotoFilterProcessor.applyFilterWithCanvas] on Android Canvas.
 */
class CoilPhotoFilterTransformation(
    val filter: PhotoFilter,
    val intensity: Float = 1f
) : Transformation {

    private val quantizedIntensity: Int = (intensity.coerceIn(0f, 1f) * 100).toInt()

    override val cacheKey: String = "photo_filter_${filter.id}_$quantizedIntensity"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        if (filter == PhotoFilter.ORIGINAL || quantizedIntensity <= 0) {
            return input
        }
        return PhotoFilterProcessor.applyFilterWithCanvas(
            source = input,
            filter = filter,
            intensity = quantizedIntensity / 100f
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CoilPhotoFilterTransformation) return false
        return filter == other.filter && quantizedIntensity == other.quantizedIntensity
    }

    override fun hashCode(): Int {
        var result = filter.hashCode()
        result = 31 * result + quantizedIntensity
        return result
    }
}

/**
 * Builds a Coil [ImageRequest] with [CoilPhotoFilterTransformation] applied when
 * [filter] is not [PhotoFilter.ORIGINAL].
 */
fun buildFilteredImageRequest(
    context: Context,
    imageUrl: String,
    filter: PhotoFilter,
    intensity: Float = 1f,
    crossfade: Boolean = true
): ImageRequest {
    val builder = ImageRequest.Builder(context)
        .data(imageUrl)
        .allowHardware(false)
        .crossfade(crossfade)

    if (filter != PhotoFilter.ORIGINAL && intensity > 0.01f) {
        builder.transformations(CoilPhotoFilterTransformation(filter, intensity))
    }

    return builder.build()
}

/**
 * Remembers a Coil [ImageRequest] configured with [CoilPhotoFilterTransformation].
 */
@Composable
fun rememberFilteredImageRequest(
    imageUrl: String,
    filter: PhotoFilter,
    intensity: Float = 1f,
    crossfade: Boolean = true
): ImageRequest {
    val context = LocalContext.current
    val quantized = (intensity.coerceIn(0f, 1f) * 100).toInt()
    return remember(context, imageUrl, filter, quantized, crossfade) {
        buildFilteredImageRequest(
            context = context,
            imageUrl = imageUrl,
            filter = filter,
            intensity = quantized / 100f,
            crossfade = crossfade
        )
    }
}

/**
 * Coil [Transformation] supporting full [PhotoEditConfig] (crop, zoom/pan, rotation,
 * color filter preset, brightness, contrast, and saturation).
 */
class CoilPhotoEditTransformation(
    val config: PhotoEditConfig
) : Transformation {

    private val quantizedIntensity: Int = (config.filterIntensity.coerceIn(0f, 1f) * 100).toInt()
    private val quantizedBrightness: Int = (config.brightness.coerceIn(-1f, 1f) * 100).toInt()
    private val quantizedContrast: Int = (config.contrast.coerceIn(0.5f, 1.8f) * 100).toInt()
    private val quantizedSaturation: Int = (config.saturation.coerceIn(0f, 2f) * 100).toInt()
    private val quantizedZoom: Int = (config.zoom.coerceIn(1f, 3f) * 100).toInt()
    private val quantizedPanX: Int = (config.panX.coerceIn(-1f, 1f) * 100).toInt()
    private val quantizedPanY: Int = (config.panY.coerceIn(-1f, 1f) * 100).toInt()
    private val normalizedRotation: Int = ((config.rotationDegrees % 360) + 360) % 360

    override val cacheKey: String = buildString {
        append("photo_edit_")
        append(config.filter.id).append('_').append(quantizedIntensity).append('_')
        append(quantizedBrightness).append('_').append(quantizedContrast).append('_')
        append(quantizedSaturation).append('_').append(config.aspectRatio.id).append('_')
        append(quantizedZoom).append('_').append(quantizedPanX).append('_').append(quantizedPanY).append('_')
        append(normalizedRotation)
    }

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        if (!config.isModified) {
            return input
        }
        return PhotoFilterProcessor.applyCropAndEditWithCanvas(
            source = input,
            config = config
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CoilPhotoEditTransformation) return false
        return cacheKey == other.cacheKey
    }

    override fun hashCode(): Int = cacheKey.hashCode()
}

/**
 * Builds a Coil [ImageRequest] applying [PhotoEditConfig] transformations when modified.
 */
fun buildEditedImageRequest(
    context: Context,
    imageUrl: String,
    config: PhotoEditConfig,
    crossfade: Boolean = true
): ImageRequest {
    val builder = ImageRequest.Builder(context)
        .data(imageUrl)
        .allowHardware(false)
        .crossfade(crossfade)

    if (config.isModified) {
        builder.transformations(CoilPhotoEditTransformation(config))
    }

    return builder.build()
}

/**
 * Remembers a Coil [ImageRequest] configured with [CoilPhotoEditTransformation].
 */
@Composable
fun rememberEditedImageRequest(
    imageUrl: String,
    config: PhotoEditConfig,
    crossfade: Boolean = true
): ImageRequest {
    val context = LocalContext.current
    val cacheSignature = remember(config) { CoilPhotoEditTransformation(config).cacheKey }
    return remember(context, imageUrl, cacheSignature, crossfade) {
        buildEditedImageRequest(
            context = context,
            imageUrl = imageUrl,
            config = config,
            crossfade = crossfade
        )
    }
}
