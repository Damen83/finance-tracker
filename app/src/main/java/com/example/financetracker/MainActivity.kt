package com.example.financetracker

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.financetracker.ui.theme.FinanceTrackerTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val incomeColor = Color(0xFF21835F)
private val expenseColor = Color(0xFFCE4E58)
private val ru = Locale("ru", "RU")
private val dateFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", ru)
private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", ru)

class MainActivity : ComponentActivity() {
    private lateinit var store: FinanceStore
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = FinanceStore(this)
        setContent {
            FinanceTrackerTheme(dynamicColor = false) { FinanceApp(store) }
        }
    }
    override fun onDestroy() {
        if (::store.isInitialized) store.close()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceApp(store: FinanceStore) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf(emptyList<Entry>()) }
    var loaded by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    fun message(text: String) { scope.launch { snackbar.showSnackbar(text) } }
    fun refresh() {
        runCatching { store.all() }.onSuccess { entries = it; loaded = true; loadError = false }
            .onFailure { loaded = false; loadError = true; message("Не удалось прочитать базу данных") }
    }
    LaunchedEffect(Unit) { refresh() }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var dayKey by rememberSaveable { mutableStateOf<String?>(null) }
    val month = YearMonth.parse(monthKey)
    val day = dayKey?.let { LocalDate.parse(it) }
    val monthEntries = remember(entries, month) { entriesForMonth(entries, month) }
    val shown = if (day == null) monthEntries else monthEntries.filter { it.date == day }
    var editor by remember { mutableStateOf<Entry?>(null) }
    var adding by remember { mutableStateOf(false) }
    var newKind by remember { mutableStateOf(EntryKind.EXPENSE) }
    var deleting by remember { mutableStateOf<Entry?>(null) }
    var restore by remember { mutableStateOf<List<Entry>?>(null) }

    fun add(kind: EntryKind = EntryKind.EXPENSE) { if (loaded) { newKind = kind; adding = true; editor = null } }
    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(exportCsv(entries)) }
                ?: error("No stream")
        }.onSuccess { message("CSV сохранён") }.onFailure { message("Не удалось сохранить CSV") }
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(backupJson(entries)) }
                ?: error("No stream")
        }.onSuccess { message("Резервная копия сохранена") }.onFailure { message("Не удалось сохранить копию") }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(8192)
                while (true) {
                    val n = reader.read(buffer)
                    if (n < 0) break
                    require(result.length + n <= 10_000_000)
                    result.append(buffer, 0, n)
                }
                result.toString()
            } ?: error("No stream")
            readBackup(content)
        }.onSuccess { restore = it }.onFailure { message("Неверный или повреждённый файл копии") }
    }

    Scaffold(
        topBar = { TopAppBar(
            title = { Column { Text("Finance Tracker", fontWeight = FontWeight.Bold); Text("Личные финансы", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        ) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { NavigationBar {
            listOf("Обзор", "Календарь", "Данные").forEachIndexed { i, label ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = {
                    Text(listOf("◈", "▦", "≡")[i], style = MaterialTheme.typography.titleLarge)
                }, label = { Text(label) })
            }
        } },
        floatingActionButton = {
            if (tab != 2 && loaded) FloatingActionButton(onClick = { add() }) {
                Text("+", style = MaterialTheme.typography.headlineMedium)
            }
        }
    ) { padding ->
        if (!loaded) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                if (loadError) Button(onClick = { refresh() }) { Text("Повторить загрузку") }
                else CircularProgressIndicator()
            }
        } else LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tab != 2) {
                item {
                    MonthControl(month, onPrevious = {
                        monthKey = month.minusMonths(1).toString(); dayKey = null
                    }, onNext = { monthKey = month.plusMonths(1).toString(); dayKey = null },
                        onToday = { monthKey = YearMonth.now().toString(); dayKey = null })
                }
            }
            when (tab) {
                0 -> {
                    item { SummaryCard(totals(monthEntries), totals(entries).balance) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { add(EntryKind.INCOME) }, modifier = Modifier.weight(1f)) { Text("+ Доход") }
                            OutlinedButton(onClick = { add(EntryKind.EXPENSE) }, modifier = Modifier.weight(1f)) { Text("+ Расход") }
                        }
                    }
                    item { ExpenseBreakdown(monthEntries) }
                    item { AccountBalances(entries) }
                    item { Text("Операции за месяц", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
                    if (monthEntries.isEmpty()) item { EmptyState("Пока нет операций за этот месяц") }
                    items(monthEntries, key = { it.id }) { e -> EntryRow(e, onEdit = { editor = e }, onDelete = { deleting = e }) }
                }
                1 -> {
                    item { CalendarCard(month, day, monthEntries) { date -> dayKey = if (day == date) null else date.toString() } }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(day?.format(dateFormat) ?: "Весь месяц", style = MaterialTheme.typography.titleLarge)
                            if (day != null) TextButton(onClick = { dayKey = null }) { Text("Весь месяц") }
                        }
                    }
                    item { SummaryCard(totals(shown), null) }
                    if (shown.isEmpty()) item { EmptyState("Нет операций за выбранный период") }
                    items(shown, key = { it.id }) { e -> EntryRow(e, onEdit = { editor = e }, onDelete = { deleting = e }) }
                }
                else -> {
                    item { Text("Данные и резервные копии", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                    item { Text("Все операции хранятся только на этом устройстве. Приложение не подключается к банкам и не требует интернета.") }
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Операций: " + entries.size)
                                Button(onClick = { backupLauncher.launch("finance-backup-" + LocalDate.now() + ".json") }, modifier = Modifier.fillMaxWidth()) { Text("Сохранить резервную копию") }
                                OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) { Text("Восстановить из файла") }
                                OutlinedButton(onClick = { exportCsvLauncher.launch("finance-" + LocalDate.now() + ".csv") }, modifier = Modifier.fillMaxWidth()) { Text("Экспорт для Excel (CSV)") }
                                Text("Файлы содержат финансовые данные без шифрования. Храни их в защищённом месте.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    item { Text("Finance Tracker • 0.1 MVP", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
    if (adding || editor != null) {
        val initial = editor
        EntryDialog(initial, newKind, if (tab == 1 && day != null) day else if (month == YearMonth.now()) LocalDate.now() else month.atDay(1),
            onDismiss = { adding = false; editor = null },
            onSave = { e ->
                runCatching { store.save(e) }.onSuccess {
                    adding = false; editor = null; monthKey = YearMonth.from(e.date).toString()
                    if (tab == 1 && dayKey != null) dayKey = e.date.toString()
                    refresh(); message(if (e.id == 0L) "Операция добавлена" else "Операция изменена")
                }.onFailure { message("Не удалось сохранить операцию") }
            })
    }
    deleting?.let { e ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Удалить операцию?") },
            text = { Text(e.category + " · " + money(e.cents) + "\nЭто действие нельзя отменить.") },
            confirmButton = { TextButton(onClick = {
                runCatching { store.delete(e.id) }.onSuccess { deleting = null; refresh(); message("Операция удалена") }
                    .onFailure { message("Не удалось удалить операцию") }
            }) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Отмена") } })
    }
    restore?.let { verified ->
        AlertDialog(onDismissRequest = { restore = null }, title = { Text("Восстановить данные?") },
            text = { Text("Текущие " + entries.size + " операций будут заменены " + verified.size + " операциями из файла. Сначала сохрани копию текущих данных.") },
            confirmButton = { TextButton(onClick = {
                runCatching { store.replaceAll(verified) }.onSuccess { restore = null; refresh(); message("Данные восстановлены") }
                    .onFailure { message("Не удалось восстановить данные") }
            }) { Text("Заменить", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { restore = null }) { Text("Отмена") } })
    }
}
