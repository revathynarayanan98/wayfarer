package app.wayfarer.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.Museum
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.wayfarer.designsystem.charts.BarChart
import app.wayfarer.designsystem.charts.DonutChart
import app.wayfarer.designsystem.charts.DonutSegment
import app.wayfarer.designsystem.components.BudgetRow
import app.wayfarer.designsystem.components.ChatBubble
import app.wayfarer.designsystem.components.WayfarerCard
import app.wayfarer.designsystem.components.TimelineStop
import app.wayfarer.designsystem.components.ToolCallChip
import app.wayfarer.designsystem.components.TransactionRow
import app.wayfarer.designsystem.theme.ChartColors
import app.wayfarer.designsystem.theme.WayfarerTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot tests for the design system. Record baselines with
 *   ./gradlew :designsystem:recordRoborazziDebug
 * and catch visual regressions in CI with verifyRoborazziDebug.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ComponentScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun snap(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            WayfarerTheme(darkTheme = dark) {
                Column(Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp)) { content() }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private val segments = listOf(
        DonutSegment("Groceries", 412f, ChartColors.series[0]),
        DonutSegment("Dining", 286f, ChartColors.series[1]),
        DonutSegment("Transport", 140f, ChartColors.series[2]),
        DonutSegment("Shopping", 98f, ChartColors.series[3]),
        DonutSegment("Bills", 64f, ChartColors.series[4]),
    )

    @Test fun donutChart() = snap("donut_chart") {
        DonutChart(segments, "December", "$1,000.00", Modifier.size(260.dp))
    }

    @Test fun donutChartSelectedDark() = snap("donut_chart_selected_dark", dark = true) {
        DonutChart(segments, "Dining", "$286.00", Modifier.size(260.dp), selectedIndex = 1)
    }

    @Test fun barChart() = snap("bar_chart") {
        val days = listOf(12f, 0f, 46f, 8f, 30f, 0f, 92f, 14f, 22f, 61f, 5f, 0f, 38f, 17f)
        BarChart(days, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth().height(140.dp), highlightIndex = 13)
    }

    @Test fun budgetsAndRows() = snap("budgets_and_rows") {
        WayfarerCard(Modifier.fillMaxWidth()) {
            Column {
                BudgetRow("Groceries", "$412.00", "$500.00", 0.82f, ChartColors.series[0])
                BudgetRow("Dining", "$286.00", "$200.00", 1.43f, ChartColors.series[1])
                TransactionRow(Icons.Filled.LocalGroceryStore, ChartColors.series[0], "Trader Joe's", "Dec 14 · Groceries", "$42.32", false, false, {})
                TransactionRow(Icons.Filled.Restaurant, ChartColors.series[1], "Sweetgreen", "Dec 13 · Dining", "$16.45", false, true, {})
                TransactionRow(Icons.Filled.Payments, ChartColors.series[8], "Payroll", "Dec 12 · Income", "+$3,200.00", true, false, {})
            }
        }
    }

    @Test fun chat() = snap("chat") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChatBubble("How much did I spend eating out this month?", fromUser = true)
            Row { ToolCallChip("Checked December spending", ok = true); }
            ChatBubble("You spent $286.00 on dining in December, $86.00 over your $200 budget.", fromUser = false)
            Row(Modifier.width(1.dp)) {}
        }
    }

    @Test fun timeline() = snap("timeline") {
        Column {
            TimelineStop("09:00", "Alfama walk", "Tiled lanes and the castle viewpoint before the crowds.", Icons.Filled.Museum, ChartColors.series[0], isFirst = true, isLast = false, trailing = "90 min")
            TimelineStop("12:30", "Time Out Market", "Lunch hall with stalls from local chefs.", Icons.Filled.Restaurant, ChartColors.series[2], isFirst = false, isLast = true, trailing = "$20")
        }
    }
}
