package com.serkodesign.tepera.gates

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.View
import kotlin.math.ceil
import kotlin.math.max

/**
 * Таймер короткого відкриття (Figma «EdgeTimer», 1506:160): чорний виступ на правому краю. Перші [INTRO_MILLIS] і останні
 * [ENDING_MILLIS] розгорнутий, із цифрами знизу вгору; решту часу — вузька смужка з крапками (одна крапка = 15 с).
 * Завжди темний, бо лежить на чужому застосунку. Дотиків не перехоплює (прапорець вікна задає контролер).
 */
internal class EdgeTimerView(context: Context, look: SoftExitStyle, private val deadlineMillis: Long) : View(context) {

    private val density = resources.displayMetrics.density
    private val shownAt = SystemClock.uptimeMillis()
    private var expanded = 1f
    private var target = 1f
    private var animFrom = 1f
    private var animStart = 0L

    private val shape = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.edgeSurface }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; strokeWidth = 1f; color = look.edgeLine }
    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.edgeAccent }
    private val spent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.edgeSpent }
    private val digits = Paint(Paint.ANTI_ALIAS_FLAG)
    private val digitColor = look.edgeText
    private val digitOnAccent = look.edgeSurface

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private val tick = object : Runnable {
        override fun run() {
            step()
            invalidate()
            postDelayed(this, if (expanded != target) FRAME_MILLIS else TICK_MILLIS)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(tick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    private fun remaining() = max(0L, deadlineMillis - System.currentTimeMillis())

    /** Кроки анімації рахуємо самі: аніматори на вікнах служби після сховування не просувались (див. SoftExitController). */
    private fun step() {
        val now = SystemClock.uptimeMillis()
        val want = if (now - shownAt < INTRO_MILLIS || remaining() <= ENDING_MILLIS) 1f else 0f
        if (want != target) {
            target = want
            animFrom = expanded
            animStart = now
        }
        if (expanded == target) return
        val f = if (ValueAnimator.areAnimatorsEnabled()) ((now - animStart).toFloat() / MORPH_MILLIS).coerceIn(0f, 1f) else 1f
        val eased = f * f * (3 - 2 * f)
        expanded = if (f >= 1f) target else animFrom + (target - animFrom) * eased
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.scale(density, density)
        val viewW = width / density
        val e = expanded
        val w = lerp(QUIET_WIDTH, FULL_WIDTH, e)
        val shoulder = lerp(20f, 34f, e)
        val inner = lerp(2f, 6f, e)
        val h = lerp(QUIET_HEIGHT, FULL_HEIGHT, e)
        val left = viewW - w
        val top = (height / density - h) / 2
        val bottom = top + h

        shape.rewind()
        shape.moveTo(viewW, top)
        shape.cubicTo(viewW, top + shoulder * .55f, left, top + shoulder * .45f, left, top + shoulder)
        shape.lineTo(left, bottom - shoulder)
        shape.cubicTo(left, bottom - shoulder * .45f, viewW, bottom - shoulder * .55f, viewW, bottom)
        canvas.drawPath(shape, line)
        canvas.drawPath(shape, fill)

        val cx = left + w / 2 + 1f
        val leftMillis = remaining()
        val lit = ceil(leftMillis / DOT_MILLIS.toDouble()).toInt().coerceIn(0, DOTS)
        for (i in 0 until DOTS) {
            val y = top + shoulder + inner + DOT_RADIUS + i * DOT_PITCH
            canvas.drawCircle(cx, y, DOT_RADIUS, if (i < DOTS - lit) spent else accent)
        }

        val alpha = ((e - .6f) / .4f).coerceIn(0f, 1f)
        if (alpha > 0f) drawTime(canvas, cx, bottom - shoulder - inner - PIXEL_RADIUS, leftMillis, alpha)
        canvas.restore()
    }

    /** Точкові цифри, повернені знизу вгору: колонка символу йде вгору, рядок — до краю екрана. */
    private fun drawTime(canvas: Canvas, cx: Float, baseY: Float, leftMillis: Long, alpha: Float) {
        val seconds = ceil(leftMillis / 1000.0).toInt()
        val text = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
        val columns = text.sumOf { glyph(it)[0].length + 1 } - 1
        val length = (columns - 1) * PIXEL_PITCH + 2 * PIXEL_RADIUS
        val ending = leftMillis <= ENDING_MILLIS
        val a = (alpha * 255).toInt()
        if (ending) {
            accent.alpha = a
            canvas.drawRoundRect(cx - 12f, baseY + PIXEL_RADIUS - length - 7f, cx + 12f, baseY + PIXEL_RADIUS + 7f, 12f, 12f, accent)
            accent.alpha = 255
        }
        digits.color = if (ending) digitOnAccent else digitColor
        digits.alpha = a
        var column = 0
        for (ch in text) {
            val rows = glyph(ch)
            for (c in rows[0].indices) for (r in rows.indices) if (rows[r][c] == '1') {
                canvas.drawCircle(cx + (r - 3) * PIXEL_PITCH, baseY - (column + c) * PIXEL_PITCH, PIXEL_RADIUS, digits)
            }
            column += rows[0].length + 1
        }
    }

    private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

    companion object {
        const val VIEW_WIDTH_DP = 35
        const val VIEW_HEIGHT_DP = 183
        const val ENDING_MILLIS = 20_000L
        private const val INTRO_MILLIS = 4_000L
        private const val MORPH_MILLIS = 300L
        private const val FRAME_MILLIS = 16L
        private const val TICK_MILLIS = 250L
        private const val DOT_MILLIS = 15_000L
        private const val DOTS = 8
        private const val DOT_PITCH = 6f
        private const val DOT_RADIUS = 1.6f
        private const val PIXEL_PITCH = 2.3f
        private const val PIXEL_RADIUS = .95f
        private const val FULL_WIDTH = 34f
        private const val QUIET_WIDTH = 13f
        private const val FULL_HEIGHT = 181f
        private const val QUIET_HEIGHT = 89f

        private val GLYPHS = listOf(
            listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
            listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
            listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
            listOf("01110", "10001", "00001", "00110", "00001", "10001", "01110"),
            listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
            listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
            listOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
            listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
            listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
            listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100")
        )
        private val COLON = listOf("0", "0", "1", "0", "1", "0", "0")

        private fun glyph(ch: Char) = if (ch == ':') COLON else GLYPHS[ch - '0']
    }
}
