package com.example.financetracker.presentation.report.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.financetracker.core.designsystem.FintechColors
import com.example.financetracker.core.designsystem.FintechTypography
import com.example.financetracker.core.designsystem.components.FintechCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportReportSheet(
    sheetState: SheetState,
    monthLabel: String,
    isExporting: Boolean,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onSaveCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FintechColors.Background,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "Export Laporan Bulanan",
                    style = FintechTypography.headlineMedium,
                    color = FintechColors.TextPrimary
                )
                Text(
                    text = "Periode $monthLabel",
                    style = FintechTypography.bodyMedium,
                    color = FintechColors.TextSecondary
                )
            }

            if (isExporting) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = FintechColors.Primary,
                    trackColor = FintechColors.PrimaryLight
                )
            }

            ExportOptionCard(
                icon = Icons.Rounded.PictureAsPdf,
                iconBg = FintechColors.OutflowRedBg,
                iconTint = FintechColors.OutflowRed,
                title = "Dokumen PDF (.pdf)",
                subtitle = "Ringkasan KPI, grafik donut & bar, serta tabel lengkap",
                enabled = !isExporting,
                onSave = onSavePdf,
                onShare = onSharePdf
            )

            ExportOptionCard(
                icon = Icons.Rounded.TableChart,
                iconBg = FintechColors.InflowGreenBg,
                iconTint = FintechColors.InflowGreen,
                title = "Spreadsheet CSV (.csv)",
                subtitle = "Data tabel kategori & transaksi untuk Excel / Google Sheets",
                enabled = !isExporting,
                onSave = onSaveCsv,
                onShare = onShareCsv
            )
        }
    }
}

@Composable
private fun ExportOptionCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    FintechCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = FintechTypography.titleMedium,
                    color = FintechColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = FintechTypography.bodySmall,
                    color = FintechColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSave,
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Simpan", style = FintechTypography.labelMedium)
            }

            Button(
                onClick = onShare,
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FintechColors.Primary),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Bagikan", style = FintechTypography.labelMedium)
            }
        }
    }
}
