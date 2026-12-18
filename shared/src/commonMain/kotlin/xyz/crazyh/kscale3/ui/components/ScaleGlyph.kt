package xyz.crazyh.kscale3.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import xyz.crazyh.kscale3.ui.theme.LocalKScaleExtraColors

enum class ScaleState { Ready, Searching, Measuring, Saved, Disconnected }

/** Coordinates match the 200-unit face in the approved SVG. */
@Composable
fun ScaleGlyph(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    state: ScaleState = ScaleState.Ready,
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalKScaleExtraColors.current.dark
    val groove = if (dark) colors.onPrimary else colors.onPrimaryContainer
    val highlight = if (dark) colors.onPrimaryContainer else colors.surface
    val strength = remember { floatArrayOf(.65f, .8f, .95f, 1f, .9f, 1f, .95f, 1f, 1f) }
    val dash = remember {
        Path().apply {
            moveTo(0f, 0f)
            lineTo(1.4f, -1.4f)
            lineTo(8.1f, -1.4f)
            lineTo(9.5f, 0f)
            lineTo(8.1f, 1.4f)
            lineTo(1.4f, 1.4f)
            close()
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val width = size.minDimension
            val compact = width <= 24.dp.toPx()
            val scale = width / (if (width <= 48.dp.toPx() && !compact) 200f else 240f)
            withTransform({
                translate(center.x, center.y)
                scale(scale, scale, Offset.Zero)
            }) {
                if (state == ScaleState.Searching) {
                    for (r in 115..157 step 21) {
                        drawCircle(
                            colors.primary.copy(alpha = (180 - r) / 260f),
                            r.toFloat(),
                            Offset.Zero,
                            style = Stroke(1.25f)
                        )
                    }
                }
                val radius = CornerRadius(34f)
                val face = Size(200f, 200f)
                val edge = colors.outlineVariant
                drawRoundRect(edge, Offset(-100f, -97f), face, radius)
                drawRoundRect(colors.surfaceContainerHigh, Offset(-100f, -100f), face, radius)
                drawRoundRect(
                    if (compact) tint.copy(alpha = .85f) else edge,
                    Offset(-100f, -100f),
                    face,
                    radius,
                    style = Stroke(if (compact) 1.25.dp.toPx() / scale else 1.4f),
                )
                for (col in -1..1 step 2) for (row in -1..1 step 2) {
                    val c = Offset(col * 53.4f, row * 46.7f)
                    if (state == ScaleState.Measuring) drawCircle(
                        colors.primary,
                        32.5f,
                        c,
                        style = Stroke(1.8f)
                    )
                    drawCircle(colors.primary.copy(alpha = .55f), 29.2f, c, style = Stroke(1.4f))
                    drawCircle(colors.primary.copy(alpha = if (dark) .52f else .42f), 24.5f, c)
                    strength.forEachIndexed { i, weight ->
                        val r = 3f + 2.4f * i
                        drawCircle(groove.copy(alpha = .22f * weight), r, c, style = Stroke(.56f))
                        drawCircle(
                            highlight.copy(alpha = (if (dark) .31f else .47f) * weight),
                            r + .75f,
                            c,
                            style = Stroke(.72f)
                        )
                    }
                }
                repeat(4) { i ->
                    withTransform({ translate(-24.25f + i * 13, -72f) }) {
                        drawPath(
                            dash,
                            colors.primary
                        )
                    }
                }
            }
        }
        val badge = when (state) {
            ScaleState.Searching -> Icons.Filled.Bluetooth
            ScaleState.Saved -> Icons.Filled.Check
            ScaleState.Disconnected -> Icons.Filled.LinkOff
            else -> null
        }
        if (badge != null) {
            Surface(
                Modifier.align(Alignment.BottomEnd).padding(7.dp).size(38.dp),
                shape = androidx.compose.foundation.shape.CircleShape, color = colors.primary,
            ) {
                Icon(badge, null, Modifier.padding(7.dp))
            }
        }
    }
}
