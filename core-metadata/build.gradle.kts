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
                implementation(kotlinx.serialization.json)
                implementation(kotlinx.serialization.json.okio)
                implementation(kotlinx.serialization.protobuf)
                implementation(kotlinx.serialization.xml.kmp.core)
                implementation(kotlinx.serialization.xml.kmp)
            }
        }
    }
}

android {
    namespace = "tachiyomi.core.metadata"

    sourceSets {
        getByName("main") {
            java.setSrcDirs(emptyList<String>())
        }
    }

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
}
