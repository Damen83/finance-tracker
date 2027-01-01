package com.example.financetracker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.financetracker.ui.theme.FinanceTrackerTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FinanceUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun addIncomeAndOpenCalendar() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "qa-" + UUID.randomUUID() + ".db"
        val store = FinanceStore(context, name)
        try {
            compose.setContent { FinanceTrackerTheme { FinanceApp(store) } }
            compose.onNodeWithText("+ Доход").performClick()
            compose.onNodeWithTag("entry-amount").performTextInput("1000,25")
            compose.onNodeWithText("Сохранить").performClick()
            compose.waitUntil(5000) { store.all().size == 1 }
            assertEquals(100025L, store.all().single().cents)
            assertEquals(EntryKind.INCOME, store.all().single().kind)
            compose.onNodeWithText("Календарь").performClick()
            compose.onNodeWithText("Весь месяц").assertIsDisplayed()
        } finally { store.close(); context.deleteDatabase(name) }
    }
}
