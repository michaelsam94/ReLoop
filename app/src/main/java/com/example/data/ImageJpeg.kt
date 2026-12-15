package com.example.data

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

fun compressListingJpeg(bitmap: Bitmap, maxEdge: Int = 1280, quality: Int = 82): ByteArray {
    val longest = max(bitmap.width, bitmap.height).coerceAtLeast(1)
    val scale = minOf(1f, maxEdge.toFloat() / longest)
    val target = if (scale < 0.999f) {
        Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).roundToInt().coerceAtLeast(1),
            (bitmap.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
    } else {
        bitmap
    }
    val stream = ByteArrayOutputStream()
    val compressed = target.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(40, 95), stream)
    if (target !== bitmap) target.recycle()
    if (!compressed || stream.size() == 0) {
        throw IllegalStateException("Could not compress the photo.")
    }
    return stream.toByteArray()
}
