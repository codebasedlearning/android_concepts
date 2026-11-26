// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.photo1.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import de.fh_aachen.android.photo1.R
import de.fh_aachen.android.ui_tools.RoundedRectangle
import de.fh_aachen.android.ui_tools.RoundedRectangleWithText

/*
 * Scanning QR and barcodes the 'Photo1 way': borrowed, like the camera intent.
 *  The Google code scanner is a complete scanner screen inside Google Play services. Our app
 *  only asks for a scan and gets the result - no CAMERA permission (Play services uses the camera,
 *  not us), no camera code, no ML model in our APK. Photo2 does the same with its own camera.
 *
 *  The limits: the device needs Google Play services (some emulator images and de-Googled phones
 *  have none), and the scanner screen cannot be customized.
 *
 *  The API is not an Activity result contract but a Play services 'Task' with listeners. If our
 *  Activity is recreated while the scanner is open (rotation), the listeners belong to the old
 *  one and the result is lost - simply scan again. (With kotlinx-coroutines-play-services the
 *  Task could also be awaited in a coroutine: scanner.startScan().await().)
 */
@Composable
fun ScanScreen() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    // the last result survives rotation and tab switches (strings fit into a Bundle)
    var scannedValue by rememberSaveable { mutableStateOf<String?>(null) }
    var scannedFormat by rememberSaveable { mutableStateOf<String?>(null) }
    var scannedUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    val cancelledText = stringResource(R.string.scan_cancelled)
    val failedText = stringResource(R.string.scan_failed)

    // Auto-zoom (since 16.1.0): the scanner zooms in by itself when a code is far away.
    val scanner = remember {
        GmsBarcodeScanning.getClient(
            context,
            GmsBarcodeScannerOptions.Builder().enableAutoZoom().build()
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RoundedRectangleWithText(text = "Photo 1 - Scan")
        Spacer(modifier = Modifier.height(16.dp))
        RoundedRectangle(modifier = Modifier.padding(8.dp)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.scan_hint), style = MaterialTheme.typography.bodySmall)

                Button(onClick = {
                    message = null
                    scanner.startScan()
                        .addOnSuccessListener { barcode ->
                            scannedValue = barcode.rawValue
                            scannedFormat = formatName(barcode.format)
                            // ML Kit also parses the content: a URL, Wi-Fi credentials, a contact, ...
                            scannedUrl = if (barcode.valueType == Barcode.TYPE_URL) barcode.url?.url else null
                        }
                        .addOnCanceledListener { message = cancelledText }       // user went back
                        // e.g. no Play services, or the scanner module is still being downloaded
                        .addOnFailureListener { e -> message = failedText.format(e.message ?: e.toString()) }
                }) { Text(stringResource(R.string.scan_qr)) }

                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                scannedValue?.let { value ->
                    Text(stringResource(R.string.scan_result, scannedFormat ?: "?"), style = MaterialTheme.typography.labelLarge)
                    Text(value, style = MaterialTheme.typography.bodyLarge)
                }
                scannedUrl?.let { url ->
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
