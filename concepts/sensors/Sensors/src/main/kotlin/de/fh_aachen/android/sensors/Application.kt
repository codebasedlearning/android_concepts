// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.sensors

import android.app.Application
import android.content.Context
import de.fh_aachen.android.sensors.model.SensorRepository
import de.fh_aachen.android.sensors.model.SensorSource

/*
 * AppContainer: the 'composition root', as in the models apps (RawSensorMVVM/MVI), Room and
 *  Preferences - the one place that creates the long-lived objects. The ViewModel gets the
 *  repository through its constructor, see SensorViewModel.Factory.
 *
 *  Before, a static ServiceLocator held the Context in a WeakReference and the ViewModel reached
 *  out to it (a hidden dependency: no test without a running app, nothing in the signature).
 *  The Application context is safe to hold strongly: it lives exactly as long as the process,
 *  so there is nothing to leak - unlike an Activity context, which is destroyed on every
 *  rotation. So: pass the Application (never an Activity), and no WeakReference is needed.
 */
class AppContainer(context: Context) {
    val sensorSource: SensorSource = SensorRepository(context.applicationContext)
}

class SensorsApplication : Application() {
    // The container needs a Context (SensorManager, battery broadcasts). In a field initializer
    //  the Application is not attached to its base context yet, so it is created in onCreate -
    //  which runs before any Activity or ViewModel exists.
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
