package com.example.ui.hud

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Hologram3DMode
import com.example.model.JarvisStatus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactorCore(
    status: JarvisStatus,
    rmsLevel: Float,
    hologramMode: Hologram3DMode = Hologram3DMode.STARK_HELMET_3D,
    orbSize: Dp = 186.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "arc_3d_motion")

    val phaseDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase_deg"
    )

    val fastPhaseDeg by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fast_phase_deg"
    )

    val pulse by infinite.animateFloat(
        initialValue = 0.91f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val animatedRms by animateFloatAsState(
        targetValue = if (status == JarvisStatus.LISTENING) rmsLevel else 0f,
        animationSpec = spring(stiffness = 380f),
        label = "rms"
    )

    // Persistent 360-degree user drag yaw & constrained pitch for inspecting the 3D models
    var userYawDeg by remember { mutableFloatStateOf(-18f) }
    var userPitchDeg by remember { mutableFloatStateOf(8f) }

    val smoothUserYaw by animateFloatAsState(
        targetValue = userYawDeg,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "user_yaw"
    )
    val smoothUserPitch by animateFloatAsState(
        targetValue = userPitchDeg,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "user_pitch"
    )

    val primaryGlow by animateColorAsState(
        targetValue = when (status) {
            JarvisStatus.STANDBY -> MaterialTheme.colorScheme.primary
            JarvisStatus.LISTENING -> MaterialTheme.colorScheme.tertiary
            JarvisStatus.THINKING -> MaterialTheme.colorScheme.secondary
            JarvisStatus.SPEAKING -> MaterialTheme.colorScheme.primary
        },
        label = "core_color"
    )

    val secondaryAccent = MaterialTheme.colorScheme.secondary
    val tertiaryAccent = MaterialTheme.colorScheme.tertiary
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow
    val arcDesc = stringResource(R.string.cd_arc_core)

    val phaseRad = (phaseDeg * PI / 180.0).toFloat()
    val fastRad = (fastPhaseDeg * PI / 180.0).toFloat()

    // Gentle orbital sway + 360-degree user drag rotation
    val modelYawRad = ((smoothUserYaw + sin(phaseRad) * 22f) * PI / 180.0).toFloat()
    val modelPitchRad = ((smoothUserPitch + cos(phaseRad * 0.8f) * 6f) * PI / 180.0).toFloat()

    val isFullMesh3D = hologramMode == Hologram3DMode.STARK_HELMET_3D ||
        hologramMode == Hologram3DMode.ARC_REACTOR_3D

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(orbSize)
                .clip(CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        userYawDeg = (userYawDeg + dragAmount.x * 0.55f) % 360f
                        userPitchDeg = (userPitchDeg - dragAmount.y * 0.4f).coerceIn(-48f, 48f)
                    }
                }
                .testTag("arc_core_button")
                .semantics { contentDescription = arcDesc }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = primaryGlow),
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(orbSize)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = (size.minDimension / 2f) * 0.88f
                val activeWave = when (status) {
                    JarvisStatus.LISTENING -> 0.16f + animatedRms * 0.84f
                    JarvisStatus.SPEAKING -> 0.36f + ((pulse - 0.91f) / 0.18f) * 0.55f
                    JarvisStatus.THINKING -> 0.55f
                    JarvisStatus.STANDBY -> 0.18f
                }

                // Deep holographic radial projection field
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.28f),
                            secondaryAccent.copy(alpha = 0.10f),
                            surfaceBg.copy(alpha = 0f)
                        ),
                        center = center,
                        radius = baseRadius * 1.14f
                    ),
                    radius = baseRadius * 1.14f,
                    center = center
                )

                // Radar sweep wedge behind 3D geometry
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryGlow.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = phaseDeg,
                    sweepAngle = 70f,
                    useCenter = true,
                    topLeft = Offset(center.x - baseRadius * 0.96f, center.y - baseRadius * 0.96f),
                    size = Size(baseRadius * 1.92f, baseRadius * 1.92f)
                )

                when (hologramMode) {
                    Hologram3DMode.STARK_HELMET_3D -> drawStarkHelmet3D(
                        center = center,
                        radius = baseRadius,
                        yawRad = modelYawRad,
                        pitchRad = modelPitchRad,
                        phaseRad = phaseRad,
                        primaryGlow = primaryGlow,
                        secondaryAccent = secondaryAccent,
                        tertiaryAccent = tertiaryAccent,
                        surfaceBg = surfaceBg,
                        wave = activeWave
                    )

                    Hologram3DMode.ARC_REACTOR_3D -> drawArcReactor3DModel(
                        center = center,
                        radius = baseRadius,
                        yawRad = modelYawRad,
                        pitchRad = modelPitchRad,
                        phaseRad = phaseRad,
                        primaryGlow = primaryGlow,
                        secondaryAccent = secondaryAccent,
                        tertiaryAccent = tertiaryAccent,
                        surfaceBg = surfaceBg,
                        wave = activeWave
                    )

                    Hologram3DMode.GYRO_SPHERE -> drawGyroSphere3D(
                        center = center,
                        radius = baseRadius,
                        phaseRad = phaseRad + modelYawRad * 0.5f,
                        fastRad = fastRad,
                        primaryGlow = primaryGlow,
                        secondaryAccent = secondaryAccent,
                        tertiaryAccent = tertiaryAccent,
                        wave = activeWave
                    )

                    Hologram3DMode.QUANTUM_VORTEX -> drawQuantumVortex3D(
                        center = center,
                        radius = baseRadius,
                        phaseRad = phaseRad + modelYawRad * 0.5f,
                        fastRad = fastRad,
                        primaryGlow = primaryGlow,
                        secondaryAccent = secondaryAccent,
                        tertiaryAccent = tertiaryAccent,
                        wave = activeWave
                    )

                    Hologram3DMode.CYBER_PRISM -> drawCyberPrism3D(
                        center = center,
                        radius = baseRadius,
                        phaseRad = phaseRad + modelYawRad * 0.5f,
                        fastRad = fastRad,
                        primaryGlow = primaryGlow,
                        secondaryAccent = secondaryAccent,
                        tertiaryAccent = tertiaryAccent
                    )

                    Hologram3DMode.PULSE_WAVE -> drawPulseWave3D(
                        center = center,
                        radius = baseRadius,
                        phaseRad = phaseRad,
                        phaseDeg = phaseDeg,
                        primaryGlow = primaryGlow,
                        secondaryAccent = secondaryAccent,
                        tertiaryAccent = tertiaryAccent,
                        wave = activeWave,
                        pulse = pulse
                    )
                }

                // 28-bar Stark outer telemetry frequency ring
                val barCount = 28
                val barInner = baseRadius * 0.94f
                for (i in 0 until barCount) {
                    val angle = ((i * (360f / barCount) + phaseDeg * 0.35f) * PI / 180.0).toFloat()
                    val harmonic = abs(sin(angle * 3f + fastRad * 2f))
                    val barLen = baseRadius * (0.035f + activeWave * 0.095f * harmonic)
                    val start = Offset(
                        x = center.x + barInner * cos(angle),
                        y = center.y + barInner * sin(angle)
                    )
                    val end = Offset(
                        x = center.x + (barInner + barLen) * cos(angle),
                        y = center.y + (barInner + barLen) * sin(angle)
                    )
                    drawLine(
                        color = if (i % 4 == 0) secondaryAccent.copy(alpha = 0.85f) else primaryGlow.copy(alpha = 0.72f),
                        start = start,
                        end = end,
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Only draw center disk overlay for abstract orb modes so the 3D Helmet & Reactor stay unobstructed
                if (!isFullMesh3D) {
                    val innerR = baseRadius * 0.34f * (0.96f + activeWave * 0.08f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = 0.25f),
                                surfaceBg.copy(alpha = 0.92f)
                            ),
                            center = center,
                            radius = innerR
                        ),
                        radius = innerR,
                        center = center
                    )
                    drawCircle(
                        color = primaryGlow.copy(alpha = 0.92f),
                        radius = innerR,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            if (!isFullMesh3D) {
                Icon(
                    imageVector = when (status) {
                        JarvisStatus.STANDBY -> Icons.Rounded.Mic
                        JarvisStatus.LISTENING -> Icons.Rounded.GraphicEq
                        JarvisStatus.THINKING -> Icons.Rounded.AutoAwesome
                        JarvisStatus.SPEAKING -> Icons.Rounded.VolumeUp
                    },
                    contentDescription = null,
                    tint = primaryGlow,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        val statusText = when (status) {
            JarvisStatus.STANDBY -> stringResource(R.string.status_standby)
            JarvisStatus.LISTENING -> stringResource(R.string.status_listening)
            JarvisStatus.THINKING -> stringResource(R.string.status_thinking)
            JarvisStatus.SPEAKING -> stringResource(R.string.status_speaking)
        }
        Text(
            text = "$statusText // ${hologramMode.shortBadge}",
            style = MaterialTheme.typography.labelMedium,
            color = primaryGlow
        )
    }
}

private fun DrawScope.drawGyroSphere3D(
    center: Offset,
    radius: Float,
    phaseRad: Float,
    fastRad: Float,
    primaryGlow: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    wave: Float
) {
    val ringConfigs = listOf(
        Triple(0.86f, Vec3(0.75f, phaseRad, 0.25f), primaryGlow),
        Triple(0.76f, Vec3(-0.65f, -fastRad * 0.6f, 0.9f), secondaryAccent),
        Triple(0.64f, Vec3(1.1f, phaseRad * 1.4f, -0.5f), tertiaryAccent)
    )
    ringConfigs.forEach { (rScale, angles, ringColor) ->
        val steps = 36
        var prevOffset: Offset? = null
        for (i in 0..steps) {
            val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
            val raw = Vec3(cos(theta) * rScale, sin(theta) * rScale, 0f)
            val rot = rotateVec3(raw, angles.x, angles.y, angles.z)
            val (pt, depth) = projectVec3(rot, center, radius)
            if (prevOffset != null) {
                val depthAlpha = (0.28f + (depth - 0.7f) * 0.85f).coerceIn(0.22f, 0.95f)
                drawLine(
                    color = ringColor.copy(alpha = depthAlpha),
                    start = prevOffset!!,
                    end = pt,
                    strokeWidth = (1.6f * depth).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            prevOffset = pt
        }
    }

    val nodeCount = 6
    for (i in 0 until nodeCount) {
        val t = fastRad + i * (2f * PI.toFloat() / nodeCount)
        val raw = Vec3(cos(t) * 0.84f, sin(t) * 0.84f, 0f)
        val rot = rotateVec3(raw, 0.75f, phaseRad, 0.25f)
        val (pt, depth) = projectVec3(rot, center, radius)
        drawCircle(
            color = if (i % 2 == 0) primaryGlow else secondaryAccent,
            radius = (3.2f * depth * (1f + wave * 0.35f)).dp.toPx(),
            center = pt
        )
    }
}

private fun DrawScope.drawQuantumVortex3D(
    center: Offset,
    radius: Float,
    phaseRad: Float,
    fastRad: Float,
    primaryGlow: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    wave: Float
) {
    val turns = 2
    val samples = 48
    for (strand in 0..1) {
        val phaseShift = strand * PI.toFloat()
        var prev: Offset? = null
        val strandColor = if (strand == 0) primaryGlow else secondaryAccent
        for (i in 0..samples) {
            val u = i.toFloat() / samples
            val angle = u * turns * 2f * PI.toFloat() + fastRad
            val r = 0.42f + 0.42f * sin(u * PI.toFloat())
            val raw = Vec3(
                x = cos(angle + phaseShift) * r,
                y = (u - 0.5f) * 1.45f,
                z = sin(angle + phaseShift) * r
            )
            val rot = rotateVec3(raw, 0.45f, phaseRad, 0.35f)
            val (pt, depth) = projectVec3(rot, center, radius)
            if (prev != null) {
                drawLine(
                    color = strandColor.copy(alpha = (0.35f + depth * 0.45f).coerceIn(0.25f, 0.95f)),
                    start = prev!!,
                    end = pt,
                    strokeWidth = (2.1f * depth).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            if (i % 6 == 0) {
                drawCircle(
                    color = tertiaryAccent.copy(alpha = 0.9f),
                    radius = (2.8f * depth * (1f + wave * 0.3f)).dp.toPx(),
                    center = pt
                )
            }
            prev = pt
        }
    }
}

private fun DrawScope.drawCyberPrism3D(
    center: Offset,
    radius: Float,
    phaseRad: Float,
    fastRad: Float,
    primaryGlow: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color
) {
    val vertices = listOf(
        Vec3(0f, -0.88f, 0f),
        Vec3(0f, 0.88f, 0f),
        Vec3(0.78f, 0f, 0f),
        Vec3(-0.78f, 0f, 0f),
        Vec3(0f, 0f, 0.78f),
        Vec3(0f, 0f, -0.78f)
    )
    val projected = vertices.map { v ->
        val rot = rotateVec3(v, 0.42f, phaseRad * 1.4f, sin(fastRad) * 0.25f)
        projectVec3(rot, center, radius)
    }
    val edges = listOf(
        0 to 2, 0 to 3, 0 to 4, 0 to 5,
        1 to 2, 1 to 3, 1 to 4, 1 to 5,
        2 to 4, 4 to 3, 3 to 5, 5 to 2
    )
    edges.forEachIndexed { idx, (a, b) ->
        val (pA, dA) = projected[a]
        val (pB, dB) = projected[b]
        val avgDepth = (dA + dB) * 0.5f
        val edgeColor = when (idx % 3) {
            0 -> primaryGlow
            1 -> secondaryAccent
            else -> tertiaryAccent
        }
        drawLine(
            color = edgeColor.copy(alpha = (0.3f + avgDepth * 0.55f).coerceIn(0.3f, 0.95f)),
            start = pA,
            end = pB,
            strokeWidth = (2.2f * avgDepth).dp.toPx(),
            cap = StrokeCap.Round
        )
    }
    projected.forEach { (pt, depth) ->
        drawCircle(
            color = primaryGlow,
            radius = (3.4f * depth).dp.toPx(),
            center = pt
        )
    }
}

private fun DrawScope.drawPulseWave3D(
    center: Offset,
    radius: Float,
    phaseRad: Float,
    phaseDeg: Float,
    primaryGlow: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    wave: Float,
    pulse: Float
) {
    for (ring in 1..3) {
        val ratio = ((phaseDeg / 360f) + ring / 3f) % 1f
        val r = radius * (0.38f + ratio * 0.52f)
        val alpha = (1f - ratio) * (0.55f + wave * 0.4f)
        val wavePath = Path()
        val steps = 40
        for (i in 0..steps) {
            val theta = (i.toFloat() / steps) * 2f * PI.toFloat()
            val wobble = 1f + 0.06f * sin(theta * 6f + phaseRad * 3f) * (0.4f + wave)
            val x = center.x + r * wobble * cos(theta)
            val y = center.y + r * wobble * sin(theta) * (0.85f + 0.15f * cos(phaseRad))
            if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
        }
        wavePath.close()
        val color = when (ring) {
            1 -> primaryGlow
            2 -> secondaryAccent
            else -> tertiaryAccent
        }
        drawPath(
            path = wavePath,
            color = color.copy(alpha = alpha.coerceIn(0.08f, 0.92f)),
            style = Stroke(width = (2.4f * pulse).dp.toPx())
        )
    }
}
