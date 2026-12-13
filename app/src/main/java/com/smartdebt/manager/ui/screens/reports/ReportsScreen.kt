package com.smartdebt.manager.ui.screens.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartdebt.manager.utils.pdf.ReportService
import com.smartdebt.manager.utils.pdf.ReportType
import com.smartdebt.manager.utils.pdf.shareReceipt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val reportService: ReportService
) : ViewModel() {
    private val _state = MutableStateFlow(ReportsUiState())
    val state: StateFlow<ReportsUiState> = _state.asStateFlow()

    fun generate(type: ReportType) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { reportService.generateReport(type) }
                .onSuccess { file -> _state.update { it.copy(loading = false, generatedFile = file) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun consume() = _state.update { it.copy(generatedFile = null) }
}

data class ReportsUiState(
    val loading: Boolean = false,
    val generatedFile: File? = null,
    val error: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.generatedFile) {
        state.generatedFile?.let { file ->
            viewModel.consume()
            shareReceipt(context, file)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("التقارير") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (state.loading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { ReportCard(ReportType.ALL_CUSTOMERS, Icons.Filled.People) { viewModel.generate(it) } }
                item { ReportCard(ReportType.PAYMENTS, Icons.Filled.Payment) { viewModel.generate(it) } }
                item { ReportCard(ReportType.DEBTS, Icons.Filled.Receipt) { viewModel.generate(it) } }
                item { ReportCard(ReportType.OVERDUE, Icons.Filled.Warning) { viewModel.generate(it) } }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportCard(type: ReportType, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: (ReportType) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), onClick = { onClick(type) }) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(type.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ArrowForward, contentDescription = null)
        }
    }
}
