// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.animation_basics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

// ---- 6. spring vs. tween: physics or a curve

// Stiffness on a logarithmic slider: from Spring.StiffnessVeryLow (50) to Spring.StiffnessHigh (10 000).
private fun stiffnessOf(t: Float) = Spring.StiffnessVeryLow * (Spring.StiffnessHigh / Spring.StiffnessVeryLow).pow(t)

/*
 * The same move, two kinds of animationSpec:
 *  - tween(durationMillis, easing): a fixed duration and a curve. Predictable, never overshoots.
 *  - spring(dampingRatio, stiffness): a physical spring. There is no duration - stiffness says how
 *    hard it pulls, damping how quickly it calms down. dampingRatio < 1 overshoots and bounces,
 *    1 (Spring.DampingRatioNoBouncy) arrives without overshoot.
 *  Why springs are the default in Compose: they handle interruptions naturally. Tap 'Go' twice
 *  quickly - the spring turns around smoothly and keeps its velocity; the tween starts a new curve.
 */
@Composable
fun SpringVsTweenDemo() {
    var useSpring by rememberSaveable { mutableStateOf(true) }
    var dampingRatio by rememberSaveable { mutableFloatStateOf(Spring.DampingRatioMediumBouncy) }
    var stiffnessSlider by rememberSaveable { mutableFloatStateOf(0.3f) }        // 0..1, see stiffnessOf
    var durationMillis by rememberSaveable { mutableIntStateOf(600) }
    var atEnd by rememberSaveable { mutableStateOf(false) }

    val spec: AnimationSpec<Float> =
        if (useSpring) spring(dampingRatio = dampingRatio, stiffness = stiffnessOf(stiffnessSlider))
        else tween(durationMillis = durationMillis, easing = FastOutSlowInEasing)

    val position by animateFloatAsState(targetValue = if (atEnd) 1f else 0f, animationSpec = spec, label = "ball")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = useSpring, onClick = { useSpring = true },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            ) { Text(stringResource(R.string.spring_spring)) }
            SegmentedButton(
                selected = !useSpring, onClick = { useSpring = false },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            ) { Text(stringResource(R.string.spring_tween)) }
        }

        // the track; the ball's x offset is read in the layout phase (offset { }), not in composition
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(((constraints.maxWidth - 48.dp.roundToPx()) * position).roundToInt(), 0) }
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }

        if (useSpring) {
            Text(stringResource(R.string.spring_damping, dampingRatio), style = MaterialTheme.typography.bodySmall)
            Slider(value = dampingRatio, onValueChange = { dampingRatio = it }, valueRange = 0.1f..1f)
            Text(stringResource(R.string.spring_stiffness, stiffnessOf(stiffnessSlider)), style = MaterialTheme.typography.bodySmall)
            Slider(value = stiffnessSlider, onValueChange = { stiffnessSlider = it })
        } else {
            Text(stringResource(R.string.spring_duration, durationMillis), style = MaterialTheme.typography.bodySmall)
            Slider(
                value = durationMillis.toFloat(),
                onValueChange = { durationMillis = it.roundToInt() },
                valueRange = 100f..2000f,
            )
        }

        Button(onClick = { atEnd = !atEnd }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.spring_go))
        }
    }
}

// ---- 7. Animatable: an animation driven from code

/*
 * animate*AsState follows a target that lives in state. Animatable is the lower level: an
 *  animated value you change from a coroutine - perfect for gestures.
 *   - while dragging: snapTo(new position)  -> follows the finger exactly, no animation
 *   - on release:     animateTo(center)     -> springs back
 *  Both are suspend functions, hence the coroutine scope. They share a mutex: grabbing the ball
 *  while it springs back stops the running animation (stop()) - interruptible by design.
 *
 *  Next step (an exercise): track the finger's speed with a VelocityTracker and pass it as
 *  initialVelocity to animateTo - then a quick flick throws the ball before it springs back.
 */
@Composable
fun DragBackDemo() {
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()

    fun springBack() {
        scope.launch {
            offset.animateTo(
                targetValue = Offset.Zero,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            )
        }
    }

    Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .offset { offset.value.round() }        // read in the layout phase
                .size(56.dp)
                .background(MaterialTheme.colorScheme.tertiary, CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { scope.launch { offset.stop() } },
                        onDragEnd = { springBack() },
                        onDragCancel = { springBack() },
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch { offset.snapTo(offset.value + dragAmount) }
                    }
                }
        )
    }
}
