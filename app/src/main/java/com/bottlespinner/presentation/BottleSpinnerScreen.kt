package com.bottlespinner.presentation

import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BottleSpinnerScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
    val spinPhysics = remember { SpinPhysics() }
    val focusRequester = remember { FocusRequester() }

    var hapticTickCounter by remember { mutableIntStateOf(0) }

    val glowAlpha by animateFloatAsState(
        targetValue = if (spinPhysics.isSpinning) spinPhysics.getSpinIntensity() * 0.6f else 0f,
        animationSpec = tween(200),
        label = "glow"
    )

    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(spinPhysics.isSpinning) {
        if (!spinPhysics.isSpinning) return@LaunchedEffect

        while (spinPhysics.isSpinning) {
            withFrameMillis { frameTimeMs ->
                val shouldVibrate = spinPhysics.update(frameTimeMs)

                if (shouldVibrate) {
                    hapticTickCounter++

                    val intensity = spinPhysics.getSpinIntensity()
                    val tickInterval = when {
                        intensity > 0.7f -> 3
                        intensity > 0.4f -> 5
                        intensity > 0.2f -> 8
                        else -> 12
                    }

                    if (hapticTickCounter % tickInterval == 0) {
                        val amplitude = (intensity * 180 + 30).toInt().coerceIn(1, 255)
                        vibrator?.vibrate(
                            VibrationEffect.createOneShot(
                                15L,
                                amplitude
                            )
                        )
                    }
                }
            }
        }

        vibrator?.vibrate(
            VibrationEffect.createWaveform(
                longArrayOf(0, 30, 40, 50),
                intArrayOf(0, 150, 0, 80),
                -1
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onRotaryScrollEvent { event ->
                spinPhysics.onRotaryInput(event.verticalScrollPixels)

                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)

                spinPhysics.release()
                true
            }
            .focusRequester(focusRequester)
            .focusable(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(180.dp * if (!spinPhysics.isSpinning) pulseScale else 1f)) {
            val centerX = size.width / 2f
            val centerY = size.height / 2f

            if (glowAlpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF00E676).copy(alpha = glowAlpha),
                            Color(0xFF00E676).copy(alpha = glowAlpha * 0.5f),
                            Color.Transparent
                        ),
                        center = Offset(centerX, centerY),
                        radius = size.minDimension * 0.55f
                    ),
                    radius = size.minDimension * 0.55f,
                    center = Offset(centerX, centerY)
                )
            }

            val dotRadius = 3f
            val orbitRadius = size.minDimension * 0.48f
            for (i in 0 until 12) {
                val angle = Math.toRadians((i * 30).toDouble())
                val dotX = centerX + orbitRadius * cos(angle).toFloat()
                val dotY = centerY + orbitRadius * sin(angle).toFloat()
                drawCircle(
                    color = Color.White.copy(alpha = 0.15f),
                    radius = dotRadius,
                    center = Offset(dotX, dotY)
                )
            }

            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.minDimension * 0.42f,
                center = Offset(centerX, centerY),
                style = Stroke(width = 1.5f)
            )

            rotate(
                degrees = spinPhysics.rotationDegrees,
                pivot = Offset(centerX, centerY)
            ) {
                drawBottle(centerX, centerY, size.minDimension * 0.35f, spinPhysics.getSpinIntensity())
            }

            drawCircle(
                color = Color.White.copy(alpha = 0.3f),
                radius = 4f,
                center = Offset(centerX, centerY)
            )
        }
    }
}

