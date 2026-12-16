package app.wayfarer.designsystem.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

@Immutable
data class DonutSegment(val label: String, val value: Float, val color: Color)

/**
 * Hand drawn donut chart. Segments sweep in on first show, tapping a segment selects it
 * (the selected ring grows thicker) and the centre shows that segment's label and value.
 */
@Composable
fun DonutChart(
    segments: List<DonutSegment>,
    centerTitle: String,
    centerValue: String,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    onSegmentSelected: (Int?) -> Unit = {},
    strokeWidth: Dp = 22.dp,
    gapDegrees: Float = 2.5f,
) {
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(segments.map { it.value }) {
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
    }
    val selectedWidth by animateDpAsState(strokeWidth + 8.dp, label = "selectedWidth")
    val total = segments.sumOf { it.value.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
    val describe = segments.joinToString { "${it.label} ${(it.value / total * 100).toInt()} percent" }

    Box(modifier.aspectRatio(1f).semantics { contentDescription = "Spending by category: $describe" }, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(segments) {
                    detectTapGestures { tap ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = min(size.width, size.height) / 2f
                        val distance = hypot(tap.x - center.x, tap.y - center.y)
                        if (distance < radius - strokeWidth.toPx() * 2.2f || distance > radius) {
                            onSegmentSelected(null); return@detectTapGestures
                        }
                        // 0 degrees at 12 o'clock, clockwise, matching how the arcs are drawn.
                        val angle = (Math.toDegrees(atan2((tap.y - center.y).toDouble(), (tap.x - center.x).toDouble())).toFloat() + 450f) % 360f
                        var start = 0f
                        segments.forEachIndexed { i, s ->
                            val span = s.value / total * 360f
                            if (angle in start..start + span) {
                                onSegmentSelected(if (selectedIndex == i) null else i); return@detectTapGestures
                            }
                            start += span
                        }
                    }
                },
        ) {
            val maxStroke = (strokeWidth + 8.dp).toPx()
            val diameter = size.minDimension - maxStroke
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            var start = -90f
            segments.forEachIndexed { i, s ->
                val span = s.value / total * 360f
                val drawn = (span - gapDegrees).coerceAtLeast(0.5f) * sweep.value
                val width = if (i == selectedIndex) selectedWidth.toPx() else strokeWidth.toPx()
                val alpha = if (selectedIndex == null || i == selectedIndex) 1f else 0.35f
                drawArc(
                    color = s.color.copy(alpha = alpha),
                    startAngle = start + gapDegrees / 2f,
                    sweepAngle = drawn,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = width, cap = StrokeCap.Butt),
                )
                start += span
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(centerValue, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
