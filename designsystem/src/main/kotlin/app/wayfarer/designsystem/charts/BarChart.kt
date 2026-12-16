package app.wayfarer.designsystem.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Daily spending bars that rise in a left to right wave. A dashed line marks the daily average,
 * the highlighted bar (today) uses the accent colour, and tapping a bar reports its index.
 */
@Composable
fun BarChart(
    values: List<Float>,
    barColor: Color,
    highlightColor: Color,
    modifier: Modifier = Modifier,
    highlightIndex: Int? = null,
    averageLineColor: Color = barColor.copy(alpha = 0.6f),
    onBarSelected: (Int) -> Unit = {},
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(values) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 1100, easing = LinearOutSlowInEasing))
    }
    val max = (values.maxOrNull() ?: 0f).takeIf { it > 0f } ?: 1f
    val nonZero = values.filter { it > 0f }
    val average = if (nonZero.isEmpty()) 0f else values.sum() / values.size

    Canvas(
        modifier
            .semantics { contentDescription = "Daily spending for ${values.size} days" }
            .pointerInput(values.size) {
                detectTapGestures { tap ->
                    val slot = size.width / values.size.coerceAtLeast(1)
                    onBarSelected((tap.x / slot).toInt().coerceIn(0, values.lastIndex))
                }
            },
    ) {
        if (values.isEmpty()) return@Canvas
        val slot = size.width / values.size
        val barWidth = slot * 0.62f
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val wave = 8f
        values.forEachIndexed { i, v ->
            // Each bar starts a little after the previous one, so the bars rise as a wave.
            val local = ((progress.value * (values.size + wave) - i) / wave).coerceIn(0f, 1f)
            val h = (v / max) * size.height * local
            if (h <= 0f) return@forEachIndexed
            drawRoundRect(
                color = if (i == highlightIndex) highlightColor else barColor,
                topLeft = Offset(i * slot + (slot - barWidth) / 2f, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = radius,
            )
        }
        if (average > 0f) {
            val y = size.height - (average / max) * size.height
            drawLine(
                color = averageLineColor,
                start = Offset(0f, y),
                end = Offset(size.width * progress.value, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
        }
    }
}
