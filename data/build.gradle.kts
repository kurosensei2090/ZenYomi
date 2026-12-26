plugins {
    id("mihon.kmp.library")
    kotlin("plugin.serialization")
    alias(libs.plugins.sqldelight)
}

kotlin {
    sourceSets {
        val commonMain by getting {
            kotlin.srcDir("src/main/java")
            dependencies {
                implementation(projects.sourceApi)
                implementation(projects.domain)
                implementation(projects.core.common)

                implementation(kotlinx.serialization.json)
                implementation(kotlinx.serialization.json.okio)
                implementation(kotlinx.serialization.protobuf)

                api(libs.sqldelight.coroutines)
                api(libs.sqldelight.android.paging)
            }
        }
        val androidMain by getting {
            dependencies {
                api(libs.sqldelight.android.driver)
            }
        }
        val desktopMain by getting {
            dependencies {
                api(libs.sqldelight.sqlite.driver)
            }
        }
    }

    compilerOptions {
        optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
    }
}

sqldelight {
    databases {
        create("Database") {
            packageName.set("tachiyomi.data")
            dialect(libs.sqldelight.dialects.sql)
            schemaOutputDirectory.set(project.file("./src/main/sqldelight"))
            srcDirs.from(project.file("./src/main/sqldelight"))
        }
        create("AnimeDatabase") {
            packageName.set("tachiyomi.mi.data")
            dialect(libs.sqldelight.dialects.sql)
            schemaOutputDirectory.set(project.file("./src/main/sqldelightanime"))
            srcDirs.from(project.file("./src/main/sqldelightanime"))
        }
    }
}

android {
    namespace = "tachiyomi.data"

    sourceSets {
        getByName("main") {
            java.setSrcDirs(emptyList<String>())
        }
    }

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
}
