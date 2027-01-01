package com.example.financetracker

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

class FinanceStore(context: Context, databaseName: String = "finance.db") : SQLiteOpenHelper(context.applicationContext, databaseName, null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE entries (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            date TEXT NOT NULL,
            kind TEXT NOT NULL CHECK(kind IN ('INCOME','EXPENSE')),
            cents INTEGER NOT NULL CHECK(cents > 0),
            category TEXT NOT NULL,
            account TEXT NOT NULL,
            note TEXT NOT NULL
            )""")
        db.execSQL("CREATE INDEX entry_date ON entries(date)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Migration required: $oldVersion -> $newVersion")
    }
    private fun values(e: Entry) = ContentValues().apply {
        put("date", e.date.toString())
        put("kind", e.kind.name)
        put("cents", e.cents)
        put("category", e.category)
        put("account", e.account)
        put("note", e.note)
    }
    fun all(): List<Entry> = readableDatabase.query("entries", null, null, null, null, null, "date DESC, id DESC").use { c ->
        buildList {
            while (c.moveToNext()) add(Entry(c.getLong(0), LocalDate.parse(c.getString(1)),
                EntryKind.valueOf(c.getString(2)), c.getLong(3), c.getString(4), c.getString(5), c.getString(6)))
        }
    }
    fun save(e: Entry) {
        if (e.id == 0L) writableDatabase.insertOrThrow("entries", null, values(e))
        else check(writableDatabase.update("entries", values(e), "id=?", arrayOf(e.id.toString())) == 1)
    }
    fun delete(id: Long) {
        check(writableDatabase.delete("entries", "id=?", arrayOf(id.toString())) == 1)
    }
    fun replaceAll(entries: List<Entry>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("entries", null, null)
            entries.forEach { db.insertOrThrow("entries", null, values(it)) }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
}

fun backupJson(entries: List<Entry>): String = JSONObject().apply {
    put("format", "finance-tracker-backup")
    put("version", 1)
    put("entries", JSONArray().apply {
        entries.forEach { e -> put(JSONObject().apply {
            put("date", e.date.toString()); put("kind", e.kind.name)
            put("cents", e.cents); put("category", e.category)
            put("account", e.account); put("note", e.note)
        }) }
    })
}.toString(2)

fun readBackup(text: String): List<Entry> {
    require(text.length <= 10_000_000) { "Файл слишком большой" }
    val root = JSONObject(text)
    require(root.getString("format") == "finance-tracker-backup" && root.getInt("version") == 1)
    val list = root.getJSONArray("entries")
    require(list.length() <= 50_000)
    return (0 until list.length()).map { i ->
        val row = list.getJSONObject(i)
        val cents = row.get("cents")
        require(cents is Int || cents is Long)
        val date = LocalDate.parse(row.getString("date"))
        require(date.year in 1900..2200)
        Entry(date = date, kind = EntryKind.valueOf(row.getString("kind")),
            cents = (cents as Number).toLong(), category = row.getString("category"),
            account = row.getString("account"), note = row.getString("note"))
    }
}
