package com.example.financetracker

import com.example.financetracker.core.export.buildMonthlyReportCsv
import com.example.financetracker.core.export.escapeCsvCell
import com.example.financetracker.core.util.Formatters
import com.example.financetracker.data.local.entity.BudgetRolloverEntity
import com.example.financetracker.data.local.entity.CategoryBudgetEntity
import com.example.financetracker.data.local.entity.CategoryEntity
import com.example.financetracker.data.local.entity.MonthlyBudgetEntity
import com.example.financetracker.data.local.entity.TransactionEntity
import com.example.financetracker.presentation.report.buildMonthlyReportData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MonthlyReportTest {

    @Test
    fun testShiftMonthAcrossYearBoundaries() {
        assertEquals("2025-12", Formatters.shiftMonth("2026-01", -1))
        assertEquals("2027-01", Formatters.shiftMonth("2026-12", 1))
        assertEquals("2026-10", Formatters.shiftMonth("2026-11", -1))
        assertEquals(28, Formatters.daysInMonth("2026-02"))
        assertEquals(29, Formatters.daysInMonth("2024-02"))
        assertEquals(30, Formatters.daysInMonth("2026-11"))
        assertEquals(31, Formatters.daysInMonth("2026-12"))
    }

    @Test
    fun testFormatCompactCurrency() {
        assertEquals("1,2jt", Formatters.formatCompactCurrency(1_200_000.0))
        assertEquals("2jt", Formatters.formatCompactCurrency(2_000_000.0))
        assertEquals("450rb", Formatters.formatCompactCurrency(450_000.0))
        assertEquals("-12,5rb", Formatters.formatCompactCurrency(-12_500.0))
        assertEquals("750", Formatters.formatCompactCurrency(750.0))
    }

    @Test
    fun testBuildMonthlyReportDataAggregationAndEdgeCases() {
        val categories = listOf(
            CategoryEntity(id = "cat-food", userId = 1L, name = "Foods", color = "#10B981"),
            CategoryEntity(id = "cat-trans", userId = 1L, name = "Transports", color = "#1E60F2"),
            CategoryEntity(id = "cat-save", userId = 1L, name = "Dana Darurat", color = "#6366F1")
        )
        val budget = MonthlyBudgetEntity(
            id = "mb-2026-11",
            userId = 1L,
            month = "2026-11",
            totalBudget = 1_000_000.0
        )
        val allocations = listOf(
            CategoryBudgetEntity(id = "cb-1", monthlyBudgetId = budget.id, categoryId = "cat-food", userId = 1L, allocatedAmount = 300_000.0),
            CategoryBudgetEntity(id = "cb-2", monthlyBudgetId = budget.id, categoryId = "cat-trans", userId = 1L, allocatedAmount = 400_000.0),
            CategoryBudgetEntity(id = "cb-3", monthlyBudgetId = budget.id, categoryId = "cat-save", userId = 1L, allocatedAmount = 300_000.0)
        )
        val transactions = listOf(
            // Overbudget on Foods (350k vs 300k)
            TransactionEntity(id = "t1", userId = 1L, categoryId = "cat-food", walletType = "monthly_budget", transactionType = "expense", name = "Makan Siang", amount = 200_000.0, transactionDate = "2026-11-05"),
            TransactionEntity(id = "t2", userId = 1L, categoryId = "cat-food", walletType = "monthly_budget", transactionType = "expense", name = "Kopi & Snack", amount = 150_000.0, transactionDate = "2026-11-05"),
            // Within budget on Transports (100k vs 400k)
            TransactionEntity(id = "t3", userId = 1L, categoryId = "cat-trans", walletType = "monthly_budget", transactionType = "expense", name = "Bensin", amount = 100_000.0, transactionDate = "2026-11-10"),
            // Uncategorized transaction (50k, no budget)
            TransactionEntity(id = "t4", userId = 1L, categoryId = null, walletType = "monthly_budget", transactionType = "expense", name = "Lain-lain", amount = 50_000.0, transactionDate = "2026-11-18"),
            // Extra expenses for Top 5 ordering check
            TransactionEntity(id = "t5", userId = 1L, categoryId = "cat-trans", walletType = "monthly_budget", transactionType = "expense", name = "Servis Motor", amount = 120_000.0, transactionDate = "2026-11-22"),
            TransactionEntity(id = "t6", userId = 1L, categoryId = "cat-trans", walletType = "monthly_budget", transactionType = "expense", name = "Tol", amount = 30_000.0, transactionDate = "2026-11-29"),
            // Should be ignored: cold_wallet & deleted
            TransactionEntity(id = "t7", userId = 1L, categoryId = null, walletType = "cold_wallet", transactionType = "external_inflow", name = "Profit Saham", amount = 500_000.0, transactionDate = "2026-11-15"),
            TransactionEntity(id = "t8", userId = 1L, categoryId = "cat-food", walletType = "monthly_budget", transactionType = "expense", name = "Deleted Tx", amount = 999_000.0, transactionDate = "2026-11-15", isDeleted = true)
        )
        val prevBudget = MonthlyBudgetEntity(id = "mb-2026-10", userId = 1L, month = "2026-10", totalBudget = 1_000_000.0)
        val prevTransactions = listOf(
            TransactionEntity(id = "pt1", userId = 1L, categoryId = "cat-food", walletType = "monthly_budget", transactionType = "expense", name = "Oct Expense", amount = 800_000.0, transactionDate = "2026-10-12")
        )
        val rollover = BudgetRolloverEntity(id = "ro-1", userId = 1L, month = "2026-11", remainingAmount = 350_000.0, isTransferred = true)

        val report = buildMonthlyReportData(
            month = "2026-11",
            monthlyBudget = budget,
            categoryBudgets = allocations,
            transactions = transactions,
            categories = categories,
            rollover = rollover,
            previousMonthBudget = prevBudget,
            previousMonthTransactions = prevTransactions,
            referenceDate = LocalDate.of(2026, 12, 1)
        )

        // Totals: 200k + 150k + 100k + 50k + 120k + 30k = 650k
        assertEquals(1_000_000.0, report.totalBudget, 0.001)
        assertEquals(650_000.0, report.totalSpent, 0.001)
        assertEquals(350_000.0, report.remainingBudget, 0.001)
        assertEquals(65.0, report.usedPercentage, 0.001)
        assertEquals(35.0, report.savingsRate, 0.001)
        assertTrue(report.isTransferred)

        // MoM: 650k vs 800k -> -150k (-18.75%)
        assertEquals(800_000.0, report.previousMonthSpent!!, 0.001)
        assertEquals(-150_000.0, report.momDeltaAmount!!, 0.001)
        assertEquals(-18.75, report.momDeltaPercentage!!, 0.001)

        // Category summaries: 4 rows (Foods, Transports, Lainnya, Dana Darurat with 0 spent)
        assertEquals(4, report.categorySummaries.size)
        val foods = report.categorySummaries.first { it.categoryId == "cat-food" }
        assertTrue(foods.isOverBudget)
        assertEquals(350_000.0, foods.spentAmount, 0.001)
        assertEquals(-50_000.0, foods.remainingAmount, 0.001)

        val zeroSpent = report.categorySummaries.first { it.categoryId == "cat-save" }
        assertFalse(zeroSpent.isOverBudget)
        assertEquals(0.0, zeroSpent.spentAmount, 0.001)
        assertEquals(300_000.0, zeroSpent.remainingAmount, 0.001)

        val uncategorized = report.categorySummaries.first { it.categoryName == "Lainnya" }
        assertEquals(50_000.0, uncategorized.spentAmount, 0.001)
        assertTrue(uncategorized.isOverBudget)

        // Peak day: Nov 5 (200k + 150k = 350k)
        assertNotNull(report.peakSpendingDay)
        assertEquals(5, report.peakSpendingDay!!.day)
        assertEquals(350_000.0, report.peakSpendingDay!!.amount, 0.001)
        assertEquals(2, report.peakSpendingDay!!.transactionCount)

        // Weekly buckets for 30-day month -> 5 buckets
        assertEquals(5, report.weeklyPoints.size)
        assertEquals(350_000.0, report.weeklyPoints[0].amount, 0.001) // days 1-7
        assertEquals(100_000.0, report.weeklyPoints[1].amount, 0.001) // days 8-14
        assertEquals(50_000.0, report.weeklyPoints[2].amount, 0.001)  // days 15-21
        assertEquals(120_000.0, report.weeklyPoints[3].amount, 0.001) // days 22-28
        assertEquals(30_000.0, report.weeklyPoints[4].amount, 0.001)  // days 29-30

        // Top 5 ordering (200k, 150k, 120k, 100k, 50k)
        assertEquals(5, report.topTransactions.size)
        assertEquals(200_000.0, report.topTransactions[0].amount, 0.001)
        assertEquals(50_000.0, report.topTransactions[4].amount, 0.001)
        assertEquals(6, report.allTransactions.size)
    }

    @Test
    fun testEmptyMonthZeroDivisionSafety() {
        val report = buildMonthlyReportData(
            month = "2026-08",
            monthlyBudget = null,
            categoryBudgets = emptyList(),
            transactions = emptyList(),
            categories = emptyList(),
            rollover = null,
            previousMonthBudget = null,
            previousMonthTransactions = emptyList(),
            referenceDate = LocalDate.of(2026, 12, 1)
        )

        assertEquals(0.0, report.totalBudget, 0.001)
        assertEquals(0.0, report.totalSpent, 0.001)
        assertEquals(0.0, report.usedPercentage, 0.001)
        assertEquals(0.0, report.savingsRate, 0.001)
        assertEquals(0.0, report.averageDailySpending, 0.001)
        assertNull(report.peakSpendingDay)
        assertNull(report.previousMonthSpent)
        assertTrue(report.categorySummaries.isEmpty())
        assertTrue(report.allTransactions.isEmpty())
    }

    @Test
    fun testBuildMonthlyReportCsvAndEscaping() {
        assertEquals("\"Nasi, Ayam\"", escapeCsvCell("Nasi, Ayam"))
        assertEquals("\"Quote \"\"Test\"\"\"", escapeCsvCell("Quote \"Test\""))
        assertEquals("Simple", escapeCsvCell("Simple"))

        val categories = listOf(CategoryEntity(id = "c1", userId = 1L, name = "Food, Drink"))
        val budget = MonthlyBudgetEntity(id = "mb-1", userId = 1L, month = "2026-11", totalBudget = 500_000.0)
        val allocations = listOf(
            CategoryBudgetEntity(id = "cb-1", monthlyBudgetId = "mb-1", categoryId = "c1", userId = 1L, allocatedAmount = 500_000.0)
        )
        val tx = listOf(
            TransactionEntity(
                id = "t1",
                userId = 1L,
                categoryId = "c1",
                walletType = "monthly_budget",
                transactionType = "expense",
                name = "Kopi \"Spesial\", Gula",
                amount = 25_000.0,
                transactionDate = "2026-11-04",
                notes = "Catatan, singkat"
            )
        )

        val report = buildMonthlyReportData(
            month = "2026-11",
            monthlyBudget = budget,
            categoryBudgets = allocations,
            transactions = tx,
            categories = categories,
            rollover = null,
            previousMonthBudget = null,
            previousMonthTransactions = emptyList(),
            referenceDate = LocalDate.of(2026, 12, 1)
        )

        val csv = buildMonthlyReportCsv(report)
        assertTrue(csv.contains("RINGKASAN ANGGARAN BULANAN"))
        assertTrue(csv.contains("RINGKASAN PER KATEGORI"))
        assertTrue(csv.contains("DAFTAR TRANSAKSI"))
        assertTrue(csv.contains("\"Food, Drink\""))
        assertTrue(csv.contains("\"Kopi \"\"Spesial\"\", Gula\""))
        assertTrue(csv.contains("\"Catatan, singkat\""))
    }
}
