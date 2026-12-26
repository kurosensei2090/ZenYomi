package tachiyomi.data

expect class PlatformSQLiteException : Exception

expect fun getSupportedAbis(): Array<String>
