import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("mihon.desktop.application")
    alias(composeLibs.plugins.multiplatform)
    id("org.jetbrains.kotlin.plugin.compose")
    kotlin("plugin.serialization")
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)

    implementation(projects.i18n)
    implementation(projects.i18nAniyomi)
    implementation(projects.core.common)
    implementation(projects.coreMetadata)
    implementation(projects.sourceApi)
    implementation(projects.domain)
    implementation(projects.data)

    implementation(kotlinx.coroutines.core)
    implementation(kotlinx.serialization.json)

    testImplementation(libs.junit)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

compose.desktop {
    application {
        mainClass = "xyz.zenyomi.desktop.MainKt"

        nativeDistributions {
            targetFormats(
                TargetFormat.Msi,
                TargetFormat.Exe,
                TargetFormat.Dmg,
            )
            packageName = "ZenYomi"
            packageVersion = "1.1.2"
            description = "ZenYomi Unified Media Reader and Player"
            vendor = "kurosensei2090"

            windows {
                menuGroup = "ZenYomi"
                upgradeUuid = "8f4b2c1a-7e3d-4a9b-9c2e-1d5f6a8b3c4e"
            }

            macOS {
                bundleID = "xyz.zenyomi.app"
            }
        }
    }
}
