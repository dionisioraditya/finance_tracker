package com.example.financetracker.presentation.report.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import java.util.Locale

@Composable
fun ReportDonutChart(
    report: MonthlyReportData,
    modifier: Modifier = Modifier
) {
    val spentCategories = remember(report.categorySummaries) {
        report.categorySummaries.filter { it.spentAmount > 0.0 }
    }
    var selectedCategoryId by remember(report.month) { mutableStateOf<String?>(null) }
    var animateIn by remember(report.month) { mutableStateOf(false) }

    LaunchedEffect(report.month, report.totalSpent) {
        animateIn = true
    }

    val sweepProgress by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = tween(durationMillis = 650),
        label = "donut_sweep"
    )

    val selectedCategory = spentCategories.find { it.categoryId == selectedCategoryId }

    FintechCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 16.dp
    ) {
        Text(
            text = "Proporsi Pengeluaran",
            style = FintechTypography.titleLarge,
            color = FintechColors.TextPrimary
        )
        Text(
            text = "Ketuk kategori untuk melihat detail",
            style = FintechTypography.bodySmall,
            color = FintechColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (report.totalSpent <= 0.0 || spentCategories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada pengeluaran tercatat di bulan ini.",
                    style = FintechTypography.bodyMedium,
                    color = FintechColors.TextSecondary
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(188.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(180.dp)) {
                        val baseStroke = 26.dp.toPx()
                        val highlightStroke = 32.dp.toPx()
                        val inset = highlightStroke / 2f
                        val arcSize = Size(size.width - highlightStroke, size.height - highlightStroke)

                        // Subtle base track
                        drawArc(
                            color = FintechColors.SurfaceSubtle,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = baseStroke)
                        )

                        var startAngle = -90f
                        spentCategories.forEach { cat ->
                            val rawSweep = ((cat.spentAmount / report.totalSpent) * 360.0).toFloat() * sweepProgress
                            val isSelected = cat.categoryId == selectedCategoryId
                            val gap = if (spentCategories.size > 1 && rawSweep > 3f) 1.5f else 0f
                            val catColor = CategoryIcons.getColor(cat.colorHex)
                            val drawColor = if (selectedCategoryId == null || isSelected) {
                                catColor
                            } else {
                                catColor.copy(alpha = 0.3f)
                            }
                            if (rawSweep > 0.3f) {
                                drawArc(
                                    color = drawColor,
                                    startAngle = startAngle + gap / 2f,
                                    sweepAngle = (rawSweep - gap).coerceAtLeast(0.5f),
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(
                                        width = if (isSelected) highlightStroke else baseStroke,
                                        cap = StrokeCap.Butt
                                    )
                                )
                            }
                            startAngle += rawSweep
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = selectedCategory?.categoryName ?: "Total Terpakai",
                            style = FintechTypography.labelSmall,
                            color = FintechColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = Formatters.formatCompactCurrency(
                                selectedCategory?.spentAmount ?: report.totalSpent
                            ),
                            style = FintechTypography.titleLarge,
                            color = FintechColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        if (selectedCategory != null) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.1f%%",
                                    selectedCategory.shareOfSpendingPercent
                                ),
                                style = FintechTypography.labelMedium,
                                color = CategoryIcons.getColor(selectedCategory.colorHex),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                spentCategories.forEach { cat ->
                    val isSelected = cat.categoryId == selectedCategoryId
                    val color = CategoryIcons.getColor(cat.colorHex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) color.copy(alpha = 0.1f) else FintechColors.SurfaceSubtle.copy(alpha = 0.55f)
                            )
                            .clickable {
                                selectedCategoryId = if (isSelected) null else cat.categoryId
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = cat.categoryName,
                                style = FintechTypography.bodyMedium,
                                color = FintechColors.TextPrimary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = String.format(Locale.US, "%.1f%%", cat.shareOfSpendingPercent),
                                style = FintechTypography.labelMedium,
                                color = FintechColors.TextSecondary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = Formatters.formatCurrency(cat.spentAmount),
                                style = FintechTypography.labelMedium,
                                color = FintechColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
