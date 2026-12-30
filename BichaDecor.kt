package com.nexohub.bicha.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexohub.bicha.ui.theme.BichaElectricViolet
import com.nexohub.bicha.ui.theme.BichaGhostWhite
import com.nexohub.bicha.ui.theme.BichaLavender
import kotlin.math.PI
import kotlin.math.sin

private data class PetalSpec(
    val xFraction: Float,
    val startOffset: Float,
    val speed: Float,
    val sizeDp: Float,
    val swayAmp: Float,
    val baseAlpha: Float,
    val isRose: Boolean,
    val rotDirection: Float
)

/**
 * Calm, eye-comfortable animated floral ambient layer with just 7 soft drifting petals.
 */
@Composable
fun SubtleFloralAmbient(
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    val petals = remember {
        listOf(
            PetalSpec(0.12f, 0.05f, 1.0f, 11f, 18f, 0.14f, isRose = true, rotDirection = 1f),
            PetalSpec(0.34f, 0.42f, 0.85f, 8f, 14f, 0.11f, isRose = false, rotDirection = -1f),
            PetalSpec(0.58f, 0.18f, 0.92f, 10f, 16f, 0.13f, isRose = true, rotDirection = 1f),
            PetalSpec(0.84f, 0.65f, 0.78f, 12f, 20f, 0.12f, isRose = true, rotDirection = -1f),
            PetalSpec(0.22f, 0.78f, 0.95f, 9f, 15f, 0.10f, isRose = false, rotDirection = 1f),
            PetalSpec(0.71f, 0.31f, 0.82f, 8.5f, 12f, 0.12f, isRose = true, rotDirection = -1f),
            PetalSpec(0.91f, 0.09f, 0.88f, 9.5f, 14f, 0.10f, isRose = false, rotDirection = 1f)
        )
    }

    val transition = rememberInfiniteTransition(label = "floral_drift")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "petal_progress"
    )

    val softRose = Color(0xFFF472B6)
    val softLavender = Color(0xFFC4B5FD)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        petals.forEach { p ->
            val t = (progress * p.speed + p.startOffset) % 1f
            val y = -30f + t * (h + 60f)
            val sway = sin((t * 2f * PI).toFloat()) * p.swayAmp * density
            val x = w * p.xFraction + sway
            val r = p.sizeDp * density
            val angle = t * 180f * p.rotDirection
            val edgeFade = when {
                t < 0.12f -> t / 0.12f
                t > 0.88f -> (1f - t) / 0.12f
                else -> 1f
            }
            val alpha = (p.baseAlpha * intensity * edgeFade).coerceIn(0f, 0.25f)
            val color = (if (p.isRose) softRose else softLavender).copy(alpha = alpha)

            rotate(degrees = angle, pivot = Offset(x, y)) {
                val path = Path().apply {
                    moveTo(x, y - r)
                    cubicTo(x + r * 0.9f, y - r * 0.4f, x + r * 0.7f, y + r * 0.8f, x, y + r)
                    cubicTo(x - r * 0.7f, y + r * 0.8f, x - r * 0.9f, y - r * 0.4f, x, y - r)
                    close()
                }
                drawPath(path = path, color = color)
            }
        }
    }
}

/**
 * Matching minimalist geometric cat-shaped chat bubble glyph.
 */
@Composable
fun CatChatIcon(
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        val sx = s / 108f
        val sy = s / 108f

        val outline = Path().apply {
            moveTo(28f * sx, 40f * sy)
            lineTo(28f * sx, 22f * sy)
            lineTo(42f * sx, 33f * sy)
            quadraticBezierTo(54f * sx, 29f * sy, 66f * sx, 33f * sy)
            lineTo(80f * sx, 22f * sy)
            lineTo(80f * sx, 40f * sy)
            quadraticBezierTo(85f * sx, 48f * sy, 85f * sx, 56f * sy)
            cubicTo(85f * sx, 70f * sy, 73f * sx, 78f * sy, 56f * sx, 78f * sy)
            lineTo(45f * sx, 78f * sy)
            lineTo(29f * sx, 90f * sy)
            lineTo(34f * sx, 75f * sy)
            quadraticBezierTo(23f * sx, 68f * sy, 23f * sx, 56f * sy)
            quadraticBezierTo(23f * sx, 48f * sy, 28f * sx, 40f * sy)
            close()
        }

        drawPath(
            path = outline,
            color = BichaGhostWhite,
            style = Stroke(width = 6.5f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Inner ear accents
        val leftEar = Path().apply {
            moveTo(33f * sx, 36f * sy)
            lineTo(33f * sx, 28f * sy)
            lineTo(40f * sx, 34f * sy)
            close()
        }
        val rightEar = Path().apply {
            moveTo(75f * sx, 36f * sy)
            lineTo(75f * sx, 28f * sy)
            lineTo(68f * sx, 34f * sy)
            close()
        }
        drawPath(leftEar, color = BichaElectricViolet)
        drawPath(rightEar, color = BichaElectricViolet)

        // Three chat dots
        drawCircle(color = BichaLavender, radius = 4.2f * sx, center = Offset(42f * sx, 54f * sy))
        drawCircle(color = BichaElectricViolet, radius = 4.2f * sx, center = Offset(54f * sx, 54f * sy))
        drawCircle(color = BichaLavender, radius = 4.2f * sx, center = Offset(66f * sx, 54f * sy))
    }
}
