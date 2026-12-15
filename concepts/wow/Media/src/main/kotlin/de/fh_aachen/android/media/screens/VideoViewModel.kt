// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.media.screens

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import de.fh_aachen.android.media.R

/*
 * Who owns the player? Not the composable: with 'remember', a rotation creates a new player and
 *  the video starts from the beginning (and the old one must be released in time, or it leaks
 *  decoders). The ViewModel survives the rotation, so position and play state survive as well.
 *  It is scoped to the Video entry (see MainActivity), and onCleared releases the player when
 *  the entry is gone - the player lives exactly as long as the screen.
 *
 * The UI only sees the Player interface, not ExoPlayer: the controls work with any Player
 *  (a MediaController for a background service, for example).
 */
class VideoViewModel(application: Application) : ViewModel() {

    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(application).build().apply {
        // The video is part of the app: res/raw. A stream works the same way with an https URL
        //  (plus the INTERNET permission), e.g. MediaItem.fromUri("https://example.com/video.mp4").
        setMediaItem(MediaItem.fromUri("android.resource://${application.packageName}/${R.raw.bvb_2024_avoss}"))
        prepare()               // load and buffer, but do not start (playWhenReady stays false)
    }

    val player: Player get() = exoPlayer

    fun restart() {
        exoPlayer.seekTo(0)
        exoPlayer.play()
    }

    override fun onCleared() {
        exoPlayer.release()     // decoders and threads are a limited resource - give them back
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { VideoViewModel(this[APPLICATION_KEY] as Application) }
        }
    }
}
