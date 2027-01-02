package com.santicas.migym

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Ilustración sin su fondo de estudio, y la franja (0 a 1) que ocupa la figura. */
class Figure(val image: ImageBitmap, val left: Float, val right: Float)

private val figures = object : LruCache<String, Figure>(24 * 1024) {
    override fun sizeOf(key: String, value: Figure) = value.image.width * value.image.height * 4 / 1024
}

/**
 * El fondo queda en negro puro y los bordes se desvanecen: dibujada con el modo "aclarar",
 * lo negro desaparece sobre la tarjeta y solo se ve la figura.
 */
suspend fun loadFigure(context: Context, path: String): Figure? = figures.get(path) ?: withContext(Dispatchers.IO) {
    val source = decodeAsset(context, path)?.asAndroidBitmap() ?: return@withContext null
    val scale = 900f / maxOf(900, source.width)
    val w = (source.width * scale).toInt()
    val h = (source.height * scale).toInt()
    val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)

    // Blanco y negro, oscureciendo el fondo hasta dejarlo negro
    val matrix = ColorMatrix().apply { setSaturation(0f) }
    val k = 255f / 231f
    matrix.postConcat(ColorMatrix(floatArrayOf(
        k, 0f, 0f, 0f, -24f * k,
        0f, k, 0f, 0f, -24f * k,
        0f, 0f, k, 0f, -24f * k,
        0f, 0f, 0f, 1f, 0f,
    )))
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(matrix) }
    canvas.drawBitmap(source, null, android.graphics.Rect(0, 0, w, h), paint)

    val pixels = IntArray(w * h).also { output.getPixels(it, 0, w, 0, 0, w, h) }
    var first = w
    var last = 0
    for (x in 0 until w step 4) {
        var bright = 0
        for (y in 0 until h step 4) if (android.graphics.Color.green(pixels[y * w + x]) > 34) bright++
        if (bright >= 2) { first = minOf(first, x); last = maxOf(last, x + 4) }
    }
    if (first >= last) { first = 0; last = w }

    val edge = minOf(w, h) * 0.07f
    fun fade(x0: Float, y0: Float, x1: Float, y1: Float, left: Float, top: Float, right: Float, bottom: Float) {
        val shade = Paint().apply {
            shader = LinearGradient(x0, y0, x1, y1, android.graphics.Color.BLACK, 0, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(left, top, right, bottom, shade)
    }
    fade(0f, 0f, edge, 0f, 0f, 0f, edge, h.toFloat())
    fade(w.toFloat(), 0f, w - edge, 0f, w - edge, 0f, w.toFloat(), h.toFloat())
    fade(0f, 0f, 0f, edge, 0f, 0f, w.toFloat(), edge)
    fade(0f, h.toFloat(), 0f, h - edge, 0f, h - edge, w.toFloat(), h.toFloat())

    Figure(output.asImageBitmap(), first / w.toFloat(), minOf(last, w) / w.toFloat())
        .also { figures.put(path, it) }
}
