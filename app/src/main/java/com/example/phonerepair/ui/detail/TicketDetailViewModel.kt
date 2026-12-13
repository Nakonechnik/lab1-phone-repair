package com.example.phonerepair.ui.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonerepair.data.CachedDevice
import com.example.phonerepair.data.HandoverAct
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
    data class Content(val details: DeviceDetails) : SupplierInfoUiState
    data object MissingLink : SupplierInfoUiState
    data object Error : SupplierInfoUiState
}

data class TicketDetailUiState(
    val ticket: RepairTicket? = null,
    val loaded: Boolean = false,
    val handover: HandoverAct? = null,
    val supplierInfo: SupplierInfoUiState = SupplierInfoUiState.Loading,
    val supplierFetchedAt: Long? = null,
    val supplierFromCache: Boolean = false
)

@HiltViewModel(assistedFactory = TicketDetailViewModel.Factory::class)
class TicketDetailViewModel @AssistedInject constructor(
    @Assisted private val ticketId: String,
    private val repo: RepairRepository
) : ViewModel() {
    var uiState by mutableStateOf(TicketDetailUiState())
        private set

    private var cachedDevice: CachedDevice? = null
    private var supplierLoading = false
    private var supplierFailed = false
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

    fun onRetrySupplierInfo() = refreshSupplier()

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
            supplierLoading = true
            supplierFailed = false
            publishSupplier()
            val ok = repo.refreshDevice(ticketId)
            supplierLoading = false
            supplierFailed = !ok && uiState.ticket?.catalogId != null
            publishSupplier()
        }
    }

    private fun publishSupplier() {
        val ticket = uiState.ticket
        val cached = cachedDevice
        val state = when {
            ticket == null -> SupplierInfoUiState.Loading
            ticket.catalogId == null -> SupplierInfoUiState.MissingLink
            supplierLoading && cached == null -> SupplierInfoUiState.Loading
            cached != null -> SupplierInfoUiState.Content(
                DeviceDetails(title = cached.name, specs = cached.specs)
            )
            supplierFailed -> SupplierInfoUiState.Error
            else -> SupplierInfoUiState.Loading
        }
        uiState = uiState.copy(
            supplierInfo = state,
            supplierFetchedAt = cached?.fetchedAt,
            supplierFromCache = cached != null && (supplierFailed || !supplierLoading)
        )
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
