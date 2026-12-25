package com.gabagool.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.gabagool.app.BuildConfig
import com.gabagool.app.R
import com.gabagool.app.data.db.DatabaseMigrations
import com.gabagool.app.data.db.ReminderEntity
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.FoodMassUnit
import com.gabagool.app.domain.WeightUnit
import com.gabagool.app.ui.GabagoolViewModel
import com.gabagool.app.ui.theme.EmeraldPrimary
import java.time.LocalDate
import java.util.Locale

@Composable
fun SettingsScreen(viewModel: GabagoolViewModel) {
    val settings by viewModel.settings.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    val context = LocalContext.current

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

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackupFromUri(uri)
    }

    var dailyKcalText by remember(settings.dailyTargetKcal) { mutableStateOf(settings.dailyTargetKcal.toString()) }
    var maintKcalText by remember(settings.maintenanceKcal) { mutableStateOf(settings.maintenanceKcal.toString()) }
    var proteinText by remember(settings.proteinTargetG) { mutableStateOf(settings.proteinTargetG.toString()) }
    var fiberText by remember(settings.fiberTargetG) { mutableStateOf(settings.fiberTargetG.toString()) }
    var rolloverText by remember(settings.rolloverHour) { mutableStateOf(settings.rolloverHour.toString()) }

    var showReminderDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Generic Reminders Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Button(onClick = { showReminderDialog = true }) {
                            Icon(Icons.Default.AddAlert, null, Modifier.size(16.dp))
                            Text(" Add")
                        }
                    }

                    if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OutlinedButton(
                            onClick = { notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.reminder_permission_needed))
                        }
                    }

                    if (reminders.isEmpty()) {
                        Text(
                            text = "Create generic recurring reminders for anything (weigh-in, hydration, fiber, meals, supplements).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        reminders.forEach { reminder ->
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${String.format(Locale.US, "%02d:%02d", reminder.hour, reminder.minute)} · ${reminder.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (reminder.message.isNotBlank()) {
                                        Text(
                                            text = reminder.message,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatDaysMask(reminder.daysOfWeekMask),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary
                                    )
                                }
                                Switch(
                                    checked = reminder.enabled,
                                    onCheckedChange = { viewModel.toggleReminder(reminder, it) }
                                )
                                IconButton(onClick = { viewModel.deleteReminder(reminder) }) {
                                    Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Targets & Rollover
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_targets),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dailyKcalText,
                            onValueChange = { dailyKcalText = it },
                            label = { Text(stringResource(R.string.settings_daily_kcal)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maintKcalText,
                            onValueChange = { maintKcalText = it },
                            label = { Text(stringResource(R.string.settings_maintenance_kcal)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = proteinText,
                            onValueChange = { proteinText = it },
                            label = { Text(stringResource(R.string.settings_protein_g)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fiberText,
                            onValueChange = { fiberText = it },
                            label = { Text(stringResource(R.string.settings_fiber_g)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = rolloverText,
                        onValueChange = { rolloverText = it },
                        label = { Text(stringResource(R.string.settings_rollover_hour)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            viewModel.updateSettings { cur ->
                                cur.copy(
                                    dailyTargetKcal = dailyKcalText.toIntOrNull()?.coerceIn(800, 8000) ?: cur.dailyTargetKcal,
                                    maintenanceKcal = maintKcalText.toIntOrNull()?.coerceIn(800, 8000) ?: cur.maintenanceKcal,
                                    proteinTargetG = proteinText.toIntOrNull()?.coerceIn(20, 400) ?: cur.proteinTargetG,
                                    fiberTargetG = fiberText.toIntOrNull()?.coerceIn(5, 150) ?: cur.fiberTargetG,
                                    rolloverHour = rolloverText.toIntOrNull()?.coerceIn(0, 6) ?: cur.rolloverHour
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Targets")
                    }
                }
            }
        }

        // Display & Units (Backwards-Compatible Canonical Conversion)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_display),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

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

                    Text(
                        text = stringResource(R.string.settings_unit_compat_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Backup & Data Ownership
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_backup_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("gabagool-backup-${LocalDate.now()}.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Upload, null, Modifier.size(16.dp))
                            Text(" Export")
                        }
                        OutlinedButton(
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
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showReminderDialog) {
        AddReminderDialog(
            onDismiss = { showReminderDialog = false },
            onSave = { reminder ->
                viewModel.saveReminder(reminder)
                showReminderDialog = false
            }
        )
    }
}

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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (key, display) ->
                FilterChip(
                    selected = selected == key,
                    onClick = { onSelect(key) },
                    label = { Text(display) }
                )
            }
        }
    }
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (ReminderEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var hourText by remember { mutableStateOf("08") }
    var minuteText by remember { mutableStateOf("30") }
    var daysMask by remember { mutableIntStateOf(127) }

    val dayLabels = listOf("M" to 1, "T" to 2, "W" to 4, "T" to 8, "F" to 16, "S" to 32, "S" to 64)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminder_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.reminder_title_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(stringResource(R.string.reminder_body_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it },
                        label = { Text("Hour (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it },
                        label = { Text("Min (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEach { (label, bit) ->
                        val active = (daysMask and bit) != 0
                        FilterChip(
                            selected = active,
                            onClick = { daysMask = daysMask xor bit },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val h = hourText.toIntOrNull()?.coerceIn(0, 23) ?: 8
                    val m = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    onSave(
                        ReminderEntity(
                            title = title.trim(),
                            message = message.trim(),
                            hour = h,
                            minute = m,
                            daysOfWeekMask = if (daysMask == 0) 127 else daysMask,
                            enabled = true
                        )
                    )
                },
                enabled = title.isNotBlank()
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
