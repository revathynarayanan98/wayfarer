package app.wayfarer.android.ui.day

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wayfarer.android.ui.common.SharedKeys
import app.wayfarer.android.ui.common.color
import app.wayfarer.android.ui.common.dayColor
import app.wayfarer.android.ui.common.icon
import app.wayfarer.android.ui.common.minutesLabel
import app.wayfarer.android.ui.common.sharedBounds
import app.wayfarer.android.ui.common.sharedElement
import app.wayfarer.android.ui.common.short
import app.wayfarer.designsystem.components.EmptyState
import app.wayfarer.designsystem.components.TimelineStop
import app.wayfarer.designsystem.theme.WayfarerTheme
import app.wayfarer.shared.domain.TripMath
import app.wayfarer.shared.model.ItineraryDay
import coil3.compose.AsyncImage
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun DayScreen(
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    vm: DayViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var reworkOpen by remember { mutableStateOf(false) }
    val day = state.day

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.destination) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (state.online) IconButton(onClick = { reworkOpen = true }) { Icon(Icons.Filled.AutoAwesome, "Rework this day") }
                },
            )
        },
    ) { padding ->
        if (day == null) return@Scaffold
        LazyColumn(
            Modifier.padding(padding).fillMaxSize().sharedBounds(SharedKeys.dayCard(state.tripId, day.dayNumber), sharedScope, animatedScope),
            contentPadding = PaddingValues(bottom = WayfarerTheme.spacing.xl),
        ) {
            item {
                if (state.reworking) LinearProgressIndicator(Modifier.fillMaxWidth())
                DayMap(day, state.map, Modifier.fillMaxWidth().height(280.dp))
            }
            item {
                Column(Modifier.padding(WayfarerTheme.spacing.md)) {
                    Text(
                        day.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.sharedElement(SharedKeys.dayTitle(state.tripId, day.dayNumber), sharedScope, animatedScope),
                    )
                    state.stats?.let { s ->
                        Text(
                            "Day ${day.dayNumber} · ${day.date.short()} · ${s.distanceKm} km between stops · done by ${s.endsAt} · about \$${s.costUsd}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
                }
            }
            itemsIndexed(day.stops, key = { i, s -> "$i-${s.name}" }) { i, stop ->
                TimelineStop(
                    time = stop.time,
                    title = "${i + 1}. ${stop.name}",
                    subtitle = stop.description,
                    icon = stop.kind.icon(),
                    color = stop.kind.color(),
                    isFirst = i == 0,
                    isLast = i == day.stops.lastIndex,
                    trailing = minutesLabel(stop.durationMinutes),
                    modifier = Modifier.padding(horizontal = WayfarerTheme.spacing.md),
                )
            }
        }
    }

    if (reworkOpen) ReworkDialog(onDismiss = { reworkOpen = false }, onSubmit = { reworkOpen = false; vm.rework(it) })
}

@Composable
private fun DayMap(day: ItineraryDay, mode: MapMode, modifier: Modifier) {
    when (mode) {
        MapMode.Live -> LiveMap(day, modifier)
        is MapMode.Saved -> AsyncImage(mode.image, "Map of day ${day.dayNumber}", modifier, contentScale = ContentScale.Crop)
        MapMode.Unavailable -> Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
            EmptyState(Icons.Filled.CloudOff, "Map not saved", "Save this trip for offline from the trip screen to keep its maps.", Modifier.fillMaxSize())
        }
    }
}

/** Numbered markers for each stop, joined by the day's route. The camera fits the whole day. */
@Composable
private fun LiveMap(day: ItineraryDay, modifier: Modifier) {
    val points = remember(day) { day.stops.map { LatLng(it.lat, it.lng) } }
    val camera = rememberCameraPositionState()
    val routeColor = dayColor(day.dayNumber)

    GoogleMap(
        modifier = modifier,
        cameraPositionState = camera,
        uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
        onMapLoaded = {
            TripMath.bounds(day.stops)?.let { b ->
                camera.move(CameraUpdateFactory.newLatLngBounds(LatLngBounds(LatLng(b.south, b.west), LatLng(b.north, b.east)), 64))
            }
        },
    ) {
        Polyline(points = points, color = routeColor, width = 12f, pattern = listOf(Dash(30f), Gap(14f)), geodesic = true)
        day.stops.forEachIndexed { i, stop ->
            val markerState = remember(stop) { MarkerState(position = LatLng(stop.lat, stop.lng)) }
            MarkerComposable(i, stop, state = markerState, title = stop.name, snippet = stop.time) {
                NumberPin(i + 1, stop.kind.color())
            }
        }
    }
}

@Composable
private fun NumberPin(n: Int, color: Color) {
    Box(
        Modifier.size(30.dp).clip(CircleShape).background(color).border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("$n", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ReworkDialog(onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rework this day") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Say what to change. The other days stay as they are.")
                OutlinedTextField(text, { text = it.take(300) }, placeholder = { Text("More outdoors, less walking") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSubmit(text) }, enabled = text.isNotBlank()) { Text("Rework") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
