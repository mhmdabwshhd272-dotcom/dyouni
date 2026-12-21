package com.smartdebt.manager.ui.screens.settings

import android.net.Uri
import android.os.Process
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartdebt.manager.security.LockManager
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
    private val backupManager: BackupManager,
    private val lockManager: LockManager
) : ViewModel() {

    private val _state = MutableStateFlow(
        SettingsUiState(
            pinSet = lockManager.isPinSet(),
            biometricEnabled = lockManager.biometricEnabled
        )
    )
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

    fun setPin(pin: String) {
        lockManager.setPin(pin)
        _state.update { it.copy(pinSet = true, message = "تم تفعيل قفل التطبيق") }
    }

    fun verifyPin(pin: String): Boolean = lockManager.verifyPin(pin)

    fun changePin(newPin: String) {
        lockManager.setPin(newPin)
        _state.update { it.copy(message = "تم تغيير رمز الدخول") }
    }

    fun removePin() {
        lockManager.clearPin()
        _state.update {
            it.copy(pinSet = false, biometricEnabled = false, message = "تم إزالة قفل التطبيق")
        }
    }

    fun setBiometric(enabled: Boolean) {
        lockManager.biometricEnabled = enabled
        _state.update { it.copy(biometricEnabled = enabled) }
    }

    fun showMessage(message: String) = _state.update { it.copy(message = message) }

    fun consumeMessage() = _state.update { it.copy(message = null, backupFile = null) }
}

data class SettingsUiState(
    val loading: Boolean = false,
    val message: String? = null,
    val backupFile: File? = null,
    val restoreDone: Boolean = false,
    val pinSet: Boolean = false,
    val biometricEnabled: Boolean = false
)

private enum class PinDialog { SET, CHANGE, REMOVE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<PinDialog?>(null) }
    var showPrivacy by remember { mutableStateOf(false) }
if (showPrivacy) {
    PrivacyPolicyScreen(onBack = { showPrivacy = false })
    return
}

    val biometricAvailable = remember {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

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

    dialog?.let { mode ->
        PinDialogContent(
            mode = mode,
            onDismiss = { dialog = null },
            onVerify = viewModel::verifyPin,
            onSetPin = { pin ->
                if (mode == PinDialog.CHANGE) viewModel.changePin(pin) else viewModel.setPin(pin)
                dialog = null
            },
            onRemove = {
                viewModel.removePin()
                dialog = null
            },
            onError = viewModel::showMessage
        )
    }

    if (state.restoreDone) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("تمت الاستعادة بنجاح") },
            text = { Text("تم استبدال قاعدة البيانات. يجب إعادة تشغيل التطبيق الآن لتحميل البيانات المستعادة.") },
            confirmButton = {
                TextButton(onClick = { Process.killProcess(Process.myPid()) }) {
                    Text("إغلاق التطبيق")
                }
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
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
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
            SectionTitle("لغة التطبيق")

            Card(modifier = Modifier.fillMaxWidth()) {
                val ctx = LocalContext.current
                val prefs = remember { ctx.getSharedPreferences("settings", 0) }
                var selectedLang by remember { mutableStateOf(prefs.getString("app_lang", "ar") ?: "ar") }
                var showLangDialog by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Language"
                    ) 
                    Row(
    modifier = Modifier.fillMaxWidth().clickable { showLangDialog = true }.padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
) {Text(text = when (selectedLang) {
    "en" -> "English"
    "ku" -> "كوردي"
    "fa" -> "فارسي"
    else -> "عربي"
})
    Text(text = "›", style = MaterialTheme.typography.headlineMedium)
                    }
                    Text(
                        text = "سيتم تطبيق اللغة بعد إعادة تشغيل التطبيق",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
   
                        if (showLangDialog) {
    AlertDialog(
        onDismissRequest = { showLangDialog = false },
        title = { Text("اختر لغة التطبيق") },
        text = {
            Column {
                listOf("ar" to "عربي", "en" to "English", "ku" to "كوردي", "fa" to "فارسي").forEach { (code, label) ->
                    TextButton(onClick = {
                        selectedLang = code
                        prefs.edit().putString("app_lang", code).apply()
                        showLangDialog = false
                    }) {
                        Text(if (selectedLang == code) "✓ $label" else label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { showLangDialog = false }) { Text("إلغاء") }
        }
    )
                        }}
        
        SectionTitle("قفل التطبيق والأمان")

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("قفل التطبيق", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (state.pinSet) "مفعّل — يُطلب الرمز عند فتح التطبيق"
                                else "غير مفعّل",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (state.pinSet) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (!state.pinSet) {
                        Button(
                            onClick = { dialog = PinDialog.SET },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Password, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("تعيين رمز PIN (4 أرقام)")
                        }
                    } else {
                        Divider()

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("فتح بالبصمة", style = MaterialTheme.typography.bodyLarge)
                                if (!biometricAvailable) {
                                    Text(
                                        "البصمة غير متاحة على هذا الجهاز",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = state.biometricEnabled,
                                onCheckedChange = viewModel::setBiometric,
                                enabled = biometricAvailable
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { dialog = PinDialog.CHANGE },
                                modifier = Modifier.weight(1f)
                            ) { Text("تغيير الرمز") }
                            OutlinedButton(
                                onClick = { dialog = PinDialog.REMOVE },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) { Text("إزالة القفل") }
                        }
                    }
                }
            }

            SectionTitle("النسخ الاحتياطي")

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
                    Text("ديوني", style = MaterialTheme.typography.bodyLarge)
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
            OutlinedButton(onClick = { showPrivacy = true }, modifier = Modifier.fillMaxWidth()) { Text("سياسة الخصوصية") }
        }
    }
}

