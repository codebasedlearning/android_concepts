// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.home_widget

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.width
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.milliseconds

/*
 * A home-screen widget with Jetpack Glance.
 *
 * It looks like Compose, but it is not: a widget runs in the LAUNCHER's process, and our app only
 *  sends it a description of the UI. Under the hood Glance translates these composables into
 *  RemoteViews - the old widget API - and hands them over. That has consequences:
 *   - Other composables: androidx.glance.* (Column, Text, Button, GlanceModifier), not
 *     androidx.compose.*. Mixing them up is the classic mistake (hence this file has only Glance).
 *   - No live state: there is no recomposition every frame. The widget shows a snapshot; it is
 *     redrawn when we call update() - after a tap, on the periodic update, or when it is added.
 *   - No animations, no custom drawing, no text fields, a limited set of layouts.
 *  In return it costs (almost) nothing while it sits there: our app does not even have to run.
 *
 * The parts:
 *  - SensorWidgetReceiver: the BroadcastReceiver in the manifest, the launcher's contact person.
 *  - SensorWidget:         the GlanceAppWidget - provideGlance builds the content.
 *  - the widget's state:   one small Preferences store per widget instance (battery, light, time).
 *  - RefreshAction:        what the ↻ button does - read the sensors, store, redraw.
 */

class SensorWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SensorWidget()
}

class SensorWidget : GlanceAppWidget() {

    // Each widget on the home screen gets its own small Preferences store (a DataStore).
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    /*
     * SizeMode.Exact: compose again for the real size whenever the user resizes the widget, and
     *  LocalSize tells the content how much room it has. Important, because RemoteViews does not
     *  scroll and does not complain - whatever does not fit is simply cut off.
     */
    override val sizeMode: SizeMode = SizeMode.Exact

    /*
     * Called when a 'session' for this widget starts: when it is added, after the system has
     *  ended our process, and for the periodic update. It may do suspending work first (here:
     *  read the sensors), then provideContent sets what is shown.
     */
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Log.d(TAG, "provideGlance $id")
        refreshSnapshot(context, id)
        provideContent {
            GlanceTheme {       // dynamic colors from the wallpaper (Android 12+), light and dark
                val state = currentState<Preferences>()
                WidgetContent(
                    batteryPercent = state[BATTERY_PERCENT],
                    lightLux = state[LIGHT_LUX],
                    updatedAt = state[UPDATED_AT],
                )
            }
        }
    }

    companion object {
        const val TAG = "SensorWidget"         // Logcat filter: tag:SensorWidget
        val BATTERY_PERCENT = intPreferencesKey("battery_percent")
        val LIGHT_LUX = floatPreferencesKey("light_lux")
        val UPDATED_AT = longPreferencesKey("updated_at")
    }
}

// What the ↻ button does. An ActionCallback runs in our app (in the background), not in the launcher.
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        refreshSnapshot(context, glanceId)
        SensorWidget().update(context, glanceId)        // redraw this one widget with the new state
    }
}

// Reads battery and light once and stores them in the widget's state.
private suspend fun refreshSnapshot(context: Context, glanceId: GlanceId) {
    val battery = readBatteryPercent(context)
    val lux = readLightLux(context)
    Log.d(SensorWidget.TAG, "refresh: battery=$battery %, light=$lux lx")
    updateAppWidgetState(context, glanceId) { prefs ->
        prefs[SensorWidget.BATTERY_PERCENT] = battery
        if (lux != null) prefs[SensorWidget.LIGHT_LUX] = lux else prefs.remove(SensorWidget.LIGHT_LUX)
        prefs[SensorWidget.UPDATED_AT] = System.currentTimeMillis()
    }
}

// One value, no listener: BatteryManager can simply be asked (the Sensors app listens instead).
private fun readBatteryPercent(context: Context): Int =
    context.getSystemService(BatteryManager::class.java)
        .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

/*
 * One reading of the light sensor. Sensors only deliver values to a listener - so we register one,
 *  wait for the FIRST value and unregister again: the callbackFlow from the Sensors app, ended by
 *  first(). withTimeoutOrNull: a device without a light sensor (or without a new value) gives null
 *  after two seconds instead of waiting forever.
 */
private suspend fun readLightLux(context: Context): Float? {
    val sensorManager = context.getSystemService(SensorManager::class.java) ?: return null
    val light = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT) ?: return null
    return withTimeoutOrNull(2_000.milliseconds) {
        callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) { trySend(event.values[0]) }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensorManager.registerListener(listener, light, SensorManager.SENSOR_DELAY_NORMAL)
            awaitClose { sensorManager.unregisterListener(listener) }
        }.first()
    }
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm:ss")

// The widget's UI - Glance composables only.
@Composable
private fun WidgetContent(batteryPercent: Int?, lightLux: Float?, updatedAt: Long?) {
    val context = LocalContext.current
    val size = LocalSize.current
    val roomy = size.height >= 120.dp                       // small widget: leave out the details
    Log.d(SensorWidget.TAG, "compose: size=$size, battery=$batteryPercent, light=$lightLux")
    val textStyle = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    val smallStyle = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(8.dp)
            .clickable(actionStartActivity<MainActivity>()),      // tap on the widget opens the app
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // both values in one row - height is the scarce resource of a widget
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "🔋 " + (batteryPercent?.let { "$it%" } ?: "–"), style = textStyle)
            Spacer(modifier = GlanceModifier.width(10.dp))
            Text(text = "💡 " + (lightLux?.let { "%.0f lx".format(it) } ?: "–"), style = textStyle)
        }

        // a classic View (TextClock) inside Glance: it ticks on its own, see res/layout/widget_clock.xml
        AndroidRemoteViews(RemoteViews(context.packageName, R.layout.widget_clock))

        if (roomy) {
            Spacer(modifier = GlanceModifier.height(4.dp))
            /*
             * No Glance Button: it brings Material's minimum height (48 dp) with it - a lot of
             *  room in a widget. A Text with clickable does the same with a fraction of the space.
             *  (The clickable here wins over the one of the Column: the innermost one gets the tap.)
             */
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = updatedAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(timeFormat) } ?: "",
                    style = smallStyle,
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = "↻",
                    style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.padding(horizontal = 6.dp).clickable(actionRunCallback<RefreshAction>()),
                )
            }
        }
    }
}
