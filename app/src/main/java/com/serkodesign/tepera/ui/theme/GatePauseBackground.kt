package com.serkodesign.tepera.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/**
 * Фон екрана паузи затримки — Figma "Tepera" 1569:1216 (`src/delay`): вертикальний градієнт і два зелені
 * світіння зверху ліворуч. Макет є лише для темної теми, тож решта тем лишаються на спільному фоні.
 */
@Composable
fun Modifier.gatePauseBackground(): Modifier {
    val colors = LocalTeperaColors.current
    val top = colors.backgroundTop
    val bottom = colors.backgroundBottom
    // Світіння задане лише в темній M3 (M3LegacyBridge) — за ним і відрізняємо цю тему.
    if (colors.backgroundGlow == null || top == null || bottom == null) return teperaGradientBackground()
    return fillMaxSize()
        .background(Brush.verticalGradient(listOf(top, bottom)))
        .drawBehind {
            // Широке: коло r250, розмиття σ120. Яскраве: коло r114, σ80. Центри — з кадру 360×780, 1px = 1dp.
            drawGlow(Offset((-24).dp.toPx(), 98.dp.toPx()), 550.dp.toPx(), Color(0x8017663A), WideFalloff)
            drawGlow(Offset((-48).dp.toPx(), 98.dp.toPx()), 314.dp.toPx(), Color(0xA81FB866), BrightFalloff)
        }
}

/** Яскравість розмитого кола на відстанях 0, 0.1 … 1.0 зовнішнього радіуса (порахована згортка з гауссіаною). */
private val WideFalloff = floatArrayOf(0.886f, 0.860f, 0.781f, 0.653f, 0.492f, 0.328f, 0.189f, 0.093f, 0.039f, 0.013f, 0f)
private val BrightFalloff = floatArrayOf(0.638f, 0.610f, 0.533f, 0.423f, 0.303f, 0.195f, 0.112f, 0.057f, 0.025f, 0.010f, 0f)

private fun DrawScope.drawGlow(center: Offset, radius: Float, color: Color, falloff: FloatArray) {
    val stops = Array(falloff.size) { it / (falloff.size - 1f) to color.copy(alpha = color.alpha * falloff[it]) }
    drawCircle(Brush.radialGradient(colorStops = stops, center = center, radius = radius), radius, center)
}
