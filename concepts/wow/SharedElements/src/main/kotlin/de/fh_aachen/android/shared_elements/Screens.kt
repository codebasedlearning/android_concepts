// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.shared_elements

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The keys that connect an element on the gallery with 'the same' element on the detail screen.
private fun cardKey(place: Place) = "card-${place.id}"
private fun pictureKey(place: Place) = "picture-${place.id}"
private fun titleKey(place: Place) = "title-${place.id}"

/*
 * The screens get both scopes as parameters (as in Google's samples): visible in the signature,
 *  and the shared-element modifiers are members of SharedTransitionScope - hence with(sharedScope).
 */

// ---- the gallery

@Composable
fun GalleryScreen(
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedVisibilityScope,
    boundsTransform: BoundsTransform,
    slowMotion: Boolean,
    onSlowMotionChange: (Boolean) -> Unit,
    onOpen: (Place) -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.gallery_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.gallery_subtitle), style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(checked = slowMotion, onCheckedChange = onSlowMotionChange)
                        Text(stringResource(R.string.slow_motion))
                    }
                }
            }
            items(places, key = { it.id }) { place ->
                PlaceCard(place, sharedScope, animatedScope, boundsTransform, onClick = { onOpen(place) })
            }
        }
    }
}

@Composable
private fun PlaceCard(
    place: Place,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedVisibilityScope,
    boundsTransform: BoundsTransform,
    onClick: () -> Unit,
) = with(sharedScope) {
    Card(
        onClick = onClick,
        // the card is the 'container': on the detail screen it becomes the whole screen (sharedBounds)
        modifier = Modifier.sharedBounds(
            sharedContentState = rememberSharedContentState(key = cardKey(place)),
            animatedVisibilityScope = animatedScope,
            boundsTransform = boundsTransform,
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Picture(
            place = place,
            emojiSize = 40,
            modifier = Modifier
                .sharedElement(
                    sharedContentState = rememberSharedContentState(key = pictureKey(place)),
                    animatedVisibilityScope = animatedScope,
                    boundsTransform = boundsTransform,
                )
                .fillMaxWidth()
                .height(120.dp),
        )
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = place.name,
                style = MaterialTheme.typography.titleMedium,
                // different text styles on the two screens -> sharedBounds (cross-fades the text)
                modifier = Modifier.sharedBounds(
                    sharedContentState = rememberSharedContentState(key = titleKey(place)),
                    animatedVisibilityScope = animatedScope,
                    boundsTransform = boundsTransform,
                ),
            )
            Text(place.tagline, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ---- the detail screen

@Composable
fun DetailScreen(
    place: Place,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedVisibilityScope,
    boundsTransform: BoundsTransform,
    onBack: () -> Unit,
) = with(sharedScope) {
    // the same key as the card: the card grows into this surface
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .sharedBounds(
                sharedContentState = rememberSharedContentState(key = cardKey(place)),
                animatedVisibilityScope = animatedScope,
                boundsTransform = boundsTransform,
            ),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box {
                Picture(
                    place = place,
                    emojiSize = 96,
                    modifier = Modifier
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = pictureKey(place)),
                            animatedVisibilityScope = animatedScope,
                            boundsTransform = boundsTransform,
                        )
                        .fillMaxWidth()
                        .height(320.dp),                    // edge to edge, also behind the status bar
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.3f), CircleShape),
                ) {
                    Icon(painterResource(R.drawable.icon_arrow_back), contentDescription = stringResource(R.string.back), tint = Color.White)
                }
            }
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.sharedBounds(
                        sharedContentState = rememberSharedContentState(key = titleKey(place)),
                        animatedVisibilityScope = animatedScope,
                        boundsTransform = boundsTransform,
                    ),
                )
                Text(place.tagline, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.about), style = MaterialTheme.typography.labelLarge)
                Text(place.description, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

// The 'picture' of a place: its gradient with the emoji in the middle. Rounded corners in the card,
//  square on the detail screen. (A sharedElement shows the target screen's content while it flies,
//  so the corners switch rather than animate - animating them would need an animated clip shape.)
@Composable
private fun Picture(place: Place, emojiSize: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (emojiSize < 60) 12.dp else 0.dp))
            .background(Brush.linearGradient(place.gradient)),
        contentAlignment = Alignment.Center,
    ) {
        Text(place.emoji, fontSize = emojiSize.sp)
    }
}
