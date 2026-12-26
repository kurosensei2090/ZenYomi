package tachiyomi.data

import java.sql.SQLException

actual typealias PlatformSQLiteException = SQLException

actual fun getSupportedAbis(): Array<String> = arrayOf(System.getProperty("os.arch") ?: "x86_64")
