package com.serkodesign.tepera.gates

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import kotlin.math.ceil
import kotlin.math.max

/**
 * Тост після виходу зі стрічки: чорна плаваюча плашка, кольори й точкові цифри — як у таймера ([EdgeTimerView]). Ліворуч час
 * у стрічці в зеленій капсулі, праворуч [title] і [subtitle]. Вигляд однаковий для вчасного й пізнішого виходу: кольором не
 * оцінюємо. Радіус плашки = радіус капсули + відступ.
 */
internal class ExitToastView(
    context: Context,
    look: SoftExitStyle,
    private val time: String,
    title: String,
    subtitle: String
) : View(context) {

    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.edgeSurface }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; strokeWidth = 1f; color = look.edgeLine }
    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.edgeAccent }
    private val digits = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.edgeSurface }

    private val capsuleWidth = DotDigits.length(time) + 2 * CAPSULE_PADDING
    private val titleLayout: StaticLayout
    private val subtitleLayout: StaticLayout
    private val textWidth: Float

    init {
        // Розширена темна тема Android 10+ могла б висвітлити чорне: кольори тут уже остаточні.
        if (android.os.Build.VERSION.SDK_INT >= 29) isForceDarkAllowed = false
        contentDescription = "$title. $time. $subtitle"
        val fixed = INSET + capsuleWidth + GAP + END + 2 * SCREEN_MARGIN
        val room = (resources.displayMetrics.widthPixels / density - fixed).coerceAtLeast(MIN_TEXT)
        titleLayout = layout(title, look.edgeTextPaint(14f, 500, look.edgeText), room)
        subtitleLayout = layout(subtitle, look.edgeTextPaint(12f, 400, look.edgeTextSecondary), room)
        textWidth = max(widest(titleLayout), widest(subtitleLayout)) / density
        if (ValueAnimator.areAnimatorsEnabled()) {
            alpha = 0f
            animate().alpha(1f).setDuration(FADE_MILLIS).start()
        }
    }

    private fun layout(text: String, paint: TextPaint, roomDp: Float): StaticLayout {
        val width = ceil(minOf(roomDp * density, Layout.getDesiredWidth(text, paint) + 1f)).toInt()
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setIncludePad(false).build()
    }

    private fun widest(l: StaticLayout) = (0 until l.lineCount).maxOf { l.getLineWidth(it) }

    private val textHeight get() = titleLayout.height + subtitleLayout.height + 2 * density

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = max((CAPSULE_HEIGHT + 2 * INSET) * density, textHeight + 2 * TEXT_INSET * density)
        setMeasuredDimension(ceil((INSET + capsuleWidth + GAP + textWidth + END) * density).toInt(), ceil(h).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.scale(density, density)
        val w = width / density
        val h = height / density
        val radius = CAPSULE_HEIGHT / 2 + INSET
        canvas.drawRoundRect(.5f, .5f, w - .5f, h - .5f, radius, radius, fill)
        canvas.drawRoundRect(.5f, .5f, w - .5f, h - .5f, radius, radius, line)

        val top = (h - CAPSULE_HEIGHT) / 2
        canvas.drawRoundRect(INSET, top, INSET + capsuleWidth, top + CAPSULE_HEIGHT, CAPSULE_HEIGHT / 2, CAPSULE_HEIGHT / 2, accent)
        val x0 = INSET + CAPSULE_PADDING + DotDigits.RADIUS
        val y0 = h / 2 - (DotDigits.ROWS - 1) / 2f * DotDigits.PITCH
        DotDigits.draw(canvas, digits, time, { c, _ -> x0 + c * DotDigits.PITCH }, { _, r -> y0 + r * DotDigits.PITCH })
        canvas.restore()

        canvas.save()
        canvas.translate((INSET + capsuleWidth + GAP) * density, (height - textHeight) / 2)
        titleLayout.draw(canvas)
        canvas.translate(0f, titleLayout.height + 2 * density)
        subtitleLayout.draw(canvas)
        canvas.restore()
    }

    companion object {
        /** Від верху екрана: там, де тост стояв і раніше. */
        const val TOP_DP = 470
        private const val INSET = 12f
        private const val TEXT_INSET = 8f
        private const val GAP = 12f
        private const val END = 20f
        private const val SCREEN_MARGIN = 16f
        private const val MIN_TEXT = 96f
        private const val CAPSULE_HEIGHT = 28f
        private const val CAPSULE_PADDING = 10f
        private const val FADE_MILLIS = 180L
    }
}
