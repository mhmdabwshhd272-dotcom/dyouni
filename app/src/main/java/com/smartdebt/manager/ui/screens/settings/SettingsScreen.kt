package com.smartdebt.manager.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.smartdebt.manager.utils.backup.BackupManager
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
class SettingsViewModel @Inject constructor(
    private val backupManager: BackupManager
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    fun createBackup() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, message = null) }
            runCatching { backupManager.createBackup() }
                .onSuccess { file -> _state.update { it.copy(loading = false, backupFile = file, message = "تم إنشاء النسخة الاحتياطية بنجاح") } }
                .onFailure { e -> _state.update { it.copy(loading = false, message = "فشل النسخ: ${e.message}") } }
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, message = null) }
            val success = backupManager.restoreBackup(uri)
            _state.update {
                it.copy(
                    loading = false,
                    message = if (success) "تمت الاستعادة بنجاح. يرجى إعادة تشغيل التطبيق." else "فشلت استعادة النسخة الاحتياطية"
                )
            }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null, backupFile = null) }
}

data class SettingsUiState(
    val loading: Boolean = false,
    val message: String? = null,
    val backupFile: File? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.restoreBackup(it) }
    }

    LaunchedEffect(state.message, state.backupFile) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
        state.backupFile?.let { file ->
            shareReceipt(context, file)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات") },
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("النسخ الاحتياطي والأمان", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("النسخ الاحتياطي لقاعدة البيانات", style = MaterialTheme.typography.bodyLarge)
                        Text("حفظ نسخة من جميع العملاء والديون والمعاملات ومشاركتها.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = viewModel::createBackup, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Backup, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("إنشاء نسخة احتياطية")
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("استعادة البيانات", style = MaterialTheme.typography.bodyLarge)
                        Text("استعادة البيانات من ملف نسخة احتياطية سابقة (.db)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { restoreLauncher.launch("*/*") }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Restore, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("استعادة من ملف")
                        }
                    }
                }

                Text("حول التطبيق", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("مدير الديون الذكي (Smart Debt Manager)", style = MaterialTheme.typography.bodyLarge)
                        Text("الإصدار 1.0.0", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("مصمم خصيصاً للمجتمع العربي مع دعم العملة العراقية (IQD)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
