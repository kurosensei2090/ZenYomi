package eu.kanade.tachiyomi.util

import java.awt.image.BufferedImage
import java.io.InputStream
import javax.imageio.ImageIO

actual abstract class PlatformUri {
    actual abstract override fun toString(): String
}

actual typealias PlatformBitmap = BufferedImage

actual fun decodeBitmap(stream: InputStream): PlatformBitmap? = ImageIO.read(stream)
