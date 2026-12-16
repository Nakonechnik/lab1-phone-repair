package com.example.phonerepair.ui.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonerepair.data.NetworkTestMode
import com.example.phonerepair.data.RefreshResult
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
    val ticketsLoaded: Boolean = false,
    val catalog: List<CatalogDevice> = emptyList(),
    val catalogFetchedAt: Long? = null,
    val catalogRefreshing: Boolean = false,
    val catalogProblem: RefreshResult? = null,
    val statusFilter: TicketStatus? = null,
    val warrantyOnly: Boolean = false,
    val sort: TicketSort = TicketSort.NUMBER,
    val testModeAvailable: Boolean = false,
    val testMode: NetworkTestMode = NetworkTestMode.NORMAL
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TicketListViewModel @Inject constructor(
    private val repo: RepairRepository,
    private val testMode: TestModeStore,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val query = MutableStateFlow(
        TicketQuery(
            status = savedState.get<String>(KEY_STATUS)?.let { saved ->
                TicketStatus.entries.firstOrNull { it.name == saved }
            },
            warrantyOnly = savedState.get<Boolean>(KEY_WARRANTY) ?: false,
            sort = savedState.get<String>(KEY_SORT)?.let { saved ->
                TicketSort.entries.firstOrNull { it.name == saved }
            } ?: TicketSort.NUMBER
        )
    )

    var uiState by mutableStateOf(
        TicketListUiState(
            statusFilter = query.value.status,
            warrantyOnly = query.value.warrantyOnly,
            sort = query.value.sort,
            testModeAvailable = testMode.available
        )
    )
        private set

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            query.flatMapLatest { repo.observeTickets(it) }.collect { tickets ->
                uiState = uiState.copy(tickets = tickets, ticketsLoaded = true)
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

    fun onStatusFilter(status: TicketStatus?) = updateQuery(query.value.copy(status = status))

    fun onWarrantyOnly(enabled: Boolean) = updateQuery(query.value.copy(warrantyOnly = enabled))

    fun onResetFilters() = updateQuery(query.value.copy(status = null, warrantyOnly = false))

    fun onSort(sort: TicketSort) = updateQuery(query.value.copy(sort = sort))

    fun onTestMode(mode: NetworkTestMode) {
        testMode.set(mode)
    }

    fun onRefreshCatalog() = refreshCatalog()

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

    private fun updateQuery(newQuery: TicketQuery) {
        savedState[KEY_STATUS] = newQuery.status?.name
        savedState[KEY_WARRANTY] = newQuery.warrantyOnly
        savedState[KEY_SORT] = newQuery.sort.name
        query.value = newQuery
        uiState = uiState.copy(
            statusFilter = newQuery.status,
            warrantyOnly = newQuery.warrantyOnly,
            sort = newQuery.sort
        )
    }

    private fun refreshCatalog() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            uiState = uiState.copy(catalogRefreshing = true, catalogProblem = null)
            val result = repo.refreshCatalog()
            uiState = uiState.copy(
                catalogRefreshing = false,
                catalogProblem = if (result == RefreshResult.UPDATED) null else result
            )
        }
    }

    private companion object {
        const val KEY_STATUS = "status"
        const val KEY_WARRANTY = "warranty"
        const val KEY_SORT = "sort"
    }
}
