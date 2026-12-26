package com.example.filters

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Materializes non-destructive [PhotoEditConfig] transformations (crop, rotation,
 * ColorMatrix filters, brightness, contrast, saturation) onto a persisted JPEG file
 * using Android [Canvas] graphics APIs.
 */
object PhotoBitmapMaterializer {

    suspend fun materializeEditedBitmap(
        context: Context,
        imageUrl: String,
        config: PhotoEditConfig,
        maxDimension: Int = 1440
    ): String? = withContext(Dispatchers.IO) {
        if (imageUrl.startsWith("file://") || imageUrl.startsWith("content://")) {
            return@withContext PhotoFilterProcessor.renderEditedUriToFile(
                context = context,
                uriString = imageUrl,
                config = config,
                maxDimension = maxDimension
            )
        }

        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return@withContext null
        }

        withTimeoutOrNull(8000L) {
            try {
                val loader = ImageLoader(context)
                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .allowHardware(false)
                    .size(maxDimension)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@withTimeoutOrNull null
                val drawable = result.drawable
                val sourceBitmap: Bitmap = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                    drawable.bitmap
                } else {
                    val w = drawable.intrinsicWidth.coerceAtLeast(1)
                    val h = drawable.intrinsicHeight.coerceAtLeast(1)
                    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                        val canvas = Canvas(bmp)
                        drawable.setBounds(0, 0, canvas.width, canvas.height)
                        drawable.draw(canvas)
                    }
                }
                val processed = PhotoFilterProcessor.applyCropAndEditWithCanvas(sourceBitmap, config)
                val savedUri = PhotoFilterProcessor.saveBitmapToEditedPostFile(context, processed)
                if (processed !== sourceBitmap) {
                    processed.recycle()
                }
                savedUri
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
        }
    }
}
