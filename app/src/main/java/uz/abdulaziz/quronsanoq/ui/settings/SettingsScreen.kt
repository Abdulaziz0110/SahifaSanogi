package uz.abdulaziz.quronsanoq.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import uz.abdulaziz.quronsanoq.BuildConfig
import uz.abdulaziz.quronsanoq.LocalSnackbar
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.mushaf.FontPackState
import uz.abdulaziz.quronsanoq.engine.AudioPlan
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.LinearMeter
import uz.abdulaziz.quronsanoq.ui.kit.PaperTopBar
import uz.abdulaziz.quronsanoq.ui.kit.PrimaryButton
import uz.abdulaziz.quronsanoq.ui.kit.SCard
import uz.abdulaziz.quronsanoq.ui.kit.SDivider
import uz.abdulaziz.quronsanoq.ui.kit.SIcon
import uz.abdulaziz.quronsanoq.ui.kit.SRow
import uz.abdulaziz.quronsanoq.ui.kit.SSwitchRow
import uz.abdulaziz.quronsanoq.ui.kit.SahifaDialog
import uz.abdulaziz.quronsanoq.ui.kit.SectionTitle
import uz.abdulaziz.quronsanoq.ui.kit.Segmented
import uz.abdulaziz.quronsanoq.ui.kit.Stepper
import uz.abdulaziz.quronsanoq.ui.kit.TextAction
import uz.abdulaziz.quronsanoq.ui.reader.FontPackBlock
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa
import uz.abdulaziz.quronsanoq.update.CrashLog
import uz.abdulaziz.quronsanoq.update.UpdateState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val vm = appViewModel { SettingsViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val fontPack by vm.fontPack.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val s = state.settings
    val c = Sahifa.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbar = LocalSnackbar.current
    var confirm by rememberSaveable { mutableStateOf("") }
    var pendingImport by rememberSaveable { mutableStateOf<String?>(null) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    var reciters by rememberSaveable { mutableStateOf(false) }
    var info by rememberSaveable { mutableStateOf("") }

    val messages = vm.messages
    val strings = context.resources
    LaunchedEffect(messages) {
        messages.collect { id -> snackbar.showSnackbar(strings.getString(id)) }
    }

    val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImport = uri.toString()
    }
    val autoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.setAutoBackupTarget(uri)
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.setReminder(true, s.reminderHour, s.reminderMinute) else vm.notificationDenied()
    }
    val copiedMsg = stringResource(R.string.copied)
    val noCrash = stringResource(R.string.no_crash)

    Column(Modifier.fillMaxSize()) {
        PaperTopBar(stringResource(R.string.settings_title), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(R.string.settings_goals))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 0.dp) {
                StepRow(stringResource(R.string.settings_daily_goal), stringResource(R.string.settings_daily_goal_sub)) {
                    Stepper(s.dailyGoalMinutes, vm::setGoal, 5..600, step = 5)
                }
                SDivider()
                StepRow(stringResource(R.string.settings_target), stringResource(R.string.settings_target_sub)) {
                    Stepper(s.targetCount, vm::setTarget, 1..200)
                }
                SDivider()
                StepRow(stringResource(R.string.settings_khatm), null) { Stepper(s.khatmCount, vm::setKhatm, 0..999) }
            }

            SectionTitle(stringResource(R.string.settings_reminder))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 0.dp) {
                SSwitchRow(stringResource(R.string.settings_reminder_on), s.reminderEnabled, { on ->
                    if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.setReminder(on, s.reminderHour, s.reminderMinute)
                    }
                }, subtitle = stringResource(R.string.settings_reminder_sub))
                SDivider()
                SRow(
                    title = stringResource(R.string.settings_reminder_time),
                    titleStyle = Sahifa.type.bodyStrong,
                    trailing = { Text("%02d:%02d".format(s.reminderHour, s.reminderMinute), style = Sahifa.type.name, color = c.accent) },
                    onClick = { showTime = true }
                )
            }

            SectionTitle(stringResource(R.string.settings_look))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 0.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.settings_theme), style = Sahifa.type.bodyStrong, color = c.ink)
                    Spacer(Modifier.height(8.dp))
                    Segmented(
                        listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                        s.themeMode, vm::setTheme
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(stringResource(R.string.settings_page_color), style = Sahifa.type.bodyStrong, color = c.ink)
                    Spacer(Modifier.height(8.dp))
                    Segmented(
                        listOf(stringResource(R.string.reader_theme_day), stringResource(R.string.reader_theme_sepia), stringResource(R.string.reader_theme_night)),
                        s.readerTheme, vm::setReaderTheme
                    )
                }
                SDivider()
                FontPackBlock(fontPack, s.useV1Font, vm::setUseV1, vm::downloadFonts, vm::cancelFonts)
                if (fontPack is FontPackState.Installed) {
                    TextAction(stringResource(R.string.font_pack_remove), { confirm = "fonts" }, Modifier.padding(start = 8.dp), color = c.inkSoft)
                }
                SDivider()
                SSwitchRow(stringResource(R.string.reader_keep_on), s.keepScreenOn, vm::setKeepScreenOn)
            }

            SectionTitle(stringResource(R.string.settings_audio))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 0.dp) {
                SRow(
                    title = stringResource(R.string.reciter),
                    subtitle = AudioPlan.reciter(s.reciterId).nameUz,
                    titleStyle = Sahifa.type.bodyStrong,
                    trailing = { SIcon(if (reciters) R.drawable.ic_chevron_down else R.drawable.ic_chevron, tint = c.inkSoft) },
                    onClick = { reciters = !reciters }
                )
                if (reciters) {
                    for (r in AudioPlan.RECITERS) {
                        SRow(
                            title = r.nameUz, subtitle = r.note.ifBlank { null }, titleStyle = Sahifa.type.body, minHeight = 54.dp,
                            leading = { SIcon(if (r.id == s.reciterId) R.drawable.ic_check_circle else R.drawable.ic_headphones, tint = if (r.id == s.reciterId) c.accent else c.inkSoft) },
                            onClick = { vm.setReciter(r.id) }
                        )
                    }
                }
                SDivider()
                SRow(
                    title = stringResource(R.string.settings_audio_cache),
                    subtitle = stringResource(R.string.settings_audio_cache_sub, state.audioBytes / 1_000_000),
                    titleStyle = Sahifa.type.bodyStrong,
                    trailing = { TextAction(stringResource(R.string.action_clear), vm::clearAudio, enabled = state.audioBytes > 0) }
                )
            }

            SectionTitle(stringResource(R.string.settings_backup))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 0.dp) {
                SRow(
                    title = stringResource(R.string.backup_export), subtitle = stringResource(R.string.backup_export_sub), titleStyle = Sahifa.type.bodyStrong,
                    leading = { SIcon(R.drawable.ic_backup, tint = c.accent) },
                    onClick = { exportLauncher.launch("sahifa-sanogi-$date.json") }
                )
                SDivider(inset = 56.dp)
                SRow(
                    title = stringResource(R.string.backup_import), subtitle = stringResource(R.string.backup_import_sub), titleStyle = Sahifa.type.bodyStrong,
                    leading = { SIcon(R.drawable.ic_download, tint = c.accent) },
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                )
                SDivider(inset = 56.dp)
                if (s.autoBackupUri == null) {
                    SRow(
                        title = stringResource(R.string.backup_auto), subtitle = stringResource(R.string.backup_auto_sub), titleStyle = Sahifa.type.bodyStrong,
                        leading = { SIcon(R.drawable.ic_update, tint = c.accent) },
                        onClick = { autoLauncher.launch("sahifa-sanogi-avto.json") }
                    )
                } else {
                    SSwitchRow(
                        stringResource(R.string.backup_auto), s.autoBackupEnabled, vm::setAutoBackupEnabled,
                        subtitle = if (s.lastAutoBackupAt > 0) stringResource(R.string.backup_last, fmtTime(s.lastAutoBackupAt)) else null
                    )
                    Row(Modifier.padding(start = 8.dp)) {
                        TextAction(stringResource(R.string.backup_now), vm::runAutoBackupNow)
                        TextAction(stringResource(R.string.backup_change_file), { autoLauncher.launch("sahifa-sanogi-avto.json") }, color = c.inkSoft)
                    }
                }
                val snap = state.latestSnapshotAt
                if (snap != null) {
                    SDivider(inset = 56.dp)
                    SRow(
                        title = stringResource(R.string.snapshot_restore), subtitle = stringResource(R.string.snapshot_sub, fmtTime(snap)),
                        titleStyle = Sahifa.type.bodyStrong,
                        leading = { SIcon(R.drawable.ic_undo, tint = c.accent) },
                        onClick = { confirm = "snapshot" }
                    )
                }
            }

            SectionTitle(stringResource(R.string.settings_app))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 0.dp) {
                UpdateRow(update, vm::checkUpdate, vm::installUpdate)
                SDivider(inset = 56.dp)
                SRow(
                    title = stringResource(R.string.whats_new_row), titleStyle = Sahifa.type.bodyStrong,
                    leading = { SIcon(R.drawable.ic_sparkle, tint = c.accent) },
                    onClick = { info = "new" }
                )
                SDivider(inset = 56.dp)
                SRow(
                    title = stringResource(R.string.copy_problem), subtitle = stringResource(R.string.copy_problem_sub), titleStyle = Sahifa.type.bodyStrong,
                    leading = { SIcon(R.drawable.ic_bug, tint = c.accent) },
                    onClick = {
                        clipboard.setText(AnnotatedString(CrashLog.report(context, noCrash)))
                        android.widget.Toast.makeText(context, copiedMsg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
                SDivider(inset = 56.dp)
                SRow(
                    title = stringResource(R.string.credits_title), titleStyle = Sahifa.type.bodyStrong,
                    leading = { SIcon(R.drawable.ic_info, tint = c.accent) },
                    onClick = { info = "credits" }
                )
                SDivider(inset = 56.dp)
                SRow(
                    title = stringResource(R.string.reset_title), subtitle = stringResource(R.string.reset_sub), titleStyle = Sahifa.type.bodyStrong,
                    titleColor = c.error,
                    leading = { SIcon(R.drawable.ic_trash, tint = c.error) },
                    onClick = { confirm = "reset" }
                )
            }
            Text(
                stringResource(R.string.version_line, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                style = Sahifa.type.small, color = c.inkSoft,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(16.dp)
            )
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(8.dp))
        }
    }

    pendingImport?.let { uri ->
        SahifaDialog(
            title = stringResource(R.string.import_confirm_title),
            text = stringResource(R.string.import_confirm_text),
            confirm = stringResource(R.string.action_restore),
            onConfirm = {
                vm.import(android.net.Uri.parse(uri))
                pendingImport = null
            },
            onDismiss = { pendingImport = null },
            dismiss = stringResource(R.string.action_cancel)
        )
    }
    when (confirm) {
        "reset" -> SahifaDialog(
            title = stringResource(R.string.reset_title), text = stringResource(R.string.reset_confirm),
            confirm = stringResource(R.string.action_reset), onConfirm = { vm.resetAll(); confirm = "" },
            onDismiss = { confirm = "" }, dismiss = stringResource(R.string.action_cancel), danger = true
        )
        "snapshot" -> SahifaDialog(
            title = stringResource(R.string.snapshot_restore), text = stringResource(R.string.snapshot_confirm),
            confirm = stringResource(R.string.action_restore), onConfirm = { vm.restoreSnapshot(); confirm = "" },
            onDismiss = { confirm = "" }, dismiss = stringResource(R.string.action_cancel)
        )
        "fonts" -> SahifaDialog(
            title = stringResource(R.string.font_pack_remove), text = stringResource(R.string.font_pack_remove_text),
            confirm = stringResource(R.string.action_delete), onConfirm = { vm.removeFonts(); confirm = "" },
            onDismiss = { confirm = "" }, dismiss = stringResource(R.string.action_cancel), danger = true
        )
    }
    when (info) {
        "new" -> SahifaDialog(
            title = stringResource(R.string.whats_new_title, BuildConfig.VERSION_NAME), confirm = stringResource(R.string.action_ok),
            onConfirm = { info = "" }, onDismiss = { info = "" }
        ) {
            for (line in stringArrayResource(R.array.whats_new_default)) Text("•  $line", style = Sahifa.type.body, color = c.ink, modifier = Modifier.padding(vertical = 3.dp))
        }
        "credits" -> SahifaDialog(
            title = stringResource(R.string.credits_title), text = stringResource(R.string.credits_text), confirm = stringResource(R.string.action_ok),
            onConfirm = { info = "" }, onDismiss = { info = "" }
        )
    }
    if (showTime) {
        val tp = rememberTimePickerState(s.reminderHour, s.reminderMinute, is24Hour = true)
        SahifaDialog(
            title = stringResource(R.string.settings_reminder_time),
            confirm = stringResource(R.string.action_save),
            onConfirm = {
                vm.setReminder(s.reminderEnabled, tp.hour, tp.minute)
                showTime = false
            },
            onDismiss = { showTime = false },
            dismiss = stringResource(R.string.action_cancel)
        ) {
            TimeInput(
                tp,
                colors = TimePickerDefaults.colors(
                    timeSelectorSelectedContainerColor = c.accentTint, timeSelectorSelectedContentColor = c.ink,
                    timeSelectorUnselectedContainerColor = c.cardAlt, timeSelectorUnselectedContentColor = c.ink
                )
            )
        }
    }
}

