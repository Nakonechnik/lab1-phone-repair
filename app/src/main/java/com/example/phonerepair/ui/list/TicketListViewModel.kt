package com.example.phonerepair.ui.list

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonerepair.data.NetworkTestMode
import com.example.phonerepair.data.RefreshResult
import com.example.phonerepair.data.RepairRepository
import com.example.phonerepair.data.SERVER_LOG
import com.example.phonerepair.data.TestModeStore
import com.example.phonerepair.data.TicketQuery
import com.example.phonerepair.data.TicketSort
import com.example.phonerepair.model.CatalogDevice
import com.example.phonerepair.model.RepairSummary
import com.example.phonerepair.model.RepairTicket
import com.example.phonerepair.model.TicketStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TicketListUiState(
    val tickets: List<RepairTicket> = emptyList(),
    val ticketsLoaded: Boolean = false,
    val summary: RepairSummary = RepairSummary(),
    val catalog: List<CatalogDevice> = emptyList(),
    val catalogFetchedAt: Long? = null,
    val now: Long = System.currentTimeMillis(),
    val catalogRefreshing: Boolean = false,
    val catalogProblem: RefreshResult? = null,
    val search: String = "",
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
    private val filters = MutableStateFlow(restoredQuery())
    private val searchInput = MutableStateFlow(savedState.get<String>(KEY_SEARCH).orEmpty())
    private val appliedSearch = MutableStateFlow(searchInput.value.trim())
    private val notices = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = notices.asSharedFlow()

    var uiState by mutableStateOf(
        TicketListUiState(
            search = searchInput.value,
            statusFilter = filters.value.status,
            warrantyOnly = filters.value.warrantyOnly,
            sort = filters.value.sort,
            testModeAvailable = testMode.available
        )
    )
        private set

    private var refreshJob: Job? = null
    private var autoRefreshJob: Job? = null
    private var initialRefreshDone = false

    init {
        viewModelScope.launch {
            searchInput
                .drop(1)
                .map { it.trim() }
                .distinctUntilChanged()
                .debounce(400)
                .collect { appliedSearch.value = it }
        }
        viewModelScope.launch {
            combine(filters, appliedSearch) { query, search -> query.copy(search = search) }
                .flatMapLatest { repo.observeTickets(it) }
                .collect { tickets ->
                    uiState = uiState.copy(tickets = tickets, ticketsLoaded = true)
                }
        }
        viewModelScope.launch {
            repo.observeSummary().collect { summary ->
                uiState = uiState.copy(summary = summary)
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
        viewModelScope.launch {
            while (true) {
                uiState = uiState.copy(now = System.currentTimeMillis())
                delay(15_000)
            }
        }
    }

    fun onListVisible() {
        if (!initialRefreshDone) {
            initialRefreshDone = true
            refreshCatalog("open")
        }
        if (autoRefreshJob?.isActive == true) return
        Log.i(SERVER_LOG, "list visible, next catalog request in 60s")
        autoRefreshJob = viewModelScope.launch {
            while (true) {
                delay(60_000)
                refreshCatalog("auto")
            }
        }
    }

    fun onListHidden() {
        val job = autoRefreshJob ?: return
        job.cancel()
        autoRefreshJob = null
        Log.i(SERVER_LOG, "list hidden, catalog requests stopped")
    }

    fun onSearch(text: String) {
        savedState[KEY_SEARCH] = text
        searchInput.value = text
        uiState = uiState.copy(search = text)
    }

    fun onStatusFilter(status: TicketStatus?) = updateFilters(filters.value.copy(status = status))

    fun onWarrantyOnly(enabled: Boolean) = updateFilters(filters.value.copy(warrantyOnly = enabled))

    fun onResetFilters() = updateFilters(filters.value.copy(status = null, warrantyOnly = false))

    fun onSort(sort: TicketSort) = updateFilters(filters.value.copy(sort = sort))

    fun onTestMode(mode: NetworkTestMode) {
        testMode.set(mode)
    }

    fun onRefreshCatalog() = refreshCatalog("manual")

    fun onAdd(deviceName: String, catalogId: String?) {
        viewModelScope.launch {
            repo.addTicket(deviceName, catalogId)
            notices.tryEmit("Заявка создана")
        }
    }

    fun onDelete(id: String) {
        viewModelScope.launch {
            repo.removeTicket(id)
            notices.tryEmit("Заявка удалена")
        }
    }

    private fun restoredQuery(): TicketQuery = TicketQuery(
        status = savedState.get<String>(KEY_STATUS)?.let { saved ->
            TicketStatus.entries.firstOrNull { it.name == saved }
        },
        warrantyOnly = savedState.get<Boolean>(KEY_WARRANTY) ?: false,
        sort = savedState.get<String>(KEY_SORT)?.let { saved ->
            TicketSort.entries.firstOrNull { it.name == saved }
        } ?: TicketSort.NUMBER
    )

    private fun updateFilters(query: TicketQuery) {
        savedState[KEY_STATUS] = query.status?.name
        savedState[KEY_WARRANTY] = query.warrantyOnly
        savedState[KEY_SORT] = query.sort.name
        filters.value = query
        uiState = uiState.copy(
            statusFilter = query.status,
            warrantyOnly = query.warrantyOnly,
            sort = query.sort
        )
    }

    private fun refreshCatalog(reason: String) {
        if (refreshJob?.isActive == true) {
            Log.i(SERVER_LOG, "catalog request skipped reason=$reason already running")
            return
        }
        refreshJob = viewModelScope.launch {
            uiState = uiState.copy(catalogRefreshing = true)
            val result = repo.refreshCatalog(reason)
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
        const val KEY_SEARCH = "search"
    }
}
