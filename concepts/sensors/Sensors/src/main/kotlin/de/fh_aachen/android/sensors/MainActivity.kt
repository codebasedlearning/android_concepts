// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.sensors

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import de.fh_aachen.android.sensors.R.drawable.background_castle
import de.fh_aachen.android.sensors.R.drawable.background_gauge
import de.fh_aachen.android.sensors.R.drawable.background_sensorlist
import de.fh_aachen.android.sensors.R.drawable.icon_gauge
import de.fh_aachen.android.sensors.R.drawable.icon_home
import de.fh_aachen.android.sensors.R.drawable.icon_sensorlist
import de.fh_aachen.android.sensors.model.SensorInfo
import de.fh_aachen.android.sensors.model.SensorReading
import de.fh_aachen.android.sensors.model.SensorViewModel
import de.fh_aachen.android.ui_tools.ConceptDestination
import de.fh_aachen.android.ui_tools.ConceptScaffold
import de.fh_aachen.android.ui_tools.ConceptTheme
import de.fh_aachen.android.ui_tools.ScreenWithBackground
import de.fh_aachen.android.ui_tools.navigateToTopLevel
import kotlinx.serialization.Serializable

sealed interface Screen : NavKey {
    @Serializable data object Home : Screen
    @Serializable data object Values : Screen
    @Serializable data object SensorList : Screen
}

class MainActivity : ComponentActivity() {
    // No onStart/onStop needed: the screens collect with collectAsStateWithLifecycle, and
    //  the ViewModel's StateFlows only listen to the sensors while somebody collects.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConceptTheme {
                SensorsApp()
            }
        }
    }
}

/*
 * The host gets the ViewModel once and passes it to the routes as a parameter: visible in the
 *  signature, and a test can pass its own. Without a ViewModel entry decorator in NavDisplay,
 *  viewModel() returns the Activity's instance anyway - both screens share the same one.
 *  (Before, it travelled down in a CompositionLocal, which only hid the dependency.)
 */
@Composable
fun SensorsApp(viewModel: SensorViewModel = viewModel(factory = SensorViewModel.Factory)) {
    val backStack = rememberNavBackStack(Screen.Home)
    ConceptScaffold(
        destinations = listOf(
            ConceptDestination(Screen.Home, icon_home, stringResource(R.string.nav_home)),
            ConceptDestination(Screen.Values, icon_gauge, stringResource(R.string.nav_sensor_values)),
            ConceptDestination(Screen.SensorList, icon_sensorlist, stringResource(R.string.nav_sensor_list)),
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
                    ScreenWithBackground(background_castle) {
                        HomeScreen(onOpenSensors = { backStack.navigateToTopLevel(Screen.Values) })
                    }
                }
                entry<Screen.Values> {
                    ScreenWithBackground(background_gauge) { SensorValuesRoute(viewModel) }
                }
                entry<Screen.SensorList> {
                    ScreenWithBackground(background_sensorlist) { SensorListRoute(viewModel) }
                }
            }
        )
    }
}

@Composable
fun HomeScreen(onOpenSensors: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Button(onClick = onOpenSensors) {
            Text(stringResource(R.string.open_sensors), fontSize = 24.sp, modifier = Modifier.padding(8.dp))
        }
    }
}

// ---- sensor values

/*
 * State hoisting, as in the models apps:
 *  - SensorValuesRoute: stateful. Collects the ViewModel's flows.
 *  - SensorValuesScreen: stateless. Only parameters in - previewable without a ViewModel,
 *    without an Application and without a real sensor.
 */
@Composable
fun SensorValuesRoute(viewModel: SensorViewModel) {
    // collectAsStateWithLifecycle() turns the ViewModel's StateFlow into a Compose State,
    // but only while the screen is actually visible.
    // There are two observable things from two different systems:
    // - a StateFlow belongs to the coroutines world; you collect it;
    // - a Compose State belongs to Compose's snapshot system; Compose notices when a composable
    //   reads it, and recomposes when it changes.
    // Compose can't recompose on a StateFlow directly. Something has to collect it and copy each
    // value into a Compose State. That's what collectAsStateWithLifecycle() does.
    //
    // WithLifecycle; The simpler collectAsState() is only tied to the composition: it collects
    // as long as the composable exists. But when the app goes to the background, the composable
    // stays composed.
    // Nothing leaves the screen; the Activity is merely stopped. So collectAsState() keeps
    // collecting, the StateFlow keeps its subscriber, and the sensor keeps running for nobody.
    // collectAsStateWithLifecycle() is tied to the composition and the lifecycle. By default it
    // collects only while the lifecycle is at least STARTED (between onStart and onStop).
    val accelerometer by viewModel.accelerometer.collectAsStateWithLifecycle()   // stops collecting in the background
    val gyroscope by viewModel.gyroscope.collectAsStateWithLifecycle()
    val batteryPercent by viewModel.batteryPercent.collectAsStateWithLifecycle()

    SensorValuesScreen(
        accelerometer = SensorValue.of(viewModel.hasAccelerometer, accelerometer),
        gyroscope = SensorValue.of(viewModel.hasGyroscope, gyroscope),
        batteryPercent = batteryPercent,
    )
}

