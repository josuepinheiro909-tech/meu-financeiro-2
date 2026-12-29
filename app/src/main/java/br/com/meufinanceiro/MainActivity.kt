package br.com.meufinanceiro

import android.content.Context
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.isSystemInDarkTheme
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val Context.financeDataStore by preferencesDataStore(name = "meu_financeiro")
private val TRANSACTIONS_KEY = stringPreferencesKey("transactions")
private val GOALS_KEY = stringPreferencesKey("goals")
private val GOAL_DEPOSITS_KEY = stringPreferencesKey("goal_deposits")
private val ACCENT_KEY = stringPreferencesKey("accent_color")
private val THEME_KEY = stringPreferencesKey("theme_mode")
private val RECURRENCES_KEY = stringPreferencesKey("recurrences")
private val Bg = Color(0xFF101114)
private val SurfaceDark = Color(0xFF1B1D22)
private val Accent = Color(0xFF8B80F9)
private val Green = Color(0xFF65D6A1)
private val Red = Color(0xFFFF7777)

private fun financialColor(value: Double): Color = when {
    value > 0.0 -> Green
    value < 0.0 -> Red
    else -> Color.Gray
}

private fun isMoneyInputValid(raw: String): Boolean =
    raw.isBlank() || raw.matches(Regex("^\\d+(?:,\\d{0,2})?$")) ||
        raw.matches(Regex("^\\d{1,3}(?:\\.\\d{3})+(?:,\\d{0,2})?$"))

private fun parseMoney(raw: String): Double? {
    val value = raw.trim().replace("R$", "").replace(" ", "")
    if (value.isEmpty() || !isMoneyInputValid(value)) return null
    val normalized = if (value.contains(",")) value.replace(".", "").replace(",", ".") else value
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
}

private fun moneyInput(value: Double): String =
    String.format(Locale.US, "%.2f", value).replace(".", ",")

data class Transaction(val id: String, val title: String, val category: String, val amount: Double, val income: Boolean, val date: Long)
data class RecurringTransaction(val id: String, val title: String, val category: String, val amount: Double, val income: Boolean, val frequency: String, val nextDate: Long)
data class Goal(val id: String, val title: String, val target: Double, val saved: Double, val emoji: String, val deadline: Long = 0L)
data class GoalDeposit(val id: String, val goalId: String, val amount: Double, val date: Long, val isWithdrawal: Boolean = false)

private fun encodeTransactions(items: List<Transaction>): String = JSONArray().apply {
    items.forEach { t -> put(JSONObject().apply {
        put("id", t.id); put("title", t.title); put("category", t.category)
        put("amount", t.amount); put("income", t.income); put("date", t.date)
    }) }
}.toString()

private fun decodeTransactions(raw: String?): List<Transaction> = try {
    if (raw.isNullOrBlank()) emptyList() else {
        val a = JSONArray(raw)
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            Transaction(o.optString("id", UUID.randomUUID().toString()), o.optString("title"),
                o.optString("category", "Geral"), o.optDouble("amount"), o.optBoolean("income"), o.optLong("date", System.currentTimeMillis()))
        } }
    }
} catch (_: Exception) { emptyList() }

private fun encodeRecurrences(items: List<RecurringTransaction>): String = JSONArray().apply {
    items.forEach { r -> put(JSONObject().apply {
        put("id", r.id); put("title", r.title); put("category", r.category); put("amount", r.amount)
        put("income", r.income); put("frequency", r.frequency); put("nextDate", r.nextDate)
    }) }
}.toString()

private fun decodeRecurrences(raw: String?): List<RecurringTransaction> = try {
    if (raw.isNullOrBlank()) emptyList() else {
        val a = JSONArray(raw)
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            RecurringTransaction(o.optString("id", UUID.randomUUID().toString()), o.optString("title"),
                o.optString("category", "Geral"), o.optDouble("amount"), o.optBoolean("income"),
                o.optString("frequency", "Mensal"), o.optLong("nextDate", System.currentTimeMillis()))
        } }
    }
} catch (_: Exception) { emptyList() }

private fun advanceRecurrence(time: Long, frequency: String): Long =
    java.util.Calendar.getInstance().apply {
        timeInMillis = time
        when (frequency) {
            "Diário" -> add(java.util.Calendar.DAY_OF_YEAR, 1)
            "Semanal" -> add(java.util.Calendar.WEEK_OF_YEAR, 1)
            else -> add(java.util.Calendar.MONTH, 1)
        }
    }.timeInMillis

private fun encodeGoals(items: List<Goal>): String = JSONArray().apply {
    items.forEach { g -> put(JSONObject().apply {
        put("id", g.id); put("title", g.title); put("target", g.target); put("saved", g.saved); put("emoji", g.emoji); put("deadline", g.deadline)
    }) }
}.toString()

private fun encodeGoalDeposits(items: List<GoalDeposit>): String = JSONArray().apply {
    items.forEach { d -> put(JSONObject().apply { put("id", d.id); put("goalId", d.goalId); put("amount", d.amount); put("date", d.date); put("isWithdrawal", d.isWithdrawal) }) }
}.toString()

private fun decodeGoalDeposits(raw: String?): List<GoalDeposit> = try {
    if (raw.isNullOrBlank()) emptyList() else {
        val a = JSONArray(raw)
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            GoalDeposit(o.optString("id", UUID.randomUUID().toString()), o.optString("goalId"), o.optDouble("amount"), o.optLong("date", System.currentTimeMillis()), o.optBoolean("isWithdrawal", false))
        } }
    }
} catch (_: Exception) { emptyList() }

