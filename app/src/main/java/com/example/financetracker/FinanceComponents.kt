package com.example.financetracker

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val green = Color(0xFF21835F)
private val red = Color(0xFFCE4E58)
private val ru = Locale("ru", "RU")
private val monthFmt = DateTimeFormatter.ofPattern("LLLL yyyy", ru)
private val dayFmt = DateTimeFormatter.ofPattern("d MMM yyyy", ru)

@Composable
fun MonthControl(month: YearMonth, onPrevious: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = onPrevious, modifier = Modifier.semantics { contentDescription = "Предыдущий месяц" }) { Text("‹") }
            Text(month.format(monthFmt).replaceFirstChar { it.titlecase(ru) }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = onNext, modifier = Modifier.semantics { contentDescription = "Следующий месяц" }) { Text("›") }
        }
        if (month != YearMonth.now()) TextButton(onClick = onToday, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Текущий месяц") }
    }
}
@Composable
fun SummaryCard(summary: Totals, overall: Long?) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Баланс периода", style = MaterialTheme.typography.labelLarge)
            Text(money(summary.balance), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { Text("Доходы", color = MaterialTheme.colorScheme.onPrimaryContainer); Text(money(summary.income), fontWeight = FontWeight.Bold) }
                Column(Modifier.weight(1f)) { Text("Расходы", color = MaterialTheme.colorScheme.onPrimaryContainer); Text(money(summary.expense), fontWeight = FontWeight.Bold) }
            }
            if (overall != null) { HorizontalDivider(); Text("Общий баланс: " + money(overall), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
fun ExpenseBreakdown(entries: List<Entry>) {
    val groups = expensesByCategory(entries)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Расходы по категориям", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (groups.isEmpty()) Text("Добавь расход, чтобы увидеть статистику.", style = MaterialTheme.typography.bodySmall)
            else {
                val total = groups.sumOf { it.second }
                groups.forEach { (name, amount) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text(money(amount)) }
                    LinearProgressIndicator(progress = { (amount.toDouble() / total).toFloat() }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
@Composable
fun AccountBalances(entries: List<Entry>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Счета · за всё время", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            (accounts + entries.map { it.account }).distinct().forEach { name ->
                val balance = entries.filter { it.account == name }.sumOf { it.signedCents }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(name, Modifier.weight(1f)); Text(money(balance), fontWeight = FontWeight.SemiBold) }
            }
            Text("Начальный остаток можно внести доходом на нужный счёт.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable
fun CalendarCard(month: YearMonth, selected: LocalDate?, entries: List<Entry>, onDay: (LocalDate) -> Unit) {
    val days = remember(entries) { entries.groupBy { it.date } }
    val offset = month.atDay(1).dayOfWeek.value - 1
    val rows = (offset + month.lengthOfMonth() + 6) / 7
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth()) {
                listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach { label -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.labelMedium) } }
            }
            repeat(rows) { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(7) { index ->
                        val n = week * 7 + index - offset + 1
                        if (n !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f).height(49.dp))
                        else {
                            val date = month.atDay(n)
                            val dayEntries = days[date].orEmpty()
                            val isSelected = date == selected
                            val hasIncome = dayEntries.any { it.kind == EntryKind.INCOME }
                            val hasExpense = dayEntries.any { it.kind == EntryKind.EXPENSE }
                            val bg = when { isSelected -> MaterialTheme.colorScheme.primaryContainer; date == LocalDate.now() -> MaterialTheme.colorScheme.surfaceVariant; else -> Color.Transparent }
                            Column(Modifier.weight(1f).height(49.dp).background(bg, RoundedCornerShape(10.dp)).clickable { onDay(date) }
                                .semantics { contentDescription = date.format(dayFmt) + ", операций: " + dayEntries.size },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(n.toString(), fontWeight = if (isSelected || date == LocalDate.now()) FontWeight.Bold else FontWeight.Normal)
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    if (hasIncome) Box(Modifier.size(6.dp).background(green, CircleShape))
                                    if (hasExpense) Box(Modifier.size(6.dp).background(red, CircleShape))
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(8.dp).background(green, CircleShape)); Spacer(Modifier.width(4.dp)); Text("Доход", style = MaterialTheme.typography.labelSmall) }
                Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(8.dp).background(red, CircleShape)); Spacer(Modifier.width(4.dp)); Text("Расход", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}
@Composable
fun EmptyState(text: String) {
    Card(Modifier.fillMaxWidth()) { Text(text, Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
fun EntryRow(entry: Entry, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onEdit)) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.category, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(entry.date.format(dayFmt) + " · " + entry.account, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (entry.note.isNotBlank()) Text(entry.note, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                }
                Text((if (entry.kind == EntryKind.INCOME) "+" else "−") + money(entry.cents),
                    color = if (entry.kind == EntryKind.INCOME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Text("Изменить") }
                TextButton(onClick = onDelete) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun ChoiceField(label: String, options: List<String>, current: String, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(current + " ▾") }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.distinct().forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onChange(option); expanded = false }) }
            }
        }
    }
}

@Composable
fun EntryDialog(initial: Entry?, initialKind: EntryKind, initialDate: LocalDate, onDismiss: () -> Unit, onSave: (Entry) -> Unit) {
    val context = LocalContext.current
    var kind by rememberSaveable { mutableStateOf(initial?.kind ?: initialKind) }
    var dateKey by rememberSaveable { mutableStateOf((initial?.date ?: initialDate).toString()) }
    var amount by rememberSaveable { mutableStateOf(initial?.let { amountInput(it.cents) } ?: "") }
    var category by rememberSaveable { mutableStateOf(initial?.category ?: categoriesFor(kind).first()) }
    var account by rememberSaveable { mutableStateOf(initial?.account ?: accounts.first()) }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    val cents = parseAmount(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новая операция" else "Редактирование") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EntryKind.entries.forEach { item ->
                        FilterChip(selected = kind == item, onClick = {
                            if (kind != item) { kind = item; category = categoriesFor(item).first() }
                        }, label = { Text(item.label) }, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(value = amount, onValueChange = { if (it.length <= 20) amount = it }, label = { Text("Сумма, ₽") },
                    singleLine = true, isError = amount.isNotBlank() && cents == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("entry-amount"), supportingText = { if (amount.isNotBlank() && cents == null) Text("Введите положительную сумму, до 2 знаков после запятой") })
                val date = LocalDate.parse(dateKey)
                OutlinedButton(onClick = {
                    DatePickerDialog(context, { _, year, month, day -> dateKey = LocalDate.of(year, month + 1, day).toString() },
                        date.year, date.monthValue - 1, date.dayOfMonth).apply {
                        datePicker.minDate = java.util.GregorianCalendar(1900, 0, 1).timeInMillis
                        datePicker.maxDate = java.util.GregorianCalendar(2200, 11, 31).timeInMillis
                    }.show()
                }, modifier = Modifier.fillMaxWidth()) { Text("Дата: " + date.format(dayFmt)) }
                ChoiceField("Категория", categoriesFor(kind) + category, category) { category = it }
                ChoiceField("Счёт", accounts + account, account) { account = it }
                OutlinedTextField(value = note, onValueChange = { if (it.length <= 500) note = it }, label = { Text("Комментарий") },
                    maxLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(enabled = cents != null, onClick = {
            cents?.let { onSave(Entry(initial?.id ?: 0, LocalDate.parse(dateKey), kind, it, category, account, note.trim())) }
        }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
