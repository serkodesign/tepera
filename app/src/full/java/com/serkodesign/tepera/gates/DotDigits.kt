package com.serkodesign.tepera.gates

import android.graphics.Canvas
import android.graphics.Paint

/** Точкові цифри 5×7 для вікон служби: таймер на краю ([EdgeTimerView]) і тост після виходу ([ExitToastView]). Розміри в dp. */
internal object DotDigits {
    const val PITCH = 2.3f
    const val RADIUS = .95f
    const val ROWS = 7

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

    /** Довжина напису вздовж читання. */
    fun length(text: String): Float = (text.sumOf { glyph(it)[0].length + 1 } - 2) * PITCH + 2 * RADIUS

    /** Малює [text] («m:ss»). [x] і [y] дають центр крапки за колонкою (вздовж читання) і рядком (згори вниз символу). */
    fun draw(canvas: Canvas, paint: Paint, text: String, x: (Int, Int) -> Float, y: (Int, Int) -> Float) {
        forEachDot(text) { column, row -> canvas.drawCircle(x(column, row), y(column, row), RADIUS, paint) }
    }

    fun forEachDot(text: String, dot: (Int, Int) -> Unit) {
        var column = 0
        for (ch in text) {
            val rows = glyph(ch)
            for (c in rows[0].indices) for (r in rows.indices) if (rows[r][c] == '1') dot(column + c, r)
            column += rows[0].length + 1
        }
    }
}
