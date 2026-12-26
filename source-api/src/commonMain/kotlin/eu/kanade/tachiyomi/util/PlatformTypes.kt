package eu.kanade.tachiyomi.util

import java.io.InputStream

expect abstract class PlatformUri {
    abstract override fun toString(): String
}

expect class PlatformBitmap

expect fun decodeBitmap(stream: InputStream): PlatformBitmap?
