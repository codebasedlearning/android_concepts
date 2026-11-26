// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.photo1.model

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.StateFlow

/*
 * The URI of the photo to show.
 *
 * In a SavedStateHandle instead of a plain MutableStateFlow: while the camera app (or the photo
 *  picker) is in the foreground, our app is in the background - exactly the situation in which
 *  Android likes to end the process. A ViewModel does not survive that, the SavedStateHandle
 *  (a Bundle under the hood, Uri is Parcelable) does. getStateFlow gives us the same
 *  StateFlow as before, the screen does not notice the difference.
 */
class PhotoViewModel(private val savedState: SavedStateHandle) : ViewModel() {

    val photoUri: StateFlow<Uri?> = savedState.getStateFlow(KEY_PHOTO_URI, null)

    fun onPhotoCaptured(uri: Uri) {
        savedState[KEY_PHOTO_URI] = uri
    }

    companion object {
        private const val KEY_PHOTO_URI = "photo_uri"

        val Factory = viewModelFactory {
            initializer { PhotoViewModel(createSavedStateHandle()) }
        }
    }
}
