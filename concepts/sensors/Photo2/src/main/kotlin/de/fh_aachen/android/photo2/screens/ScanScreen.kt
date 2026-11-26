// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.photo2.screens

import android.util.Log
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import de.fh_aachen.android.photo2.R
import kotlinx.coroutines.awaitCancellation

private const val TAG = "PHOTO2-SCAN"

// What the screen shows of a detected code.
private data class ScannedCode(val value: String, val format: String, val url: String?)

/*
 * Scanning the 'Photo2 way': our own camera, analysed live.
 *  A third use case next to Preview and ImageCapture: ImageAnalysis delivers camera frames
 *  continuously, and MlKitAnalyzer (androidx.camera:camera-mlkit-vision) hands each frame to
 *  ML Kit's barcode scanner and gives us the result. No button: as soon as a code is in view,
 *  its content appears. That is exactly what the intent (Photo1) can never do - it only ever
 *  returns the finished photo.
 *  Compared with the Google code scanner in Photo1: CAMERA permission and more code, but our
 *  own UI, no Play services needed (the ML model is bundled in the APK), and every frame is ours.
 */
@Composable
fun ScanScreen() {
    CameraPermissionGate { LiveScanner() }
}

@Composable
private fun LiveScanner() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uriHandler = LocalUriHandler.current

    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
    var code by remember { mutableStateOf<ScannedCode?>(null) }     // the latest code in view

    // ML Kit's scanner holds native resources: create it once, close it when the screen goes.
    //  Without options it looks for all formats (QR, EAN, Code 128, ...); setBarcodeFormats(...)
    //  on BarcodeScannerOptions would restrict it, which is faster.
    val barcodeScanner = remember { BarcodeScanning.getClient() }
    DisposableEffect(barcodeScanner) {
        onDispose { barcodeScanner.close() }
    }

    LaunchedEffect(lifecycleOwner) {
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider { request -> surfaceRequest = request }
        }

        /*
         * The analysis use case. STRATEGY_KEEP_ONLY_LATEST (the default): while ML Kit is still
         *  busy with a frame, newer frames are dropped instead of queued - for live analysis only
         *  the current picture matters (the same idea as a conflated StateFlow).
         *  COORDINATE_SYSTEM_ORIGINAL: we only read the content, so no coordinate conversion.
         *  Drawing a frame around the code on screen would need the bounding box converted from
         *  camera to screen coordinates - a topic of its own.
         */
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also {
                it.setAnalyzer(
                    mainExecutor,
                    MlKitAnalyzer(listOf(barcodeScanner), ImageAnalysis.COORDINATE_SYSTEM_ORIGINAL, mainExecutor) { result ->
                        val barcode = result.getValue(barcodeScanner)?.firstOrNull() ?: return@MlKitAnalyzer
                        val value = barcode.rawValue ?: return@MlKitAnalyzer
                        // keep the last code on screen, even when the camera moves away from it
                        code = ScannedCode(
                            value = value,
                            format = formatName(barcode.format),
                            url = if (barcode.valueType == Barcode.TYPE_URL) barcode.url?.url else null,
                        )
                    }
                )
            }

        try {
            cameraProvider.unbindAll()      // take the camera over from whoever had it
            cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
        } catch (e: Exception) {            // e.g. no back camera (emulator settings)
            Log.e(TAG, "binding the camera failed", e)
            return@LaunchedEffect
        }

        // as in CameraScreen: release only our own use cases when the screen leaves
        try {
            awaitCancellation()
        } finally {
            analysis.clearAnalyzer()
            cameraProvider.unbind(preview, analysis)
            surfaceRequest = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        surfaceRequest?.let { request ->
            CameraXViewfinder(surfaceRequest = request, modifier = Modifier.fillMaxSize())
        }

        // the result as an overlay at the bottom, readable on any camera picture
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val current = code
            if (current == null) {
                Text(stringResource(R.string.scan_point_at_code))
            } else {
                Text(stringResource(R.string.scan_result, current.format, current.value), style = MaterialTheme.typography.bodyLarge)
                current.url?.let { url ->
                    OutlinedButton(onClick = { uriHandler.openUri(url) }) { Text(stringResource(R.string.scan_open_link)) }
                }
            }
        }
    }
}

// A few common formats by name; the rest as a number (see Barcode.FORMAT_*).
private fun formatName(format: Int): String = when (format) {
    Barcode.FORMAT_QR_CODE -> "QR code"
    Barcode.FORMAT_EAN_13 -> "EAN-13"
    Barcode.FORMAT_EAN_8 -> "EAN-8"
    Barcode.FORMAT_CODE_128 -> "Code 128"
    Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
    else -> "format $format"
}
