plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.fhac.android.conventions)
    alias(libs.plugins.kotlin.serialization)     // for the @Serializable navigation keys
}

android {
    namespace = "de.fh_aachen.android.photo2"
    defaultConfig {
        applicationId = "de.fh_aachen.android.photo2"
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
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.json)     // rememberNavBackStack saves the keys
    implementation(project(":libs-UiTools"))
    debugImplementation(libs.androidx.ui.tooling)

    // CameraX
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.compose)        // CameraXViewfinder; replaces camera-view's PreviewView
    implementation(libs.androidx.camera.mlkit.vision)   // MlKitAnalyzer: ML Kit as an ImageAnalysis use case
    implementation(libs.mlkit.barcode.scanning)         // barcode model bundled in the APK (~2-3 MB), no Play services needed
}
