package com.santicas.migym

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
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val cache = LruCache<String, ImageBitmap>(60)

@Composable
fun AssetImage(path: String, description: String?, modifier: Modifier = Modifier, sample: Int = 1) {
    val context = LocalContext.current
    val key = "$path@$sample"
    val bitmap by produceState(cache.get(key), key) {
        value = cache.get(key) ?: withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
                ?.asImageBitmap()?.also { cache.put(key, it) }
        }
    }
    Box(modifier) { bitmap?.let { Image(it, description, Modifier.matchParentSize()) } }
}
