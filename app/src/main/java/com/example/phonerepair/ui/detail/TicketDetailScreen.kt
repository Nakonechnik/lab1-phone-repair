package com.example.phonerepair.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.phonerepair.data.RefreshResult
import com.example.phonerepair.model.RepairTicket
import com.example.phonerepair.model.TicketStatus
import com.example.phonerepair.ui.DeviceNameDialog
import com.example.phonerepair.ui.RepairSummaryCard
import com.example.phonerepair.ui.formatFetchedAt
import kotlinx.coroutines.flow.Flow
import com.example.phonerepair.ui.theme.DangerRed
import com.example.phonerepair.ui.theme.MutedGray
import com.example.phonerepair.ui.theme.ReadyGreen
import com.example.phonerepair.ui.theme.TextSecondary
import com.example.phonerepair.ui.theme.WarningAmber

@Composable
fun TicketDetailScreen(
    state: TicketDetailUiState,
    onBack: () -> Unit,
    onRenameDevice: (String) -> Unit,
    onUpdatePhone: (String) -> Unit,
    onRefreshSupplierInfo: () -> Unit,
    onStartDiagnostics: () -> Unit,
    onFinishDiagnostics: () -> Unit,
    onMarkPartsArrived: () -> Unit,
    onApproveByClient: () -> Unit,
    onPay: () -> Unit,
    onToggleWarranty: () -> Unit,
    onIncreaseSeverity: () -> Unit,
    onDecreaseSeverity: () -> Unit,
    onStartRepair: () -> Unit,
    onCompleteRepair: () -> Unit,
    onIssueToClient: () -> Unit,
    onReject: () -> Unit,
    onReset: () -> Unit,
    messages: Flow<String>,
    modifier: Modifier = Modifier
) {
    val snackbars = remember { SnackbarHostState() }
    LaunchedEffect(messages) {
        messages.collect { text -> snackbars.showSnackbar(text) }
    }
    Box(modifier = modifier.fillMaxSize()) {
        DetailContent(state = state, onBack = onBack, onRenameDevice = onRenameDevice, onUpdatePhone = onUpdatePhone, onRefreshSupplierInfo = onRefreshSupplierInfo, onStartDiagnostics = onStartDiagnostics, onFinishDiagnostics = onFinishDiagnostics, onMarkPartsArrived = onMarkPartsArrived, onApproveByClient = onApproveByClient, onPay = onPay, onToggleWarranty = onToggleWarranty, onIncreaseSeverity = onIncreaseSeverity, onDecreaseSeverity = onDecreaseSeverity, onStartRepair = onStartRepair, onCompleteRepair = onCompleteRepair, onIssueToClient = onIssueToClient, onReject = onReject, onReset = onReset)
        SnackbarHost(hostState = snackbars, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun DetailContent(
    state: TicketDetailUiState,
    onBack: () -> Unit,
    onRenameDevice: (String) -> Unit,
    onUpdatePhone: (String) -> Unit,
    onRefreshSupplierInfo: () -> Unit,
    onStartDiagnostics: () -> Unit,
    onFinishDiagnostics: () -> Unit,
    onMarkPartsArrived: () -> Unit,
    onApproveByClient: () -> Unit,
    onPay: () -> Unit,
    onToggleWarranty: () -> Unit,
    onIncreaseSeverity: () -> Unit,
    onDecreaseSeverity: () -> Unit,
    onStartRepair: () -> Unit,
    onCompleteRepair: () -> Unit,
    onIssueToClient: () -> Unit,
    onReject: () -> Unit,
    onReset: () -> Unit
) {
    val ticket = state.ticket
    if (!state.loaded) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = "Открываем заявку...")
        }
        return
    }
    if (ticket == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            RepairSummaryCard(summary = state.summary)
            Text(
                text = "Этой заявки больше нет",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Её изменили или удалили. Вернитесь к списку.",
                color = TextSecondary
            )
            OutlinedButton(onClick = onBack) {
                Text("Назад к списку")
            }
        }
        return
    }

    val screenBg = screenBackground(ticket)
    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var phoneDraft by rememberSaveable(ticket.clientPhone) { mutableStateOf(ticket.clientPhone) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад"
                )
            }
            Column {
                Text(
                    text = "Карточка заявки",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = ticket.ticketNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        RepairSummaryCard(summary = state.summary)
        Spacer(modifier = Modifier.height(12.dp))
        StatusBanner(ticket)
        Spacer(modifier = Modifier.height(12.dp))
        TicketInfoCard(
            ticket = ticket,
            canRename = ticket.canRenameDevice,
            onNameClick = { showRenameDialog = true }
        )
        Spacer(modifier = Modifier.height(12.dp))
        SupplierInfoCard(
            state = state.supplierInfo,
            onRefresh = onRefreshSupplierInfo
        )
        if (state.handover != null) {
            Spacer(modifier = Modifier.height(12.dp))
            HandoverCard(issuedAt = state.handover.issuedAt)
        }
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Свойства",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        PropertyRow("Сложность повреждения", "${ticket.severity} / 5")
        PropertyRow("Диагностика", yesNo(ticket.diagnosticsDone))
        PropertyRow("Запчасти на складе", yesNo(ticket.partsInStock))
        PropertyRow("Согласие клиента", yesNo(ticket.clientApproved))
        PropertyRow("Оплачено", yesNo(ticket.isPaid))
        PropertyRow("Гарантийный ремонт", yesNo(ticket.isWarranty))
        PropertyRow("Смета", if (ticket.estimateRub > 0) "${ticket.estimateRub} руб." else "-")
        if (ticket.canEditPhone) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = phoneDraft,
                onValueChange = { phoneDraft = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Телефон клиента") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )
            OutlinedButton(
                onClick = { onUpdatePhone(phoneDraft) },
                enabled = phoneDraft.trim() != ticket.clientPhone,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Сохранить телефон")
            }
        } else {
            PropertyRow("Телефон клиента", ticket.clientPhone.ifBlank { "-" })
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Действия",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (ticket.status == TicketStatus.NEW) {
            SeverityControls(
                severity = ticket.severity,
                enabled = ticket.canChangeSeverity,
                onMinus = onDecreaseSeverity,
                onPlus = onIncreaseSeverity
            )
            Spacer(modifier = Modifier.height(8.dp))
            ActionButton(
                text = if (ticket.isWarranty) "Снять гарантию" else "Гарантийный ремонт",
                enabled = ticket.canToggleWarranty,
                onClick = onToggleWarranty
            )
        }

        ActionButton(
            text = "Начать диагностику",
            enabled = ticket.canStartDiagnostics,
            onClick = onStartDiagnostics
        )
        ActionButton(
            text = "Завершить диагностику",
            enabled = ticket.canFinishDiagnostics,
            onClick = onFinishDiagnostics
        )
        ActionButton(
            text = "Запчасти поступили",
            enabled = ticket.canMarkPartsArrived,
            onClick = onMarkPartsArrived
        )
        ActionButton(
            text = "Клиент согласовал смету",
            enabled = ticket.canApprove,
            onClick = onApproveByClient
        )
        ActionButton(
            text = "Оплатить ремонт",
            enabled = ticket.canPay,
            onClick = onPay
        )
        ActionButton(
            text = "Начать ремонт",
            enabled = ticket.canStartRepair,
            onClick = onStartRepair
        )
        ActionButton(
            text = "Завершить ремонт",
            enabled = ticket.canCompleteRepair,
            onClick = onCompleteRepair
        )
        ActionButton(
            text = "Выдать устройство",
            enabled = ticket.canIssue,
            onClick = onIssueToClient
        )
        ActionButton(
            text = "Отклонить заявку",
            enabled = ticket.canReject,
            onClick = onReject,
            containerColor = DangerRed
        )

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onReset,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Сбросить в исходное состояние")
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showRenameDialog) {
        DeviceNameDialog(
            title = "Название устройства",
            initialName = ticket.deviceName,
            confirmLabel = "Сохранить",
            onConfirm = { name ->
                onRenameDevice(name)
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false }
        )
    }
}

