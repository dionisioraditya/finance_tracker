package com.example.financetracker.presentation.transaction

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.financetracker.core.designsystem.FintechColors
import com.example.financetracker.core.designsystem.FintechTypography
import com.example.financetracker.core.designsystem.components.FintechCard
import com.example.financetracker.core.designsystem.components.FintechTextField
import com.example.financetracker.core.designsystem.components.MetricBadge
import com.example.financetracker.core.designsystem.components.MetricBadgeType
import com.example.financetracker.core.designsystem.components.ScrollableGradientContainer
import com.example.financetracker.core.designsystem.components.rememberLazyListScrollOffsetTracker
import com.example.financetracker.core.util.Formatters
import com.example.financetracker.data.repository.FinanceRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionHistoryScreen(
    userId: Long,
    financeRepository: FinanceRepository,
    isActive: Boolean = true
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("ALL") } // ALL, MONTHLY, COLD_WALLET
    var selectedTransactionIds by remember { mutableStateOf(setOf<String>()) }
    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }

    val scrollTracker = rememberLazyListScrollOffsetTracker()
    val isSelectionMode = selectedTransactionIds.isNotEmpty()
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val allTransactions by financeRepository.getAllTransactions(userId).collectAsState(initial = emptyList())
    val categories by financeRepository.getCategories(userId).collectAsState(initial = emptyList())
    val categoryMap = categories.associateBy { it.id }

    // Intercept back gesture when in selection mode
    BackHandler(enabled = isSelectionMode) {
        selectedTransactionIds = emptySet()
    }

    val filtered = allTransactions.filter { tx ->
        val matchesSearch = tx.name.contains(searchQuery, ignoreCase = true) ||
            (tx.notes?.contains(searchQuery, ignoreCase = true) == true)
        val matchesFilter = when (filterType) {
            "MONTHLY" -> tx.walletType == "monthly_budget"
            "COLD_WALLET" -> tx.walletType == "cold_wallet"
            else -> true
        }
        matchesSearch && matchesFilter
    }

    ScrollableGradientContainer(
        scrollOffsetPx = { scrollTracker.scrollOffsetPx },
        isActiveForStatusBar = isActive,
        modifier = Modifier.nestedScroll(scrollTracker.nestedScrollConnection)
    ) {
        Scaffold(
            containerColor = Color.Transparent
        ) { innerPadding ->
            LazyColumn(
                state = scrollTracker.listState,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 90.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp)
            ) {
                // Header (scrolls with content & gradient)
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Riwayat Transaksi",
                        style = FintechTypography.headlineMedium,
                        color = FintechColors.TextInverse
                    )
                    Text(
                        text = "Daftar seluruh mutasi finansial tersimpan",
                        style = FintechTypography.bodyMedium,
                        color = FintechColors.TextInverse
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                // Search Input
                item {
                    FintechTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "Cari Transaksi",
                        placeholder = "Ketik nama atau catatan...",
                        leadingIcon = Icons.Rounded.Search
                    )
                }

                // Filter Pills
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
                    ) {
                        val filters = listOf(
                            "ALL" to "Semua",
                            "MONTHLY" to "Anggaran Bulanan",
                            "COLD_WALLET" to "Cold Wallet"
                        )

                        filters.forEach { (key, label) ->
                            val isSelected = filterType == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) FintechColors.Primary else FintechColors.SurfaceSubtle)
                                    .clickable { filterType = key }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = FintechTypography.labelSmall,
                                    color = if (isSelected) FintechColors.TextInverse else FintechColors.TextSecondary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tidak ada transaksi yang cocok",
                                style = FintechTypography.bodyMedium,
                                color = FintechColors.TextSecondary
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { tx ->
                        val isInflow = tx.transactionType == "external_inflow"
                        val categoryName = categoryMap[tx.categoryId]?.name
                            ?: if (tx.walletType == "cold_wallet") "Cold Wallet" else "Lainnya"
                        val isSelected = selectedTransactionIds.contains(tx.id)

                        FintechCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (isSelectionMode) {
                                            selectedTransactionIds = if (isSelected) {
                                                selectedTransactionIds - tx.id
                                            } else {
                                                selectedTransactionIds + tx.id
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedTransactionIds = if (isSelected) {
                                            selectedTransactionIds - tx.id
                                        } else {
                                            selectedTransactionIds + tx.id
                                        }
                                    }
                                ),
                            backgroundColor = if (isSelected) FintechColors.Primary.copy(alpha = 0.08f) else FintechColors.Surface,
                            borderColor = if (isSelected) FintechColors.Primary else FintechColors.BorderHairline,
                            contentPadding = 12.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AnimatedVisibility(visible = isSelectionMode) {
                                        Row {
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = { checked ->
                                                    selectedTransactionIds = if (checked) {
                                                        selectedTransactionIds + tx.id
                                                    } else {
                                                        selectedTransactionIds - tx.id
                                                    }
                                                },
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = FintechColors.Primary,
                                                    checkmarkColor = FintechColors.TextInverse
                                                )
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(if (isInflow) FintechColors.InflowGreenBg else FintechColors.OutflowRedBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isInflow) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                            contentDescription = null,
                                            tint = if (isInflow) FintechColors.InflowGreen else FintechColors.OutflowRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = tx.name,
                                            style = FintechTypography.titleMedium,
                                            color = FintechColors.TextPrimary
                                        )
                                        Text(
                                            text = "$categoryName • ${Formatters.formatDate(tx.transactionDate)}",
                                            style = FintechTypography.bodySmall,
                                            color = FintechColors.TextSecondary
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = (if (isInflow) "+ " else "- ") + Formatters.formatCurrency(tx.amount),
                                        style = FintechTypography.titleMedium,
                                        color = if (isInflow) FintechColors.InflowGreen else FintechColors.OutflowRed
                                    )
                                    MetricBadge(
                                        text = if (tx.isSynced) "Synced" else "Pending",
                                        type = if (tx.isSynced) MetricBadgeType.NEUTRAL else MetricBadgeType.WARNING
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }

        // Floating Contextual Action Bar overlay for Multi-Select mode
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = FintechColors.Surface,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedTransactionIds = emptySet() }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Batal seleksi",
                                tint = FintechColors.TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${selectedTransactionIds.size} dipilih",
                            style = FintechTypography.titleMedium,
                            color = FintechColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val allFilteredIds = filtered.map { it.id }.toSet()
                        val isAllSelected = allFilteredIds.isNotEmpty() && selectedTransactionIds.containsAll(allFilteredIds)

                        TextButton(
                            onClick = {
                                selectedTransactionIds = if (isAllSelected) emptySet() else allFilteredIds
                            }
                        ) {
                            Text(
                                text = if (isAllSelected) "Batal Semua" else "Pilih Semua",
                                style = FintechTypography.labelSmall,
                                color = FintechColors.Primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        IconButton(
                            onClick = { showDeleteConfirmationDialog = true }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Hapus yang dipilih",
                                tint = FintechColors.OutflowRed
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmationDialog = false },
            title = {
                Text(
                    text = "Hapus Transaksi?",
                    style = FintechTypography.titleLarge,
                    color = FintechColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = "Apakah Anda yakin ingin menghapus ${selectedTransactionIds.size} transaksi terpilih? Data yang dihapus akan ditandai terhapus dan disinkronkan ke server.",
                    style = FintechTypography.bodyMedium,
                    color = FintechColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toDelete = selectedTransactionIds.toList()
                        showDeleteConfirmationDialog = false
                        selectedTransactionIds = emptySet()
                        coroutineScope.launch {
                            financeRepository.deleteTransactions(toDelete)
                            launch { financeRepository.performSync() }
                        }
                    }
                ) {
                    Text(
                        text = "Hapus",
                        color = FintechColors.OutflowRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirmationDialog = false }
                ) {
                    Text(
                        text = "Batal",
                        color = FintechColors.TextSecondary
                    )
                }
            },
            containerColor = FintechColors.Surface,
            shape = RoundedCornerShape(20.dp)
        )
    }
}
