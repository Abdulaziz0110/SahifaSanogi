package uz.abdulaziz.quronsanoq.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import uz.abdulaziz.quronsanoq.BuildConfig
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.AppSettings
import uz.abdulaziz.quronsanoq.ui.components.ConfirmDialog
import uz.abdulaziz.quronsanoq.ui.components.SectionCard
import uz.abdulaziz.quronsanoq.ui.components.SectionTitle
import uz.abdulaziz.quronsanoq.ui.components.appViewModel

private val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

private fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DATE_TIME)

private fun backupFileName(prefix: String): String =
    prefix + "_" + DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(LocalDateTime.now()) + ".json"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(contentPadding: PaddingValues) {
    val vm = appViewModel { SettingsViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.messages.collect { id -> snackbar.showSnackbar(context.getString(id)) }
    }

    var confirmImport by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmSnapshot by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }
    val autoTargetLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.setAutoBackupTarget(uri)
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.setReminder(true, s.reminderHour, s.reminderMinute) else vm.notificationDenied()
    }

    val exportPrefix = stringResource(R.string.backup_file_prefix)
    val autoPrefix = stringResource(R.string.auto_backup_file_prefix)

    Scaffold(
        modifier = Modifier.padding(bottom = contentPadding.calculateBottomPadding()),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_settings)) }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            GoalsCard(settings = s, onSave = vm::saveCore)

            SectionCard {
                SectionTitle(stringResource(R.string.reminder_title))
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.reminder_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = s.reminderEnabled,
                        onCheckedChange = { on ->
                            if (!on) {
                                vm.setReminder(false, s.reminderHour, s.reminderMinute)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                vm.setReminder(true, s.reminderHour, s.reminderMinute)
                            }
                        }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.reminder_time), modifier = Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.time_hh_mm, s.reminderHour, s.reminderMinute),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            SectionCard {
                SectionTitle(stringResource(R.string.backup_title))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.backup_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (s.lastBackupAt == 0L) {
                        stringResource(R.string.backup_last_never)
                    } else {
                        stringResource(R.string.backup_last, formatTime(s.lastBackupAt))
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (s.lastBackupAt == 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { exportLauncher.launch(backupFileName(exportPrefix)) },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.backup_export)) }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { confirmImport = true },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.backup_import)) }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.auto_backup_title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = stringResource(R.string.auto_backup_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = s.autoBackupEnabled,
                        enabled = s.autoBackupUri != null,
                        onCheckedChange = { vm.setAutoBackupEnabled(it) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                AutoBackupStatus(s)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { autoTargetLauncher.launch(autoPrefix + ".json") },
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            stringResource(
                                if (s.autoBackupUri == null) R.string.auto_backup_choose else R.string.auto_backup_change
                            )
                        )
                    }
                    if (s.autoBackupUri != null) {
                        OutlinedButton(onClick = vm::runAutoBackupNow, enabled = !state.busy) {
                            Text(stringResource(R.string.auto_backup_now))
                        }
                    }
                }
            }

            SectionCard {
                SectionTitle(stringResource(R.string.snapshot_title))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.snapshot_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val snap = state.latestSnapshotAt
                OutlinedButton(
                    onClick = { confirmSnapshot = true },
                    enabled = snap != null && !state.busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (snap == null) {
                            stringResource(R.string.snapshot_none)
                        } else {
                            stringResource(R.string.snapshot_restore, formatTime(snap))
                        }
                    )
                }
            }

            SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)) {
                SectionTitle(stringResource(R.string.reset_title))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.reset_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { confirmReset = true }, enabled = !state.busy) {
                    Text(stringResource(R.string.reset_button), color = MaterialTheme.colorScheme.error)
                }
            }

            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmImport) {
        ConfirmDialog(
            title = stringResource(R.string.backup_import),
            message = stringResource(R.string.import_confirm),
            confirmText = stringResource(R.string.import_choose_file),
            destructive = true,
            onConfirm = {
                confirmImport = false
                importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            },
            onDismiss = { confirmImport = false }
        )
    }

    if (confirmSnapshot) {
        ConfirmDialog(
            title = stringResource(R.string.snapshot_title),
            message = stringResource(R.string.snapshot_confirm),
            destructive = true,
            onConfirm = {
                confirmSnapshot = false
                vm.restoreSnapshot()
            },
            onDismiss = { confirmSnapshot = false }
        )
    }

    if (confirmReset) {
        ResetDialog(
            onConfirm = {
                confirmReset = false
                vm.resetAll()
            },
            onDismiss = { confirmReset = false }
        )
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = s.reminderHour,
            initialMinute = s.reminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.reminder_time)) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    showTimePicker = false
                    vm.setReminder(s.reminderEnabled, pickerState.hour, pickerState.minute)
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun AutoBackupStatus(s: AppSettings) {
    val text = when {
        s.autoBackupUri == null -> stringResource(R.string.auto_backup_no_file)
        !s.lastAutoBackupOk -> stringResource(R.string.auto_backup_last_failed)
        s.lastAutoBackupAt == 0L -> stringResource(R.string.auto_backup_pending)
        else -> stringResource(R.string.auto_backup_last, formatTime(s.lastAutoBackupAt))
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (s.autoBackupUri != null && !s.lastAutoBackupOk) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    )
}

@Composable
private fun GoalsCard(settings: AppSettings, onSave: (Int, Int, Int, Int) -> Unit) {
    var goal by rememberSaveable(settings.dailyGoalMinutes) { mutableStateOf(settings.dailyGoalMinutes.toString()) }
    var target by rememberSaveable(settings.targetCount) { mutableStateOf(settings.targetCount.toString()) }
    var total by rememberSaveable(settings.totalPages) { mutableStateOf(settings.totalPages.toString()) }
    var khatm by rememberSaveable(settings.khatmCount) { mutableStateOf(settings.khatmCount.toString()) }
    var confirm by remember { mutableStateOf(false) }

    val g = goal.toIntOrNull()
    val t = target.toIntOrNull()
    val p = total.toIntOrNull()
    val k = khatm.toIntOrNull()
    val valid = g != null && g in 1..600 && t != null && t in 1..100_000 && p != null && p in 1..2000 && k != null && k >= 0

    SectionCard {
        SectionTitle(stringResource(R.string.goals_title))
        Spacer(Modifier.height(10.dp))
        NumberField(stringResource(R.string.goal_daily_minutes), goal) { goal = it }
        NumberField(stringResource(R.string.goal_target_count), target) { target = it }
        NumberField(stringResource(R.string.goal_total_pages), total) { total = it }
        NumberField(stringResource(R.string.goal_khatm), khatm) { khatm = it }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { confirm = true }, enabled = valid, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.action_save))
        }
    }

    if (confirm && g != null && t != null && p != null && k != null) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_title),
            message = stringResource(
                if (p != settings.totalPages) R.string.goals_confirm_total else R.string.goals_confirm
            ),
            onConfirm = {
                confirm = false
                onSave(t, p, k, g)
            },
            onDismiss = { confirm = false }
        )
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() }.take(6)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    )
}

@Composable
private fun ResetDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    val word = stringResource(R.string.reset_word)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reset_title)) },
        text = {
            Column {
                Text(stringResource(R.string.reset_confirm, word))
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = typed, onValueChange = { typed = it.take(20) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = typed.trim() == word) {
                Text(stringResource(R.string.reset_button), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
