package com.example.drishtijava.ui.theme

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

val DrishtiShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(20.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

object ComponentShapes {
    val CardShape = RoundedCornerShape(20.dp)
    val BottomSheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val DialogShape = RoundedCornerShape(28.dp)
    val MenuGroupShape = RoundedCornerShape(20.dp)
    val MenuItemShape = RoundedCornerShape(8.dp)
    val PillShape = CircleShape
    val ControlDockShape = ExpressiveSquircleShape(28.dp, smoothnessPercent = 60)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun segmentedGroupShape(
    isFirst: Boolean,
    isLast: Boolean,
    pressed: Boolean,
    outer: Dp = 20.dp,
    inner: Dp = 5.dp,
    reducedMotion: Boolean = rememberReducedMotion()
): Shape {
    val targetTop = if (isFirst || pressed) outer else inner
    val targetBottom = if (isLast || pressed) outer else inner
    if (reducedMotion) {
        return RoundedCornerShape(
            topStart = targetTop,
            topEnd = targetTop,
            bottomStart = targetBottom,
            bottomEnd = targetBottom
        )
    }
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val top by animateDpAsState(targetTop, spec, label = "segmentTop")
    val bottom by animateDpAsState(targetBottom, spec, label = "segmentBottom")
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val profileAvatarPolygons by lazy {
    listOf(
        MaterialShapes.Sunny,
        MaterialShapes.Cookie4Sided,
        MaterialShapes.Cookie6Sided,
        MaterialShapes.Cookie7Sided,
        MaterialShapes.Cookie9Sided,
        MaterialShapes.Cookie12Sided,
        MaterialShapes.Clover8Leaf,
        MaterialShapes.Puffy,
        MaterialShapes.Bun
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val profileAvatarShapeCache by lazy {
    arrayOfNulls<Shape>(profileAvatarPolygons.size * 8)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun profileBadgeShape(seed: String): Shape {
    val hash = seed.hashCode() and Int.MAX_VALUE
    val polygonIndex = hash % profileAvatarPolygons.size
    val rotationStep = (hash / profileAvatarPolygons.size) % 8
    val cacheIndex = polygonIndex * 8 + rotationStep
    return profileAvatarShapeCache[cacheIndex] ?: run {
        val polygon = profileAvatarPolygons[polygonIndex]
        val sourcePath = polygon.toPath(startAngle = rotationStep * 45)
        FittedPolygonShape(Path().apply { addPath(sourcePath) }.settled()).also {
            profileAvatarShapeCache[cacheIndex] = it
        }
    }
}

internal fun Path.settled(): Path = apply { getBounds() }

/** Fits rotated polygon bounds inside target box so edges never clip. */
internal class FittedPolygonShape(
    private val sourcePath: Path
) : Shape {
    private val sourceBounds = sourcePath.getBounds()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path().apply { addPath(sourcePath) }
        if (sourceBounds.width > 0f && sourceBounds.height > 0f && size.width > 0f && size.height > 0f) {
            val scale = minOf(size.width / sourceBounds.width, size.height / sourceBounds.height)
            path.translate(-sourceBounds.center)
            path.transform(Matrix().apply { scale(scale, scale) })
            path.translate(Offset(size.width / 2f, size.height / 2f))
        }
        return Outline.Generic(path.settled())
    }
}

/** Figma-style continuous corner smoothing (ported from Metrolist ExpressiveMiniPlayerShape). */
class ExpressiveSquircleShape(
    private val topStart: Dp,
    private val topEnd: Dp,
    private val bottomEnd: Dp,
    private val bottomStart: Dp,
    private val smoothnessPercent: Int = 60
) : Shape {
    constructor(radius: Dp, smoothnessPercent: Int = 60) :
        this(radius, radius, radius, radius, smoothnessPercent)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val ltr = layoutDirection == LayoutDirection.Ltr
        val tl = with(density) { (if (ltr) topStart else topEnd).toPx() }
        val tr = with(density) { (if (ltr) topEnd else topStart).toPx() }
        val br = with(density) { (if (ltr) bottomEnd else bottomStart).toPx() }
        val bl = with(density) { (if (ltr) bottomStart else bottomEnd).toPx() }
        val smoothing = (smoothnessPercent / 100f).coerceIn(0f, 1f)
        val w = size.width
        val h = size.height
        val maxRadius = min(w, h) / 2f
        val path = Path()
        val tlP = CornerParams.of(min(tl, maxRadius), smoothing, maxRadius)
        val trP = CornerParams.of(min(tr, maxRadius), smoothing, maxRadius)
        val brP = CornerParams.of(min(br, maxRadius), smoothing, maxRadius)
        val blP = CornerParams.of(min(bl, maxRadius), smoothing, maxRadius)

        path.moveTo(tlP.p, 0f)
        path.lineTo(w - trP.p, 0f)
        trP.append(path, w - trP.p, 0f, 0)
        path.lineTo(w, h - brP.p)
        brP.append(path, w, h - brP.p, 1)
        path.lineTo(blP.p, h)
        blP.append(path, blP.p, h, 2)
        path.lineTo(0f, tlP.p)
        tlP.append(path, 0f, tlP.p, 3)
        path.close()
        return Outline.Generic(path.settled())
    }

    private class CornerParams(
        val radius: Float,
        val p: Float,
        val a: Float,
        val b: Float,
        val c: Float,
        val d: Float,
        val arcLength: Float,
        val arcMeasureDeg: Float,
        val betaDeg: Float
    ) {
        fun append(path: Path, startX: Float, startY: Float, quarterTurns: Int) {
            if (radius <= 0f) return

            fun rot(x: Float, y: Float): Pair<Float, Float> = when (quarterTurns % 4) {
                0 -> x to y
                1 -> -y to x
                2 -> -x to -y
                else -> y to -x
            }

            fun abs(x: Float, y: Float): Pair<Float, Float> {
                val (rx, ry) = rot(x, y)
                return (startX + rx) to (startY + ry)
            }

            val c1 = abs(a, 0f)
            val c2 = abs(a + b, 0f)
            val e1 = abs(a + b + c, d)
            path.cubicTo(c1.first, c1.second, c2.first, c2.second, e1.first, e1.second)
            val theta = arcMeasureDeg * PI.toFloat() / 180f
            val beta = betaDeg * PI.toFloat() / 180f
            val k = if (theta <= 0f) 0f else (4f / 3f) * tan(theta / 4f) * radius
            val sx = a + b + c
            val sy = d
            val ex = sx + arcLength
            val ey = sy + arcLength
            val u0x = cos(beta)
            val u0y = sin(beta)
            val u1x = cos(beta + theta)
            val u1y = sin(beta + theta)
            val ac1 = abs(sx + u0x * k, sy + u0y * k)
            val ac2 = abs(ex - u1x * k, ey - u1y * k)
            val ae = abs(ex, ey)
            path.cubicTo(ac1.first, ac1.second, ac2.first, ac2.second, ae.first, ae.second)
            val s1 = abs(ex + d, ey + c)
            val s2 = abs(ex + d, ey + b + c)
            val s3 = abs(ex + d, ey + a + b + c)
            path.cubicTo(s1.first, s1.second, s2.first, s2.second, s3.first, s3.second)
        }

        companion object {
            fun of(radius: Float, smoothing: Float, budget: Float): CornerParams {
                if (radius <= 0f) return CornerParams(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
                var s = smoothing
                val maxSmoothing = budget / radius - 1f
                s = min(s, maxSmoothing).coerceAtLeast(0f)
                val p = min((1f + s) * radius, budget)
                val arcMeasure = 90f * (1f - s)
                val arcLen = sin(arcMeasure / 2f * PI.toFloat() / 180f) * radius * sqrt(2f)
                val alpha = (90f - arcMeasure) / 2f
                val p3p4 = radius * tan(alpha / 2f * PI.toFloat() / 180f)
                val beta = 45f * s
                val c = p3p4 * cos(beta * PI.toFloat() / 180f)
                val d = c * tan(beta * PI.toFloat() / 180f)
                val b = (p - arcLen - c - d) / 3f
                val a = 2f * b
                return CornerParams(radius, p, a, b, c, d, arcLen, arcMeasure, beta)
            }
        }
    }
}
