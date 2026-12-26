plugins {
    id("mihon.kmp.library")
    kotlin("plugin.serialization")
}

kotlin {
    sourceSets {
        val commonMain by getting {
            kotlin.srcDir("src/main/java")
            dependencies {
                implementation(projects.sourceApi)
                implementation(projects.core.common)

                implementation(project.dependencies.platform(kotlinx.coroutines.bom))
                implementation(kotlinx.coroutines.core)
                implementation(kotlinx.serialization.json)
                implementation(kotlinx.serialization.json.okio)
                implementation(kotlinx.serialization.protobuf)

                implementation(project.dependencies.platform(composeLibs.bom))
                implementation(composeLibs.runtime)

                api(androidx.paging.common)
                compileOnly(libs.compose.stablemarker)
            }
        }
        val androidMain by getting {
            dependencies {
                implementation(libs.unifile)
                implementation(kotlinx.coroutines.android)
                implementation(kotlinx.coroutines.guava)
                implementation(kotlinx.serialization.xml.core)
                implementation(kotlinx.serialization.xml)
            }
        }
        val desktopMain by getting
    }

    compilerOptions {
        freeCompilerArgs.add("-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi")
    }
}

android {
    namespace = "tachiyomi.domain"

    sourceSets {
        getByName("main") {
            java.setSrcDirs(emptyList<String>())
        }
    }

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    dependencies {
        testImplementation(libs.bundles.test)
        testImplementation(kotlinx.coroutines.test)
    }
}
