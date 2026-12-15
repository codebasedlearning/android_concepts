// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.home_widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import de.fh_aachen.android.ui_tools.ConceptBackground
import de.fh_aachen.android.ui_tools.ConceptTheme
import de.fh_aachen.android.ui_tools.RoundedRectangle
import de.fh_aachen.android.ui_tools.ScreenWithBackground
import kotlinx.coroutines.launch

/*
 * Home Widget: the app is only the 'manual' - the real content is the widget (SensorWidget.kt).
 *
 * An app with a widget needs no running Activity for it: the launcher asks the widget's receiver
 *  for content, Glance answers, and the result is shown in the launcher's process. That is why
 *  the clock keeps ticking and the ↻ button works after the app has been closed (or even ended).
 *
 * The button below asks the launcher to place the widget (requestPin, Android 8+). Whether that
 *  works is up to the launcher - some do not support it, then the user adds it by hand.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConceptTheme {
                ScreenWithBackground(ConceptBackground.City) {
                    WidgetInfoScreen()
                }
            }
        }
    }
}

@Composable
fun WidgetInfoScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val notSupported = stringResource(R.string.pin_not_supported)
    val requested = stringResource(R.string.pin_requested)

    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RoundedRectangle(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.text), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.how_to), style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = {
                        scope.launch {
                            // suspend: true if the launcher accepted the request (it then asks the user)
                            val accepted = GlanceAppWidgetManager(context)
                                .requestPinGlanceAppWidget(SensorWidgetReceiver::class.java)
                            message = if (accepted) requested else notSupported
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(stringResource(R.string.pin))
                }
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
