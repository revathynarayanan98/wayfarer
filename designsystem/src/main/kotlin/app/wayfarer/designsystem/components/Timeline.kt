package app.wayfarer.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.wayfarer.designsystem.theme.WayfarerTheme

/**
 * One stop on a day's timeline: time on the left, a badge on a connecting line, details on the right.
 * The line is drawn with Canvas so it always spans the row height, however long the description is.
 */
@Composable
fun TimelineStop(
    time: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(WayfarerTheme.spacing.sm)) {
        Text(
            time,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(48.dp).padding(top = 10.dp),
        )
        Box(Modifier.width(40.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.width(2.dp).fillMaxHeight()) {
                val x = size.width / 2
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                if (!isFirst) drawLine(lineColor, Offset(x, 0f), Offset(x, 20.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                if (!isLast) drawLine(lineColor, Offset(x, 20.dp.toPx()), Offset(x, size.height), 2.dp.toPx(), StrokeCap.Round, pathEffect = dash)
            }
            IconBadge(icon, color)
        }
        Column(Modifier.weight(1f).padding(bottom = WayfarerTheme.spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                trailing?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}
