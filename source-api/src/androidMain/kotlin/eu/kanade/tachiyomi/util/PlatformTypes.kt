package eu.kanade.tachiyomi.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.InputStream

actual typealias PlatformUri = Uri

actual typealias PlatformBitmap = Bitmap

actual fun decodeBitmap(stream: InputStream): PlatformBitmap? = BitmapFactory.decodeStream(stream)
