package com.smartdebt.manager.ui.screens.settings

import android.net.Uri
import android.os.Process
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
import com.smartdebt.manager.utils.pdf.shareFile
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
                .onSuccess { file ->
                    _state.update {
                        it.copy(
                            loading = false,
                            backupFile = file,
                            message = "تم إنشاء النسخة الاحتياطية بنجاح"
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(loading = false, message = "فشل النسخ: ${e.message}") }
                }
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, message = null) }
            val success = backupManager.restoreBackup(uri)
            _state.update {
                it.copy(
                    loading = false,
                    restoreDone = success,
                    message = if (success) null else "فشلت استعادة النسخة الاحتياطية"
                )
            }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null, backupFile = null) }
}

data class SettingsUiState(
    val loading: Boolean = false,
    val message: String? = null,
    val backupFile: File? = null,
    val restoreDone: Boolean = false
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

    LaunchedEffect(state.backupFile) {
        state.backupFile?.let { file ->
            shareFile(context, file, "application/octet-stream")
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    if (state.restoreDone) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("تمت الاستعادة بنجاح") },
            text = {
                Text("تم استبدال قاعدة البيانات. يجب إعادة تشغيل التطبيق الآن لتحميل البيانات المستعادة.")
            },
            confirmButton = {
                TextButton(onClick = {
                    Process.killProcess(Process.myPid())
                }) { Text("إغلاق التطبيق") }
            }
        )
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
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionTitle("النسخ الاحتياطي والأمان")

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("نسخة احتياطية من البيانات", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "حفظ نسخة من جميع العملاء والديون والمعاملات ومشاركتها.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = viewModel::createBackup, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Backup, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("إنشاء نسخة احتياطية")
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("استعادة البيانات", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "استعادة البيانات من ملف نسخة احتياطية سابقة (‎.db‎). سيُطلب إغلاق التطبيق بعد الاستعادة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { restoreLauncher.launch("*/*") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("استعادة من ملف")
                    }
                }
            }

            SectionTitle("حول التطبيق")

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("مدير الديون الذكي", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "الإصدار 1.0.0",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "مصمم للاستخدام العربي مع دعم الدينار العراقي (IQD)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
    )
}
