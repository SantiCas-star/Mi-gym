package com.santicas.migym.widget

import android.content.Context
import android.graphics.*
import androidx.compose.ui.graphics.asAndroidPath
import com.santicas.migym.R
import com.santicas.migym.bodyMuscles
import com.santicas.migym.loadBody
import kotlin.math.min

private const val BLACK = 0xFF0E0E0E.toInt()
private const val WHITE = 0xFFF5F5F5.toInt()
private const val GREY = 0xFFA3A3A3.toInt()
private const val DARK_GREY = 0xFF5E5E5E.toInt()

/**
 * Los widgets se dibujan como imagen para que se vean igual al diseño (letra Manrope, figura, ilustración).
 * [w] y [h] son las medidas en unidades del diseño.
 */
private class Sheet(val context: Context, widthDp: Int, heightDp: Int, baseWidth: Float, background: Int) {
    private val scale = min(widthDp / baseWidth, heightDp / 170f)
    val w = widthDp / scale
    val h = heightDp / scale
    private val px = scale * min(context.resources.displayMetrics.density, 3f)
    val bitmap: Bitmap = Bitmap.createBitmap((w * px).toInt(), (h * px).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(px, px) }
    private val font = context.resources.getFont(R.font.manrope)

    init {
        canvas.drawRoundRect(0f, 0f, w, h, 30f, 30f, fill(background))
    }

    fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private fun textPaint(size: Float, weight: Int, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = font
        fontVariationSettings = "'wght' $weight"
        textSize = size
        this.color = color
    }

    /** Si no cabe en [max], reduce la letra y al final recorta con puntos. */
    fun text(
        value: String, x: Float, y: Float, size: Float, weight: Int, color: Int,
        max: Float = w, align: Paint.Align = Paint.Align.LEFT,
    ) {
        val paint = textPaint(size, weight, color)
        paint.textAlign = align
        while (paint.measureText(value) > max && paint.textSize > size * 0.7f) paint.textSize -= 0.5f
        var shown = value
        while (paint.measureText(shown) > max && shown.length > 1) shown = shown.dropLast(2).trimEnd() + "…"
        canvas.drawText(shown, x, y, paint)
    }

    /** El nombre del día; si es largo pasa a dos líneas. Devuelve cuánto sube lo que va encima. */
    fun name(value: String, color: Int, baseline: Float): Float {
        val max = w - 28f
        val words = value.split(" ")
        if (words.size < 2 || width(value, 21f, 800) <= max) {
            text(value, 16f, baseline, 27f, 800, color, max)
            return 0f
        }
        var cut = words.size - 1
        while (cut > 1 && width(words.take(cut).joinToString(" "), 19f, 800) > max) cut--
        text(words.take(cut).joinToString(" "), 16f, baseline - 21f, 19f, 800, color, max)
        text(words.drop(cut).joinToString(" "), 16f, baseline, 19f, 800, color, max)
        return 13f
    }

    fun width(value: String, size: Float, weight: Int) = textPaint(size, weight, WHITE).measureText(value)

    fun stroke(color: Int, width: Float) = fill(color).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun play(cx: Float, cy: Float) {
        canvas.drawCircle(cx, cy, 20f, fill(WHITE))
        val triangle = Path().apply {
            moveTo(cx - 5f, cy - 8f)
            lineTo(cx + 8f, cy)
            lineTo(cx - 5f, cy + 8f)
            close()
        }
        canvas.drawPath(triangle, fill(BLACK))
        canvas.drawPath(triangle, stroke(BLACK, 2f))
    }

    fun check(x: Float, y: Float, size: Float, color: Int) {
        val path = Path().apply {
            moveTo(x - size, y)
            lineTo(x - size * 0.3f, y + size * 0.7f)
            lineTo(x + size, y - size * 0.6f)
        }
        canvas.drawPath(path, stroke(color, size * 0.4f))
    }

