package ch.cluf.armarium.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import ch.cluf.armarium.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun sampleSizeFor(width: Int, height: Int, maxDimension: Int): Int {
    var sample = 1
    var w = width
    var h = height
    while (w / 2 >= maxDimension || h / 2 >= maxDimension) {
        w /= 2
        h /= 2
        sample *= 2
    }
    return sample
}

private fun decodeSampled(file: File, maxDimension: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDimension)
        }
        BitmapFactory.decodeFile(file.absolutePath, options)
    } catch (_: Throwable) {
        null
    }
}

private fun decodeBytesSampled(bytes: ByteArray, maxDimension: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDimension)
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun LocalPhoto(
    file: File?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    maxDimension: Int = 800,
    contentScale: ContentScale = ContentScale.Crop,
    onClick: (() -> Unit)? = null,
) {
    val fileKey = file?.absolutePath
    val modifiedKey = file?.let { if (it.isFile) it.lastModified() else 0L } ?: 0L
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = fileKey, key2 = modifiedKey) {
        value = withContext(Dispatchers.IO) {
            file?.takeIf { it.isFile }?.let { decodeSampled(it, maxDimension) }
        }
    }
    val bmp = bitmap
    val baseModifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = baseModifier,
        )
    } else {
        Box(
            modifier = baseModifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_inventory),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun BytesPhoto(
    bytes: ByteArray,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    maxDimension: Int = 400,
    contentScale: ContentScale = ContentScale.Crop,
    onClick: (() -> Unit)? = null,
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = bytes) {
        value = withContext(Dispatchers.IO) { decodeBytesSampled(bytes, maxDimension) }
    }
    val bmp = bitmap
    val baseModifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = baseModifier,
        )
    } else {
        Box(
            modifier = baseModifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_inventory),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun PhotoViewerDialog(file: File?, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            if (file != null) {
                LocalPhoto(
                    file = file,
                    contentDescription = stringResource(R.string.cd_photo),
                    modifier = Modifier.fillMaxSize(),
                    maxDimension = 2000,
                    contentScale = ContentScale.Fit,
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.action_close),
                    tint = Color.White,
                )
            }
        }
    }
}

class ImageAcquirer internal constructor(
    val capture: () -> Unit,
    val pickFromGallery: () -> Unit,
)

/**
 * Handles the system photo picker and a FileProvider-backed TakePicture capture
 * in the app cache directory. [onImage] is called with the resulting content or
 * capture [Uri] and may suspend (IO import); temporary capture files are removed
 * once the callback completes.
 */
@Composable
fun rememberImageAcquirer(
    onImage: suspend (Uri) -> Unit,
    onFailure: (Throwable) -> Unit,
): ImageAcquirer {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pendingFile = remember { mutableStateOf<File?>(null) }
    val pendingUri = remember { mutableStateOf<Uri?>(null) }
    val imageState = rememberUpdatedState(onImage)
    val failureState = rememberUpdatedState(onFailure)

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingUri.value
        val file = pendingFile.value
        pendingUri.value = null
        pendingFile.value = null
        if (success && uri != null) {
            scope.launch {
                try {
                    imageState.value(uri)
                } catch (t: Throwable) {
                    failureState.value(t)
                } finally {
                    file?.delete()
                }
            }
        } else {
            file?.delete()
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    imageState.value(uri)
                } catch (t: Throwable) {
                    failureState.value(t)
                }
            }
        }
    }

    return ImageAcquirer(
        capture = {
            try {
                val captureDir = File(context.cacheDir, "captures").apply { mkdirs() }
                val file = File.createTempFile("armarium_capture_", ".jpg", captureDir)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                pendingFile.value = file
                pendingUri.value = uri
                takePicture.launch(uri)
            } catch (t: Throwable) {
                failureState.value(t)
            }
        },
        pickFromGallery = {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
    )
}
