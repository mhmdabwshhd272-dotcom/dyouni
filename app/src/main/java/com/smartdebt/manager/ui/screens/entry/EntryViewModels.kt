package com.smartdebt.manager.ui.screens.entry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartdebt.manager.data.local.entities.PaymentMethod
import com.smartdebt.manager.domain.model.Customer
import com.smartdebt.manager.domain.repository.DebtRepository
import com.smartdebt.manager.data.repository.OverpaymentException
import com.smartdebt.manager.utils.pdf.ReceiptService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CustomerFormState(
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    val nameError: Boolean = false,
    val phoneError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class CustomerFormViewModel @Inject constructor(
    private val repository: DebtRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val customerId: Long = savedStateHandle.get<Long>("customerId") ?: 0L
    private val _state = MutableStateFlow(CustomerFormState())
    val state: StateFlow<CustomerFormState> = _state.asStateFlow()

    init {
        if (customerId > 0) {
            viewModelScope.launch {
                repository.getCustomerById(customerId).firstOrNull()?.let { c ->
                    _state.value = CustomerFormState(c.name, c.phoneNumber, c.address, c.notes)
                }
            }
        }
    }

    fun onChange(name: String? = null, phone: String? = null, address: String? = null, notes: String? = null) {
        _state.update {
            it.copy(
                name = name ?: it.name,
                phone = phone ?: it.phone,
                address = address ?: it.address,
                notes = notes ?: it.notes,
                nameError = false,
                phoneError = false
            )
        }
    }

    fun save() {
        val s = _state.value
        val nameBad = s.name.isBlank()
        val phoneBad = s.phone.trim().length < 6
        if (nameBad || phoneBad) {
            _state.update { it.copy(nameError = nameBad, phoneError = phoneBad) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            runCatching {
                val customer = Customer(
                    id = customerId,
                    name = s.name.trim(),
                    phoneNumber = s.phone.trim(),
                    address = s.address.trim(),
                    notes = s.notes.trim()
                )
                if (customerId > 0) repository.updateCustomer(customer)
                else repository.insertCustomer(customer)
            }.onSuccess {
                _state.update { it.copy(isSaving = false, saved = true) }
            }.onFailure { e ->
                _state.update { it.copy(isSaving = false, error = e.message) }
            }
        }
    }
}

data class TransactionFormState(
    val customers: List<Customer> = emptyList(),
    val selectedCustomerId: Long? = null,
    val amount: String = "",
    val description: String = "",
    val dueDate: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val remainingBalance: Long = 0,
    val needsOverpaymentConfirm: Boolean = false,
    val amountError: Boolean = false,
    val customerError: Boolean = false,
    val isSaving: Boolean = false,
    val savedTransactionId: Long? = null,
    val error: String? = null
)

@HiltViewModel
class TransactionFormViewModel @Inject constructor(
    private val repository: DebtRepository,
    private val receiptService: ReceiptService,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val preselectedCustomerId: Long = savedStateHandle.get<Long>("customerId") ?: 0L

    private val _state = MutableStateFlow(TransactionFormState())
    val state: StateFlow<TransactionFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getAllCustomers().collect { list ->
                _state.update { it.copy(customers = list) }
            }
        }
        if (preselectedCustomerId > 0) {
            selectCustomer(preselectedCustomerId)
        }
    }

    fun selectCustomer(id: Long) {
        _state.update { it.copy(selectedCustomerId = id, customerError = false, needsOverpaymentConfirm = false) }
        viewModelScope.launch {
            repository.getCustomerBalance(id).firstOrNull()?.let { b ->
                _state.update { it.copy(remainingBalance = b.remainingBalance) }
            }
        }
    }

    fun onAmountChange(value: String) {
        val digits = value.filter { it.isDigit() }
        _state.update { it.copy(amount = digits, amountError = false, needsOverpaymentConfirm = false) }
    }

    fun onDescriptionChange(value: String) = _state.update { it.copy(description = value) }
    fun onDueDateChange(millis: Long?) = _state.update { it.copy(dueDate = millis) }
    fun onPaymentMethodChange(method: PaymentMethod) = _state.update { it.copy(paymentMethod = method) }

    fun submitDebt() = submit(isPayment = false, allowOverpayment = false)

    fun submitPayment(confirmOverpayment: Boolean = false) =
        submit(isPayment = true, allowOverpayment = confirmOverpayment)

    private fun submit(isPayment: Boolean, allowOverpayment: Boolean) {
        val s = _state.value
        val customerId = s.selectedCustomerId
        val amount = s.amount.toLongOrNull() ?: 0L
        if (customerId == null || amount <= 0L) {
            _state.update { it.copy(customerError = customerId == null, amountError = amount <= 0L) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            val result = if (isPayment) {
                repository.addPayment(customerId, amount, s.paymentMethod, s.description, allowOverpayment)
            } else {
                repository.addDebt(customerId, amount, s.description, s.dueDate)
            }
            result.onSuccess { tx ->
                runCatching { receiptService.generateAll(tx.id) }
                _state.update {
                    it.copy(isSaving = false, savedTransactionId = tx.id, amount = "", description = "")
                }
            }.onFailure { e ->
                if (e is OverpaymentException) {
                    _state.update { it.copy(isSaving = false, needsOverpaymentConfirm = true, remainingBalance = e.remaining) }
                } else {
                    _state.update { it.copy(isSaving = false, error = e.message) }
                }
            }
        }
    }

    fun consumeSaved() = _state.update { it.copy(savedTransactionId = null) }
    fun dismissOverpayment() = _state.update { it.copy(needsOverpaymentConfirm = false) }
}