    /** Difumina hacia transparente una franja de la capa actual. */
    fun fade(rect: RectF, x0: Float, y0: Float, x1: Float, y1: Float) {
        val paint = Paint().apply {
            shader = LinearGradient(x0, y0, x1, y1, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        canvas.drawRect(rect, paint)
    }

    /**
     * Una mitad de la figura (0 frente, 1 espalda). [from] y [to] indican qué franja del alto se ve.
     * El dibujo se ensancha un poco, igual que en la app.
     */
    fun body(
        half: Int, dst: RectF, from: Float, to: Float, outline: Int,
        visible: Float = 1f, color: (List<String>?) -> Int,
    ) {
        val part = loadBody(context)[half]
        val shape = part.outline.asAndroidPath()
        val bounds = RectF().also { @Suppress("DEPRECATION") shape.computeBounds(it, true) }
        val top = bounds.top + bounds.height() * from
        val height = bounds.height() * (to - from)
        val sy = dst.height() / height
        val sx = min(sy * 1.147f, dst.width() / bounds.width())
        canvas.save()
        canvas.clipRect(dst)
        val halfWidth = bounds.width() * sx * visible / 2
        canvas.clipRect(dst.centerX() - halfWidth, dst.top, dst.centerX() + halfWidth, dst.bottom)
        canvas.translate(dst.centerX(), dst.top)
        canvas.scale(sx, sy)
        canvas.translate(-bounds.centerX(), -top)
        canvas.drawPath(shape, stroke(outline, 3f))
        part.parts.forEach { (slug, path) -> canvas.drawPath(path.asAndroidPath(), fill(color(bodyMuscles[slug]))) }
        canvas.restore()
    }
}

/** Torso (o piernas) con los músculos de hoy resaltados. */
private fun Sheet.torso(muscles: Map<String, Int>, inverted: Boolean) {
    val halves = loadBody(context)
    fun score(half: Int) = halves[half].parts.map { it.first }.distinct()
        .sumOf { slug -> bodyMuscles[slug]?.sumOf { muscles[it] ?: 0 } ?: 0 }
    val half = if (score(1) > score(0)) 1 else 0
    val lower = setOf("quads", "hamstrings", "glutes", "calves", "tibialis", "adductors")
    val legs = muscles.entries.sumOf { if (it.key in lower) it.value else -it.value } > 0
    val on = if (inverted) BLACK else WHITE
    val off = if (inverted) 0xFFD4D4D4.toInt() else 0xFF3A3A3A.toInt()
    val outline = if (inverted) 0xFFC4C4C4.toInt() else 0xFF4A4A4A.toInt()
    val dst = RectF(w - 108f, 0f, w + 22f, h - 66f)
    canvas.save()
    canvas.clipPath(Path().apply { addRoundRect(0f, 0f, w, h, 30f, 30f, Path.Direction.CW) })
    canvas.saveLayer(dst, null)
    body(half, dst, if (legs) 0.45f else 0f, if (legs) 0.95f else 0.52f, outline, if (legs) 0.44f else 1f) { names ->
        if (names != null && names.any { (muscles[it] ?: 0) > 0 }) on else off
    }
    fade(dst, 0f, dst.top + dst.height() * 0.6f, 0f, dst.bottom)
    canvas.restore()
    canvas.restore()
}

/** Ilustración en gris, recortada alrededor de la figura y fundida con el fondo. */
private fun Sheet.illustration(path: String): Boolean {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
    options.inSampleSize = 1
    while (options.outWidth / options.inSampleSize > 800) options.inSampleSize *= 2
    options.inJustDecodeBounds = false
    val image = context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) } ?: return false

    val row = IntArray(image.width)
    val crop = Rect(image.width, image.height, 0, 0)
    for (y in 0 until image.height step 3) {
        image.getPixels(row, 0, image.width, 0, y, image.width, 1)
        for (x in 0 until image.width step 3) {
            if (Color.green(row[x]) > 55) {
                crop.left = min(crop.left, x)
                crop.top = min(crop.top, y)
                crop.right = maxOf(crop.right, x)
                crop.bottom = maxOf(crop.bottom, y)
            }
        }
    }
    if (crop.width() <= 0 || crop.height() <= 0) crop.set(0, 0, image.width, image.height)
    crop.inset(-image.width / 40, -image.height / 40)
    crop.intersect(0, 0, image.width, image.height)

    val box = RectF(14f, 5f, w - 14f, h - 103f)
    val fit = min(box.width() / crop.width(), box.height() / crop.height())
    val dst = RectF(0f, 0f, crop.width() * fit, crop.height() * fit)
    dst.offset(box.centerX() - dst.width() / 2, box.top)
    // Blanco y negro, con el fondo de la ilustración (7) igualado al del widget (14)
    val gray = ColorMatrix().apply { setSaturation(0f) }
    gray.postConcat(ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, 7f, 0f, 1f, 0f, 0f, 7f, 0f, 0f, 1f, 0f, 7f, 0f, 0f, 0f, 1f, 0f)))
    canvas.saveLayer(dst, null)
    canvas.drawBitmap(image, crop, dst, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(gray) })
    val edge = 9f
    fade(dst, dst.left + edge, 0f, dst.left, 0f)
    fade(dst, dst.right - edge, 0f, dst.right, 0f)
    fade(dst, 0f, dst.top + edge, 0f, dst.top)
    fade(dst, 0f, dst.bottom - edge, 0f, dst.bottom)
    canvas.restore()
    return true
}

/** Widget 2×2 antes de entrenar: dos imágenes que van rotando (ilustración y músculo). */
fun drawToday(
    context: Context, widthDp: Int, heightDp: Int, name: String, detail: String,
    image: String?, muscles: Map<String, Int>,
): List<Bitmap> {
    fun page(art: Sheet.() -> Boolean): Bitmap? {
        val s = Sheet(context, widthDp, heightDp, 170f, BLACK)
        if (!s.art()) return null
        val lift = s.name(name, WHITE, s.h - 61f)
        s.text("Hoy toca", 16f, s.h - 90f - lift, 16f, 700, GREY)
        s.text(detail, 16f, s.h - 20f, 11f, 500, GREY, s.w - 80f)
        s.play(s.w - 36f, s.h - 32f)
        return s.bitmap
    }
    return listOfNotNull(
        image?.let { path -> page { illustration(path) } },
        page { torso(muscles, false); true },
    )
}