@Composable
private fun PinDialogContent(
    mode: PinDialog,
    onDismiss: () -> Unit,
    onVerify: (String) -> Boolean,
    onSetPin: (String) -> Unit,
    onRemove: () -> Unit,
    onError: (String) -> Unit
) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val title = when (mode) {
        PinDialog.SET -> "تعيين رمز PIN"
        PinDialog.CHANGE -> "تغيير رمز PIN"
        PinDialog.REMOVE -> "إزالة قفل التطبيق"
    }

    fun validPin(value: String) = value.length == LockManager.PIN_LENGTH

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mode != PinDialog.SET) {
                    PinField(
                        label = "الرمز الحالي",
                        value = current,
                        onValueChange = { current = it; error = null }
                    )
                }
                if (mode != PinDialog.REMOVE) {
                    PinField(
                        label = "الرمز الجديد",
                        value = newPin,
                        onValueChange = { newPin = it; error = null }
                    )
                    PinField(
                        label = "تأكيد الرمز الجديد",
                        value = confirm,
                        onValueChange = { confirm = it; error = null }
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (mode) {
                    PinDialog.SET -> {
                        when {
                            !validPin(newPin) -> error = "الرمز يجب أن يكون 4 أرقام"
                            newPin != confirm -> error = "الرمز وتأكيده غير متطابقين"
                            else -> onSetPin(newPin)
                        }
                    }
                    PinDialog.CHANGE -> {
                        when {
                            !onVerify(current) -> error = "الرمز الحالي غير صحيح"
                            !validPin(newPin) -> error = "الرمز الجديد يجب أن يكون 4 أرقام"
                            newPin != confirm -> error = "الرمز الجديد وتأكيده غير متطابقين"
                            else -> onSetPin(newPin)
                        }
                    }
                    PinDialog.REMOVE -> {
                        if (!onVerify(current)) {
                            error = "الرمز غير صحيح"
                        } else {
                            onRemove()
                        }
                    }
                }
            }) {
                Text(if (mode == PinDialog.REMOVE) "إزالة" else "حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun PinField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(input.filter { it.isDigit() }.take(LockManager.PIN_LENGTH))
        },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
    )
}
