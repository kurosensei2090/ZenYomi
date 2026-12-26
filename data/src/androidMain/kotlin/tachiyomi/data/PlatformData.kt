package tachiyomi.data

import android.database.sqlite.SQLiteException
import android.os.Build

actual typealias PlatformSQLiteException = SQLiteException

actual fun getSupportedAbis(): Array<String> = Build.SUPPORTED_ABIS
