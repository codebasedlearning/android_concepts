// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

// Home-screen widget with Jetpack Glance: a live clock, battery and light sensor, a refresh action.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)               // Glance uses the Compose compiler, too
    alias(libs.plugins.fhac.android.conventions)
}

android {
    namespace = "de.fh_aachen.android.home_widget"

    defaultConfig {
        applicationId = "de.fh_aachen.android.home_widget"
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(project(":libs-UiTools"))
    debugImplementation(libs.androidx.ui.tooling)

    // the widget
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.datastore.preferences)      // the widget's state (Preferences keys)
}
