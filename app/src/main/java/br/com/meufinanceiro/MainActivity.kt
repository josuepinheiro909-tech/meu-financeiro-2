package br.com.meufinanceiro

import android.os.Bundle
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

private val Bg = Color(0xFF101114)
private val SurfaceDark = Color(0xFF1B1D22)
private val Accent = Color(0xFF8B80F9)
private val Green = Color(0xFF65D6A1)
private val Red = Color(0xFFFF7777)

data class Transaction(val title: String, val category: String, val amount: Double, val income: Boolean)

private val Context.financeDataStore by preferencesDataStore(name = "meu_financeiro")
private val TRANSACTIONS_KEY = stringPreferencesKey("transactions")

private fun encodeTransactions(items: List<Transaction>): String {
    val array = JSONArray()
    items.forEach { item ->
        array.put(JSONObject().apply {
            put("title", item.title)
            put("category", item.category)
            put("amount", item.amount)
            put("income", item.income)
        })
    }
    return array.toString()
}

private fun decodeTransactions(raw: String?): List<Transaction> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            Transaction(
                title = item.optString("title"),
                category = item.optString("category", "Geral"),
                amount = item.optDouble("amount"),
                income = item.optBoolean("income")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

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
    val preferences by context.financeDataStore.data.collectAsState(initial = emptyPreferences())
    val transactions = remember(preferences[TRANSACTIONS_KEY]) {
        decodeTransactions(preferences[TRANSACTIONS_KEY])
    }
    val balance = transactions.sumOf { if (it.income) it.amount else -it.amount }
    var showAdd by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val money = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = Bg,
            surface = SurfaceDark,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Bg,
            floatingActionButton = {
                FloatingActionButton(onClick = { showAdd = true }, containerColor = Accent) {
                    Icon(Icons.Default.Add, contentDescription = "Adicionar")
                }
            },
            bottomBar = {
                NavigationBar(containerColor = SurfaceDark) {
                    NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, null) }, label = { Text("Início") })
                    NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.PieChart, null) }, label = { Text("Relatórios") })
                    NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Ajustes") })
                }
            }
        ) { padding ->
            when (selectedTab) {
                0 -> HomeScreen(balance, transactions, money, Modifier.padding(padding))
                1 -> ReportsScreen(transactions, money, Modifier.padding(padding))
                else -> SettingsScreen(Modifier.padding(padding))
            }
        }

        if (showAdd) {
            AddTransactionDialog(
                onDismiss = { showAdd = false },
                onSave = { title, category, amount, income ->
                    val item = Transaction(title, category, amount, income)
                    val updated = listOf(item) + transactions
                    scope.launch {
                        context.financeDataStore.edit { prefs ->
                            prefs[TRANSACTIONS_KEY] = encodeTransactions(updated)
                        }
                    }
                    showAdd = false
                }
            )
        }
    }
}

@Composable
fun HomeScreen(balance: Double, transactions: List<Transaction>, money: NumberFormat, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("MEU FINANCEIRO", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Text("Saldo disponível", color = Color.LightGray, fontSize = 14.sp)
        Text(money.format(balance), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Visão geral", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Registre entradas e despesas para acompanhar seu dinheiro.", color = Color.LightGray, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Lançamentos recentes", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        if (transactions.isEmpty()) {
            Text("Nenhum lançamento ainda. Toque no botão + para começar.", color = Color.Gray)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(transactions) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.SemiBold)
                                Text(item.category, color = Color.Gray, fontSize = 12.sp)
                            }
                            Text((if (item.income) "+" else "-") + money.format(item.amount),
                                color = if (item.income) Green else Red, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportsScreen(transactions: List<Transaction>, money: NumberFormat, modifier: Modifier = Modifier) {
    val income = transactions.filter { it.income }.sumOf { it.amount }
    val expenses = transactions.filter { !it.income }.sumOf { it.amount }
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("Relatórios", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        SummaryCard("Total de entradas", money.format(income), Green)
        SummaryCard("Total de despesas", money.format(expenses), Red)
        SummaryCard("Lançamentos", transactions.size.toString(), Accent)
    }
}

@Composable
fun SummaryCard(title: String, value: String, color: Color) {
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp), colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
        Column(Modifier.padding(18.dp)) {
            Text(title, color = Color.LightGray)
            Text(value, color = color, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("Ajustes", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        SettingsRow(Icons.Default.Lock, "Segurança", "PIN e biometria serão configurados nesta etapa.")
        SettingsRow(Icons.Default.Settings, "Aparência", "Tema escuro ativo.")
        SettingsRow(Icons.Default.PieChart, "Backup", "Opções de backup serão adicionadas.")
    }
}

@Composable
fun SettingsRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Accent)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Color.Gray, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun AddTransactionDialog(onDismiss: () -> Unit, onSave: (String, String, Double, Boolean) -> Unit) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Geral") }
    var amount by remember { mutableStateOf("") }
    var income by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo lançamento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Descrição") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Categoria") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Valor (R$)") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = !income, onClick = { income = false }, label = { Text("Despesa") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = income, onClick = { income = true }, label = { Text("Entrada") })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = amount.replace(",", ".").toDoubleOrNull()
                if (title.isNotBlank() && value != null && value > 0) onSave(title.trim(), category.trim().ifBlank { "Geral" }, value, income)
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