@Composable
private fun StepRow(title: String, subtitle: String?, control: @Composable () -> Unit) {
    val c = Sahifa.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Sahifa.type.bodyStrong, color = c.ink)
            if (subtitle != null) Text(subtitle, style = Sahifa.type.small, color = c.inkSoft)
        }
        control()
    }
}

@Composable
private fun UpdateRow(update: UpdateState, onCheck: () -> Unit, onInstall: () -> Unit) {
    val c = Sahifa.colors
    Column(Modifier.fillMaxWidth()) {
        SRow(
            title = stringResource(R.string.update_check),
            subtitle = when (update) {
                UpdateState.Checking -> stringResource(R.string.update_checking)
                UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
                is UpdateState.Downloading -> stringResource(R.string.update_downloading, (update.fraction * 100).toInt())
                is UpdateState.Ready -> stringResource(R.string.update_ready_version, update.info.versionName)
                is UpdateState.NeedsPermission -> stringResource(R.string.update_needs_permission)
                is UpdateState.Installing -> stringResource(R.string.update_installing)
                is UpdateState.Failed -> stringResource(
                    when (update.reason) {
                        UpdateState.Reason.NETWORK -> R.string.update_fail_network
                        UpdateState.Reason.CHECKSUM -> R.string.update_fail_checksum
                        UpdateState.Reason.INSTALL -> R.string.update_fail_install
                    }
                )
                UpdateState.Idle -> stringResource(R.string.version_line, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
            },
            titleStyle = Sahifa.type.bodyStrong,
            leading = { SIcon(R.drawable.ic_update, tint = c.accent) },
            onClick = onCheck
        )
        if (update is UpdateState.Downloading) LinearMeter(update.fraction, Modifier.padding(start = 56.dp, end = 18.dp, bottom = 12.dp))
        if (update is UpdateState.Ready || update is UpdateState.NeedsPermission) {
            PrimaryButton(stringResource(R.string.action_update), onInstall, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), icon = R.drawable.ic_download)
        }
    }
}

private fun fmtTime(millis: Long): String = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.ROOT).format(Date(millis))
