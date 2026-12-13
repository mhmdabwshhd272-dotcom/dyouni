package com.smartdebt.manager.ui.screens.receipt

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartdebt.manager.utils.pdf.GeneratedReceipt
import com.smartdebt.manager.utils.pdf.ReceiptFormat
import com.smartdebt.manager.utils.pdf.ReceiptService
import com.smartdebt.manager.utils.pdf.printReceipt
import com.smartdebt.manager.utils.pdf.saveToDownloads
import com.smartdebt.manager.utils.pdf.shareReceipt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReceiptUiState(
    val loading: Boolean = true,
    val receipt: GeneratedReceipt? = null,
    val error: String? = null
)

@HiltViewModel
class ReceiptViewModel @Inject constructor(
    private val receiptService: ReceiptService,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val transactionId: Long = checkNotNull(savedStateHandle.get<Long>("transactionId"))
    private val _state = MutableStateFlow(ReceiptUiState())
    val state: StateFlow<ReceiptUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { receiptService.generateAll(transactionId) }
                .onSuccess { receipt -> _state.update { ReceiptUiState(loading = false, receipt = receipt) } }
                .onFailure { e -> _state.update { ReceiptUiState(loading = false, error = e.message) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScreen(
    onBack: () -> Unit,
    viewModel: ReceiptViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإيصال") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                state.loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                state.error != null -> {
                    Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                    Button(onClick = viewModel::load) { Text("إعادة المحاولة") }
                }
                state.receipt != null -> {
                    val receipt = state.receipt!!
                    Text(
                        "رقم الإيصال: ${receipt.receiptNumber}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    receipt.files.forEach { (format, file) ->
                        ReceiptFormatCard(
                            format = format,
                            onShare = { shareReceipt(context, file) },
                            onWhatsApp = { shareReceipt(context, file, "com.whatsapp") },
                            onPrint = { printReceipt(context, file, thermal = format == ReceiptFormat.THERMAL_80MM) },
                            onSave = {
                                scope.launch {
                                    runCatching { saveToDownloads(context, file) }
                                        .onSuccess { snackbar.showSnackbar("تم الحفظ: $it") }
                                        .onFailure { snackbar.showSnackbar("تعذر الحفظ: ${it.message}") }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptFormatCard(
    format: ReceiptFormat,
    onShare: () -> Unit,
    onWhatsApp: () -> Unit,
    onPrint: () -> Unit,
    onSave: () -> Unit
) {
    val title = if (format == ReceiptFormat.A4) "إيصال A4" else "إيصال حراري 80 مم"
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) { Text("مشاركة") }
                OutlinedButton(onClick = onWhatsApp, modifier = Modifier.weight(1f)) { Text("واتساب") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPrint, modifier = Modifier.weight(1f)) { Text("طباعة") }
                OutlinedButton(onClick = onSave, modifier = Modifier.weight(1f)) { Text("حفظ / تنزيل") }
            }
        }
    }
}
