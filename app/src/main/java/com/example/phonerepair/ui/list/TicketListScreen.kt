package com.example.phonerepair.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.phonerepair.data.NetworkTestMode
import com.example.phonerepair.data.TicketSort
import com.example.phonerepair.model.RepairTicket
import com.example.phonerepair.model.TicketStatus
import com.example.phonerepair.ui.CreateTicketDialog
import com.example.phonerepair.ui.formatFetchedAt
import com.example.phonerepair.ui.theme.DangerRed
import com.example.phonerepair.ui.theme.MutedGray
import com.example.phonerepair.ui.theme.PrimaryBlue
import com.example.phonerepair.ui.theme.ReadyGreen
import com.example.phonerepair.ui.theme.TextSecondary
import com.example.phonerepair.ui.theme.WarningAmber

@Composable
fun TicketListScreen(
    state: TicketListUiState,
    onOpenTicket: (String) -> Unit,
    onAdd: (deviceName: String, catalogId: String?) -> Unit,
    onDelete: (String) -> Unit,
    onRetryCatalog: () -> Unit,
    onStatusFilter: (TicketStatus?) -> Unit,
    onWarrantyOnly: (Boolean) -> Unit,
    onSort: (TicketSort) -> Unit,
    onTestMode: (NetworkTestMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Сервисный центр",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Заявок на экране: ${state.tickets.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                CatalogBanner(state = state, onRetry = onRetryCatalog)
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "Фильтр", fontWeight = FontWeight.SemiBold)
                FilterRow(state = state, onStatusFilter = onStatusFilter, onWarrantyOnly = onWarrantyOnly)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Сортировка", fontWeight = FontWeight.SemiBold)
                SortRow(state = state, onSort = onSort)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Проверка сети", fontWeight = FontWeight.SemiBold)
                TestModeRow(state = state, onTestMode = onTestMode)
                Spacer(modifier = Modifier.height(12.dp))
            }
            if (state.tickets.isEmpty()) {
                item {
                    Text(
                        text = "По этому фильтру заявок нет.",
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(state.tickets, key = { it.id }) { ticket ->
                    TicketListItem(
                        ticket = ticket,
                        onClick = { onOpenTicket(ticket.id) },
                        onDelete = { onDelete(ticket.id) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Добавить заявку")
        }
    }

    if (showAddDialog) {
        CreateTicketDialog(
            catalog = state.catalog,
            catalogFetchedAt = state.catalogFetchedAt,
            catalogRefreshing = state.catalogRefreshing,
            catalogError = state.catalogError,
            onRetryCatalog = onRetryCatalog,
            onConfirm = { name, catalogId ->
                onAdd(name, catalogId)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun CatalogBanner(state: TicketListUiState, onRetry: () -> Unit) {
    val fetchedAt = state.catalogFetchedAt
    val text = when {
        state.catalogRefreshing && fetchedAt == null -> "Загружаем каталог поставщика..."
        fetchedAt != null && state.catalogError ->
            "Сервер недоступен. Показан каталог от ${formatFetchedAt(fetchedAt)}, он может устареть."
        fetchedAt != null ->
            "Каталог поставщика от ${formatFetchedAt(fetchedAt)}. Без сети используется эта копия, она может устареть."
        state.catalogError -> "Каталог ещё не сохранён, сервер недоступен."
        else -> "Каталог поставщика ещё не загружен."
    }
    Text(text = text, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
    if (state.catalogError) {
        androidx.compose.material3.TextButton(onClick = onRetry) {
            Text("Повторить загрузку")
        }
    }
}

@Composable
private fun FilterRow(
    state: TicketListUiState,
    onStatusFilter: (TicketStatus?) -> Unit,
    onWarrantyOnly: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = state.statusFilter == null && !state.warrantyOnly,
            onClick = {
                onStatusFilter(null)
                onWarrantyOnly(false)
            },
            label = { Text("Все") }
        )
        TicketStatus.entries.forEach { status ->
            FilterChip(
                selected = state.statusFilter == status,
                onClick = { onStatusFilter(if (state.statusFilter == status) null else status) },
                label = { Text(status.shortTitle()) }
            )
        }
        FilterChip(
            selected = state.warrantyOnly,
            onClick = { onWarrantyOnly(!state.warrantyOnly) },
            label = { Text("Гарантия") }
        )
    }
}

@Composable
private fun SortRow(state: TicketListUiState, onSort: (TicketSort) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = state.sort == TicketSort.NUMBER,
            onClick = { onSort(TicketSort.NUMBER) },
            label = { Text("По номеру") }
        )
        FilterChip(
            selected = state.sort == TicketSort.SEVERITY,
            onClick = { onSort(TicketSort.SEVERITY) },
            label = { Text("По сложности") }
        )
        FilterChip(
            selected = state.sort == TicketSort.ESTIMATE,
            onClick = { onSort(TicketSort.ESTIMATE) },
            label = { Text("По смете") }
        )
    }
}

@Composable
private fun TestModeRow(state: TicketListUiState, onTestMode: (NetworkTestMode) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TestChip("Обычный", NetworkTestMode.NORMAL, state.testMode, onTestMode)
        TestChip("Медленно", NetworkTestMode.SLOW, state.testMode, onTestMode)
        TestChip("Ошибка сервера", NetworkTestMode.SERVER_ERROR, state.testMode, onTestMode)
        TestChip("Нет сети", NetworkTestMode.OFFLINE, state.testMode, onTestMode)
    }
}

@Composable
private fun TestChip(
    label: String,
    mode: NetworkTestMode,
    selected: NetworkTestMode,
    onTestMode: (NetworkTestMode) -> Unit
) {
    FilterChip(
        selected = selected == mode,
        onClick = { onTestMode(mode) },
        label = { Text(label) }
    )
}

@Composable
private fun TicketListItem(
    ticket: RepairTicket,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = statusAccent(ticket)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(96.dp)
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp)
            ) {
                Text(
                    text = ticket.ticketNumber,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                Text(
                    text = ticket.deviceName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (ticket.clientPhone.isNotBlank()) {
                    Text(text = ticket.clientPhone, color = TextSecondary)
                }
                Spacer(modifier = Modifier.height(4.dp))
                StatusChip(ticket = ticket, accent = accent)
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Удалить",
                    tint = DangerRed
                )
            }
        }
    }
}

@Composable
private fun StatusChip(ticket: RepairTicket, accent: Color) {
    Text(
        text = ticket.statusTitle,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .background(accent, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

private fun statusAccent(ticket: RepairTicket): Color {
    return when {
        ticket.status == TicketStatus.WAITING_PARTS -> WarningAmber
        ticket.status == TicketStatus.READY -> ReadyGreen
        ticket.status == TicketStatus.REJECTED -> DangerRed
        ticket.status == TicketStatus.ISSUED -> MutedGray
        ticket.status == TicketStatus.REPAIRING -> PrimaryBlue
        ticket.status == TicketStatus.DIAGNOSING -> PrimaryBlue
        else -> Color(0xFF94A3B8)
    }
}

private fun TicketStatus.shortTitle(): String = when (this) {
    TicketStatus.NEW -> "Новые"
    TicketStatus.DIAGNOSING -> "Диагностика"
    TicketStatus.WAITING_PARTS -> "Запчасти"
    TicketStatus.REPAIRING -> "Ремонт"
    TicketStatus.READY -> "Готово"
    TicketStatus.ISSUED -> "Выдан"
    TicketStatus.REJECTED -> "Отказ"
}
