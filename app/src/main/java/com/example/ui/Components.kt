package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalActivity
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CatalogData
import com.example.data.CoverTheme
import com.example.data.CurrencyCode
import com.example.data.CurrencyFormatter
import com.example.data.ExpenseCategory
import com.example.data.ItineraryStop
import com.example.data.NearbyHotel
import com.example.data.StopCategory
import com.example.data.SuggestedItinerary
import com.example.ui.theme.AmberHighlight
import com.example.ui.theme.CategoryActivities
import com.example.ui.theme.CategoryFood
import com.example.ui.theme.CategoryOther
import com.example.ui.theme.CategoryShopping
import com.example.ui.theme.CategoryStay
import com.example.ui.theme.CategoryTransport
import java.util.Locale

fun coverDrawableFor(themeRaw: String?): Int = when (CoverTheme.safeParse(themeRaw)) {
    CoverTheme.COAST -> R.drawable.img_dest_coast
    CoverTheme.HERITAGE -> R.drawable.img_dest_heritage
    CoverTheme.MOUNTAIN -> R.drawable.img_dest_mountain
}

fun stopCategoryIcon(category: StopCategory): ImageVector = when (category) {
    StopCategory.ATTRACTION -> Icons.Rounded.Place
    StopCategory.FOOD -> Icons.Rounded.Restaurant
    StopCategory.STAY -> Icons.Rounded.Hotel
    StopCategory.TRANSIT -> Icons.Rounded.DirectionsBus
    StopCategory.ACTIVITY -> Icons.Rounded.LocalActivity
}

fun expenseCategoryColor(category: ExpenseCategory): Color = when (category) {
    ExpenseCategory.STAY -> CategoryStay
    ExpenseCategory.FOOD -> CategoryFood
    ExpenseCategory.TRANSPORT -> CategoryTransport
    ExpenseCategory.ACTIVITIES -> CategoryActivities
    ExpenseCategory.SHOPPING -> CategoryShopping
    ExpenseCategory.OTHER -> CategoryOther
}

fun expenseCategoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.STAY -> Icons.Rounded.Hotel
    ExpenseCategory.FOOD -> Icons.Rounded.Restaurant
    ExpenseCategory.TRANSPORT -> Icons.Rounded.DirectionsBus
    ExpenseCategory.ACTIVITIES -> Icons.Rounded.LocalActivity
    ExpenseCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    ExpenseCategory.OTHER -> Icons.Rounded.Explore
}

