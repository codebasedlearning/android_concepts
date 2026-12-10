// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.adaptive_layouts

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowDpSize
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.window.core.layout.WindowSizeClass
import androidx.window.core.layout.computeWindowSizeClass
import de.fh_aachen.android.ui_tools.ConceptTheme

/*
 * Adaptive layouts: one app, many window sizes - phone, foldable, tablet, desktop window.
 *
 *  1. NavigationSuiteScaffold (this file): the top-level navigation adapts - a bottom bar on a
 *     narrow window, a navigation rail on a medium one, a permanent drawer on a very wide one.
 *  2. List-detail with Navigation 3 (Inbox.kt): one pane or two, decided by a scene strategy -
 *     the screens themselves do not know.
 *  3. Content that adapts on its own (Gallery in OtherScreens.kt): GridCells.Adaptive.
 *  4. The numbers behind it (Window in OtherScreens.kt): window size classes and posture.
 *
 * The rule of thumb: decide by the size of the WINDOW, never by 'phone or tablet' or by
 *  portrait/landscape. In split screen a tablet window can be narrower than a phone.
 */

// The width breakpoints of the Material window size classes, in dp
//  (the same values as WindowSizeClass.WIDTH_DP_*_LOWER_BOUND in androidx.window).
object Breakpoints {
    const val MEDIUM = 600
    const val EXPANDED = 840
    const val LARGE = 1200
    const val EXTRA_LARGE = 1600
}

enum class WidthClass { Compact, Medium, Expanded, Large, ExtraLarge }

/*
 * The current window's width class. Recomposes when the window is resized.
 *  BREAKPOINTS_V2 includes the 'large' and 'extra-large' classes (WindowManager 1.5). The adaptive
 *  library's window info only reports them when asked to - with the old set, a 1300 dp window
 *  would count as 'expanded' and the drawer below would never appear. So we compute the class
 *  explicitly from the window size, with the set we want.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun currentWidthClass(): WidthClass {
    val size = currentWindowDpSize()
    val sizeClass = WindowSizeClass.BREAKPOINTS_V2.computeWindowSizeClass(size.width.value, size.height.value)
    return when {
        sizeClass.isWidthAtLeastBreakpoint(Breakpoints.EXTRA_LARGE) -> WidthClass.ExtraLarge
        sizeClass.isWidthAtLeastBreakpoint(Breakpoints.LARGE) -> WidthClass.Large
        sizeClass.isWidthAtLeastBreakpoint(Breakpoints.EXPANDED) -> WidthClass.Expanded
        sizeClass.isWidthAtLeastBreakpoint(Breakpoints.MEDIUM) -> WidthClass.Medium
        else -> WidthClass.Compact
    }
}

/*
 * Which navigation UI for which width. NavigationSuiteScaffold has its own default (bar or rail);
 *  we decide ourselves to also show the drawer on very wide windows - and to make the rule visible.
 */
fun navigationTypeFor(width: WidthClass): NavigationSuiteType = when (width) {
    WidthClass.Compact -> NavigationSuiteType.NavigationBar
    WidthClass.Medium, WidthClass.Expanded -> NavigationSuiteType.NavigationRail
    WidthClass.Large, WidthClass.ExtraLarge -> NavigationSuiteType.NavigationDrawer
}

enum class TopLevel(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    Inbox(R.string.nav_inbox, R.drawable.icon_inbox),
    Gallery(R.string.nav_gallery, R.drawable.icon_grid),
    Window(R.string.nav_window, R.drawable.icon_info),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConceptTheme {
                AdaptiveApp()
            }
        }
    }
}

@Composable
fun AdaptiveApp() {
    var current by rememberSaveable { mutableStateOf(TopLevel.Inbox) }
    val widthClass = currentWidthClass()
    val navigationType = navigationTypeFor(widthClass)

    /*
     * A SaveableStateHolder keeps each tab's state while another tab is shown. Without it, the
     *  inbox's back stack (which message is open) would be gone after a visit to the gallery:
     *  the tab leaves the composition, and its rememberSaveable state with it.
     */
    val tabStates = rememberSaveableStateHolder()

    NavigationSuiteScaffold(
        layoutType = navigationType,
        navigationSuiteItems = {
            TopLevel.entries.forEach { destination ->
                item(
                    selected = current == destination,
                    onClick = { current = destination },
                    icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                    label = { Text(stringResource(destination.label)) },
                )
            }
        },
    ) {
        // The navigation UI takes care of its own insets; the content only keeps clear of the top.
        val contentModifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        tabStates.SaveableStateProvider(current.name) {
            when (current) {
                TopLevel.Inbox -> InboxPane(modifier = contentModifier)
                TopLevel.Gallery -> AdaptiveGallery(modifier = contentModifier)
                TopLevel.Window -> WindowInfoScreen(widthClass = widthClass, navigationType = navigationType, modifier = contentModifier)
            }
        }
    }
}
