package com.serkodesign.tepera.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import com.serkodesign.tepera.ui.home.DayStructure

/**
 * Растрові малюнки інформаційних віджетів. RemoteViews не має Canvas/Brush, а Glance-контейнери обмежені за кількістю
 * дітей (див. коментар до [renderDailyGridBitmap] у TeperaWidget.kt), тож кільце, смуга структури доби й орб малюються
 * одним Bitmap. Розмір — у пікселях точно під місце в макеті, щоб Image не масштабував (без розмиття).
 */

/**
 * Кільце як Material 3 CircularProgressIndicator: дуга [fraction] від 12 години за годинниковою стрілкою й доріжка
 * лише на решті кола, обидві із заокругленими кінцями та проміжком між ними (макет — 6dp на 48dp, проміжок 2dp).
 * Кути дуг скорочені на половину товщини з кожного боку — округлий кінець виступає саме на цю довжину, тож видима
 * довжина дуги й проміжок лишаються точними.
 */
internal fun renderRing(sizePx: Int, fraction: Float, trackArgb: Int, fillArgb: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx.coerceAtLeast(1), sizePx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val stroke = sizePx * 6f / 48f
    val inset = stroke / 2
    val oval = RectF(inset, inset, sizePx - inset, sizePx - inset)
    val radius = (sizePx - stroke) / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    fun deg(length: Float) = Math.toDegrees((length / radius).toDouble()).toFloat()
    val capDeg = deg(stroke / 2)
    val gapDeg = deg(sizePx * 2f / 48f)
    val f = fraction.coerceIn(0f, 1f)

    if (f <= 0f) {
        paint.color = trackArgb
        canvas.drawArc(oval, 0f, 360f, false, paint)
        return bitmap
    }
    if (f >= 1f) {
        paint.color = fillArgb
        canvas.drawArc(oval, 0f, 360f, false, paint)
        return bitmap
    }
    val fillSpan = f * 360f
    val trackStart = fillSpan + gapDeg
    val trackSpan = 360f - gapDeg - trackStart
    if (trackSpan > 2 * capDeg) {
        paint.color = trackArgb
        canvas.drawArc(oval, -90f + trackStart + capDeg, trackSpan - 2 * capDeg, false, paint)
    }
    paint.color = fillArgb
    // Ненульовий Online не зникає: мінімум — крапка (коло діаметром у товщину).
    canvas.drawArc(oval, -90f + capDeg, (fillSpan - 2 * capDeg).coerceAtLeast(0.01f), false, paint)
    return bitmap
}

/**
 * Смуга структури доби (той самий принцип, що на Home, [DayStructure]): пропорційні сегменти з проміжком 1dp між
 * ними, ще не прожитий час — кольором доріжки, тиха засічка орієнтиру без підпису (FR-3.10).
 */
internal fun renderStructureBar(
    widthPx: Int,
    heightPx: Int,
    structure: DayStructure,
    trackArgb: Int,
    tickArgb: Int,
    gapPx: Float
): Bitmap {
    val bitmap = Bitmap.createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val w = bitmap.width.toFloat()
    val h = bitmap.height.toFloat()
    canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w, h), h / 2, h / 2, Path.Direction.CW) })
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = trackArgb
    canvas.drawRect(0f, 0f, w, h, paint)
    structure.segments.forEach { segment ->
        // Заштрихований (ще не прожитий) відрізок лишається доріжкою — не малюємо поверх.
        if (segment.hatched) return@forEach
        paint.color = segment.color.toArgb()
        val left = segment.start * w
        val right = (segment.end * w - gapPx).coerceAtLeast(left + 1f)
        canvas.drawRect(left, 0f, right, h, paint)
    }
    structure.targetFraction?.let { fraction ->
        paint.color = tickArgb
        val x = fraction * w
        canvas.drawRect(x - 1f, 0f, x + 1f, h, paint)
    }
    return bitmap
}

/** Орб "без телефону" (як на Home): коло, вода до рівня [level] і хвиля на її поверхні. */
internal fun renderOrb(sizePx: Int, level: Float, bgArgb: Int, waterArgb: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx.coerceAtLeast(1), sizePx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val s = sizePx.toFloat()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = bgArgb
    canvas.drawCircle(s / 2, s / 2, s / 2, paint)
    if (level > 0f) {
        canvas.save()
        canvas.clipPath(Path().apply { addCircle(s / 2, s / 2, s / 2, Path.Direction.CW) })
        paint.color = waterArgb
        val top = s * (1f - level.coerceIn(0f, 1f))
        canvas.drawRect(0f, top, s, s, paint)
        // Хвиля на поверхні: еліпс, ширший за коло, центром на лінії води.
        val waveHalfHeight = s * 0.1f
        canvas.drawOval(RectF(-s * 0.15f, top - waveHalfHeight, s * 1.15f, top + waveHalfHeight), paint)
        canvas.restore()
    }
    return bitmap
}

/**
 * Дві смуги одного масштабу для віджета «Цей тиждень»: верхня — тиждень спостереження ([baseline]), нижня — останні 7 діб
 * ([current]); частки 0..1 від спільного максимуму. Без підписів і без кольору-оцінки: лише довжина.
 */
internal fun renderWeekBars(widthPx: Int, heightPx: Int, baseline: Float, current: Float, trackArgb: Int, baseArgb: Int, curArgb: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val w = bitmap.width.toFloat()
    val h = bitmap.height.toFloat()
    val gap = h * 0.25f
    val barH = (h - gap) / 2
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    listOf(baseline to baseArgb, current to curArgb).forEachIndexed { index, (fraction, color) ->
        val top = index * (barH + gap)
        paint.color = trackArgb
        canvas.drawRoundRect(RectF(0f, top, w, top + barH), barH / 2, barH / 2, paint)
        paint.color = color
        // Мінімум — кружечок, щоб ненульовий час не зник зовсім.
        val right = (w * fraction.coerceIn(0f, 1f)).coerceAtLeast(barH)
        canvas.drawRoundRect(RectF(0f, top, right, top + barH), barH / 2, barH / 2, paint)
    }
    return bitmap
}
