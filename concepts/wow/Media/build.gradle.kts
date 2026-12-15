// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

// Media: playing a video with Media3 (ExoPlayer) and its Compose UI (ContentFrame, state holders).
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.fhac.android.conventions)
    alias(libs.plugins.kotlin.serialization)     // @Serializable navigation keys
}

android {
    namespace = "de.fh_aachen.android.media"

    defaultConfig {
        applicationId = "de.fh_aachen.android.media"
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
    implementation(libs.androidx.lifecycle.runtime.compose)       // LifecycleStartEffect
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(project(":libs-UiTools"))
    debugImplementation(libs.androidx.ui.tooling)

    // Navigation 3, with ViewModels scoped to a back stack entry
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.kotlinx.serialization.json)     // rememberNavBackStack saves the keys

    // Media3: the player itself and its Compose UI (no View-based PlayerView any more)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui.compose)
}
