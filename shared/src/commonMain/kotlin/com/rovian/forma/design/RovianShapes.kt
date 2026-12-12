package com.rovian.forma.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** UI 27 radius scale (dp). Nested corners: inner = outer - padding. */
object RovianRadii {
    val xs = 8.dp
    val sm = 12.dp
    val md = 18.dp
    val lg = 28.dp
    val xl = 36.dp
    val xxl = 44.dp
}

/**
 * A continuous ("squircle") rounded rectangle: the curve eases into the straight edge instead of
 * meeting it at a hard tangent, like iOS app icons and Apple hardware. No sharp corners anywhere.
 *
 * The corner is three cubic segments that start 1.53 x radius from the corner (the well-known
 * reverse-engineered iOS continuous-corner constants). If the box is too small for that, the
 * radius shrinks to fit.
 */
@Immutable
class ContinuousRoundedShape(private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val wanted = with(density) { radius.toPx() }
        val r = min(wanted, min(w, h) / 2f / K0).coerceAtLeast(0f)
        if (r <= 0.5f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        val path = Path()
        // Corners clockwise: origin, the direction back along the incoming edge, the outgoing edge direction.
        val corners = listOf(
            Triple(Offset(0f, 0f), Offset(0f, 1f), Offset(1f, 0f)),
            Triple(Offset(w, 0f), Offset(-1f, 0f), Offset(0f, 1f)),
            Triple(Offset(w, h), Offset(0f, -1f), Offset(-1f, 0f)),
            Triple(Offset(0f, h), Offset(1f, 0f), Offset(0f, -1f)),
        )
        corners.forEachIndexed { i, (o, inDir, outDir) ->
            fun p(inK: Float, outK: Float) = Offset(o.x + (inDir.x * inK + outDir.x * outK) * r, o.y + (inDir.y * inK + outDir.y * outK) * r)
            val start = p(K0, 0f)
            if (i == 0) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
            cubic(path, p(K1, 0f), p(K2, 0f), p(K3, K4))
            cubic(path, p(K5, K6), p(K6, K5), p(K4, K3))
            cubic(path, p(0f, K2), p(0f, K1), p(0f, K0))
        }
        path.close()
        return Outline.Generic(path)
    }

    private fun cubic(path: Path, a: Offset, b: Offset, c: Offset) = path.cubicTo(a.x, a.y, b.x, b.y, c.x, c.y)

    override fun equals(other: Any?): Boolean = other is ContinuousRoundedShape && other.radius == radius
    override fun hashCode(): Int = radius.hashCode()

    private companion object {
        const val K0 = 1.52866483f
        const val K1 = 1.08849296f
        const val K2 = 0.86840694f
        const val K3 = 0.63149379f
        const val K4 = 0.07491100f
        const val K5 = 0.37282383f
        const val K6 = 0.16905956f
    }
}

/** Pills stay true half-rounds. */
val PillShape: Shape = RoundedCornerShape(50)
