package com.example.utils

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object CameraPhotoHelper {
    private const val CAMERA_CACHE_DIR = "camera_photos"
    private const val POST_ORIGINALS_DIR = "post_originals"

    fun fileProviderAuthority(context: Context): String =
        "${context.packageName}.fileprovider"

    fun createTempCaptureFile(context: Context): File {
        val dir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        return File(dir, "capture_${UUID.randomUUID()}.jpg")
    }

    fun getUriForCaptureFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, fileProviderAuthority(context), file)

    fun persistUriToPostStorage(context: Context, sourceUri: Uri): String {
        val dir = File(context.filesDir, POST_ORIGINALS_DIR).apply { mkdirs() }
        val dest = File(dir, "post_${UUID.randomUUID()}.jpg")
        return runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            if (dest.exists() && dest.length() > 0L) {
                Uri.fromFile(dest).toString()
            } else {
                sourceUri.toString()
            }
        }.getOrElse {
            sourceUri.toString()
        }
    }

    fun persistFileToPostStorage(context: Context, tempFile: File, fallbackUri: Uri): String {
        val dir = File(context.filesDir, POST_ORIGINALS_DIR).apply { mkdirs() }
        val dest = File(dir, "camera_${UUID.randomUUID()}.jpg")
        return runCatching {
            if (tempFile.exists() && tempFile.length() > 0L) {
                tempFile.copyTo(dest, overwrite = true)
                tempFile.delete()
                Uri.fromFile(dest).toString()
            } else {
                persistUriToPostStorage(context, fallbackUri)
            }
        }.getOrElse {
            fallbackUri.toString()
        }
    }

    fun persistUriToStoryStorage(
        context: Context,
        sourceUri: Uri,
        isVideo: Boolean
    ): String {
        val dir = File(context.filesDir, "stories").apply { mkdirs() }
        val ext = if (isVideo) "mp4" else "jpg"
        val dest = File(dir, "story_pick_${UUID.randomUUID()}.$ext")
        return runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            if (dest.exists() && dest.length() > 0L) {
                Uri.fromFile(dest).toString()
            } else {
                sourceUri.toString()
            }
        }.getOrElse {
            sourceUri.toString()
        }
    }

    fun persistUriToVideoStorage(context: Context, sourceUri: Uri): String {
        val dir = File(context.filesDir, "feed_videos").apply { mkdirs() }
        val dest = File(dir, "video_${UUID.randomUUID()}.mp4")
        return runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            if (dest.exists() && dest.length() > 0L) {
                Uri.fromFile(dest).toString()
            } else {
                sourceUri.toString()
            }
        }.getOrElse {
            sourceUri.toString()
        }
    }

    fun extractVideoDurationSeconds(
        context: Context,
        uri: Uri,
        maxSeconds: Int = 30
    ): Int {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(
                android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: 5000L
            ((durationMs + 999L) / 1000L).toInt().coerceIn(1, maxSeconds)
        } catch (_: Exception) {
            5
        } finally {
            runCatching { retriever.release() }
        }
    }
}

/**
 * Reusable Compose helper that checks/requests [Manifest.permission.CAMERA] and launches
 * the system camera via [ActivityResultContracts.TakePicture] with a [FileProvider] URI.
 */
@Composable
fun rememberDeviceCameraCaptureAction(
    onPhotoCaptured: (persistedUri: String) -> Unit,
    onCameraUnavailable: () -> Unit = {}
): () -> Unit {
    val context = androidx.compose.ui.platform.LocalContext.current
    var pendingTempFile by remember { mutableStateOf<File?>(null) }
    var pendingContentUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val file = pendingTempFile
        val contentUri = pendingContentUri
        pendingTempFile = null
        pendingContentUri = null
        if (success && contentUri != null) {
            val persisted = if (file != null) {
                CameraPhotoHelper.persistFileToPostStorage(context, file, contentUri)
            } else {
                CameraPhotoHelper.persistUriToPostStorage(context, contentUri)
            }
            onPhotoCaptured(persisted)
        } else {
            file?.delete()
        }
    }

    fun launchSystemCamera() {
        runCatching {
            val file = CameraPhotoHelper.createTempCaptureFile(context)
            val uri = CameraPhotoHelper.getUriForCaptureFile(context, file)
            pendingTempFile = file
            pendingContentUri = uri
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            pendingTempFile?.delete()
            pendingTempFile = null
            pendingContentUri = null
            val message = if (err is ActivityNotFoundException) {
                "No camera app available on this device"
            } else {
                err.localizedMessage ?: "Unable to open camera"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            onCameraUnavailable()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            launchSystemCamera()
        } else {
            Toast.makeText(
                context,
                "Camera permission is required to take a photo",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    return remember(context) {
        {
            val hasCameraPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (hasCameraPermission) {
                launchSystemCamera()
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }
}
