package com.smartdebt.manager.ui.screens.customer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartdebt.manager.data.local.entities.CustomerBalance
import com.smartdebt.manager.data.local.entities.TransactionType
import com.smartdebt.manager.domain.model.Customer
import com.smartdebt.manager.domain.model.Transaction
import com.smartdebt.manager.domain.repository.DebtRepository
import com.smartdebt.manager.utils.formatCurrency
import com.smartdebt.manager.utils.pdf.ReportService
import com.smartdebt.manager.utils.pdf.shareReceipt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class CustomerStatementUiState(
    val loading: Boolean = true,
    val customer: Customer? = null,
    val balance: CustomerBalance? = null,
    val transactions: List<Transaction> = emptyList(),
    val pdfFile: File? = null,
    val message: String? = null,
    val error: String? = null
)

@HiltViewModel
class CustomerStatementViewModel @Inject constructor(
    private val repository: DebtRepository,
    private val reportService: ReportService,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val customerId: Long = checkNotNull(savedStateHandle.get<Long>("customerId"))

    private val _state = MutableStateFlow(CustomerStatementUiState())
    val state: StateFlow<CustomerStatementUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.getCustomerById(customerId),
                repository.getCustomerTransactions(customerId),
                repository.getCustomerBalance(customerId)
            ) { customer, transactions, balance ->
                Triple(customer, transactions, balance)
            }.catch { e ->
                _state.update { it.copy(loading = false, error = e.message) }
            }.collect { (customer, transactions, balance) ->
                _state.update {
                    it.copy(
                        loading = false,
                        customer = customer,
                        transactions = transactions,
                        balance = balance
                    )
                }
            }
        }
    }

    fun exportStatement() {
        viewModelScope.launch {
            _state.update { it.copy(message = "جارٍ إنشاء الكشف…") }
            runCatching { reportService.generateCustomerStatement(customerId) }
                .onSuccess { file -> _state.update { it.copy(pdfFile = file, message = null) } }
                .onFailure { e -> _state.update { it.copy(message = "فشل إنشاء الكشف: ${e.message}") } }
        }
    }

    fun revert(transactionId: Long, reason: String) {
        viewModelScope.launch {
            repository.revertTransaction(transactionId, reason)
                .onSuccess { _state.update { it.copy(message = "تم عكس المعاملة بنجاح") } }
                .onFailure { e -> _state.update { it.copy(message = "تعذر العكس: ${e.message}") } }
        }
    }

    fun consumePdf() = _state.update { it.copy(pdfFile = null) }
    fun consumeMessage() = _state.update { it.copy(message = null) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerStatementScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onAddDebt: (Long) -> Unit,
    onAddPayment: (Long) -> Unit,
    onOpenReceipt: (Long) -> Unit,
    viewModel: CustomerStatementViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var reverting by remember { mutableStateOf<Transaction?>(null) }
    var reason by remember { mutableStateOf("") }

    LaunchedEffect(state.pdfFile) {
        state.pdfFile?.let {
            viewModel.consumePdf()
            shareReceipt(context, it)
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    reverting?.let { target ->
        AlertDialog(
            onDismissRequest = { reverting = null },
            title = { Text("عكس المعاملة") },
            text = {
                Column {
                    Text("سيُسجَّل قيد عكس في السجل، ولن تُحذف المعاملة الأصلية.")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("سبب العكس (اختياري)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.revert(target.id, reason)
                    reverting = null
                    reason = ""
                }) { Text("تأكيد العكس") }
            },
            dismissButton = {
                TextButton(onClick = { reverting = null }) { Text("إلغاء") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.customer?.name ?: "كشف الحساب") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, null) }
                },
                actions = {
                    IconButton(onClick = { state.customer?.let { onEdit(it.id) } }) {
                        Icon(Icons.Filled.Edit, contentDescription = "تعديل")
                    }
                    IconButton(onClick = viewModel::exportStatement) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "تصدير PDF")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val balance = state.balance
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            "الرصيد المتبقي",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            formatCurrency(balance?.remainingBalance ?: 0),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("الديون: ${formatCurrency(balance?.totalDebt ?: 0)}")
                            Text("المدفوعات: ${formatCurrency(balance?.totalPaid ?: 0)}")
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val customerId = state.customer?.id
                    Button(
                        onClick = { customerId?.let(onAddDebt) },
                        enabled = customerId != null,
                        modifier = Modifier.weight(1f)
                    ) { Text("إضافة دين") }
                    Button(
                        onClick = { customerId?.let(onAddPayment) },
                        enabled = customerId != null,
                        modifier = Modifier.weight(1f)
                    ) { Text("تسجيل دفعة") }
                }
            }

            item {
                Text(
                    "سجل المعاملات (${state.transactions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(state.transactions, key = { it.id }) { transaction ->
                TransactionRow(
                    transaction = transaction,
                    onOpenReceipt = { onOpenReceipt(transaction.id) },
                    onRevert = { reverting = transaction }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionRow(
    transaction: Transaction,
    onOpenReceipt: () -> Unit,
    onRevert: () -> Unit
) {
    val label = when (transaction.transactionType) {
        TransactionType.DEBT -> "دين"
        TransactionType.PAYMENT -> "دفعة"
        TransactionType.REVERSAL -> "عكس"
        TransactionType.ADJUSTMENT -> "تسوية"
    }
    val color = when (transaction.transactionType) {
        TransactionType.DEBT -> MaterialTheme.colorScheme.error
        TransactionType.PAYMENT -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val canRevert = !transaction.isReversed &&
        (transaction.transactionType == TransactionType.DEBT ||
            transaction.transactionType == TransactionType.PAYMENT)

    Card(modifier = Modifier.fillMaxWidth(), onClick = onOpenReceipt) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = color)
                    if (transaction.isReversed) {
                        Text("ملغاة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                Text(
                    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.ENGLISH)
                        .format(Date(transaction.transactionDate)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (transaction.description.isNotBlank()) {
                    Text(transaction.description, style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatCurrency(transaction.amount),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                Text(
                    "الرصيد: ${formatCurrency(transaction.newBalance)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canRevert) {
                IconButton(onClick = onRevert) {
                    Icon(Icons.Filled.Undo, contentDescription = "عكس")
                }
            }
        }
    }
}
