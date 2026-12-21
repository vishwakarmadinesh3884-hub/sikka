package com.example.ui.hud

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal data class Vec3(val x: Float, val y: Float, val z: Float)

private enum class MeshTone {
    ARMOR_PRIMARY,
    FACEPLATE_ACCENT,
    EMISSIVE_CORE,
    DARK_CHASSIS
}

private data class Tri3D(
    val a: Vec3,
    val b: Vec3,
    val c: Vec3,
    val tone: MeshTone
)

private data class ProjectedTri(
    val p1: Offset,
    val p2: Offset,
    val p3: Offset,
    val avgZ: Float,
    val light: Float,
    val tone: MeshTone
)

internal fun rotateVec3(p: Vec3, rx: Float, ry: Float, rz: Float): Vec3 {
    val cosY = cos(ry)
    val sinY = sin(ry)
    val x1 = p.x * cosY + p.z * sinY
    val z1 = -p.x * sinY + p.z * cosY

    val cosX = cos(rx)
    val sinX = sin(rx)
    val y2 = p.y * cosX - z1 * sinX
    val z2 = p.y * sinX + z1 * cosX

    val cosZ = cos(rz)
    val sinZ = sin(rz)
    val x3 = x1 * cosZ - y2 * sinZ
    val y3 = x1 * sinZ + y2 * cosZ
    return Vec3(x3, y3, z2)
}

internal fun projectVec3(
    p: Vec3,
    center: Offset,
    scale: Float,
    perspective: Float = 2.75f
): Pair<Offset, Float> {
    val denom = (perspective - p.z * 0.62f).coerceAtLeast(0.55f)
    val factor = perspective / denom
    return Offset(
        x = center.x + p.x * scale * factor,
        y = center.y + p.y * scale * factor
    ) to factor
}

