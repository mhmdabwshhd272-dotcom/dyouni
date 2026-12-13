package com.smartdebt.manager.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartdebt.manager.domain.repository.DebtRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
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
        viewModelScope.launch {
            combine(
                repository.getTotalDebts(),
                repository.getTotalPayments(),
                repository.getTotalCustomersCount(),
                repository.getCustomersWithDebtsCount(),
                repository.getTodayDebts(getTodayStart(), getTodayEnd()),
                repository.getTodayPayments(getTodayStart(), getTodayEnd()),
                repository.getRecentTransactions(10)
            ) { totalDebts, totalPayments, totalCustomers, customersWithDebts, 
                todayDebts, todayPayments, recentTransactions ->
                
                DashboardUiState(
                    totalDebts = totalDebts,
                    totalCollected = totalPayments,
                    remainingBalance = totalDebts - totalPayments,
                    totalCustomers = totalCustomers,
                    customersWithDebts = customersWithDebts,
                    todayDebts = todayDebts,
                    todayPayments = todayPayments,
                    recentTransactions = recentTransactions,
                    isLoading = false
                )
            }.catch { error ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = error.message
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }
    
    private fun getTodayStart(): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
    
    private fun getTodayEnd(): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 23)
        calendar.set(java.util.Calendar.MINUTE, 59)
        calendar.set(java.util.Calendar.SECOND, 59)
        calendar.set(java.util.Calendar.MILLISECOND, 999)
        return calendar.timeInMillis
    }
}

data class DashboardUiState(
    val totalDebts: Long = 0,
    val totalCollected: Long = 0,
    val remainingBalance: Long = 0,
    val totalCustomers: Int = 0,
    val customersWithDebts: Int = 0,
    val todayDebts: Long = 0,
    val todayPayments: Long = 0,
    val recentTransactions: List<com.smartdebt.manager.domain.model.Transaction> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)
