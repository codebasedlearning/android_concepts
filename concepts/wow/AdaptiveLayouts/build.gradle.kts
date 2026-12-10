// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

// Adaptive layouts: NavigationSuiteScaffold (bar/rail/drawer), list-detail with Navigation 3, window size classes.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.fhac.android.conventions)
    alias(libs.plugins.kotlin.serialization)     // @Serializable navigation keys
}

android {
    namespace = "de.fh_aachen.android.adaptive_layouts"

    defaultConfig {
        applicationId = "de.fh_aachen.android.adaptive_layouts"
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

    // Navigation 3
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.json)     // rememberNavBackStack saves the keys

    // Material 3 Adaptive
    implementation(libs.androidx.material3.adaptive.navigation.suite)   // NavigationSuiteScaffold
    implementation(libs.androidx.material3.adaptive)                     // window size classes, currentWindowDpSize
    implementation(libs.androidx.material3.adaptive.layout)              // pane scaffolds (used by the scene strategy)
    implementation(libs.androidx.material3.adaptive.navigation3)         // ListDetailSceneStrategy for NavDisplay
}
