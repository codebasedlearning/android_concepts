// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.media.screens

import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import de.fh_aachen.android.media.R
import de.fh_aachen.android.ui_tools.RoundedRectangle
import de.fh_aachen.android.ui_tools.RoundedRectangleWithText
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

// Stateful: gets the player from the ViewModel and ties it to the lifecycle.
@Composable
fun VideoRoute(viewModel: VideoViewModel = viewModel(factory = VideoViewModel.Factory)) {
    val player = viewModel.player

    /*
     * Pause when the app goes to the background (onStop) or the screen is left - nobody wants
     *  the sound to go on from a hidden app. But NOT on a rotation: the Activity is stopped and
     *  recreated then as well, while the ViewModel (and the player) simply carry on.
     *  (Playing on in the background is a different app: a MediaSessionService - see the Media3 docs.)
     */
    val activity = LocalActivity.current
    LifecycleStartEffect(player) {
        onStopOrDispose {
            if (activity?.isChangingConfigurations != true) player.pause()
        }
    }

    VideoScreen(player = player, onRestart = viewModel::restart)
}

/*
 * The UI only gets a Player. Everything it shows comes from the player's state:
 *  - ContentFrame: the video surface, scaled to the video's aspect ratio, with a black 'shutter'
 *    until the first frame is ready (so there is no flash of garbage).
 *  - rememberPlayPauseButtonState: play or pause? enabled? It listens to the player's events and
 *    is Compose state - the button recomposes by itself. Its onClick also handles the special
 *    cases: at the end it starts again from the beginning, after an error it prepares again.
 *    Before, two booleans were kept in sync by hand with a Player.Listener.
 *
 * @OptIn(UnstableApi): parts of Media3's Compose UI are still marked as unstable API.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(player: Player, onRestart: () -> Unit) {
    val playPause = rememberPlayPauseButtonState(player)

    /*
     * The position is the one thing the player does not report as an event - it changes all the
     *  time. So we ask for it four times a second, but only while the app is visible
     *  (repeatOnLifecycle stops the loop in onStop and restarts it in onStart).
     */
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(player, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                positionMs = player.currentPosition
                durationMs = player.duration.coerceAtLeast(0L)     // unknown (negative) until loaded
                error = player.playerError?.let { "${it.errorCodeName}: ${it.message}" }   // a black screen should say why
                delay(250.milliseconds)
            }
        }
    }

    /*
     * bottom = 112.dp: ConceptScaffold's floating toolbar lies OVER the content (64 dp high,
     *  36 dp above the edge) - the Scaffold's padding only knows the system bars, not this toolbar.
     *  Screens that center their content never notice; this one fills the height, so it must
     *  leave room at the bottom itself.
     */
    Column(
        modifier = Modifier.fillMaxSize().padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 400.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, alignment = Alignment.Top),
    ) {
        // RoundedRectangleWithText(text = "Media - Video")

        /*
         * SurfaceView or TextureView? ContentFrame uses a SurfaceView by default: the video goes
         *  directly to the display compositor, past our UI - the most efficient (battery, HDR, DRM).
         *  But it lives in its own layer BEHIND the window, and the window 'punches a hole' for it.
         *  Inside Compose with animated screen transitions (NavDisplay), alpha, clipping or a
         *  background image this hole trick can fail - and all you get is black.
         *  A TextureView is drawn like any other view, as part of our UI: it fades, clips and
         *  sits on a background as expected. It costs a bit more GPU - irrelevant for a demo video.
         */
        ContentFrame(
            player = player,
            modifier = Modifier.fillMaxWidth().weight(1f), //.offset(y= (-150).dp),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
        )

        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        RoundedRectangle {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = playPause::onClick, enabled = playPause.isEnabled) {
                    Icon(
                        painter = painterResource(if (playPause.showPlay) R.drawable.icon_play else R.drawable.icon_pause),
                        contentDescription = stringResource(if (playPause.showPlay) R.string.play else R.string.pause),
                    )
                }
                IconButton(onClick = onRestart) {
                    Icon(painterResource(R.drawable.icon_replay), contentDescription = stringResource(R.string.restart))
                }
                Text(
                    stringResource(R.string.position, formatTime(positionMs), formatTime(durationMs)),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
    }
}

// 75_000 ms -> "1:15"
private fun formatTime(ms: Long): String {
    val seconds = ms / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
