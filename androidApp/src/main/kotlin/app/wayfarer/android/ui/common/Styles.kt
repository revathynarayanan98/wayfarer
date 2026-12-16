package app.wayfarer.android.ui.common

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsTransit
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.Museum
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.wayfarer.designsystem.theme.ChartColors
import app.wayfarer.shared.model.StopKind
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

fun StopKind.icon(): ImageVector = when (this) {
    StopKind.SIGHT -> Icons.Filled.Museum
    StopKind.FOOD -> Icons.Filled.Restaurant
    StopKind.ACTIVITY -> Icons.Filled.LocalActivity
    StopKind.SHOPPING -> Icons.Filled.ShoppingBag
    StopKind.NATURE -> Icons.Filled.Park
    StopKind.TRANSIT -> Icons.Filled.DirectionsTransit
    StopKind.LODGING -> Icons.Filled.Hotel
}

fun StopKind.color(): Color = ChartColors.series[ordinal % ChartColors.series.size]

/** One colour per day, so the route on the map matches the day's chip. */
fun dayColor(dayNumber: Int): Color = ChartColors.series[(dayNumber - 1).mod(ChartColors.series.size)]

private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

fun LocalDate.short(): String = "${months[month.number - 1]} $dayOfMonth"

fun dateRange(start: LocalDate, end: LocalDate): String =
    if (start == end) start.short()
    else if (start.month == end.month) "${start.short()} to ${end.dayOfMonth}"
    else "${start.short()} to ${end.short()}"

fun minutesLabel(minutes: Int): String = if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min".removeSuffix(" 0 min")

/** Keys shared by list and detail screens so Compose can match elements across a navigation. */
object SharedKeys {
    fun tripCard(id: String) = "trip-card-$id"
    fun tripTitle(id: String) = "trip-title-$id"
    fun dayCard(tripId: String, day: Int) = "day-card-$tripId-$day"
    fun dayTitle(tripId: String, day: Int) = "day-title-$tripId-$day"
}

/** Text and icons morph in place. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedElement(key: String, shared: SharedTransitionScope, animated: AnimatedVisibilityScope): Modifier =
    with(shared) { this@sharedElement.sharedElement(rememberSharedContentState(key), animatedVisibilityScope = animated) }

/** Containers grow from the card into the next screen. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedBounds(key: String, shared: SharedTransitionScope, animated: AnimatedVisibilityScope): Modifier =
    with(shared) { this@sharedBounds.sharedBounds(rememberSharedContentState(key), animatedVisibilityScope = animated) }
