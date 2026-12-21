package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.JarvisStatus
import kotlin.math.sin

@Composable
fun StarkVisorBackdrop(
    status: JarvisStatus,
    modifier: Modifier = Modifier
) {
    val isActive = status != JarvisStatus.STANDBY
    val infinite = rememberInfiniteTransition(label = "stark_visor_bg")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 5500 else 13000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "visor_drift"
    )
    val scanYFrac by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_line"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Tactical micro-grid lines
        val gridSpacing = 44.dp.toPx()
        var gx = gridSpacing
        while (gx < w) {
            drawLine(
                color = primaryColor.copy(alpha = 0.035f),
                start = Offset(gx, 0f),
                end = Offset(gx, h),
                strokeWidth = 0.8.dp.toPx()
            )
            gx += gridSpacing
        }
        var gy = gridSpacing
        while (gy < h) {
            drawLine(
                color = primaryColor.copy(alpha = 0.035f),
                start = Offset(0f, gy),
                end = Offset(w, gy),
                strokeWidth = 0.8.dp.toPx()
            )
            gy += gridSpacing
        }

        // 2. Iron Man helmet interior peripheral visor wing arcs
        val visorMargin = 10.dp.toPx()
        val arcHeight = h * 0.62f
        val arcTop = h * 0.19f
        drawArc(
            color = primaryColor.copy(alpha = 0.18f),
            startAngle = 128f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(-w * 0.12f + visorMargin, arcTop),
            size = Size(w * 0.34f, arcHeight),
            style = Stroke(width = 1.4.dp.toPx())
        )
        drawArc(
            color = primaryColor.copy(alpha = 0.18f),
            startAngle = -52f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(w * 0.78f - visorMargin, arcTop),
            size = Size(w * 0.34f, arcHeight),
            style = Stroke(width = 1.4.dp.toPx())
        )

        // Secondary gold inner arc segments
        drawArc(
            color = secondaryColor.copy(alpha = 0.16f),
            startAngle = 152f,
            sweepAngle = 56f,
            useCenter = false,
            topLeft = Offset(-w * 0.06f, h * 0.27f),
            size = Size(w * 0.24f, h * 0.46f),
            style = Stroke(width = 1.1.dp.toPx())
        )
        drawArc(
            color = secondaryColor.copy(alpha = 0.16f),
            startAngle = -28f,
            sweepAngle = 56f,
            useCenter = false,
            topLeft = Offset(w * 0.82f, h * 0.27f),
            size = Size(w * 0.24f, h * 0.46f),
            style = Stroke(width = 1.1.dp.toPx())
        )

        // 3. Center visor ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.11f),
                    secondaryColor.copy(alpha = 0.03f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.36f),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.5f, h * 0.36f)
        )

        // 4. Floating HUD telemetry motes
        val count = 22
        for (i in 0 until count) {
            val seedX = ((i * 73 + 17) % 100) / 100f
            val baseY = ((i * 41 + 13) % 100) / 100f
            val depth = 0.35f + (i % 4) * 0.22f
            val yFrac = (baseY + drift * depth) % 1f
            val x = w * (seedX + sin((drift * 6.28f + i).toDouble()).toFloat() * 0.012f)
            val y = h * yFrac
            val dotColor = when {
                i % 5 == 0 -> secondaryColor
                i % 7 == 0 -> tertiaryColor
                else -> primaryColor
            }
            drawCircle(
                color = dotColor.copy(alpha = 0.18f * depth),
                radius = (1.5f * depth).dp.toPx(),
                center = Offset(x, y)
            )
        }

        // 5. Active holographic laser sweep line when JARVIS is active
        if (isActive) {
            val sy = h * scanYFrac
            val sweepColor = if (status == JarvisStatus.THINKING) secondaryColor else primaryColor
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        sweepColor.copy(alpha = 0.42f),
                        Color.White.copy(alpha = 0.55f),
                        sweepColor.copy(alpha = 0.42f),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, sy),
                end = Offset(w, sy),
                strokeWidth = 1.6.dp.toPx()
            )
        }
    }
}

@Composable
fun StarkCompassTelemetryBar(
    status: JarvisStatus,
    modelBadge: String,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val statusCode = when (status) {
        JarvisStatus.STANDBY -> "MK-VII // STANDBY"
        JarvisStatus.LISTENING -> "AUDIO LOCK // ACTIVE"
        JarvisStatus.THINKING -> "NEURAL SCAN // $modelBadge"
        JarvisStatus.SPEAKING -> "VOICE SYNTH // TX"
    }
    val statusColor = when (status) {
        JarvisStatus.STANDBY -> primary
        JarvisStatus.LISTENING -> tertiary
        JarvisStatus.THINKING -> secondary
        JarvisStatus.SPEAKING -> primary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "315° NW  |  000° N  |  045° NE",
            style = MaterialTheme.typography.labelSmall,
            color = primary.copy(alpha = 0.7f)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .padding(horizontal = 8.dp)
        ) {
            val midY = size.height / 2f
            drawLine(
                color = primary.copy(alpha = 0.28f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx()
            )
            val tickCount = 9
            for (i in 0..tickCount) {
                val tx = size.width * (i.toFloat() / tickCount)
                val tickH = if (i == tickCount / 2) size.height else size.height * 0.55f
                drawLine(
                    color = if (i == tickCount / 2) secondary else primary.copy(alpha = 0.55f),
                    start = Offset(tx, midY - tickH / 2f),
                    end = Offset(tx, midY + tickH / 2f),
                    strokeWidth = 1.2.dp.toPx()
                )
            }
        }
        Surface(
            color = statusColor.copy(alpha = 0.14f),
            shape = MaterialTheme.shapes.extraSmall,
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
        ) {
            Text(
                text = statusCode,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun StarkBracketBox(
    modifier: Modifier = Modifier,
    bracketColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    bracketLength: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.drawBehind {
            val len = bracketLength.toPx()
            val stroke = 1.8.dp.toPx()
            val w = size.width
            val h = size.height

            // Top-left L
            drawLine(bracketColor, Offset(0f, 0f), Offset(len, 0f), stroke, StrokeCap.Square)
            drawLine(bracketColor, Offset(0f, 0f), Offset(0f, len), stroke, StrokeCap.Square)
            // Top-right L
            drawLine(bracketColor, Offset(w - len, 0f), Offset(w, 0f), stroke, StrokeCap.Square)
            drawLine(bracketColor, Offset(w, 0f), Offset(w, len), stroke, StrokeCap.Square)
            // Bottom-left L
            drawLine(secondaryColor, Offset(0f, h - len), Offset(0f, h), stroke, StrokeCap.Square)
            drawLine(secondaryColor, Offset(0f, h), Offset(len, h), stroke, StrokeCap.Square)
            // Bottom-right L
            drawLine(secondaryColor, Offset(w - len, h), Offset(w, h), stroke, StrokeCap.Square)
            drawLine(secondaryColor, Offset(w, h - len), Offset(w, h), stroke, StrokeCap.Square)
        },
        content = content
    )
}
