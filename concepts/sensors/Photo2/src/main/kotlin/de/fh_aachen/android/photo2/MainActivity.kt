// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.photo2

import androidx.compose.ui.res.stringResource
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.*
import androidx.navigation3.ui.NavDisplay
import de.fh_aachen.android.photo2.screens.CameraScreen
import de.fh_aachen.android.photo2.screens.HomeScreen
import de.fh_aachen.android.photo2.screens.ScanScreen
import de.fh_aachen.android.ui_tools.ConceptBackground
import de.fh_aachen.android.ui_tools.ConceptDestination
import de.fh_aachen.android.ui_tools.ConceptScaffold
import de.fh_aachen.android.ui_tools.ConceptTheme
import de.fh_aachen.android.ui_tools.ScreenWithBackground
import de.fh_aachen.android.ui_tools.navigateToTopLevel
import kotlinx.serialization.Serializable

/*
 * The Activity is plain again: 'imageCapture' and 'takePhoto()' moved into the camera
 *  screen (screens/CameraScreen.kt), where the camera is set up anyway. Before, the Activity kept
 *  a reference to an ImageCapture that outlived the screen, and the screen had to report it back.
 *  The commented-out permission launcher is replaced by a real request in the camera screen.
 */

sealed interface Screen : NavKey {
    @Serializable data object Home : Screen
    @Serializable data object Camera : Screen
    @Serializable data object Scan : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConceptTheme {
                Photo2App()
            }
        }
    }
}

@Composable
fun Photo2App() {
    val backStack = rememberNavBackStack(Screen.Home)
    ConceptScaffold(
        destinations = listOf(
            ConceptDestination(Screen.Home, R.drawable.icon_home, stringResource(R.string.nav_home)),
            ConceptDestination(Screen.Camera, R.drawable.icon_camera, stringResource(R.string.nav_camera)),
            ConceptDestination(Screen.Scan, R.drawable.icon_qr, stringResource(R.string.nav_scan)),
        ),
        selected = backStack.lastOrNull(),
        onSelect = { backStack.navigateToTopLevel(it) },
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            modifier = Modifier.padding(padding),
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
            entryProvider = entryProvider<NavKey> {
                entry<Screen.Home> {
                    ScreenWithBackground(ConceptBackground.City) {
                        HomeScreen(onOpenCamera = { backStack.navigateToTopLevel(Screen.Camera) })
                    }
                }
                entry<Screen.Camera> {
                    ScreenWithBackground(ConceptBackground.Zoo) { CameraScreen() }
                }
                entry<Screen.Scan> {
                    ScreenWithBackground(ConceptBackground.Garage) { ScanScreen() }
                }
            }
        )
    }
}