private fun decodeGoals(raw: String?): List<Goal> = try {
    if (raw.isNullOrBlank()) emptyList() else {
        val a = JSONArray(raw)
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            Goal(o.optString("id", UUID.randomUUID().toString()), o.optString("title"),
                o.optDouble("target"), o.optDouble("saved"), o.optString("emoji", "🎯"), o.optLong("deadline", 0L))
        } }
    }
} catch (_: Exception) { emptyList() }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FinanceApp() }
    }
}

@Composable
fun FinanceApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by context.financeDataStore.data.collectAsState(initial = emptyPreferences())
    val transactions = remember(prefs[TRANSACTIONS_KEY]) { decodeTransactions(prefs[TRANSACTIONS_KEY]) }
    val goals = remember(prefs[GOALS_KEY]) { decodeGoals(prefs[GOALS_KEY]) }
    val deposits = remember(prefs[GOAL_DEPOSITS_KEY]) { decodeGoalDeposits(prefs[GOAL_DEPOSITS_KEY]) }
    val recurrences = remember(prefs[RECURRENCES_KEY]) { decodeRecurrences(prefs[RECURRENCES_KEY]) }
    LaunchedEffect(prefs[RECURRENCES_KEY]) {
        val now = System.currentTimeMillis()
        val due = recurrences.filter { it.nextDate <= now }
        if (due.isNotEmpty()) {
            context.financeDataStore.edit { preferences ->
                val currentTransactions = decodeTransactions(preferences[TRANSACTIONS_KEY])
                val currentRules = decodeRecurrences(preferences[RECURRENCES_KEY])
                val generated = mutableListOf<Transaction>()
                val updatedRules = currentRules.map { rule ->
                    var next = rule.nextDate
                    var count = 0
                    while (next <= now && count < 500) {
                        generated.add(Transaction(UUID.randomUUID().toString(), rule.title, rule.category, rule.amount, rule.income, next))
                        next = advanceRecurrence(next, rule.frequency)
                        count++
                    }
                    rule.copy(nextDate = next)
                }
                if (generated.isNotEmpty()) preferences[TRANSACTIONS_KEY] = encodeTransactions(generated + currentTransactions)
                preferences[RECURRENCES_KEY] = encodeRecurrences(updatedRules)
            }
        }
    }
    val accentName = prefs[ACCENT_KEY] ?: "Roxo"
    val themeMode = prefs[THEME_KEY] ?: "Sistema"
    val useDark = when (themeMode) { "Claro" -> false; "Escuro" -> true; else -> isSystemInDarkTheme() }
    val accentColor = when (accentName) { "Azul" -> Color(0xFF64B5F6); "Verde" -> Color(0xFF65D6A1); "Laranja" -> Color(0xFFFFB74D); else -> Accent }
    val balance = transactions.sumOf { if (it.income) it.amount else -it.amount }
    var tab by remember { mutableIntStateOf(0) }
    var showTransaction by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Transaction?>(null) }
    var showGoal by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<Goal?>(null) }
    val money = remember { NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }

    fun saveTransactions(list: List<Transaction>) {
        scope.launch { context.financeDataStore.edit { it[TRANSACTIONS_KEY] = encodeTransactions(list) } }
    }
    fun saveGoals(list: List<Goal>) {
        scope.launch { context.financeDataStore.edit { it[GOALS_KEY] = encodeGoals(list) } }
    }
    fun saveDeposits(list: List<GoalDeposit>) {
        scope.launch { context.financeDataStore.edit { it[GOAL_DEPOSITS_KEY] = encodeGoalDeposits(list) } }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            try {
                val root = JSONObject().put("transactions", JSONArray(encodeTransactions(transactions)))
                    .put("goals", JSONArray(encodeGoals(goals)))
                    .put("goalDeposits", JSONArray(encodeGoalDeposits(deposits)))
                    .put("recurrences", JSONArray(encodeRecurrences(recurrences)))
                    .put("accentColor", accentName)
                val output = context.contentResolver.openOutputStream(uri) ?: throw IllegalStateException("Não foi possível abrir o arquivo.")
                output.use { it.write(root.toString(2).toByteArray()) }
                Toast.makeText(context, "Backup salvo com sucesso.", Toast.LENGTH_LONG).show()
            } catch (_: Exception) { Toast.makeText(context, "Não foi possível salvar o backup.", Toast.LENGTH_LONG).show() }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val root = JSONObject(raw)
                val transactionsArray = root.optJSONArray("transactions")
                    ?: throw IllegalArgumentException("Backup sem lançamentos.")
                val goalsArray = root.optJSONArray("goals")
                    ?: throw IllegalArgumentException("Backup sem metas.")
                val newTransactions = decodeTransactions(transactionsArray.toString())
                val newGoals = decodeGoals(goalsArray.toString())
                val newDeposits = decodeGoalDeposits(root.optJSONArray("goalDeposits")?.toString())
                val newRecurrences = decodeRecurrences(root.optJSONArray("recurrences")?.toString())
                require(newTransactions.all { it.title.isNotBlank() && it.amount.isFinite() && it.amount > 0.0 }) { "Lançamento inválido." }
                require(newGoals.all { it.title.isNotBlank() && it.target.isFinite() && it.target > 0.0 && it.saved.isFinite() }) { "Meta inválida." }
                require(newDeposits.all { it.amount.isFinite() && it.amount > 0.0 && newGoals.any { goal -> goal.id == it.goalId } }) { "Histórico inválido." }
                require(newRecurrences.all { it.title.isNotBlank() && it.amount.isFinite() && it.amount > 0.0 && it.frequency in listOf("Diário", "Semanal", "Mensal") }) { "Recorrência inválida." }
                val restoredAccent = root.optString("accentColor").takeIf { it in listOf("Roxo", "Azul", "Verde", "Laranja") }
                scope.launch {
                    try {
                        context.financeDataStore.edit { preferences ->
                            preferences[TRANSACTIONS_KEY] = encodeTransactions(newTransactions)
                            preferences[GOALS_KEY] = encodeGoals(newGoals)
                            preferences[GOAL_DEPOSITS_KEY] = encodeGoalDeposits(newDeposits)
                            preferences[RECURRENCES_KEY] = encodeRecurrences(newRecurrences)
                            if (restoredAccent != null) preferences[ACCENT_KEY] = restoredAccent
                        }
                        Toast.makeText(context, "Backup restaurado.", Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(context, "Falha ao restaurar o backup.", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (_: Exception) { Toast.makeText(context, "Arquivo de backup inválido.", Toast.LENGTH_LONG).show() }
        }
    }

    MaterialTheme(colorScheme = if (useDark) darkColorScheme(primary = accentColor, secondary = accentColor, background = Bg, surface = SurfaceDark, onBackground = Color.White, onSurface = Color.White) else lightColorScheme(primary = accentColor, secondary = accentColor, background = Color(0xFFF5F5F7), surface = Color.White, onBackground = Color(0xFF171717), onSurface = Color(0xFF171717))) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                if (tab == 0 || tab == 1 || tab == 2) FloatingActionButton(
                    onClick = { if (tab == 2) showGoal = true else { editing = null; showTransaction = true } },
                    containerColor = accentColor
                ) { Icon(Icons.Default.Add, contentDescription = "Adicionar") }
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Início") })
                    NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Default.ReceiptLong, null) }, label = { Text("Lançamentos") })
                    NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Default.Flag, null) }, label = { Text("Metas") })
                    NavigationBarItem(tab == 3, { tab = 3 }, icon = { Icon(Icons.Default.PieChart, null) }, label = { Text("Relatórios") })
                    NavigationBarItem(tab == 4, { tab = 4 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Ajustes") })
                }
            }
        ) { padding ->
            when (tab) {
                0 -> HomeScreen(balance, transactions, money, Modifier.padding(padding)) { t -> editing = t; showTransaction = true }
                1 -> TransactionsScreen(transactions, recurrences, money, Modifier.padding(padding), onEdit = { editing = it; showTransaction = true }, onDelete = { t -> saveTransactions(transactions.filterNot { it.id == t.id }) }, onDeleteRecurring = { rule -> scope.launch { context.financeDataStore.edit { prefs -> prefs[RECURRENCES_KEY] = encodeRecurrences(decodeRecurrences(prefs[RECURRENCES_KEY]).filterNot { it.id == rule.id }) } } })
                2 -> GoalsScreen(goals, deposits, money, Modifier.padding(padding), onMoveMoney = { goal, amount, withdrawal ->
                    if (amount > 0.0) {
                        saveDeposits(deposits + GoalDeposit(UUID.randomUUID().toString(), goal.id, amount, System.currentTimeMillis(), withdrawal))
                        saveGoals(goals.map { if (it.id == goal.id) it.copy(saved = it.saved + if (withdrawal) -amount else amount) else it })
                    }
                }, onDelete = { goal -> saveGoals(goals.filterNot { it.id == goal.id }); saveDeposits(deposits.filterNot { it.goalId == goal.id }) },
                    onEditGoal = { goal -> editingGoal = goal; showGoal = true })
                3 -> ReportsScreen(transactions, goals, deposits, money, Modifier.padding(padding))
                else -> SettingsScreen(Modifier.padding(padding), accentName = accentName, onAccentChange = { name -> scope.launch { context.financeDataStore.edit { it[ACCENT_KEY] = name } } }, onExport = { exportLauncher.launch("meu-financeiro-backup.json") }, onImport = { importLauncher.launch(arrayOf("application/json", "text/*")) }, themeMode = themeMode, onThemeChange = { mode -> scope.launch { context.financeDataStore.edit { it[THEME_KEY] = mode } } })
            }
        }

        if (showTransaction) {
            TransactionDialog(editing, transactions.map { it.category }.filter { it.isNotBlank() }.distinct().sorted(), onDismiss = { showTransaction = false; editing = null }) { title, category, amount, income, frequency, transactionDate ->
                val item = Transaction(editing?.id ?: UUID.randomUUID().toString(), title, category, amount, income, transactionDate)
                saveTransactions(if (editing == null) listOf(item) + transactions else transactions.map { if (it.id == item.id) item else it })
                if (editing == null && frequency != "Nunca") {
                    val firstNext = advanceRecurrence(item.date, frequency)
                    scope.launch {
                        context.financeDataStore.edit { preferences ->
                            val current = decodeRecurrences(preferences[RECURRENCES_KEY])
                            preferences[RECURRENCES_KEY] = encodeRecurrences(current + RecurringTransaction(UUID.randomUUID().toString(), title, category, amount, income, frequency, firstNext))
                        }
                    }
                }
                showTransaction = false; editing = null
            }
        }
        if (showGoal) {
            GoalDialog(existing = editingGoal, onDismiss = { showGoal = false; editingGoal = null }) { title, target, emoji, deadline ->
                val oldGoal = editingGoal
                if (oldGoal == null) saveGoals(goals + Goal(UUID.randomUUID().toString(), title, target, 0.0, emoji, deadline))
                else saveGoals(goals.map { if (it.id == oldGoal.id) it.copy(title = title, target = target, emoji = emoji, deadline = deadline) else it })
                showGoal = false
                editingGoal = null
            }
        }
    }
}

