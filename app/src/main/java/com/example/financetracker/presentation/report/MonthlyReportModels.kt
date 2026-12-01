package com.example.financetracker.presentation.report

import com.example.financetracker.core.util.Formatters
import com.example.financetracker.data.local.entity.BudgetRolloverEntity
import com.example.financetracker.data.local.entity.CategoryBudgetEntity
import com.example.financetracker.data.local.entity.CategoryEntity
import com.example.financetracker.data.local.entity.MonthlyBudgetEntity
import com.example.financetracker.data.local.entity.TransactionEntity
import java.time.LocalDate
import kotlin.math.abs

val DEFAULT_REPORT_PALETTE = listOf(
    "#1E60F2",
    "#10B981",
    "#6366F1",
    "#F59E0B",
    "#F43F5E",
    "#8B5CF6",
    "#06B6D4",
    "#64748B"
)

private const val UNCATEGORIZED_ID = "__uncategorized__"
private const val UNCATEGORIZED_NAME = "Lainnya"
private const val UNCATEGORIZED_COLOR = "#64748B"

data class CategoryReportRow(
    val categoryId: String,
    val categoryName: String,
    val iconKey: String?,
    val colorHex: String,
    val allocatedAmount: Double,
    val spentAmount: Double,
    val remainingAmount: Double,
    val shareOfSpendingPercent: Double,
    val budgetUsagePercent: Double,
    val isOverBudget: Boolean,
    val transactionCount: Int
)

data class DailySpendingPoint(
    val day: Int,
    val dateString: String,
    val amount: Double,
    val transactionCount: Int
)

data class WeeklySpendingPoint(
    val weekIndex: Int,
    val label: String,
    val rangeLabel: String,
    val amount: Double,
    val transactionCount: Int
)

data class ReportTransactionItem(
    val id: String,
    val name: String,
    val categoryName: String,
    val categoryColorHex: String,
    val amount: Double,
    val date: String,
    val notes: String?,
    val isSynced: Boolean
)

data class MonthlyReportData(
    val month: String,
    val monthLabel: String,
    val totalBudget: Double,
    val totalSpent: Double,
    val remainingBudget: Double,
    val usedPercentage: Double,
    val savingsRate: Double,
    val isTransferred: Boolean,
    val previousMonth: String,
    val previousMonthSpent: Double?,
    val momDeltaAmount: Double?,
    val momDeltaPercentage: Double?,
    val categorySummaries: List<CategoryReportRow>,
    val dailyPoints: List<DailySpendingPoint>,
    val weeklyPoints: List<WeeklySpendingPoint>,
    val averageDailySpending: Double,
    val peakSpendingDay: DailySpendingPoint?,
    val topTransactions: List<ReportTransactionItem>,
    val allTransactions: List<ReportTransactionItem>
)

private fun resolveCategoryColor(category: CategoryEntity?, categoryId: String): String {
    val hex = category?.color?.trim()
    if (!hex.isNullOrBlank()) {
        return hex
    }
    if (categoryId == UNCATEGORIZED_ID) {
        return UNCATEGORIZED_COLOR
    }
    val idx = abs(categoryId.hashCode()) % DEFAULT_REPORT_PALETTE.size
    return DEFAULT_REPORT_PALETTE[idx]
}

