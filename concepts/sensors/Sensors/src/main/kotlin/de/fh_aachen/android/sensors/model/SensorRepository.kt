// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.sensors.model

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

/*
 * One reading of a three-axis sensor (accelerometer: m/s², gyroscope: rad/s).
 *  A data class instead of the FloatArray we used before:
 *   - immutable: nobody can change a value after it was sent (the framework reuses its own
 *     'values' array for the next event - that is why we copied it, twice),
 *   - equals compares the content: a StateFlow skips a value equal to the current one, and
 *     Compose can skip recomposing a block whose reading did not change. With a FloatArray both
 *     compared references, so every event counted as 'new'.
 */
data class SensorReading(val x: Float, val y: Float, val z: Float)

// What the sensor list shows per sensor.
data class SensorInfo(val name: String, val vendor: String, val powerMilliAmps: Float)

/*
 * What the ViewModel needs - an interface, not the concrete class, so a test (or a preview)
 *  can pass a fake that emits made-up readings, as in the models apps (SensorFlow).
 */
interface SensorSource {
    val hasAccelerometer: Boolean
    val hasGyroscope: Boolean

    fun accelerometer(): Flow<SensorReading>
    fun gyroscope(): Flow<SensorReading>
    fun batteryPercent(): Flow<Int>
    fun sensorList(): List<SensorInfo>
}

/*
 * Benefits of callbackFlow:
 *
 * 1. Transforms callbacks into reactive streams:
 *    Many Android APIs are event-based and use callbacks (SensorEventListener, BroadcastReceiver,
 *    ...). callbackFlow turns them into a Flow that emits values as they arrive.
 * 2. Cold by design:
 *    It only starts (registers the listener) when you actively collect the Flow, ideal for
 *    resource-intensive event streams. The block runs in the collector's coroutine context (here
 *    Main), and the listener callbacks arrive on the main looper unless you pass a Handler - it
 *    is not automatically a background thread.
 * 3. Automatic resource management:
 *    When the collection is cancelled (e.g. the UI stops collecting), awaitClose runs, and we
 *    unregister the listener or receiver there. No leaks, no sensor running for nobody.
 * 4. Error handling:
 *    Exceptions inside callbackFlow propagate to the collector; handle them downstream with the
 *    usual operators like catch { } or retry { }.
 * 5. Flexible emission control:
 *    trySend does not suspend and does not throw if the channel is closed - safe to call from a
 *    callback.
 */
class SensorRepository(private val context: Context) : SensorSource {

    private val sensorManager: SensorManager? = context.getSystemService(SensorManager::class.java)

    private val accelerometerSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscopeSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    // Is the sensor there at all? An emulator, for example, often has no gyroscope; without this
    //  the screen would just show zeros, as if the device lay perfectly still.
    override val hasAccelerometer: Boolean get() = accelerometerSensor != null
    override val hasGyroscope: Boolean get() = gyroscopeSensor != null

    override fun accelerometer(): Flow<SensorReading> = sensorFlow(accelerometerSensor)
    override fun gyroscope(): Flow<SensorReading> = sensorFlow(gyroscopeSensor)

    // One function for any three-axis sensor.
    private fun sensorFlow(sensor: Sensor?): Flow<SensorReading> {
        val manager = sensorManager ?: return emptyFlow()
        if (sensor == null) return emptyFlow()          // no sensor: nothing to register, the flow stays silent
        // A callbackFlow turns a callback-based API ("call me when something happens") into
        // a Flow ("give me the values one after another"). You need it because Android is full of
        // callback APIs: SensorEventListener, BroadcastReceiver, LocationCallback.
        // See below at batteryPercent
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    // read the values right away: the framework reuses 'event' and its array
                    val (x, y, z) = event.values
                    trySend(SensorReading(x, y, z))
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            // ensure the listener is unregistered when the flow is closed
            awaitClose { manager.unregisterListener(listener) }
        }
    }

    /*
     * The battery level, as a percentage.
     *  BatteryManager could be polled (getIntProperty(BATTERY_PROPERTY_CAPACITY) plus a delay
     *  loop); we listen to the ACTION_BATTERY_CHANGED broadcast instead - and introduce the
     *  BroadcastReceiver on the way. It is a 'sticky' broadcast: the last value is delivered
     *  immediately on registering, so the screen does not wait for the next change.
     */
    override fun batteryPercent(): Flow<Int> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // the level ranges from 0 to EXTRA_SCALE (usually 100, but not guaranteed)
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) trySend(level * 100 / scale)
            }
        }
        // Since Android 14, receivers registered at runtime say whether other apps may send to
        //  them (system broadcasts like this one are delivered either way).
        ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        // ensure the receiver is unregistered when the flow is closed
        awaitClose { context.unregisterReceiver(receiver) }
    }

    override fun sensorList(): List<SensorInfo> =
        sensorManager?.getSensorList(Sensor.TYPE_ALL).orEmpty()
            .map { SensorInfo(name = it.name, vendor = it.vendor, powerMilliAmps = it.power) }
}
