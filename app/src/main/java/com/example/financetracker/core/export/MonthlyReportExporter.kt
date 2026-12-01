package com.example.financetracker.core.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.financetracker.core.util.Formatters
import com.example.financetracker.presentation.report.MonthlyReportData
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import kotlin.math.max

enum class ReportExportFormat(val extension: String, val mimeType: String) {
    PDF("pdf", "application/pdf"),
    CSV("csv", "text/csv")
}

fun escapeCsvCell(value: String): String {
    val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
    return if (needsQuotes) {
        "\"${value.replace("\"", "\"\"")}\""
    } else {
        value
    }
}

private fun csvRow(vararg cells: Any?): String {
    return cells.joinToString(",") { cell -> escapeCsvCell(cell?.toString().orEmpty()) }
}

private fun formatPercent1(value: Double): String {
    return String.format(Locale.US, "%.1f%%", value)
}

fun buildMonthlyReportCsv(report: MonthlyReportData): String {
    val sb = StringBuilder()

    // Section 1: Ringkasan Anggaran Bulanan
    sb.appendLine(csvRow("RINGKASAN ANGGARAN BULANAN"))
    sb.appendLine(csvRow("Bulan", "Periode", "Total Budget", "Total Pengeluaran", "Sisa Budget", "Penggunaan (%)", "Savings Rate (%)", "Status Rollover", "Rata-rata Harian"))
    sb.appendLine(
        csvRow(
            report.monthLabel,
            report.month,
            report.totalBudget.toLong(),
            report.totalSpent.toLong(),
            report.remainingBudget.toLong(),
            formatPercent1(report.usedPercentage),
            formatPercent1(report.savingsRate),
            if (report.isTransferred) "Terkumpul" else "Belum Ditransfer",
            report.averageDailySpending.toLong()
        )
    )
    sb.appendLine()

    // Section 2: Ringkasan per Kategori
    sb.appendLine(csvRow("RINGKASAN PER KATEGORI"))
    sb.appendLine(csvRow("Kategori", "Budget", "Terpakai", "Selisih", "Penggunaan (%)", "Porsi Pengeluaran (%)", "Jumlah Transaksi"))
    report.categorySummaries.forEach { row ->
        sb.appendLine(
            csvRow(
                row.categoryName,
                row.allocatedAmount.toLong(),
                row.spentAmount.toLong(),
                row.remainingAmount.toLong(),
                formatPercent1(row.budgetUsagePercent),
                formatPercent1(row.shareOfSpendingPercent),
                row.transactionCount
            )
        )
    }
    sb.appendLine(
        csvRow(
            "TOTAL",
            report.totalBudget.toLong(),
            report.totalSpent.toLong(),
            report.remainingBudget.toLong(),
            formatPercent1(report.usedPercentage),
            if (report.totalSpent > 0.0) "100.0%" else "0.0%",
            report.allTransactions.size
        )
    )
    sb.appendLine()

    // Section 3: Daftar Transaksi
    sb.appendLine(csvRow("DAFTAR TRANSAKSI"))
    sb.appendLine(csvRow("Tanggal", "Nama Transaksi", "Kategori", "Nominal", "Catatan", "Status Sync"))
    report.allTransactions.forEach { tx ->
        sb.appendLine(
            csvRow(
                tx.date,
                tx.name,
                tx.categoryName,
                tx.amount.toLong(),
                tx.notes.orEmpty(),
                if (tx.isSynced) "Synced" else "Pending"
            )
        )
    }

    return sb.toString()
}

object MonthlyReportExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)
    private const val FOOTER_LIMIT_Y = PAGE_HEIGHT - 56f

    private val colorPrimary = Color.parseColor("#1E60F2")
    private val colorPrimarySoft = Color.parseColor("#EAF1FF")
    private val colorTextPrimary = Color.parseColor("#0F172A")
    private val colorTextSecondary = Color.parseColor("#64748B")
    private val colorGreen = Color.parseColor("#10B981")
    private val colorGreenBg = Color.parseColor("#ECFDF5")
    private val colorRed = Color.parseColor("#EF4444")
    private val colorRedBg = Color.parseColor("#FEF2F2")
    private val colorSurfaceSubtle = Color.parseColor("#F1F5F9")
    private val colorBorder = Color.parseColor("#E2E8F0")

    fun writeCsvToStream(report: MonthlyReportData, outputStream: OutputStream) {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        outputStream.write(bom)
        outputStream.write(buildMonthlyReportCsv(report).toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun writePdfToStream(report: MonthlyReportData, outputStream: OutputStream) {
        val document = PdfDocument()
        try {
            var pageNumber = 1
            var currentPage = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            var canvas = currentPage.canvas
            var y = 0f

            fun finishCurrentPage() {
                drawFooter(canvas, report.monthLabel, pageNumber)
                document.finishPage(currentPage)
            }

            fun ensureSpace(neededHeight: Float, onNewPage: (() -> Unit)? = null) {
                if (y + neededHeight > FOOTER_LIMIT_Y) {
                    finishCurrentPage()
                    pageNumber++
                    currentPage = document.startPage(
                        PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    )
                    canvas = currentPage.canvas
                    y = 36f
                    onNewPage?.invoke()
                }
            }

            // Banner Header
            y = drawBanner(canvas, report)

            // 4 KPI Cards
            y = drawKpiGrid(canvas, report, y)

            // Donut Chart & Legend
            if (report.totalSpent > 0.0 && report.categorySummaries.any { it.spentAmount > 0.0 }) {
                ensureSpace(165f)
                y = drawDonutSection(canvas, report, y)
            }

            // Budget vs Actual Bar Chart
            if (report.categorySummaries.isNotEmpty()) {
                val barRowsHeight = 36f + (report.categorySummaries.size * 24f) + 12f
                ensureSpace(barRowsHeight.coerceAtMost(240f))
                y = drawBudgetVsActualSection(canvas, report, y) {
                    finishCurrentPage()
                    pageNumber++
                    currentPage = document.startPage(
                        PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    )
                    canvas = currentPage.canvas
                    36f
                }
            }

            // Category Evaluation Table
            if (report.categorySummaries.isNotEmpty()) {
                ensureSpace(80f)
                y = drawSectionTitle(canvas, "Tabel Evaluasi Kategori", y)
                y = drawCategoryTableHeader(canvas, y)
                report.categorySummaries.forEachIndexed { index, row ->
                    ensureSpace(22f) {
                        y = drawSectionTitle(canvas, "Tabel Evaluasi Kategori (Lanjutan)", y)
                        y = drawCategoryTableHeader(canvas, y)
                    }
                    y = drawCategoryTableRow(canvas, row, index % 2 == 1, y)
                }
                ensureSpace(26f)
                y = drawCategoryTableTotal(canvas, report, y)
                y += 14f
            }

            // Daily / Weekly Insight Strip
            ensureSpace(58f)
            y = drawInsightStrip(canvas, report, y)

            // Full Transaction List Table
            ensureSpace(72f)
            y = drawSectionTitle(canvas, "Daftar Transaksi (${report.allTransactions.size})", y)
            if (report.allTransactions.isEmpty()) {
                val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorTextSecondary
                    textSize = 10f
                }
                canvas.drawText("Tidak ada transaksi pengeluaran pada bulan ini.", MARGIN_X, y + 12f, emptyPaint)
            } else {
                y = drawTransactionTableHeader(canvas, y)
                report.allTransactions.forEachIndexed { index, tx ->
                    ensureSpace(20f) {
                        y = drawSectionTitle(canvas, "Daftar Transaksi (Lanjutan)", y)
                        y = drawTransactionTableHeader(canvas, y)
                    }
                    y = drawTransactionTableRow(canvas, tx, index % 2 == 1, y)
                }
            }

            finishCurrentPage()
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }

    fun exportToCacheAndGetShareIntent(
        context: Context,
        report: MonthlyReportData,
        format: ReportExportFormat
    ): Intent {
        val reportsDir = File(context.cacheDir, "reports")
        if (!reportsDir.exists()) {
            reportsDir.mkdirs()
        }
        val fileName = "Laporan_Bulanan_${report.month}.${format.extension}"
        val outFile = File(reportsDir, fileName)
        FileOutputStream(outFile).use { fos ->
            when (format) {
                ReportExportFormat.PDF -> writePdfToStream(report, fos)
                ReportExportFormat.CSV -> writeCsvToStream(report, fos)
            }
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Anggaran Bulanan - ${report.monthLabel}")
            putExtra(Intent.EXTRA_TEXT, "Terlampir laporan anggaran bulanan periode ${report.monthLabel}.")
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Bagikan Laporan ${format.extension.uppercase(Locale.US)}")
    }

    private fun drawBanner(canvas: Canvas, report: MonthlyReportData): Float {
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 76f, bannerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 11f
        }
        canvas.drawText("Laporan Anggaran Bulanan", MARGIN_X, 32f, titlePaint)
        canvas.drawText("Periode: ${report.monthLabel}", MARGIN_X, 52f, subtitlePaint)

        // Rollover status badge on the right
        val badgeText = if (report.isTransferred) "Rollover: Terkumpul" else "Rollover: Belum Ditransfer"
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (report.isTransferred) Color.parseColor("#ECFDF5") else Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgeWidth = badgeTextPaint.measureText(badgeText) + 18f
        val badgeRect = RectF(
            PAGE_WIDTH - MARGIN_X - badgeWidth,
            24f,
            PAGE_WIDTH - MARGIN_X,
            46f
        )
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (report.isTransferred) Color.parseColor("#10B981") else Color.parseColor("#0F4AD1")
        }
        canvas.drawRoundRect(badgeRect, 11f, 11f, badgeBgPaint)
        canvas.drawText(badgeText, badgeRect.left + 9f, badgeRect.top + 14.5f, badgeTextPaint)

        return 92f
    }

    private fun drawKpiGrid(canvas: Canvas, report: MonthlyReportData, startY: Float): Float {
        val gap = 10f
        val cardWidth = (CONTENT_WIDTH - (gap * 3f)) / 4f
        val cardHeight = 56f

        val cards = listOf(
            Triple("Total Budget", Formatters.formatCurrency(report.totalBudget), colorTextPrimary),
            Triple("Total Terpakai", Formatters.formatCurrency(report.totalSpent), colorRed),
            Triple(
                "Sisa Budget",
                Formatters.formatCurrency(report.remainingBudget),
                if (report.remainingBudget >= 0) colorGreen else colorRed
            ),
            Triple(
                "Savings Rate",
                formatPercent1(report.savingsRate),
                if (report.savingsRate >= 0) colorPrimary else colorRed
            )
        )

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorSurfaceSubtle }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 8.5f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        cards.forEachIndexed { idx, (label, value, valueColor) ->
            val left = MARGIN_X + idx * (cardWidth + gap)
            val rect = RectF(left, startY, left + cardWidth, startY + cardHeight)
            canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
            canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
            canvas.drawText(label, left + 10f, startY + 20f, labelPaint)
            valuePaint.color = valueColor
            canvas.drawText(truncateText(value, valuePaint, cardWidth - 18f), left + 10f, startY + 40f, valuePaint)
        }

        var nextY = startY + cardHeight + 10f
        if (report.previousMonthSpent != null && report.momDeltaAmount != null) {
            val prevLabel = Formatters.formatMonthName(report.previousMonth)
            val delta = report.momDeltaAmount
            val pctText = report.momDeltaPercentage?.let { " (${formatPercent1(kotlin.math.abs(it))})" }.orEmpty()
            val momText = when {
                delta < 0 -> "Perbandingan MoM vs $prevLabel: Lebih hemat ${Formatters.formatCurrency(kotlin.math.abs(delta))}$pctText"
                delta > 0 -> "Perbandingan MoM vs $prevLabel: Lebih tinggi ${Formatters.formatCurrency(delta)}$pctText"
                else -> "Perbandingan MoM vs $prevLabel: Sama persis"
            }
            val momPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (delta <= 0) colorGreen else colorRed
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(momText, MARGIN_X, nextY + 8f, momPaint)
            nextY += 18f
        }

        return nextY + 8f
    }

    private fun drawDonutSection(canvas: Canvas, report: MonthlyReportData, startY: Float): Float {
        var y = drawSectionTitle(canvas, "Proporsi Pengeluaran per Kategori", startY)
        val spentCategories = report.categorySummaries.filter { it.spentAmount > 0.0 }
        val donutSize = 110f
        val strokeWidth = 22f
        val donutLeft = MARGIN_X + 12f
        val donutTop = y + 4f
        val arcRect = RectF(
            donutLeft + strokeWidth / 2f,
            donutTop + strokeWidth / 2f,
            donutLeft + donutSize - strokeWidth / 2f,
            donutTop + donutSize - strokeWidth / 2f
        )

        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeCap = Paint.Cap.BUTT
        }

        var currentAngle = -90f
        spentCategories.forEach { cat ->
            val sweep = ((cat.spentAmount / report.totalSpent) * 360.0).toFloat()
            if (sweep > 0.5f) {
                arcPaint.color = parseColorSafe(cat.colorHex)
                canvas.drawArc(arcRect, currentAngle, sweep, false, arcPaint)
                currentAngle += sweep
            }
        }

        val centerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 8f
            textAlign = Paint.Align.CENTER
        }
        val centerValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cx = donutLeft + donutSize / 2f
        val cy = donutTop + donutSize / 2f
        canvas.drawText("Total", cx, cy - 3f, centerLabelPaint)
        canvas.drawText(Formatters.formatCompactCurrency(report.totalSpent), cx, cy + 10f, centerValPaint)

        // Legend on the right
        val legendX = donutLeft + donutSize + 24f
        val legendWidth = (MARGIN_X + CONTENT_WIDTH) - legendX
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val legendTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 9f
        }
        val legendValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 9f
            textAlign = Paint.Align.RIGHT
        }

        var ly = donutTop + 10f
        spentCategories.take(6).forEach { cat ->
            dotPaint.color = parseColorSafe(cat.colorHex)
            canvas.drawCircle(legendX + 4f, ly - 3f, 4f, dotPaint)
            val label = "${truncateText(cat.categoryName, legendTextPaint, legendWidth - 110f)} (${formatPercent1(cat.shareOfSpendingPercent)})"
            canvas.drawText(label, legendX + 14f, ly, legendTextPaint)
            canvas.drawText(Formatters.formatCurrency(cat.spentAmount), legendX + legendWidth, ly, legendValPaint)
            ly += 18f
        }
        if (spentCategories.size > 6) {
            canvas.drawText("+ ${spentCategories.size - 6} kategori lainnya", legendX + 14f, ly, centerLabelPaint.apply { textAlign = Paint.Align.LEFT })
        }

        return max(donutTop + donutSize + 10f, ly + 8f)
    }

    private fun drawBudgetVsActualSection(
        canvas: Canvas,
        report: MonthlyReportData,
        startY: Float,
        onNewPage: () -> Float
    ): Float {
        var currentCanvas = canvas
        var y = drawSectionTitle(currentCanvas, "Budget vs Realisasi", startY)
        val globalMax = report.categorySummaries
            .maxOfOrNull { max(it.allocatedAmount, it.spentAmount) }
            ?.takeIf { it > 0.0 } ?: 1.0

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 8f
            textAlign = Paint.Align.RIGHT
        }
        val budgetTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1") }
        val actualPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        val barStartX = MARGIN_X + 110f
        val barMaxW = CONTENT_WIDTH - 225f

        report.categorySummaries.forEach { row ->
            if (y + 24f > FOOTER_LIMIT_Y) {
                y = onNewPage()
            }
            currentCanvas.drawText(truncateText(row.categoryName, labelPaint, 102f), MARGIN_X, y + 10f, labelPaint)

            val budgetRatio = (row.allocatedAmount / globalMax).toFloat().coerceIn(0f, 1f)
            val actualRatio = (row.spentAmount / globalMax).toFloat().coerceIn(0f, 1f)

            currentCanvas.drawRoundRect(
                RectF(barStartX, y + 1f, barStartX + max(2f, barMaxW * budgetRatio), y + 7f),
                3f,
                3f,
                budgetTrackPaint
            )
            actualPaint.color = if (row.isOverBudget) colorRed else colorPrimary
            currentCanvas.drawRoundRect(
                RectF(barStartX, y + 9f, barStartX + max(2f, barMaxW * actualRatio), y + 15f),
                3f,
                3f,
                actualPaint
            )

            val summaryText = "${Formatters.formatCompactCurrency(row.spentAmount)} / ${Formatters.formatCompactCurrency(row.allocatedAmount)} (${row.budgetUsagePercent.toInt()}%)"
            valuePaint.color = if (row.isOverBudget) colorRed else colorTextSecondary
            currentCanvas.drawText(summaryText, MARGIN_X + CONTENT_WIDTH, y + 11f, valuePaint)

            y += 22f
        }
        return y + 8f
    }

    private fun drawCategoryTableHeader(canvas: Canvas, startY: Float): Float {
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimarySoft }
        canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_WIDTH, startY + 20f, headerBg)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerRightPaint = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("Kategori", MARGIN_X + 6f, startY + 13.5f, headerPaint)
        canvas.drawText("Budget", MARGIN_X + 270f, startY + 13.5f, headerRightPaint)
        canvas.drawText("Terpakai", MARGIN_X + 365f, startY + 13.5f, headerRightPaint)
        canvas.drawText("Selisih", MARGIN_X + 460f, startY + 13.5f, headerRightPaint)
        canvas.drawText("%", MARGIN_X + CONTENT_WIDTH - 6f, startY + 13.5f, headerRightPaint)

        return startY + 20f
    }

    private fun drawCategoryTableRow(
        canvas: Canvas,
        row: com.example.financetracker.presentation.report.CategoryReportRow,
        isAlt: Boolean,
        startY: Float
    ): Float {
        if (isAlt) {
            val altBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorSurfaceSubtle }
            canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_WIDTH, startY + 20f, altBg)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 8.5f
        }
        val rightPaint = Paint(textPaint).apply { textAlign = Paint.Align.RIGHT }
        val deltaPaint = Paint(rightPaint).apply {
            color = if (row.remainingAmount >= 0) colorGreen else colorRed
        }

        canvas.drawText(truncateText(row.categoryName, textPaint, 165f), MARGIN_X + 6f, startY + 13.5f, textPaint)
        canvas.drawText(Formatters.formatCurrency(row.allocatedAmount), MARGIN_X + 270f, startY + 13.5f, rightPaint)
        canvas.drawText(Formatters.formatCurrency(row.spentAmount), MARGIN_X + 365f, startY + 13.5f, rightPaint)
        canvas.drawText(Formatters.formatCurrency(row.remainingAmount), MARGIN_X + 460f, startY + 13.5f, deltaPaint)
        canvas.drawText("${row.budgetUsagePercent.toInt()}%", MARGIN_X + CONTENT_WIDTH - 6f, startY + 13.5f, deltaPaint)

        return startY + 20f
    }

    private fun drawCategoryTableTotal(canvas: Canvas, report: MonthlyReportData, startY: Float): Float {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN_X, startY, MARGIN_X + CONTENT_WIDTH, startY, linePaint)

        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldRightPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
        val deltaPaint = Paint(boldRightPaint).apply {
            color = if (report.remainingBudget >= 0) colorGreen else colorRed
        }

        canvas.drawText("TOTAL", MARGIN_X + 6f, startY + 14f, boldPaint)
        canvas.drawText(Formatters.formatCurrency(report.totalBudget), MARGIN_X + 270f, startY + 14f, boldRightPaint)
        canvas.drawText(Formatters.formatCurrency(report.totalSpent), MARGIN_X + 365f, startY + 14f, boldRightPaint)
        canvas.drawText(Formatters.formatCurrency(report.remainingBudget), MARGIN_X + 460f, startY + 14f, deltaPaint)
        canvas.drawText("${report.usedPercentage.toInt()}%", MARGIN_X + CONTENT_WIDTH - 6f, startY + 14f, deltaPaint)

        return startY + 22f
    }

    private fun drawInsightStrip(canvas: Canvas, report: MonthlyReportData, startY: Float): Float {
        val gap = 10f
        val halfW = (CONTENT_WIDTH - gap) / 2f
        val boxH = 42f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorSurfaceSubtle }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 8.5f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val leftRect = RectF(MARGIN_X, startY, MARGIN_X + halfW, startY + boxH)
        canvas.drawRoundRect(leftRect, 8f, 8f, bgPaint)
        canvas.drawText("Rata-rata Pengeluaran / Hari", MARGIN_X + 10f, startY + 16f, labelPaint)
        canvas.drawText(Formatters.formatCurrency(report.averageDailySpending), MARGIN_X + 10f, startY + 32f, valPaint)

        val rightLeft = MARGIN_X + halfW + gap
        val rightRect = RectF(rightLeft, startY, rightLeft + halfW, startY + boxH)
        canvas.drawRoundRect(rightRect, 8f, 8f, bgPaint)
        canvas.drawText("Hari Puncak Pengeluaran", rightLeft + 10f, startY + 16f, labelPaint)
        val peakText = report.peakSpendingDay?.let {
            "${Formatters.formatDate(it.dateString)} (${Formatters.formatCurrency(it.amount)})"
        } ?: "-"
        canvas.drawText(truncateText(peakText, valPaint, halfW - 20f), rightLeft + 10f, startY + 32f, valPaint)

        return startY + boxH + 14f
    }

    private fun drawTransactionTableHeader(canvas: Canvas, startY: Float): Float {
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimarySoft }
        canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_WIDTH, startY + 20f, headerBg)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightPaint = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("Tanggal", MARGIN_X + 6f, startY + 13.5f, headerPaint)
        canvas.drawText("Nama Transaksi", MARGIN_X + 95f, startY + 13.5f, headerPaint)
        canvas.drawText("Kategori", MARGIN_X + 310f, startY + 13.5f, headerPaint)
        canvas.drawText("Nominal", MARGIN_X + CONTENT_WIDTH - 6f, startY + 13.5f, rightPaint)

        return startY + 20f
    }

    private fun drawTransactionTableRow(
        canvas: Canvas,
        tx: com.example.financetracker.presentation.report.ReportTransactionItem,
        isAlt: Boolean,
        startY: Float
    ): Float {
        if (isAlt) {
            val altBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorSurfaceSubtle }
            canvas.drawRect(MARGIN_X, startY, MARGIN_X + CONTENT_WIDTH, startY + 19f, altBg)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 8.5f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 8.5f
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorRed
            textSize = 8.5f
            textAlign = Paint.Align.RIGHT
        }

        canvas.drawText(Formatters.formatDate(tx.date), MARGIN_X + 6f, startY + 13f, subPaint)
        canvas.drawText(truncateText(tx.name, textPaint, 205f), MARGIN_X + 95f, startY + 13f, textPaint)
        canvas.drawText(truncateText(tx.categoryName, subPaint, 110f), MARGIN_X + 310f, startY + 13f, subPaint)
        canvas.drawText("- ${Formatters.formatCurrency(tx.amount)}", MARGIN_X + CONTENT_WIDTH - 6f, startY + 13f, amountPaint)

        return startY + 19f
    }

    private fun drawSectionTitle(canvas: Canvas, title: String, startY: Float): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextPrimary
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, MARGIN_X, startY + 10f, paint)
        return startY + 18f
    }

    private fun drawFooter(canvas: Canvas, monthLabel: String, pageNumber: Int) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN_X, PAGE_HEIGHT - 36f, MARGIN_X + CONTENT_WIDTH, PAGE_HEIGHT - 36f, linePaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextSecondary
            textSize = 8f
        }
        canvas.drawText(
            "Finance Tracker • Laporan $monthLabel • Hal. $pageNumber",
            MARGIN_X,
            PAGE_HEIGHT - 22f,
            footerPaint
        )
    }

    private fun parseColorSafe(hex: String): Int {
        return runCatching {
            val clean = hex.trim().removePrefix("#")
            if (clean.length == 6) Color.parseColor("#$clean") else colorPrimary
        }.getOrDefault(colorPrimary)
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "..."
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return if (end <= 0) ellipsis else text.substring(0, end) + ellipsis
    }
}
