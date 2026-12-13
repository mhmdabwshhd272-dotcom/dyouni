package com.smartdebt.manager.ui.screens.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartdebt.manager.data.local.entities.CustomerBalance
import com.smartdebt.manager.domain.repository.DebtRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class CustomersViewModel @Inject constructor(
    private val repository: DebtRepository
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<CustomersUiState> = combine(
        repository.getCustomersWithBalances(),
        query
    ) { customers, search ->
        val filtered = if (search.isBlank()) {
            customers
        } else {
            customers.filter {
                it.customerName.contains(search, ignoreCase = true) ||
                    it.phoneNumber.contains(search, ignoreCase = true)
            }
        }
        CustomersUiState(customers = filtered, query = search, isLoading = false)
    }.catch { error ->
        emit(CustomersUiState(isLoading = false, error = error.message))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CustomersUiState()
    )

    fun onQueryChange(value: String) {
        query.value = value
    }
}

data class CustomersUiState(
    val customers: List<CustomerBalance> = emptyList(),
    val query: String = "",
    val isLoading: Boolean = true,
    val error: String? = null
)