fun buildMonthlyReportData(
    month: String,
    monthlyBudget: MonthlyBudgetEntity?,
    categoryBudgets: List<CategoryBudgetEntity>,
    transactions: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    rollover: BudgetRolloverEntity?,
    previousMonthBudget: MonthlyBudgetEntity?,
    previousMonthTransactions: List<TransactionEntity>,
    referenceDate: LocalDate = LocalDate.now()
): MonthlyReportData {
    val expenseTx = transactions.filter {
        it.walletType == "monthly_budget" &&
            it.transactionType == "expense" &&
            !it.isDeleted
    }
    val prevExpenses = previousMonthTransactions.filter {
        it.walletType == "monthly_budget" &&
            it.transactionType == "expense" &&
            !it.isDeleted
    }

    val totalBudget = monthlyBudget?.totalBudget ?: 0.0
    val totalSpent = expenseTx.sumOf { it.amount }
    val remainingBudget = totalBudget - totalSpent
    val usedPercentage = if (totalBudget > 0.0) (totalSpent / totalBudget) * 100.0 else 0.0
    val savingsRate = if (totalBudget > 0.0) (remainingBudget / totalBudget) * 100.0 else 0.0

    val previousMonth = Formatters.shiftMonth(month, -1)
    val hasPrevData = previousMonthBudget != null || prevExpenses.isNotEmpty()
    val previousMonthSpent = if (hasPrevData) prevExpenses.sumOf { it.amount } else null
    val momDeltaAmount = previousMonthSpent?.let { totalSpent - it }
    val momDeltaPercentage = if (previousMonthSpent != null && previousMonthSpent > 0.0) {
        ((totalSpent - previousMonthSpent) / previousMonthSpent) * 100.0
    } else {
        null
    }

    val categoryMap = categories.associateBy { it.id }
    val allocationByCategory = categoryBudgets
        .filter { !it.isDeleted && it.allocatedAmount > 0.0 }
        .groupBy { it.categoryId }
        .mapValues { (_, list) -> list.sumOf { it.allocatedAmount } }

    val txByCategory = expenseTx.groupBy { tx ->
        val cid = tx.categoryId
        if (cid != null && categoryMap.containsKey(cid)) cid else UNCATEGORIZED_ID
    }

    val categoryIdsUnion = (allocationByCategory.keys + txByCategory.keys).distinct()
    val categorySummaries = categoryIdsUnion.map { cid ->
        val cat = categoryMap[cid]
        val allocated = allocationByCategory[cid] ?: 0.0
        val catTx = txByCategory[cid].orEmpty()
        val spent = catTx.sumOf { it.amount }
        val remaining = allocated - spent
        val sharePercent = if (totalSpent > 0.0) (spent / totalSpent) * 100.0 else 0.0
        val usagePercent = when {
            allocated > 0.0 -> (spent / allocated) * 100.0
            spent > 0.0 -> 100.0
            else -> 0.0
        }
        val isOver = (allocated > 0.0 && spent > allocated) || (allocated == 0.0 && spent > 0.0)

        CategoryReportRow(
            categoryId = cid,
            categoryName = cat?.name ?: UNCATEGORIZED_NAME,
            iconKey = cat?.icon,
            colorHex = resolveCategoryColor(cat, cid),
            allocatedAmount = allocated,
            spentAmount = spent,
            remainingAmount = remaining,
            shareOfSpendingPercent = sharePercent,
            budgetUsagePercent = usagePercent,
            isOverBudget = isOver,
            transactionCount = catTx.size
        )
    }.sortedWith(
        compareByDescending<CategoryReportRow> { it.spentAmount }
            .thenByDescending { it.allocatedAmount }
            .thenBy { it.categoryName.lowercase() }
    )

    val daysCount = Formatters.daysInMonth(month).coerceAtLeast(28)
    val txByDay = expenseTx.groupBy { tx ->
        runCatching { LocalDate.parse(tx.transactionDate).dayOfMonth }.getOrNull() ?: 1
    }

    val dailyPoints = (1..daysCount).map { day ->
        val dayTx = txByDay[day].orEmpty()
        val dayPadded = day.toString().padStart(2, '0')
        DailySpendingPoint(
            day = day,
            dateString = "$month-$dayPadded",
            amount = dayTx.sumOf { it.amount },
            transactionCount = dayTx.size
        )
    }

    val weeklyRanges = buildList {
        add(1 to (1..7))
        add(2 to (8..14))
        add(3 to (15..21))
        add(4 to (22..28))
        if (daysCount > 28) {
            add(5 to (29..daysCount))
        }
    }

    val weeklyPoints = weeklyRanges.map { (weekIdx, range) ->
        val pointsInWeek = dailyPoints.filter { it.day in range }
        WeeklySpendingPoint(
            weekIndex = weekIdx,
            label = "Mgg $weekIdx",
            rangeLabel = "${range.first}-${range.last}",
            amount = pointsInWeek.sumOf { it.amount },
            transactionCount = pointsInWeek.sumOf { it.transactionCount }
        )
    }

    val currentMonthStr = "${referenceDate.year}-${referenceDate.monthValue.toString().padStart(2, '0')}"
    val divisorDays = if (month == currentMonthStr) {
        referenceDate.dayOfMonth.coerceAtLeast(1)
    } else {
        daysCount.coerceAtLeast(1)
    }
    val averageDailySpending = totalSpent / divisorDays.toDouble()
    val peakSpendingDay = dailyPoints.filter { it.amount > 0.0 }.maxByOrNull { it.amount }

    val allReportItems = expenseTx
        .sortedWith(
            compareByDescending<TransactionEntity> { it.transactionDate }
                .thenByDescending { it.updatedAt }
        )
        .map { tx ->
            val cid = tx.categoryId
            val cat = if (cid != null) categoryMap[cid] else null
            val resolvedCid = if (cat != null) cid!! else UNCATEGORIZED_ID
            ReportTransactionItem(
                id = tx.id,
                name = tx.name,
                categoryName = cat?.name ?: UNCATEGORIZED_NAME,
                categoryColorHex = resolveCategoryColor(cat, resolvedCid),
                amount = tx.amount,
                date = tx.transactionDate,
                notes = tx.notes,
                isSynced = tx.isSynced
            )
        }

    val topTransactions = allReportItems
        .sortedByDescending { it.amount }
        .take(5)

    return MonthlyReportData(
        month = month,
        monthLabel = Formatters.formatMonthName(month),
        totalBudget = totalBudget,
        totalSpent = totalSpent,
        remainingBudget = remainingBudget,
        usedPercentage = usedPercentage,
        savingsRate = savingsRate,
        isTransferred = rollover?.isTransferred == true,
        previousMonth = previousMonth,
        previousMonthSpent = previousMonthSpent,
        momDeltaAmount = momDeltaAmount,
        momDeltaPercentage = momDeltaPercentage,
        categorySummaries = categorySummaries,
        dailyPoints = dailyPoints,
        weeklyPoints = weeklyPoints,
        averageDailySpending = averageDailySpending,
        peakSpendingDay = peakSpendingDay,
        topTransactions = topTransactions,
        allTransactions = allReportItems
    )
}
