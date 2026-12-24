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
import com.example.phonerepair.model.RepairTicket
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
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

    fun startDiagnostics() = launch { repo.startDiagnostics(ticketId) }
    fun finishDiagnostics() = launch { repo.finishDiagnostics(ticketId) }
    fun markPartsArrived() = launch { repo.markPartsArrived(ticketId) }
    fun approveByClient() = launch { repo.approveByClient(ticketId) }
    fun pay() = launch { repo.pay(ticketId) }
    fun toggleWarranty() = launch { repo.toggleWarranty(ticketId) }
    fun increaseSeverity() = launch { repo.increaseSeverity(ticketId) }
    fun decreaseSeverity() = launch { repo.decreaseSeverity(ticketId) }
    fun startRepair() = launch { repo.startRepair(ticketId) }
    fun completeRepair() = launch { repo.completeRepair(ticketId) }
    fun issueToClient() = launch { repo.issueToClient(ticketId) }
    fun reject() = launch { repo.reject(ticketId) }
    fun reset() = launch { repo.reset(ticketId) }
    fun renameDevice(deviceName: String) = launch { repo.renameDevice(ticketId, deviceName) }
    fun updatePhone(phone: String) = launch { repo.updatePhone(ticketId, phone) }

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

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