private fun buildStarkHelmetMesh(): List<Tri3D> {
    val tris = mutableListOf<Tri3D>()

    fun addQuad(p1: Vec3, p2: Vec3, p3: Vec3, p4: Vec3, tone: MeshTone) {
        tris.add(Tri3D(p1, p2, p3, tone))
        tris.add(Tri3D(p1, p3, p4, tone))
    }

    fun mirrorX(v: Vec3) = Vec3(-v.x, v.y, v.z)

    // Symmetric right-side + mirrored left-side helper
    fun addSymmetricQuad(p1: Vec3, p2: Vec3, p3: Vec3, p4: Vec3, tone: MeshTone) {
        addQuad(p1, p2, p3, p4, tone)
        addQuad(mirrorX(p1), mirrorX(p4), mirrorX(p3), mirrorX(p2), tone)
    }

    fun addSymmetricTri(p1: Vec3, p2: Vec3, p3: Vec3, tone: MeshTone) {
        tris.add(Tri3D(p1, p2, p3, tone))
        tris.add(Tri3D(mirrorX(p1), mirrorX(p3), mirrorX(p2), tone))
    }

    // Key helmet landmarks (normalized in ~[-0.75..0.75])
    val crownTop = Vec3(0f, -0.78f, 0.04f)
    val crownFront = Vec3(0f, -0.66f, 0.44f)
    val crownBack = Vec3(0f, -0.62f, -0.44f)
    val browCenter = Vec3(0f, -0.34f, 0.62f)
    val noseBridge = Vec3(0f, -0.10f, 0.68f)
    val noseTip = Vec3(0f, 0.14f, 0.67f)
    val upperLip = Vec3(0f, 0.34f, 0.61f)
    val chinTip = Vec3(0f, 0.64f, 0.48f)
    val chinBottom = Vec3(0f, 0.68f, 0.16f)

    // Right-side dome & temple vertices
    val domeMidR = Vec3(0.34f, -0.62f, 0.24f)
    val domeBackR = Vec3(0.38f, -0.50f, -0.34f)
    val templeTopR = Vec3(0.50f, -0.36f, 0.28f)
    val templeMidR = Vec3(0.56f, -0.10f, 0.12f)
    val backHeadMidR = Vec3(0.46f, -0.14f, -0.44f)
    val neckBack = Vec3(0f, 0.38f, -0.50f)
    val neckBackR = Vec3(0.36f, 0.34f, -0.40f)

    // Faceplate ridge & cheek vertices
    val browOuterR = Vec3(0.30f, -0.42f, 0.50f)
    val eyeOuterTopR = Vec3(0.42f, -0.22f, 0.46f)
    val eyeInnerTopR = Vec3(0.10f, -0.18f, 0.64f)
    val eyeInnerBotR = Vec3(0.11f, -0.09f, 0.64f)
    val eyeOuterBotR = Vec3(0.40f, -0.12f, 0.47f)

    val cheekHighR = Vec3(0.48f, 0.04f, 0.34f)
    val cheekLowR = Vec3(0.43f, 0.28f, 0.32f)
    val jawOuterR = Vec3(0.35f, 0.48f, 0.24f)
    val jawEdgeR = Vec3(0.20f, 0.58f, 0.38f)

    val earPodTopR = Vec3(0.58f, -0.14f, 0.02f)
    val earPodBotR = Vec3(0.56f, 0.22f, -0.04f)
    val earPodBackR = Vec3(0.50f, 0.12f, -0.28f)

    // 1. Cranium / Helmet Shell (Primary armor cyan-steel)
    addSymmetricTri(crownTop, crownFront, domeMidR, MeshTone.ARMOR_PRIMARY)
    addSymmetricTri(crownTop, domeMidR, domeBackR, MeshTone.ARMOR_PRIMARY)
    addSymmetricTri(crownTop, domeBackR, crownBack, MeshTone.ARMOR_PRIMARY)
    addSymmetricQuad(crownFront, browOuterR, templeTopR, domeMidR, MeshTone.ARMOR_PRIMARY)
    addSymmetricQuad(domeMidR, templeTopR, templeMidR, domeBackR, MeshTone.ARMOR_PRIMARY)
    addSymmetricQuad(domeBackR, templeMidR, backHeadMidR, crownBack, MeshTone.ARMOR_PRIMARY)
    addSymmetricQuad(crownBack, backHeadMidR, neckBackR, neckBack, MeshTone.DARK_CHASSIS)

    // 2. Forehead & Brow Faceplate (Gold / Secondary accent)
    addSymmetricTri(crownFront, browCenter, browOuterR, MeshTone.FACEPLATE_ACCENT)
    addSymmetricQuad(browCenter, eyeInnerTopR, eyeOuterTopR, browOuterR, MeshTone.FACEPLATE_ACCENT)
    addSymmetricTri(browOuterR, eyeOuterTopR, templeTopR, MeshTone.ARMOR_PRIMARY)
    addSymmetricQuad(browCenter, noseBridge, eyeInnerBotR, eyeInnerTopR, MeshTone.FACEPLATE_ACCENT)

    // 3. Glowing Stark Visor Eye Slits (Emissive Core)
    addSymmetricQuad(eyeInnerTopR, eyeInnerBotR, eyeOuterBotR, eyeOuterTopR, MeshTone.EMISSIVE_CORE)

    // 4. Nose Bridge, Cheekbones & Jaw (Faceplate Accent + Armor Side Panels)
    addSymmetricQuad(eyeInnerBotR, noseBridge, noseTip, eyeOuterBotR, MeshTone.FACEPLATE_ACCENT)
    addSymmetricQuad(eyeOuterTopR, eyeOuterBotR, cheekHighR, templeTopR, MeshTone.ARMOR_PRIMARY)
    addSymmetricQuad(eyeOuterBotR, noseTip, upperLip, cheekLowR, MeshTone.FACEPLATE_ACCENT)
    addSymmetricTri(eyeOuterBotR, cheekLowR, cheekHighR, MeshTone.FACEPLATE_ACCENT)
    addSymmetricQuad(noseTip, upperLip, chinTip, jawEdgeR, MeshTone.FACEPLATE_ACCENT)
    addSymmetricQuad(upperLip, jawEdgeR, jawOuterR, cheekLowR, MeshTone.FACEPLATE_ACCENT)
    addSymmetricTri(jawEdgeR, chinTip, chinBottom, MeshTone.FACEPLATE_ACCENT)
    addSymmetricTri(jawEdgeR, chinBottom, jawOuterR, MeshTone.ARMOR_PRIMARY)

    // 5. Side Armor, Ear Pods & Jawline Enclosure
    addSymmetricQuad(templeTopR, cheekHighR, earPodTopR, templeMidR, MeshTone.ARMOR_PRIMARY)
    addSymmetricQuad(cheekHighR, cheekLowR, earPodBotR, earPodTopR, MeshTone.ARMOR_PRIMARY)
    addSymmetricQuad(cheekLowR, jawOuterR, chinBottom, earPodBotR, MeshTone.ARMOR_PRIMARY)
    addSymmetricQuad(templeMidR, earPodTopR, earPodBotR, earPodBackR, MeshTone.DARK_CHASSIS)
    addSymmetricQuad(templeMidR, earPodBackR, neckBackR, backHeadMidR, MeshTone.ARMOR_PRIMARY)
    addSymmetricTri(earPodBotR, chinBottom, neckBackR, MeshTone.DARK_CHASSIS)
    addSymmetricTri(earPodBotR, neckBackR, earPodBackR, MeshTone.DARK_CHASSIS)

    // Mouth Vent Slit (Emissive Thin Strip)
    val mouthInnerR = Vec3(0.14f, 0.37f, 0.56f)
    val mouthLowerR = Vec3(0.12f, 0.43f, 0.54f)
    val mouthCenterLower = Vec3(0f, 0.42f, 0.57f)
    addSymmetricQuad(upperLip, mouthCenterLower, mouthLowerR, mouthInnerR, MeshTone.DARK_CHASSIS)

    return tris
}

