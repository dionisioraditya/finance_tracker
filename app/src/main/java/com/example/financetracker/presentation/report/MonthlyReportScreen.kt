package com.example.financetracker.presentation.report

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.financetracker.core.designsystem.FintechColors
import com.example.financetracker.core.designsystem.FintechTypography
import com.example.financetracker.core.designsystem.components.FintechCard
import com.example.financetracker.core.designsystem.components.MetricBadge
import com.example.financetracker.core.designsystem.components.MetricBadgeType
import com.example.financetracker.core.designsystem.components.ScrollableGradientContainer
import com.example.financetracker.core.designsystem.components.rememberLazyListScrollOffsetTracker
import com.example.financetracker.core.export.MonthlyReportExporter
import com.example.financetracker.core.export.ReportExportFormat
import com.example.financetracker.core.util.Formatters
import com.example.financetracker.data.repository.FinanceRepository
import com.example.financetracker.presentation.report.components.BudgetVsActualBarChart
import com.example.financetracker.presentation.report.components.CategoryEvaluationTable
import com.example.financetracker.presentation.report.components.ExportReportSheet
import com.example.financetracker.presentation.report.components.ReportDonutChart
import com.example.financetracker.presentation.report.components.SpendingTrendChart
import com.example.financetracker.presentation.report.components.TransactionsReportTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyReportScreen(
    userId: Long,
    initialMonth: String,
    financeRepository: FinanceRepository,
    isActive: Boolean = true,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scrollTracker = rememberLazyListScrollOffsetTracker()

    var activeMonth by remember(initialMonth) { mutableStateOf(initialMonth) }
    val previousMonth = remember(activeMonth) { Formatters.shiftMonth(activeMonth, -1) }

    val categoriesFlow = remember(userId) { financeRepository.getCategories(userId) }
    val monthlyBudgetFlow = remember(userId, activeMonth) { financeRepository.getMonthlyBudget(userId, activeMonth) }
    val transactionsFlow = remember(userId, activeMonth) { financeRepository.getMonthlyExpenses(userId, activeMonth) }
    val rolloversFlow = remember(userId) { financeRepository.getRollovers(userId) }
    val prevBudgetFlow = remember(userId, previousMonth) { financeRepository.getMonthlyBudget(userId, previousMonth) }
    val prevTransactionsFlow = remember(userId, previousMonth) { financeRepository.getMonthlyExpenses(userId, previousMonth) }

    val categories by categoriesFlow.collectAsState(initial = emptyList())
    val monthlyBudget by monthlyBudgetFlow.collectAsState(initial = null)
    val categoryBudgetsFlow = remember(monthlyBudget?.id) {
        financeRepository.getCategoryBudgets(monthlyBudget?.id.orEmpty())
    }
    val categoryBudgets by categoryBudgetsFlow.collectAsState(initial = emptyList())
    val transactions by transactionsFlow.collectAsState(initial = emptyList())
    val rollovers by rolloversFlow.collectAsState(initial = emptyList())
    val previousMonthBudget by prevBudgetFlow.collectAsState(initial = null)
    val previousMonthTransactions by prevTransactionsFlow.collectAsState(initial = emptyList())

    val rollover = remember(rollovers, activeMonth) {
        rollovers.find { it.month == activeMonth }
    }

    val report = remember(
        activeMonth,
        monthlyBudget,
        categoryBudgets,
        transactions,
        categories,
        rollover,
        previousMonthBudget,
        previousMonthTransactions
    ) {
        buildMonthlyReportData(
            month = activeMonth,
            monthlyBudget = monthlyBudget,
            categoryBudgets = categoryBudgets,
            transactions = transactions,
            categories = categories,
            rollover = rollover,
            previousMonthBudget = previousMonthBudget,
            previousMonthTransactions = previousMonthTransactions
        )
    }

    val latestReport by rememberUpdatedState(report)
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val exportSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isExportSheetOpen by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }

    fun saveToUri(uri: Uri, format: ReportExportFormat) {
        coroutineScope.launch {
            isExporting = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Tidak dapat membuka file tujuan.")
                    out.use { stream ->
                        when (format) {
                            ReportExportFormat.PDF -> MonthlyReportExporter.writePdfToStream(latestReport, stream)
                            ReportExportFormat.CSV -> MonthlyReportExporter.writeCsvToStream(latestReport, stream)
                        }
                    }
                }
            }
            isExporting = false
            isExportSheetOpen = false
            if (result.isSuccess) {
                val label = if (format == ReportExportFormat.PDF) "PDF" else "CSV"
                snackbarHostState.showSnackbar("$label berhasil disimpan")
            } else {
                snackbarHostState.showSnackbar(
                    "Gagal menyimpan file: ${Formatters.humanizeError(result.exceptionOrNull())}"
                )
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ReportExportFormat.PDF.mimeType)
    ) { uri ->
        if (uri != null) saveToUri(uri, ReportExportFormat.PDF)
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ReportExportFormat.CSV.mimeType)
    ) { uri ->
        if (uri != null) saveToUri(uri, ReportExportFormat.CSV)
    }

    fun shareReport(format: ReportExportFormat) {
        coroutineScope.launch {
            isExporting = true
            val intentResult = withContext(Dispatchers.IO) {
                runCatching {
                    MonthlyReportExporter.exportToCacheAndGetShareIntent(context, latestReport, format)
                }
            }
            isExporting = false
            isExportSheetOpen = false
            intentResult.onSuccess { chooserIntent ->
                runCatching {
                    context.startActivity(chooserIntent)
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(
                        "Tidak ada aplikasi untuk membagikan file: ${Formatters.humanizeError(err)}"
                    )
                }
            }.onFailure { err ->
                snackbarHostState.showSnackbar(
                    "Gagal membuat file export: ${Formatters.humanizeError(err)}"
                )
            }
        }
    }

    ScrollableGradientContainer(
        scrollOffsetPx = { scrollTracker.scrollOffsetPx },
        isActiveForStatusBar = isActive,
        modifier = Modifier.nestedScroll(scrollTracker.nestedScrollConnection)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            LazyColumn(
                state = scrollTracker.listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Bar
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Kembali",
                                    tint = FintechColors.TextInverse
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Laporan Bulanan",
                                    style = FintechTypography.headlineMedium,
                                    color = FintechColors.TextInverse
                                )
                                Text(
                                    text = "Evaluasi anggaran bulanan",
                                    style = FintechTypography.bodySmall,
                                    color = FintechColors.TextInverse.copy(alpha = 0.85f)
                                )
                            }
                        }

                        IconButton(
                            onClick = { isExportSheetOpen = true },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = "Export PDF / CSV",
                                tint = FintechColors.TextInverse
                            )
                        }
                    }
                }

                // Month Switcher
                item {
                    FintechCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { activeMonth = Formatters.shiftMonth(activeMonth, -1) }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Bulan sebelumnya",
                                    tint = FintechColors.TextPrimary
                                )
                            }

                            Text(
                                text = report.monthLabel,
                                style = FintechTypography.titleLarge,
                                color = FintechColors.TextPrimary,
                                fontWeight = FontWeight.Bold
                            )

                            IconButton(
                                onClick = { activeMonth = Formatters.shiftMonth(activeMonth, 1) }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Bulan berikutnya",
                                    tint = FintechColors.TextPrimary
                                )
                            }
                        }
                    }
                }

                // Executive Summary Hero Card
                item {
                    ExecutiveSummaryCard(report = report)
                }

                // Chart 1: Donut Chart
                item {
                    ReportDonutChart(report = report)
                }

                // Chart 2: Budget vs Actual Horizontal Bar Chart
                item {
                    BudgetVsActualBarChart(report = report)
                }

                // Chart 3: Weekly / Daily Spending Trend Chart
                item {
                    SpendingTrendChart(report = report)
                }

                // Table 1: Category Evaluation Table
                item {
                    CategoryEvaluationTable(report = report)
                }

                // Table 2: Top 5 / All Transactions Table
                item {
                    TransactionsReportTable(report = report)
                }
            }
        }

        if (isExportSheetOpen) {
            ExportReportSheet(
                sheetState = exportSheetState,
                monthLabel = report.monthLabel,
                isExporting = isExporting,
                onSavePdf = { savePdfLauncher.launch("Laporan_Bulanan_${report.month}.pdf") },
                onSharePdf = { shareReport(ReportExportFormat.PDF) },
                onSaveCsv = { saveCsvLauncher.launch("Laporan_Bulanan_${report.month}.csv") },
                onShareCsv = { shareReport(ReportExportFormat.CSV) },
                onDismiss = {
                    if (!isExporting) isExportSheetOpen = false
                }
            )
        }
    }
}

