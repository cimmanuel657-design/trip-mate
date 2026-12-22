package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BudgetExpense
import com.example.data.CurrencyCode
import com.example.data.CurrencyFormatter
import com.example.data.ExpenseCategory
import com.example.data.ItineraryStop
import com.example.data.StopCategory
import com.example.data.Trip
import com.example.ui.theme.PositiveTeal

@Composable
fun TripsScreen(
    trips: List<Trip>,
    activeTrip: Trip?,
    stops: List<ItineraryStop>,
    expenses: List<BudgetExpense>,
    displayCurrency: CurrencyCode,
    onSelectTrip: (String) -> Unit,
    onSetActiveTrip: (String) -> Unit,
    onOpenCreateTrip: () -> Unit,
    onOpenAiPlanModal: () -> Unit,
    onDeleteTrip: (String) -> Unit,
    onAddStop: (day: Int, title: String, category: StopCategory, timeSlot: String, notes: String, cost: Double) -> Unit,
    onUpdateStop: (stopId: String, day: Int, title: String, category: StopCategory, timeSlot: String, notes: String, cost: Double) -> Unit,
    onToggleStopDone: (ItineraryStop) -> Unit,
    onMoveStop: (stopsInDay: List<ItineraryStop>, index: Int, direction: Int) -> Unit,
    onDeleteStop: (String) -> Unit,
    onAddExpense: (title: String, category: ExpenseCategory, amount: Double, dateLabel: String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onUpdateTripBudget: (Double, CurrencyCode) -> Unit,
    onCurrencyChanged: (CurrencyCode) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var selectedDayFilter by remember { mutableStateOf<Int?>(null) }
    var showStopDialog by remember { mutableStateOf(false) }
    var editingStop by remember { mutableStateOf<ItineraryStop?>(null) }
    var showExpenseDialog by remember { mutableStateOf(false) }

    val availableDays = remember(stops) {
        val days = stops.map { it.dayNumber.toInt() }.distinct().sorted()
        if (days.isEmpty()) listOf(1) else days
    }
    val effectiveDayFilter = selectedDayFilter?.takeIf { it in availableDays }
    val filteredStops = remember(stops, effectiveDayFilter) {
        if (effectiveDayFilter == null) stops else stops.filter { it.dayNumber.toInt() == effectiveDayFilter }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("trips_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My Trips & Budget",
                style = MaterialTheme.typography.headlineLarge
            )
            CurrencySwitcherPill(
                selectedCurrency = displayCurrency,
                onCurrencySelected = onCurrencyChanged
            )
        }

        // Trip Selector & Create Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            trips.forEach { trip ->
                val isSelected = activeTrip?.id == trip.id
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectTrip(trip.id) },
                    label = { Text(trip.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
            OutlinedButton(
                onClick = onOpenCreateTrip,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("new_manual_trip_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New")
            }
            Button(
                onClick = onOpenAiPlanModal,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("new_ai_trip_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("AI Plan")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (activeTrip == null) {
            EmptyStateView(
                icon = Icons.Rounded.Luggage,
                title = "No trips yet",
                subtitle = "Plan manually or let Trip Mate AI generate a complete mapped itinerary with INR budget estimates.",
                actionLabel = "Auto-Plan with AI",
                onAction = onOpenAiPlanModal,
                modifier = Modifier.weight(1f)
            )
            return
        }

        PrimaryTabRow(selectedTabIndex = selectedSubTab) {
            Tab(
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                text = { Text("Itinerary (${stops.size})") }
            )
            Tab(
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                text = { Text("Budget") }
            )
        }

        if (selectedSubTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeTrip.destination,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${activeTrip.startDate} – ${activeTrip.endDate} · ${activeTrip.travelersCount} traveler${if (activeTrip.travelersCount == 1L) "" else "s"}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                            if (!activeTrip.activeFlag) {
                                OutlinedButton(
                                    onClick = { onSetActiveTrip(activeTrip.id) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Set Active")
                                }
                            }
                            IconButton(onClick = { onDeleteTrip(activeTrip.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete trip",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                // Day filter chips + Add Stop button
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = effectiveDayFilter == null,
                                onClick = { selectedDayFilter = null },
                                label = { Text("All") }
                            )
                            availableDays.forEach { day ->
                                FilterChip(
                                    selected = effectiveDayFilter == day,
                                    onClick = { selectedDayFilter = day },
                                    label = { Text("Day $day") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                editingStop = null
                                showStopDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("add_stop_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                }

                if (filteredStops.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "No stops added yet",
                            subtitle = "Tap + Stop to plan manually or use AI Plan to auto-build your schedule.",
                            actionLabel = "Add First Stop",
                            onAction = {
                                editingStop = null
                                showStopDialog = true
                            }
                        )
                    }
                } else {
                    val groupedByDay = filteredStops.groupBy { it.dayNumber.toInt() }.toSortedMap()
                    groupedByDay.forEach { (day, dayStops) ->
                        item(key = "day_header_$day") {
                            Text(
                                text = "Day $day",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                        itemsIndexed(dayStops, key = { _, stop -> stop.id }) { index, stop ->
                            ItineraryStopCard(
                                stop = stop,
                                tripCurrency = CurrencyCode.safeParse(activeTrip.currency),
                                displayCurrency = displayCurrency,
                                canMoveUp = index > 0,
                                canMoveDown = index < dayStops.lastIndex,
                                onToggleDone = { onToggleStopDone(stop) },
                                onMoveUp = { onMoveStop(dayStops, index, -1) },
                                onMoveDown = { onMoveStop(dayStops, index, 1) },
                                onEdit = {
                                    editingStop = stop
                                    showStopDialog = true
                                },
                                onDelete = { onDeleteStop(stop.id) }
                            )
                        }
                    }
                }
            }
        } else {
            BudgetSection(
                trip = activeTrip,
                expenses = expenses,
                displayCurrency = displayCurrency,
                onAddExpenseClick = { showExpenseDialog = true },
                onDeleteExpense = onDeleteExpense,
                onUpdateBudget = onUpdateTripBudget
            )
        }
    }

    if (showStopDialog) {
        StopFormDialog(
            existingStop = editingStop,
            defaultDay = effectiveDayFilter ?: availableDays.lastOrNull() ?: 1,
            currencySymbol = displayCurrency.symbol.trim(),
            onDismiss = {
                showStopDialog = false
                editingStop = null
            },
            onSave = { day, title, cat, timeSlot, notes, cost ->
                val tripCur = CurrencyCode.safeParse(activeTrip?.currency)
                val costInTripCur = CurrencyFormatter.convert(cost, displayCurrency, tripCur)
                val existing = editingStop
                if (existing == null) {
                    onAddStop(day, title, cat, timeSlot, notes, costInTripCur)
                } else {
                    onUpdateStop(existing.id, day, title, cat, timeSlot, notes, costInTripCur)
                }
                showStopDialog = false
                editingStop = null
            }
        )
    }

    if (showExpenseDialog) {
        ExpenseFormDialog(
            currency = displayCurrency,
            onDismiss = { showExpenseDialog = false },
            onAdd = { title, category, amount, dateLabel ->
                onAddExpense(title, category, amount, dateLabel)
                showExpenseDialog = false
            }
        )
    }
}

@Composable
private fun ItineraryStopCard(
    stop: ItineraryStop,
    tripCurrency: CurrencyCode,
    displayCurrency: CurrencyCode,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleDone: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val category = StopCategory.safeParse(stop.category)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (stop.completed) 0.dp else 2.dp,
        border = BorderStroke(
            1.dp,
            if (stop.completed) PositiveTeal.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconButton(onClick = onToggleDone) {
                Icon(
                    imageVector = if (stop.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (stop.completed) "Mark incomplete" else "Mark visited",
                    tint = if (stop.completed) PositiveTeal else MaterialTheme.colorScheme.outline
                )
            }
            Column(modifier = Modifier.weight(1f).padding(top = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = stopCategoryIcon(category),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stop.timeSlot,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (stop.estimatedCost > 0.0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "· Est. ${CurrencyFormatter.format(stop.estimatedCost, displayCurrency, tripCurrency)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stop.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (stop.completed) TextDecoration.LineThrough else TextDecoration.None
                    )
                )
                if (!stop.notes.isNullOrBlank()) {
                    Text(
                        text = stop.notes,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.Start) {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit stop", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete stop",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
