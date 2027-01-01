package com.example.financetracker

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.text.NumberFormat
import java.util.Locale

enum class EntryKind(val label: String) { INCOME("Доход"), EXPENSE("Расход") }

data class Entry(
    val id: Long = 0,
    val date: LocalDate,
    val kind: EntryKind,
    val cents: Long,
    val category: String,
    val account: String,
    val note: String = ""
) {
    init {
        require(cents in 1..MAX_CENTS)
        require(category.isNotBlank() && category.length <= 80)
        require(account.isNotBlank() && account.length <= 80)
        require(note.length <= 500)
    }
    val signedCents: Long get() = if (kind == EntryKind.INCOME) cents else -cents
}

const val MAX_CENTS = 100_000_000_000L
val accounts = listOf("Наличные", "Карта", "Счёт")
val incomeCategories = listOf("Зарплата", "Подработка", "Бизнес", "Подарок", "Возврат", "Другое")
val expenseCategories = listOf("Продукты", "Дом", "Транспорт", "Связь", "Здоровье", "Дети", "Образование", "Развлечения", "Кредиты", "Одежда", "Бизнес", "Другое")
fun categoriesFor(kind: EntryKind) = if (kind == EntryKind.INCOME) incomeCategories else expenseCategories

fun parseAmount(input: String): Long? {
    val value = input.trim().replace(" ", "").replace("\u00a0", "").replace("\u202f", "").replace(',', '.')
    if (!value.matches(Regex("[0-9]{1,10}(\\.[0-9]{1,2})?"))) return null
    return runCatching { BigDecimal(value).movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact() }
        .getOrNull()?.takeIf { it in 1..MAX_CENTS }
}
fun money(cents: Long): String = NumberFormat.getCurrencyInstance(Locale("ru", "RU")).apply {
    currency = java.util.Currency.getInstance("RUB")
}.format(BigDecimal.valueOf(cents, 2))

fun amountInput(cents: Long) = BigDecimal.valueOf(cents, 2).stripTrailingZeros().toPlainString()

data class Totals(val income: Long, val expense: Long) {
    val balance: Long get() = income - expense
}
fun totals(entries: List<Entry>) = Totals(
    entries.filter { it.kind == EntryKind.INCOME }.sumOf { it.cents },
    entries.filter { it.kind == EntryKind.EXPENSE }.sumOf { it.cents }
)
fun entriesForMonth(entries: List<Entry>, month: YearMonth) = entries.filter { YearMonth.from(it.date) == month }
fun expensesByCategory(entries: List<Entry>) = entries.filter { it.kind == EntryKind.EXPENSE }
    .groupBy { it.category }.mapValues { (_, items) -> items.sumOf { it.cents } }.toList().sortedByDescending { it.second }

private fun csvCell(value: String): String {
    val escaped = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'" + value else value
    return "\"" + escaped.replace("\"", "\"\"") + "\""
}
fun exportCsv(entries: List<Entry>): String = buildString {
    appendLine("\uFEFFДата;Тип;Сумма (руб.);Категория;Счёт;Комментарий")
    entries.sortedBy { it.date }.forEach { e ->
        appendLine(listOf(e.date.toString(), e.kind.label, amountInput(e.cents).replace('.', ','), e.category, e.account, e.note)
            .joinToString(";") { csvCell(it) })
    }
}