private fun DrawScope.drawBottle(
    cx: Float,
    cy: Float,
    bottleHeight: Float,
    spinIntensity: Float
) {
    val bodyWidth = bottleHeight * 0.22f
    val neckWidth = bottleHeight * 0.10f
    val bodyHeight = bottleHeight * 0.55f
    val neckHeight = bottleHeight * 0.30f
    val capHeight = bottleHeight * 0.08f
    val shoulderHeight = bottleHeight * 0.12f

    val bottomY = cy + bodyHeight / 2f + shoulderHeight / 2f
    val bodyTopY = bottomY - bodyHeight
    val shoulderTopY = bodyTopY - shoulderHeight
    val neckTopY = shoulderTopY - neckHeight
    val capTopY = neckTopY - capHeight

    val baseColor = Color(0xFF2E7D32)
    val bodyColor = Color(0xFF388E3C)
    val neckColor = Color(0xFF43A047)
    val highlightColor = Color(0xFF66BB6A)
    val capColor = Color(0xFFE0E0E0)

    val glowColor = Color(0xFF00E676).copy(alpha = spinIntensity * 0.3f)

    val bodyPath = Path().apply {
        moveTo(cx - bodyWidth, bottomY)

        lineTo(cx - bodyWidth, bodyTopY + bodyWidth * 0.3f)
        arcTo(
            rect = Rect(
                left = cx - bodyWidth,
                top = bodyTopY,
                right = cx - bodyWidth + bodyWidth * 0.6f,
                bottom = bodyTopY + bodyWidth * 0.6f
            ),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 45f,
            forceMoveTo = false
        )

        lineTo(cx - neckWidth, shoulderTopY)
        lineTo(cx - neckWidth, neckTopY)
        lineTo(cx + neckWidth, neckTopY)
        lineTo(cx + neckWidth, shoulderTopY)

        arcTo(
            rect = Rect(
                left = cx + bodyWidth - bodyWidth * 0.6f,
                top = bodyTopY,
                right = cx + bodyWidth,
                bottom = bodyTopY + bodyWidth * 0.6f
            ),
            startAngleDegrees = -45f,
            sweepAngleDegrees = 45f,
            forceMoveTo = false
        )
        lineTo(cx + bodyWidth, bottomY)

        close()
    }

    drawPath(
        path = bodyPath,
        brush = Brush.horizontalGradient(
            colors = listOf(baseColor, bodyColor, highlightColor, bodyColor, baseColor),
            startX = cx - bodyWidth,
            endX = cx + bodyWidth
        )
    )

    if (spinIntensity > 0.05f) {
        drawPath(
            path = bodyPath,
            color = glowColor,
            style = Fill
        )
    }

    drawPath(
        path = bodyPath,
        color = Color.White.copy(alpha = 0.15f),
        style = Stroke(width = 1f)
    )

    drawLine(
        color = Color.White.copy(alpha = 0.2f),
        start = Offset(cx - bodyWidth * 0.3f, bodyTopY + bodyWidth * 0.5f),
        end = Offset(cx - bodyWidth * 0.3f, bottomY - bodyWidth * 0.2f),
        strokeWidth = 2f,
        cap = StrokeCap.Round
    )

    drawLine(
        color = Color.White.copy(alpha = 0.1f),
        start = Offset(cx - bodyWidth * 0.5f, bodyTopY + bodyWidth * 0.7f),
        end = Offset(cx - bodyWidth * 0.5f, bottomY - bodyWidth * 0.3f),
        strokeWidth = 1f,
        cap = StrokeCap.Round
    )

    val neckPath = Path().apply {
        moveTo(cx - neckWidth, shoulderTopY)
        lineTo(cx - neckWidth, neckTopY)
        lineTo(cx + neckWidth, neckTopY)
        lineTo(cx + neckWidth, shoulderTopY)
        close()
    }

    drawPath(
        path = neckPath,
        brush = Brush.horizontalGradient(
            colors = listOf(baseColor, neckColor, highlightColor, neckColor, baseColor),
            startX = cx - neckWidth,
            endX = cx + neckWidth
        )
    )

    val capWidth = neckWidth * 1.25f
    drawLine(
        color = capColor,
        start = Offset(cx - capWidth, capTopY + capHeight),
        end = Offset(cx - capWidth, capTopY),
        strokeWidth = capWidth * 2,
        cap = StrokeCap.Round
    )

    drawLine(
        color = Color(0xFFBDBDBD),
        start = Offset(cx, capTopY + capHeight * 0.3f),
        end = Offset(cx, capTopY + capHeight * 0.7f),
        strokeWidth = capWidth * 1.8f,
        cap = StrokeCap.Butt
    )

    val bottomPath = Path().apply {
        moveTo(cx - bodyWidth * 1.05f, bottomY)
        lineTo(cx + bodyWidth * 1.05f, bottomY)
        lineTo(cx + bodyWidth * 0.9f, bottomY + bodyWidth * 0.15f)
        lineTo(cx - bodyWidth * 0.9f, bottomY + bodyWidth * 0.15f)
        close()
    }

    drawPath(
        path = bottomPath,
        color = Color(0xFF1B5E20)
    )

    val labelTop = cy - bodyHeight * 0.1f
    val labelBottom = cy + bodyHeight * 0.15f
    val labelPath = Path().apply {
        moveTo(cx - bodyWidth * 0.85f, labelTop)
        lineTo(cx + bodyWidth * 0.85f, labelTop)
        lineTo(cx + bodyWidth * 0.85f, labelBottom)
        lineTo(cx - bodyWidth * 0.85f, labelBottom)
        close()
    }

    drawPath(
        path = labelPath,
        color = Color(0xFFF5F5DC).copy(alpha = 0.85f)
    )

    drawPath(
        path = labelPath,
        color = Color(0xFFBFA76A),
        style = Stroke(width = 1f)
    )

    val starY = (labelTop + labelBottom) / 2f
    drawCircle(
        color = Color(0xFFD4AF37),
        radius = (labelBottom - labelTop) * 0.2f,
        center = Offset(cx, starY)
    )
}
