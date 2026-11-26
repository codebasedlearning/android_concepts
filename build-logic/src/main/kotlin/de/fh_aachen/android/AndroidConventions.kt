// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

/*
 * Convention plugin 'fhac.android.conventions', applied in every module via
 *      alias(libs.plugins.fhac.android.conventions)
 *
 * It sets compileSdk, minSdk, targetSdk and the JVM toolchain for all apps and libs.
 * The values come from gradle.properties ('fhac.*'); the numbers below are only fallbacks
 * if a property is missing - gradle.properties always wins.
 *
 * compileSdk may carry a minor API level: '37' or '37.1'. That is not a decimal number but
 * two integers - API level 37, minor API level 1 (a mid-year SDK release with new APIs).
 * As a Double, '37.10' would silently become 37.1. So we split the text, and AGP 9 takes
 * both parts in its own block:  compileSdk { version = release(37) { minorApiLevel = 1 } }
 */
private data class SdkLevel(val major: Int, val minor: Int?)

class AndroidConventions : Plugin<Project> {
    override fun apply(project: Project) {

        // findProperty also looks into the root project's gradle.properties
        fun intProp(key: String, default: Int) =
            (project.findProperty(key) ?: default).toString().toInt()

        // "37" or "37.1" -> SdkLevel(37, null) or SdkLevel(37, 1); anything else fails the build loudly
        fun sdkProp(key: String, default: String): SdkLevel {
            val text = (project.findProperty(key) ?: default).toString().trim()
            val parts = text.split('.').map { it.toIntOrNull() }
            require(parts.size in 1..2 && parts.all { it != null }) {
                "$key: expected an API level like 37 or 37.1, got '$text'"
            }
            return SdkLevel(major = parts[0]!!, minor = parts.getOrNull(1))
        }

        // not named 'compileSdk': a local variable would shadow AGP's compileSdk { } block below
        val compileSdkLevel = sdkProp("fhac.compileSdk", "37")
        val minSdk          = intProp("fhac.minSdk", 27)
        val targetSdk       = intProp("fhac.targetSdk", compileSdkLevel.major)
        val jvmToolchain    = intProp("fhac.jvmToolchain", 25)

        project.plugins.withId("com.android.application") {
            project.extensions.configure<ApplicationExtension> {
                compileSdk {
                    version = release(compileSdkLevel.major) {
                        compileSdkLevel.minor?.let { minorApiLevel = it }
                    }
                }
                defaultConfig {
                    this.minSdk = minSdk
                    this.targetSdk = targetSdk
                }
                buildTypes {
                    getByName("release") {
                        isMinifyEnabled = false     // no shrinking/obfuscation in this course project
                    }
                }
            }
        }

        project.plugins.withId("com.android.library") {
            project.extensions.configure<LibraryExtension> {
                compileSdk {
                    version = release(compileSdkLevel.major) {
                        compileSdkLevel.minor?.let { minorApiLevel = it }
                    }
                }
                defaultConfig {
                    this.minSdk = minSdk
                }
            }
        }

        // AGP 9 'built-in Kotlin': there is no kotlin-android plugin any more, AGP registers
        // the 'kotlin' extension itself, so we hook on the Android plugins instead.
        listOf("com.android.application", "com.android.library").forEach { id ->
            project.plugins.withId(id) {
                val kotlin = project.extensions.findByType(KotlinProjectExtension::class.java)
                if (kotlin != null) kotlin.jvmToolchain(jvmToolchain)
                else project.logger.warn("fhac: no 'kotlin' extension in ${project.path}, jvmToolchain not set")
            }
        }

        // Compose only where the Compose compiler plugin is applied (the XML starter has none).
        project.plugins.withId("org.jetbrains.kotlin.plugin.compose") {
            project.plugins.withId("com.android.application") {
                project.extensions.configure<ApplicationExtension> { buildFeatures { compose = true } }
            }
            project.plugins.withId("com.android.library") {
                project.extensions.configure<LibraryExtension> { buildFeatures { compose = true } }
            }
        }

    }
}
