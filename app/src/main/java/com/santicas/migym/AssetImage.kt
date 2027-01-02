package com.santicas.migym

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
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

fun decodeAsset(context: Context, path: String): ImageBitmap? = decode(context, path, 1)

@Composable
fun AssetImage(path: String, description: String?, modifier: Modifier = Modifier, sample: Int = 1, fit: Boolean = false) {
    val context = LocalContext.current
    val key = "$path@$sample"
    val bitmap by produceState(cache.get(key), key) {
        value = cache.get(key) ?: withContext(Dispatchers.IO) { decode(context, path, sample) }
    }
    Box(modifier) { bitmap?.let { Image(it, description, Modifier.matchParentSize(), contentScale = if (fit) ContentScale.Fit else ContentScale.Crop, colorFilter = gray) } }
}
