// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.media

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import de.fh_aachen.android.media.screens.HomeScreen
import de.fh_aachen.android.media.screens.VideoRoute
import de.fh_aachen.android.ui_tools.BackgroundImage
import de.fh_aachen.android.ui_tools.ConceptBackground
import de.fh_aachen.android.ui_tools.ConceptDestination
import de.fh_aachen.android.ui_tools.ConceptScaffold
import de.fh_aachen.android.ui_tools.ConceptTheme
import de.fh_aachen.android.ui_tools.ScreenWithBackground
import de.fh_aachen.android.ui_tools.navigateToTopLevel
import kotlinx.serialization.Serializable

/*
 * Media: playing a video with Media3.
 *  - ExoPlayer plays the video; it is not a UI element but a long-lived object with its own
 *    threads and decoders - so it lives in a ViewModel, not in the composable (VideoViewModel).
 *  - media3-ui-compose draws it: ContentFrame (the video surface, in the right aspect ratio) and
 *    state holders like rememberPlayPauseButtonState for our own buttons (screens/VideoScreen.kt).
 *    Before, a View-based PlayerView was wrapped in an AndroidView.
 */

sealed interface Screen : NavKey {
    @Serializable data object Home : Screen
    @Serializable data object Video : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConceptTheme {
                MediaApp()
            }
        }
    }
}

@Composable
fun MediaApp() {
    val backStack = rememberNavBackStack(Screen.Home)
    ConceptScaffold(
        destinations = listOf(
            ConceptDestination(Screen.Home, R.drawable.icon_home, stringResource(R.string.nav_home)),
            ConceptDestination(Screen.Video, R.drawable.icon_movie, stringResource(R.string.nav_video)),
        ),
        selected = backStack.lastOrNull(),
        onSelect = { backStack.navigateToTopLevel(it) },
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            modifier = Modifier.padding(padding),
            /*
             * The second decorator gives every back stack entry its own ViewModelStore: the
             *  VideoViewModel belongs to the Video entry and is cleared when that entry leaves the
             *  back stack (switching to Home) - which releases the player. Without it, viewModel()
             *  would return the Activity's instance, and the player would live as long as the app.
             */
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider<NavKey> {
                entry<Screen.Home> {
                    ScreenWithBackground(ConceptBackground.City) {
                        HomeScreen(onOpenVideo = { backStack.navigateToTopLevel(Screen.Video) })
                    }
                }
                entry<Screen.Video> {
                    Box(modifier = Modifier.fillMaxSize(), ) {
                        Image(
                            painter = painterResource(id = R.drawable.background_beats),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().scale(1.5f).offset(y=160.dp),
                            contentScale = ContentScale.Crop
                        )
                        VideoRoute()
                    }
                }
            }
        )
    }
}
