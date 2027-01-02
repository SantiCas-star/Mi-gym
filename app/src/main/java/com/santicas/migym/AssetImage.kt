package com.santicas.migym

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Límite por memoria (32 MB), no por número de imágenes
private val cache = object : LruCache<String, ImageBitmap>(32 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024
}

// Ilustraciones en blanco y negro
private val gray = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

private fun decode(context: Context, path: String, sample: Int): ImageBitmap? {
    val key = "$path@$sample"
    cache.get(key)?.let { return it }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
        ?.asImageBitmap()?.also {
            it.prepareToDraw()
            cache.put(key, it)
        }
}

suspend fun preload(context: Context, paths: List<String>) =
    withContext(Dispatchers.IO) { paths.forEach { decode(context, it, 1) } }

/** Franja horizontal que ocupa la figura (0 a 1); el resto de la ilustración es fondo oscuro. */
suspend fun figureSpan(context: Context, path: String): Pair<Float, Float> = withContext(Dispatchers.IO) {
    val whole = 0f to 1f
    val image = decode(context, path, 1)?.asAndroidBitmap() ?: return@withContext whole
    val width = 96
    val height = maxOf(1, width * image.height / image.width)
    val small = Bitmap.createScaledBitmap(image, width, height, true)
    val pixels = IntArray(width * height).also { small.getPixels(it, 0, width, 0, 0, width, height) }
    val columns = (0 until width).filter { x ->
        (0 until height).count { y -> android.graphics.Color.green(pixels[y * width + x]) > 55 } >= 2
    }
    if (columns.isEmpty()) whole else columns.first() / width.toFloat() to (columns.last() + 1) / width.toFloat()
}

@Composable
fun AssetImage(path: String, description: String?, modifier: Modifier = Modifier, sample: Int = 1, fit: Boolean = false) {
    val context = LocalContext.current
    val key = "$path@$sample"
    val bitmap by produceState(cache.get(key), key) {
        value = cache.get(key) ?: withContext(Dispatchers.IO) { decode(context, path, sample) }
    }
    Box(modifier) { bitmap?.let { Image(it, description, Modifier.matchParentSize(), contentScale = if (fit) ContentScale.Fit else ContentScale.Crop, colorFilter = gray) } }
}
