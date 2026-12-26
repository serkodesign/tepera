package com.serkodesign.tepera.gates

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import kotlin.math.ceil
import kotlin.math.max

/**
 * Тост після виходу зі стрічки: чорний виступ із нижнього краю, у стилі таймера ([EdgeTimerView]). Ліворуч час у стрічці
 * точковими цифрами, праворуч [title] і [subtitle]. Вигляд однаковий для вчасного й пізнішого виходу: кольором не оцінюємо.
 * [bottomInset] — висота навігаційної смуги в пікселях: вміст стоїть над нею.
 */
internal class EdgeToastView(
    context: Context,
    look: SoftExitStyle,
    private val time: String,
    title: String,
    subtitle: String,
    private val bottomInset: Int,
    private val visibleMillis: Long
) : View(context) {

    private val density = resources.displayMetrics.density
    private val shownAt = SystemClock.uptimeMillis()
    private val shape = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.edgeSurface }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; strokeWidth = 1f; color = look.edgeLine }
    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.edgeAccent }
    private val digits = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.edgeSurface }

    private val pillWidth = DotDigits.length(time) + 2 * PILL_PADDING
    private val titleLayout: StaticLayout
    private val subtitleLayout: StaticLayout
    private val textWidth: Float

    init {
        contentDescription = "$title. $time. $subtitle"
        val fixed = 2 * SHOULDER + 2 * SIDE + pillWidth + GAP
        val room = (resources.displayMetrics.widthPixels / density - fixed).coerceAtLeast(MIN_TEXT)
        titleLayout = layout(title, look.edgeTextPaint(14f, 500, look.edgeText), room)
        subtitleLayout = layout(subtitle, look.edgeTextPaint(12f, 400, look.edgeTextSecondary), room)
        textWidth = max(widest(titleLayout), widest(subtitleLayout)) / density
    }

    private fun layout(text: String, paint: TextPaint, roomDp: Float): StaticLayout {
        val width = ceil(minOf(roomDp * density, Layout.getDesiredWidth(text, paint) + 1f)).toInt()
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setIncludePad(false).build()
    }

    private fun widest(l: StaticLayout) = (0 until l.lineCount).maxOf { l.getLineWidth(it) }

    private val textHeight get() = titleLayout.height + subtitleLayout.height + 2 * density
    private val bodyHeight get() = max(BODY_HEIGHT * density, textHeight + 24 * density)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = (2 * SHOULDER + 2 * SIDE + pillWidth + GAP + textWidth) * density
        setMeasuredDimension(ceil(w).toInt(), ceil(bodyHeight).toInt() + bottomInset)
    }

    private val frame = object : Runnable {
        override fun run() {
            invalidate()
            val age = SystemClock.uptimeMillis() - shownAt
            // Поки стоїть на місці — не перемальовуємо.
            val leaveAt = visibleMillis - SLIDE_MILLIS
            postDelayed(this, if (age in SLIDE_MILLIS until leaveAt) leaveAt - age else FRAME_MILLIS)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(frame)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(frame)
        super.onDetachedFromWindow()
    }

    /** 1 — схований за краєм, 0 — на місці. */
    private fun hidden(): Float {
        if (!ValueAnimator.areAnimatorsEnabled()) return 0f
        val age = SystemClock.uptimeMillis() - shownAt
        val f = minOf(age, visibleMillis - age).toFloat() / SLIDE_MILLIS
        val c = f.coerceIn(0f, 1f)
        return 1f - c * c * (3 - 2 * c)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.translate(0f, height * hidden())
        canvas.save()
        canvas.scale(density, density)
        val w = width / density
        val h = height / density
        val s = SHOULDER
        shape.rewind()
        shape.moveTo(0f, h)
        shape.cubicTo(s * .55f, h, s * .45f, .5f, s, .5f)
        shape.lineTo(w - s, .5f)
        shape.cubicTo(w - s * .45f, .5f, w - s * .55f, h, w, h)
        canvas.drawPath(shape, line)
        canvas.drawPath(shape, fill)

        val cy = bodyHeight / density / 2
        val pillLeft = s + SIDE
        canvas.drawRoundRect(pillLeft, cy - PILL_HEIGHT / 2, pillLeft + pillWidth, cy + PILL_HEIGHT / 2, PILL_HEIGHT / 2, PILL_HEIGHT / 2, accent)
        val x0 = pillLeft + PILL_PADDING + DotDigits.RADIUS
        val y0 = cy - (DotDigits.ROWS - 1) / 2f * DotDigits.PITCH
        DotDigits.draw(canvas, digits, time, { c, _ -> x0 + c * DotDigits.PITCH }, { _, r -> y0 + r * DotDigits.PITCH })
        canvas.restore()

        canvas.translate((pillLeft + pillWidth + GAP) * density, (bodyHeight - textHeight) / 2)
        titleLayout.draw(canvas)
        canvas.translate(0f, titleLayout.height + 2 * density)
        subtitleLayout.draw(canvas)
        canvas.restore()
    }

    companion object {
        private const val SHOULDER = 34f
        private const val SIDE = 6f
        private const val GAP = 12f
        private const val MIN_TEXT = 96f
        private const val BODY_HEIGHT = 60f
        private const val PILL_HEIGHT = 28f
        private const val PILL_PADDING = 10f
        private const val SLIDE_MILLIS = 280L
        private const val FRAME_MILLIS = 16L

        /** Висота навігаційної смуги: вікно служби лежить до самого краю екрана, а вміст має бути над нею. */
        fun bottomInset(context: Context): Int {
            val id = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
            return if (id > 0) context.resources.getDimensionPixelSize(id) else 0
        }
    }
}
