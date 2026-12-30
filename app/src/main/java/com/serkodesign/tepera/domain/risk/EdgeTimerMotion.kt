package com.serkodesign.tepera.domain.risk

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Поява таймера на краю екрана (`EdgeTimerView`), за зразком Camera Control в iOS: край трохи випинається, випин росте вглиб
 * екрана з легкою пружиною й водночас витягується вгору та вниз, а крапки й цифри проявляються на майже готовій формі.
 * Усі частки: 0 — ще нема, 1 — повний розмір. Час — від початку появи, від'ємний означає «ще не почалась».
 */
object EdgeTimerMotion {
    /** Лист над стрічкою саме закривається: чекаємо, щоб появу було видно. */
    const val DELAY_MILLIS = 150L
    const val DURATION_MILLIS = 650L

    private const val WIDTH_PERIOD = 0.38
    private const val WIDTH_DAMPING = 0.72
    private const val LENGTH_DELAY_MILLIS = 70L
    private const val LENGTH_SPEED = 14.0
    private const val CONTENT_FROM = 0.88f

    fun isDone(millis: Long) = millis >= DURATION_MILLIS

    /** Наскільки форма зайшла вглиб екрана. Коротко переходить за 1 (до 4%) — це й є пружина. */
    fun width(millis: Long): Float {
        if (millis <= 0) return 0f
        if (isDone(millis)) return 1f
        val t = millis / 1000.0
        val speed = 2 * PI / WIDTH_PERIOD
        val damped = speed * sqrt(1 - WIDTH_DAMPING * WIDTH_DAMPING)
        val decay = WIDTH_DAMPING * speed
        return (1 - exp(-decay * t) * (cos(damped * t) + decay / damped * sin(damped * t))).toFloat()
    }

    /** Наскільки форма витягнулась уздовж краю: починає трохи пізніше й за 1 не переходить. */
    fun length(millis: Long): Float {
        if (millis <= LENGTH_DELAY_MILLIS) return 0f
        if (isDone(millis)) return 1f
        val x = LENGTH_SPEED * (millis - LENGTH_DELAY_MILLIS) / 1000.0
        return (1 - (1 + x) * exp(-x)).toFloat()
    }

    /** Прозорість крапок і цифр: раніше вони не вмістились би у форму. */
    fun content(millis: Long): Float = ((length(millis) - CONTENT_FROM) / (1 - CONTENT_FROM)).coerceIn(0f, 1f)
}