private fun buildArcReactor3DMesh(): List<Tri3D> {
    val tris = mutableListOf<Tri3D>()

    fun addQuad(p1: Vec3, p2: Vec3, p3: Vec3, p4: Vec3, tone: MeshTone) {
        tris.add(Tri3D(p1, p2, p3, tone))
        tris.add(Tri3D(p1, p3, p4, tone))
    }

    // 1. 10 Extruded 3D Electromagnetic Coil Blocks around outer ring
    val coilCount = 10
    val innerR = 0.52f
    val outerR = 0.80f
    val zFront = 0.16f
    val zBack = -0.16f

    for (i in 0 until coilCount) {
        val centerAngle = i * (2f * PI.toFloat() / coilCount)
        val halfSpan = 0.14f
        val a0 = centerAngle - halfSpan
        val a1 = centerAngle + halfSpan

        val fi0 = Vec3(cos(a0) * innerR, sin(a0) * innerR, zFront)
        val fi1 = Vec3(cos(a1) * innerR, sin(a1) * innerR, zFront)
        val fo0 = Vec3(cos(a0) * outerR, sin(a0) * outerR, zFront * 0.72f)
        val fo1 = Vec3(cos(a1) * outerR, sin(a1) * outerR, zFront * 0.72f)

        val bi0 = Vec3(cos(a0) * innerR, sin(a0) * innerR, zBack)
        val bi1 = Vec3(cos(a1) * innerR, sin(a1) * innerR, zBack)
        val bo0 = Vec3(cos(a0) * outerR, sin(a0) * outerR, zBack * 0.72f)
        val bo1 = Vec3(cos(a1) * outerR, sin(a1) * outerR, zBack * 0.72f)

        // Front & back faces of coil
        addQuad(fi0, fo0, fo1, fi1, MeshTone.FACEPLATE_ACCENT)
        addQuad(bi0, bi1, bo1, bo0, MeshTone.DARK_CHASSIS)
        // Outer, inner & side faces
        addQuad(fo0, bo0, bo1, fo1, MeshTone.ARMOR_PRIMARY)
        addQuad(fi0, fi1, bi1, bi0, MeshTone.EMISSIVE_CORE)
        addQuad(fi0, bi0, bo0, fo0, MeshTone.FACEPLATE_ACCENT)
        addQuad(fi1, fo1, bo1, bi1, MeshTone.FACEPLATE_ACCENT)
    }

    // 2. Inner Glowing Palladium Ring (18-segment 3D torus)
    val ringSegs = 18
    val rIn = 0.34f
    val rOut = 0.48f
    val rZ = 0.11f
    for (i in 0 until ringSegs) {
        val a0 = i * (2f * PI.toFloat() / ringSegs)
        val a1 = (i + 1) * (2f * PI.toFloat() / ringSegs)
        val p0 = Vec3(cos(a0) * rIn, sin(a0) * rIn, rZ)
        val p1 = Vec3(cos(a1) * rIn, sin(a1) * rIn, rZ)
        val p2 = Vec3(cos(a1) * rOut, sin(a1) * rOut, rZ * 0.65f)
        val p3 = Vec3(cos(a0) * rOut, sin(a0) * rOut, rZ * 0.65f)
        addQuad(p0, p1, p2, p3, MeshTone.ARMOR_PRIMARY)

        val b0 = Vec3(cos(a0) * rIn, sin(a0) * rIn, -rZ)
        val b1 = Vec3(cos(a1) * rIn, sin(a1) * rIn, -rZ)
        val b2 = Vec3(cos(a1) * rOut, sin(a1) * rOut, -rZ * 0.65f)
        val b3 = Vec3(cos(a0) * rOut, sin(a0) * rOut, -rZ * 0.65f)
        addQuad(b0, b3, b2, b1, MeshTone.DARK_CHASSIS)
    }

    // 3. Central Inverted Mark-VI Stark Triangle 3D Prism
    val triR = 0.30f
    val tZFront = 0.19f
    val tZBack = -0.14f
    val tv = (0..2).map { idx ->
        // Inverted triangle pointing down (y positive at bottom)
        val ang = (PI / 2.0 + idx * 2.0 * PI / 3.0).toFloat()
        Vec3(cos(ang) * triR, sin(ang) * triR, tZFront)
    }
    val bv = tv.map { Vec3(it.x * 0.85f, it.y * 0.85f, tZBack) }
    val centerFront = Vec3(0f, 0f, tZFront + 0.06f)

    for (i in 0..2) {
        val next = (i + 1) % 3
        tris.add(Tri3D(centerFront, tv[i], tv[next], MeshTone.EMISSIVE_CORE))
        addQuad(tv[i], bv[i], bv[next], tv[next], MeshTone.EMISSIVE_CORE)
    }
    tris.add(Tri3D(bv[0], bv[2], bv[1], MeshTone.ARMOR_PRIMARY))

    return tris
}

