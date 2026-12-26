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

    val osName = System.getProperty("os.name").lowercase()
    val osArch = System.getProperty("os.arch").lowercase()
    val javafxClassifier = when {
        osName.contains("win") -> "win"
        osName.contains("mac") && (osArch.contains("aarch64") || osArch.contains("arm64")) -> "mac-aarch64"
        osName.contains("mac") -> "mac"
        else -> "linux"
    }
    val javafxVersion = "17.0.14"
    implementation("org.openjfx:javafx-base:$javafxVersion:$javafxClassifier")
    implementation("org.openjfx:javafx-graphics:$javafxVersion:$javafxClassifier")
    implementation("org.openjfx:javafx-controls:$javafxVersion:$javafxClassifier")
    implementation("org.openjfx:javafx-media:$javafxVersion:$javafxClassifier")
    implementation("org.openjfx:javafx-web:$javafxVersion:$javafxClassifier")
    implementation("org.openjfx:javafx-swing:$javafxVersion:$javafxClassifier")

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
            includeAllModules = true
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
                val winIcon = project.file("src/main/resources/icon.ico")
                if (winIcon.exists()) {
                    iconFile.set(winIcon)
                }
            }

            macOS {
                bundleID = "xyz.zenyomi.app"
                val macIcon = project.file("src/main/resources/icon.icns")
                if (macIcon.exists()) {
                    iconFile.set(macIcon)
                }
            }
        }
    }
}
