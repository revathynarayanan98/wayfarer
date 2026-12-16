package app.wayfarer.android.ui.trips

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.wayfarer.android.offline.NetworkMonitor
import app.wayfarer.android.security.SecureTokenStore
import app.wayfarer.android.ui.common.SharedKeys
import app.wayfarer.android.ui.common.dateRange
import app.wayfarer.android.ui.common.sharedBounds
import app.wayfarer.android.ui.common.sharedElement
import app.wayfarer.designsystem.components.EmptyState
import app.wayfarer.designsystem.components.WayfarerCard
import app.wayfarer.designsystem.theme.WayfarerTheme
import app.wayfarer.shared.data.TripRepository
import app.wayfarer.shared.model.Trip
import app.wayfarer.shared.model.TripPackInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TripsState(
    val trips: List<Trip> = emptyList(),
    val packs: Map<String, TripPackInfo> = emptyMap(),
    val online: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class TripsViewModel @Inject constructor(
    private val repo: TripRepository,
    private val tokens: SecureTokenStore,
    network: NetworkMonitor,
) : ViewModel() {
    private val ui = MutableStateFlow(TripsState())

    val state: StateFlow<TripsState> = combine(ui, repo.observeTrips(), repo.observePacks(), network.isOnline) { s, trips, packs, online ->
        s.copy(trips = trips, packs = packs, online = online)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TripsState())

    fun refresh() {
        ui.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch {
            runCatching { repo.sync() }.onFailure { e -> ui.update { it.copy(error = e.message ?: "Couldn't sync") } }
            ui.update { it.copy(refreshing = false) }
        }
    }

    fun signOut() {
        repo.clearAll()
        tokens.clear()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun TripsScreen(
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedVisibilityScope,
    onOpenTrip: (String) -> Unit,
    onNewTrip: () -> Unit,
    vm: TripsViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Your trips", fontWeight = FontWeight.SemiBold) },
                actions = {
                    if (!state.online) Icon(Icons.Filled.WifiOff, "Offline", Modifier.padding(end = 8.dp))
                    IconButton(onClick = vm::signOut) { Icon(Icons.AutoMirrored.Filled.Logout, "Sign out") }
                },
            )
        },
        floatingActionButton = {
            if (state.online) {
                ExtendedFloatingActionButton(onClick = onNewTrip, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Plan a trip") })
            }
        },
    ) { padding ->
        PullToRefreshBox(state.refreshing, onRefresh = vm::refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            if (state.trips.isEmpty() && !state.refreshing) {
                EmptyState(
                    Icons.Filled.Luggage,
                    "No trips yet",
                    if (state.online) "Tell Wayfarer where you're going and it plans each day for you." else "You're offline. Trips you've opened before show up here.",
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(WayfarerTheme.spacing.md, WayfarerTheme.spacing.sm, WayfarerTheme.spacing.md, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(WayfarerTheme.spacing.md),
                ) {
                    state.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
                    items(state.trips, key = { it.id }) { trip ->
                        TripCard(trip, state.packs[trip.id], sharedScope, animatedScope, onClick = { onOpenTrip(trip.id) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun TripCard(
    trip: Trip,
    pack: TripPackInfo?,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedVisibilityScope,
    onClick: () -> Unit,
) {
    WayfarerCard(
        Modifier.fillMaxWidth()
            .sharedBounds(SharedKeys.tripCard(trip.id), sharedScope, animatedScope)
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(WayfarerTheme.spacing.md)) {
            Text(
                trip.destination,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.sharedElement(SharedKeys.tripTitle(trip.id), sharedScope, animatedScope),
            )
            Text(
                "${dateRange(trip.startDate, trip.endDate)} · ${trip.itinerary.days.size} days · ${trip.pace.name.lowercase()} pace",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.padding(top = 4.dp))
            Text(trip.itinerary.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            if (pack != null) {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(onClick = onClick, label = { Text("Saved offline") }, leadingIcon = { Icon(Icons.Filled.CloudDone, null) })
                    Spacer(Modifier.width(8.dp))
                }
            }
        }
    }
}
