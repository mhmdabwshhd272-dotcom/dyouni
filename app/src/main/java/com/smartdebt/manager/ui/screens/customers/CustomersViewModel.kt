package com.smartdebt.manager.ui.screens.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartdebt.manager.data.local.entities.CustomerBalance
import com.smartdebt.manager.domain.repository.DebtRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CustomersViewModel @Inject constructor(
    private val repository: DebtRepository
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(CustomersUiState())
    val uiState: StateFlow<CustomersUiState> = _uiState.asStateFlow()
    
    init {
        loadCustomers()
    }
    
    private fun loadCustomers() {
        viewModelScope.launch {
            repository.getCustomersWithBalances()
                .catch { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = error.message
                    )
                }
                .collect { customers ->
                    _uiState.value = CustomersUiState(
                        customers = customers,
                        isLoading = false
                    )
                }
        }
    }
    
    fun searchCustomers(query: String) {
        viewModelScope.launch {
            if (query.isBlank()) {
                loadCustomers()
            } else {
                repository.searchCustomers(query)
                    .catch { error ->
                        _uiState.value = _uiState.value.copy(error = error.message)
                    }
                    .collect { customers ->
                        // Map to CustomerBalance - simplified version
                        _uiState.value = _uiState.value.copy(
                            isLoading = false
                        )
                    }
            }
        }
    }
}

data class CustomersUiState(
    val customers: List<CustomerBalance> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)
