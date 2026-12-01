package com.example.financetracker.presentation.report.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.financetracker.core.designsystem.CategoryIcons
import com.example.financetracker.core.designsystem.FintechColors
import com.example.financetracker.core.designsystem.FintechTypography
import com.example.financetracker.core.designsystem.components.FintechCard
import com.example.financetracker.core.util.Formatters
import com.example.financetracker.presentation.report.MonthlyReportData

@Composable
fun CategoryEvaluationTable(
    report: MonthlyReportData,
    modifier: Modifier = Modifier
) {
    FintechCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 16.dp
    ) {
        Text(
            text = "Tabel Evaluasi Kategori",
            style = FintechTypography.titleLarge,
            color = FintechColors.TextPrimary
        )
        Text(
            text = "Perbandingan alokasi, realisasi, dan sisa anggaran",
            style = FintechTypography.bodySmall,
            color = FintechColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (report.categorySummaries.isEmpty()) {
            Text(
                text = "Belum ada data kategori pada bulan ini.",
                style = FintechTypography.bodyMedium,
                color = FintechColors.TextSecondary,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(FintechColors.PrimaryLight)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kategori",
                    style = FintechTypography.labelSmall,
                    color = FintechColors.Primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1.45f)
                )
                Text(
                    text = "Budget",
                    style = FintechTypography.labelSmall,
                    color = FintechColors.Primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Aktual",
                    style = FintechTypography.labelSmall,
                    color = FintechColors.Primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Sisa",
                    style = FintechTypography.labelSmall,
                    color = FintechColors.Primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            report.categorySummaries.forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (idx % 2 == 1) FintechColors.SurfaceSubtle.copy(alpha = 0.55f) else FintechColors.Surface
                        )
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1.45f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(CategoryIcons.getColor(row.colorHex))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = row.categoryName,
                            style = FintechTypography.bodySmall,
                            color = FintechColors.TextPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = Formatters.formatCompactCurrency(row.allocatedAmount),
                        style = FintechTypography.bodySmall,
                        color = FintechColors.TextSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    Text(
                        text = Formatters.formatCompactCurrency(row.spentAmount),
                        style = FintechTypography.bodySmall,
                        color = FintechColors.TextPrimary,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    Text(
                        text = Formatters.formatCompactCurrency(row.remainingAmount),
                        style = FintechTypography.bodySmall,
                        color = if (row.remainingAmount >= 0) FintechColors.InflowGreen else FintechColors.OutflowRed,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                color = FintechColors.BorderHairline
            )

            // Total Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TOTAL",
                    style = FintechTypography.labelMedium,
                    color = FintechColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1.45f)
                )
                Text(
                    text = Formatters.formatCompactCurrency(report.totalBudget),
                    style = FintechTypography.labelMedium,
                    color = FintechColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = Formatters.formatCompactCurrency(report.totalSpent),
                    style = FintechTypography.labelMedium,
                    color = FintechColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = Formatters.formatCompactCurrency(report.remainingBudget),
                    style = FintechTypography.labelMedium,
                    color = if (report.remainingBudget >= 0) FintechColors.InflowGreen else FintechColors.OutflowRed,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun TransactionsReportTable(
    report: MonthlyReportData,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableIntStateOf(0) } // 0: Top 5, 1: All

    val rows = remember(report, mode) {
        if (mode == 0) report.topTransactions else report.allTransactions
    }

    FintechCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Rincian Transaksi",
                style = FintechTypography.titleLarge,
                color = FintechColors.TextPrimary
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(FintechColors.SurfaceSubtle)
                    .padding(3.dp)
            ) {
                listOf(
                    0 to "Top 5 Terbesar",
                    1 to "Semua (${report.allTransactions.size})"
                ).forEach { (idx, title) ->
                    val isSelected = mode == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) FintechColors.Surface else FintechColors.SurfaceSubtle)
                            .clickable { mode = idx }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = title,
                            style = FintechTypography.labelSmall,
                            color = if (isSelected) FintechColors.Primary else FintechColors.TextSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (rows.isEmpty()) {
            Text(
                text = "Belum ada transaksi pengeluaran di bulan ini.",
                style = FintechTypography.bodyMedium,
                color = FintechColors.TextSecondary,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(FintechColors.PrimaryLight)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Transaksi",
                    style = FintechTypography.labelSmall,
                    color = FintechColors.Primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Nominal",
                    style = FintechTypography.labelSmall,
                    color = FintechColors.Primary,
                    fontWeight = FontWeight.Bold
                )
            }

            rows.forEachIndexed { idx, tx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (idx % 2 == 1) FintechColors.SurfaceSubtle.copy(alpha = 0.55f) else FintechColors.Surface
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (mode == 0) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(FintechColors.PrimaryLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = FintechTypography.labelSmall,
                                    color = FintechColors.Primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(CategoryIcons.getColor(tx.categoryColorHex))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Column {
                            Text(
                                text = tx.name,
                                style = FintechTypography.bodyMedium,
                                color = FintechColors.TextPrimary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${tx.categoryName} • ${Formatters.formatDate(tx.date)}",
                                style = FintechTypography.labelSmall,
                                color = FintechColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "- ${Formatters.formatCurrency(tx.amount)}",
                        style = FintechTypography.labelMedium,
                        color = FintechColors.OutflowRed,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
