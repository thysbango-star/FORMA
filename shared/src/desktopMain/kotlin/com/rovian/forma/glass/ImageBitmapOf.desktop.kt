package com.rovian.forma.glass

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ImageInfo

/** Skia's native 32-bit layout on desktop (little-endian) is B, G, R, A, premultiplied. */
internal actual fun imageBitmapOf(pixels: IntArray, width: Int, height: Int): ImageBitmap {
    val bytes = ByteArray(width * height * 4)
    for (i in 0 until width * height) {
        val c = pixels[i]
        val a = c ushr 24
        val r = ((c shr 16) and 0xFF) * a / 255
        val g = ((c shr 8) and 0xFF) * a / 255
        val b = (c and 0xFF) * a / 255
        bytes[i * 4] = b.toByte(); bytes[i * 4 + 1] = g.toByte(); bytes[i * 4 + 2] = r.toByte(); bytes[i * 4 + 3] = a.toByte()
    }
    val bitmap = Bitmap()
    bitmap.allocPixels(ImageInfo.makeN32Premul(width, height))
    bitmap.installPixels(bytes)
    return bitmap.asComposeImageBitmap()
}
