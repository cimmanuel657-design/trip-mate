package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BudgetExpense
import com.example.data.CurrencyCode
import com.example.data.CurrencyFormatter
import com.example.data.ExpenseCategory
import com.example.data.Trip
import com.example.ui.theme.PositiveTeal

@Composable
fun BudgetSection(
    trip: Trip,
    expenses: List<BudgetExpense>,
    displayCurrency: CurrencyCode,
    onAddExpenseClick: () -> Unit,
    onDeleteExpense: (String) -> Unit,
    onUpdateBudget: (Double, CurrencyCode) -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditBudgetDialog by remember { mutableStateOf(false) }

    val tripBudgetInDisplay = remember(trip, displayCurrency) {
        CurrencyFormatter.convert(trip.totalBudget, CurrencyCode.safeParse(trip.currency), displayCurrency)
    }
    val categoryTotals = remember(expenses, displayCurrency) {
        ExpenseCategory.entries.mapNotNull { cat ->
            val sum = expenses.filter { ExpenseCategory.safeParse(it.category) == cat }
                .sumOf { CurrencyFormatter.convert(it.amount, CurrencyCode.safeParse(it.currency), displayCurrency) }
            if (sum > 0.0) cat to sum else null
        }.sortedByDescending { it.second }
    }
    val totalSpent = remember(categoryTotals) { categoryTotals.sumOf { it.second } }
    val remaining = tripBudgetInDisplay - totalSpent
    val overBudget = tripBudgetInDisplay > 0.0 && remaining < 0.0
    val ratio = if (tripBudgetInDisplay > 0.0) (totalSpent / tripBudgetInDisplay).toFloat().coerceIn(0f, 1f) else 0f

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("budget_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Overview card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Trip Budget (${displayCurrency.name})",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Text(
                                text = CurrencyFormatter.format(tripBudgetInDisplay, displayCurrency, displayCurrency),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    color = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                        IconButton(onClick = { showEditBudgetDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit budget")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = if (overBudget) MaterialTheme.colorScheme.secondary else PositiveTeal,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Spent", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                            Text(
                                CurrencyFormatter.format(totalSpent, displayCurrency, displayCurrency),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                if (overBudget) "Over budget" else "Remaining",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (overBudget) MaterialTheme.colorScheme.secondary else PositiveTeal
                                )
                            )
                            Text(
                                CurrencyFormatter.format(kotlin.math.abs(remaining), displayCurrency, displayCurrency),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (overBudget) MaterialTheme.colorScheme.secondary else PositiveTeal
                                )
                            )
                        }
                    }

                    if (overBudget) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "You have exceeded your planned budget. Consider adjusting stays or local transport.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Category breakdown donut chart
        if (categoryTotals.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(116.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val trackColor = MaterialTheme.colorScheme.surfaceVariant
                            Canvas(modifier = Modifier.size(110.dp)) {
                                val strokeWidth = 18.dp.toPx()
                                val inset = strokeWidth / 2f
                                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth)
                                )
                                var start = -90f
                                categoryTotals.forEach { (cat, value) ->
                                    val sweep = ((value / totalSpent) * 360f).toFloat()
                                    drawArc(
                                        color = expenseCategoryColor(cat),
                                        startAngle = start,
                                        sweepAngle = sweep.coerceAtLeast(3f),
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                    )
                                    start += sweep
                                }
                            }
                            Text(
                                text = "${(ratio * 100).toInt()}%",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categoryTotals.forEach { (cat, amount) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(expenseCategoryColor(cat))
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(cat.label, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        CurrencyFormatter.format(amount, displayCurrency, displayCurrency),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Expenses Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Expenses (${expenses.size})", style = MaterialTheme.typography.headlineSmall)
                Button(
                    onClick = onAddExpenseClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("add_expense_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Log Expense")
                }
            }
        }

        if (expenses.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "No expenses logged",
                    subtitle = "Track hotel stays, meals, flights, and local rides in ${displayCurrency.name} with instant currency conversion.",
                    actionLabel = "Add First Expense",
                    onAction = onAddExpenseClick
                )
            }
        } else {
            items(expenses, key = { it.id }) { expense ->
                val cat = ExpenseCategory.safeParse(expense.category)
                val catColor = expenseCategoryColor(cat)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(catColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = expenseCategoryIcon(cat),
                                contentDescription = cat.label,
                                tint = catColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(expense.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${cat.label} · ${expense.dateLabel}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        Text(
                            text = CurrencyFormatter.format(
                                expense.amount,
                                displayCurrency,
                                CurrencyCode.safeParse(expense.currency)
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        IconButton(onClick = { onDeleteExpense(expense.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete expense",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditBudgetDialog) {
        var amountText by remember { mutableStateOf(tripBudgetInDisplay.toLong().toString()) }
        AlertDialog(
            onDismissRequest = { showEditBudgetDialog = false },
            title = { Text("Update Trip Budget") },
            text = {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Total budget (${displayCurrency.symbol.trim()} ${displayCurrency.name})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val value = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: tripBudgetInDisplay
                    onUpdateBudget(value, displayCurrency)
                    showEditBudgetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditBudgetDialog = false }) { Text("Cancel") }
            }
        )
    }
}