@Composable
fun CurrencySwitcherPill(
    selectedCurrency: CurrencyCode,
    onCurrencySelected: (CurrencyCode) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable { expanded = true }
                .testTag("currency_switcher_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CurrencyExchange,
                    contentDescription = "Switch currency",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${selectedCurrency.symbol.trim()} ${selectedCurrency.name}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CurrencyCode.entries.forEach { code ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${code.symbol.trim()}  ${code.name} — ${code.label}",
                            fontWeight = if (code == selectedCurrency) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        expanded = false
                        onCurrencySelected(code)
                    }
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun HotelBookingCard(
    hotel: NearbyHotel,
    displayCurrency: CurrencyCode,
    onOpenUrl: (String) -> Unit,
    onPinOnMap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val links = remember(hotel.name, hotel.city) {
        CatalogData.buildBookingLinks(hotel.name, hotel.city)
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hotel.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${hotel.typeLabel} · ${String.format(Locale.US, "%.1f", hotel.distanceKm)} km away",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    if (hotel.address.isNotBlank()) {
                        Text(
                            text = hotel.address,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Rating",
                            tint = AmberHighlight,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f", hotel.rating),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Text(
                        text = "${CurrencyFormatter.format(hotel.estimatedNightlyInr, displayCurrency)}/nt",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "est. rate",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onPinOnMap != null) {
                    OutlinedButton(
                        onClick = onPinOnMap,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Map")
                    }
                }
                links.forEach { link ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { onOpenUrl(link.url) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = link.name,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Open ${link.name}",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SuggestedItineraryDialog(
    plan: SuggestedItinerary,
    displayCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
        title = { Text(plan.title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${plan.destination} · ${plan.daysCount} days · Est. ${CurrencyFormatter.format(plan.estimatedBudgetInr, displayCurrency)}",
                    style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = plan.summary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                plan.stops.groupBy { it.dayNumber }.toSortedMap().forEach { (day, stops) ->
                    Text(
                        text = "Day $day",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    stops.forEach { stop ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${stop.timeSlot}  ",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stop.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                if (stop.notes.isNotBlank()) {
                                    Text(
                                        stop.notes,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onSave, modifier = Modifier.testTag("save_ai_trip_button")) {
                Text("Save Trip")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun CreateTripDialog(
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onCreate: (title: String, dest: String, start: String, end: String, travelers: Int, budget: Double, theme: CoverTheme, summary: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf("24 Dec") }
    var endDate by remember { mutableStateOf("27 Dec") }
    var travelers by remember { mutableStateOf("2") }
    var budget by remember { mutableStateOf(if (defaultCurrency == CurrencyCode.INR) "25000" else "400") }
    var summary by remember { mutableStateOf("") }
    var selectedTheme by remember { mutableStateOf(CoverTheme.COAST) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Trip") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Trip title") },
                    placeholder = { Text("e.g., Goa Beach Escape") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("trip_title_input")
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it; validationError = null },
                    label = { Text("Destination city") },
                    placeholder = { Text("e.g., Goa, India") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("trip_destination_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Start") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("End") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = travelers,
                        onValueChange = { travelers = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Travelers") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = budget,
                        onValueChange = { budget = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Budget (${defaultCurrency.symbol.trim()})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }
                Text("Cover style", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoverTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = selectedTheme == theme,
                            onClick = { selectedTheme = theme },
                            label = { Text(theme.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (validationError != null) {
                    Text(validationError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank() || destination.isBlank()) {
                        validationError = "Please enter both a trip title and destination."
                    } else {
                        onCreate(
                            title.trim(),
                            destination.trim(),
                            startDate.ifBlank { "Flexible" },
                            endDate.ifBlank { "Flexible" },
                            travelers.toIntOrNull()?.coerceIn(1, 50) ?: 1,
                            budget.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            selectedTheme,
                            summary.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("confirm_create_trip_button")
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AiPlanPromptDialog(
    isGenerating: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
        title = { Text("Auto-Plan with Trip Mate AI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Describe your destination, days, budget in ₹ INR, and vibe. Gemini will generate a mapped day-by-day itinerary.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Your trip prompt") },
                    placeholder = { Text("3-day Jaipur heritage trip under ₹20,000") },
                    enabled = !isGenerating,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ai_trip_prompt_input")
                )
                if (isGenerating) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Planning stops & coordinates…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(prompt.ifBlank { "3-day Goa beach getaway under ₹22,000" }) },
                enabled = !isGenerating,
                modifier = Modifier.testTag("generate_ai_plan_button")
            ) { Text("Generate") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isGenerating) { Text("Cancel") }
        }
    )
}

@Composable
fun StopFormDialog(
    existingStop: ItineraryStop? = null,
    defaultDay: Int,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (day: Int, title: String, category: StopCategory, timeSlot: String, notes: String, cost: Double) -> Unit
) {
    var title by remember { mutableStateOf(existingStop?.title.orEmpty()) }
    var day by remember { mutableStateOf((existingStop?.dayNumber?.toInt() ?: defaultDay).toString()) }
    var timeSlot by remember { mutableStateOf(existingStop?.timeSlot ?: "10:00 AM") }
    var notes by remember { mutableStateOf(existingStop?.notes.orEmpty()) }
    var cost by remember { mutableStateOf(existingStop?.estimatedCost?.takeIf { it > 0 }?.toInt()?.toString().orEmpty()) }
    var category by remember { mutableStateOf(StopCategory.safeParse(existingStop?.category)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingStop == null) "Add Itinerary Stop" else "Edit Stop") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Place or activity") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stop_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = day,
                        onValueChange = { day = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Day #") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                    OutlinedTextField(
                        value = timeSlot,
                        onValueChange = { timeSlot = it },
                        label = { Text("Time") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }
                OutlinedTextField(
                    value = cost,
                    onValueChange = { cost = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Estimated cost ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StopCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        error = "Enter a stop name."
                    } else {
                        onSave(
                            day.toIntOrNull()?.coerceIn(1, 60) ?: defaultDay,
                            title.trim(),
                            category,
                            timeSlot.ifBlank { "10:00 AM" },
                            notes.trim(),
                            cost.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        )
                    }
                },
                modifier = Modifier.testTag("confirm_stop_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ExpenseFormDialog(
    currency: CurrencyCode,
    onDismiss: () -> Unit,
    onAdd: (title: String, category: ExpenseCategory, amount: Double, dateLabel: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var dateLabel by remember { mutableStateOf("Today") }
    var category by remember { mutableStateOf(ExpenseCategory.FOOD) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Expense") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Description") },
                    placeholder = { Text("e.g., Hotel booking or dinner") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == '.' }; error = null },
                        label = { Text("Amount (${currency.symbol.trim()})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f).testTag("expense_amount_input")
                    )
                    OutlinedTextField(
                        value = dateLabel,
                        onValueChange = { dateLabel = it },
                        label = { Text("Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull()
                    if (title.isBlank() || amt == null || amt <= 0.0) {
                        error = "Enter a valid description and positive amount."
                    } else {
                        onAdd(title.trim(), category, amt, dateLabel.ifBlank { "Today" })
                    }
                },
                modifier = Modifier.testTag("confirm_expense_button")
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
