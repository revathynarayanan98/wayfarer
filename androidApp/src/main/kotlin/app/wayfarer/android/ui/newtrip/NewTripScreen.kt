package app.wayfarer.android.ui.newtrip

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wayfarer.android.ui.common.dateRange
import app.wayfarer.designsystem.components.PrimaryButton
import app.wayfarer.designsystem.components.ShimmerBox
import app.wayfarer.designsystem.theme.WayfarerTheme
import app.wayfarer.shared.model.Pace
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewTripScreen(onCreated: (String) -> Unit, onBack: () -> Unit, vm: NewTripViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var pickingDates by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.created.collect(onCreated) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plan a trip") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        AnimatedContent(state.generating, label = "generating", modifier = Modifier.padding(padding)) { generating ->
            if (generating) {
                GeneratingPlaceholder(state.destination, state.dayCount)
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(WayfarerTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(WayfarerTheme.spacing.md),
                ) {
                    OutlinedTextField(
                        state.destination, vm::onDestination,
                        label = { Text("Destination") },
                        placeholder = { Text("Lisbon, Portugal") },
                        leadingIcon = { Icon(Icons.Filled.Place, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(onClick = { pickingDates = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Icon(Icons.Filled.CalendarMonth, null)
                        Spacer(Modifier.padding(4.dp))
                        Text(
                            if (state.start != null && state.end != null) "${dateRange(state.start!!, state.end!!)} · ${state.dayCount} days"
                            else "Choose dates",
                        )
                    }

                    Text("Pace", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        Pace.entries.forEachIndexed { i, pace ->
                            SegmentedButton(
                                selected = state.pace == pace,
                                onClick = { vm.onPace(pace) },
                                shape = SegmentedButtonDefaults.itemShape(i, Pace.entries.size),
                            ) { Text(pace.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        }
                    }

                    Text("What do you enjoy?", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NewTripViewModel.INTEREST_OPTIONS.forEach { interest ->
                            FilterChip(
                                selected = interest in state.interests,
                                onClick = { vm.toggleInterest(interest) },
                                label = { Text(interest) },
                            )
                        }
                    }

                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    PrimaryButton("Build my itinerary", vm::generate)
                }
            }
        }
    }

    if (pickingDates) {
        val picker = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { pickingDates = false },
            confirmButton = {
                TextButton(onClick = {
                    vm.onDates(picker.selectedStartDateMillis?.toDate(), picker.selectedEndDateMillis?.toDate())
                    pickingDates = false
                }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { pickingDates = false }) { Text("Cancel") } },
        ) {
            DateRangePicker(picker, Modifier.weight(1f), title = { Text("Travel dates", Modifier.padding(16.dp)) })
        }
    }
}

/** The date picker hands back UTC midnight. */
private fun Long.toDate(): LocalDate = Instant.fromEpochMilliseconds(this).toLocalDateTime(TimeZone.UTC).date

@Composable
private fun GeneratingPlaceholder(destination: String, days: Int) {
    Column(Modifier.fillMaxSize().padding(WayfarerTheme.spacing.md), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
        Text("Planning $days days in ${destination.trim()}", style = MaterialTheme.typography.titleLarge)
        Text(
            "Picking stops, ordering them by area and checking the plan holds together. This takes a few seconds.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        repeat(4) { ShimmerBox(Modifier.fillMaxWidth().height(72.dp)) }
    }
}
