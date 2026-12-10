// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.adaptive_layouts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.currentWindowDpSize
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

// ---- Gallery: content that adapts without any adaptive library

/*
 * GridCells.Adaptive(140.dp): 'as many columns as fit, each at least 140 dp wide'. On a phone
 *  that is two, on a tablet five or six - the grid decides on every layout, so resizing the
 *  window changes the column count live. Often this is all the adaptivity a screen needs.
 *  (GridCells.Fixed(2) would give two columns everywhere - huge tiles on a tablet.)
 */
@Composable
fun AdaptiveGallery(modifier: Modifier = Modifier) {
    val tileColors = listOf(
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer,
    )
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 140.dp),
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {            // the header spans all columns
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.gallery_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.gallery_text), style = MaterialTheme.typography.bodyMedium)
            }
        }
        items((1..30).toList()) { number ->
            Surface(
                color = tileColors[number % tileColors.size],
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.aspectRatio(1f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("$number", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}

// ---- Window: the numbers behind the decisions

/*
 * currentWindowDpSize(): the window's size in dp - not the screen's: in split screen or a
 *  desktop window it is much smaller. currentWindowAdaptiveInfoV2() adds the window size class
 *  (see currentWidthClass) and the posture of a foldable. Both recompose on every change.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun WindowInfoScreen(widthClass: WidthClass, navigationType: NavigationSuiteType, modifier: Modifier = Modifier) {
    val size = currentWindowDpSize()
    val posture = currentWindowAdaptiveInfoV2().windowPosture

    val navigationName = when (navigationType) {
        NavigationSuiteType.NavigationBar -> "bottom bar"
        NavigationSuiteType.NavigationRail -> "navigation rail"
        NavigationSuiteType.NavigationDrawer -> "permanent drawer"
        else -> navigationType.toString()
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.window_title), style = MaterialTheme.typography.headlineMedium)
        ElevatedCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.window_size, size.width.value.toInt(), size.height.value.toInt()), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.window_width_class, widthClass.name), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.window_navigation, navigationName), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.window_tabletop, stringResource(if (posture.isTabletop) R.string.yes else R.string.no)),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        ElevatedCard {
            Text(stringResource(R.string.window_rules), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
        }
        Text(stringResource(R.string.window_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // a reminder that the breakpoints are dp, i.e. independent of the pixel density
        Text("${Breakpoints.MEDIUM} / ${Breakpoints.EXPANDED} / ${Breakpoints.LARGE} / ${Breakpoints.EXTRA_LARGE} dp", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
    }
}
