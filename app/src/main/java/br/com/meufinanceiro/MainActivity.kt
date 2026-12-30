package br.com.meufinanceiro

import android.content.Context
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.documentfile.provider.DocumentFile
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
private val BACKGROUND_KEY = stringPreferencesKey("background_color")
private val BOX_COLOR_KEY = stringPreferencesKey("box_color")
private val NUMBER_COLOR_KEY = stringPreferencesKey("number_color")
private val BOX_OPACITY_KEY = stringPreferencesKey("box_opacity")
private val HOME_INCOME_COLOR_KEY = stringPreferencesKey("home_income_color")
private val HOME_EXPENSE_COLOR_KEY = stringPreferencesKey("home_expense_color")
private val THEME_DEFAULT_MIGRATED_KEY = stringPreferencesKey("theme_default_migrated")
private val BACKGROUND_IMAGE_KEY = stringPreferencesKey("background_image_uri")
private val BACKUP_TREE_KEY = stringPreferencesKey("backup_tree_uri")
private val BACKUP_NAME_KEY = stringPreferencesKey("backup_name")
private val PIN_HASH_KEY = stringPreferencesKey("pin_hash")
private val RECURRENCES_KEY = stringPreferencesKey("recurrences")
private val CATEGORIES_KEY = stringPreferencesKey("saved_categories")
private val HIDDEN_CATEGORIES_KEY = stringPreferencesKey("hidden_categories")
private val REPORT_CATEGORY_ORDER_KEY = stringPreferencesKey("report_category_order")
private val GOAL_QUICK_AMOUNTS_KEY = stringPreferencesKey("goal_quick_amounts")
private val WIDGET_GOALS_KEY = stringPreferencesKey("widget_manual_goal_ids")
private val WIDGET_MODE_KEY = stringPreferencesKey("widget_mode")
private val WIDGET_SELECTED_GOAL_KEY = stringPreferencesKey("widget_selected_goal_id")
private fun encodeCategories(items: List<String>): String = JSONArray(items.distinct()).toString()
private fun decodeCategories(raw: String?): List<String> = try {
    if (raw.isNullOrBlank()) emptyList() else {
        val a = JSONArray(raw)
        (0 until a.length()).mapNotNull { a.optString(it).trim().takeIf { value -> value.isNotBlank() } }.distinct()
    }
} catch (_: Exception) { emptyList() }
private val Accent = Color(0xFF202124)
private val DefaultPastelCard = Color(0xFF62696E)
private val Green = Color(0xFF65D6A1)
private val Red = Color(0xFFFF7777)

private fun financialColor(value: Double, neutral: Color = Color(0xFF8CCBFF)): Color = when {
    value > 0.0 -> Green
    value < 0.0 -> Red
    else -> neutral
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FadeCard(
    cardKey: String,
    modifier: Modifier,
    containerColor: Color,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.medium,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("card_opacity", Context.MODE_PRIVATE) }
    var opacity by remember(cardKey) { mutableFloatStateOf(preferences.getFloat(cardKey, if (cardKey == "home-income" || cardKey == "home-expense") 0.66f else 1f).coerceIn(0.01f, 1f)) }
    val globalOpacity = preferences.getFloat("global_opacity", 1f).coerceIn(0.01f, 1f)
    val fadeModifier = modifier.combinedClickable(onClick = { onClick?.invoke() }, onDoubleClick = {
        opacity = if (opacity <= 0.0101f) 1f else (opacity - 0.33f).coerceAtLeast(0.01f)
        preferences.edit().putFloat(cardKey, opacity).apply()
    }).background(containerColor.copy(alpha = opacity * globalOpacity), shape)
    Card(modifier = fadeModifier, colors = CardDefaults.cardColors(containerColor = Color.Transparent), shape = shape, content = content)
}

private fun hashPin(pin: String): String = java.security.MessageDigest.getInstance("SHA-256").digest(pin.toByteArray()).joinToString("") { "%02x".format(it) }

private fun centsInput(raw: String): String = raw.filter { it.isDigit() }.take(15)

private fun isMoneyInputValid(raw: String): Boolean = raw.isEmpty() || (raw.all { it.isDigit() } && raw.length <= 15)

private fun parseMoney(raw: String): Double? {
    val digits = raw.filter { it.isDigit() }
    if (digits.isEmpty()) return null
    return digits.toLongOrNull()?.toDouble()?.div(100.0)?.takeIf { it.isFinite() && it > 0.0 }
}

private fun moneyInput(value: Double): String =
    String.format(Locale.US, "%.2f", value).filter { it.isDigit() }

private class MoneyVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text.filter { it.isDigit() }
        val cents = digits.takeLast(2).padStart(2, '0')
        val wholeRaw = digits.dropLast(2).ifEmpty { "0" }
        val whole = wholeRaw.reversed().chunked(3).joinToString(".").reversed()
        val formatted = "$whole,$cents"
        val digitPositions = formatted.indices.filter { formatted[it].isDigit() }
        val leadingZeros = (digitPositions.size - digits.length).coerceAtLeast(0)
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0 || digits.isEmpty()) return 0
                val index = (leadingZeros + offset - 1).coerceIn(0, digitPositions.lastIndex)
                return digitPositions[index] + 1
            }
            override fun transformedToOriginal(offset: Int): Int {
                val count = formatted.take(offset.coerceIn(0, formatted.length)).count { it.isDigit() } - leadingZeros
                return count.coerceIn(0, digits.length)
            }
        }
        return TransformedText(AnnotatedString(formatted), mapping)
    }
}

data class Transaction(val id: String, val title: String, val category: String, val amount: Double, val income: Boolean, val date: Long)
data class RecurringTransaction(val id: String, val title: String, val category: String, val amount: Double, val income: Boolean, val frequency: String, val nextDate: Long, val goalId: String? = null)
data class Goal(val id: String, val title: String, val target: Double, val saved: Double, val emoji: String, val deadline: Long = 0L, val group: String = "", val color: Long = 0xFF8B80F9, val groupIcon: String = "📁")
data class GoalDeposit(val id: String, val goalId: String, val amount: Double, val date: Long, val isWithdrawal: Boolean = false, val title: String = "")

private fun encodeTransactions(items: List<Transaction>): String = JSONArray().apply {
    items.forEach { t -> put(JSONObject().apply {
        put("id", t.id); put("title", t.title); put("category", t.category)
        put("amount", t.amount); put("income", t.income); put("date", t.date)
    }) }
}.toString()

private fun decodeTransactions(raw: String?): List<Transaction> = try {
    if (raw.isNullOrBlank()) emptyList() else {
        val a = JSONArray(raw)
        val usedIds = mutableSetOf<String>()
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            val storedId = o.optString("id").trim()
            val id = if (storedId.isNotBlank() && usedIds.add(storedId)) storedId else UUID.randomUUID().toString().also { usedIds.add(it) }
            val amount = o.optDouble("amount", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            Transaction(id, o.optString("title"), o.optString("category", "Geral").ifBlank { "Geral" },
                amount, o.optBoolean("income"), o.optLong("date", System.currentTimeMillis()))
        } }.sortedByDescending { it.date }
    }
} catch (_: Exception) { emptyList() }

private fun encodeRecurrences(items: List<RecurringTransaction>): String = JSONArray().apply {
    items.forEach { r -> put(JSONObject().apply {
        put("id", r.id); put("title", r.title); put("category", r.category); put("amount", r.amount)
        put("income", r.income); put("frequency", r.frequency); put("nextDate", r.nextDate); r.goalId?.let { put("goalId", it) }
    }) }
}.toString()

private fun decodeRecurrences(raw: String?): List<RecurringTransaction> = try {
    if (raw.isNullOrBlank()) emptyList() else {
        val a = JSONArray(raw)
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            RecurringTransaction(o.optString("id", UUID.randomUUID().toString()), o.optString("title"),
                o.optString("category", "Geral"), o.optDouble("amount"), o.optBoolean("income"),
                o.optString("frequency", "Mensal"), o.optLong("nextDate", System.currentTimeMillis()), o.optString("goalId").takeIf { it.isNotBlank() })
        } }
    }
} catch (_: Exception) { emptyList() }

private fun advanceRecurrence(time: Long, frequency: String): Long =
    java.util.Calendar.getInstance().apply {
        timeInMillis = time
        when (frequency) {
            "Hora" -> add(java.util.Calendar.HOUR_OF_DAY, 1)
            "Dia", "Diário" -> add(java.util.Calendar.DAY_OF_YEAR, 1)
            "Semana", "Semanal" -> add(java.util.Calendar.WEEK_OF_YEAR, 1)
            else -> add(java.util.Calendar.MONTH, 1)
        }
    }.timeInMillis

private fun encodeGoals(items: List<Goal>): String = JSONArray().apply {
    items.forEach { g -> put(JSONObject().apply {
        put("id", g.id); put("title", g.title); put("target", g.target); put("saved", g.saved); put("emoji", g.emoji); put("deadline", g.deadline); put("group", g.group); put("color", g.color); put("groupIcon", g.groupIcon)
    }) }
}.toString()

private fun encodeGoalDeposits(items: List<GoalDeposit>): String = JSONArray().apply {
    items.forEach { d -> put(JSONObject().apply { put("id", d.id); put("goalId", d.goalId); put("amount", d.amount); put("date", d.date); put("isWithdrawal", d.isWithdrawal); put("title", d.title) }) }
}.toString()

private fun decodeGoalDeposits(raw: String?): List<GoalDeposit> = try {
    if (raw.isNullOrBlank()) emptyList() else {
        val a = JSONArray(raw)
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            GoalDeposit(o.optString("id", UUID.randomUUID().toString()), o.optString("goalId"), o.optDouble("amount"), o.optLong("date", System.currentTimeMillis()), o.optBoolean("isWithdrawal", false), o.optString("title"))
        } }
    }
} catch (_: Exception) { emptyList() }

private fun normalizeGoalTransferTransactions(
    transactions: List<Transaction>,
    deposits: List<GoalDeposit>
): List<Transaction> {
    val normalized = transactions.toMutableList()
    val usedIds = mutableSetOf<String>()
    deposits.forEach { deposit ->
        val index = normalized.indexOfFirst { item ->
            item.id !in usedIds &&
                item.category.startsWith("Meta: ") &&
                item.amount == deposit.amount &&
                item.date == deposit.date &&
                item.title == deposit.title &&
                item.income != !deposit.isWithdrawal
        }
        if (index >= 0) {
            val item = normalized[index]
            normalized[index] = item.copy(income = !deposit.isWithdrawal)
            usedIds.add(item.id)
        }
    }
    return normalized
}

private fun removeGoalHistoryTransactions(transactions: List<Transaction>, deposits: List<GoalDeposit>): List<Transaction> {
    val unmatched = deposits.toMutableList()
    val removedIds = mutableSetOf<String>()
    transactions.forEach { item ->
        val index = unmatched.indexOfFirst { deposit ->
            val expectedTitle = deposit.title.ifBlank { if (deposit.isWithdrawal) "Retirada" else "Adição" }
            item.category.startsWith("Meta:", ignoreCase = true) &&
                item.amount == deposit.amount &&
                item.date == deposit.date &&
                item.title == expectedTitle
        }
        if (index >= 0) {
            removedIds.add(item.id)
            unmatched.removeAt(index)
        }
    }
    return transactions.filterNot { it.id in removedIds }
}

private fun transactionsWithGoalHistory(
    transactions: List<Transaction>,
    goals: List<Goal>,
    deposits: List<GoalDeposit>
): List<Transaction> {
    val known = normalizeGoalTransferTransactions(transactions, deposits).toMutableList()
    // Backups antigos ou editados podem conter IDs repetidos nos movimentos de metas.
    // IDs sintéticos repetidos causam falha nas chaves das listas do Compose.
    val usedIds = known.map { it.id }.toMutableSet()
    deposits.forEach { deposit ->
        val goal = goals.firstOrNull { it.id == deposit.goalId } ?: return@forEach
        val title = deposit.title.ifBlank { if (deposit.isWithdrawal) "Retirada" else "Adição" }
        val category = "Meta: " + goal.title
        val exists = known.any { item ->
            item.category == category &&
                item.amount == deposit.amount &&
                item.income == deposit.isWithdrawal &&
                item.date == deposit.date &&
                item.title == title
        }
        if (!exists) {
            var historyId = "goal-history-" + deposit.id.trim()
            if (historyId == "goal-history-" || historyId in usedIds) historyId = UUID.randomUUID().toString()
            while (historyId in usedIds) historyId = UUID.randomUUID().toString()
            usedIds.add(historyId)
            known.add(Transaction(historyId, title, category, deposit.amount, deposit.isWithdrawal, deposit.date))
        }
    }
    return known.sortedByDescending { it.date }
}