private val cachedHelmetMesh: List<Tri3D> by lazy { buildStarkHelmetMesh() }
private val cachedReactorMesh: List<Tri3D> by lazy { buildArcReactor3DMesh() }

internal fun DrawScope.drawStarkHelmet3D(
    center: Offset,
    radius: Float,
    yawRad: Float,
    pitchRad: Float,
    phaseRad: Float,
    primaryGlow: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    surfaceBg: Color,
    wave: Float
) {
    // 1. Holographic orbital targeting ring behind helmet
    draw3DTargetingRings(
        center = center,
        radius = radius,
        phaseRad = phaseRad,
        primaryGlow = primaryGlow,
        secondaryAccent = secondaryAccent,
        wave = wave
    )

    // 2. Render Z-sorted 3D Mark-VII Helmet Mesh
    drawShadedMesh3D(
        mesh = cachedHelmetMesh,
        center = center,
        scale = radius * 0.98f,
        rotX = pitchRad,
        rotY = yawRad,
        rotZ = sin(phaseRad * 0.5f) * 0.04f,
        primaryGlow = primaryGlow,
        secondaryAccent = secondaryAccent,
        tertiaryAccent = tertiaryAccent,
        surfaceBg = surfaceBg,
        emissiveBoost = 0.72f + wave * 0.28f
    )
}

internal fun DrawScope.drawArcReactor3DModel(
    center: Offset,
    radius: Float,
    yawRad: Float,
    pitchRad: Float,
    phaseRad: Float,
    primaryGlow: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    surfaceBg: Color,
    wave: Float
) {
    draw3DTargetingRings(
        center = center,
        radius = radius,
        phaseRad = phaseRad,
        primaryGlow = primaryGlow,
        secondaryAccent = secondaryAccent,
        wave = wave
    )

    // Soft core volumetric bloom behind triangle
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.42f + wave * 0.2f),
                primaryGlow.copy(alpha = 0.45f),
                primaryGlow.copy(alpha = 0f)
            ),
            center = center,
            radius = radius * 0.46f
        ),
        radius = radius * 0.46f,
        center = center
    )

    drawShadedMesh3D(
        mesh = cachedReactorMesh,
        center = center,
        scale = radius * 0.94f,
        rotX = pitchRad,
        rotY = yawRad,
        rotZ = phaseRad * 0.45f,
        primaryGlow = primaryGlow,
        secondaryAccent = secondaryAccent,
        tertiaryAccent = tertiaryAccent,
        surfaceBg = surfaceBg,
        emissiveBoost = 0.8f + wave * 0.2f
    )
}

