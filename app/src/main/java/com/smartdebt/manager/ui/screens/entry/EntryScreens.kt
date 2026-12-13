package com.smartdebt.manager.ui.screens.entry

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smartdebt.manager.data.local.entities.PaymentMethod
import com.smartdebt.manager.utils.formatCurrency

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerFormScreen(
    onBack: () -> Unit,
    viewModel: CustomerFormViewModel = hiltViewModel()
) {
    val s by viewModel.state.collectAsState()
    LaunchedEffect(s.saved) { if (s.saved) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("عميل") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, null) }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = s.name,
                onValueChange = { viewModel.onChange(name = it) },
                label = { Text("اسم العميل") },
                isError = s.nameError,
                supportingText = { if (s.nameError) Text("الاسم مطلوب") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = s.phone,
                onValueChange = { viewModel.onChange(phone = it) },
                label = { Text("رقم الهاتف") },
                isError = s.phoneError,
                supportingText = { if (s.phoneError) Text("رقم هاتف غير صالح") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = s.address,
                onValueChange = { viewModel.onChange(address = it) },
                label = { Text("العنوان") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = s.notes,
                onValueChange = { viewModel.onChange(notes = it) },
                label = { Text("ملاحظات") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { viewModel.save() },
                enabled = !s.isSaving,
                modifier = Modifier.fillMaxWidth()
            ) { Text("حفظ") }
        }
    }
}

enum class TransactionKind { DEBT, PAYMENT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormScreen(
    kind: TransactionKind,
    onBack: () -> Unit,
    onSaved: (transactionId: Long) -> Unit,
    viewModel: TransactionFormViewModel = hiltViewModel()
) {
    val s by viewModel.state.collectAsState()
    var customerMenu by remember { mutableStateOf(false) }
    val isPayment = kind == TransactionKind.PAYMENT
    val title = if (isPayment) "تسجيل دفعة" else "إضافة دين"

    LaunchedEffect(s.savedTransactionId) {
        s.savedTransactionId?.let {
            viewModel.consumeSaved()
            onSaved(it)
        }
    }

    if (s.needsOverpaymentConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissOverpayment,
            title = { Text("تأكيد الدفع الزائد") },
            text = {
                Text("المبلغ أكبر من الرصيد المتبقي (${formatCurrency(s.remainingBalance)}). هل تريد المتابعة؟")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissOverpayment()
                    viewModel.submitPayment(confirmOverpayment = true)
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissOverpayment) { Text("إلغاء") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, null) }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExposedDropdownMenuBox(expanded = customerMenu, onExpandedChange = { customerMenu = it }) {
                val selected = s.customers.find { it.id == s.selectedCustomerId }
                OutlinedTextField(
                    value = selected?.let { "${it.name} - ${it.phoneNumber}" } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("العميل") },
                    isError = s.customerError,
                    supportingText = { if (s.customerError) Text("اختر عميلاً") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(customerMenu) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = customerMenu, onDismissRequest = { customerMenu = false }) {
                    s.customers.forEach { c ->
                        DropdownMenuItem(
                            text = { Text("${c.name} - ${c.phoneNumber}") },
                            onClick = {
                                viewModel.selectCustomer(c.id)
                                customerMenu = false
                            }
                        )
                    }
                }
            }

            if (s.selectedCustomerId != null) {
                Text(
                    "الرصيد المتبقي: ${formatCurrency(s.remainingBalance)}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            OutlinedTextField(
                value = s.amount,
                onValueChange = viewModel::onAmountChange,
                label = { Text("المبلغ (د.ع)") },
                isError = s.amountError,
                supportingText = { if (s.amountError) Text("أدخل مبلغاً صحيحاً") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = s.description,
                onValueChange = viewModel::onDescriptionChange,
                label = { Text(if (isPayment) "ملاحظات" else "السبب / الوصف") },
                modifier = Modifier.fillMaxWidth()
            )

            if (isPayment) {
                PaymentMethodSelector(s.paymentMethod, viewModel::onPaymentMethodChange)
            }

            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Button(
                onClick = { if (isPayment) viewModel.submitPayment() else viewModel.submitDebt() },
                enabled = !s.isSaving,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (isPayment) "حفظ الدفعة" else "حفظ الدين") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentMethodSelector(selected: PaymentMethod, onSelect: (PaymentMethod) -> Unit) {
    val options = listOf(
        PaymentMethod.CASH to "نقد",
        PaymentMethod.BANK_TRANSFER to "تحويل بنكي",
        PaymentMethod.OTHER to "أخرى"
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (method, label) ->
            FilterChip(
                selected = selected == method,
                onClick = { onSelect(method) },
                label = { Text(label) }
            )
        }
    }
}