private fun decodeGoals(raw: String?): List<Goal> = try {
    if (raw.isNullOrBlank()) emptyList() else {
        val a = JSONArray(raw)
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            Goal(o.optString("id", UUID.randomUUID().toString()), o.optString("title"),
                o.optDouble("target"), o.optDouble("saved"), o.optString("emoji", "🎯"), o.optLong("deadline", 0L), o.optString("group", ""), o.optLong("color", 0xFF8B80F9), o.optString("groupIcon", "📁"))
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
    val savedGoalQuickAmounts = remember(prefs[GOAL_QUICK_AMOUNTS_KEY]) { decodeCategories(prefs[GOAL_QUICK_AMOUNTS_KEY]).mapNotNull { it.toIntOrNull()?.takeIf { n -> n > 0 } }.take(4) }
    val savedCategories = remember(prefs[CATEGORIES_KEY], prefs[TRANSACTIONS_KEY], prefs[HIDDEN_CATEGORIES_KEY]) {
        val hidden = decodeCategories(prefs[HIDDEN_CATEGORIES_KEY]).toSet()
        val lastUsed = decodeTransactions(prefs[TRANSACTIONS_KEY]).groupBy { it.category }.mapValues { (_, entries) -> entries.maxOfOrNull { it.date } ?: Long.MIN_VALUE }
        (decodeCategories(prefs[CATEGORIES_KEY]) + lastUsed.keys).map { it.trim() }
            .filter { it.isNotBlank() && it !in hidden }.distinct()
            .sortedWith(compareByDescending<String> { lastUsed[it] ?: Long.MIN_VALUE }.thenBy { it.lowercase() })
    }
    val reportCategoryOrder = remember(prefs[REPORT_CATEGORY_ORDER_KEY]) { decodeCategories(prefs[REPORT_CATEGORY_ORDER_KEY]) }
    val savedPinHash = prefs[PIN_HASH_KEY].orEmpty()
    var unlocked by remember { mutableStateOf(savedPinHash.isBlank()) }
    LaunchedEffect(prefs[RECURRENCES_KEY]) {
        val now = System.currentTimeMillis()
        val due = recurrences.filter { it.nextDate <= now }
        if (due.isNotEmpty()) {
            context.financeDataStore.edit { preferences ->
                val currentTransactions = decodeTransactions(preferences[TRANSACTIONS_KEY])
                val currentRules = decodeRecurrences(preferences[RECURRENCES_KEY])
                val generated = mutableListOf<Transaction>()
                val currentGoalsForRecurrence = decodeGoals(preferences[GOALS_KEY])
                val generatedGoalDeposits = mutableListOf<GoalDeposit>()
                val goalChanges = mutableMapOf<String, Double>()
                val updatedRules = currentRules.map { rule ->
                    var next = rule.nextDate
                    var count = 0
                    while (next <= now && count < 500) {
                        if (rule.goalId == null) generated.add(Transaction(UUID.randomUUID().toString(), rule.title.ifBlank { rule.category }, rule.category, rule.amount, rule.income, next))
                        else {
                            val goalTitle = currentGoalsForRecurrence.firstOrNull { it.id == rule.goalId }?.title ?: "Meta"
                            generated.add(Transaction(UUID.randomUUID().toString(), rule.title.ifBlank { "Lançamento recorrente" }, "Meta: " + goalTitle, rule.amount, !rule.income, next))
                            generatedGoalDeposits.add(GoalDeposit(UUID.randomUUID().toString(), rule.goalId, rule.amount, next, !rule.income, rule.title.ifBlank { "Lançamento recorrente" }))
                            goalChanges[rule.goalId] = (goalChanges[rule.goalId] ?: 0.0) + if (rule.income) rule.amount else -rule.amount
                        }
                        next = advanceRecurrence(next, rule.frequency)
                        count++
                    }
                    rule.copy(nextDate = next)
                }
                if (generated.isNotEmpty()) preferences[TRANSACTIONS_KEY] = encodeTransactions(generated + currentTransactions)
                if (generatedGoalDeposits.isNotEmpty()) {
                    preferences[GOAL_DEPOSITS_KEY] = encodeGoalDeposits(generatedGoalDeposits + decodeGoalDeposits(preferences[GOAL_DEPOSITS_KEY]))
                    val currentGoals = decodeGoals(preferences[GOALS_KEY])
                    preferences[GOALS_KEY] = encodeGoals(currentGoals.map { g -> g.copy(saved = g.saved + (goalChanges[g.id] ?: 0.0)) })
                }
                preferences[RECURRENCES_KEY] = encodeRecurrences(updatedRules)
            }
        }
    }
    val accentName = prefs[ACCENT_KEY] ?: "Preto"
    val themeMode = prefs[THEME_KEY] ?: "Escuro"
    LaunchedEffect(prefs[THEME_KEY], prefs[THEME_DEFAULT_MIGRATED_KEY]) {
        if (prefs[THEME_DEFAULT_MIGRATED_KEY] != "yes") {
            context.financeDataStore.edit { values ->
                if (values[THEME_KEY] == null || values[THEME_KEY] == "Sistema") values[THEME_KEY] = "Escuro"
                values[THEME_DEFAULT_MIGRATED_KEY] = "yes"
            }
        }
    }
    val backgroundName = (prefs[BACKGROUND_KEY] ?: "Preto").let { if (it in listOf("Padrão", "Grafite", "Verde", "Areia")) "Preto" else it }
    val boxColorName = prefs[BOX_COLOR_KEY] ?: "#FF62696E"
    val boxOpacity = (prefs[BOX_OPACITY_KEY]?.toIntOrNull() ?: 100).coerceIn(1, 100) / 100f
    val numberColorName = prefs[NUMBER_COLOR_KEY] ?: "#FFFFFFFF"
    val numberColor = runCatching { Color(android.graphics.Color.parseColor(numberColorName)) }.getOrDefault(Color.White)
    val backgroundImageUri = prefs[BACKGROUND_IMAGE_KEY]
    val backupTreeUri = prefs[BACKUP_TREE_KEY]
    var backupFiles by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var showBackupFiles by remember { mutableStateOf(false) }
    var showBackupName by remember { mutableStateOf(false) }
    var backupName by remember { mutableStateOf("") }
    val useDark = when (themeMode) { "Claro" -> false; "Escuro" -> true; else -> isSystemInDarkTheme() }
    val appBackground = when (backgroundName) {
        "Preto", "Transparente" -> Color(0xFF000000)
        else -> runCatching { Color(android.graphics.Color.parseColor(backgroundName)) }.getOrDefault(Color(0xFF000000))
    }
    // Fundo preto exige paleta escura mesmo se o modo Claro tiver sido escolhido, para manter contraste legível.
    val darkUi = useDark || appBackground.luminance() < 0.20f
    val accentColor = when (accentName) {
        "Preto" -> Color(0xFF202124)
        "Azul" -> Color(0xFF1976D2)
        else -> runCatching { Color(android.graphics.Color.parseColor(accentName)) }.getOrDefault(if (darkUi) Color(0xFFE0E0E0) else Color(0xFF202124))
    }
    val onAccentColor = Color.White
    val boxColor = if (boxColorName == "Padrão") DefaultPastelCard else runCatching { Color(android.graphics.Color.parseColor(boxColorName)) }.getOrDefault(DefaultPastelCard)
    val onBoxColor = if (boxColor.luminance() < 0.42f) Color.White else Color(0xFF171717)
    val balance = transactions.sumOf { if (it.income) it.amount else -it.amount }
    val manualWidgetGoalIds = remember(prefs[WIDGET_GOALS_KEY]) { decodeCategories(prefs[WIDGET_GOALS_KEY]) }
    val widgetMode = prefs[WIDGET_MODE_KEY] ?: "D"
    val selectedWidgetGoalId = prefs[WIDGET_SELECTED_GOAL_KEY].orEmpty()
    LaunchedEffect(prefs[TRANSACTIONS_KEY], prefs[GOALS_KEY], prefs[WIDGET_GOALS_KEY], prefs[WIDGET_MODE_KEY], prefs[WIDGET_SELECTED_GOAL_KEY], savedPinHash) {
        val widgetPrefs = context.getSharedPreferences(FinanceWidgetProvider.PREFS, Context.MODE_PRIVATE).edit()
        val currency = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
        val remainingGoals = goals.filter { it.target > it.saved }
        val nowForWidget = System.currentTimeMillis()
        val requiredPerDay = remainingGoals.sumOf { g ->
            val days = if (g.deadline > nowForWidget) ((g.deadline - nowForWidget) / 86400000L + 1).coerceAtLeast(1) else 0L
            if (days > 0) (g.target - g.saved) / days else 0.0
        }
        val requiredPerMonth = remainingGoals.sumOf { g ->
            val days = if (g.deadline > nowForWidget) ((g.deadline - nowForWidget) / 86400000L + 1).coerceAtLeast(1) else 0L
            (g.target - g.saved) / (if (days > 0) ((days + 29) / 30).coerceAtLeast(1) else 1)
        }
        val featuredGoal = goals.firstOrNull { it.id == selectedWidgetGoalId } ?: goals.firstOrNull()
        val goalDays = featuredGoal?.let { if (it.deadline > nowForWidget) ((it.deadline - nowForWidget) / 86400000L + 1).coerceAtLeast(1) else 0L } ?: 0L
        val goalRemaining = featuredGoal?.let { (it.target - it.saved).coerceAtLeast(0.0) } ?: 0.0
        val goalDivisor = when (widgetMode) { "S" -> if (goalDays > 0) ((goalDays + 6) / 7).coerceAtLeast(1) else 0L; "M" -> if (goalDays > 0) ((goalDays + 29) / 30).coerceAtLeast(1) else 0L; else -> goalDays }
        val goalPercent = featuredGoal?.let { if (it.target > 0) (it.saved / it.target * 100).toInt().coerceIn(0, 100) else 0 } ?: 0
        val modeLabel = when (widgetMode) { "S" -> "Necessário por semana"; "M" -> "Necessário por mês"; "P" -> "Progresso da meta"; else -> "Necessário por dia" }
        val modeValue = when {
            featuredGoal == null -> "Escolha uma meta no aplicativo"
            widgetMode == "P" -> "${goalPercent}% concluído • ${currency.format(featuredGoal.saved)} / ${currency.format(featuredGoal.target)}"
            goalRemaining <= 0.0 -> "Meta concluída"
            goalDivisor > 0 -> currency.format(goalRemaining / goalDivisor)
            else -> "Defina um prazo na meta"
        }
        widgetPrefs.putString("widget_mode_label", modeLabel)
            .putString("widget_goal_name", featuredGoal?.let { it.emoji + " " + it.title } ?: "Nenhuma meta")
            .putString("widget_goal_value", modeValue)
            .putInt("widget_goal_percent", goalPercent)
            .putString("progress_goals", "")
        if (savedPinHash.isNotBlank()) {
            widgetPrefs.putString("balance", "••••••").putString("income", "••••")
                .putString("expenses", "••••").putString("daily_required", "••••")
                .putString("monthly_required", "••••").putString("widget_goal_name", "Dados protegidos")
                .putString("widget_goal_value", "Abra o app e use seu PIN").putInt("widget_goal_percent", 0)
        } else {
            val totalIncome = transactions.filter { it.income }.sumOf { it.amount }
            val totalExpenses = transactions.filterNot { it.income }.sumOf { it.amount }
            widgetPrefs.putString("balance", currency.format(balance))
                .putString("income", currency.format(totalIncome))
                .putString("expenses", currency.format(totalExpenses))
        }
        widgetPrefs.apply()
        FinanceWidgetProvider.updateAll(context)
        FinanceGoalsWidgetProvider.updateAll(context)
    }
    val homeIncomeColorName = prefs[HOME_INCOME_COLOR_KEY] ?: "#FF596F62"
    val homeExpenseColorName = prefs[HOME_EXPENSE_COLOR_KEY] ?: "#FF765D60"
    val homeIncomeColor = runCatching { Color(android.graphics.Color.parseColor(homeIncomeColorName)) }.getOrDefault(Color(0xFF596F62))
    val homeExpenseColor = runCatching { Color(android.graphics.Color.parseColor(homeExpenseColorName)) }.getOrDefault(Color(0xFF765D60))
    var tab by remember { mutableIntStateOf(0) }
    var showTransaction by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Transaction?>(null) }
    var showGoal by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<Goal?>(null) }
    var openGoalId by remember { mutableStateOf<String?>(null) }
    var openGroupManager by remember { mutableStateOf(false) }
    var startGoalEditing by remember { mutableStateOf(false) }
    var collapsedGoalGroups by remember { mutableStateOf(setOf<String>()) }
    val money = remember { NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }

    fun saveTransactions(list: List<Transaction>) {
        scope.launch { context.financeDataStore.edit { it[TRANSACTIONS_KEY] = encodeTransactions(list) } }
    }
    fun saveGoals(list: List<Goal>) {
        scope.launch { context.financeDataStore.edit { it[GOALS_KEY] = encodeGoals(list) } }
    }

    fun deleteTransactionsAndGoalHistory(selected: List<Transaction>) {
        if (selected.isEmpty()) return
        scope.launch {
            context.financeDataStore.edit { preferences ->
                val currentTransactions = decodeTransactions(preferences[TRANSACTIONS_KEY])
                val currentDeposits = decodeGoalDeposits(preferences[GOAL_DEPOSITS_KEY])
                val currentGoals = decodeGoals(preferences[GOALS_KEY])
                val removedDeposits = mutableListOf<GoalDeposit>()
                selected.filter { it.category.startsWith("Meta:", ignoreCase = true) }.forEach { item ->
                    val goalName = item.category.substringAfter(":").trim()
                    val goal = currentGoals.firstOrNull { it.title.equals(goalName, true) } ?: return@forEach
                    val preferredId = item.id.removePrefix("goal-history-")
                    val index = currentDeposits.indexOfFirst { it.id == preferredId && it.goalId == goal.id }
                        .takeIf { it >= 0 } ?: currentDeposits.indexOfFirst { d ->
                            d.goalId == goal.id && d.amount == item.amount && d.date == item.date &&
                                d.title.ifBlank { if (d.isWithdrawal) "Retirada" else "Adição" } == item.title
                        }
                    if (index >= 0) removedDeposits.add(currentDeposits[index])
                }
                val goalDelta = removedDeposits.groupBy { it.goalId }.mapValues { (_, list) ->
                    list.sumOf { if (it.isWithdrawal) it.amount else -it.amount }
                }
                preferences[GOAL_DEPOSITS_KEY] = encodeGoalDeposits(currentDeposits.filterNot { it in removedDeposits })
                preferences[GOALS_KEY] = encodeGoals(currentGoals.map { goal ->
                    goalDelta[goal.id]?.let { goal.copy(saved = goal.saved + it) } ?: goal
                })
                preferences[TRANSACTIONS_KEY] = encodeTransactions(currentTransactions.filterNot { tx -> selected.any { it.id == tx.id } })
            }
        }
    }

    fun moveGoalMoney(goalId: String, amount: Double, withdrawal: Boolean, title: String) {
        if (amount <= 0.0 || !amount.isFinite()) return
        scope.launch {
            context.financeDataStore.edit { preferences ->
                val currentGoals = decodeGoals(preferences[GOALS_KEY])
                val goal = currentGoals.firstOrNull { it.id == goalId } ?: return@edit
                val now = System.currentTimeMillis()
                val movementTitle = title.ifBlank { if (withdrawal) "Retirada" else "Adição" }
                val currentDeposits = decodeGoalDeposits(preferences[GOAL_DEPOSITS_KEY])
                val currentTransactions = decodeTransactions(preferences[TRANSACTIONS_KEY])
                preferences[GOAL_DEPOSITS_KEY] = encodeGoalDeposits(currentDeposits + GoalDeposit(UUID.randomUUID().toString(), goal.id, amount, now, withdrawal, movementTitle))
                preferences[GOALS_KEY] = encodeGoals(currentGoals.map { if (it.id == goal.id) it.copy(saved = it.saved + if (withdrawal) -amount else amount) else it })
                preferences[TRANSACTIONS_KEY] = encodeTransactions(listOf(Transaction(UUID.randomUUID().toString(), movementTitle, "Meta: " + goal.title, amount, withdrawal, now)) + currentTransactions)
            }
        }
    }

    fun deleteGoals(goalIds: Set<String>) {
        if (goalIds.isEmpty()) return
        scope.launch {
            context.financeDataStore.edit { preferences ->
                val currentGoals = decodeGoals(preferences[GOALS_KEY])
                val currentDeposits = decodeGoalDeposits(preferences[GOAL_DEPOSITS_KEY])
                val removedDeposits = currentDeposits.filter { it.goalId in goalIds }
                val currentTransactions = decodeTransactions(preferences[TRANSACTIONS_KEY])
                val currentRecurrences = decodeRecurrences(preferences[RECURRENCES_KEY])
                preferences[GOALS_KEY] = encodeGoals(currentGoals.filterNot { it.id in goalIds })
                preferences[GOAL_DEPOSITS_KEY] = encodeGoalDeposits(currentDeposits.filterNot { it.goalId in goalIds })
                preferences[TRANSACTIONS_KEY] = encodeTransactions(removeGoalHistoryTransactions(currentTransactions, removedDeposits))
                preferences[RECURRENCES_KEY] = encodeRecurrences(currentRecurrences.filterNot { it.goalId in goalIds })
            }
        }
    }

    LaunchedEffect(prefs[GOAL_DEPOSITS_KEY], prefs[TRANSACTIONS_KEY]) {
        val normalized = normalizeGoalTransferTransactions(transactions, deposits)
        if (normalized != transactions) {
            context.financeDataStore.edit { preferences ->
                val latestTransactions = decodeTransactions(preferences[TRANSACTIONS_KEY])
                val latestDeposits = decodeGoalDeposits(preferences[GOAL_DEPOSITS_KEY])
                val corrected = normalizeGoalTransferTransactions(latestTransactions, latestDeposits)
                if (corrected != latestTransactions) preferences[TRANSACTIONS_KEY] = encodeTransactions(corrected)
            }
        }
    }

    fun backupDirectory(): DocumentFile? {
        val rootUri = backupTreeUri ?: return null
        val root = DocumentFile.fromTreeUri(context, Uri.parse(rootUri)) ?: return null
        return root.findFile("Meu Financeiro") ?: root.createDirectory("Meu Financeiro")
    }
    fun saveBackupIntoFolder() {
        try {
            val folder = backupDirectory() ?: throw IllegalStateException()
            val safeName = backupName.trim().replace(Regex("[^A-Za-z0-9À-ÿ _-]"), "").replace(Regex("\\s+"), "_").take(50).ifBlank { "Backup" }
            val file = folder.createFile("application/json", safeName + "-" + System.currentTimeMillis() + ".json") ?: throw IllegalStateException()
            val data = JSONObject().put("transactions", JSONArray(encodeTransactions(transactions)))
                .put("goals", JSONArray(encodeGoals(goals)))
                .put("goalDeposits", JSONArray(encodeGoalDeposits(deposits)))
                .put("recurrences", JSONArray(encodeRecurrences(recurrences)))
                 .put("accentColor", accentName).put("backgroundColor", backgroundName).put("boxColor", boxColorName).put("backupName", backupName)
                .put("themeMode", themeMode)
                .put("savedCategories", JSONArray(encodeCategories(decodeCategories(prefs[CATEGORIES_KEY]))))
                .put("hiddenCategories", JSONArray(encodeCategories(decodeCategories(prefs[HIDDEN_CATEGORIES_KEY]))))
                .put("quickAmounts", JSONArray(encodeCategories(savedGoalQuickAmounts.map { it.toString() })))
            context.contentResolver.openOutputStream(file.uri)?.use { it.write(data.toString(2).toByteArray()) }
                ?: throw IllegalStateException()
            Toast.makeText(context, "Backup '$safeName' salvo na pasta Meu Financeiro.", Toast.LENGTH_LONG).show()
        } catch (_: Exception) { Toast.makeText(context, "Não foi possível salvar o backup.", Toast.LENGTH_LONG).show() }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                scope.launch { context.financeDataStore.edit { it[BACKUP_TREE_KEY] = uri.toString() } }
                Toast.makeText(context, "Pasta escolhida. Toque novamente na ação.", Toast.LENGTH_LONG).show()
            } catch (_: Exception) { Toast.makeText(context, "Não foi possível acessar a pasta.", Toast.LENGTH_LONG).show() }
        }
    }
    MaterialTheme(
        colorScheme = if (darkUi) darkColorScheme(
            primary = accentColor, onPrimary = onAccentColor, secondary = accentColor, onSecondary = onAccentColor,
            secondaryContainer = accentColor, onSecondaryContainer = onAccentColor,
            background = appBackground, surface = boxColor, onBackground = Color.White, onSurface = Color.White,
            surfaceVariant = boxColor, onSurfaceVariant = Color.White.copy(alpha = 0.78f), tertiary = numberColor, outline = Color(0xFF454B58)
        ) else lightColorScheme(
            primary = accentColor, onPrimary = onAccentColor, secondary = accentColor, onSecondary = onAccentColor,
            secondaryContainer = accentColor, onSecondaryContainer = onAccentColor,
            background = appBackground, surface = boxColor, onBackground = Color.White, onSurface = Color.White,
            surfaceVariant = boxColor, onSurfaceVariant = Color.White.copy(alpha = 0.78f), tertiary = numberColor, outline = Color(0xFFB9BEC8)
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(24.dp)
        )
    ) {
        if (!unlocked) {
            PinLockScreen(onUnlock = { entered -> if (hashPin(entered) == savedPinHash) unlocked = true })
            return@MaterialTheme
        }
        Scaffold(
            containerColor = Color.Transparent,
            floatingActionButton = {
                if (tab == 1) FloatingActionButton(onClick = { editing = null; showTransaction = true }, containerColor = accentColor) { Icon(Icons.Default.Add, contentDescription = "Adicionar lançamento") }
                if (tab == 2) {
                    var goalActionsExpanded by remember { mutableStateOf(false) }
                    Box {
                        FloatingActionButton(onClick = { goalActionsExpanded = true }, containerColor = accentColor) { Icon(Icons.Default.Add, contentDescription = "Opções de metas") }
                        DropdownMenu(expanded = goalActionsExpanded, onDismissRequest = { goalActionsExpanded = false }) {
                            DropdownMenuItem(text = { Text("Meta") }, onClick = { goalActionsExpanded = false; editingGoal = null; showGoal = true })
                            DropdownMenuItem(text = { Text("Grupo") }, onClick = { goalActionsExpanded = false; openGroupManager = true })
                            DropdownMenuItem(text = { Text("Editar") }, onClick = { goalActionsExpanded = false; startGoalEditing = true })
                        }
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = appBackground) {
                    val navSelected = if (accentColor.luminance() > 0.58f) Color(0xFF0D47A1) else Color.White
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = navSelected, selectedTextColor = navSelected,
                        indicatorColor = accentColor.copy(alpha = 0.22f),
                        unselectedIconColor = if (darkUi) Color.White.copy(alpha = 0.82f) else Color(0xFF424242),
                        unselectedTextColor = if (darkUi) Color.White.copy(alpha = 0.82f) else Color(0xFF424242)
                    )
                    NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.Home, null, modifier = Modifier.size(20.dp)) }, label = { Text("Início", color = Color.White, maxLines = 1, fontSize = 9.sp, softWrap = false) }, colors = navColors)
                    NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Default.ReceiptLong, null, modifier = Modifier.size(20.dp)) }, label = { Text("Lançamentos", color = Color.White, maxLines = 1, fontSize = 8.sp, softWrap = false) }, colors = navColors)
                    NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Default.Flag, null, modifier = Modifier.size(20.dp)) }, label = { Text("Metas", color = Color.White, maxLines = 1, fontSize = 9.sp, softWrap = false) }, colors = navColors)
                    NavigationBarItem(tab == 3, { tab = 3 }, icon = { Icon(Icons.Default.PieChart, null, modifier = Modifier.size(20.dp)) }, label = { Text("Relatórios", color = Color.White, maxLines = 1, fontSize = 8.sp, softWrap = false) }, colors = navColors)
                    NavigationBarItem(tab == 4, { tab = 4 }, icon = { Icon(Icons.Default.Settings, null, modifier = Modifier.size(20.dp)) }, label = { Text("Personalizar", color = Color.White, maxLines = 1, fontSize = 8.sp, softWrap = false) }, colors = navColors)
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().background(if (darkUi) Color.Black else Color.White).background(appBackground)) {
                if (backgroundImageUri != null) {
                    AsyncImage(model = java.io.File(backgroundImageUri), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(appBackground.copy(alpha = 0.28f)))
                }
                when (tab) {
                0 -> HomeScreen(balance, transactions, goals, money, Modifier.padding(padding), homeIncomeColor, homeExpenseColor, boxColor, boxOpacity, onEdit = { t -> editing = t; showTransaction = true }, onGoalClick = { g -> openGoalId = g.id; tab = 2 })
                1 -> TransactionsScreen(transactions, recurrences, money, Modifier.padding(padding), onEdit = { editing = it; showTransaction = true }, onDelete = { t -> deleteTransactionsAndGoalHistory(listOf(t)) }, onDeleteMany = { selected -> deleteTransactionsAndGoalHistory(selected) }, onDeleteRecurring = { rule -> scope.launch { context.financeDataStore.edit { prefs -> prefs[RECURRENCES_KEY] = encodeRecurrences(decodeRecurrences(prefs[RECURRENCES_KEY]).filterNot { it.id == rule.id }) } } })
                2 -> GoalsScreen(goals, deposits, money, savedGoalQuickAmounts, openGroupManager = openGroupManager, onGroupManagerHandled = { openGroupManager = false }, startGoalEditing = startGoalEditing, onGoalEditingHandled = { startGoalEditing = false }, collapsedGoalGroups = collapsedGoalGroups, onCollapsedGroupsChange = { collapsedGoalGroups = it }, modifier = Modifier.padding(padding), openGoalId = openGoalId, onOpenGoalHandled = { openGoalId = null }, onMoveMoney = { goal, amount, withdrawal, title ->
                    moveGoalMoney(goal.id, amount, withdrawal, title)
                }, onDelete = { goal ->
                    deleteGoals(setOf(goal.id))
                }, onDeleteMany = { selected ->
                    deleteGoals(selected.map { it.id }.toSet())
                },
                    onEditGoal = { goal -> editingGoal = goal; showGoal = true }, onChangeDeadline = { goal, deadline -> saveGoals(goals.map { if (it.id == goal.id) it.copy(deadline = deadline) else it }) }, onReorderGoals = { reordered -> saveGoals(reordered) })
                3 -> ReportsScreen(transactions, goals, money, Modifier.padding(padding), reportCategoryOrder = reportCategoryOrder, onCategoryOrderChange = { order -> scope.launch { context.financeDataStore.edit { it[REPORT_CATEGORY_ORDER_KEY] = encodeCategories(order) } } })
                else -> SettingsScreen(Modifier.padding(padding), goals = goals, manualWidgetGoalIds = manualWidgetGoalIds, onWidgetGoalSelectionChange = { ids -> scope.launch { context.financeDataStore.edit { it[WIDGET_GOALS_KEY] = encodeCategories(ids) } } }, widgetMode = widgetMode, selectedWidgetGoalId = selectedWidgetGoalId, onWidgetModeChange = { mode -> scope.launch { context.financeDataStore.edit { it[WIDGET_MODE_KEY] = mode } } }, onWidgetGoalChange = { id -> scope.launch { context.financeDataStore.edit { it[WIDGET_SELECTED_GOAL_KEY] = id } } }, numberColorName = numberColorName, onNumberColorChange = { name -> scope.launch { context.financeDataStore.edit { it[NUMBER_COLOR_KEY] = name } } }, homeIncomeColorName = homeIncomeColorName, onHomeIncomeColorChange = { name -> scope.launch { context.financeDataStore.edit { it[HOME_INCOME_COLOR_KEY] = name } } }, homeExpenseColorName = homeExpenseColorName, onHomeExpenseColorChange = { name -> scope.launch { context.financeDataStore.edit { it[HOME_EXPENSE_COLOR_KEY] = name } } }, quickAmounts = savedGoalQuickAmounts, onSaveQuickAmounts = { values -> scope.launch { context.financeDataStore.edit { it[GOAL_QUICK_AMOUNTS_KEY] = encodeCategories(values.map { it.toString() }) } } }, accentName = accentName, onAccentChange = { name -> scope.launch { context.financeDataStore.edit { it[ACCENT_KEY] = name } } }, onExport = { backupName = ""; showBackupName = true }, onImport = { if (backupTreeUri == null) folderPicker.launch(null) else { backupFiles = backupDirectory()?.listFiles()?.filter { it.isFile && (it.name?.endsWith(".json", true) == true) }?.sortedByDescending { it.lastModified() } ?: emptyList(); showBackupFiles = true } }, themeMode = themeMode, onThemeChange = { mode -> scope.launch { context.financeDataStore.edit { it[THEME_KEY] = mode } } }, backgroundName = backgroundName, onBackgroundChange = { name -> scope.launch { context.financeDataStore.edit { it[BACKGROUND_KEY] = name } } }, boxColorName = boxColorName, onBoxColorChange = { name -> scope.launch { context.financeDataStore.edit { it[BOX_COLOR_KEY] = name } } }, boxOpacity = (boxOpacity * 100).toInt(), onBoxOpacityChange = { value -> context.getSharedPreferences("card_opacity", Context.MODE_PRIVATE).edit().putFloat("global_opacity", value.coerceIn(1,100) / 100f).apply(); scope.launch { context.financeDataStore.edit { it[BOX_OPACITY_KEY] = value.toString() } } }, backgroundImageUri = backgroundImageUri, onBackgroundImageChange = { uri -> scope.launch { context.financeDataStore.edit { if (uri == null) it.remove(BACKGROUND_IMAGE_KEY) else it[BACKGROUND_IMAGE_KEY] = uri } } }, pinEnabled = savedPinHash.isNotBlank(), onSetPin = { pin -> scope.launch { context.financeDataStore.edit { if (pin == null) it.remove(PIN_HASH_KEY) else it[PIN_HASH_KEY] = hashPin(pin) }; unlocked = true } })
                }
            }
        }

        if (showBackupName) {
            AlertDialog(onDismissRequest = { showBackupName = false }, title = { Text("Nome do backup") },
                text = { OutlinedTextField(backupName, { backupName = it }, label = { Text("Nome para identificar") }, placeholder = { Text("Ex.: Fechamento de dezembro") }, singleLine = true) },
                confirmButton = { TextButton(onClick = { showBackupName = false; if (backupTreeUri == null) folderPicker.launch(null) else saveBackupIntoFolder() }) { Text("Salvar backup") } },
                dismissButton = { TextButton(onClick = { showBackupName = false }) { Text("Cancelar") } })
        }
        if (showBackupFiles) {
            AlertDialog(onDismissRequest = { showBackupFiles = false }, title = { Text("Backups — Meu Financeiro") },
                text = {
                    if (backupFiles.isEmpty()) Text("Nenhum backup encontrado nesta pasta.")
                    else Column(Modifier.heightIn(max = 360.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                        backupFiles.forEach { file ->
                            TextButton(onClick = {
                                showBackupFiles = false
                                try {
                                    val raw = context.contentResolver.openInputStream(file.uri)?.bufferedReader()?.use { it.readText() } ?: ""
                                    val root = JSONObject(raw)
                                    val importedTx = decodeTransactions(root.getJSONArray("transactions").toString())
                                    val gs = decodeGoals(root.getJSONArray("goals").toString())
                                    val ds = decodeGoalDeposits(root.optJSONArray("goalDeposits")?.toString())
                                    val rs = decodeRecurrences(root.optJSONArray("recurrences")?.toString())
                                    val restoredCategories = root.optJSONArray("savedCategories")?.let { decodeCategories(it.toString()) }
                                    val restoredHiddenCategories = root.optJSONArray("hiddenCategories")?.let { decodeCategories(it.toString()) }
                                    val restoredQuickAmounts = root.optJSONArray("quickAmounts")?.let { array ->
                                        decodeCategories(array.toString()).mapNotNull { it.toIntOrNull()?.takeIf { value -> value > 0 } }.distinct().take(4)
                                    }
                                    val restoredTheme = root.optString("themeMode").takeIf { it in listOf("Sistema", "Claro", "Escuro") }
                                    require(importedTx.all { it.category.isNotBlank() && it.amount > 0.0 && it.amount.isFinite() })
                                    require(gs.all { it.title.isNotBlank() && it.target > 0.0 && it.target.isFinite() && it.saved.isFinite() })
                                    require(ds.all { it.amount > 0.0 && it.amount.isFinite() && gs.any { g -> g.id == it.goalId } })
                                    require(rs.all { it.amount > 0.0 && it.amount.isFinite() && (it.title.isNotBlank() || it.category.isNotBlank()) && (it.goalId == null || gs.any { g -> g.id == it.goalId }) })
                                    val tx = transactionsWithGoalHistory(importedTx, gs, ds)
                                    scope.launch {
                                        context.financeDataStore.edit { pref ->
                                            pref[TRANSACTIONS_KEY] = encodeTransactions(tx)
                                            pref[GOALS_KEY] = encodeGoals(gs)
                                            pref[GOAL_DEPOSITS_KEY] = encodeGoalDeposits(ds)
                                            pref[RECURRENCES_KEY] = encodeRecurrences(rs)
                                            val a = root.optString("accentColor")
                                            val b = root.optString("backgroundColor")
                                            val box = root.optString("boxColor")
                                            if (a == "Preto" || a == "Azul" || a.matches(Regex("^#[0-9A-Fa-f]{8}$"))) pref[ACCENT_KEY] = a
                                            if (b == "Preto" || b == "Azul" || b.matches(Regex("^#[0-9A-Fa-f]{8}$"))) pref[BACKGROUND_KEY] = b
                                            if (box == "Padrão" || box.matches(Regex("^#[0-9A-Fa-f]{8}$"))) pref[BOX_COLOR_KEY] = box
                                            restoredCategories?.let { pref[CATEGORIES_KEY] = encodeCategories(it) }
                                            restoredHiddenCategories?.let { pref[HIDDEN_CATEGORIES_KEY] = encodeCategories(it) }
                                            restoredQuickAmounts?.let { pref[GOAL_QUICK_AMOUNTS_KEY] = encodeCategories(it.map { value -> value.toString() }) }
                                            restoredTheme?.let { pref[THEME_KEY] = it }
                                        }
                                        Toast.makeText(context, "Backup restaurado.", Toast.LENGTH_LONG).show()
                                    }
                                } catch (_: Exception) { Toast.makeText(context, "Arquivo de backup inválido.", Toast.LENGTH_LONG).show() }
                            }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(file.name ?: "Backup", maxLines = 1)
                                    Text(SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt","BR")).format(Date(file.lastModified())), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { folderPicker.launch(null) }) { Text("Trocar pasta") } },
                dismissButton = { TextButton(onClick = { showBackupFiles = false }) { Text("Fechar") } })
        }
        if (showTransaction) {
            TransactionDialog(editing, savedCategories, goals, savedGoalQuickAmounts, onDeleteCategory = { category -> scope.launch { context.financeDataStore.edit { pref -> pref[HIDDEN_CATEGORIES_KEY] = encodeCategories(decodeCategories(pref[HIDDEN_CATEGORIES_KEY]) + category); pref[CATEGORIES_KEY] = encodeCategories(decodeCategories(pref[CATEGORIES_KEY]).filterNot { it.equals(category, true) }) } } }, onSaveQuickAmounts = { values -> scope.launch { context.financeDataStore.edit { it[GOAL_QUICK_AMOUNTS_KEY] = encodeCategories(values.map { it.toString() }) } } }, onDismiss = { showTransaction = false; editing = null }, onMoveGoal = { goal, amount, withdrawal, title ->
                moveGoalMoney(goal.id, amount, withdrawal, title)
                showTransaction = false; editing = null
            }) { title, category, amount, income, frequency, transactionDate ->
                val previous = editing
                val item = Transaction(previous?.id ?: UUID.randomUUID().toString(), title.ifBlank { category }, category, amount, income, transactionDate)
                if (previous != null && previous.category.startsWith("Meta:", ignoreCase = true)) {
                    scope.launch {
                        context.financeDataStore.edit { pref ->
                            val currentGoals = decodeGoals(pref[GOALS_KEY])
                            val currentDeposits = decodeGoalDeposits(pref[GOAL_DEPOSITS_KEY])
                            val goalName = previous.category.substringAfter(":", "").trim()
                            val goal = currentGoals.firstOrNull { it.title.equals(goalName, ignoreCase = true) }
                            if (goal != null) {
                                val preferredDepositId = previous.id.removePrefix("goal-history-")
                                val depositIndex = currentDeposits.indexOfFirst { it.id == preferredDepositId && it.goalId == goal.id }
                                    .takeIf { it >= 0 } ?: currentDeposits.indexOfFirst { deposit ->
                                        deposit.goalId == goal.id && deposit.amount == previous.amount &&
                                            deposit.date == previous.date && deposit.title.ifBlank { if (deposit.isWithdrawal) "Retirada" else "Adição" } == previous.title
                                    }
                                if (depositIndex >= 0) {
                                    val oldDeposit = currentDeposits[depositIndex]
                                    val oldDelta = if (oldDeposit.isWithdrawal) -oldDeposit.amount else oldDeposit.amount
                                    val newWithdrawal = !income
                                    val newTitle = title.trim().ifBlank { if (newWithdrawal) "Retirada" else "Adição" }
                                    val newDelta = if (newWithdrawal) -amount else amount
                                    val updatedDeposits = currentDeposits.toMutableList().apply {
                                        this[depositIndex] = oldDeposit.copy(amount = amount, date = transactionDate, isWithdrawal = newWithdrawal, title = newTitle)
                                    }
                                    pref[GOAL_DEPOSITS_KEY] = encodeGoalDeposits(updatedDeposits)
                                    pref[GOALS_KEY] = encodeGoals(currentGoals.map { if (it.id == goal.id) it.copy(saved = it.saved - oldDelta + newDelta) else it })
                                    val currentTransactions = decodeTransactions(pref[TRANSACTIONS_KEY])
                                    val updatedItem = item.copy(title = newTitle, category = "Meta: " + goal.title)
                                    pref[TRANSACTIONS_KEY] = encodeTransactions(if (currentTransactions.any { it.id == updatedItem.id }) currentTransactions.map { if (it.id == updatedItem.id) updatedItem else it } else listOf(updatedItem) + currentTransactions)
                                }
                            }
                        }
                    }
                } else {
                    saveTransactions(if (previous == null) listOf(item) + transactions else transactions.map { if (it.id == item.id) item else it })
                    scope.launch { context.financeDataStore.edit { pref ->
                        pref[CATEGORIES_KEY] = encodeCategories(decodeCategories(pref[CATEGORIES_KEY]) + item.category); pref[HIDDEN_CATEGORIES_KEY] = encodeCategories(decodeCategories(pref[HIDDEN_CATEGORIES_KEY]).filterNot { it.equals(item.category, true) })
                    } }
                }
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
            GoalDialog(existing = editingGoal, existingGroups = goals.map { it.group.trim() }.filter { it.isNotBlank() }.distinct().sorted(), onDismiss = { showGoal = false; editingGoal = null }) { title, target, emoji, deadline, group, color ->
                val oldGoal = editingGoal
                if (oldGoal == null) saveGoals(goals + Goal(UUID.randomUUID().toString(), title, target, 0.0, emoji, deadline, group, color))
                else saveGoals(goals.map { if (it.id == oldGoal.id) it.copy(title = title, target = target, emoji = emoji, deadline = deadline, group = group, color = color) else it })
                showGoal = false
                editingGoal = null
            }
        }
    }
}


@Composable
fun HomeScreen(balance: Double, transactions: List<Transaction>, goals: List<Goal>, money: NumberFormat, modifier: Modifier = Modifier, homeIncomeColor: Color, homeExpenseColor: Color, cardColor: Color, cardOpacity: Float, onEdit: (Transaction) -> Unit, onGoalClick: (Goal) -> Unit) {
    var goalCalculation by remember { mutableStateOf("D") }
    var goalsExpanded by remember { mutableStateOf(true) }
    val now = System.currentTimeMillis()
    val totalIncome = transactions.filter { it.income }.sumOf { it.amount }
    val totalExpenses = transactions.filter { !it.income }.sumOf { it.amount }
    Column(modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Meu Financeiro", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp, color = Color(0xFFD4AF37))
                Text("Visão geral das suas finanças", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        FadeCard("home-balance", Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp)) {
            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("SALDO DISPONÍVEL", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    Text(money.format(balance), color = MaterialTheme.colorScheme.tertiary, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Text("Resultado das suas entradas e despesas", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f), fontSize = 12.sp)
                }
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Saldo", tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f), modifier = Modifier.size(52.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FadeCard("home-income", Modifier.weight(1f), homeIncomeColor, RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Entradas", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(money.format(totalIncome), color = Green, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                }
            }
            FadeCard("home-expense", Modifier.weight(1f), homeExpenseColor, RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Despesas", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(money.format(totalExpenses), color = Red, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Minhas metas", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("${goals.size} meta(s) cadastrada(s)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            val goalsArrowRotation by animateFloatAsState(if (goalsExpanded) 180f else 0f, animationSpec = tween(220), label = "home-goals-arrow")
            FilledTonalIconButton(onClick = { goalsExpanded = !goalsExpanded }) {
                Icon(Icons.Default.ExpandMore, contentDescription = if (goalsExpanded) "Recolher metas" else "Expandir metas", modifier = Modifier.graphicsLayer { rotationZ = goalsArrowRotation })
            }
        }
        if (goalsExpanded) {
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("D" to "Dia", "S" to "Semana", "M" to "Mês").forEach { (key, label) ->
                    FilterChip(selected = goalCalculation == key, onClick = { goalCalculation = key }, label = { Text(label) })
                }
            }
            if (goals.isEmpty()) Text("Suas metas aparecerão aqui. Toque em + para criar a primeira.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            goals.forEach { goal ->
                val percent = if (goal.target > 0.0) (goal.saved / goal.target * 100).toInt().coerceAtLeast(0) else 0
                FadeCard("home-goal-" + goal.id, Modifier.fillMaxWidth(), Color(goal.color), RoundedCornerShape(18.dp), onClick = { onGoalClick(goal) }) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${goal.emoji}  ${goal.title}", modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Text("${percent.coerceAtMost(100)}%", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.ExtraBold)
                        }
                        LinearProgressIndicator(progress = { (goal.saved / goal.target.coerceAtLeast(0.01)).toFloat().coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth(), color = Color(goal.color), trackColor = Color(goal.color).copy(alpha = 0.16f))
                        Text(money.format(goal.saved) + " de " + money.format(goal.target), color = Color.White, fontSize = 12.sp)
                        val remaining = (goal.target - goal.saved).coerceAtLeast(0.0)
                        val daysLeft = if (goal.deadline > now) ((goal.deadline - now) / 86400000L + 1).coerceAtLeast(1) else 0L
                        val divisor = when (goalCalculation) { "D" -> daysLeft; "S" -> if (daysLeft > 0) (daysLeft + 6) / 7 else 0L; else -> if (daysLeft > 0) (daysLeft + 29) / 30 else 0L }
                        Text(if (remaining <= 0.0) "Meta concluída" else if (divisor > 0) "Necessário por " + when(goalCalculation) { "D" -> "dia"; "S" -> "semana"; else -> "mês" } + ": " + money.format(remaining / divisor) else "Defina um prazo para calcular", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Lançamentos recentes", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
            Text("Últimos 3", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        if (transactions.isNotEmpty()) transactions.sortedByDescending { it.date }.take(3).forEach { t -> TransactionCard(t, money) { onEdit(t) } }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun MiniCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    FadeCard("mini-" + title.hashCode(), modifier, MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp)) { Text(title, color = Color.White.copy(alpha = 0.9f)); Text(value, color = color, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun TransactionCard(t: Transaction, money: NumberFormat, selected: Boolean = false, readOnly: Boolean = false, onClick: () -> Unit) {
    FadeCard("transaction-" + t.id, Modifier.fillMaxWidth(), if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium, onClick = { if (!readOnly) onClick() }) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) Icon(Icons.Default.CheckCircle, contentDescription = "Selecionado", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(t.category + " • " + SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(t.date)) + if (readOnly) " • gerenciado na meta" else "", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Text((if (t.income) "+" else "-") + money.format(t.amount), color = if (t.income) Green else Red, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TransactionsScreen(items: List<Transaction>, recurrences: List<RecurringTransaction>, money: NumberFormat, modifier: Modifier = Modifier, onEdit: (Transaction) -> Unit, onDelete: (Transaction) -> Unit, onDeleteMany: (List<Transaction>) -> Unit, onDeleteRecurring: (RecurringTransaction) -> Unit) {
    var filter by remember { mutableStateOf("Todos") }
    var confirmDelete by remember { mutableStateOf<Transaction?>(null) }
    var confirmDeleteRule by remember { mutableStateOf<RecurringTransaction?>(null) }
    var showDeletePicker by remember { mutableStateOf(false) }
    var showEditPicker by remember { mutableStateOf(false) }
    var selectingTransactions by remember { mutableStateOf(false) }
    var selectedTransactionIds by remember { mutableStateOf(setOf<String>()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    val safeItems = remember(items) { items.distinctBy { it.id } }
    val safeRecurrences = remember(recurrences) { recurrences.distinctBy { it.id } }
    val ordinaryItems = safeItems
    val filtered = when (filter) { "Entradas" -> safeItems.filter { it.income }; "Despesas" -> safeItems.filter { !it.income }; else -> safeItems }.filter { item ->
        val q = searchText.trim().lowercase()
        q.isBlank() || item.title.lowercase().contains(q) || item.category.lowercase().contains(q) ||
            money.format(item.amount).lowercase().contains(q) || item.amount.toString().contains(q) ||
            SimpleDateFormat("dd/MM/yyyy", Locale("pt","BR")).format(Date(item.date)).contains(q)
    }
    val selectableFiltered = filtered
    BackHandler(enabled = selectingTransactions) { selectingTransactions = false; selectedTransactionIds = emptySet() }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Text("Lançamentos", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!selectingTransactions) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val actionChipColor = Color.Gray.copy(alpha = 0.40f)
                        FilledTonalButton(onClick = { showEditPicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp), colors = ButtonDefaults.filledTonalButtonColors(containerColor = actionChipColor, contentColor = MaterialTheme.colorScheme.onSurface)) { Icon(Icons.Default.Edit, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("Editar", fontSize = 11.sp) }
                        FilledTonalButton(onClick = { showDeletePicker = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp), colors = ButtonDefaults.filledTonalButtonColors(containerColor = actionChipColor, contentColor = MaterialTheme.colorScheme.onSurface)) { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("Excluir", color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp) }
                        FilledTonalButton(onClick = { selectingTransactions = true; selectedTransactionIds = emptySet() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp), colors = ButtonDefaults.filledTonalButtonColors(containerColor = actionChipColor, contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Selecionar", fontSize = 11.sp) }
                    }
                } else {
                    FilledTonalButton(onClick = {
                        val visibleIds = selectableFiltered.map { it.id }.toSet()
                        selectedTransactionIds = if (visibleIds.isNotEmpty() && visibleIds.all { it in selectedTransactionIds }) selectedTransactionIds - visibleIds else selectedTransactionIds + visibleIds
                    }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 6.dp), colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.Gray.copy(alpha = 0.40f), contentColor = MaterialTheme.colorScheme.onSurface)) { Text(if (selectableFiltered.isNotEmpty() && selectableFiltered.all { it.id in selectedTransactionIds }) "Desmarcar" else "Selecionar todos", fontSize = 10.sp) }
                    FilledTonalButton(onClick = { selectingTransactions = false; selectedTransactionIds = emptySet() }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 6.dp), colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.Gray.copy(alpha = 0.40f), contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Cancelar", fontSize = 10.sp) }
                    FilledTonalButton(onClick = { confirmBulkDelete = true }, enabled = selectedTransactionIds.isNotEmpty(), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 6.dp), colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.Gray.copy(alpha = 0.40f), contentColor = Red)) { Text("Excluir (${selectedTransactionIds.size})", fontSize = 10.sp) }
                }
            }
        }
        OutlinedTextField(searchText, { searchText = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Procurar lançamento") }, placeholder = { Text("Nome, categoria, valor ou data") }, singleLine = true, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) })
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("Todos", "Entradas", "Despesas", "Repetições").forEach { option ->
                FilterChip(filter == option, { filter = option; selectedTransactionIds = emptySet() }, label = { Text(option, fontSize = 11.sp) }, modifier = Modifier.height(32.dp), colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color.Gray.copy(alpha = 0.40f),
                    containerColor = Color.Gray.copy(alpha = 0.40f),
                    selectedLabelColor = Color.White,
                    labelColor = MaterialTheme.colorScheme.onSurface
                ))
            }
        }
        if (filter == "Repetições") {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(safeRecurrences, key = { "rec_" + it.id }) { rule ->
                    FadeCard("recurrence-" + rule.id, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(rule.title.ifBlank { rule.category }, fontWeight = FontWeight.SemiBold)
                                Text("${rule.frequency} • ${money.format(rule.amount)} • ${if (rule.income) "Entrada" else "Despesa"}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                            TextButton(onClick = { confirmDeleteRule = rule }) { Text("Excluir", color = Red) }
                        }
                    }
                }
                if (safeRecurrences.isEmpty()) item { Text("Nenhuma repetição ativa.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (filtered.isEmpty()) item { Text("Nenhum lançamento por enquanto. Toque em + para começar.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) }
            items(filtered, key = { it.id }) { item ->
                TransactionCard(item, money, selected = selectingTransactions && item.id in selectedTransactionIds, readOnly = false) {
                    if (selectingTransactions) selectedTransactionIds = if (item.id in selectedTransactionIds) selectedTransactionIds - item.id else selectedTransactionIds + item.id
                    else onEdit(item)
                }
            }
        }
    }
    if (showEditPicker) {
        AlertDialog(onDismissRequest = { showEditPicker = false }, title = { Text("Escolher lançamento para editar") },
            text = {
                if (safeItems.isEmpty()) Text("Não há lançamentos para editar.")
                else LazyColumn {
                    items(safeItems, key = { "edit_" + it.id }) { item ->
                        TextButton(onClick = { onEdit(item); showEditPicker = false }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (item.income) "Entrada • " else "Despesa • ") + item.title + " • " + money.format(item.amount))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showEditPicker = false }) { Text("Fechar") } })
    }
    if (confirmBulkDelete) {
        AlertDialog(onDismissRequest = { confirmBulkDelete = false }, title = { Text("Excluir lançamentos selecionados?") }, text = { Text("Serão excluídos ${selectedTransactionIds.size} lançamento(s). Essa ação não pode ser desfeita.") }, confirmButton = { TextButton(onClick = { onDeleteMany(safeItems.filter { it.id in selectedTransactionIds }); selectedTransactionIds = emptySet(); selectingTransactions = false; confirmBulkDelete = false }) { Text("Excluir") } }, dismissButton = { TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancelar") } })
    }
    if (showDeletePicker) {
        AlertDialog(onDismissRequest = { showDeletePicker = false }, title = { Text("Escolher o que excluir") },
            text = {
                if (ordinaryItems.isEmpty() && recurrences.isEmpty()) Text("Não há lançamentos comuns ou repetições para excluir.")
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(ordinaryItems, key = { "tx_" + it.id }) { item ->
                        TextButton(onClick = { confirmDelete = item; showDeletePicker = false }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (item.income) "Entrada • " else "Despesa • ") + item.title + " • " + money.format(item.amount))
                        }
                    }
                    items(safeRecurrences, key = { "rec_" + it.id }) { rule ->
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


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GoalsScreen(
    goals: List<Goal>,
    deposits: List<GoalDeposit>,
    money: NumberFormat,
    quickAmounts: List<Int>,
    openGroupManager: Boolean,
    onGroupManagerHandled: () -> Unit,
    startGoalEditing: Boolean,
    onGoalEditingHandled: () -> Unit,
    collapsedGoalGroups: Set<String>,
    onCollapsedGroupsChange: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    openGoalId: String?,
    onOpenGoalHandled: () -> Unit,
    onMoveMoney: (Goal, Double, Boolean, String) -> Unit,
    onDelete: (Goal) -> Unit,
    onDeleteMany: (List<Goal>) -> Unit,
    onEditGoal: (Goal) -> Unit,
    onChangeDeadline: (Goal, Long) -> Unit,
    onReorderGoals: (List<Goal>) -> Unit
) {
    var selectedGoalId by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Goal?>(null) }
    var amount by remember { mutableStateOf("") }
    var movementTitle by remember { mutableStateOf("") }
    var withdrawal by remember { mutableStateOf(false) }
    var showMoneyDialog by remember { mutableStateOf(false) }
    var confirmNegativeWithdrawal by remember { mutableStateOf<Double?>(null) }
    var showDeadlineDialog by remember { mutableStateOf(false) }
    var deadlineText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Goal?>(null) }
    var selectingGoals by remember { mutableStateOf(false) }
    var goalOrder by remember { mutableStateOf("Personalizada") }
    var goalCalculation by remember { mutableStateOf("D") }
    var selectedGoalIds by remember { mutableStateOf(setOf<String>()) }
    var confirmBulkGoalDelete by remember { mutableStateOf(false) }
    var pendingGroupName by remember { mutableStateOf<String?>(null) }
    var pendingGroupAction by remember { mutableStateOf("Mover") }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    val context = LocalContext.current
    var invalidDeadline by remember { mutableStateOf(false) }
    LaunchedEffect(openGoalId) {
        if (openGoalId != null) {
            selectedGoalId = openGoalId
            onOpenGoalHandled()
        }
    }
    LaunchedEffect(openGroupManager) { if (openGroupManager) { newGroupName = ""; showCreateGroupDialog = true; onGroupManagerHandled() } }
    LaunchedEffect(startGoalEditing) { if (startGoalEditing) { selectingGoals = true; selectedGoalIds = emptySet(); onGoalEditingHandled() } }
    val currentGoal = goals.firstOrNull { it.id == selectedGoalId }
    BackHandler(enabled = selectingGoals && currentGoal == null) { selectingGoals = false; selectedGoalIds = emptySet() }
    BackHandler(enabled = currentGoal != null) { selectedGoalId = null }
    Column(modifier.fillMaxSize().padding(16.dp).then(if (currentGoal != null) Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()) else Modifier)) {
        if (currentGoal == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Minhas metas", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (!selectingGoals) Button(onClick = { newGroupName = ""; showCreateGroupDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)) { Text("Grupos") }
                else Button(onClick = { selectingGoals = false; selectedGoalIds = emptySet(); pendingGroupName = null }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("Cancelar") }
            }
            if (selectingGoals) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (pendingGroupName != null && pendingGroupName!!.isNotEmpty()) TextButton(enabled = selectedGoalIds.isNotEmpty(), onClick = {
                    onReorderGoals(goals.map { if (it.id in selectedGoalIds) it.copy(group = pendingGroupName!!) else it })
                    selectingGoals = false; selectedGoalIds = emptySet(); pendingGroupName = null
                }) { Text("${pendingGroupAction} (${selectedGoalIds.size})") }
                if (pendingGroupName == "") TextButton(enabled = selectedGoalIds.isNotEmpty(), onClick = {
                    onReorderGoals(goals.map { if (it.id in selectedGoalIds) it.copy(group = "") else it })
                    selectingGoals = false; selectedGoalIds = emptySet(); pendingGroupName = null
                }) { Text("Retirar do grupo (${selectedGoalIds.size})") }
                TextButton(enabled = selectedGoalIds.isNotEmpty(), onClick = { confirmBulkGoalDelete = true }) { Text("Excluir (${selectedGoalIds.size})", color = Red) }
            }
            Text("Organizar metas", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Personalizada", "Nome", "Maior valor", "Progresso", "Prazo").forEach { option ->
                    FilterChip(selected = goalOrder == option, onClick = { goalOrder = option }, label = { Text(option) })
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("D" to "Dia", "S" to "Semana", "M" to "Mês").forEach { (key, label) ->
                    FilterChip(selected = goalCalculation == key, onClick = { goalCalculation = key }, label = { Text("Por $label") })
                }
            }
            val orderedGoals = when (goalOrder) {
                "Nome" -> goals.sortedBy { it.title.lowercase() }
                "Maior valor" -> goals.sortedByDescending { it.target }
                "Progresso" -> goals.sortedByDescending { it.saved / it.target.coerceAtLeast(0.01) }
                "Prazo" -> goals.sortedBy { if (it.deadline == 0L) Long.MAX_VALUE else it.deadline }
                else -> goals
            }
            Spacer(Modifier.height(8.dp))
            if (goals.isEmpty()) Text("Crie sua primeira meta tocando no botão +.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            val groupedGoals = orderedGoals.groupBy { it.group.trim().ifBlank { "Sem grupo" } }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                groupedGoals.forEach { (groupName, groupItems) ->
                    item(key = "group-$groupName") {
                        val groupCollapsed = groupName in collapsedGoalGroups
                        val arrowRotation by animateFloatAsState(if (groupCollapsed) -90f else 0f, animationSpec = tween(220), label = "group-arrow")
                        FadeCard("goal-group-" + groupName, Modifier.fillMaxWidth(), Color(groupItems.firstOrNull()?.color ?: 0xFF62696E), RoundedCornerShape(16.dp), onClick = {
                            onCollapsedGroupsChange(if (groupCollapsed) collapsedGoalGroups - groupName else collapsedGoalGroups + groupName)
                        }) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = Color(groupItems.firstOrNull()?.color ?: 0xFF8B80F9).copy(alpha = 0.22f), modifier = Modifier.size(36.dp)) {
                                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    Text(groupItems.firstOrNull()?.groupIcon ?: "📁", fontSize = 14.sp)
                                    Icon(Icons.Default.ExpandMore, contentDescription = if (groupCollapsed) "Expandir grupo" else "Recolher grupo", tint = Color.White, modifier = Modifier.size(17.dp).graphicsLayer { rotationZ = arrowRotation })
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(groupName, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${groupItems.size} meta(s)", color = Color.White, fontSize = 12.sp)
                            }
                        }
                        val groupDaily = groupItems.sumOf { g ->
                            val days = if (g.deadline > System.currentTimeMillis()) ((g.deadline - System.currentTimeMillis()) / 86400000L + 1).coerceAtLeast(1) else 0L
                            if (days > 0 && g.target > g.saved) (g.target - g.saved) / days else 0.0
                        }
                        val groupWeekly = groupItems.sumOf { g ->
                            val days = if (g.deadline > System.currentTimeMillis()) ((g.deadline - System.currentTimeMillis()) / 86400000L + 1).coerceAtLeast(1) else 0L
                            if (days > 0 && g.target > g.saved) (g.target - g.saved) / ((days + 6) / 7).coerceAtLeast(1) else 0.0
                        }
                        val groupMonthly = groupItems.sumOf { g ->
                            val days = if (g.deadline > System.currentTimeMillis()) ((g.deadline - System.currentTimeMillis()) / 86400000L + 1).coerceAtLeast(1) else 0L
                            if (g.target > g.saved) (g.target - g.saved) / (if (days > 0) ((days + 29) / 30).coerceAtLeast(1) else 1) else 0.0
                        }
                        Text("Total do grupo: ${money.format(groupItems.sumOf { it.saved })} / ${money.format(groupItems.sumOf { it.target })}", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(start = 44.dp, bottom = 2.dp))
                        val groupRequired = when (goalCalculation) { "D" -> groupDaily; "S" -> groupWeekly; else -> groupMonthly }
                        Text("Necessário no grupo por ${when (goalCalculation) { "D" -> "dia"; "S" -> "semana"; else -> "mês" }}: ${money.format(groupRequired)}", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(start = 44.dp, bottom = 6.dp))
                    }
                    if (groupName !in collapsedGoalGroups) {
                        items(groupItems, key = { it.id }) { goal ->
                            FadeCard("goal-list-" + goal.id, Modifier.fillMaxWidth().animateItem(), MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium, onClick = { if (selectingGoals) selectedGoalIds = if (goal.id in selectedGoalIds) selectedGoalIds - goal.id else selectedGoalIds + goal.id else selectedGoalId = goal.id }) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (selectingGoals) Checkbox(checked = goal.id in selectedGoalIds, onCheckedChange = { checked -> selectedGoalIds = if (checked) selectedGoalIds + goal.id else selectedGoalIds - goal.id })
                                    Column(Modifier.weight(1f)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${goal.emoji}  ${goal.title}", modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, color = Color.White)
                                            Text(if (goal.saved >= goal.target) "100%" else "${(goal.saved / goal.target * 100).toInt().coerceAtLeast(0)}%", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                                        }
                                        val safeTarget = goal.target.coerceAtLeast(0.01)
                                        val percent = (goal.saved / safeTarget * 100).toInt().coerceAtLeast(0)
                                        LinearProgressIndicator(progress = { (goal.saved / safeTarget).toFloat().coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Color(goal.color), trackColor = Color(goal.color).copy(alpha = 0.16f))
                                        Text(money.format(goal.saved) + " / " + money.format(goal.target), color = Color.White)
                                        val needed = (goal.target - goal.saved).coerceAtLeast(0.0)
                                        val daysLeft = if (goal.deadline > System.currentTimeMillis()) ((goal.deadline - System.currentTimeMillis()) / 86400000L + 1).coerceAtLeast(1) else 0L
                                        val periodCount = when (goalCalculation) { "D" -> daysLeft; "S" -> if (daysLeft > 0) (daysLeft + 6) / 7 else 0L; else -> if (daysLeft > 0) (daysLeft + 29) / 30 else 0L }
                                        Text(if (goal.saved >= goal.target) "Meta concluída" else if (periodCount > 0) "Necessário por " + when (goalCalculation) { "D" -> "dia"; "S" -> "semana"; else -> "mês" } + ": " + money.format(needed / periodCount) else "Defina um prazo para acompanhar o valor necessário", color = Color.White, fontSize = 12.sp)
                                        if (goal.deadline > 0L) Text("Prazo: " + SimpleDateFormat("dd/MM/yyyy", Locale("pt","BR")).format(Date(goal.deadline)), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    }
                                    if (goalOrder == "Personalizada" && !selectingGoals) {
                                        val groupKey = goal.group.trim().ifBlank { "Sem grupo" }
                                        val sameGroupIds = goals.filter { it.group.trim().ifBlank { "Sem grupo" } == groupKey }.map { it.id }
                                        val positionInGroup = sameGroupIds.indexOf(goal.id)
                                        val canMoveUp = positionInGroup > 0
                                        val canMoveDown = positionInGroup >= 0 && positionInGroup < sameGroupIds.lastIndex
                                        Column {
                                            FilledTonalIconButton(onClick = {
                                                val neighborId = sameGroupIds.getOrNull(positionInGroup - 1)
                                                val from = goals.indexOfFirst { it.id == goal.id }
                                                val to = goals.indexOfFirst { it.id == neighborId }
                                                if (from >= 0 && to >= 0) {
                                                    val reordered = goals.toMutableList()
                                                    val item = reordered[from]
                                                    reordered[from] = reordered[to]
                                                    reordered[to] = item
                                                    onReorderGoals(reordered)
                                                }
                                            }, enabled = canMoveUp) { Icon(Icons.Default.ExpandMore, contentDescription = "Mover meta para cima", modifier = Modifier.graphicsLayer { rotationZ = 180f }) }
                                            FilledTonalIconButton(onClick = {
                                                val neighborId = sameGroupIds.getOrNull(positionInGroup + 1)
                                                val from = goals.indexOfFirst { it.id == goal.id }
                                                val to = goals.indexOfFirst { it.id == neighborId }
                                                if (from >= 0 && to >= 0) {
                                                    val reordered = goals.toMutableList()
                                                    val item = reordered[from]
                                                    reordered[from] = reordered[to]
                                                    reordered[to] = item
                                                    onReorderGoals(reordered)
                                                }
                                            }, enabled = canMoveDown) { Icon(Icons.Default.ExpandMore, contentDescription = "Mover meta para baixo") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val goal = currentGoal
            val history = deposits.filter { it.goalId == goal.id }.sortedByDescending { it.date }
            val added = history.filterNot { it.isWithdrawal }.sumOf { it.amount }
            val removed = history.filter { it.isWithdrawal }.sumOf { it.amount }
            val remaining = (goal.target - goal.saved).coerceAtLeast(0.0)
            TextButton(onClick = { selectedGoalId = null }) { Text("‹ Todas as metas") }
            Text("${goal.emoji}  ${goal.title}", fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(money.format(goal.saved) + " de " + money.format(goal.target), color = financialColor(goal.saved), fontSize = 21.sp, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(progress = { (goal.saved / goal.target.coerceAtLeast(0.01)).toFloat().coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            Text(if (goal.saved >= goal.target) "100% concluído • excedente: ${money.format(goal.saved-goal.target)}" else "${(goal.saved/goal.target.coerceAtLeast(0.01)*100).toInt().coerceAtLeast(0)}% concluído", color = Color(goal.color))
            Spacer(Modifier.height(12.dp))
            FadeCard("goal-detail-" + goal.id, Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(if (goal.deadline > 0L) "Prazo: " + SimpleDateFormat("dd/MM/yyyy", Locale("pt","BR")).format(Date(goal.deadline)) else "Prazo não definido", fontWeight = FontWeight.SemiBold)
                    Text("Adicionado: ${money.format(added)}", color = Green, fontSize = 13.sp)
                    Text("Retirado: ${money.format(removed)}", color = Red, fontSize = 13.sp)
                    if (remaining <= 0.0) Text("Meta concluída!", color = Green)
                    else if (goal.deadline > System.currentTimeMillis()) {
                        val days = ((goal.deadline - System.currentTimeMillis()) / 86400000L + 1).coerceAtLeast(1)
                        val weeks = ((days + 6) / 7).coerceAtLeast(1)
                        val months = ((days + 29) / 30).coerceAtLeast(1)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("D" to "Dia", "S" to "Semana", "M" to "Mês").forEach { (key, label) ->
                                FilterChip(selected = goalCalculation == key, onClick = { goalCalculation = key }, label = { Text(label, fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                            }
                        }
                        val required = when (goalCalculation) { "D" -> remaining / days; "S" -> remaining / weeks; else -> remaining / months }
                        Text("Necessário por ${when (goalCalculation) { "D" -> "dia"; "S" -> "semana"; else -> "mês" }}: ${money.format(required)}", color = MaterialTheme.colorScheme.tertiary, fontSize = 13.sp)
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("D" to "Dia", "S" to "Semana", "M" to "Mês").forEach { (key, label) ->
                                FilterChip(selected = goalCalculation == key, onClick = { goalCalculation = key }, label = { Text(label, fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                            }
                        }
                        Text("Necessário por mês: ${money.format(remaining)} (valor restante total)", color = MaterialTheme.colorScheme.tertiary, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { selected = goal; amount = ""; movementTitle = ""; withdrawal = false; showMoneyDialog = true }, modifier = Modifier.weight(1f)) { Text("Adicionar") }
                OutlinedButton(onClick = { selected = goal; amount = ""; movementTitle = ""; withdrawal = true; showMoneyDialog = true }, modifier = Modifier.weight(1f)) { Text("Retirar") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onEditGoal(goal) }, modifier = Modifier.weight(1f)) { Text("Editar") }
                OutlinedButton(onClick = { deadlineText = if (goal.deadline > 0L) SimpleDateFormat("dd/MM/yyyy", Locale("pt","BR")).format(Date(goal.deadline)) else ""; showDeadlineDialog = true }, modifier = Modifier.weight(1f)) { Text(if (goal.deadline > 0L) "Alterar prazo" else "Definir prazo") }
            }
            TextButton(onClick = { deleteTarget = goal }) { Text("Excluir meta", color = Red) }
            Spacer(Modifier.height(8.dp))
            Text("Lançamentos", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            if (history.isEmpty()) Text("Nenhum lançamento nesta meta.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else history.forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title.ifBlank { if (item.isWithdrawal) "Retirada" else "Adição" }, fontWeight = FontWeight.Medium)
                        Text(SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale("pt","BR")).format(Date(item.date)), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                    Text((if (item.isWithdrawal) "−" else "+") + money.format(item.amount), color = if (item.isWithdrawal) Red else Green, fontWeight = FontWeight.Bold)
                }
                Divider()
            }
        }
    }
    if (confirmBulkGoalDelete) {
        AlertDialog(onDismissRequest = { confirmBulkGoalDelete = false }, title = { Text("Excluir metas selecionadas?") }, text = { Text("Serão excluídas ${selectedGoalIds.size} meta(s) e seus lançamentos.") }, confirmButton = { TextButton(onClick = { onDeleteMany(goals.filter { it.id in selectedGoalIds }); selectedGoalIds = emptySet(); selectingGoals = false; confirmBulkGoalDelete = false }) { Text("Excluir") } }, dismissButton = { TextButton(onClick = { confirmBulkGoalDelete = false }) { Text("Cancelar") } })
    }
    if (showMoneyDialog && selected != null) {
        val goal = selected!!
        AlertDialog(onDismissRequest = { showMoneyDialog = false; confirmNegativeWithdrawal = null },
            title = { Text(if (withdrawal) "Retirar" else "Adicionar") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(movementTitle, { movementTitle = it }, label = { Text("Descrição (opcional)") }, singleLine = true)
                OutlinedTextField(amount, { amount = centsInput(it) }, label = { Text("Valor (R$)") }, placeholder = { Text("0,00") }, singleLine = true, isError = !isMoneyInputValid(amount), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), visualTransformation = MoneyVisualTransformation())
                if (quickAmounts.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        quickAmounts.forEach { extra ->
                            OutlinedButton(onClick = { amount = moneyInput((parseMoney(amount) ?: 0.0) + extra) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp, vertical = 5.dp)) { Text("+R$ $extra", fontSize = 11.sp, maxLines = 1) }
                        }
                    }
                }
                if (!isMoneyInputValid(amount)) Text("Digite somente números.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            } },
            confirmButton = { TextButton(enabled = parseMoney(amount) != null, onClick = {
                parseMoney(amount)?.let { value ->
                    if (withdrawal && goal.saved - value < 0.0) confirmNegativeWithdrawal = value
                    else { onMoveMoney(goal, value, withdrawal, movementTitle.ifBlank { if (withdrawal) "Retirada" else "Adição" }); showMoneyDialog = false }
                }
            }) { Text(if (withdrawal) "Retirar" else "Adicionar") } },
            dismissButton = { TextButton(onClick = { showMoneyDialog = false }) { Text("Cancelar") } })
        confirmNegativeWithdrawal?.let { value ->
            AlertDialog(onDismissRequest = { confirmNegativeWithdrawal = null }, title = { Text("Confirmar saldo negativo?") },
                text = { Text("Essa retirada deixará sua meta com saldo negativo de ${money.format(goal.saved-value)}. Deseja continuar?") },
                confirmButton = { TextButton(onClick = { onMoveMoney(goal, value, true, movementTitle.ifBlank { "Retirada" }); confirmNegativeWithdrawal = null; showMoneyDialog = false }) { Text("Continuar") } },
                dismissButton = { TextButton(onClick = { confirmNegativeWithdrawal = null }) { Text("Cancelar") } })
        }
    }
    if (showDeadlineDialog && currentGoal != null) {
        val goal = currentGoal
        AlertDialog(onDismissRequest = { showDeadlineDialog = false; invalidDeadline = false }, title = { Text("Alterar prazo") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Escolha um prazo rápido ou informe uma data.")
                if (invalidDeadline) Text("Data inválida. Use uma data real no formato DD/MM/AAAA, igual ou posterior a hoje.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { val c = java.util.Calendar.getInstance(); c.add(java.util.Calendar.MONTH,1); c.set(java.util.Calendar.HOUR_OF_DAY,23); c.set(java.util.Calendar.MINUTE,59); deadlineText = SimpleDateFormat("dd/MM/yyyy", Locale("pt","BR")).format(c.time); invalidDeadline = false }) { Text("1 mês") }
                    OutlinedButton(onClick = { val c = java.util.Calendar.getInstance(); c.add(java.util.Calendar.MONTH,3); c.set(java.util.Calendar.HOUR_OF_DAY,23); c.set(java.util.Calendar.MINUTE,59); deadlineText = SimpleDateFormat("dd/MM/yyyy", Locale("pt","BR")).format(c.time); invalidDeadline = false }) { Text("3 meses") }
                }
                OutlinedButton(onClick = {
                    val c = java.util.Calendar.getInstance()
                    DatePickerDialog(context, { _, y, m, d -> deadlineText = String.format(Locale("pt","BR"), "%02d/%02d/%04d", d,m+1,y); invalidDeadline = false }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.fillMaxWidth()) { Text(if (deadlineText.isBlank()) "Escolher data no calendário" else deadlineText) }
             } },
            confirmButton = { TextButton(enabled = deadlineText.isNotBlank(), onClick = {
                try {
                    val parser = SimpleDateFormat("dd/MM/yyyy", Locale("pt","BR")).apply { isLenient = false }
                    val parsed = parser.parse(deadlineText)
                    if (parsed != null) {
                        val c = java.util.Calendar.getInstance().apply { time = parsed; set(java.util.Calendar.HOUR_OF_DAY,23); set(java.util.Calendar.MINUTE,59); set(java.util.Calendar.SECOND,59) }
                        if (c.timeInMillis >= System.currentTimeMillis()) { onChangeDeadline(goal,c.timeInMillis); showDeadlineDialog = false; invalidDeadline = false } else invalidDeadline = true
                    }
                } catch (_: Exception) { invalidDeadline = true }
            }) { Text("Salvar prazo") } },
            dismissButton = { TextButton(onClick = { showDeadlineDialog = false; invalidDeadline = false }) { Text("Cancelar") } })
    }
    deleteTarget?.let { goal ->
        AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Excluir meta?") }, text = { Text("Os lançamentos desta meta também serão excluídos.") },
            confirmButton = { TextButton(onClick = { onDelete(goal); selectedGoalId = null; deleteTarget = null }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } })
    }
    if (showCreateGroupDialog) {
        val groupNames = goals.map { it.group.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        AlertDialog(onDismissRequest = { showCreateGroupDialog = false }, title = { Text("Grupos") },
            text = { Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(newGroupName, { newGroupName = it }, label = { Text("Novo grupo") }, placeholder = { Text("Ex.: Viagens, Casa") }, singleLine = true)
                Button(enabled = newGroupName.isNotBlank() && newGroupName.trim() != "Sem grupo" && groupNames.none { it.equals(newGroupName.trim(), true) }, colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    onClick = { pendingGroupName = newGroupName.trim(); pendingGroupAction = "Adicionar"; selectedGoalIds = emptySet(); selectingGoals = true; showCreateGroupDialog = false },
                    modifier = Modifier.fillMaxWidth()) { Text("Criar grupo") }
                if (groupNames.isNotEmpty()) {
                    Text("Grupos existentes", fontWeight = FontWeight.SemiBold)
                    groupNames.forEach { name ->
                        var groupNameDraft by remember(name) { mutableStateOf(name) }
                        var groupIconDraft by remember(name) { mutableStateOf(goals.firstOrNull { it.group.trim() == name }?.groupIcon ?: "📁") }
                        var groupColorDraft by remember(name) { mutableLongStateOf(goals.firstOrNull { it.group.trim() == name }?.color ?: 0xFF62696E) }
                        var editingThisGroup by remember(name) { mutableStateOf(false) }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(name, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                TextButton(onClick = { editingThisGroup = !editingThisGroup; groupNameDraft = name; groupIconDraft = goals.firstOrNull { it.group.trim() == name }?.groupIcon ?: "📁"; groupColorDraft = goals.firstOrNull { it.group.trim() == name }?.color ?: 0xFF62696E }) { Text(if (editingThisGroup) "Fechar" else "Editar") }
                            }
                            if (editingThisGroup) {
                                OutlinedTextField(groupNameDraft, { groupNameDraft = it }, label = { Text("Nome do grupo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(groupIconDraft, { groupIconDraft = it }, label = { Text("Ícone (use seu teclado)") }, singleLine = true, modifier = Modifier.weight(1f))
                                    FilledTonalIconButton(onClick = { groupIconDraft = "" }) { Icon(Icons.Default.Add, contentDescription = "Adicionar ícone personalizado") }
                                }
                                Text("Digite ou cole um emoji no campo de ícone.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                Text("Cor do cartão do grupo", fontWeight = FontWeight.SemiBold, color = Color.White)
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0xFFE7BFC0,0xFFEBC9B8,0xFFF0E0B8,0xFFB7C7A8,0xFFB5D0C9,0xFFB7CEDF,0xFFC6B4D6,0xFFD5B6CC,0xFFD4C3B5,0xFFA8B8BF).forEach { swatch ->
                                        Surface(shape = CircleShape, color = Color(swatch), modifier = Modifier.size(30.dp).clickable { groupColorDraft = swatch }) {
                                            if (groupColorDraft == swatch) Icon(Icons.Default.CheckCircle, contentDescription = "Cor selecionada", tint = Color.White, modifier = Modifier.padding(5.dp))
                                        }
                                    }
                                }
                                Button(enabled = groupNameDraft.isNotBlank() && groupNameDraft.trim() != "Sem grupo" && (groupNameDraft.trim().equals(name, true) || groupNames.none { it.equals(groupNameDraft.trim(), true) }) && groupIconDraft.isNotBlank(),
                                    onClick = {
                                        val renamed = groupNameDraft.trim()
                                        onReorderGoals(goals.map { if (it.group.trim() == name) it.copy(group = renamed, groupIcon = groupIconDraft.trim(), color = groupColorDraft) else it })
                                        editingThisGroup = false
                                    }, colors = ButtonDefaults.buttonColors(containerColor = Accent), modifier = Modifier.fillMaxWidth()) { Text("Salvar alterações") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                TextButton(onClick = { pendingGroupName = name; pendingGroupAction = "Adicionar"; selectedGoalIds = emptySet(); selectingGoals = true; showCreateGroupDialog = false }) { Text("Adicionar") }
                                TextButton(onClick = { pendingGroupName = ""; pendingGroupAction = "Retirar"; selectedGoalIds = emptySet(); selectingGoals = true; showCreateGroupDialog = false }) { Text("Retirar") }
                                TextButton(onClick = { pendingGroupName = name; pendingGroupAction = "Mover"; selectedGoalIds = emptySet(); selectingGoals = true; showCreateGroupDialog = false }) { Text("Mover") }
                            }
                        }
                    }
                } else Text("Nenhum grupo criado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } },
            confirmButton = { TextButton(onClick = { showCreateGroupDialog = false }) { Text("Fechar") } })
    }
}


private data class ReportBucket(
    val label: String,
    val start: Long,
    val end: Long,
    val income: Double,
    val expenses: Double
) {
    val net: Double get() = income - expenses
}

@Composable
fun ReportsScreen(items: List<Transaction>, goals: List<Goal>, money: NumberFormat, modifier: Modifier = Modifier, reportCategoryOrder: List<String> = emptyList(), onCategoryOrderChange: (List<String>) -> Unit = {}) {
    val income = items.filter { it.income }.sumOf { it.amount }
    val expenses = items.filter { !it.income }.sumOf { it.amount }
    val totalSaved = goals.sumOf { it.saved }
    val totalTarget = goals.sumOf { it.target }
    val groupedCategories = items.groupBy { it.category.ifBlank { "Sem categoria" } }.toList()
    val byCategory = groupedCategories.sortedWith(
        compareBy<Pair<String, List<Transaction>>> { pair -> reportCategoryOrder.indexOf(pair.first).let { if (it < 0) Int.MAX_VALUE else it } }
            .thenByDescending { (_, entries) -> entries.sumOf { it.amount } }
    )
    val now = System.currentTimeMillis()
    var period by remember { mutableStateOf("Horas") }
    var chartExpanded by remember { mutableStateOf(true) }
    var selectedIndex by remember { mutableIntStateOf(-1) }
    var summaryExpanded by remember { mutableStateOf(true) }
    var goalsReportExpanded by remember { mutableStateOf(true) }
    var categoriesExpanded by remember { mutableStateOf(true) }
    var editingCategoryOrder by remember { mutableStateOf(false) }
    var chartScale by remember { mutableFloatStateOf(1f) }

    val ranges = remember(period, now) {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val result = mutableListOf<Triple<String, Long, Long>>()
        when (period) {
            "Minutos" -> {
                val end = now
                val start = end - 60L * 60L * 1000L
                for (i in 0 until 12) {
                    val a = start + i * 5L * 60L * 1000L
                    val b = if (i == 11) end else a + 5L * 60L * 1000L
                    result.add(Triple(SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date(a)), a, b))
                }
            }
            "Horas" -> {
                val dayStart = (cal.clone() as java.util.Calendar).apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                }
                for (hour in 0..23) {
                    val a = (dayStart.clone() as java.util.Calendar).apply { add(java.util.Calendar.HOUR_OF_DAY, hour) }
                    val b = (a.clone() as java.util.Calendar).apply { add(java.util.Calendar.HOUR_OF_DAY, 1) }
                    result.add(Triple(String.format(Locale("pt", "BR"), "%02dh", hour), a.timeInMillis, b.timeInMillis))
                }
            }
            "Dias" -> {
                val today = (cal.clone() as java.util.Calendar).apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                }
                for (offset in 29 downTo 0) {
                    val a = (today.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_MONTH, -offset) }
                    val b = (a.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_MONTH, 1) }
                    result.add(Triple(SimpleDateFormat("dd/MM", Locale("pt", "BR")).format(Date(a.timeInMillis)), a.timeInMillis, b.timeInMillis))
                }
            }
            "Semanas" -> {
                val monday = (cal.clone() as java.util.Calendar).apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                    val day = get(java.util.Calendar.DAY_OF_WEEK)
                    add(java.util.Calendar.DAY_OF_MONTH, -((day + 5) % 7))
                }
                for (offset in 11 downTo 0) {
                    val a = (monday.clone() as java.util.Calendar).apply { add(java.util.Calendar.WEEK_OF_YEAR, -offset) }
                    val b = (a.clone() as java.util.Calendar).apply { add(java.util.Calendar.WEEK_OF_YEAR, 1) }
                    result.add(Triple(SimpleDateFormat("dd/MM", Locale("pt", "BR")).format(Date(a.timeInMillis)), a.timeInMillis, b.timeInMillis))
                }
            }
            else -> {
                val first = (cal.clone() as java.util.Calendar).apply {
                    set(java.util.Calendar.DAY_OF_MONTH, 1); set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                for (offset in 11 downTo 0) {
                    val a = (first.clone() as java.util.Calendar).apply { add(java.util.Calendar.MONTH, -offset) }
                    val b = (a.clone() as java.util.Calendar).apply { add(java.util.Calendar.MONTH, 1) }
                    result.add(Triple(SimpleDateFormat("MMM/yy", Locale("pt", "BR")).format(Date(a.timeInMillis)).replaceFirstChar { it.uppercase() }, a.timeInMillis, b.timeInMillis))
                }
            }
        }
        result.map { (label, start, end) ->
            val periodItems = items.filter { it.date >= start && it.date < end }
            ReportBucket(label, start, end, periodItems.filter { it.income }.sumOf { it.amount }, periodItems.filter { !it.income }.sumOf { it.amount })
        }
    }
    val activeIndex = selectedIndex.takeIf { it >= 0 } ?: ranges.indexOfFirst { now >= it.start && now < it.end }.takeIf { it >= 0 } ?: ranges.lastIndex
    val selected = ranges.getOrNull(activeIndex)
    val selectionColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val requiredPerDay = goals.sumOf { g -> if (g.deadline > now && g.target > g.saved) (g.target-g.saved) / (((g.deadline-now)/86400000L+1).coerceAtLeast(1)) else 0.0 }
    val requiredPerWeek = goals.sumOf { g -> if (g.deadline > now && g.target > g.saved) (g.target-g.saved) / ((((g.deadline-now)/86400000L+1+6)/7).coerceAtLeast(1)) else 0.0 }
    val requiredPerMonth = goals.sumOf { g -> if (g.target > g.saved) (g.target-g.saved) / (if (g.deadline > now) (((g.deadline-now)/86400000L+1+29)/30).coerceAtLeast(1) else 1) else 0.0 }

    val chartScrollState = androidx.compose.foundation.rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(period, ranges.size, chartExpanded, activeIndex) {
        androidx.compose.runtime.withFrameNanos { }
        val target = with(density) { (activeIndex * 48).dp.roundToPx() }
        chartScrollState.scrollTo(target.coerceIn(0, chartScrollState.maxValue))
    }
    Column(modifier.fillMaxSize().padding(20.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        Text("Relatórios", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(10.dp))
        FadeCard("card-1423", Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                val chartArrowRotation by animateFloatAsState(if (chartExpanded) 180f else 0f, animationSpec = tween(220), label = "report-chart-arrow")
                Row(Modifier.fillMaxWidth().clickable { chartExpanded = !chartExpanded; if (chartExpanded) selectedIndex = -1 }, verticalAlignment = Alignment.CenterVertically) {
                    Text("Gráfico", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ExpandMore, contentDescription = if (chartExpanded) "Recolher gráfico" else "Expandir gráfico", tint = Accent, modifier = Modifier.graphicsLayer { rotationZ = chartArrowRotation })
                }
                if (chartExpanded) {
                Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Minutos", "Horas", "Dias", "Semanas", "Meses").forEach { option ->
                        FilterChip(selected = period == option, onClick = { period = option; selectedIndex = -1 }, label = { Text(option) })
                    }
                }
                Text(when (period) {
                    "Minutos" -> "Última hora, dividida em intervalos de 5 minutos"
                    "Horas" -> "Hoje, separado por hora"
                    "Dias" -> "Últimos 30 dias"
                    "Semanas" -> "Últimas 12 semanas"
                    else -> "Últimos 12 meses"
                }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                val maxValue = (ranges.maxOfOrNull { maxOf(it.income, it.expenses) } ?: 0.0).coerceAtLeast(1.0)
                val graphWidth = ((ranges.size * 48).coerceAtLeast(300) * chartScale).dp
                Row(Modifier.fillMaxWidth().horizontalScroll(chartScrollState)) {
                    Canvas(
                        Modifier.width(graphWidth).height(190.dp)
                            .pointerInput(period, ranges.size) {
                                detectTapGestures { tap ->
                                    val slot = size.width.toFloat() / ranges.size.coerceAtLeast(1)
                                    selectedIndex = (tap.x / slot).toInt().coerceIn(0, ranges.lastIndex)
                                }
                            }
                            .pointerInput(period) {
                                detectTransformGestures { _, _, zoom, _ -> chartScale = (chartScale * zoom).coerceIn(0.55f, 2.5f) }
                            }
                    ) {
                        if (ranges.isNotEmpty()) {
                            val padTop = 12.dp.toPx()
                            val padBottom = 12.dp.toPx()
                            val plotHeight = size.height - padTop - padBottom
                            for (line in 0..4) {
                                val y = padTop + plotHeight * line / 4f
                                drawLine(Color.Gray.copy(alpha = 0.18f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                            }
                            val slot = size.width / ranges.size
                            val barWidth = (slot * 0.30f).coerceAtLeast(3.dp.toPx())
                            ranges.forEachIndexed { index, bucket ->
                                val x = index * slot
                                val incomeHeight = (bucket.income / maxValue).toFloat() * plotHeight
                                val expenseHeight = (bucket.expenses / maxValue).toFloat() * plotHeight
                                if (bucket.income > 0.0) drawRoundRect(Green, Offset(x + slot * 0.16f, size.height - padBottom - incomeHeight), androidx.compose.ui.geometry.Size(barWidth, incomeHeight.coerceAtLeast(2.dp.toPx())), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                                if (bucket.expenses > 0.0) drawRoundRect(Red, Offset(x + slot * 0.54f, size.height - padBottom - expenseHeight), androidx.compose.ui.geometry.Size(barWidth, expenseHeight.coerceAtLeast(2.dp.toPx())), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                                if (index == activeIndex) drawRoundRect(selectionColor, Offset(x + 1.dp.toPx(), padTop), androidx.compose.ui.geometry.Size(slot - 2.dp.toPx(), plotHeight), androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(chartScrollState)) {
                    Row(Modifier.width(graphWidth)) {
                        ranges.forEach { bucket ->
                            Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                                Text(bucket.label, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
                if (selected != null) {
                    FadeCard("card-1489", Modifier, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Período: ${selected.label}", fontWeight = FontWeight.SemiBold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column { Text("Entradas", color = Green, fontSize = 11.sp); Text(money.format(selected.income), color = Green, fontWeight = FontWeight.SemiBold) }
                                Column { Text("Despesas", color = Red, fontSize = 11.sp); Text(money.format(selected.expenses), color = Red, fontWeight = FontWeight.SemiBold) }
                                Column { Text("Resultado", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp); Text(money.format(selected.net), color = financialColor(selected.net, MaterialTheme.colorScheme.tertiary), fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
                if (items.isEmpty()) Text("Adicione um lançamento para visualizar o gráfico.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Toque em uma coluna para consultar os valores daquele período.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        FadeCard("card-1506", Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth().clickable { summaryExpanded = !summaryExpanded }, verticalAlignment = Alignment.CenterVertically) {
                    Text("Resumo financeiro", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ExpandMore, contentDescription = if (summaryExpanded) "Recolher resumo" else "Expandir resumo", modifier = Modifier.graphicsLayer { rotationZ = if (summaryExpanded) 180f else 0f })
                }
                androidx.compose.animation.AnimatedVisibility(visible = summaryExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SummaryCard("Saldo", money.format(income-expenses), financialColor(income-expenses, MaterialTheme.colorScheme.tertiary))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { SummaryCard("Entrada", money.format(income), Green) }
                            Box(Modifier.weight(1f)) { SummaryCard("Despesa", money.format(expenses), Red) }
                        }
                        SummaryCard("Lançamentos", items.size.toString(), MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        FadeCard("card-1525", Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth().clickable { goalsReportExpanded = !goalsReportExpanded }, verticalAlignment = Alignment.CenterVertically) {
                    Text("Resumo das Metas", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ExpandMore, contentDescription = "Recolher ou expandir metas", modifier = Modifier.graphicsLayer { rotationZ = if (goalsReportExpanded) 180f else 0f })
                }
                androidx.compose.animation.AnimatedVisibility(visible = goalsReportExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SummaryCard("Valor total", money.format(totalTarget), MaterialTheme.colorScheme.tertiary)
                        SummaryCard("Metas criadas", goals.size.toString(), MaterialTheme.colorScheme.tertiary)
                        Text("Necessário por", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Dia", "Semana", "Mês").forEach { label -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.Medium) } }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(requiredPerDay, requiredPerWeek, requiredPerMonth).forEach { value -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(money.format(value), color = MaterialTheme.colorScheme.tertiary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) } }
                        }
                        SummaryCard("Acumulado", money.format(totalSaved), financialColor(totalSaved, MaterialTheme.colorScheme.tertiary))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        FadeCard("card-1547", Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Categorias", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).clickable { categoriesExpanded = !categoriesExpanded })
                    TextButton(onClick = { editingCategoryOrder = !editingCategoryOrder }) {
                        Text(if (editingCategoryOrder) "Concluir" else "Editar")
                    }
                    IconButton(onClick = { categoriesExpanded = !categoriesExpanded }) {
                        Icon(Icons.Default.ExpandMore, contentDescription = if (categoriesExpanded) "Recolher categorias" else "Expandir categorias", modifier = Modifier.graphicsLayer { rotationZ = if (categoriesExpanded) 180f else 0f })
                    }
                }
                androidx.compose.animation.AnimatedVisibility(visible = categoriesExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (editingCategoryOrder && byCategory.isNotEmpty()) {
                            Text("Use as setas para mudar a posição. Isso não altera nem agrupa lançamentos.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                        if (byCategory.isEmpty()) Text("Ainda não há lançamentos por categoria.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        androidx.compose.foundation.lazy.LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                            userScrollEnabled = true,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(byCategory, key = { it.first }) { (category, entries) ->
                                val categoryIncome = entries.filter { it.income }.sumOf { it.amount }
                                val categoryExpenses = entries.filter { !it.income }.sumOf { it.amount }
                                val categoryPosition = byCategory.indexOfFirst { it.first == category }
                                FadeCard("report-category-" + category, Modifier.fillMaxWidth().animateItem(), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(category, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            if (editingCategoryOrder) {
                                                IconButton(enabled = categoryPosition > 0, onClick = {
                                                    val reordered = byCategory.map { it.first }.toMutableList()
                                                    java.util.Collections.swap(reordered, categoryPosition, categoryPosition - 1)
                                                    onCategoryOrderChange(reordered)
                                                }) { Text("↑", fontSize = 20.sp) }
                                                IconButton(enabled = categoryPosition < byCategory.lastIndex, onClick = {
                                                    val reordered = byCategory.map { it.first }.toMutableList()
                                                    java.util.Collections.swap(reordered, categoryPosition, categoryPosition + 1)
                                                    onCategoryOrderChange(reordered)
                                                }) { Text("↓", fontSize = 20.sp) }
                                            }
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Entradas", color = Green, fontSize = 12.sp); Text(money.format(categoryIncome), color = Green, fontWeight = FontWeight.SemiBold) }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Saídas", color = Red, fontSize = 12.sp); Text(money.format(categoryExpenses), color = Red, fontWeight = FontWeight.SemiBold) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompactGoalRate(title: String, value: String, modifier: Modifier = Modifier) {
    FadeCard("goal-rate-" + title.hashCode(), modifier, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun SummaryCard(title: String, value: String, color: Color) {
    FadeCard("card-1615", Modifier.fillMaxWidth().padding(bottom = 10.dp), MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, color = color, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AppearanceColorRow(
    title: String,
    subtitle: String,
    color: Color,
    onReset: () -> Unit,
    onCustomize: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(36.dp).background(color, CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        TextButton(onClick = onReset, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Padrão") }
        Button(onClick = onCustomize, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) { Text("Editar") }
    }
}

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    goals: List<Goal>,
    manualWidgetGoalIds: List<String>,
    onWidgetGoalSelectionChange: (List<String>) -> Unit,
    widgetMode: String,
    selectedWidgetGoalId: String,
    onWidgetModeChange: (String) -> Unit,
    onWidgetGoalChange: (String) -> Unit,
    numberColorName: String,
    onNumberColorChange: (String) -> Unit,
    homeIncomeColorName: String,
    onHomeIncomeColorChange: (String) -> Unit,
    homeExpenseColorName: String,
    onHomeExpenseColorChange: (String) -> Unit,
    quickAmounts: List<Int>,
    onSaveQuickAmounts: (List<Int>) -> Unit,
    accentName: String,
    onAccentChange: (String) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    themeMode: String,
    onThemeChange: (String) -> Unit,
    backgroundName: String,
    onBackgroundChange: (String) -> Unit,
    boxColorName: String,
    onBoxColorChange: (String) -> Unit,
    boxOpacity: Int,
    onBoxOpacityChange: (Int) -> Unit,
    backgroundImageUri: String?,
    onBackgroundImageChange: (String?) -> Unit,
    pinEnabled: Boolean,
    onSetPin: (String?) -> Unit
) {
    val context = LocalContext.current
    var paletteTarget by remember { mutableStateOf<String?>(null) }
    var settingsSection by remember { mutableStateOf("Visual") }
    var widgetGoalMenuExpanded by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showQuickAmountDialog by remember { mutableStateOf(false) }
    var pinValue by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }
    val palette = listOf(
        0xFF202124,0xFF42474B,0xFF62696E,0xFF858B8F,0xFFB8BEC1,0xFFFFFFFF,
        0xFFE7BFC0,0xFFD99A9D,0xFFC77E84,0xFFEBC9B8,0xFFDFB69E,0xFFCFA48A,
        0xFFF0E0B8,0xFFE4D39A,0xFFC7C99A,0xFFB7C7A8,0xFF91AD94,0xFF789A83,
        0xFFB5D0C9,0xFF91B9B0,0xFFA9D0D4,0xFFB7CEDF,0xFF9FBBD2,0xFF829FB9,
        0xFFB9B2D2,0xFFAAA0C4,0xFFC6B4D6,0xFFD5B6CC,0xFFE8C9D9,0xFFCAA5B7,
        0xFFD4C3B5,0xFFBCA99C,0xFFF0C7CE,0xFFA8B8BF,0xFF9CAEB4,0xFFCFD8DC
    ).map { Color(it) }
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val file = java.io.File(context.filesDir, "background_photo")
                val temporary = java.io.File(context.filesDir, "background_photo.tmp")
                val input = context.contentResolver.openInputStream(uri) ?: throw IllegalStateException("Foto indisponível")
                input.use { source -> temporary.outputStream().use { output -> source.copyTo(output) } }
                if (!temporary.exists() || temporary.length() <= 0L) throw IllegalStateException("Foto vazia")
                temporary.copyTo(file, overwrite = true)
                temporary.delete()
                onBackgroundImageChange(file.absolutePath)
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, "Não foi possível usar essa foto.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    Column(modifier.fillMaxSize().padding(18.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Personalizar aplicativo", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFD4AF37))
        Text("Deixe o Meu Financeiro com a sua cara.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Visual", "Tela inicial", "Widgets", "Segurança", "Backup").forEach { section -> FilterChip(selected = settingsSection == section, onClick = { settingsSection = section }, label = { Text(section) }) }
        }
        if (settingsSection == "Backup") FadeCard("card-settings-backup", Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup e restauração", fontWeight = FontWeight.Bold)
                Text("Os arquivos ficam organizados na pasta Meu Financeiro.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Text("O backup inclui lançamentos, metas, histórico, repetições e personalizações. PIN e foto de fundo não são exportados.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onExport) { Text("Salvar backup") }
                    OutlinedButton(onClick = onImport) { Text("Restaurar") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (settingsSection == "Visual") FadeCard("card-settings-visual", Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Aparência", fontWeight = FontWeight.Bold)
                Text("Personalização de cores", fontWeight = FontWeight.SemiBold)
                Text("Personalize as cores dos números, cartões e fundo. A transparência pode ser ajustada individualmente com dois toques rápidos em cada cartão.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                AppearanceColorRow("Cor dos números", "Inclui branco; valores neutros, saldos e percentuais (entradas verdes e despesas vermelhas permanecem)", runCatching { Color(android.graphics.Color.parseColor(numberColorName)) }.getOrDefault(Color.White),
                    { onNumberColorChange("#FFFFFFFF") }, { paletteTarget = "numbers" })
                AppearanceColorRow("Cor principal", "Botões e destaques",
                    when (accentName) { "Preto" -> Color(0xFF202124); "Azul" -> Color(0xFF1976D2); "Branco" -> Color.White; else -> runCatching { Color(android.graphics.Color.parseColor(accentName)) }.getOrDefault(Color(0xFF1976D2)) },
                    { onAccentChange("Preto") }, { paletteTarget = "accent" })
                AppearanceColorRow("Caixas e cartões", "Fundos dos painéis e cartões",
                    if (boxColorName == "Padrão") { if (themeMode == "Claro") Color.White else Color(0xFF242424) } else runCatching { Color(android.graphics.Color.parseColor(boxColorName)) }.getOrDefault(Color(0xFF242424)),
                    { onBoxColorChange("#FF62696E") }, { paletteTarget = "boxes" })
                Text("Transparência dos cartões", fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Todos os cartões", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Text("$boxOpacity%", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Slider(value = boxOpacity.toFloat(), onValueChange = { onBoxOpacityChange(it.toInt()) }, valueRange = 1f..100f)
                Text("Dois toques rápidos em um cartão ajustam somente aquele cartão. O controle acima altera o padrão geral.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                AppearanceColorRow("Fundo do aplicativo", "Cor atrás das telas",
                    if (backgroundName == "Preto") Color.Black else runCatching { Color(android.graphics.Color.parseColor(backgroundName)) }.getOrDefault(Color.Black),
                    { onBackgroundChange("Preto") }, { paletteTarget = "background" })
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Text("Imagem de fundo", fontWeight = FontWeight.SemiBold)
                Text("Use uma foto da sua galeria ou volte para o fundo com cor.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                if (backgroundImageUri != null && java.io.File(backgroundImageUri).exists()) {
                    AsyncImage(model = java.io.File(backgroundImageUri), contentDescription = "Foto de fundo selecionada", modifier = Modifier.fillMaxWidth().height(112.dp).clip(MaterialTheme.shapes.medium), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { galleryPicker.launch("image/*") }, modifier = Modifier.weight(1f)) { Text(if (backgroundImageUri == null) "Escolher foto" else "Trocar foto") }
                    if (backgroundImageUri != null) OutlinedButton(onClick = { onBackgroundImageChange(null) }) { Text("Remover") }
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
        if (settingsSection == "Tela inicial") FadeCard("card-settings-home", Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Cartões da tela inicial", fontWeight = FontWeight.Bold)
                Text("Escolha as cores dos cartões de entradas e despesas. As metas usam a cor escolhida ao editar cada meta.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                AppearanceColorRow("Cartão de entradas", "Cor do cartão Entrada", runCatching { Color(android.graphics.Color.parseColor(homeIncomeColorName)) }.getOrDefault(Color(0xFF596F62)),
                    { onHomeIncomeColorChange("#FF596F62") }, { paletteTarget = "income" })
                AppearanceColorRow("Cartão de despesas", "Cor do cartão Despesa", runCatching { Color(android.graphics.Color.parseColor(homeExpenseColorName)) }.getOrDefault(Color(0xFF765D60)),
                    { onHomeExpenseColorChange("#FF765D60") }, { paletteTarget = "expense" })
            }
        }
        if (settingsSection == "Widgets") FadeCard("card-settings-widgets", Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Widget da tela inicial", fontWeight = FontWeight.Bold)
                Text("Escolha uma única meta e o tipo de informação que aparecerá no widget. A alteração é aplicada automaticamente.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                Text("Tipo de visualização", fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("D" to "Dia", "S" to "Semana", "M" to "Mês", "P" to "Progresso").forEach { (key, label) ->
                        FilterChip(selected = widgetMode == key, onClick = { onWidgetModeChange(key) }, label = { Text(label, fontSize = 11.sp) })
                    }
                }
                Text("Meta exibida", fontWeight = FontWeight.SemiBold)
                val chosenWidgetGoal = goals.firstOrNull { it.id == selectedWidgetGoalId } ?: goals.firstOrNull()
                Box {
                    OutlinedButton(onClick = { widgetGoalMenuExpanded = true }, modifier = Modifier.fillMaxWidth(), enabled = goals.isNotEmpty()) {
                        Text(chosenWidgetGoal?.let { it.emoji + "  " + it.title } ?: "Nenhuma meta criada", modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Icon(Icons.Default.ExpandMore, contentDescription = "Escolher meta")
                    }
                    DropdownMenu(expanded = widgetGoalMenuExpanded, onDismissRequest = { widgetGoalMenuExpanded = false }) {
                        goals.forEach { goal ->
                            DropdownMenuItem(text = { Text(goal.emoji + "  " + goal.title) }, onClick = { onWidgetGoalChange(goal.id); widgetGoalMenuExpanded = false })
                        }
                    }
                }
                Text(when (widgetMode) {
                    "S" -> "Mostra o valor que falta guardar por semana para alcançar o prazo da meta."
                    "M" -> "Mostra o valor que falta guardar por mês para alcançar o prazo da meta."
                    "P" -> "Mostra o percentual concluído e o valor acumulado da meta."
                    else -> "Mostra o valor que falta guardar por dia para alcançar o prazo da meta."
                }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                Text("O widget respeita o bloqueio por PIN e atualiza quando a meta muda.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
        if (settingsSection == "Segurança") FadeCard("card-settings-security", Modifier, MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Segurança", fontWeight = FontWeight.Bold)
                Text(if (pinEnabled) "Bloqueio por PIN ativado." else "Proteja a abertura do aplicativo com um PIN de 1 a 10 números.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pinValue = ""; pinConfirm = ""; pinError = ""; showPinDialog = true }) { Text(if (pinEnabled) "Alterar PIN" else "Criar PIN") }
                    if (pinEnabled) OutlinedButton(onClick = { onSetPin(null) }) { Text("Desativar") }
                }
                Text("O PIN é armazenado como resumo criptográfico; não é salvo em texto.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (settingsSection == "Backup") SettingsRow("Armazenamento e nuvem", "O backup pode ser salvo em uma pasta do aparelho ou em um serviço de nuvem disponível no seletor de pastas, como Google Drive, quando instalado e compatível.")
    }
    if (showQuickAmountDialog) QuickAmountSettingsDialog(quickAmounts, onSaveQuickAmounts, onDismiss = { showQuickAmountDialog = false })
    if (showPinDialog) {
        AlertDialog(onDismissRequest = { showPinDialog = false }, title = { Text(if (pinEnabled) "Alterar PIN" else "Criar PIN") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(pinValue, { pinValue = it.filter(Char::isDigit).take(10) }, label = { Text("Novo PIN (1 a 10 números)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                OutlinedTextField(pinConfirm, { pinConfirm = it.filter(Char::isDigit).take(10) }, label = { Text("Confirmar PIN") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                if (pinError.isNotBlank()) Text(pinError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            } },
            confirmButton = { TextButton(onClick = { if (pinValue.length !in 1..10) pinError = "Use de 1 a 10 números." else if (pinValue != pinConfirm) pinError = "Os PINs não coincidem." else { onSetPin(pinValue); showPinDialog = false } }) { Text("Salvar PIN") } },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancelar") } })
    }
    if (paletteTarget == "accent" || paletteTarget == "background" || paletteTarget == "boxes" || paletteTarget == "numbers" || paletteTarget == "income" || paletteTarget == "expense") {
        val target = paletteTarget!!
        val defaultColor = when (target) {
            "accent" -> when (accentName) {
                "Preto" -> if (themeMode == "Claro") Color(0xFF202124) else Color(0xFFE0E0E0)
                "Branco" -> Color.White
                "Azul" -> Color(0xFF1976D2)
                else -> runCatching { Color(android.graphics.Color.parseColor(accentName)) }.getOrDefault(Color(0xFF1976D2))
            }
            "boxes" -> if (boxColorName == "Padrão") Color(0xFF62696E) else runCatching { Color(android.graphics.Color.parseColor(boxColorName)) }.getOrDefault(Color(0xFF62696E))
            "numbers" -> runCatching { Color(android.graphics.Color.parseColor(numberColorName)) }.getOrDefault(Color.White)
            "income" -> runCatching { Color(android.graphics.Color.parseColor(homeIncomeColorName)) }.getOrDefault(Color(0xFF596F62))
            "expense" -> runCatching { Color(android.graphics.Color.parseColor(homeExpenseColorName)) }.getOrDefault(Color(0xFF765D60))
            else -> if (backgroundName == "Preto") Color.Black else runCatching { Color(android.graphics.Color.parseColor(backgroundName)) }.getOrDefault(Color.Black)
        }
        var selectedColor by remember(target) { mutableStateOf(defaultColor) }
        var opacity by remember(target) { mutableFloatStateOf(defaultColor.alpha * 100f) }
        val title = when (target) { "accent" -> "Cor principal"; "boxes" -> "Caixas e cartões"; "numbers" -> "Cor dos números"; "income" -> "Cartão de entradas"; "expense" -> "Cartão de despesas"; else -> "Fundo do aplicativo" }
        AlertDialog(
            onDismissRequest = { paletteTarget = null },
            title = { Text("Personalizar " + title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Escolha uma cor (incluindo branco)", fontWeight = FontWeight.SemiBold)
                    palette.chunked(6).forEach { line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            line.forEach { swatch ->
                                Box(Modifier.size(34.dp).background(swatch, CircleShape)
                                    .border(if (selectedColor == swatch) 3.dp else 1.dp, if (selectedColor == swatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { selectedColor = swatch.copy(alpha = opacity / 100f) })
                            }
                        }
                    }
                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Opacidade", fontWeight = FontWeight.SemiBold)
                        Text(opacity.toInt().toString() + "%", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0f..100f)
                    Text("Prévia", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Box(Modifier.fillMaxWidth().height(56.dp).background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.medium).border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium).padding(6.dp)) {
                        Box(Modifier.fillMaxSize().background(selectedColor.copy(alpha = opacity / 100f), MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
                            Text("Meu Financeiro", color = if (selectedColor.luminance() < 0.45f) Color.White else Color(0xFF171717), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val hex = String.format(Locale.US, "#%08X", selectedColor.copy(alpha = opacity / 100f).toArgb())
                    when (target) { "accent" -> onAccentChange(hex); "boxes" -> onBoxColorChange(hex); "numbers" -> onNumberColorChange(hex); "income" -> onHomeIncomeColorChange(hex); "expense" -> onHomeExpenseColorChange(hex); else -> onBackgroundChange(hex) }
                    paletteTarget = null
                }) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { paletteTarget = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun PinLockScreen(onUnlock: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Meu Financeiro", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text("Digite seu PIN para continuar", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(10); error = false }, label = { Text("PIN") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        if (error) Text("PIN incorreto. Tente novamente.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Button(onClick = { if (pin.length in 1..10) { onUnlock(pin); error = true; pin = "" } }, enabled = pin.length in 1..10) { Text("Desbloquear") }
    }
}

@Composable
fun SettingsRow(title: String, subtitle: String) {
    FadeCard("settings-row-" + title.hashCode(), Modifier.fillMaxWidth().padding(bottom = 10.dp), MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

@Composable
fun TransactionDialog(existing: Transaction?, suggestedCategories: List<String>, goals: List<Goal>, quickAmounts: List<Int>, onDeleteCategory: (String) -> Unit, onSaveQuickAmounts: (List<Int>) -> Unit, onDismiss: () -> Unit, onMoveGoal: (Goal, Double, Boolean, String) -> Unit, onSave: (String, String, Double, Boolean, String, Long) -> Unit) {
    var category by remember(existing?.id) { mutableStateOf(existing?.category ?: "") }
    var goalMode by remember(existing?.id) { mutableStateOf(false) }
    var selectedGoalId by remember(existing?.id) { mutableStateOf(goals.firstOrNull()?.id) }
    var goalMenuExpanded by remember { mutableStateOf(false) }
    var goalWithdrawal by remember(existing?.id) { mutableStateOf(false) }
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var amount by remember(existing?.id) { mutableStateOf(existing?.amount?.let { moneyInput(it) } ?: "") }
    var income by remember(existing?.id) { mutableStateOf(existing?.income ?: true) }
    var frequency by remember(existing?.id) { mutableStateOf("Nunca") }
    var managingCategories by remember { mutableStateOf(false) }
    var selectedCategories by remember { mutableStateOf(setOf<String>()) }
    var confirmDeleteCategories by remember { mutableStateOf(false) }
    var showQuickAmountEditor by remember { mutableStateOf(false) }
    var transactionDate by remember(existing?.id) { mutableLongStateOf(existing?.date ?: System.currentTimeMillis()) }
    val context = LocalContext.current
    val dateLabel = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(transactionDate))
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Novo lançamento" else "Editar lançamento") },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existing == null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = !goalMode, onClick = { goalMode = false }, label = { Text("Lançamento") })
                        FilterChip(selected = goalMode, onClick = { goalMode = true }, label = { Text("Metas") })
                    }
                }
                if (goalMode && existing == null) {
                    val chosenGoal = goals.firstOrNull { it.id == selectedGoalId }
                    Box {
                        OutlinedButton(onClick = { goalMenuExpanded = true }, modifier = Modifier.fillMaxWidth(), enabled = goals.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(chosenGoal?.let { it.emoji + "  " + it.title } ?: "Escolher meta", modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Icon(Icons.Default.ExpandMore, contentDescription = "Escolher meta")
                            }
                        }
                        DropdownMenu(expanded = goalMenuExpanded, onDismissRequest = { goalMenuExpanded = false }) {
                            goals.forEach { goal -> DropdownMenuItem(text = { Text(goal.emoji + "  " + goal.title) }, onClick = { selectedGoalId = goal.id; goalMenuExpanded = false }) }
                        }
                    }
                    if (goals.isEmpty()) Text("Crie uma meta antes de fazer um lançamento nela.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                } else {
                OutlinedTextField(title, { title = it }, label = { Text("Descrição (opcional)") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Categoria") }, placeholder = { Text("Ex.: Alimentação") }, singleLine = true)
                if (suggestedCategories.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { managingCategories = !managingCategories; selectedCategories = emptySet() }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text(if (managingCategories) "Concluir" else "Gerenciar categorias", maxLines = 1, fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { showQuickAmountEditor = true }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text("Valores rápidos", maxLines = 1, fontSize = 11.sp)
                        }
                    }
                    if (managingCategories) {
                        Text("Marque as categorias que deseja remover das sugestões. Os lançamentos antigos serão mantidos.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        suggestedCategories.forEach { suggestion ->
                            Row(Modifier.fillMaxWidth().clickable {
                                selectedCategories = if (suggestion in selectedCategories) selectedCategories - suggestion else selectedCategories + suggestion
                            }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = suggestion in selectedCategories, onCheckedChange = { checked ->
                                    selectedCategories = if (checked) selectedCategories + suggestion else selectedCategories - suggestion
                                })
                                Text(suggestion, modifier = Modifier.weight(1f))
                            }
                        }
                        Button(onClick = { confirmDeleteCategories = true }, enabled = selectedCategories.isNotEmpty(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                            Text("Remover ${selectedCategories.size} categoria(s)")
                        }
                    } else {
                        val matchingCategories = suggestedCategories.filter { category.isNotBlank() && it.contains(category.trim(), ignoreCase = true) && !it.equals(category.trim(), ignoreCase = true) }.take(5)
                        val shown = if (matchingCategories.isNotEmpty()) matchingCategories else if (category.isBlank()) suggestedCategories.take(4) else emptyList()
                        if (shown.isNotEmpty()) {
                            Text(if (matchingCategories.isNotEmpty()) "Sugestões parecidas" else "Categorias sugeridas", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                shown.forEach { suggestion -> FilterChip(selected = false, onClick = { category = suggestion }, label = { Text(suggestion, maxLines = 1) }) }
                            }
                        }
                    }
                }
                }
                OutlinedTextField(amount, { amount = centsInput(it) }, label = { Text("Valor (R$)") }, placeholder = { Text("0,00") }, singleLine = true, isError = !isMoneyInputValid(amount), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), visualTransformation = MoneyVisualTransformation())
                if (quickAmounts.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        quickAmounts.forEach { extra ->
                            OutlinedButton(onClick = { amount = moneyInput((parseMoney(amount) ?: 0.0) + extra) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp, vertical = 5.dp)) { Text("+R$ $extra", fontSize = 11.sp, maxLines = 1) }
                        }
                    }
                }
                if (!isMoneyInputValid(amount)) Text("Digite somente números.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = if (goalMode) !goalWithdrawal else income, onClick = { if (goalMode) goalWithdrawal = false else income = true }, label = { Text(if (goalMode) "Adicionar" else "Entrada", color = Green) }, modifier = Modifier.weight(1f))
                    FilterChip(selected = if (goalMode) goalWithdrawal else !income, onClick = { if (goalMode) goalWithdrawal = true else income = false }, label = { Text(if (goalMode) "Retirar" else "Saída", color = Red) }, modifier = Modifier.weight(1f))
                }
                if (existing == null && !goalMode) {
                    Text("Repetir lançamento", fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Nunca", "Dia", "Semana", "Mês").forEach { option -> FilterChip(selected = frequency == option, onClick = { frequency = option }, label = { Text(option) }) }
                    }
                    if (frequency != "Nunca") {
                        Text("Primeiro lançamento: $dateLabel", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        OutlinedButton(onClick = {
                            val c = java.util.Calendar.getInstance().apply { timeInMillis = transactionDate }
                            DatePickerDialog(context, { _, y, m, d ->
                                c.set(y,m,d)
                                TimePickerDialog(context, { _, h, min ->
                                    c.set(java.util.Calendar.HOUR_OF_DAY,h); c.set(java.util.Calendar.MINUTE,min); c.set(java.util.Calendar.SECOND,0)
                                    transactionDate = c.timeInMillis
                                }, c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE), true).show()
                            }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show()
                        }, modifier = Modifier.fillMaxWidth()) { Text("Definir data e horário da repetição") }
                    }
                    Text("Nunca mantém o lançamento sem repetição.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        },
        confirmButton = { TextButton(enabled = parseMoney(amount) != null && (goalMode && existing == null && goals.any { it.id == selectedGoalId } || !goalMode && category.isNotBlank()), onClick = {
            val value = parseMoney(amount)
            if (value != null) {
                if (goalMode && existing == null) goals.firstOrNull { it.id == selectedGoalId }?.let { goal -> onMoveGoal(goal, value, goalWithdrawal, title.trim().ifBlank { if (goalWithdrawal) "Retirada" else "Adição" }) }
                else if (category.isNotBlank()) onSave(title.trim(), category.trim(), value, income, frequency, transactionDate)
            }
        }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } })
    if (showQuickAmountEditor) QuickAmountSettingsDialog(quickAmounts, onSaveQuickAmounts, onDismiss = { showQuickAmountEditor = false })
    if (confirmDeleteCategories) {
        AlertDialog(
            onDismissRequest = { confirmDeleteCategories = false },
            title = { Text("Remover categorias?") },
            text = { Text("As categorias selecionadas deixarão de aparecer nas sugestões. Os lançamentos antigos não serão apagados.") },
            confirmButton = { TextButton(onClick = { selectedCategories.forEach(onDeleteCategory); selectedCategories = emptySet(); managingCategories = false; confirmDeleteCategories = false }) { Text("Remover") } },
            dismissButton = { TextButton(onClick = { confirmDeleteCategories = false }) { Text("Cancelar") } }
        )
    }
}


@Composable
fun QuickAmountSettingsDialog(quickAmounts: List<Int>, onSave: (List<Int>) -> Unit, onDismiss: () -> Unit) {
    var valueInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personalizar valores") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Os mesmos valores aparecem em entradas, despesas, adições e retiradas de metas.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                if (quickAmounts.isEmpty()) Text("Nenhum valor personalizado ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                quickAmounts.forEachIndexed { index, value ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("+ R$ $value", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { onSave(quickAmounts.filterIndexed { i, _ -> i != index }); error = "" }) { Text("Apagar", color = Red) }
                    }
                }
                OutlinedTextField(valueInput, { valueInput = it.filter(Char::isDigit).take(7); error = "" }, label = { Text("Novo valor em reais") }, placeholder = { Text("Ex.: 25") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = valueInput.toIntOrNull()
                when {
                    quickAmounts.size >= 4 -> error = "Você pode cadastrar no máximo 4 valores."
                    value == null || value <= 0 -> error = "Digite um valor inteiro maior que zero."
                    value in quickAmounts -> error = "Esse valor já está cadastrado."
                    else -> { onSave(quickAmounts + value); valueInput = ""; error = "" }
                }
            }) { Text("Adicionar valor") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )
}


@Composable
fun GoalDialog(existing: Goal?, existingGroups: List<String>, onDismiss: () -> Unit, onSave: (String, Double, String, Long, String, Long) -> Unit) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var target by remember(existing?.id) { mutableStateOf(existing?.target?.let { moneyInput(it) } ?: "") }
    var emoji by remember(existing?.id) { mutableStateOf(existing?.emoji ?: "🎯") }
    var deadline by remember(existing?.id) { mutableLongStateOf(existing?.deadline ?: 0L) }
    var selectedColor by remember(existing?.id) { mutableLongStateOf(existing?.color ?: 0xFF62696E) }
    val context = LocalContext.current
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Nova meta" else "Editar meta") },
        text = { Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title,{title=it},label={Text("Nome")},singleLine=true)
            OutlinedTextField(target,{target=centsInput(it)},label={Text("Valor (R$)")},placeholder={Text("0,00")},singleLine=true,isError=!isMoneyInputValid(target),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),visualTransformation=MoneyVisualTransformation())
            Text("Cor da meta", fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                listOf(0xFFE7BFC0,0xFFEBC9B8,0xFFF0E0B8,0xFFB7C7A8,0xFFB5D0C9,0xFFB7CEDF,0xFFC6B4D6,0xFFD5B6CC,0xFFD4C3B5,0xFFA8B8BF).forEach { colorValue ->
                    Surface(shape = CircleShape, color = Color(colorValue), modifier = Modifier.size(30.dp).clickable { selectedColor = colorValue }) {
                        if (selectedColor == colorValue) Icon(Icons.Default.CheckCircle, contentDescription = "Cor selecionada", tint = Color.White, modifier = Modifier.padding(5.dp))
                    }
                }
            }
            Text("Ícone", fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(emoji, { emoji = it.take(8) }, label = { Text("Ícone personalizado") }, singleLine = true, modifier = Modifier.weight(1f))
                FilledTonalIconButton(onClick = { emoji = "" }, enabled = emoji.isNotEmpty()) { Icon(Icons.Default.Add, contentDescription = "Adicionar ícone pelo teclado") }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("🎯", "💰", "🏠", "🚗", "🏍️", "✈️", "🎓", "💻", "📱", "🎮", "❤️", "🛍️", "📚", "🧳").forEach { option ->
                    FilterChip(selected = emoji == option, onClick = { emoji = option }, label = { Text(option) })
                }
            }
            if (!isMoneyInputValid(target)) Text("Digite somente números.",color=MaterialTheme.colorScheme.error,fontSize=12.sp)
            if (existing == null) {
                Text("Definir meta", fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = {
                    val c = java.util.Calendar.getInstance().apply { if (deadline > 0L) timeInMillis = deadline }
                    DatePickerDialog(context, { _, y, m, d -> deadline = java.util.Calendar.getInstance().apply { set(y,m,d,23,59,59); set(java.util.Calendar.MILLISECOND,0) }.timeInMillis }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.fillMaxWidth()) { Text(if (deadline > 0L) SimpleDateFormat("dd/MM/yyyy", Locale("pt","BR")).format(Date(deadline)) else "Definir prazo") }
                if (deadline > 0L) TextButton(onClick = { deadline = 0L }) { Text("Remover prazo") }
            }
        } },
        confirmButton={ TextButton(enabled = title.isNotBlank() && emoji.isNotBlank() && parseMoney(target) != null, onClick={ val value=parseMoney(target); if(title.isNotBlank() && emoji.isNotBlank() && value!=null) onSave(title.trim(),value,emoji.trim(),deadline,existing?.group.orEmpty(), selectedColor) }) { Text(if(existing==null) "Criar meta" else "Salvar") } },
        dismissButton={ TextButton(onClick=onDismiss) { Text("Cancelar") } })
}

