// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.animation_basics

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import de.fh_aachen.android.ui_tools.ConceptTheme

/*
 * Animation basics - a 'zoo' with one small example per API, from simple to powerful:
 *
 *  1. animate*AsState       a value that follows its target            (BasicDemos.kt)
 *  2. AnimatedVisibility    content that enters and leaves             (BasicDemos.kt)
 *  3. AnimatedContent       content that is swapped                    (BasicDemos.kt)
 *  4. updateTransition      one state, many animated values together   (TransitionDemos.kt)
 *  5. InfiniteTransition    an animation without an end                (TransitionDemos.kt)
 *  6. spring vs. tween      how a value moves: physics or a curve      (PhysicsDemos.kt)
 *  7. Animatable            an animation driven from code (gestures)   (PhysicsDemos.kt)
 *
 * The idea behind all of them: in Compose, an animation is state too. You do not 'start' an
 *  animation, you change a target value - and Compose animates from the current value towards it.
 *  If the target changes again mid-flight, the animation continues from where it is.
 *
 * Every demo keeps its state with rememberSaveable, so it survives a rotation. And the demos
 * are stateless towards the outside: no ViewModel, nothing to hoist - a zoo, not an app.
 *
 *
 * Units
 *
 * Units: px, dp, sp (and em) - you will see all of them in the demos.
 *
 *  px  Physical pixels of the screen. The only unit the hardware knows - and the one to avoid in
 *      layouts: 48 px are a comfortable button on an old phone and a crumb on a modern one.
 *
 *  dp  Density-independent pixels, for sizes and distances (48.dp, padding(16.dp)).
 *      1 dp = 1 px on a 160 dpi screen ('mdpi'); on denser screens it is scaled:
 *          px = dp * density        (density = dpi / 160, e.g. 2.625 on a 420 dpi phone)
 *      So 48.dp is roughly the same physical size everywhere (about 7.5 mm) - the size of a
 *      finger tip, which is why Material's minimum touch target is 48 dp.
 *
 *  sp  Scale-independent pixels, for TEXT only (fontSize = 24.sp). Like dp, but additionally
 *      multiplied by the user's font size setting (Settings > Display > Font size):
 *          px = sp * density * fontScale
 *      Never use dp for text: people who need larger text would not get it. And design for it -
 *      a fixed height around text (height(40.dp)) cuts it off at 200 %. Since Android 14 the
 *      scaling is non-linear: large text grows less than small text, so headlines do not explode.
 *
 *  em  Relative to the current font size (letterSpacing = 0.1.em, lineHeight = 1.5.em).
 *      Text-only as well; useful when a value should follow the font size automatically.
 *
 * In Compose these are types, not plain numbers: Dp (48.dp) and TextUnit (24.sp, 1.5.em). The
 *  compiler stops you from passing a Dp where a TextUnit belongs - in the View world both were Ints.
 *
 * Converting needs the Density, because only it knows the screen (and the font scale):
 *      val px = with(LocalDensity.current) { 48.dp.toPx() }     // Float
 *  Inside some lambdas you already are 'in' a Density and can call toPx()/roundToPx() directly:
 *  Modifier.offset { }, graphicsLayer { }, drawBehind { }, pointerInput { } - and they work in px.
 *  Examples here: SpringVsTweenDemo (offset { … 48.dp.roundToPx() … }, constraints.maxWidth is
 *  px), DragBackDemo (the drag amounts from pointerInput are px, so the offset is px as well).
 *
 * Rule of thumb: dp for everything you lay out, sp for everything you read, px only where an
 *  API hands them to you (gestures, drawing, constraints) - and convert right there.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConceptTheme {
                AnimationZoo()
            }
        }
    }
}

@Composable
fun AnimationZoo() {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.zoo_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.zoo_subtitle), style = MaterialTheme.typography.bodyMedium)
                }
            }
            item { DemoCard(stringResource(R.string.like_title), "animate*AsState", stringResource(R.string.like_text)) { LikeDemo() } }
            item { DemoCard(stringResource(R.string.visibility_title), "AnimatedVisibility", stringResource(R.string.visibility_text)) { VisibilityDemo() } }
            item { DemoCard(stringResource(R.string.counter_title), "AnimatedContent", stringResource(R.string.counter_text)) { CounterDemo() } }
            item { DemoCard(stringResource(R.string.card_title), "updateTransition", stringResource(R.string.card_text)) { ExpandingCardDemo() } }
            item { DemoCard(stringResource(R.string.pulse_title), "rememberInfiniteTransition", stringResource(R.string.pulse_text)) { PulseDemo() } }
            item { DemoCard(stringResource(R.string.spring_title), "spring() / tween()", stringResource(R.string.spring_text)) { SpringVsTweenDemo() } }
            item { DemoCard(stringResource(R.string.drag_title), "Animatable", stringResource(R.string.drag_text)) { DragBackDemo() } }
        }
    }
}

// The frame of every demo: title, the API in code font, one sentence, then the demo itself.
@Composable
fun DemoCard(title: String, api: String, explanation: String, demo: @Composable () -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(api, style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
            Text(explanation, style = MaterialTheme.typography.bodySmall)
            Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                demo()
            }
        }
    }
}
