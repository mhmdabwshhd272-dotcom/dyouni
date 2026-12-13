package com.smartdebt.manager.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartdebt.manager.domain.model.Transaction
import com.smartdebt.manager.domain.repository.DebtRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: DebtRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        loadDashboardData()
    }

    private fun loadDashboardData() {
        val totals = combine(
            repository.getTotalDebts(),
            repository.getTotalPayments()
        ) { debts, payments -> debts to payments }

        val counts = combine(
            repository.getTotalCustomersCount(),
            repository.getCustomersWithDebtsCount()
        ) { customers, withDebts -> customers to withDebts }

        val today = combine(
            repository.getTodayDebts(getTodayStart(), getTodayEnd()),
            repository.getTodayPayments(getTodayStart(), getTodayEnd())
        ) { debts, payments -> debts to payments }

        val customers = repository.getAllCustomers().map { list ->
            list.associate { it.id to it.name }
        }

        viewModelScope.launch {
            combine(
                totals,
                counts,
                today,
                repository.getRecentTransactions(10),
                customers
            ) { (debts, payments), (customerCount, withDebts), (todayDebts, todayPayments), recent, names ->
                DashboardUiState(
                    totalDebts = debts,
                    totalCollected = payments,
                    remainingBalance = debts - payments,
                    totalCustomers = customerCount,
                    customersWithDebts = withDebts,
                    todayDebts = todayDebts,
                    todayPayments = todayPayments,
                    recentTransactions = recent,
                    customerNames = names,
                    isLoading = false
                )
            }.catch { error ->
                _uiState.value = _uiState.value.copy(isLoading = false, error = error.message)
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    private fun getTodayStart(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun getTodayEnd(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}

data class DashboardUiState(
    val totalDebts: Long = 0,
    val totalCollected: Long = 0,
    val remainingBalance: Long = 0,
    val totalCustomers: Int = 0,
    val customersWithDebts: Int = 0,
    val todayDebts: Long = 0,
    val todayPayments: Long = 0,
    val recentTransactions: List<Transaction> = emptyList(),
    val customerNames: Map<Long, String> = emptyMap(),
    val isLoading: Boolean = true,
    val error: String? = null
)