@Composable
fun HomeScreen(balance: Double, transactions: List<Transaction>, money: NumberFormat, modifier: Modifier = Modifier, onEdit: (Transaction) -> Unit) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("MEU FINANCEIRO", color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Text("Saldo disponível", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(money.format(balance), color = financialColor(balance), fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniCard("Entradas", money.format(transactions.filter { it.income }.sumOf { it.amount }), Green, Modifier.weight(1f))
            MiniCard("Despesas", money.format(transactions.filter { !it.income }.sumOf { it.amount }), Red, Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))
        Text("Lançamentos recentes", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        if (transactions.isEmpty()) Text("Nenhum lançamento. Toque em + para começar.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(transactions.take(8), key = { it.id }) { TransactionCard(it, money) { onEdit(it) } }
        }
    }
}

@Composable
fun MiniCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) { Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(value, color = color, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun TransactionCard(t: Transaction, money: NumberFormat, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable { onClick() }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.title, fontWeight = FontWeight.SemiBold)
                Text(t.category + " • " + SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(t.date)), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Text((if (t.income) "+" else "-") + money.format(t.amount), color = if (t.income) Green else Red, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TransactionsScreen(items: List<Transaction>, recurrences: List<RecurringTransaction>, money: NumberFormat, modifier: Modifier = Modifier, onEdit: (Transaction) -> Unit, onDelete: (Transaction) -> Unit, onDeleteRecurring: (RecurringTransaction) -> Unit) {
    var filter by remember { mutableStateOf("Todos") }
    var confirmDelete by remember { mutableStateOf<Transaction?>(null) }
    var confirmDeleteRule by remember { mutableStateOf<RecurringTransaction?>(null) }
    var showDeletePicker by remember { mutableStateOf(false) }
    val filtered = when (filter) { "Entradas" -> items.filter { it.income }; "Despesas" -> items.filter { !it.income }; else -> items }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Lançamentos", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { showDeletePicker = true }) { Text("Excluir", color = Red) }
        }
        if (recurrences.isNotEmpty()) {
            Text("Repetições ativas", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
            recurrences.forEach { rule ->
                Card(Modifier.fillMaxWidth().padding(top = 6.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rule.title, fontWeight = FontWeight.SemiBold)
                            Text("${rule.frequency} • ${money.format(rule.amount)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Text("Ativa", color = Green, fontSize = 11.sp)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 12.dp)) {
            listOf("Todos", "Entradas", "Despesas").forEach { option ->
                FilterChip(filter == option, { filter = option }, label = { Text(option) })
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.id }) { item ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        TransactionCard(item, money) { onEdit(item) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { onEdit(item) }) { Text("Editar") }
                        }
                    }
                }
            }
        }
    }
    if (showDeletePicker) {
        AlertDialog(onDismissRequest = { showDeletePicker = false }, title = { Text("Escolher o que excluir") },
            text = {
                if (items.isEmpty() && recurrences.isEmpty()) Text("Não há lançamentos ou repetições para excluir.")
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(items, key = { "tx_" + it.id }) { item ->
                        TextButton(onClick = { confirmDelete = item; showDeletePicker = false }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (item.income) "Entrada • " else "Despesa • ") + item.title + " • " + money.format(item.amount))
                        }
                    }
                    items(recurrences, key = { "rec_" + it.id }) { rule ->
                        TextButton(onClick = { confirmDeleteRule = rule; showDeletePicker = false }, modifier = Modifier.fillMaxWidth()) {
                            Text("Repetição " + rule.frequency + " • " + rule.title)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDeletePicker = false }) { Text("Fechar") } })
    }
    confirmDeleteRule?.let { rule ->
        AlertDialog(onDismissRequest = { confirmDeleteRule = null }, title = { Text("Excluir repetição?") },
            text = { Text("A regra será removida. Os lançamentos já registrados serão mantidos.") },
            confirmButton = { TextButton(onClick = { onDeleteRecurring(rule); confirmDeleteRule = null }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { confirmDeleteRule = null }) { Text("Cancelar") } })
    }
    confirmDelete?.let { item ->
        AlertDialog(onDismissRequest = { confirmDelete = null }, title = { Text("Excluir lançamento?") },
            text = { Text("Essa ação não pode ser desfeita.") },
            confirmButton = { TextButton(onClick = { onDelete(item); confirmDelete = null }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancelar") } })
    }
}

@Composable
fun GoalsScreen(goals: List<Goal>, deposits: List<GoalDeposit>, money: NumberFormat, modifier: Modifier = Modifier, onMoveMoney: (Goal, Double, Boolean) -> Unit, onDelete: (Goal) -> Unit, onEditGoal: (Goal) -> Unit) {
    var selected by remember { mutableStateOf<Goal?>(null) }
    var amount by remember { mutableStateOf("") }
    var withdrawal by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Goal?>(null) }
    var showDeletePicker by remember { mutableStateOf(false) }
    var historyTarget by remember { mutableStateOf<Goal?>(null) }
    var confirmNegativeWithdrawal by remember { mutableStateOf<Double?>(null) }
    val context = LocalContext.current
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("Minhas metas", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        if (goals.isEmpty()) Text("Crie sua primeira meta tocando no botão +.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(goals, key = { it.id }) { goal ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(goal.emoji, fontSize = 28.sp); Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(goal.title, fontWeight = FontWeight.Bold)
                                Text(money.format(goal.saved) + " de " + money.format(goal.target), color = if (goal.saved < 0.0) Red else Color.Gray)
                            Text("Valor adicionado: " + money.format(deposits.filter { it.goalId == goal.id && !it.isWithdrawal }.sumOf { it.amount }), color = Green, fontSize = 11.sp)
                            Text("Valor retirado: " + money.format(deposits.filter { it.goalId == goal.id && it.isWithdrawal }.sumOf { it.amount }), color = Red, fontSize = 11.sp)
                                if (goal.deadline > 0L) {
                                    val remaining = (goal.target - goal.saved).coerceAtLeast(0.0)
                                    val daysLeft = ((goal.deadline - System.currentTimeMillis()) / 86400000L) + 1L
                                    Text("Prazo: " + SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(goal.deadline)) + " • $daysLeft dias restantes", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    if (remaining <= 0.0) Text("Meta alcançada!", color = Green, fontSize = 11.sp)
                                    else if (daysLeft > 0) {
                                        val perDay = remaining / daysLeft
                                        val perWeek = remaining / ((daysLeft + 6L) / 7L).coerceAtLeast(1L)
                                        val monthParts = ((daysLeft + 29L) / 30L).coerceAtLeast(1L)
                                        val perMonth = remaining / monthParts
                                        Text("Guardar " + money.format(perDay) + "/dia • " + money.format(perWeek) + "/semana • " + money.format(perMonth) + "/mês", color = Accent, fontSize = 11.sp)
                                    } else Text("Prazo encerrado. Recalcule o objetivo.", color = Red, fontSize = 11.sp)
                                } else {
                                    Text("Sem data limite", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    Text("Guardar " + money.format(remaining) + "/mês (valor restante total)", color = Accent, fontSize = 11.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { (goal.saved / goal.target).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Text(if (goal.saved >= goal.target) "100% concluído • excedente: ${money.format(goal.saved - goal.target)}" else "${((goal.saved / goal.target) * 100).toInt().coerceAtLeast(0)}% concluído", color = Accent, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { selected = goal; amount = ""; withdrawal = false }) { Text("Adicionar valor") }
                            TextButton(onClick = { selected = goal; amount = ""; withdrawal = true }) { Text("Retirar valor") }
                            TextButton(onClick = { historyTarget = goal }) { Text("Histórico") }
                            TextButton(onClick = { onEditGoal(goal) }) { Text("Editar") }
                            TextButton(onClick = { deleteTarget = goal }) { Text("Excluir", color = Red) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = {
                                val c = java.util.Calendar.getInstance().apply { timeInMillis = if (goal.deadline > 0L) goal.deadline else System.currentTimeMillis() }
                                DatePickerDialog(context, { _, year, month, day -> c.set(year, month, day, 23, 59, 59); onSetDeadline(goal, c.timeInMillis) },
                                    c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show()
                            }) { Text(if (goal.deadline > 0L) "Alterar prazo" else "Definir prazo") }
                            if (goal.deadline > 0L) TextButton(onClick = { onSetDeadline(goal, 0L) }) { Text("Remover prazo") }
                        }
                    }
                }
            }
        }
    }
    selected?.let { goal ->
        AlertDialog(onDismissRequest = { selected = null; confirmNegativeWithdrawal = null }, title = { Text(if (withdrawal) "Retirar da meta" else "Adicionar à meta") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(amount, { amount = it }, label = { Text("Valor (R$)") }, placeholder = { Text("0,00") }, singleLine = true, isError = !isMoneyInputValid(amount), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                if (!isMoneyInputValid(amount)) Text("Use apenas números e vírgula para os centavos.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            } },
            confirmButton = { TextButton(onClick = {
                parseMoney(amount)?.let { value ->
                    if (withdrawal && goal.saved - value < 0.0) confirmNegativeWithdrawal = value
                    else { onMoveMoney(goal, value, withdrawal); selected = null }
                }
            }) { Text(if (withdrawal) "Retirar" else "Adicionar") } },
            dismissButton = { TextButton(onClick = { selected = null; confirmNegativeWithdrawal = null }) { Text("Cancelar") } })
        confirmNegativeWithdrawal?.let { value ->
            AlertDialog(
                onDismissRequest = { confirmNegativeWithdrawal = null },
                title = { Text("Confirmar saldo negativo?") },
                text = { Text("Essa retirada deixará sua meta com saldo negativo de ${money.format(goal.saved - value)}. Deseja continuar?") },
                confirmButton = {
                    TextButton(onClick = {
                        onMoveMoney(goal, value, true)
                        confirmNegativeWithdrawal = null
                        selected = null
                    }) { Text("Continuar") }
                },
                dismissButton = { TextButton(onClick = { confirmNegativeWithdrawal = null }) { Text("Cancelar") } }
            )
        }
    }
    historyTarget?.let { goal ->
        val history = deposits.filter { it.goalId == goal.id }.sortedByDescending { it.date }
        AlertDialog(onDismissRequest = { historyTarget = null }, title = { Text("Histórico: ${goal.title}") },
            text = { if (history.isEmpty()) Text("Ainda não há depósitos nesta meta.") else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(history, key = { it.id }) { deposit ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(deposit.date)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text((if (deposit.isWithdrawal) "−" else "+") + money.format(deposit.amount), color = if (deposit.isWithdrawal) Red else Green, fontWeight = FontWeight.Bold)
                    }
                }
            } },
            confirmButton = { TextButton(onClick = { historyTarget = null }) { Text("Fechar") } })
    }
    if (showDeletePicker) {
        AlertDialog(onDismissRequest = { showDeletePicker = false }, title = { Text("Escolher meta para excluir") },
            text = {
                if (goals.isEmpty()) Text("Não há metas para excluir.")
                else LazyColumn {
                    items(goals, key = { it.id }) { goal ->
                        TextButton(onClick = { deleteTarget = goal; showDeletePicker = false }, modifier = Modifier.fillMaxWidth()) {
                            Text(goal.emoji + " " + goal.title + " • " + money.format(goal.saved))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDeletePicker = false }) { Text("Fechar") } })
    }
    deleteTarget?.let { goal ->
        AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Excluir meta?") },
            confirmButton = { TextButton(onClick = { onDelete(goal); deleteTarget = null }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } })
    }
}

@Composable
fun ReportsScreen(items: List<Transaction>, goals: List<Goal>, deposits: List<GoalDeposit>, money: NumberFormat, modifier: Modifier = Modifier) {
    val income = items.filter { it.income }.sumOf { it.amount }
    val expenses = items.filter { !it.income }.sumOf { it.amount }
    val byCategory = items.filter { !it.income }.groupBy { it.category }.mapValues { e -> e.value.sumOf { it.amount } }.toList().sortedByDescending { it.second }
    val now = System.currentTimeMillis()
    val dayStart = java.util.Calendar.getInstance().apply { timeInMillis = now; set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
    val weekStart = java.util.Calendar.getInstance().apply { timeInMillis = dayStart; firstDayOfWeek = java.util.Calendar.MONDAY; set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY) }.timeInMillis
    val monthStart = java.util.Calendar.getInstance().apply { timeInMillis = dayStart; set(java.util.Calendar.DAY_OF_MONTH, 1) }.timeInMillis
    fun goalMovement(goalId: String?, start: Long): Double = deposits.filter { (goalId == null || it.goalId == goalId) && it.date >= start && it.date <= now }.sumOf { if (it.isWithdrawal) -it.amount else it.amount }
    var period by remember { mutableStateOf("Diário") }
    val buckets = when (period) {
        "Semanal" -> (5 downTo 0).map { offset ->
            val c = java.util.Calendar.getInstance().apply { timeInMillis = now; set(java.util.Calendar.DAY_OF_WEEK, firstDayOfWeek); add(java.util.Calendar.WEEK_OF_YEAR, -offset) }
            c.timeInMillis
        }
        "Mensal" -> (5 downTo 0).map { offset ->
            val c = java.util.Calendar.getInstance().apply { timeInMillis = now; set(java.util.Calendar.DAY_OF_MONTH, 1); add(java.util.Calendar.MONTH, -offset) }
            c.timeInMillis
        }
        else -> (6 downTo 0).map { offset ->
            val c = java.util.Calendar.getInstance().apply { timeInMillis = now; set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0); add(java.util.Calendar.DAY_OF_YEAR, -offset) }
            c.timeInMillis
        }
    }
    val chartPoints: List<Pair<Long, Double>> = if (period == "Diário") {
        val todayItems = items.filter { it.date >= dayStart && it.date <= now }.sortedBy { it.date }
        var running = items.filter { it.date < dayStart }.sumOf { if (it.income) it.amount else -it.amount }
        listOf(dayStart to running) + todayItems.map { t ->
            running += if (t.income) t.amount else -t.amount
            t.date to running
        }
    } else {
        var running = items.filter { it.date < (buckets.firstOrNull() ?: now) }.sumOf { if (it.income) it.amount else -it.amount }
        buckets.map { startTime ->
            val c = java.util.Calendar.getInstance().apply { timeInMillis = startTime }
            val end = (c.clone() as java.util.Calendar).apply {
                if (period == "Semanal") add(java.util.Calendar.WEEK_OF_YEAR, 1) else add(java.util.Calendar.MONTH, 1)
            }.timeInMillis
            running += items.filter { it.date >= startTime && it.date < end }.sumOf { if (it.income) it.amount else -it.amount }
            end - 1L to running
        }
    }
    val labels = chartPoints.map { (time, _) ->
        SimpleDateFormat(if (period == "Diário") "HH:mm" else if (period == "Semanal") "dd/MM" else "MMM", Locale("pt", "BR")).format(Date(time))
    }
    Column(modifier.fillMaxSize().padding(20.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        Text("Relatórios", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("Movimentação financeira", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 10.dp)) {
            listOf("Diário", "Semanal", "Mensal").forEach { option ->
                FilterChip(selected = period == option, onClick = { period = option }, label = { Text(option) })
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text(if (period == "Diário") "Saldo acumulado ao longo do dia" else "Saldo acumulado no período", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                Canvas(Modifier.fillMaxWidth().height(170.dp)) {
                    if (chartPoints.isNotEmpty()) {
                        val ys = chartPoints.map { it.second.toFloat() }
                        val low = ys.minOrNull() ?: 0f
                        val high = ys.maxOrNull() ?: 0f
                        val range = (high - low).coerceAtLeast(1f)
                        val pad = 12.dp.toPx()
                        val plotHeight = size.height - pad * 2
                        val points = chartPoints.mapIndexed { index, pair ->
                            val x = if (chartPoints.size == 1) size.width / 2f else index * size.width / (chartPoints.size - 1)
                            val y = size.height - pad - ((pair.second.toFloat() - low) / range) * plotHeight
                            Offset(x, y)
                        }
                        if (low <= 0f && high >= 0f) {
                            val zeroY = size.height - pad - ((0f - low) / range) * plotHeight
                            drawLine(Color.Gray.copy(alpha = 0.55f), Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = 1.dp.toPx())
                        }
                        for (index in 0 until points.size - 1) {
                            val up = chartPoints[index + 1].second >= chartPoints[index].second
                            drawLine(if (up) Green else Red, points[index], points[index + 1], strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                        }
                        points.forEachIndexed { index, point ->
                            drawCircle(if (chartPoints[index].second >= 0) Green else Red, radius = 3.5.dp.toPx(), center = point)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (labels.size <= 8) labels.forEach { Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    else listOf(labels.first(), labels[labels.size / 2], labels.last()).forEach { Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Spacer(Modifier.height(6.dp))
                if (period == "Diário") {
                    val todayMovements = items.filter { it.date >= dayStart && it.date <= now }.sortedBy { it.date }
                    if (todayMovements.isEmpty()) Text("Nenhuma movimentação hoje. Os horários aparecerão aqui quando houver lançamentos.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else todayMovements.forEach { t ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date(t.date)) + " • " + t.title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text((if (t.income) "+" else "−") + money.format(t.amount), fontSize = 11.sp, color = if (t.income) Green else Red)
                        }
                    }
                } else Text("Verde: saldo aumentou • Vermelho: saldo diminuiu", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(14.dp))
        SummaryCard("Total de entradas", money.format(income), Green)
        SummaryCard("Total de despesas", money.format(expenses), Red)
        SummaryCard("Saldo", money.format(income - expenses), financialColor(income - expenses))
        SummaryCard("Quantidade de lançamentos", items.size.toString(), Accent)
        Text("Metas financeiras", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        SummaryCard("Metas criadas", goals.size.toString(), Accent)
        SummaryCard("Total guardado nas metas", money.format(goals.sumOf { it.saved }), financialColor(goals.sumOf { it.saved }))
        SummaryCard("Depósitos e retiradas registrados", deposits.size.toString(), Accent)
        Text("Evolução das metas", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Valores movimentados em cada período. Retiradas aparecem como valores negativos.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        SummaryCard("Todas as metas • Hoje", money.format(goalMovement(null, dayStart)), financialColor(goalMovement(null, dayStart)))
        SummaryCard("Todas as metas • Esta semana", money.format(goalMovement(null, weekStart)), financialColor(goalMovement(null, weekStart)))
        SummaryCard("Todas as metas • Este mês", money.format(goalMovement(null, monthStart)), financialColor(goalMovement(null, monthStart)))
        goals.forEach { goal ->
            Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("${goal.emoji} ${goal.title}", fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Hoje", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(money.format(goalMovement(goal.id, dayStart)), color = financialColor(goalMovement(goal.id, dayStart)), fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Esta semana", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(money.format(goalMovement(goal.id, weekStart)), color = financialColor(goalMovement(goal.id, weekStart)), fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Este mês", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(money.format(goalMovement(goal.id, monthStart)), color = financialColor(goalMovement(goal.id, monthStart)), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Despesas por categoria", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        if (byCategory.isEmpty()) Text("Ainda não há despesas registradas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        byCategory.forEach { (category, total) -> SummaryCard(category, money.format(total), Red) }
    }
}

@Composable
fun SummaryCard(title: String, value: String, color: Color) {
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) { Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(value, color = color, fontSize = 21.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun SettingsScreen(modifier: Modifier = Modifier, accentName: String, onAccentChange: (String) -> Unit, onExport: () -> Unit, onImport: () -> Unit, themeMode: String, onThemeChange: (String) -> Unit) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("Ajustes", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup e restauração", fontWeight = FontWeight.Bold)
                Text("Salve seus lançamentos, metas e histórico em um arquivo JSON. Guarde uma cópia fora do aparelho.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onExport) { Text("Salvar backup") }
                    OutlinedButton(onClick = onImport) { Text("Restaurar") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Aparência", fontWeight = FontWeight.Bold)
                Text("Escolha a cor principal do aplicativo.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Roxo", "Azul", "Verde", "Laranja").forEach { option ->
                        FilterChip(selected = accentName == option, onClick = { onAccentChange(option) }, label = { Text(option) })
                    }
                }
                Text("Tema do aplicativo", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Sistema", "Claro", "Escuro").forEach { option ->
                        FilterChip(selected = themeMode == option, onClick = { onThemeChange(option) }, label = { Text(option) })
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SettingsRow("Segurança", "O bloqueio por PIN e biometria ainda não está disponível. Não considere o app protegido por senha.")
        SettingsRow("Armazenamento", "Os dados ficam salvos neste aparelho. O backup na nuvem ainda não está disponível.")
    }
}

@Composable
fun SettingsRow(title: String, subtitle: String) {
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) { Text(title, fontWeight = FontWeight.SemiBold); Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
    }
}

@Composable
fun TransactionDialog(existing: Transaction?, suggestedCategories: List<String>, onDismiss: () -> Unit, onSave: (String, String, Double, Boolean, String, Long) -> Unit) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var category by remember(existing?.id) { mutableStateOf(existing?.category ?: "") }
    var amount by remember(existing?.id) { mutableStateOf(existing?.amount?.let { moneyInput(it) } ?: "") }
    var income by remember(existing?.id) { mutableStateOf(existing?.income ?: false) }
    var frequency by remember(existing?.id) { mutableStateOf("Nunca") }
    var transactionDate by remember(existing?.id) { mutableLongStateOf(existing?.date ?: System.currentTimeMillis()) }
    val dateLabel = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(transactionDate))
    val pickerCalendar = java.util.Calendar.getInstance().apply { timeInMillis = transactionDate }
    val context = LocalContext.current
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Novo lançamento" else "Editar lançamento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Descrição") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Categoria") }, placeholder = { Text("Geral") }, singleLine = true)
                if (suggestedCategories.isNotEmpty()) {
                    Text("Categorias usadas", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestedCategories.forEach { suggestion ->
                            FilterChip(selected = category == suggestion, onClick = { category = suggestion }, label = { Text(suggestion) })
                        }
                    }
                }
                OutlinedTextField(amount, { amount = it }, label = { Text("Valor (R$)") }, placeholder = { Text("0,00") }, singleLine = true, isError = !isMoneyInputValid(amount), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                if (!isMoneyInputValid(amount)) Text("Use apenas números e vírgula para os centavos. Caracteres especiais não são permitidos.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                Text("Data e horário: $dateLabel", fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = {
                    DatePickerDialog(context, { _, year, month, day ->
                        val chosen = java.util.Calendar.getInstance().apply { timeInMillis = transactionDate; set(year, month, day) }
                        TimePickerDialog(context, { _, hour, minute ->
                            chosen.set(java.util.Calendar.HOUR_OF_DAY, hour); chosen.set(java.util.Calendar.MINUTE, minute); chosen.set(java.util.Calendar.SECOND, 0)
                            transactionDate = chosen.timeInMillis
                        }, chosen.get(java.util.Calendar.HOUR_OF_DAY), chosen.get(java.util.Calendar.MINUTE), true).show()
                    }, pickerCalendar.get(java.util.Calendar.YEAR), pickerCalendar.get(java.util.Calendar.MONTH), pickerCalendar.get(java.util.Calendar.DAY_OF_MONTH)).show()
                }) { Text("Alterar data e horário") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(!income, { income = false }, label = { Text("Despesa") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(income, { income = true }, label = { Text("Entrada") })
                }
                if (existing == null) {
                    Text("Repetir lançamento", fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Nunca", "Diário", "Semanal", "Mensal").forEach { option ->
                            FilterChip(selected = frequency == option, onClick = { frequency = option }, label = { Text(option) })
                        }
                    }
                    Text("O próximo lançamento será criado automaticamente quando você abrir o aplicativo após a data prevista.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = {
            val value = parseMoney(amount)
            if (title.isNotBlank() && value != null) onSave(title.trim(), category.trim().ifBlank { "Geral" }, value, income, frequency, transactionDate)
        }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } })
}

@Composable
fun GoalDialog(existing: Goal?, onDismiss: () -> Unit, onSave: (String, Double, String, Long) -> Unit) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var target by remember(existing?.id) { mutableStateOf(existing?.target?.let { moneyInput(it) } ?: "") }
    var emoji by remember(existing?.id) { mutableStateOf(existing?.emoji ?: "🎯") }
    var deadline by remember(existing?.id) { mutableLongStateOf(existing?.deadline ?: 0L) }
    val context = LocalContext.current
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Nova meta" else "Editar meta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Nome da meta") }, singleLine = true)
                OutlinedTextField(target, { target = it }, label = { Text("Valor desejado (R$)") }, placeholder = { Text("0,00") }, singleLine = true, isError = !isMoneyInputValid(target), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                if (!isMoneyInputValid(target)) Text("Use apenas números e vírgula para os centavos. Caracteres especiais não são permitidos.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                OutlinedTextField(emoji, { emoji = it }, label = { Text("Emoji da meta") }, singleLine = true)
                Text(if (deadline == 0L) "Data limite: sem prazo definido" else "Data limite: " + SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(deadline)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val c = java.util.Calendar.getInstance()
                        DatePickerDialog(context, { _, year, month, day -> c.set(year, month, day, 23, 59, 59); deadline = c.timeInMillis },
                            c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show()
                    }) { Text("Definir prazo") }
                    if (deadline != 0L) TextButton(onClick = { deadline = 0L }) { Text("Remover prazo") }
                }
                Text("Exemplos: 🏍️ 🏠 ✈️ 🎮 💻 ❤️", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = {
            val value = parseMoney(target)
            if (title.isNotBlank() && value != null) onSave(title.trim(), value, emoji.ifBlank { "🎯" }, deadline)
        }) { Text(if (existing == null) "Criar meta" else "Salvar alterações") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } })
}
