package app.wayfarer.android.ui.trip

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.wayfarer.android.offline.NetworkMonitor
import app.wayfarer.android.offline.OfflinePacks
import app.wayfarer.android.ui.common.SharedKeys
import app.wayfarer.android.ui.common.dateRange
import app.wayfarer.android.ui.common.dayColor
import app.wayfarer.android.ui.common.minutesLabel
import app.wayfarer.android.ui.common.sharedBounds
import app.wayfarer.android.ui.common.sharedElement
import app.wayfarer.android.ui.common.short
import app.wayfarer.designsystem.components.WayfarerCard
import app.wayfarer.designsystem.theme.WayfarerTheme
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.domain.TripMath
import app.wayfarer.shared.model.ItineraryDay
import app.wayfarer.shared.model.Trip
import app.wayfarer.shared.model.TripPackInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TripState(
    val trip: Trip? = null,
    val pack: TripPackInfo? = null,
    val downloading: Boolean = false,
    val online: Boolean = true,
)

@HiltViewModel
class TripViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val repo: TripRepository,
    private val packs: OfflinePacks,
    network: NetworkMonitor,
) : ViewModel() {
    val tripId: String = checkNotNull(saved["id"])

    val state: StateFlow<TripState> = combine(
        repo.observeTrip(tripId), repo.observePack(tripId), packs.isDownloading(tripId), network.isOnline,
    ) { trip, pack, downloading, online -> TripState(trip, pack, downloading, online) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TripState())

    fun saveOffline() = packs.download(tripId)
    fun removeOffline() = viewModelScope.launch { packs.remove(tripId) }
    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        packs.remove(tripId)
        repo.deleteTrip(tripId)
        onDone()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun TripScreen(
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedVisibilityScope,
    onOpenDay: (Int) -> Unit,
    onBack: () -> Unit,
    vm: TripViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val trip = state.trip

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    when {
                        state.downloading -> CircularProgressIndicator(Modifier.size(20.dp).padding(end = 4.dp), strokeWidth = 2.dp)
                        state.pack != null -> IconButton(onClick = vm::removeOffline) { Icon(Icons.Filled.CloudDone, "Remove offline copy") }
                        state.online -> IconButton(onClick = vm::saveOffline) { Icon(Icons.Filled.CloudDownload, "Save for offline") }
                    }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete trip") }
                },
            )
        },
    ) { padding ->
        if (trip == null) return@Scaffold
        LazyColumn(
            Modifier.padding(padding).fillMaxSize().sharedBounds(SharedKeys.tripCard(trip.id), sharedScope, animatedScope),
            contentPadding = PaddingValues(WayfarerTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(WayfarerTheme.spacing.md),
        ) {
            item {
                Text(
                    trip.destination,
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.sharedElement(SharedKeys.tripTitle(trip.id), sharedScope, animatedScope),
                )
                Text(
                    "${dateRange(trip.startDate, trip.endDate)} · ${trip.interests.joinToString(", ")}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 8.dp))
                Text(trip.itinerary.summary, style = MaterialTheme.typography.bodyLarge)
                state.pack?.let {
                    Text(
                        "Saved offline: ${it.dayCount} day maps, ${it.bytes / 1024} KB",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            items(trip.itinerary.days, key = { it.dayNumber }) { day ->
                DayCard(trip.id, day, sharedScope, animatedScope, onClick = { onOpenDay(day.dayNumber) })
            }
            if (trip.itinerary.tips.isNotEmpty()) {
                item {
                    WayfarerCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(WayfarerTheme.spacing.md), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lightbulb, null, tint = WayfarerTheme.status.warning)
                                Spacer(Modifier.width(8.dp))
                                Text("Good to know", style = MaterialTheme.typography.titleMedium)
                            }
                            trip.itinerary.tips.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this trip?") },
            text = { Text("The itinerary and any offline maps for it will be removed.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onBack) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun DayCard(
    tripId: String,
    day: ItineraryDay,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedVisibilityScope,
    onClick: () -> Unit,
) {
    val stats = remember(day) { TripMath.stats(day) }
    WayfarerCard(
        Modifier.fillMaxWidth()
            .sharedBounds(SharedKeys.dayCard(tripId, day.dayNumber), sharedScope, animatedScope)
            .clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(WayfarerTheme.spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(dayColor(day.dayNumber), CircleShape), contentAlignment = Alignment.Center) {
                Text("${day.dayNumber}", color = MaterialTheme.colorScheme.surface, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(WayfarerTheme.spacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    day.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.sharedElement(SharedKeys.dayTitle(tripId, day.dayNumber), sharedScope, animatedScope),
                )
                Text(
                    "${day.date.short()} · ${day.stops.size} stops · ${stats.distanceKm} km · ${minutesLabel(stats.stopMinutes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    day.stops.joinToString("  →  ") { it.name },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
            }
        }
    }
}
