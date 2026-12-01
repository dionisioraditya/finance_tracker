package com.example.financetracker.presentation.report.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.financetracker.core.designsystem.FintechColors
import com.example.financetracker.core.designsystem.FintechTypography
import com.example.financetracker.core.designsystem.components.FintechCard
import com.example.financetracker.core.util.Formatters
import com.example.financetracker.presentation.report.MonthlyReportData
import kotlin.math.max

@Composable
fun BudgetVsActualBarChart(
    report: MonthlyReportData,
    modifier: Modifier = Modifier
) {
    var animateIn by remember(report.month) { mutableStateOf(false) }

    LaunchedEffect(report.month, report.categorySummaries) {
        animateIn = true
    }

    val widthScale by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = tween(durationMillis = 600),
        label = "bar_scale"
    )

    val globalMax = remember(report.categorySummaries) {
        report.categorySummaries
            .maxOfOrNull { max(it.allocatedAmount, it.spentAmount) }
            ?.takeIf { it > 0.0 } ?: 1.0
    }

    FintechCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 16.dp
    ) {
        Text(
            text = "Budget vs Realisasi",
            style = FintechTypography.titleLarge,
            color = FintechColors.TextPrimary
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot(color = FintechColors.TextMuted.copy(alpha = 0.55f), label = "Budget")
            LegendDot(color = FintechColors.Primary, label = "Terpakai")
            LegendDot(color = FintechColors.OutflowRed, label = "Overbudget")
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (report.categorySummaries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada alokasi atau pengeluaran kategori di bulan ini.",
                    style = FintechTypography.bodyMedium,
                    color = FintechColors.TextSecondary
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                report.categorySummaries.forEach { row ->
                    val budgetFraction = ((row.allocatedAmount / globalMax).toFloat().coerceIn(0f, 1f)) * widthScale
                    val actualFraction = ((row.spentAmount / globalMax).toFloat().coerceIn(0f, 1f)) * widthScale
                    val actualColor = if (row.isOverBudget) FintechColors.OutflowRed else FintechColors.Primary

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.categoryName,
                                style = FintechTypography.titleMedium,
                                color = FintechColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (row.isOverBudget) FintechColors.OutflowRedBg else FintechColors.PrimaryLight
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${row.budgetUsagePercent.toInt()}%",
                                    style = FintechTypography.labelSmall,
                                    color = if (row.isOverBudget) FintechColors.OutflowRed else FintechColors.Primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Budget bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(FintechColors.SurfaceSubtle)
                            ) {
                                if (budgetFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(budgetFraction.coerceAtLeast(0.02f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(FintechColors.TextMuted.copy(alpha = 0.55f))
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = Formatters.formatCompactCurrency(row.allocatedAmount),
                                style = FintechTypography.labelSmall,
                                color = FintechColors.TextSecondary,
                                modifier = Modifier.width(54.dp),
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Actual spent bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(FintechColors.SurfaceSubtle)
                            ) {
                                if (actualFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(actualFraction.coerceAtLeast(0.02f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(actualColor)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = Formatters.formatCompactCurrency(row.spentAmount),
                                style = FintechTypography.labelSmall,
                                color = actualColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(54.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = FintechTypography.labelSmall,
            color = FintechColors.TextSecondary
        )
    }
}
