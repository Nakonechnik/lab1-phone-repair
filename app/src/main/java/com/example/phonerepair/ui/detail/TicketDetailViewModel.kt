package com.example.phonerepair.ui.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonerepair.data.CachedDevice
import com.example.phonerepair.data.HandoverAct
import com.example.phonerepair.data.RefreshResult
import com.example.phonerepair.data.RepairRepository
import com.example.phonerepair.model.DeviceDetails
import com.example.phonerepair.model.RepairSummary
import com.example.phonerepair.model.RepairTicket
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

sealed interface SupplierInfoUiState {
    data object Loading : SupplierInfoUiState
    data object MissingLink : SupplierInfoUiState
    data class Content(
        val details: DeviceDetails,
        val fetchedAt: Long,
        val refreshing: Boolean,
        val problem: RefreshResult?
    ) : SupplierInfoUiState

    data class Error(val result: RefreshResult) : SupplierInfoUiState
}

data class TicketDetailUiState(
    val ticket: RepairTicket? = null,
    val loaded: Boolean = false,
    val summary: RepairSummary = RepairSummary(),
    val handover: HandoverAct? = null,
    val supplierInfo: SupplierInfoUiState = SupplierInfoUiState.Loading
)

@HiltViewModel(assistedFactory = TicketDetailViewModel.Factory::class)
class TicketDetailViewModel @AssistedInject constructor(
    @Assisted private val ticketId: String,
    private val repo: RepairRepository
) : ViewModel() {
    var uiState by mutableStateOf(TicketDetailUiState())
        private set

    private val notices = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = notices.asSharedFlow()

    private var cachedDevice: CachedDevice? = null
    private var supplierRefreshing = false
    private var supplierProblem: RefreshResult? = null
    private var refreshJob: Job? = null

    @AssistedFactory
    interface Factory {
        fun create(ticketId: String): TicketDetailViewModel
    }

    init {
        viewModelScope.launch {
            repo.observeTicket(ticketId).collect { ticket ->
                uiState = uiState.copy(ticket = ticket, loaded = true)
                publishSupplier()
            }
        }
        viewModelScope.launch {
            repo.observeSummary().collect { summary ->
                uiState = uiState.copy(summary = summary)
            }
        }
        viewModelScope.launch {
            repo.observeHandover(ticketId).collect { handover ->
                uiState = uiState.copy(handover = handover)
            }
        }
        viewModelScope.launch {
            repo.observeCachedDevice(ticketId).collect { device ->
                cachedDevice = device
                publishSupplier()
            }
        }
        refreshSupplier()
    }

    fun onRefreshSupplierInfo() = refreshSupplier()

    fun startDiagnostics() = act("Диагностика начата") { repo.startDiagnostics(ticketId) }
    fun finishDiagnostics() = act("Диагностика завершена") { repo.finishDiagnostics(ticketId) }
    fun markPartsArrived() = act("Запчасти отмечены") { repo.markPartsArrived(ticketId) }
    fun approveByClient() = act("Клиент согласовал смету") { repo.approveByClient(ticketId) }
    fun pay() = act("Оплата сохранена") { repo.pay(ticketId) }
    fun toggleWarranty() = act("Гарантия изменена") { repo.toggleWarranty(ticketId) }
    fun increaseSeverity() = act("Сложность изменена") { repo.increaseSeverity(ticketId) }
    fun decreaseSeverity() = act("Сложность изменена") { repo.decreaseSeverity(ticketId) }
    fun startRepair() = act("Ремонт начат") { repo.startRepair(ticketId) }
    fun completeRepair() = act("Ремонт завершён") { repo.completeRepair(ticketId) }
    fun issueToClient() = act("Устройство выдано") { repo.issueToClient(ticketId) }
    fun reject() = act("Заявка отклонена") { repo.reject(ticketId) }
    fun reset() = act("Заявка сброшена") { repo.reset(ticketId) }
    fun renameDevice(deviceName: String) = act("Название сохранено") { repo.renameDevice(ticketId, deviceName) }
    fun updatePhone(phone: String) = act("Телефон сохранён") { repo.updatePhone(ticketId, phone) }

    private fun refreshSupplier() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            supplierRefreshing = true
            supplierProblem = null
            publishSupplier()
            val result = repo.refreshDevice(ticketId)
            supplierRefreshing = false
            supplierProblem = when (result) {
                RefreshResult.SERVER_UNAVAILABLE, RefreshResult.SAVE_FAILED -> result
                else -> null
            }
            publishSupplier()
        }
    }

    private fun publishSupplier() {
        val ticket = uiState.ticket
        val cached = cachedDevice
        val problem = supplierProblem
        val state = when {
            ticket == null -> SupplierInfoUiState.Loading
            ticket.catalogId == null -> SupplierInfoUiState.MissingLink
            cached != null -> SupplierInfoUiState.Content(
                details = DeviceDetails(title = cached.name, specs = cached.specs),
                fetchedAt = cached.fetchedAt,
                refreshing = supplierRefreshing,
                problem = problem
            )
            problem != null -> SupplierInfoUiState.Error(problem)
            else -> SupplierInfoUiState.Loading
        }
        uiState = uiState.copy(supplierInfo = state)
    }

    private fun act(message: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            notices.tryEmit(message)
        }
    }
}
