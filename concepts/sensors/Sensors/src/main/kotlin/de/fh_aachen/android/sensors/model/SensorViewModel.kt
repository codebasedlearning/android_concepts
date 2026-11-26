// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.sensors.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.fh_aachen.android.sensors.SensorsApplication
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class SensorViewModel(
    private val source: SensorSource,       // interface, not the concrete class -> a fake works in tests
) : ViewModel() {

    /*
     * The repository delivers cold flows (callbackFlow): a listener is registered only while
     *  somebody collects. stateIn turns them into StateFlows held by the ViewModel:
     *   - WhileSubscribed(5_000) keeps the upstream (the sensor listener) active only while the UI
     *     collects, plus 5 s, so a quick rotation does not unregister and re-register the sensors.
     *   - In the UI, collectAsStateWithLifecycle stops collecting when the app goes to the
     *     background (onStop) - so the sensors are switched off automatically, without overriding
     *     onStart/onStop in the Activity.
     *  A StateFlow also conflates: if values arrive faster than the UI reads them, only the
     *  newest one is kept.
     *  null = no value yet (before: zeros, which looked like a real reading).
     */
    private val whileSubscribed = SharingStarted.WhileSubscribed(5_000)

    // stateIn turns a cold Flow into a hot StateFlow
    // (a value that is always there and changes over time)
    val accelerometer: StateFlow<SensorReading?> = source.accelerometer()
        .stateIn(viewModelScope, whileSubscribed, null)

    val gyroscope: StateFlow<SensorReading?> = source.gyroscope()
        .stateIn(viewModelScope, whileSubscribed, null)

    val batteryPercent: StateFlow<Int?> = source.batteryPercent()
        .stateIn(viewModelScope, whileSubscribed, null)

    // so the screen can say 'not available' instead of 'waiting for a value'
    val hasAccelerometer: Boolean get() = source.hasAccelerometer
    val hasGyroscope: Boolean get() = source.hasGyroscope

    // A fixed list, read once per ViewModel (the sensors of a device do not change).
    val sensors: List<SensorInfo> by lazy { source.sensorList() }

    // Same factory pattern as in the models apps; this[APPLICATION_KEY] returns Application?,
    //  the cast fails loudly if the manifest names another Application class.
    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SensorsApplication
                SensorViewModel(app.container.sensorSource)
            }
        }
    }
}
