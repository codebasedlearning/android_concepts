// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.photo1.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import de.fh_aachen.android.photo1.R
import de.fh_aachen.android.photo1.model.PhotoViewModel
import de.fh_aachen.android.photo1.model.createImageFileInAppStorage
import de.fh_aachen.android.photo1.model.createImageUriInMediaStore
import de.fh_aachen.android.photo1.model.finishMediaStoreImage
import de.fh_aachen.android.ui_tools.LocalSnackbarHostState
import de.fh_aachen.android.ui_tools.RoundedRectangle
import de.fh_aachen.android.ui_tools.RoundedRectangleWithText
import kotlinx.coroutines.launch

/*
 * Photo1: the photo is taken by the system's camera app, not by us (ACTION_IMAGE_CAPTURE via
 *  ActivityResultContracts.TakePicture). We only say where the file should go - so this app
 *  needs no permission at all. Photo2 is the other way: an own camera with CameraX.
 *
 * A trap worth knowing: this is only true as long as the app does NOT declare
 *  <uses-permission android:name="android.permission.CAMERA"/> in its manifest. An app that
 *  declares CAMERA (e.g. because another screen uses CameraX) and has not been granted it gets a
 *  SecurityException from this very intent - even though the camera app takes the photo.
 *  So: declare CAMERA only if you really use the camera yourself.
 */
@Composable
fun CameraScreen() {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.height(12.dp))
        RoundedRectangleWithText(text = "Photo 1 - Camera")
        PhotoScreen()
    }
}

@Composable
fun PhotoScreen(
    viewModel: PhotoViewModel = viewModel(factory = PhotoViewModel.Factory)
) {
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val noCameraApp = stringResource(R.string.no_camera_app)

    // Observe the last photo (taken or picked)
    val photoUri by viewModel.photoUri.collectAsStateWithLifecycle()

    // We keep the URI where the camera should write the photo. rememberSaveable, because the
    // camera app runs in another process and our Activity may be recreated meanwhile.
    var captureUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    // Launcher using TakePicture – it writes into a pre-created URI
    // old:
    // start
    //      startActivityForResult(intent, REQUEST_TAKE_PHOTO)          // a magic number
    //
    // somewhere else in the Activity, for ALL results at once
    //
    //      override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    //          if (requestCode == REQUEST_TAKE_PHOTO && resultCode == RESULT_OK) { … }
    // }
    //
    // With rememberLauncherForActivityResult, start and result sit together: the launcher is
    // declared with its callback, and launcher.launch(uri) starts it.
    val takePictureLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicture()
        ) { success ->
            val uri = captureUri ?: return@rememberLauncherForActivityResult
            finishMediaStoreImage(context, uri, success)     // no-op for FileProvider URIs
            if (success) viewModel.onPhotoCaptured(uri)
        }

    /*
     * The other direction: an existing photo instead of a new one. The Photo Picker
     *  (PickVisualMedia) is the system's own UI to choose images - no permission either, the
     *  app only gets read access to the one photo the user picked. On older devices without the
     *  picker, the contract falls back to the document picker automatically.
     *  The access lasts as long as the app process; for later (e.g. after a restart) the app
     *  would have to call contentResolver.takePersistableUriPermission(uri, ...).
     */
    val pickPhotoLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri -> if (uri != null) viewModel.onPhotoCaptured(uri) }      // null = nothing picked

    /*
     * Nothing in the manifest requires a camera, so the app also installs on devices without
     *  one (or without a camera app). There launch() throws ActivityNotFoundException - better
     *  a message than a crash. The prepared target is removed again.
     */
    fun takePicture(uri: Uri) {
        captureUri = uri
        try {
            takePictureLauncher.launch(uri)
        } catch (e: ActivityNotFoundException) {
            finishMediaStoreImage(context, uri, success = false)
            scope.launch { snackbarHostState.showSnackbar(noCameraApp) }
        }
    }

    RoundedRectangle(modifier = Modifier.padding(16.dp)) {
        Column(modifier = Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // FlowRow: on a narrow screen the buttons wrap instead of being cut off
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = {
                    val file = createImageFileInAppStorage(context) // Variant A: save into app-specific file
                    takePicture(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                }) { Text(stringResource(R.string.capture_to_file)) }

                // Variant B needs Android 10+ (see StorageHelper). On API 27/28 (our minSdk is 27)
                //  the button is disabled and says why.
                val mediaStoreAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                Button(
                    enabled = mediaStoreAvailable,
                    onClick = {
                        createImageUriInMediaStore(context)?.let { takePicture(it) } // Variant B: save into Photos / MediaStore
                    }
                ) { Text(stringResource(R.string.capture_to_photos)) }

                Button(onClick = {
                    pickPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(stringResource(R.string.pick_photo)) }
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                Text(stringResource(R.string.needs_android_10), style = MaterialTheme.typography.bodySmall)
            }

            if (photoUri != null) {
                Text(stringResource(R.string.last_photo_uri))
                Text(photoUri.toString(), style = MaterialTheme.typography.bodySmall)
                /*
                 * AsyncImage instead of Image(rememberAsyncImagePainter(...)): AsyncImage knows the
                 *  size it is drawn at, so Coil decodes the photo just that big (a 12 MP photo as
                 *  full Bitmap is ~48 MB). Coil also applies the EXIF orientation - otherwise
                 *  photos from many phones would appear rotated by 90°.
                 */
                AsyncImage(
                    model = photoUri,
                    contentDescription = stringResource(R.string.captured_photo),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(stringResource(R.string.no_photo_yet))
            }
        }
    }
}
