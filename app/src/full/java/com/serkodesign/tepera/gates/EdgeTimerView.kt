package com.serkodesign.tepera.gates

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.View
import com.serkodesign.tepera.domain.risk.EdgeTimerMotion
import com.serkodesign.tepera.domain.risk.EdgeTimerRules
import kotlin.math.max
import kotlin.math.min

/**
 * Таймер короткого відкриття (Figma «EdgeTimer», 1506:160): чорний виступ на правому краю. Перші 4 і останні
 * 20 секунд розгорнутий, із цифрами знизу вгору; решту часу — вузька смужка з крапками (одна крапка = 15 с).
 * З'являється з самого краю: випин росте вглиб і витягується вздовж ([EdgeTimerMotion]).
 * Завжди темний, бо лежить на чужому застосунку. Дотиків не перехоплює (прапорець вікна задає контролер).
 */
internal class EdgeTimerView(context: Context, look: SoftExitStyle, private val deadlineMillis: Long) : View(context) {

    private val density = resources.displayMetrics.density
    private val shownAt = SystemClock.uptimeMillis()
    /** Скільки триває поява; рахуємо від першого кадру вікна, а не від створення. */
    private var bornMillis = -EdgeTimerMotion.DELAY_MILLIS
    private var firstFrameAt = 0L
    private var expanded = 1f
    private var target = 1f
    private var animFrom = 1f
    private var animStart = 0L
    /** Виїзд за правий край: 0 — на місці, 1 — сховано. */
    private var slid = 0f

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
            postDelayed(this, if (expanded != target || !EdgeTimerMotion.isDone(bornMillis)) FRAME_MILLIS else TICK_MILLIS)
        }
    }

    init {
        // Розширена темна тема Android 10+ могла б висвітлити чорне: кольори тут уже остаточні.
        if (android.os.Build.VERSION.SDK_INT >= 29) isForceDarkAllowed = false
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
        if (firstFrameAt == 0L) firstFrameAt = now
        bornMillis = if (ValueAnimator.areAnimatorsEnabled()) now - firstFrameAt - EdgeTimerMotion.DELAY_MILLIS else EdgeTimerMotion.DURATION_MILLIS
        val want = if (EdgeTimerRules.isExpanded(now - shownAt, remaining())) 1f else 0f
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

    /** Час минув: таймер ховається вбік, за край екрана, і лише тоді [onDone] прибирає вікно. */
    fun slideOut(onDone: () -> Unit) {
        if (!isAttachedToWindow || !ValueAnimator.areAnimatorsEnabled()) return onDone()
        removeCallbacks(tick)
        val start = SystemClock.uptimeMillis()
        val frame = object : Runnable {
            override fun run() {
                val f = ((SystemClock.uptimeMillis() - start).toFloat() / SLIDE_MILLIS).coerceIn(0f, 1f)
                slid = f * f
                invalidate()
                if (f < 1f) postDelayed(this, FRAME_MILLIS) else onDone()
            }
        }
        post(frame)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val deep = EdgeTimerMotion.width(bornMillis)
        if (deep <= 0f) return
        val long = EdgeTimerMotion.length(bornMillis)
        val content = EdgeTimerMotion.content(bornMillis)
        canvas.save()
        canvas.scale(density, density)
        val viewW = width / density
        canvas.translate(viewW * slid, 0f)
        val e = expanded
        val w = lerp(QUIET_WIDTH, FULL_WIDTH, e) * deep
        val inner = lerp(2f, 6f, e)
        val h = lerp(BULGE_HEIGHT, lerp(QUIET_HEIGHT, FULL_HEIGHT, e), long)
        // Спершу форма — самі «плечі» (округлий випин), пряма ділянка між ними з'являється, коли вона витягується.
        val shoulder = min(h / 2, lerp(h / 2, lerp(20f, 34f, e), long))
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
        val lit = EdgeTimerRules.litDots(leftMillis)
        if (content > 0f) for (i in 0 until DOTS) {
            val y = top + shoulder + inner + DOT_RADIUS + i * DOT_PITCH
            val paint = if (i < DOTS - lit) spent else accent
            val full = paint.alpha
            paint.alpha = (full * content).toInt()
            canvas.drawCircle(cx, y, DOT_RADIUS, paint)
            paint.alpha = full
        }

        val alpha = ((e - .6f) / .4f).coerceIn(0f, 1f) * content
        if (alpha > 0f) drawTime(canvas, cx, bottom - shoulder - inner - DotDigits.RADIUS, leftMillis, alpha)
        canvas.restore()
    }

    /** Точкові цифри, повернені знизу вгору: колонка символу йде вгору, рядок — до краю екрана. */
    private fun drawTime(canvas: Canvas, cx: Float, baseY: Float, leftMillis: Long, alpha: Float) {
        val text = EdgeTimerRules.label(leftMillis)
        val length = DotDigits.length(text)
        val ending = EdgeTimerRules.isEnding(leftMillis)
        val a = (alpha * 255).toInt()
        if (ending) {
            accent.alpha = a
            canvas.drawRoundRect(cx - 12f, baseY + DotDigits.RADIUS - length - 7f, cx + 12f, baseY + DotDigits.RADIUS + 7f, 12f, 12f, accent)
            accent.alpha = 255
        }
        digits.color = if (ending) digitOnAccent else digitColor
        digits.alpha = a
        DotDigits.draw(canvas, digits, text, { _, r -> cx + (r - 3) * DotDigits.PITCH }, { c, _ -> baseY - c * DotDigits.PITCH })
    }

    private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

    companion object {
        /** Ширша за повну форму (34): пружина на мить виходить на 4% далі. */
        const val VIEW_WIDTH_DP = 37
        const val VIEW_HEIGHT_DP = 183
        private const val MORPH_MILLIS = 300L
        private const val SLIDE_MILLIS = 250L
        private const val FRAME_MILLIS = 16L
        private const val TICK_MILLIS = 250L
        private const val DOTS = EdgeTimerRules.DOTS
        private const val DOT_PITCH = 6f
        private const val DOT_RADIUS = 1.6f
        private const val FULL_WIDTH = 34f
        private const val QUIET_WIDTH = 13f
        private const val FULL_HEIGHT = 181f
        private const val QUIET_HEIGHT = 89f
        private const val BULGE_HEIGHT = 56f
    }
}
