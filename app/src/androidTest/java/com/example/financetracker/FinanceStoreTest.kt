package com.example.financetracker

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FinanceStoreTest {
    private fun sample() = Entry(date = LocalDate.of(2027,1,1), kind = EntryKind.EXPENSE,
        cents = 12345, category = "Продукты", account = "Карта", note = "Тест")
    @Test fun backupRoundTrip() {
        val e = sample()
        assertEquals(listOf(e), readBackup(backupJson(listOf(e))))
    }
    @Test fun invalidBackupRejected() {
        assertTrue(runCatching { readBackup("{\"version\":1}") }.isFailure)
    }
    @Test fun crudAndRestorePersist() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "qa-" + UUID.randomUUID() + ".db"
        try {
            FinanceStore(context, name).use { store ->
                store.save(sample())
                val saved = store.all().single()
                assertTrue(saved.id > 0)
                store.save(saved.copy(cents = 54321))
            }
            FinanceStore(context, name).use { store ->
                val saved = store.all().single()
                assertEquals(54321L, saved.cents)
                store.delete(saved.id)
                assertTrue(store.all().isEmpty())
                store.replaceAll(listOf(sample()))
                assertEquals(sample(), store.all().single().copy(id = 0))
            }
        } finally { context.deleteDatabase(name) }
    }
}
