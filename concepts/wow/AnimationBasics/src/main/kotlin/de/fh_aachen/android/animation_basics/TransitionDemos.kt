// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.animation_basics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// ---- 4. updateTransition: one state, many values, animated together

enum class CardState { Collapsed, Expanded }

/*
 * With four animate*AsState calls, each value would animate on its own. updateTransition
 *  bundles them: one target state, and every value is a function of that state. All of them
 *  start together, and the transition knows when *all* of them are done (transition.isRunning).
 *  The Animation Preview in Android Studio shows them as one timeline - handy for fine-tuning.
 *
 *  Think of it as a small state machine: the states are the enum, the 'transitions' are the
 *  lambdas below. Adding a third state (say 'Highlighted') only adds one branch per value.
 */
@Composable
fun ExpandingCardDemo() {
    var state by rememberSaveable { mutableStateOf(CardState.Collapsed) }
    val transition = updateTransition(targetState = state, label = "card")

    val corner by transition.animateDp(label = "corner") { if (it == CardState.Expanded) 4.dp else 28.dp }
    val elevation by transition.animateDp(label = "elevation") { if (it == CardState.Expanded) 8.dp else 1.dp }
    val color by transition.animateColor(label = "color") {
        if (it == CardState.Expanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    }
    val arrow by transition.animateFloat(label = "arrow") { if (it == CardState.Expanded) 180f else 0f }

    Surface(
        onClick = { state = if (state == CardState.Expanded) CardState.Collapsed else CardState.Expanded },
        shape = RoundedCornerShape(corner),
        color = color,
        shadowElevation = elevation,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.card_tap), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(painterResource(R.drawable.icon_expand_more), contentDescription = null, modifier = Modifier.rotate(arrow))
            }
            // the details are a separate AnimatedVisibility, driven by the same state
            AnimatedVisibility(visible = state == CardState.Expanded) {
                Text(stringResource(R.string.card_details), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

// ---- 5. rememberInfiniteTransition: an animation without an end

/*
 * A 'recording' dot with a pulse ring. The ring grows and fades out, then starts again
 *  (RepeatMode.Restart; Reverse would breathe in and out instead).
 *
 * The important detail: scale and alpha are read inside graphicsLayer { }. That lambda runs in
 *  the draw phase, so every frame only redraws the ring - no recomposition, no layout. Reading
 *  them in the composable body (Modifier.scale(scale)) would work as well, but recompose 60 times
 *  per second. Same trick as the animated background in the project starters.
 *  The transition stops by itself when the composable leaves the composition.
 */
@Composable
fun PulseDemo() {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "scale",
    )
    val alpha by pulse.animateFloat(
        initialValue = 0.5f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1200), RepeatMode.Restart),
        label = "alpha",
    )
    val red = MaterialTheme.colorScheme.error

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .graphicsLayer {                    // draw phase only, see above
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .background(red, CircleShape)
            )
            Box(modifier = Modifier.size(32.dp).background(red, CircleShape))     // the dot itself
        }
        Text("REC", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = red)
    }
}
