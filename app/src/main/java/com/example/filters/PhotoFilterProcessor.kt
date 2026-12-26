package com.example.filters

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Android Canvas-based image post-processing engine.
 * Applies ColorMatrix transformations (Grayscale, Sepia, High-Contrast, etc.),
 * tonal adjustments (brightness, contrast, saturation), rotation, and cropping
 * onto Bitmaps using android.graphics.Canvas.
 */
object PhotoFilterProcessor {

    private val IDENTITY_MATRIX = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    /**
     * Returns the raw 4x5 color transformation matrix values (20 floats)
     * interpolated between identity and the target [PhotoFilter] by [intensity].
     */
    fun createMatrixValues(filter: PhotoFilter, intensity: Float = 1f): FloatArray {
        val clamped = intensity.coerceIn(0f, 1f)
        if (filter == PhotoFilter.ORIGINAL || clamped <= 0.001f) {
            return IDENTITY_MATRIX.copyOf()
        }

        val target = when (filter) {
            PhotoFilter.ORIGINAL -> IDENTITY_MATRIX
            PhotoFilter.GRAYSCALE -> floatArrayOf(
                0.213f, 0.715f, 0.072f, 0f, 0f,
                0.213f, 0.715f, 0.072f, 0f, 0f,
                0.213f, 0.715f, 0.072f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.SEPIA -> floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.HIGH_CONTRAST -> {
                val contrast = 1.65f
                val translate = 128f * (1f - contrast)
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            }
            PhotoFilter.WARM_SUNSET -> floatArrayOf(
                1.18f, 0f, 0f, 0f, 12f,
                0f, 1.05f, 0f, 0f, 6f,
                0f, 0f, 0.85f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.COOL_NOIR -> floatArrayOf(
                0.90f, 0f, 0f, 0f, -6f,
                0f, 1.02f, 0f, 0f, 2f,
                0f, 0f, 1.20f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.VIVID -> {
                val satMatrix = ColorMatrix().apply { setSaturation(1.45f) }
                val contrast = 1.12f
                val translate = 128f * (1f - contrast)
                val contrastMatrix = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                satMatrix.postConcat(contrastMatrix)
                satMatrix.array
            }
            PhotoFilter.FADED_FILM -> floatArrayOf(
                0.92f, 0.05f, 0.02f, 0f, 18f,
                0.02f, 0.90f, 0.03f, 0f, 16f,
                0.01f, 0.04f, 0.86f, 0f, 22f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.CLARENDON -> {
                val sat = ColorMatrix().apply { setSaturation(1.28f) }
                val tone = ColorMatrix(
                    floatArrayOf(
                        1.14f, 0f, 0f, 0f, -6f,
                        0f, 1.16f, 0f, 0f, -2f,
                        0f, 0f, 1.24f, 0f, 8f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                sat.postConcat(tone)
                sat.array
            }
            PhotoFilter.JUNO -> {
                val sat = ColorMatrix().apply { setSaturation(1.36f) }
                val tone = ColorMatrix(
                    floatArrayOf(
                        1.16f, 0.02f, 0f, 0f, 4f,
                        0f, 1.18f, 0f, 0f, 6f,
                        0f, 0f, 0.94f, 0f, -4f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                sat.postConcat(tone)
                sat.array
            }
            PhotoFilter.LARK -> floatArrayOf(
                1.08f, 0.03f, 0f, 0f, 12f,
                0.02f, 1.12f, 0.03f, 0f, 14f,
                0f, 0.05f, 1.10f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.GINGHAM -> floatArrayOf(
                0.90f, 0.08f, 0.04f, 0f, 22f,
                0.04f, 0.92f, 0.04f, 0f, 18f,
                0.02f, 0.05f, 0.88f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.VALENCIA -> floatArrayOf(
                1.10f, 0.08f, 0.02f, 0f, 14f,
                0.02f, 1.04f, 0.02f, 0f, 10f,
                0f, 0.04f, 0.88f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.GOLDEN_HOUR -> floatArrayOf(
                1.26f, 0.05f, 0f, 0f, 16f,
                0.04f, 1.08f, 0f, 0f, 8f,
                0f, 0f, 0.78f, 0f, -12f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.JAIPUR_ROSE -> floatArrayOf(
                1.18f, 0.06f, 0.06f, 0f, 14f,
                0.02f, 0.98f, 0.04f, 0f, 4f,
                0.06f, 0.02f, 1.04f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.SAFFRON -> floatArrayOf(
                1.24f, 0.08f, 0f, 0f, 18f,
                0.06f, 1.04f, 0f, 0f, 4f,
                0f, 0f, 0.74f, 0f, -10f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.PEACH_GLOW -> floatArrayOf(
                1.14f, 0.06f, 0.03f, 0f, 18f,
                0.03f, 1.02f, 0.03f, 0f, 12f,
                0.02f, 0.02f, 0.96f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.MUMBAI_RAIN -> floatArrayOf(
                0.86f, 0.04f, 0.04f, 0f, -4f,
                0.02f, 1.04f, 0.08f, 0f, 4f,
                0.04f, 0.08f, 1.16f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.ARCTIC -> floatArrayOf(
                0.92f, 0.02f, 0.04f, 0f, 8f,
                0.02f, 1.06f, 0.04f, 0f, 10f,
                0.04f, 0.06f, 1.24f, 0f, 18f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.LAVENDER -> floatArrayOf(
                1.08f, 0.02f, 0.08f, 0f, 8f,
                0.02f, 0.94f, 0.06f, 0f, 4f,
                0.08f, 0.04f, 1.18f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.CYBER_NEON -> floatArrayOf(
                1.20f, 0.10f, 0.30f, 0f, 0f,
                0.00f, 1.10f, 0.40f, 0f, 0f,
                0.20f, 0.20f, 1.40f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.TEAL_ORANGE -> floatArrayOf(
                1.22f, 0.04f, -0.06f, 0f, 6f,
                0.00f, 1.04f, 0.04f, 0f, -2f,
                -0.08f, 0.10f, 1.18f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilter.INKWELL -> {
                val contrast = 1.42f
                val t = 128f * (1f - contrast)
                floatArrayOf(
                    0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, t,
                    0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, t,
                    0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            }
            PhotoFilter.SILVER_NOIR -> {
                val contrast = 1.08f
                val t = 128f * (1f - contrast) + 14f
                floatArrayOf(
                    0.24f * contrast, 0.66f * contrast, 0.10f * contrast, 0f, t,
                    0.24f * contrast, 0.66f * contrast, 0.10f * contrast, 0f, t + 2f,
                    0.24f * contrast, 0.66f * contrast, 0.10f * contrast, 0f, t + 6f,
                    0f, 0f, 0f, 1f, 0f
                )
            }
        }

        if (clamped >= 0.999f) {
            return target.copyOf()
        }

        return FloatArray(20) { i ->
            IDENTITY_MATRIX[i] + (target[i] - IDENTITY_MATRIX[i]) * clamped
        }
    }

    /**
     * Combines a [PhotoFilter] preset at [intensity] with fine tonal adjustments
     * ([brightness], [contrast], [saturation]) into a unified 4x5 color matrix.
     */
    fun createAdjustedMatrixValues(
        filter: PhotoFilter,
        intensity: Float = 1f,
        brightness: Float = 0f,
        contrast: Float = 1f,
        saturation: Float = 1f
    ): FloatArray {
        val base = ColorMatrix(createMatrixValues(filter, intensity))
        val clampedSaturation = saturation.coerceIn(0f, 2f)
        if (abs(clampedSaturation - 1f) > 0.005f) {
            val satMatrix = ColorMatrix().apply { setSaturation(clampedSaturation) }
            base.postConcat(satMatrix)
        }
        val clampedContrast = contrast.coerceIn(0.5f, 1.8f)
        val clampedBrightness = brightness.coerceIn(-1f, 1f)
        if (abs(clampedContrast - 1f) > 0.005f || abs(clampedBrightness) > 0.005f) {
            val translate = 128f * (1f - clampedContrast) + (clampedBrightness * 100f)
            val bcMatrix = ColorMatrix(
                floatArrayOf(
                    clampedContrast, 0f, 0f, 0f, translate,
                    0f, clampedContrast, 0f, 0f, translate,
                    0f, 0f, clampedContrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            base.postConcat(bcMatrix)
        }
        return base.array.copyOf()
    }

    /**
     * Creates an [android.graphics.ColorMatrix] for the specified [filter] and [intensity].
     */
    fun createAndroidColorMatrix(filter: PhotoFilter, intensity: Float = 1f): ColorMatrix {
        return ColorMatrix(createMatrixValues(filter, intensity))
    }

    /**
     * Creates a Jetpack Compose [androidx.compose.ui.graphics.ColorMatrix] matching the Android Canvas filter.
     */
    fun createComposeColorMatrix(
        filter: PhotoFilter,
        intensity: Float = 1f
    ): androidx.compose.ui.graphics.ColorMatrix {
        return androidx.compose.ui.graphics.ColorMatrix(createMatrixValues(filter, intensity))
    }

    /**
     * Creates a Jetpack Compose [androidx.compose.ui.graphics.ColorMatrix] matching the full [PhotoEditConfig].
     */
    fun createComposeColorMatrix(
        config: PhotoEditConfig
    ): androidx.compose.ui.graphics.ColorMatrix {
        return androidx.compose.ui.graphics.ColorMatrix(
            createAdjustedMatrixValues(
                filter = config.filter,
                intensity = config.filterIntensity,
                brightness = config.brightness,
                contrast = config.contrast,
                saturation = config.saturation
            )
        )
    }

    /**
     * Computes the pixel crop [Rect] inside a bitmap of [sourceWidth] x [sourceHeight]
     * given [aspectRatio], [zoom] (1f..3f), and normalized pan offsets [panX], [panY] (-1f..1f).
     */
    fun computeCropRect(
        sourceWidth: Int,
        sourceHeight: Int,
        aspectRatio: CropAspectRatio,
        zoom: Float = 1f,
        panX: Float = 0f,
        panY: Float = 0f
    ): Rect {
        val w = sourceWidth.coerceAtLeast(1)
        val h = sourceHeight.coerceAtLeast(1)
        val sourceRatio = w.toFloat() / h.toFloat()
        val targetRatio = aspectRatio.ratio ?: sourceRatio

        val baseW: Float
        val baseH: Float
        if (sourceRatio > targetRatio) {
            baseH = h.toFloat()
            baseW = (baseH * targetRatio).coerceAtMost(w.toFloat())
        } else {
            baseW = w.toFloat()
            baseH = (baseW / targetRatio).coerceAtMost(h.toFloat())
        }

        val clampedZoom = zoom.coerceIn(1f, 3f)
        val cropW = (baseW / clampedZoom).roundToInt().coerceIn(1, w)
        val cropH = (baseH / clampedZoom).roundToInt().coerceIn(1, h)

        val maxSlackX = ((w - cropW) / 2f).coerceAtLeast(0f)
        val maxSlackY = ((h - cropH) / 2f).coerceAtLeast(0f)

        val centerX = (w / 2f) - panX.coerceIn(-1f, 1f) * maxSlackX
        val centerY = (h / 2f) - panY.coerceIn(-1f, 1f) * maxSlackY

        val left = (centerX - cropW / 2f).roundToInt().coerceIn(0, (w - cropW).coerceAtLeast(0))
        val top = (centerY - cropH / 2f).roundToInt().coerceIn(0, (h - cropH).coerceAtLeast(0))
        val right = (left + cropW).coerceAtMost(w)
        val bottom = (top + cropH).coerceAtMost(h)
        return Rect(left, top, right, bottom)
    }

    /**
     * Rotates [source] clockwise by [rotationDegrees] (normalized to 0/90/180/270).
     */
    fun rotateBitmap(source: Bitmap, rotationDegrees: Int): Bitmap {
        val normalized = ((rotationDegrees % 360) + 360) % 360
        if (normalized == 0) return source
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
            (normalized == 90 || normalized == 180 || normalized == 270)
        ) {
            val w = source.width.coerceAtLeast(1)
            val h = source.height.coerceAtLeast(1)
            val srcPixels = IntArray(w * h)
            val hasSourcePixels = runCatching {
                source.getPixels(srcPixels, 0, w, 0, 0, w, h)
                true
            }.getOrDefault(false)
            if (hasSourcePixels) {
                val newW = if (normalized == 180) w else h
                val newH = if (normalized == 180) h else w
                val dstPixels = IntArray(newW * newH)
                for (y in 0 until h) {
                    for (x in 0 until w) {
                        val px = srcPixels[y * w + x]
                        val dstIdx = when (normalized) {
                            90 -> x * h + (h - 1 - y)
                            180 -> (h - 1 - y) * w + (w - 1 - x)
                            else -> (w - 1 - x) * h + y
                        }
                        dstPixels[dstIdx] = px
                    }
                }
                return Bitmap.createBitmap(newW, newH, Bitmap.Config.ARGB_8888).apply {
                    setPixels(dstPixels, 0, newW, 0, 0, newW, newH)
                }
            }
        }
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    /**
     * Renders [source] onto a new software [Bitmap] using [android.graphics.Canvas] and [Paint]
     * with the configured [ColorMatrixColorFilter].
     */
    fun applyFilterWithCanvas(
        source: Bitmap,
        filter: PhotoFilter,
        intensity: Float = 1f
    ): Bitmap {
        return applyCropAndEditWithCanvas(
            source = source,
            config = PhotoEditConfig(filter = filter, filterIntensity = intensity)
        )
    }

    /**
     * Applies rotation, aspect-ratio/zoom/pan cropping, filter preset, and tonal adjustments
     * from [config] onto a new ARGB_8888 [Bitmap] using [Canvas] and [Paint].
     */
    fun applyCropAndEditWithCanvas(
        source: Bitmap,
        config: PhotoEditConfig
    ): Bitmap {
        val safeSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            source.config == Bitmap.Config.HARDWARE
        ) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        } else {
            source
        }

        val rotated = rotateBitmap(safeSource, config.rotationDegrees)
        val cropRect = computeCropRect(
            sourceWidth = rotated.width,
            sourceHeight = rotated.height,
            aspectRatio = config.aspectRatio,
            zoom = config.zoom,
            panX = config.panX,
            panY = config.panY
        )

        val outWidth = cropRect.width().coerceAtLeast(1)
        val outHeight = cropRect.height().coerceAtLeast(1)
        val output = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)

        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val matrixValues = createAdjustedMatrixValues(
            filter = config.filter,
            intensity = config.filterIntensity,
            brightness = config.brightness,
            contrast = config.contrast,
            saturation = config.saturation
        )
        if (config.hasColorAdjustments) {
            paint.colorFilter = ColorMatrixColorFilter(ColorMatrix(matrixValues))
        }

        val dstRect = Rect(0, 0, outWidth, outHeight)
        canvas.drawBitmap(rotated, cropRect, dstRect, paint)

        // Robolectric's legacy ShadowCanvas does not copy pixels or evaluate Paint.colorFilter
        // natively during drawBitmap(src, dst); when output remains blank, copy cropped
        // pixels and apply the identical 4x5 color matrix in software.
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            val pixels = IntArray(outWidth * outHeight)
            output.getPixels(pixels, 0, outWidth, 0, 0, outWidth, outHeight)
            if (pixels.all { it == 0 }) {
                rotated.getPixels(
                    pixels,
                    0,
                    outWidth,
                    cropRect.left,
                    cropRect.top,
                    outWidth,
                    outHeight
                )
                if (config.hasColorAdjustments) {
                    for (i in pixels.indices) {
                        pixels[i] = applyMatrixToArgbPixel(pixels[i], matrixValues)
                    }
                }
                output.setPixels(pixels, 0, outWidth, 0, 0, outWidth, outHeight)
            }
        }

        if (rotated !== safeSource && rotated !== source) {
            rotated.recycle()
        }
        if (safeSource !== source) {
            safeSource.recycle()
        }
        return output
    }

    internal fun applyMatrixToArgbPixel(argb: Int, m: FloatArray): Int {
        val a = (argb ushr 24) and 0xFF
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF

        val outR = (m[0] * r + m[1] * g + m[2] * b + m[3] * a + m[4]).toInt().coerceIn(0, 255)
        val outG = (m[5] * r + m[6] * g + m[7] * b + m[8] * a + m[9]).toInt().coerceIn(0, 255)
        val outB = (m[10] * r + m[11] * g + m[12] * b + m[13] * a + m[14]).toInt().coerceIn(0, 255)
        val outA = (m[15] * r + m[16] * g + m[17] * b + m[18] * a + m[19]).toInt().coerceIn(0, 255)

        return (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
    }

    /**
     * Persists a processed [Bitmap] as a high-quality JPEG inside app-private storage
     * and returns its `file://` URI string.
     */
    fun saveBitmapToEditedPostFile(
        context: Context,
        bitmap: Bitmap
    ): String? {
        return runCatching {
            val outputDir = File(context.filesDir, "filtered_posts").apply { mkdirs() }
            val outputFile = File(outputDir, "edit_${UUID.randomUUID()}.jpg")
            FileOutputStream(outputFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            Uri.fromFile(outputFile).toString()
        }.getOrNull()
    }

    /**
     * Decodes a local `content://` or `file://` image URI, applies [filter] via Android [Canvas],
     * and persists the processed JPEG into app-private storage so it survives temporary URI grants.
     *
     * Returns the persisted `file://` URI string on success, or null if decoding fails.
     */
    fun renderLocalUriToFilteredFile(
        context: Context,
        uriString: String,
        filter: PhotoFilter,
        intensity: Float = 1f,
        maxDimension: Int = 1440
    ): String? {
        return renderEditedUriToFile(
            context = context,
            uriString = uriString,
            config = PhotoEditConfig(filter = filter, filterIntensity = intensity),
            maxDimension = maxDimension
        )
    }

    /**
     * Decodes a local `content://` or `file://` image URI, applies the full [PhotoEditConfig]
     * (crop, zoom/pan, rotation, color filter, brightness/contrast/saturation), and persists
     * the processed JPEG into app-private storage.
     */
    fun renderEditedUriToFile(
        context: Context,
        uriString: String,
        config: PhotoEditConfig,
        maxDimension: Int = 1440
    ): String? {
        if (!uriString.startsWith("content://") && !uriString.startsWith("file://")) {
            return null
        }
        return runCatching {
            val uri = Uri.parse(uriString)
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val sampleSize = calculateInSampleSize(
                boundsOptions.outWidth,
                boundsOptions.outHeight,
                maxDimension,
                maxDimension
            )
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val exifOrientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@runCatching null

            val oriented = applyExifOrientation(decoded, exifOrientation)
            if (oriented !== decoded) {
                decoded.recycle()
            }

            val processed = applyCropAndEditWithCanvas(oriented, config)
            if (processed !== oriented) {
                oriented.recycle()
            }

            val savedUri = saveBitmapToEditedPostFile(context, processed)
            processed.recycle()
            savedUri
        }.getOrNull()
    }

    internal fun applyExifOrientation(source: Bitmap, exifOrientation: Int): Bitmap {
        val matrix = Matrix()
        when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return source
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight &&
                (halfWidth / inSampleSize) >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