@Composable
private fun StatusBanner(ticket: RepairTicket) {
    val (bg, fg, message) = when {
        ticket.status == TicketStatus.WAITING_PARTS -> Triple(
            WarningAmber,
            Color.White,
            waitingPartsMessage(ticket)
        )
        ticket.status == TicketStatus.DIAGNOSING && ticket.diagnosticsDone -> Triple(
            PrimaryBlueBanner,
            Color.White,
            readyAfterDiagnosticsMessage(ticket)
        )
        ticket.status == TicketStatus.READY -> Triple(
            ReadyGreen,
            Color.White,
            "Устройство отремонтировано и готово к выдаче."
        )
        ticket.status == TicketStatus.REJECTED -> Triple(
            DangerRed,
            Color.White,
            "Заявка отклонена. Доступно только действие сброса."
        )
        ticket.status == TicketStatus.ISSUED -> Triple(
            MutedGray,
            Color.White,
            "Работа по заявке завершена. Устройство выдано клиенту."
        )
        ticket.status == TicketStatus.REPAIRING -> Triple(
            PrimaryBlueBanner,
            Color.White,
            "Идёт ремонт. Условия ремонта менять нельзя, телефон клиента можно обновить."
        )
        else -> Triple(
            Color(0xFFE2E8F0),
            Color(0xFF0F172A),
            ticket.statusTitle
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = ticket.statusTitle,
                color = fg,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                color = fg,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun waitingPartsMessage(ticket: RepairTicket): String {
    val missing = buildList {
        if (!ticket.partsInStock) add("запчасти")
        if (!ticket.clientApproved) add("согласие клиента")
        if (!ticket.isPaid && !ticket.isWarranty) add("оплата или гарантия")
    }
    return "Ремонт нельзя начать, пока нет: ${missing.joinToString(", ")}."
}

private fun readyAfterDiagnosticsMessage(ticket: RepairTicket): String {
    val missing = buildList {
        if (!ticket.clientApproved) add("согласие клиента")
        if (!ticket.isPaid && !ticket.isWarranty) add("оплата или гарантия")
    }
    return if (missing.isEmpty()) {
        "Запчасти на складе, условия выполнены. Можно начинать ремонт."
    } else {
        "Запчасти уже на складе. Не хватает: ${missing.joinToString(" и ")}."
    }
}

private val PrimaryBlueBanner = Color(0xFF1D4ED8)

private fun RefreshResult.savedCopyMessage(): String = when (this) {
    RefreshResult.SAVE_FAILED ->
        "Сервер ответил, но сохранить характеристики на устройстве не удалось. Показана прошлая копия."
    else -> "Сервер недоступен, показана сохранённая копия."
}

private fun RefreshResult.missingCopyMessage(): String = when (this) {
    RefreshResult.SAVE_FAILED ->
        "Сервер ответил, но сохранить характеристики на устройстве не удалось."
    else -> "Не удалось загрузить данные поставщика, сохранённой копии ещё нет."
}

@Composable
private fun HandoverCard(issuedAt: Long) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Акт выдачи",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Устройство выдано ${formatFetchedAt(issuedAt)}. Запись акта и статус заявки сохраняются вместе.",
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun SupplierInfoCard(
    state: SupplierInfoUiState,
    onRefresh: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Данные поставщика",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            when (state) {
                SupplierInfoUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Загружаем характеристики с сервера...")
                    }
                }
                is SupplierInfoUiState.Content -> {
                    Text(
                        text = state.details.title,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = state.details.specs,
                        color = TextSecondary
                    )
                    Text(
                        text = "Последнее обновление: ${formatFetchedAt(state.fetchedAt)}. Данные поставщика могут быть устаревшими.",
                        color = TextSecondary
                    )
                    if (state.problem != null) {
                        Text(
                            text = state.problem.savedCopyMessage(),
                            color = DangerRed
                        )
                    }
                    if (state.refreshing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text("Обновляем с сервера...")
                        }
                    } else {
                        OutlinedButton(onClick = onRefresh) {
                            Text("Обновить с сервера")
                        }
                    }
                }
                SupplierInfoUiState.MissingLink -> {
                    Text(
                        text = "Заявка не привязана к каталогу. Действия по ремонту доступны офлайн.",
                        color = TextSecondary
                    )
                }
                is SupplierInfoUiState.Error -> {
                    Text(text = state.result.missingCopyMessage())
                    Button(onClick = onRefresh) {
                        Text("Повторить")
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketInfoCard(
    ticket: RepairTicket,
    canRename: Boolean,
    onNameClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = ticket.ticketNumber,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Text(
                text = ticket.deviceName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = if (canRename) {
                    Modifier.clickable(onClick = onNameClick)
                } else {
                    Modifier
                }
            )
            if (canRename) {
                Text(
                    text = "Нажмите на название, чтобы изменить",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = TextSecondary)
        Text(text = value, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SeverityControls(
    severity: Int,
    enabled: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Сложность повреждения")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            OutlinedButton(onClick = onMinus, enabled = enabled && severity > 1) {
                Text("-")
            }
            Text(
                text = "$severity",
                modifier = Modifier.padding(horizontal = 16.dp),
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = onPlus, enabled = enabled && severity < 5) {
                Text("+")
            }
        }
    }
}

@Composable
private fun ActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.primary
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            disabledContainerColor = Color(0xFFCBD5E1),
            disabledContentColor = Color(0xFF64748B)
        )
    ) {
        Text(text)
    }
}

private fun screenBackground(ticket: RepairTicket): Color {
    return when {
        ticket.status == TicketStatus.REJECTED -> Color(0xFFFEE2E2)
        ticket.status == TicketStatus.READY -> Color(0xFFDCFCE7)
        ticket.status == TicketStatus.WAITING_PARTS -> Color(0xFFFEF3C7)
        ticket.status == TicketStatus.ISSUED -> Color(0xFFE5E7EB)
        ticket.status == TicketStatus.REPAIRING -> Color(0xFFDBEAFE)
        ticket.status == TicketStatus.DIAGNOSING && ticket.diagnosticsDone -> Color(0xFFDBEAFE)
        else -> Color(0xFFF8FAFC)
    }
}

private fun yesNo(value: Boolean): String = if (value) "да" else "нет"
