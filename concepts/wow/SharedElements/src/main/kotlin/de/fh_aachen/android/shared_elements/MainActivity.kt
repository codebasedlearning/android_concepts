// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.shared_elements

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import de.fh_aachen.android.ui_tools.ConceptTheme
import kotlinx.serialization.Serializable

/*
 * Shared element transitions: an element that exists on both screens 'flies' from its place on
 *  the first screen to its place on the second one, instead of the screens just fading.
 *
 * The three ingredients:
 *  1. SharedTransitionLayout around NavDisplay. It gives us a SharedTransitionScope: the place
 *     where matching elements of both screens find each other and where they are drawn while
 *     flying (in an overlay above both screens).
 *  2. An AnimatedVisibilityScope per screen: which screen is entering, which is leaving.
 *     NavDisplay animates its entries with an AnimatedContent and hands its scope to every entry
 *     as LocalNavAnimatedContentScope.
 *  3. A key per element: Modifier.sharedElement / sharedBounds with rememberSharedContentState(key).
 *     The same key on both screens = the same element.
 *
 * sharedElement vs. sharedBounds:
 *  - sharedElement: the SAME content on both screens (here: the picture). Only its bounds animate.
 *  - sharedBounds: DIFFERENT content in the same 'container' (here: the card that becomes the
 *    whole detail screen, and the title in two text styles). The bounds animate, and the old and
 *    new content cross-fade inside them - the 'container transform' from Material motion.
 *
 * Predictive back: pull back slowly from the left edge on the detail screen - the shared elements
 *  follow the gesture, because NavDisplay drives the same transition with the gesture's progress.
 */

@Serializable data object Gallery : NavKey
@Serializable data class Detail(val placeId: Int) : NavKey

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConceptTheme {
                SharedElementsApp()
            }
        }
    }
}

@Composable
fun SharedElementsApp() {
    val backStack = rememberNavBackStack(Gallery)

    // Slow motion makes the flight visible: 1.5 s tweens instead of a quick spring. Shared bounds
    //  and the screen fade use the same duration, so everything arrives together.
    var slowMotion by rememberSaveable { mutableStateOf(false) }
    val fadeMillis = if (slowMotion) 1500 else 400
    val boundsTransform = BoundsTransform { _, _ ->
        if (slowMotion) tween(durationMillis = 1500)
        else spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = Rect.VisibilityThreshold)
    }

    SharedTransitionLayout {
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            modifier = Modifier.fillMaxSize(),
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
            // the rest of the screen simply fades; the shared elements do the 'wow'
            transitionSpec = { fadeIn(tween(fadeMillis)) togetherWith fadeOut(tween(fadeMillis)) },
            popTransitionSpec = { fadeIn(tween(fadeMillis)) togetherWith fadeOut(tween(fadeMillis)) },
            entryProvider = entryProvider {
                entry<Gallery> {
                    GalleryScreen(
                        sharedScope = this@SharedTransitionLayout,
                        animatedScope = LocalNavAnimatedContentScope.current,
                        boundsTransform = boundsTransform,
                        slowMotion = slowMotion,
                        onSlowMotionChange = { slowMotion = it },
                        onOpen = { place -> backStack.add(Detail(place.id)) },
                    )
                }
                entry<Detail> { key ->
                    DetailScreen(
                        place = placeById(key.placeId),
                        sharedScope = this@SharedTransitionLayout,
                        animatedScope = LocalNavAnimatedContentScope.current,
                        boundsTransform = boundsTransform,
                        onBack = { backStack.removeLastOrNull() },
                    )
                }
            }
        )
    }
}