/** Widget 2×2 en blanco cuando ya se terminó. */
fun drawDone(
    context: Context, widthDp: Int, heightDp: Int, name: String, sets: String, tomorrow: String,
    muscles: Map<String, Int>,
): Bitmap {
    val s = Sheet(context, widthDp, heightDp, 170f, WHITE)
    s.torso(muscles, true)
    val lift = s.name(name, BLACK, s.h - 61f)
    s.text("Hoy terminaste", 16f, s.h - 90f - lift, 16f, 700, DARK_GREY, s.w - 28f)
    s.text(sets, 16f, s.h - 32f, 11f, 600, DARK_GREY, s.w - 76f)
    s.text(tomorrow, 16f, s.h - 18f, 11f, 600, DARK_GREY, s.w - 76f)
    s.canvas.drawCircle(s.w - 36f, s.h - 32f, 20f, s.fill(BLACK))
    s.check(s.w - 36f, s.h - 32f, 8f, WHITE)
    return s.bitmap
}

/** Widget 2×2 sin nada pendiente (descanso o rutina vacía). */
fun drawRest(context: Context, widthDp: Int, heightDp: Int, top: String, title: String, detail: String): Bitmap {
    val s = Sheet(context, widthDp, heightDp, 170f, BLACK)
    s.text(top, 16f, s.h - 90f, 16f, 700, GREY, s.w - 28f)
    s.text(title, 16f, s.h - 61f, 27f, 800, WHITE, s.w - 28f)
    s.text(detail, 16f, s.h - 20f, 11f, 500, GREY, s.w - 28f)
    return s.bitmap
}

/** Widget 2×4: la semana arriba y lo de hoy abajo. */
fun drawWeek(
    context: Context, widthDp: Int, heightDp: Int, week: List<Boolean>, today: Int, progress: String,
    title: String, detail: String, button: Boolean, finished: Boolean,
): Bitmap {
    val s = Sheet(context, widthDp, heightDp, 340f, BLACK)
    s.text("Esta semana", 20f, 30f, 12f, 500, GREY)
    s.text(progress, s.w - 20f, 30f, 12f, 500, GREY, align = Paint.Align.RIGHT)

    val cell = (s.w - 40f - 36f) / 7f
    val middle = (36f + (s.h - 66f)) / 2f
    listOf("L", "M", "M", "J", "V", "S", "D").forEachIndexed { i, letter ->
        val left = 20f + i * (cell + 6f)
        val rect = RectF(left, middle - 18f, left + cell, middle + 18f)
        if (week[i]) s.canvas.drawRoundRect(rect, 18f, 18f, s.fill(WHITE))
        else s.canvas.drawRoundRect(rect, 18f, 18f, s.fill(0xFF222222.toInt()))
        if (i == today && !week[i]) {
            rect.inset(1f, 1f)
            s.canvas.drawRoundRect(rect, 17f, 17f, s.stroke(WHITE, 2f))
        }
        if (i == today && finished) s.check(rect.centerX(), middle, 7f, BLACK)
        else {
            val color = if (week[i]) BLACK else if (i == today) WHITE else GREY
            s.text(letter, rect.centerX(), middle + 4.5f, 12f, 800, color, align = Paint.Align.CENTER)
        }
    }

    val pill = if (button) s.width("Empezar", 13f, 800) + 36f else 0f
    val room = s.w - 40f - pill - if (button) 10f else 0f
    s.text(title, 20f, s.h - 36f, 20f, 800, WHITE, room)
    s.text(detail, 20f, s.h - 19f, 12f, 500, GREY, room)
    if (button) {
        val rect = RectF(s.w - 20f - pill, s.h - 57f, s.w - 20f, s.h - 19f)
        s.canvas.drawRoundRect(rect, 19f, 19f, s.fill(WHITE))
        s.text("Empezar", rect.centerX(), rect.centerY() + 4.5f, 13f, 800, BLACK, align = Paint.Align.CENTER)
    }
    return s.bitmap
}

/** Widget 2×2 con el cuerpo de frente y espalda según lo entrenado en 7 días. */
fun drawMuscles(context: Context, widthDp: Int, heightDp: Int, level: Map<String, Int>): Bitmap {
    val s = Sheet(context, widthDp, heightDp, 170f, BLACK)
    val scale = longArrayOf(0xFF303030, 0xFF6E6E6E, 0xFF979797, 0xFFC2C2C2, 0xFFF5F5F5)
    val width = min(s.w - 14f, (s.h - 24f) * 344f / 300f)
    val height = width * 300f / 344f
    val left = (s.w - width) / 2
    val top = (s.h - height) / 2
    for (half in 0..1) {
        val dst = RectF(left + half * width / 2, top, left + (half + 1) * width / 2, top + height)
        s.body(half, dst, 0f, 1f, 0xFF4A4A4A.toInt()) { names ->
            if (names == null) 0xFF303030.toInt() else scale[names.maxOf { level[it] ?: 0 }].toInt()
        }
    }
    return s.bitmap
}
