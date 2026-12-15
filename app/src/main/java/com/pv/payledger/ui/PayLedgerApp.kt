package com.pv.payledger.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pv.payledger.TransactionsViewModel
import com.pv.payledger.data.Transaction
import java.io.OutputStreamWriter
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class Page { Dashboard, Transactions, Settings }
private enum class Period(val label: String) { All("All"), Today("Today"), Week("This week"), Month("This month") }

@Composable
fun PayLedgerApp(viewModel: TransactionsViewModel) {
    val context = LocalContext.current
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val preferences = remember { context.getSharedPreferences("settings", 0) }
    var darkTheme by remember { mutableStateOf(preferences.getBoolean("dark_theme", false)) }
    var page by remember { mutableStateOf(Page.Dashboard) }
    var editing by remember { mutableStateOf<Transaction?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Transaction?>(null) }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    OutputStreamWriter(stream, Charsets.UTF_8).use { writer ->
                        writer.appendLine("Customer,Amount,UPI app,Date,Note,Status")
                        transactions.forEach { item ->
                            writer.appendLine(
                                listOf(
                                    item.customerName,
                                    BigDecimal.valueOf(item.amountPaise, 2).toPlainString(),
                                    item.upiApp,
                                    DateFormat.getDateInstance().format(Date(item.dateMillis)),
                                    item.note,
                                    if (item.verified) "VERIFIED" else "UNVERIFIED",
                                ).joinToString(",") { csvField(it) },
                            )
                        }
                    }
                } ?: error("Unable to open the selected file")
            }.onSuccess {
                Toast.makeText(context, "CSV exported", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    PayLedgerTheme(darkTheme) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    Page.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = page == destination,
                            onClick = { page = destination },
                            icon = {
                                Icon(
                                    when (destination) {
                                        Page.Dashboard -> Icons.Default.Home
                                        Page.Transactions -> Icons.Default.History
                                        Page.Settings -> Icons.Default.Settings
                                    },
                                    contentDescription = destination.name,
                                )
                            },
                            label = { Text(destination.name) },
                        )
                    }
                }
            },
            floatingActionButton = {
                if (page != Page.Settings) {
                    FloatingActionButton(onClick = { editing = null; showForm = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add transaction")
                    }
                }
            },
        ) { padding ->
            when (page) {
                Page.Dashboard -> DashboardScreen(
                    transactions,
                    Modifier.padding(padding),
                    onAdd = { editing = null; showForm = true },
                    onHistory = { page = Page.Transactions },
                )
                Page.Transactions -> HistoryScreen(
                    transactions,
                    Modifier.padding(padding),
                    onEdit = { editing = it; showForm = true },
                    onDelete = { deleting = it },
                )
                Page.Settings -> SettingsScreen(
                    darkTheme = darkTheme,
                    onThemeChange = {
                        darkTheme = it
                        preferences.edit().putBoolean("dark_theme", it).apply()
                    },
                    onExport = { csvLauncher.launch("payledger-transactions.csv") },
                    modifier = Modifier.padding(padding),
                )
            }
        }
    }

    if (showForm) {
        TransactionForm(
            initial = editing,
            onDismiss = { showForm = false },
            onSave = {
                viewModel.save(it)
                showForm = false
            },
        )
    }
    deleting?.let { transaction ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete transaction?") },
            text = { Text("This will permanently remove the record for ${transaction.customerName}.") },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(transaction); deleting = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DashboardScreen(
    transactions: List<Transaction>,
    modifier: Modifier,
    onAdd: () -> Unit,
    onHistory: () -> Unit,
) {
    val today = startOfToday()
    val week = startOfWeek()
    val month = startOfMonth()
    val todayItems = transactions.filter { it.dateMillis in (today until startOfTomorrow()) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("PayLedger", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Your payment records, at a glance", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(22.dp)) {
                    Text("TODAY'S PAYMENTS", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        money(todayItems.sumOf { it.amountPaise }),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("${todayItems.size} ${if (todayItems.size == 1) "record" else "records"} · Unverified manual entries")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard(
                    "This week",
                    transactions.filter { it.dateMillis in (week until startOfNextWeek()) },
                    Modifier.weight(1f),
                )
                SummaryCard(
                    "This month",
                    transactions.filter { it.dateMillis in (month until startOfNextMonth()) },
                    Modifier.weight(1f),
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Recent records", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onHistory) { Text("View all") }
            }
        }
        if (transactions.isEmpty()) {
            item { EmptyState("No transactions yet", "Add your first UPI payment record to get started.") }
        } else {
            items(transactions.take(5), key = { it.id }) { TransactionCard(it) }
        }
        item {
            OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("  Add a transaction")
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, records: List<Transaction>, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text(money(records.sumOf { it.amountPaise }), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("${records.size} records", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HistoryScreen(
    transactions: List<Transaction>,
    modifier: Modifier,
    onEdit: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var period by remember { mutableStateOf(Period.All) }
    val filtered = transactions.filter { transaction ->
        val queryMatches = listOf(transaction.customerName, transaction.upiApp, transaction.note)
            .any { it.contains(search, ignoreCase = true) }
        queryMatches && when (period) {
            Period.All -> true
            Period.Today -> transaction.dateMillis in (startOfToday() until startOfTomorrow())
            Period.Week -> transaction.dateMillis in (startOfWeek() until startOfNextWeek())
            Period.Month -> transaction.dateMillis in (startOfMonth() until startOfNextMonth())
        }
    }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("Transactions", Modifier.padding(top = 20.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            label = { Text("Search name, app or note") },
            singleLine = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Period.entries.forEach { option ->
                androidx.compose.material3.FilterChip(
                    selected = period == option,
                    onClick = { period = option },
                    label = { Text(option.label) },
                )
            }
        }
        if (filtered.isEmpty()) {
            EmptyState("No matching records", "Try another search or add a new transaction.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 20.dp)) {
                items(filtered, key = { it.id }) {
                    TransactionCard(it, onEdit = { onEdit(it) }, onDelete = { onDelete(it) })
                }
            }
        }
    }
}

@Composable
private fun TransactionCard(
    transaction: Transaction,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(transaction.customerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${transaction.upiApp} · ${DateFormat.getDateInstance().format(Date(transaction.dateMillis))}", style = MaterialTheme.typography.bodySmall)
                }
                Text(money(transaction.amountPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (transaction.note.isNotBlank()) {
                Text(transaction.note, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                if (transaction.verified) "VERIFIED" else "UNVERIFIED · MANUAL ENTRY",
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            if (onEdit != null && onDelete != null) {
                Divider(Modifier.padding(vertical = 8.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onEdit) { Text("Edit") }
                    TextButton(onClick = onDelete) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    darkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Card {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Dark theme", style = MaterialTheme.typography.titleMedium)
                    Text("Use a darker appearance", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = darkTheme, onCheckedChange = onThemeChange)
            }
        }
        Card(onClick = onExport) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 16.dp)) {
                    Text("Export transactions", style = MaterialTheme.typography.titleMedium)
                    Text("Save all records as a CSV file", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("  About PayLedger", style = MaterialTheme.typography.titleMedium)
                }
                Text("Version 1.0 · Private, local payment record keeping.", Modifier.padding(top = 10.dp))
                Text(
                    "Manual entries are always marked UNVERIFIED. PayLedger does not connect to UPI or verify payments. Never enter your UPI PIN, password or OTP.",
                    Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, description: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(description, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionForm(
    initial: Transaction?,
    onDismiss: () -> Unit,
    onSave: (Transaction) -> Unit,
) {
    val context = LocalContext.current
    var name by remember(initial) { mutableStateOf(initial?.customerName.orEmpty()) }
    var amount by remember(initial) {
        mutableStateOf(initial?.let { BigDecimal.valueOf(it.amountPaise, 2).toPlainString() }.orEmpty())
    }
    var app by remember(initial) { mutableStateOf(initial?.upiApp ?: "Google Pay") }
    var dateMillis by remember(initial) { mutableStateOf(initial?.dateMillis ?: System.currentTimeMillis()) }
    var note by remember(initial) { mutableStateOf(initial?.note.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var appMenu by remember { mutableStateOf(false) }
    val datePicker = remember {
        android.app.DatePickerDialog(
            context,
            { _, year, month, day ->
                val calendar = Calendar.getInstance().apply {
                    set(year, month, day, 12, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                dateMillis = calendar.timeInMillis
            },
            Calendar.getInstance().apply { timeInMillis = dateMillis }.get(Calendar.YEAR),
            Calendar.getInstance().apply { timeInMillis = dateMillis }.get(Calendar.MONTH),
            Calendar.getInstance().apply { timeInMillis = dateMillis }.get(Calendar.DAY_OF_MONTH),
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add transaction" else "Edit transaction") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(name, { name = it }, label = { Text("Customer name") }, singleLine = true)
                    OutlinedTextField(
                        amount,
                        { amount = it },
                        label = { Text("Amount (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    androidx.compose.material3.ExposedDropdownMenuBox(
                        expanded = appMenu,
                        onExpandedChange = { appMenu = !appMenu },
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        OutlinedTextField(
                            value = app,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("UPI app") },
                            trailingIcon = { androidx.compose.material3.ExposedDropdownMenuDefaults.TrailingIcon(appMenu) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                        )
                        androidx.compose.material3.ExposedDropdownMenu(
                            expanded = appMenu,
                            onDismissRequest = { appMenu = false },
                        ) {
                            listOf("Google Pay", "PhonePe", "Paytm", "BHIM", "Other").forEach { option ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = { app = option; appMenu = false },
                                )
                            }
                        }
                    }
                    OutlinedButton(onClick = { datePicker.show() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text("Date: ${DateFormat.getDateInstance().format(Date(dateMillis))}")
                    }
                    OutlinedTextField(
                        note,
                        { note = it },
                        label = { Text("Note (optional)") },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp)) }
                    Text(
                        "Manual record · UNVERIFIED. Payment confirmation is not performed.",
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedAmount = amount.trim().toBigDecimalOrNull()
                if (name.isBlank()) error = "Enter a customer name"
                else if (parsedAmount == null || parsedAmount <= BigDecimal.ZERO) error = "Enter a valid amount"
                else {
                    val paise = runCatching { parsedAmount.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact() }
                        .getOrNull()
                    if (paise == null) error = "Amount must have at most two decimal places"
                    else onSave(
                        Transaction(
                            id = initial?.id ?: 0,
                            customerName = name.trim(),
                            amountPaise = paise,
                            upiApp = app,
                            dateMillis = dateMillis,
                            note = note.trim(),
                            verified = false,
                        ),
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun money(paise: Long): String =
    NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(BigDecimal.valueOf(paise, 2))

private fun startOfToday(): Long =
    Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun startOfTomorrow(): Long =
    Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis

private fun startOfWeek(): Long =
    Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        val weekday = get(Calendar.DAY_OF_WEEK)
        val daysSinceMonday = (weekday + 5) % 7
        add(Calendar.DAY_OF_YEAR, -daysSinceMonday)
    }.timeInMillis

private fun startOfNextWeek(): Long =
    Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        val daysSinceMonday = (get(Calendar.DAY_OF_WEEK) + 5) % 7
        add(Calendar.DAY_OF_YEAR, 7 - daysSinceMonday)
    }.timeInMillis

private fun startOfMonth(): Long =
    Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun startOfNextMonth(): Long =
    Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.MONTH, 1)
    }.timeInMillis

private fun csvField(value: String): String = "\"${value.replace("\"", "\"\"")}\""
