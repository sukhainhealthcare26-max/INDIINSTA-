package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.utils.CameraPhotoHelper

data class CameraXHandles(
    val camera: Camera? = null,
    val imageCapture: ImageCapture? = null,
    val videoCapture: VideoCapture<Recorder>? = null,
    val isHardwareReady: Boolean = false
)

/**
 * Lifecycle-safe CameraX PreviewView wrapper for Compose.
 * Binds CameraX use cases only when lens facing, permission, or video-capture capability changes,
 * preventing mid-recording unbind/rebind flickering on recomposition.
 */
@Composable
fun CameraXPreviewSurface(
    hasCameraPermission: Boolean,
    isFrontCamera: Boolean,
    isFlashOn: Boolean,
    fallbackBackdropUrl: String,
    fallbackContentDescription: String,
    enableVideoCapture: Boolean = false,
    onHandlesChanged: (CameraXHandles) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var activeHandles by remember { mutableStateOf(CameraXHandles()) }

    DisposableEffect(previewView, hasCameraPermission, isFrontCamera, enableVideoCapture, lifecycleOwner) {
        val currentPreviewView = previewView
        if (!hasCameraPermission || isRobolectric || currentPreviewView == null) {
            val reset = CameraXHandles()
            activeHandles = reset
            onHandlesChanged(reset)
            onDispose { }
        } else {
            var disposed = false
            var boundProvider: ProcessCameraProvider? = null
            val providerFuture = ProcessCameraProvider.getInstance(currentPreviewView.context)
            val mainExecutor = ContextCompat.getMainExecutor(currentPreviewView.context)

            providerFuture.addListener({
                if (disposed) return@addListener
                try {
                    val provider = providerFuture.get()
                    boundProvider = provider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = currentPreviewView.surfaceProvider
                    }
                    val imgCap = ImageCapture.Builder()
                        .setFlashMode(
                            if (isFlashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                        )
                        .build()
                    val vidCap = if (enableVideoCapture) {
                        val recorder = Recorder.Builder()
                            .setQualitySelector(QualitySelector.from(Quality.HD))
                            .build()
                        VideoCapture.withOutput(recorder)
                    } else {
                        null
                    }
                    val selector = if (isFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    provider.unbindAll()
                    val camera = if (vidCap != null) {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCap, vidCap)
                    } else {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCap)
                    }
                    val updated = CameraXHandles(
                        camera = camera,
                        imageCapture = imgCap,
                        videoCapture = vidCap,
                        isHardwareReady = true
                    )
                    activeHandles = updated
                    onHandlesChanged(updated)
                } catch (_: Exception) {
                    val fallback = CameraXHandles()
                    activeHandles = fallback
                    onHandlesChanged(fallback)
                }
            }, mainExecutor)

            onDispose {
                disposed = true
                runCatching { boundProvider?.unbindAll() }
            }
        }
    }

    LaunchedEffect(isFlashOn, activeHandles.camera, activeHandles.imageCapture) {
        val cam = activeHandles.camera
        if (cam != null) {
            val hasFlash = runCatching { cam.cameraInfo.hasFlashUnit() }.getOrDefault(false)
            if (hasFlash) {
                runCatching { cam.cameraControl.enableTorch(isFlashOn) }
            }
        }
        activeHandles.imageCapture?.flashMode = if (isFlashOn) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    Box(modifier = modifier) {
        if (hasCameraPermission && !isRobolectric) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }.also { previewView = it }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!hasCameraPermission || !activeHandles.isHardwareReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF141E30), Color(0xFF243B55))))
            ) {
                if (fallbackBackdropUrl.isNotBlank()) {
                    AsyncImage(
                        model = fallbackBackdropUrl,
                        contentDescription = fallbackContentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

fun captureCameraXPhotoToPostStorage(
    context: Context,
    handles: CameraXHandles,
    hasCameraPermission: Boolean,
    fallbackBackdropUrl: String,
    onCaptured: (String) -> Unit
) {
    val ic = handles.imageCapture
    if (hasCameraPermission && handles.isHardwareReady && ic != null) {
        try {
            val tempFile = CameraPhotoHelper.createTempCaptureFile(context)
            val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
            ic.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        val uri = Uri.fromFile(tempFile)
                        val persisted = CameraPhotoHelper.persistFileToPostStorage(context, tempFile, uri)
                        onCaptured(persisted)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        tempFile.delete()
                        onCaptured(fallbackBackdropUrl)
                    }
                }
            )
        } catch (_: Exception) {
            onCaptured(fallbackBackdropUrl)
        }
    } else {
        onCaptured(fallbackBackdropUrl)
    }
}