private fun DrawScope.draw3DTargetingRings(
    center: Offset,
    radius: Float,
    phaseRad: Float,
    primaryGlow: Color,
    secondaryAccent: Color,
    wave: Float
) {
    // Tilted 3D calibration ring
    val steps = 40
    var prev: Offset? = null
    for (i in 0..steps) {
        val theta = (i.toFloat() / steps) * 2f * PI.toFloat()
        val raw = Vec3(cos(theta) * 0.94f, sin(theta) * 0.94f, 0f)
        val rot = rotateVec3(raw, 1.15f, phaseRad * 0.7f, 0.28f)
        val (pt, depth) = projectVec3(rot, center, radius)
        if (prev != null && i % 2 == 0) {
            drawLine(
                color = primaryGlow.copy(alpha = (0.28f + depth * 0.28f).coerceIn(0.18f, 0.75f)),
                start = prev!!,
                end = pt,
                strokeWidth = (1.3f * depth).dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        prev = pt
    }

    // Secondary gold targeting ring
    var prevGold: Offset? = null
    for (i in 0..steps) {
        val theta = (i.toFloat() / steps) * 2f * PI.toFloat()
        val raw = Vec3(cos(theta) * 0.86f, sin(theta) * 0.86f, 0f)
        val rot = rotateVec3(raw, -0.82f, -phaseRad * 0.9f, -0.35f)
        val (pt, depth) = projectVec3(rot, center, radius)
        if (prevGold != null && i % 3 != 0) {
            drawLine(
                color = secondaryAccent.copy(alpha = (0.22f + wave * 0.35f).coerceIn(0.2f, 0.7f)),
                start = prevGold!!,
                end = pt,
                strokeWidth = (1.1f * depth).dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        prevGold = pt
    }
}

private fun DrawScope.drawShadedMesh3D(
    mesh: List<Tri3D>,
    center: Offset,
    scale: Float,
    rotX: Float,
    rotY: Float,
    rotZ: Float,
    primaryGlow: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    surfaceBg: Color,
    emissiveBoost: Float
) {
    // Directional light coming from upper-front-left
    val lx = -0.45f
    val ly = -0.55f
    val lz = 0.70f
    val lLen = sqrt(lx * lx + ly * ly + lz * lz)
    val lightDir = Vec3(lx / lLen, ly / lLen, lz / lLen)

    val projected = ArrayList<ProjectedTri>(mesh.size)
    for (tri in mesh) {
        val ra = rotateVec3(tri.a, rotX, rotY, rotZ)
        val rb = rotateVec3(tri.b, rotX, rotY, rotZ)
        val rc = rotateVec3(tri.c, rotX, rotY, rotZ)

        // Face normal for directional lighting
        val ux = rb.x - ra.x
        val uy = rb.y - ra.y
        val uz = rb.z - ra.z
        val vx = rc.x - ra.x
        val vy = rc.y - ra.y
        val vz = rc.z - ra.z
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        val dot = ((nx * lightDir.x + ny * lightDir.y + nz * lightDir.z) / nLen)
        val absLight = (0.35f + kotlin.math.abs(dot) * 0.65f).coerceIn(0.25f, 1f)

        val (p1, _) = projectVec3(ra, center, scale)
        val (p2, _) = projectVec3(rb, center, scale)
        val (p3, _) = projectVec3(rc, center, scale)
        val avgZ = (ra.z + rb.z + rc.z) / 3f

        projected.add(
            ProjectedTri(
                p1 = p1,
                p2 = p2,
                p3 = p3,
                avgZ = avgZ,
                light = absLight,
                tone = tri.tone
            )
        )
    }

    // Painter's algorithm: draw furthest triangles first
    projected.sortBy { it.avgZ }

    val edgeWidth = 1.05.dp.toPx()
    val emissiveEdgeWidth = 1.5.dp.toPx()

    for (t in projected) {
        val path = Path().apply {
            moveTo(t.p1.x, t.p1.y)
            lineTo(t.p2.x, t.p2.y)
            lineTo(t.p3.x, t.p3.y)
            close()
        }

        val (fillColor, edgeColor) = when (t.tone) {
            MeshTone.ARMOR_PRIMARY -> {
                val fill = primaryGlow.copy(alpha = (0.16f + t.light * 0.24f).coerceIn(0.14f, 0.44f))
                val edge = primaryGlow.copy(alpha = (0.52f + t.light * 0.42f).coerceIn(0.45f, 0.95f))
                fill to edge
            }
            MeshTone.FACEPLATE_ACCENT -> {
                val fill = secondaryAccent.copy(alpha = (0.18f + t.light * 0.26f).coerceIn(0.16f, 0.48f))
                val edge = secondaryAccent.copy(alpha = (0.58f + t.light * 0.38f).coerceIn(0.5f, 0.96f))
                fill to edge
            }
            MeshTone.DARK_CHASSIS -> {
                val fill = surfaceBg.copy(alpha = 0.78f)
                val edge = tertiaryAccent.copy(alpha = 0.38f)
                fill to edge
            }
            MeshTone.EMISSIVE_CORE -> {
                val fill = Color.White.copy(alpha = (0.68f * emissiveBoost).coerceIn(0.45f, 0.92f))
                val edge = primaryGlow.copy(alpha = 0.98f)
                fill to edge
            }
        }

        drawPath(path = path, color = fillColor)
        drawPath(
            path = path,
            color = edgeColor,
            style = Stroke(
                width = if (t.tone == MeshTone.EMISSIVE_CORE) emissiveEdgeWidth else edgeWidth
            )
        )
    }
}
