import mihon.buildlogic.AndroidConfig
import mihon.buildlogic.configureAndroid
import mihon.buildlogic.configureTest
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    id("com.android.library")
    kotlin("multiplatform")
    id("mihon.code.lint")
}

android {
    configureAndroid(this)
    configureTest()
}

extensions.configure<KotlinMultiplatformExtension> {
    androidTarget()
    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(AndroidConfig.JvmTarget)
        }
    }
}
