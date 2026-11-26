// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.photo2.screens

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner     // moved here from androidx.compose.ui.platform
import de.fh_aachen.android.photo2.R
import de.fh_aachen.android.ui_tools.LocalSnackbarHostState
import de.fh_aachen.android.ui_tools.RoundedRectangle
import de.fh_aachen.android.ui_tools.gotoSettingsActivity
import de.fh_aachen.android.ui_tools.isPermissionGranted
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val TAG = "PHOTO2"

/*
 *  CameraX, unlike the camera intent (Photo1), uses the camera itself, so it needs the
 *  CAMERA runtime permission. We ask on entering the screen, and show a hint (plus Settings)
 *  as long as it is not granted.
 */
@Composable
fun CameraScreen() {
    CameraPermissionGate { CameraPreviewWithCapture() }
}

/*
 * Shows 'content' only while the CAMERA permission is granted, otherwise a hint with
 *  'Allow camera' and 'Settings'. Shared by the camera and the scan screen.
 */
@Composable
fun CameraPermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(isPermissionGranted(Manifest.permission.CAMERA, context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted -> granted = isGranted }

    // Re-checked on every resume: the user may have granted (or revoked) it in the system
    //  settings meanwhile - 'Settings' below leads there. Before, 'granted' was checked once,
    //  and after granting in the settings the screen still said 'permission missing'.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = isPermissionGranted(Manifest.permission.CAMERA, context)
    }

    // ask once when the screen appears (a side effect, so not in the composable body)
    //
    // LaunchedEffect(key) runs on entering, and on every key change, here Unit, so once.
    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (granted) {
        content()
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            RoundedRectangle {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.permission_missing))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text(stringResource(R.string.allow_camera)) }
                    Button(onClick = { gotoSettingsActivity(context) }) { Text(stringResource(R.string.settings)) }
                }
            }
        }
    }
}

/*
 * The preview, Compose-native: CameraXViewfinder (androidx.camera:camera-compose) instead of an
 *  AndroidView with the View-based PreviewView.
 *  The handshake: the Preview use case asks for a surface to draw into - a SurfaceRequest. We
 *  keep the latest request as state, and CameraXViewfinder fulfils it. Before, a PreviewView had
 *  to be created in AndroidView's factory, reported back via state, and only then could the camera
 *  be bound - two worlds (View and Compose) that had to wait for each other.
 */
@Composable
private fun CameraPreviewWithCapture() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()

    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }

    // The use case for taking photos.
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    // MediaStore without permission works from Android 10 (API 29) on; on API 27/28 saving
    // would need WRITE_EXTERNAL_STORAGE (not covered here) - so the button is disabled there.
    val canSave = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    // Bind the camera once; the preview reports its SurfaceRequest, the viewfinder below shows it.
    LaunchedEffect(lifecycleOwner) {
        // suspends until CameraX is initialised; getInstance(context).get() would block the main thread
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider { request -> surfaceRequest = request }
        }

        try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                imageCapture
            )
        } catch (e: Exception) {            // e.g. no back camera (emulator settings)
            Log.e(TAG, "binding the camera failed", e)
            return@LaunchedEffect
        }

        /*
         * Release the camera when this screen leaves the composition.
         *  bindToLifecycle ties the camera to 'lifecycleOwner'. Under Navigation 2 that was the
         *  back stack entry, which was destroyed when you navigated away. With Navigation 3 (no
         *  lifecycle per entry) it is the Activity - so the camera kept running after leaving the
         *  screen. Waiting here until the effect is cancelled and unbinding in 'finally' makes the
         *  screen clean up after itself, whatever the navigation does.
         *
         *  Only OUR use cases, not unbindAll(): with the scan screen there is a second camera
         *  user. During the tab change NavDisplay animates, so for a moment both screens are
         *  composed - the new one binds (after its own unbindAll), then the old one's 'finally'
         *  runs. An unbindAll() here would switch off the camera of the screen we just went to.
         */
        try {
            awaitCancellation()
        } finally {
            cameraProvider.unbind(preview, imageCapture)
            surfaceRequest = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        surfaceRequest?.let { request ->
            CameraXViewfinder(
                surfaceRequest = request,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!canSave) {
                Text(stringResource(R.string.needs_android_10), style = MaterialTheme.typography.bodySmall)
            }
            Button(
                enabled = canSave,
                onClick = {
                    takePhoto(context, imageCapture) { message ->
                        scope.launch { snackbarHostState.showSnackbar(message) }
                    }
                },
            ) {
                Text(stringResource(R.string.capture))
            }
        }
    }
}

private val photoNameFormat = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

// Saves the photo into the MediaStore (Pictures/CameraX-Compose) and reports the outcome as text.
private fun takePhoto(context: Context, imageCapture: ImageCapture, onResult: (String) -> Unit) {
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, LocalDateTime.now().format(photoNameFormat))
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CameraX-Compose")     // API 29+, see canSave
    }

    val outputOptions = ImageCapture.OutputFileOptions.Builder(
        context.contentResolver,
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        contentValues
    ).build()

    imageCapture.takePicture(
        outputOptions,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onError(exc: ImageCaptureException) {
                onResult(context.getString(R.string.capture_failed, exc.message))
            }

            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                onResult(context.getString(R.string.photo_saved, output.savedUri))
            }
        }
    )
}
