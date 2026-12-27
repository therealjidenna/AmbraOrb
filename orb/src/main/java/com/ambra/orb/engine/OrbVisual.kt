package com.ambra.orb.engine

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val Gold = Color(0xFFFFC83D)
private val PaleGold = Color(0xFFFFF0B8)
private val DeepGold = Color(0xFF9A6B00)
private val Ink = Color(0xFF0B0B0D)
private val Warning = Color(0xFFFF6A3D)

@Composable
fun OrbVisual(state: OrbState, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val breath by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "breath"
    )
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "phase"
    )

    Canvas(modifier) {
        val half = size.minDimension / 2f
        val accent = if (state == OrbState.ERROR) Warning else Gold
        val shake = if (state == OrbState.ERROR) {
            sin(phase * 6f * PI).toFloat() * half * 0.05f * (1f - phase)
        } else 0f
        val c = Offset(center.x + shake, center.y)
        val scale = if (state == OrbState.DORMANT) 0.95f + 0.05f * breath else 1f
        val core = half * 0.58f * scale

        // Soft glow
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.35f + 0.25f * breath), Color.Transparent),
                center = c, radius = half
            ),
            radius = half, center = c
        )

        if (state == OrbState.LISTENING) {
            repeat(3) { i ->
                val p = (phase + i / 3f) % 1f
                drawCircle(
                    color = Gold.copy(alpha = 1f - p),
                    radius = core + (half - core) * p,
                    center = c,
                    style = Stroke(width = half * 0.05f)
                )
            }
        }

        // Body: black glass with a gold rim
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent, DeepGold, Ink),
                center = Offset(c.x - core * 0.35f, c.y - core * 0.4f), radius = core * 1.7f
            ),
            radius = core, center = c
        )
        drawCircle(accent, radius = core, center = c, style = Stroke(width = half * 0.04f))
        drawCircle(
            PaleGold.copy(alpha = 0.55f), radius = core * 0.16f,
            center = Offset(c.x - core * 0.38f, c.y - core * 0.42f)
        )

        when (state) {
            OrbState.PROCESSING -> {
                val r = half * 0.76f
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, PaleGold), center = c),
                    startAngle = phase * 360f, sweepAngle = 280f, useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
                    style = Stroke(width = half * 0.09f, cap = StrokeCap.Round)
                )
            }
            OrbState.SPEAKING -> {
                repeat(5) { i ->
                    val wave = abs(sin((phase + i * 0.17f) * 2f * PI)).toFloat()
                    val h = core * (0.22f + 0.75f * wave) * (if (i == 0 || i == 4) 0.6f else 1f)
                    val x = c.x + (i - 2) * core * 0.27f
                    drawLine(
                        PaleGold, Offset(x, c.y - h / 2), Offset(x, c.y + h / 2),
                        strokeWidth = core * 0.13f, cap = StrokeCap.Round
                    )
                }
            }
            OrbState.ERROR -> {
                drawLine(
                    Color.White, Offset(c.x, c.y - core * 0.4f), Offset(c.x, c.y + core * 0.08f),
                    strokeWidth = core * 0.15f, cap = StrokeCap.Round
                )
                drawCircle(Color.White, radius = core * 0.09f, center = Offset(c.x, c.y + core * 0.4f))
            }
            else -> Unit
        }
    }
}