@Composable
private fun ExecutiveSummaryCard(report: MonthlyReportData) {
    val isOverBudget = report.remainingBudget < 0.0
    val progress = if (report.totalBudget > 0.0) {
        (report.usedPercentage / 100.0).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    FintechCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sisa Anggaran",
                style = FintechTypography.bodyMedium,
                color = FintechColors.TextSecondary
            )
            MetricBadge(
                text = if (report.isTransferred) "Terkumpul" else "Belum Ditransfer",
                type = if (report.isTransferred) MetricBadgeType.INFLOW else MetricBadgeType.NEUTRAL
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = Formatters.formatCurrency(report.remainingBudget),
            style = FintechTypography.displayLarge,
            color = if (isOverBudget) FintechColors.OutflowRed else FintechColors.Primary
        )

        Spacer(modifier = Modifier.height(12.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (isOverBudget) FintechColors.OutflowRed else FintechColors.Primary,
            trackColor = FintechColors.SurfaceSubtle
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Terpakai ${String.format(Locale.US, "%.1f%%", report.usedPercentage)} dari anggaran",
                style = FintechTypography.bodySmall,
                color = if (isOverBudget) FintechColors.OutflowRed else FintechColors.TextSecondary
            )
            Text(
                text = "${report.allTransactions.size} transaksi",
                style = FintechTypography.bodySmall,
                color = FintechColors.TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiMiniBox(
                label = "Total Budget",
                value = Formatters.formatCurrency(report.totalBudget),
                valueColor = FintechColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            KpiMiniBox(
                label = "Total Terpakai",
                value = Formatters.formatCurrency(report.totalSpent),
                valueColor = FintechColors.OutflowRed,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiMiniBox(
                label = "Savings Rate",
                value = String.format(Locale.US, "%.1f%%", report.savingsRate),
                valueColor = if (report.savingsRate >= 0) FintechColors.InflowGreen else FintechColors.OutflowRed,
                modifier = Modifier.weight(1f)
            )

            val momLabel = "vs ${Formatters.formatMonthName(report.previousMonth).substringBefore(" ")}"
            val (momValue, momColor) = when {
                report.previousMonthSpent == null || report.momDeltaAmount == null ->
                    "Belum ada data" to FintechColors.TextMuted
                report.momDeltaAmount < 0.0 -> {
                    val pct = report.momDeltaPercentage?.let { String.format(Locale.US, "%.0f%%", abs(it)) } ?: ""
                    "↓ $pct lebih hemat".trim() to FintechColors.InflowGreen
                }
                report.momDeltaAmount > 0.0 -> {
                    val pct = report.momDeltaPercentage?.let { String.format(Locale.US, "%.0f%%", abs(it)) } ?: ""
                    "↑ $pct lebih boros".trim() to FintechColors.OutflowRed
                }
                else -> "Sama (0%)" to FintechColors.TextSecondary
            }

            KpiMiniBox(
                label = momLabel,
                value = momValue,
                valueColor = momColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiMiniBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(FintechColors.SurfaceSubtle)
            .padding(12.dp)
    ) {
        Column {
            Text(
                text = label,
                style = FintechTypography.bodySmall,
                color = FintechColors.TextSecondary
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = FintechTypography.titleMedium,
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
