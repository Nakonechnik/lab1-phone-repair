package com.example.phonerepair.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.phonerepair.ui.detail.TicketDetailScreen
import com.example.phonerepair.ui.detail.TicketDetailViewModel
import com.example.phonerepair.ui.list.TicketListScreen
import com.example.phonerepair.ui.list.TicketListViewModel
import kotlinx.serialization.Serializable

@Serializable
data object TicketListKey : NavKey

@Serializable
data class TicketDetailKey(val ticketId: String) : NavKey

@Composable
fun AppNavigation(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(TicketListKey)

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<TicketListKey> {
                val viewModel: TicketListViewModel = hiltViewModel()
                TicketListScreen(
                    state = viewModel.uiState,
                    onOpenTicket = { id ->
                        if (backStack.lastOrNull() == TicketListKey) {
                            backStack.add(TicketDetailKey(id))
                        }
                    },
                    onAdd = viewModel::onAdd,
                    onDelete = viewModel::onDelete,
                    onRefreshCatalog = viewModel::onRefreshCatalog,
                    onStatusFilter = viewModel::onStatusFilter,
                    onWarrantyOnly = viewModel::onWarrantyOnly,
                    onResetFilters = viewModel::onResetFilters,
                    onSort = viewModel::onSort,
                    onSearch = viewModel::onSearch,
                    onTestMode = viewModel::onTestMode,
                    onListVisible = viewModel::onListVisible,
                    onListHidden = viewModel::onListHidden,
                    messages = viewModel.messages
                )
            }
            entry<TicketDetailKey> { key ->
                val viewModel = hiltViewModel<TicketDetailViewModel, TicketDetailViewModel.Factory>(
                    creationCallback = { factory -> factory.create(key.ticketId) }
                )
                val close: () -> Unit = {
                    if (backStack.lastOrNull() == key) {
                        backStack.removeLastOrNull()
                    }
                }
                TicketDetailScreen(
                    state = viewModel.uiState,
                    onBack = close,
                    onRenameDevice = viewModel::renameDevice,
                    onUpdatePhone = viewModel::updatePhone,
                    onRefreshSupplierInfo = viewModel::onRefreshSupplierInfo,
                    onStartDiagnostics = viewModel::startDiagnostics,
                    onFinishDiagnostics = viewModel::finishDiagnostics,
                    onMarkPartsArrived = viewModel::markPartsArrived,
                    onApproveByClient = viewModel::approveByClient,
                    onPay = viewModel::pay,
                    onToggleWarranty = viewModel::toggleWarranty,
                    onIncreaseSeverity = viewModel::increaseSeverity,
                    onDecreaseSeverity = viewModel::decreaseSeverity,
                    onStartRepair = viewModel::startRepair,
                    onCompleteRepair = viewModel::completeRepair,
                    onIssueToClient = viewModel::issueToClient,
                    onReject = viewModel::reject,
                    onReset = viewModel::reset,
                    messages = viewModel.messages
                )
            }
        }
    )
}
