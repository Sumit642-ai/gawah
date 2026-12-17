package com.gawah.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File

/** Holds the bound camera so screens can take a photo and switch the torch. */
class CameraHolder {
    var camera: Camera? by mutableStateOf(null)
    var capture: ImageCapture? = null
    var failed by mutableStateOf(false)

    val hasTorch: Boolean get() = camera?.cameraInfo?.hasFlashUnit() == true

    fun torch(on: Boolean) { camera?.cameraControl?.enableTorch(on) }

    fun take(context: Context, file: File, done: (File?) -> Unit) {
        val c = capture ?: return done(null)
        c.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) = done(file)
                override fun onError(exception: ImageCaptureException) = done(null)
            },
        )
    }
}

fun hasCameraPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** Camera permission state plus a request function. */
class CameraPermission(granted: Boolean) {
    var granted by mutableStateOf(granted)
    var asked by mutableStateOf(false)
    var request: () -> Unit = {}
}

@Composable
fun rememberCameraPermission(): CameraPermission {
    val context = LocalContext.current
    val state = remember { CameraPermission(hasCameraPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        state.granted = it
        state.asked = true
    }
    state.request = { launcher.launch(Manifest.permission.CAMERA) }
    return state
}

/** Live back-camera preview filling [modifier]. Unbinds when it leaves the screen. */
@Composable
fun CameraPreview(holder: CameraHolder, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            runCatching {
                val p = future.get()
                provider = p
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .build()
                p.unbindAll()
                holder.camera = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                holder.capture = capture
                holder.failed = false
            }.onFailure { holder.failed = true }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            holder.torch(false)
            provider?.unbindAll()
            holder.camera = null
            holder.capture = null
        }
    }
    AndroidView(factory = { view }, modifier = modifier)
}