// What a block shows: no such sensor, no value yet, or a reading.
sealed interface SensorValue {
    data object NotAvailable : SensorValue
    data object Waiting : SensorValue
    data class Value(val reading: SensorReading) : SensorValue

    companion object {
        fun of(available: Boolean, reading: SensorReading?): SensorValue = when {
            !available -> NotAvailable
            reading == null -> Waiting
            else -> Value(reading)
        }
    }
}

@Composable
fun SensorValuesScreen(accelerometer: SensorValue, gyroscope: SensorValue, batteryPercent: Int?) {
    Box(modifier = Modifier.fillMaxSize().padding(top = 20.dp), contentAlignment = Alignment.TopCenter) {
        //  FlowRow instead of Row: on a narrow phone the third block wraps into the next
        //  line instead of being cut off at the screen edge
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SensorBlock(stringResource(R.string.accelerometer), Color(0xccff0000)) { ThreeAxis(accelerometer) }
            SensorBlock(stringResource(R.string.gyroscope), Color(0xccff8000)) { ThreeAxis(gyroscope) }
            SensorBlock(stringResource(R.string.battery), Color(0xccff8080)) {
                ValueText(if (batteryPercent == null) "–" else stringResource(R.string.battery_percent, batteryPercent))
            }
        }
    }
}

// The blocks set background and text color as a pair, so they stay readable in dark mode too.
@Composable
private fun SensorBlock(title: String, backgroundColor: Color, content: @Composable () -> Unit) {
    Box(modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(backgroundColor).padding(8.dp)) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(title, fontSize = 16.sp, color = Color.Yellow, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun ThreeAxis(value: SensorValue) {
    when (value) {
        SensorValue.NotAvailable -> ValueText(stringResource(R.string.not_available), fontSize = 18)
        SensorValue.Waiting -> ValueText("–")
        is SensorValue.Value -> with(value.reading) {
            ValueText("x  ${"%.3f".format(x)}")
            ValueText("y  ${"%.3f".format(y)}")
            ValueText("z  ${"%.3f".format(z)}")
        }
    }
}

@Composable
private fun ValueText(text: String, fontSize: Int = 24) {
    Text(text, fontSize = fontSize.sp, color = Color.White)
}

// ---- sensor list

@Composable
fun SensorListRoute(viewModel: SensorViewModel) {
    SensorListScreen(sensors = viewModel.sensors)
}

@Composable
fun SensorListScreen(sensors: List<SensorInfo>) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        modifier = Modifier.padding(8.dp)
    ) {
        items(sensors) { sensor ->
            /*
             *  A theme role with its partner. For a custom color, Surface cannot know a
             *  matching content color and keeps the theme's text color - light text on a light
             *  color in dark mode. The sensor blocks above set background and text color as a pair.
             */
            Surface(
                modifier = Modifier.padding(4.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(text = sensor.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = stringResource(R.string.sensor_details, sensor.vendor, sensor.powerMilliAmps),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

// ---- previews: possible because the screens are stateless

@Preview
@Composable
private fun SensorValuesScreenPreview() {
    ConceptTheme {
        SensorValuesScreen(
            accelerometer = SensorValue.Value(SensorReading(0.012f, 9.806f, 0.153f)),
            gyroscope = SensorValue.NotAvailable,
            batteryPercent = 87,
        )
    }
}

@Preview
@Composable
private fun SensorListScreenPreview() {
    ConceptTheme {
        SensorListScreen(
            listOf(
                SensorInfo("Goldfish 3-axis Accelerometer", "The Android Open Source Project", 3.0f),
                SensorInfo("Goldfish Light sensor", "The Android Open Source Project", 0.75f),
            )
        )
    }
}
