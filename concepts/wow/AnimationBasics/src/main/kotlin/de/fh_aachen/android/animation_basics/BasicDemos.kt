// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.animation_basics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

// ---- 1. animate*AsState: a value that follows its target

/*
 * The simplest animation API. 'liked' is the state; size, color and tilt are *derived* from it.
 *  Without animation it would be  val size = if (liked) 72.dp else 48.dp  - with animation it is
 *  the same line with animate…AsState around it: the returned value moves towards the target
 *  over the next frames, and every frame triggers a recomposition of the reader.
 *  Each value animates independently - they may even use different specs.
 *  'label' names the animation in Android Studio's Animation Preview / Inspector.
 *
 * Rule of thumb
 *
 * Situation	                                                    Use
 * one value that follows a state (a colour, a size)	            animate*AsState
 * several values from the same state that belong together          updateTransition + transition.animate*
 * you need to know when it's done, or have more than two states    updateTransition
 * a gesture should drive the animation                             a transition with SeekableTransitionState
 * an animation driven by your own code (drag, fling)               Animatable
 *
 * Mental Model - what animate*AsState does under the hood (simplified)
 *
        LaunchedEffect(target) {                        // restarted when the target changes
            val start = value
            val startTime = withFrameNanos { it }       // suspend until the next frame
            do {
                val elapsed = withFrameNanos { it } - startTime
                value = spec.valueAt(elapsed, start, target)   // write a normal snapshot state
            } while (elapsed < spec.duration)
        }
 *
 * withFrameNanos suspends until the display is about to draw its next frame
 * (Android's Choreographer, at 60, 90 or 120 Hz).
 * So there's no work in between, and no animation running "faster than the screen".
 *
 * Spring (damped spring) is just an object with named constants
        spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,   // how much it bounces
            stiffness = Spring.StiffnessLow,                  // how fast it moves
        )
 * (see param. animationSpec)
 * Material has a motion scheme to use.
 *
 * Here: all animate*AsState are independent.
 */
@Composable
fun LikeDemo() {
    var liked by rememberSaveable { mutableStateOf(false) }

    val size by animateDpAsState(
        targetValue = if (liked) 72.dp else 48.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium),
        label = "size",
    )
    val color by animateColorAsState(
        targetValue = if (liked) Color(0xFFE91E63) else MaterialTheme.colorScheme.outline,
        label = "color",
    )
    val tilt by animateFloatAsState(targetValue = if (liked) -12f else 0f, label = "tilt")

    Column(modifier = Modifier.size(200.dp)) {
        Text(text = "!! ${size}")
    IconButton(onClick = { liked = !liked }, modifier = Modifier.size(96.dp)) {
        Icon(
            painter = painterResource(R.drawable.icon_favorite),
            contentDescription = stringResource(R.string.like_cd),
            tint = color,
            modifier = Modifier.size(size).rotate(tilt),
        )
    }
    }
}

// ---- 2. AnimatedVisibility: content that enters and leaves

/*
 * Without animation:   if (visible) Panel()
 * With animation:      AnimatedVisibility(visible) { Panel() }
 *  The content stays in the composition until its exit animation has finished, then it is
 *  removed. Enter and exit transitions are combined with '+': here it grows from the top
 *  (expandVertically) and fades in at the same time.
 */
@Composable
fun VisibilityDemo() {
    var visible by rememberSaveable { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { visible = !visible }) {
            Text(stringResource(if (visible) R.string.visibility_hide else R.string.visibility_show))
        }
        AnimatedVisibility(
            visible = visible,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.visibility_panel), modifier = Modifier.padding(16.dp))
            }
        }
    }
}

// ---- 3. AnimatedContent: content that is swapped

/*
 * AnimatedContent keeps the old and the new content in the composition at the same time while
 *  it animates from one to the other. 'targetState' is the value; the lambda gets the value it
 *  should show (old or new!) - so it must use that parameter, not 'count' from outside.
 *
 * transitionSpec decides per change: initialState is the old value, targetState the new one.
 *  'a togetherWith b' means: the new content enters with a while the old one exits with b.
 *  SizeTransform animates the size if old and new content differ (here: 9 -> 10).
 */
@Composable
fun CounterDemo() {
    var count by rememberSaveable { mutableIntStateOf(0) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedButton(onClick = { count-- }) { Text("−") }
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                val upwards = targetState > initialState
                val slide = if (upwards) {
                    // the new number comes from below, the old one leaves upwards
                    (slideInVertically { height -> height } + fadeIn()) togetherWith
                        (slideOutVertically { height -> -height } + fadeOut())
                } else {
                    (slideInVertically { height -> -height } + fadeIn()) togetherWith
                        (slideOutVertically { height -> height } + fadeOut())
                }
                slide.using(SizeTransform(clip = false))
            },
            label = "counter",
        ) { value ->
            Text(
                text = "$value",
                style = MaterialTheme.typography.displayMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 96.dp),
            )
        }
        OutlinedButton(onClick = { count++ }) { Text("+") }
    }
}
