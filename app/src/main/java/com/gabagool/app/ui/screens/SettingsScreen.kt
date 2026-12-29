package com.gabagool.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.gabagool.app.BuildConfig
import com.gabagool.app.R
import com.gabagool.app.data.db.DatabaseMigrations
import com.gabagool.app.data.db.ReminderEntity
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.FoodMassUnit
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.domain.WeightUnit
import com.gabagool.app.ui.GabagoolViewModel
import com.gabagool.app.ui.components.InkButton
import com.gabagool.app.ui.components.InkOutlineButton
import com.gabagool.app.ui.components.InkTabs
import com.gabagool.app.ui.components.LabelDialog
import com.gabagool.app.ui.components.OutlineWidth
import com.gabagool.app.ui.components.Section
import com.gabagool.app.ui.theme.Ink
import com.gabagool.app.ui.theme.InkSoft
import com.gabagool.app.ui.theme.LabelPaper
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(viewModel: GabagoolViewModel) {
    val settings by viewModel.settings.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        pendingImport = uri
    }

    val energyUnit = settings.energyUnitEnum()
    var dailyKcalText by remember(settings.dailyTargetKcal, energyUnit) {
        mutableStateOf(UnitConverter.energyValue(settings.dailyTargetKcal.toDouble(), energyUnit))
    }
    var maintKcalText by remember(settings.maintenanceKcal, energyUnit) {
        mutableStateOf(UnitConverter.energyValue(settings.maintenanceKcal.toDouble(), energyUnit))
    }
    var proteinText by remember(settings.proteinTargetG) { mutableStateOf(settings.proteinTargetG.toString()) }
    var fiberText by remember(settings.fiberTargetG) { mutableStateOf(settings.fiberTargetG.toString()) }
    var rolloverText by remember(settings.rolloverHour) { mutableStateOf(settings.rolloverHour.toString()) }

    var showReminderDialog by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Generic Reminders Section
        item {
            Section(stringResource(R.string.reminders_title)) {
                if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    InkOutlineButton(
                        onClick = { notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.reminder_permission_needed))
                    }
                }

                if (reminders.isEmpty()) {
                    Text(
                        text = "No reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    reminders.forEach { reminder ->
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(onClickLabel = "Edit") { editingReminder = reminder }
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${String.format(Locale.US, "%02d:%02d", reminder.hour, reminder.minute)}  ${reminder.title}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = listOf(formatDaysMask(reminder.daysOfWeekMask), reminder.message)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSoft
                                )
                            }
                            Switch(
                                checked = reminder.enabled,
                                onCheckedChange = { viewModel.toggleReminder(reminder, it) }
                            )
                            IconButton(onClick = { viewModel.deleteReminder(reminder) }) {
                                Icon(Icons.Default.Delete, "Delete reminder", Modifier.size(18.dp), tint = InkSoft)
                            }
                        }
                    }
                }
                InkOutlineButton(onClick = { showReminderDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.reminder_add))
                }
            }
        }

        // Daily Targets & Rollover
        item {
            Section(stringResource(R.string.settings_targets)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dailyKcalText,
                        onValueChange = { dailyKcalText = it },
                        label = { Text("${stringResource(R.string.settings_daily_kcal)} (${energyUnit.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maintKcalText,
                        onValueChange = { maintKcalText = it },
                        label = { Text("${stringResource(R.string.settings_maintenance_kcal)} (${energyUnit.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proteinText,
                        onValueChange = { proteinText = it },
                        label = { Text(stringResource(R.string.settings_protein_g)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fiberText,
                        onValueChange = { fiberText = it },
                        label = { Text(stringResource(R.string.settings_fiber_g)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = rolloverText,
                    onValueChange = { rolloverText = it },
                    label = { Text(stringResource(R.string.settings_rollover_hour)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                InkButton(
                    onClick = {
                        viewModel.updateSettings { cur ->
                            cur.copy(
                                dailyTargetKcal = energyFieldToKcal(dailyKcalText, energyUnit) ?: cur.dailyTargetKcal,
                                maintenanceKcal = energyFieldToKcal(maintKcalText, energyUnit) ?: cur.maintenanceKcal,
                                proteinTargetG = proteinText.trim().toIntOrNull()?.coerceIn(20, 400) ?: cur.proteinTargetG,
                                fiberTargetG = fiberText.trim().toIntOrNull()?.coerceIn(5, 150) ?: cur.fiberTargetG,
                                rolloverHour = rolloverText.trim().toIntOrNull()?.coerceIn(0, 6) ?: cur.rolloverHour
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Targets")
                }
            }
        }

        // Display & Units (Backwards-Compatible Canonical Conversion)
        item {
            Section(stringResource(R.string.settings_display)) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.settings_rpg_hud))
                    Switch(
                        checked = settings.rpgHudMode,
                        onCheckedChange = { enabled ->
                            viewModel.updateSettings { it.copy(rpgHudMode = enabled) }
                        }
                    )
                }

                UnitSelectorRow(
                    label = stringResource(R.string.settings_weight_unit),
                    options = WeightUnit.entries.map { it.name to it.symbol },
                    selected = settings.weightUnit,
                    onSelect = { u -> viewModel.updateSettings { it.copy(weightUnit = u) } }
                )

                UnitSelectorRow(
                    label = stringResource(R.string.settings_food_unit),
                    options = FoodMassUnit.entries.map { it.name to it.symbol },
                    selected = settings.foodMassUnit,
                    onSelect = { u -> viewModel.updateSettings { it.copy(foodMassUnit = u) } }
                )

                UnitSelectorRow(
                    label = stringResource(R.string.settings_energy_unit),
                    options = EnergyUnit.entries.map { it.name to it.symbol },
                    selected = settings.energyUnit,
                    onSelect = { u -> viewModel.updateSettings { it.copy(energyUnit = u) } }
                )
            }
        }

        // Backup & Data Ownership
        item {
            Section(stringResource(R.string.settings_backup_title)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InkButton(
                        onClick = { exportLauncher.launch("gabagool-backup-${LocalDate.now()}.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Upload, null, Modifier.size(16.dp))
                        Text(" Export")
                    }
                    InkOutlineButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, null, Modifier.size(16.dp))
                        Text(" Import")
                    }
                }
                Text(
                    text = stringResource(
                        R.string.settings_version_fmt,
                        DatabaseMigrations.CURRENT_SCHEMA_VERSION,
                        BuildConfig.VERSION_NAME
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    pendingImport?.let { uri ->
        LabelDialog(
            onDismissRequest = { pendingImport = null },
            title = stringResource(R.string.import_confirm_title),
            text = { Text(stringResource(R.string.import_confirm_body)) },
            confirmButton = {
                InkButton(onClick = {
                    viewModel.importBackupFromUri(uri)
                    pendingImport = null
                }) { Text(stringResource(R.string.import_confirm_action)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    editingReminder?.let { reminder ->
        ReminderDialog(
            initial = reminder,
            onDismiss = { editingReminder = null },
            onSave = {
                viewModel.saveReminder(it)
                editingReminder = null
            }
        )
    }

    if (showReminderDialog) {
        ReminderDialog(
            initial = null,
            onDismiss = { showReminderDialog = false },
            onSave = { reminder ->
                viewModel.saveReminder(reminder)
                showReminderDialog = false
            }
        )
    }
}

private fun energyFieldToKcal(text: String, unit: EnergyUnit): Int? =
    text.trim().toDoubleOrNull()?.let { UnitConverter.displayToKcal(it, unit).roundToInt().coerceIn(800, 8000) }

@Composable
private fun UnitSelectorRow(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        InkTabs(
            labels = options.map { it.second },
            selected = options.indexOfFirst { it.first == selected },
            onSelect = { onSelect(options[it].first) },
            modifier = Modifier.width(136.dp)
        )
    }
}

@Composable
private fun ReminderDialog(
    initial: ReminderEntity?,
    onDismiss: () -> Unit,
    onSave: (ReminderEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var message by remember { mutableStateOf(initial?.message.orEmpty()) }
    var hourText by remember { mutableStateOf(String.format(Locale.US, "%02d", initial?.hour ?: 8)) }
    var minuteText by remember { mutableStateOf(String.format(Locale.US, "%02d", initial?.minute ?: 30)) }
    var daysMask by remember { mutableIntStateOf(initial?.daysOfWeekMask ?: 127) }
    val hour = hourText.trim().toIntOrNull()?.takeIf { it in 0..23 }
    val minute = minuteText.trim().toIntOrNull()?.takeIf { it in 0..59 }

    val dayLabels = listOf("M" to 1, "T" to 2, "W" to 4, "T" to 8, "F" to 16, "S" to 32, "S" to 64)

    LabelDialog(
        onDismissRequest = onDismiss,
        title = stringResource(if (initial == null) R.string.reminder_add else R.string.reminder_edit),
        text = {
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.reminder_title_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(stringResource(R.string.reminder_body_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it },
                        isError = hour == null,
                        label = { Text("Hour (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it },
                        isError = minute == null,
                        label = { Text("Min (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .border(OutlineWidth, Ink)
                ) {
                    dayLabels.forEach { (label, bit) ->
                        val active = (daysMask and bit) != 0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .background(if (active) Ink else Color.Transparent)
                                .toggleable(value = active, role = Role.Checkbox) { daysMask = daysMask xor bit }
                                .semantics { contentDescription = formatDaysMask(bit) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontWeight = FontWeight.SemiBold, color = if (active) LabelPaper else InkSoft)
                        }
                    }
                }
            }
        },
        confirmButton = {
            InkButton(
                onClick = {
                    if (hour == null || minute == null) return@InkButton
                    onSave(
                        ReminderEntity(
                            id = initial?.id ?: 0,
                            title = title.trim(),
                            message = message.trim(),
                            hour = hour,
                            minute = minute,
                            daysOfWeekMask = daysMask,
                            enabled = true
                        )
                    )
                },
                enabled = title.isNotBlank() && hour != null && minute != null && daysMask != 0
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

private fun formatDaysMask(mask: Int): String {
    if (mask == 127) return "Every day"
    if (mask == 31) return "Weekdays"
    if (mask == 96) return "Weekends"
    val names = listOf("Mon" to 1, "Tue" to 2, "Wed" to 4, "Thu" to 8, "Fri" to 16, "Sat" to 32, "Sun" to 64)
    return names.filter { (mask and it.second) != 0 }.joinToString(", ") { it.first }
}
