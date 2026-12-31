package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceCategories
import com.example.data.FinanceEntry
import com.example.data.Formatters
import com.example.data.TransactionType
import com.example.data.UcuyRepository
import com.example.data.UiState
import com.example.ui.theme.LocalUcuyColors

private enum class FinancePeriod(val label: String) {
    BULAN_INI("Bulan Ini"),
    MINGGU_INI("Minggu Ini"),
    SEMUA("Semua")
}

@Composable
fun FinanceScreen(
    state: UiState<List<FinanceEntry>>,
    isExpanded: Boolean = false,
    onEditTransaction: (FinanceEntry) -> Unit
) {
    var period by remember { mutableStateOf(FinancePeriod.BULAN_INI) }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = if (isExpanded) 1180.dp else 760.dp)
            .padding(horizontal = if (isExpanded) 24.dp else 20.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Keuangan",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(14.dp))

        when (state) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is UiState.Error -> ErrorStateBox(message = state.message)

            is UiState.Success -> {
                val periodEntries = remember(state.data, period) {
                    when (period) {
                        FinancePeriod.BULAN_INI -> {
                            val start = Formatters.startOfCurrentMonthMillis()
                            state.data.filter { it.occurredAtMillis >= start }
                        }
                        FinancePeriod.MINGGU_INI -> {
                            val start = Formatters.startOfCurrentWeekMillis()
                            state.data.filter { it.occurredAtMillis >= start }
                        }
                        FinancePeriod.SEMUA -> state.data
                    }
                }

                val totalIncome = remember(periodEntries) {
                    periodEntries.filter { it.parsedType == TransactionType.MASUK }.sumOf { it.amount }
                }
                val totalExpense = remember(periodEntries) {
                    periodEntries.filter { it.parsedType == TransactionType.KELUAR }.sumOf { it.amount }
                }
                val balance = totalIncome - totalExpense

                val displayedEntries = remember(periodEntries, typeFilter) {
                    if (typeFilter == null) periodEntries
                    else periodEntries.filter { it.parsedType == typeFilter }
                }

                val filtersRow: @Composable () -> Unit = {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        items(FinancePeriod.entries) { p ->
                            FilterChip(
                                selected = period == p,
                                onClick = { period = p },
                                label = { Text(p.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                        item { Spacer(modifier = Modifier.width(4.dp)) }
                        item {
                            FilterChip(
                                selected = typeFilter == TransactionType.MASUK,
                                onClick = {
                                    typeFilter = if (typeFilter == TransactionType.MASUK) null
                                    else TransactionType.MASUK
                                },
                                label = { Text("Masuk") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = typeFilter == TransactionType.KELUAR,
                                onClick = {
                                    typeFilter = if (typeFilter == TransactionType.KELUAR) null
                                    else TransactionType.KELUAR
                                },
                                label = { Text("Keluar") }
                            )
                        }
                    }
                }

                if (isExpanded) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(0.44f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BalanceHeroCard(
                                periodLabel = period.label,
                                balance = balance,
                                income = totalIncome,
                                expense = totalExpense
                            )
                            filtersRow()
                        }

                        Column(modifier = Modifier.weight(0.56f)) {
                            Text(
                                text = "RIWAYAT TRANSAKSI (${displayedEntries.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                            )
                            if (displayedEntries.isEmpty()) {
                                EmptyStateBox(
                                    icon = Icons.Outlined.AccountBalanceWallet,
                                    title = stringResource(R.string.empty_finance_title),
                                    subtitle = stringResource(R.string.empty_finance_subtitle)
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 104.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(displayedEntries, key = { it.id }) { entry ->
                                        TransactionCard(
                                            entry = entry,
                                            onClick = { onEditTransaction(entry) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 104.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "balance_hero") {
                            BalanceHeroCard(
                                periodLabel = period.label,
                                balance = balance,
                                income = totalIncome,
                                expense = totalExpense
                            )
                        }
                        item(key = "filters") { filtersRow() }

                        if (displayedEntries.isEmpty()) {
                            item(key = "empty") {
                                Box(modifier = Modifier.height(260.dp)) {
                                    EmptyStateBox(
                                        icon = Icons.Outlined.AccountBalanceWallet,
                                        title = stringResource(R.string.empty_finance_title),
                                        subtitle = stringResource(R.string.empty_finance_subtitle)
                                    )
                                }
                            }
                        } else {
                            items(displayedEntries, key = { it.id }) { entry ->
                                TransactionCard(
                                    entry = entry,
                                    onClick = { onEditTransaction(entry) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceHeroCard(
    periodLabel: String,
    balance: Long,
    income: Long,
    expense: Long
) {
    val totalFlow = (income + expense).coerceAtLeast(1L)
    val incomeRatio = (income.toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)

    val heroBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.86f)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(heroBrush)
            .padding(22.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Saldo Bersih • $periodLabel",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = (if (balance < 0) "- " else "") + Formatters.formatRupiah(kotlin.math.abs(balance)),
                style = MaterialTheme.typography.displayMedium.copy(
                    color = MaterialTheme.colorScheme.onPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Ratio bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f))
            ) {
                if (income + expense > 0) {
                    Box(
                        modifier = Modifier
                            .weight(incomeRatio.coerceAtLeast(0.01f))
                            .height(6.dp)
                            .background(Color(0xFF9EE5C0))
                    )
                    Box(
                        modifier = Modifier
                            .weight((1f - incomeRatio).coerceAtLeast(0.01f))
                            .height(6.dp)
                            .background(Color(0xFFF5B7B1))
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            tint = Color(0xFF9EE5C0),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Pemasukan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = Formatters.formatRupiah(income),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = Color(0xFFF5B7B1),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Pengeluaran",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = Formatters.formatRupiah(expense),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionCard(
    entry: FinanceEntry,
    onClick: () -> Unit
) {
    val ucuyColors = LocalUcuyColors.current
    val isIncome = entry.parsedType == TransactionType.MASUK
    val accent = if (isIncome) ucuyColors.income else ucuyColors.expense
    val accentContainer = if (isIncome) ucuyColors.incomeContainer else ucuyColors.expenseContainer

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("finance_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accentContainer)
            ) {
                Icon(
                    imageVector = if (isIncome) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = if (isIncome) "Pemasukan" else "Pengeluaran",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${entry.category} • ${Formatters.formatShortDate(entry.occurredAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = (if (isIncome) "+ " else "- ") + Formatters.formatRupiah(entry.amount),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceEditorSheet(
    existingEntry: FinanceEntry?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, note: String, type: TransactionType, category: String, amount: Long, occurredAtMillis: Long) -> Unit,
    onDelete: (transactionId: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember(existingEntry) { mutableStateOf(existingEntry?.parsedType ?: TransactionType.KELUAR) }
    var amountText by remember(existingEntry) {
        mutableStateOf(if (existingEntry != null && existingEntry.amount > 0) existingEntry.amount.toString() else "")
    }
    var title by remember(existingEntry) { mutableStateOf(existingEntry?.title ?: "") }
    var note by remember(existingEntry) { mutableStateOf(existingEntry?.note ?: "") }
    var category by remember(existingEntry) {
        mutableStateOf(existingEntry?.category ?: if (type == TransactionType.MASUK) "Gaji" else "Makan")
    }

    val categories = if (type == TransactionType.MASUK) FinanceCategories.incomes else FinanceCategories.expenses
    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val canSave = title.isNotBlank() && parsedAmount in 1L..UcuyRepository.MAX_TX_AMOUNT && !isBusy

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (existingEntry == null) "Catat Transaksi" else "Edit Transaksi",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (existingEntry != null) {
                    IconButton(
                        onClick = { onDelete(existingEntry.id) },
                        modifier = Modifier.testTag("finance_editor_delete")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus transaksi",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { index, txType ->
                    SegmentedButton(
                        selected = type == txType,
                        onClick = {
                            type = txType
                            val validList = if (txType == TransactionType.MASUK) FinanceCategories.incomes
                            else FinanceCategories.expenses
                            if (category !in validList) category = validList.first()
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = TransactionType.entries.size
                        ),
                        modifier = Modifier.testTag("finance_type_${txType.name.lowercase()}")
                    ) {
                        Text(txType.label)
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(12)
                    amountText = digits
                },
                label = { Text("Nominal (Rupiah)") },
                prefix = { Text("Rp ") },
                supportingText = {
                    if (parsedAmount > 0) Text(Formatters.formatRupiah(parsedAmount))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("finance_amount_input")
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= UcuyRepository.MAX_TX_TITLE) title = it },
                label = { Text("Keterangan (mis. Makan siang)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("finance_title_input")
            )

            Text(
                text = "Kategori",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= UcuyRepository.MAX_TX_NOTE) note = it },
                label = { Text("Catatan tambahan (opsional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(
                        title,
                        note,
                        type,
                        category,
                        parsedAmount,
                        existingEntry?.occurredAtMillis ?: System.currentTimeMillis()
                    )
                },
                enabled = canSave,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("finance_editor_save")
            ) {
                Text(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
