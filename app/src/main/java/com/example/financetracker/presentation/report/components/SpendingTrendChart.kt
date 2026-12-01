package com.example.financetracker.presentation.report.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.financetracker.core.designsystem.FintechColors
import com.example.financetracker.core.designsystem.FintechTypography
import com.example.financetracker.core.designsystem.components.FintechCard
import com.example.financetracker.core.util.Formatters
import com.example.financetracker.presentation.report.MonthlyReportData

@Composable
fun SpendingTrendChart(
    report: MonthlyReportData,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableIntStateOf(0) } // 0: Mingguan, 1: Harian
    var selectedBarIndex by remember(report.month, mode) { mutableStateOf<Int?>(null) }

    val bars = remember(report, mode) {
        if (mode == 0) {
            report.weeklyPoints.map {
                TrendBarItem(
                    shortLabel = it.label,
                    detailLabel = "${it.label} (${it.rangeLabel})",
                    amount = it.amount,
                    txCount = it.transactionCount
                )
            }
        } else {
            report.dailyPoints.map {
                TrendBarItem(
                    shortLabel = if (it.day == 1 || it.day % 5 == 0 || it.day == report.dailyPoints.size) it.day.toString() else "",
                    detailLabel = Formatters.formatDate(it.dateString),
                    amount = it.amount,
                    txCount = it.transactionCount
                )
            }
        }
    }

    val maxAmount = remember(bars) {
        bars.maxOfOrNull { it.amount }?.takeIf { it > 0.0 } ?: 1.0
    }
    val peakIndex = remember(bars) {
        bars.withIndex().filter { it.value.amount > 0.0 }.maxByOrNull { it.value.amount }?.index
    }

    val activeBar = selectedBarIndex?.let { bars.getOrNull(it) }
        ?: peakIndex?.let { bars.getOrNull(it) }

    FintechCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Tren Pengeluaran",
                    style = FintechTypography.titleLarge,
                    color = FintechColors.TextPrimary
                )
                Text(
                    text = if (mode == 0) "Akumulasi per minggu" else "Pengeluaran harian (Tgl 1–${report.dailyPoints.size})",
                    style = FintechTypography.bodySmall,
                    color = FintechColors.TextSecondary
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(FintechColors.SurfaceSubtle)
                    .padding(3.dp)
            ) {
                listOf(0 to "Mingguan", 1 to "Harian").forEach { (idx, title) ->
                    val isSelected = mode == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) FintechColors.Surface else FintechColors.SurfaceSubtle)
                            .clickable { mode = idx }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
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

        Spacer(modifier = Modifier.height(10.dp))

        if (activeBar != null && report.totalSpent > 0.0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(FintechColors.PrimaryLight)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${activeBar.detailLabel} • ${Formatters.formatCurrency(activeBar.amount)} (${activeBar.txCount} transaksi)",
                    style = FintechTypography.labelSmall,
                    color = FintechColors.Primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (report.totalSpent <= 0.0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada tren pengeluaran di bulan ini.",
                    style = FintechTypography.bodyMedium,
                    color = FintechColors.TextSecondary
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                // Y-axis labels
                Column(
                    modifier = Modifier
                        .height(144.dp)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = Formatters.formatCompactCurrency(maxAmount),
                        style = FintechTypography.labelSmall,
                        color = FintechColors.TextMuted
                    )
                    Text(
                        text = Formatters.formatCompactCurrency(maxAmount / 2.0),
                        style = FintechTypography.labelSmall,
                        color = FintechColors.TextMuted
                    )
                    Text(
                        text = "0",
                        style = FintechTypography.labelSmall,
                        color = FintechColors.TextMuted
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                            .pointerInput(bars) {
                                detectTapGestures { offset ->
                                    if (bars.isNotEmpty() && size.width > 0) {
                                        val slotWidth = size.width.toFloat() / bars.size
                                        val tappedIdx = (offset.x / slotWidth)
                                            .toInt()
                                            .coerceIn(0, bars.lastIndex)
                                        selectedBarIndex = if (selectedBarIndex == tappedIdx) null else tappedIdx
                                    }
                                }
                            }
                    ) {
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        listOf(0f, 0.5f, 1f).forEach { fraction ->
                            val lineY = size.height * fraction
                            drawLine(
                                color = FintechColors.BorderHairline,
                                start = Offset(0f, lineY),
                                end = Offset(size.width, lineY),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = if (fraction < 1f) dashEffect else null
                            )
                        }

                        val count = bars.size.coerceAtLeast(1)
                        val slotW = size.width / count
                        val barW = if (mode == 0) {
                            (slotW * 0.48f).coerceAtMost(32.dp.toPx())
                        } else {
                            (slotW * 0.65f).coerceAtLeast(3.dp.toPx())
                        }
                        val corner = if (mode == 0) 6.dp.toPx() else 2.dp.toPx()

                        bars.forEachIndexed { idx, item ->
                            val ratio = (item.amount / maxAmount).toFloat().coerceIn(0f, 1f)
                            val barH = if (item.amount > 0.0) {
                                (size.height * ratio).coerceAtLeast(4.dp.toPx())
                            } else {
                                0f
                            }
                            if (barH > 0f) {
                                val left = idx * slotW + (slotW - barW) / 2f
                                val top = size.height - barH
                                val barColor = when {
                                    selectedBarIndex == idx -> FintechColors.PrimaryDark
                                    idx == peakIndex -> FintechColors.OutflowRed
                                    else -> FintechColors.Primary
                                }
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(left, top),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(corner, corner)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        bars.forEach { item ->
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.shortLabel.isNotEmpty()) {
                                    Text(
                                        text = item.shortLabel,
                                        style = FintechTypography.labelSmall,
                                        color = FintechColors.TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Insight strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(FintechColors.SurfaceSubtle)
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "Rata-rata / Hari",
                        style = FintechTypography.bodySmall,
                        color = FintechColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = Formatters.formatCurrency(report.averageDailySpending),
                        style = FintechTypography.titleMedium,
                        color = FintechColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(FintechColors.SurfaceSubtle)
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "Puncak Belanja",
                        style = FintechTypography.bodySmall,
                        color = FintechColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = report.peakSpendingDay?.let {
                            "${Formatters.formatDate(it.dateString).substringBeforeLast(" ")} • ${Formatters.formatCompactCurrency(it.amount)}"
                        } ?: "-",
                        style = FintechTypography.titleMedium,
                        color = FintechColors.OutflowRed,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private data class TrendBarItem(
    val shortLabel: String,
    val detailLabel: String,
    val amount: Double,
    val txCount: Int
)
