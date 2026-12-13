package com.example.phonerepair.ui.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonerepair.data.NetworkTestMode
import com.example.phonerepair.data.RepairRepository
import com.example.phonerepair.data.TestModeStore
import com.example.phonerepair.data.TicketQuery
import com.example.phonerepair.data.TicketSort
import com.example.phonerepair.model.CatalogDevice
import com.example.phonerepair.model.RepairTicket
import com.example.phonerepair.model.TicketStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TicketListUiState(
    val tickets: List<RepairTicket> = emptyList(),
    val catalog: List<CatalogDevice> = emptyList(),
    val catalogFetchedAt: Long? = null,
    val catalogRefreshing: Boolean = false,
    val catalogError: Boolean = false,
    val statusFilter: TicketStatus? = null,
    val warrantyOnly: Boolean = false,
    val sort: TicketSort = TicketSort.NUMBER,
    val testMode: NetworkTestMode = NetworkTestMode.NORMAL
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TicketListViewModel @Inject constructor(
    private val repo: RepairRepository,
    private val testMode: TestModeStore
) : ViewModel() {
    var uiState by mutableStateOf(TicketListUiState())
        private set

    private val query = MutableStateFlow(TicketQuery())
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            query.flatMapLatest { repo.observeTickets(it) }.collect { tickets ->
                uiState = uiState.copy(tickets = tickets)
            }
        }
        viewModelScope.launch {
            repo.observeCatalog().collect { catalog ->
                uiState = uiState.copy(catalog = catalog)
            }
        }
        viewModelScope.launch {
            repo.observeCatalogFetchedAt().collect { fetchedAt ->
                uiState = uiState.copy(catalogFetchedAt = fetchedAt)
            }
        }
        viewModelScope.launch {
            testMode.mode.collect { mode ->
                uiState = uiState.copy(testMode = mode)
            }
        }
        refreshCatalog()
    }

    fun onStatusFilter(status: TicketStatus?) {
        uiState = uiState.copy(statusFilter = status)
        query.value = query.value.copy(status = status)
    }

    fun onWarrantyOnly(enabled: Boolean) {
        uiState = uiState.copy(warrantyOnly = enabled)
        query.value = query.value.copy(warrantyOnly = enabled)
    }

    fun onSort(sort: TicketSort) {
        uiState = uiState.copy(sort = sort)
        query.value = query.value.copy(sort = sort)
    }

    fun onTestMode(mode: NetworkTestMode) {
        testMode.set(mode)
    }

    fun onRetryCatalog() = refreshCatalog()

    fun onAdd(deviceName: String, catalogId: String?) {
        viewModelScope.launch {
            repo.addTicket(deviceName, catalogId)
        }
    }

    fun onDelete(id: String) {
        viewModelScope.launch {
            repo.removeTicket(id)
        }
    }

    private fun refreshCatalog() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            uiState = uiState.copy(catalogRefreshing = true, catalogError = false)
            val ok = repo.refreshCatalog()
            uiState = uiState.copy(catalogRefreshing = false, catalogError = !ok)
        }
    }
}
