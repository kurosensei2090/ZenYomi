plugins {
    id("mihon.kmp.library")
    kotlin("plugin.serialization")
}

kotlin {
    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(projects.i18n)

                api(libs.rxjava)

                api(libs.okhttp.core)
                api(libs.okhttp.logging)
                api(libs.okhttp.brotli)
                api(libs.okhttp.dnsoverhttps)
                api(libs.zstd.kmp.okio)
                api(libs.okio)

                api(kotlinx.coroutines.core)
                api(kotlinx.serialization.json)
                api(kotlinx.serialization.json.okio)

                implementation(libs.jsoup)
                implementation(libs.natural.comparator)
            }
        }
        val androidMain by getting {
            kotlin.srcDir("src/main/java")
            dependencies {
                api(libs.logcat)

                implementation(libs.image.decoder)
                implementation(libs.unifile)
                implementation(libs.libarchive)

                api(libs.preferencektx)
                api(libs.androidx.webkit)

                implementation(libs.bundles.js.engine)
                implementation(aniyomilibs.ffmpeg.kit)
                implementation(aniyomilibs.torrserver)
            }
        }
        val desktopMain by getting
    }

    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=kotlinx.serialization.ExperimentalSerializationApi",
        )
    }
}

android {
    namespace = "eu.kanade.tachiyomi.core.common"

    sourceSets {
        getByName("main") {
            manifest.srcFile("src/main/AndroidManifest.xml")
        }
    }

    dependencies {
        testImplementation(libs.bundles.test)
    }
}
