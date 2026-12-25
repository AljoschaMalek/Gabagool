package com.gabagool.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gabagool.app.R
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.data.db.FoodLogEntity
import com.gabagool.app.data.db.MealPresetEntity
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.FoodMassUnit
import com.gabagool.app.domain.LogicalDateCalculator
import com.gabagool.app.domain.MathExpressionParser
import com.gabagool.app.domain.NutritionCalculator
import com.gabagool.app.domain.QuickAddParser
import com.gabagool.app.domain.SolverSuggestion
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.domain.UnitHint
import com.gabagool.app.ui.GabagoolViewModel
import com.gabagool.app.ui.TodayDashboardState
import com.gabagool.app.ui.theme.AmberProtein
import com.gabagool.app.ui.theme.CyanFiber
import com.gabagool.app.ui.theme.EmeraldPrimary
import com.gabagool.app.ui.theme.MaintenanceSage
import com.gabagool.app.ui.theme.RoseOver
import com.gabagool.app.ui.theme.VioletCarbs
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TodayScreen(viewModel: GabagoolViewModel) {
    val state by viewModel.dashboardState.collectAsState()
    val allFoods by viewModel.allFoods.collectAsState()
    val mealPresets by viewModel.mealPresets.collectAsState()
    val barcodeState by viewModel.barcodeState.collectAsState()

    var quickInput by remember { mutableStateOf("") }
    var forceGrams by remember { mutableStateOf(false) }

    var showQuickEstimate by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showBowlMode by remember { mutableStateOf(false) }
    var showMacroSolver by remember { mutableStateOf(false) }
    var showPresets by remember { mutableStateOf(false) }

    val parsedQuick = remember(quickInput) { QuickAddParser.parse(quickInput) }
    val matchedFoods = remember(parsedQuick.query, allFoods) {
        if (parsedQuick.query.isBlank()) emptyList()
        else viewModel.rankFoods(parsedQuick.query).take(5)
    }
    val topMatch = matchedFoods.firstOrNull()

    val energyUnit = state.settings.energyUnitEnum()
    val massUnit = state.settings.foodMassUnitEnum()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Date Navigation & Maintenance Toggle
        item {
            DateAndMaintenanceHeader(
                state = state,
                onPrevDay = { viewModel.shiftDate(-1) },
                onNextDay = { viewModel.shiftDate(1) },
                onJumpToday = { viewModel.jumpToToday() },
                onToggleMaintenance = { viewModel.toggleMaintenanceDay() }
            )
        }

        // HUD Card (RPG or Clean)
        item {
            MacroHudCard(state = state, energyUnit = energyUnit)
        }

        // Weekly Calorie Bank Strip
        item {
            WeeklyBankCard(state = state, energyUnit = energyUnit)
        }

        // Blazing-Fast Shorthand Quick-Add Bar
        item {
            QuickAddSection(
                quickInput = quickInput,
                onInputChange = { quickInput = it },
                forceGrams = forceGrams,
                onToggleForceGrams = { forceGrams = !forceGrams },
                parsedQuick = parsedQuick,
                matches = matchedFoods,
                massUnit = massUnit,
                energyUnit = energyUnit,
                onSubmitFood = { food ->
                    viewModel.logQuickAdd(quickInput, food, forceGrams)
                    quickInput = ""
                    forceGrams = false
                },
                onImeDone = {
                    if (topMatch != null) {
                        viewModel.logQuickAdd(quickInput, topMatch, forceGrams)
                        quickInput = ""
                        forceGrams = false
                    }
                }
            )
        }

        // Action Chips Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { showQuickEstimate = true },
                    label = { Text(stringResource(R.string.action_quick_estimate)) },
                    leadingIcon = { Icon(Icons.Default.Bolt, null, Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = {
                        viewModel.resetBarcodeState()
                        showBarcodeScanner = true
                    },
                    label = { Text(stringResource(R.string.action_scan_barcode)) },
                    leadingIcon = { Icon(Icons.Default.QrCodeScanner, null, Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { showBowlMode = true },
                    label = { Text(stringResource(R.string.action_bowl_mode)) },
                    leadingIcon = { Icon(Icons.Default.Scale, null, Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { showMacroSolver = true },
                    label = { Text(stringResource(R.string.action_macro_solver)) },
                    leadingIcon = { Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { viewModel.copyYesterday() },
                    label = { Text(stringResource(R.string.action_copy_yesterday)) },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { showPresets = true },
                    label = { Text(stringResource(R.string.action_presets)) },
                    leadingIcon = { Icon(Icons.Default.RestaurantMenu, null, Modifier.size(18.dp)) }
                )
            }
        }

        // Log Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Logged Today (${state.logs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (state.totals.kcal > 0) {
                    Text(
                        text = "${stringResource(R.string.hud_satiety_score)}: ${state.satietyScore}/100",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanFiber
                    )
                }
            }
        }

        if (state.logs.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "Nothing logged yet. Try typing \"mq 250\" or \"hf 80\" above, or scan a barcode.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(state.logs, key = { it.id }) { log ->
                FoodLogRow(
                    log = log,
                    energyUnit = energyUnit,
                    massUnit = massUnit,
                    onDelete = { viewModel.deleteLog(log) }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showQuickEstimate) {
        QuickEstimateDialog(
            onDismiss = { showQuickEstimate = false },
            onSave = { label, kcal, p, c, f, fib ->
                viewModel.logQuickEstimate(label, kcal, p, c, f, fib)
                showQuickEstimate = false
            }
        )
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            state = barcodeState,
            onLookupBarcode = { viewModel.lookupBarcode(it) },
            onSaveAndLog = { food, grams ->
                viewModel.saveScannedFoodAndLog(food, grams)
                showBarcodeScanner = false
            },
            onReset = { viewModel.resetBarcodeState() },
            onDismiss = { showBarcodeScanner = false }
        )
    }

    if (showBowlMode) {
        KitchenScaleBowlDialog(
            allFoods = allFoods,
            rankFoods = { viewModel.rankFoods(it) },
            onDismiss = { showBowlMode = false },
            onLogBowl = { items ->
                viewModel.logBowlItems(items)
                showBowlMode = false
            }
        )
    }

    if (showMacroSolver) {
        val suggestions = remember(state.totals, state.effectiveKcalTarget, allFoods) {
            viewModel.solveRemainingMacros()
        }
        MacroSolverDialog(
            suggestions = suggestions,
            energyUnit = energyUnit,
            onLogSuggestion = {
                viewModel.logSolverSuggestion(it)
                showMacroSolver = false
            },
            onDismiss = { showMacroSolver = false }
        )
    }

    if (showPresets) {
        MealPresetsDialog(
            presets = mealPresets,
            hasTodayLogs = state.logs.any { it.foodId != null },
            onLogPreset = { preset, mult ->
                viewModel.logPreset(preset, mult)
                showPresets = false
            },
            onSaveTodayAsPreset = { name ->
                viewModel.saveTodayAsPreset(name)
            },
            onDeletePreset = { viewModel.deletePreset(it) },
            onDismiss = { showPresets = false }
        )
    }
}

@Composable
private fun DateAndMaintenanceHeader(
    state: TodayDashboardState,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToday: () -> Unit,
    onToggleMaintenance: () -> Unit
) {
    val logicalToday = remember(state.settings.rolloverHour) {
        LogicalDateCalculator.logicalDateFor(rolloverHour = state.settings.rolloverHour)
    }
    val formatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US) }
    val dateTitle = when (state.selectedDate) {
        logicalToday -> "Today · ${state.selectedDate.format(formatter)}"
        logicalToday.minusDays(1) -> "Yesterday · ${state.selectedDate.format(formatter)}"
        else -> state.selectedDate.format(formatter)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevDay) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
            }
            Text(
                text = dateTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onJumpToday() }
            )
            IconButton(onClick = onNextDay) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
            }
        }

        FilterChip(
            selected = state.isMaintenanceDay,
            onClick = onToggleMaintenance,
            label = {
                Text(
                    text = if (state.isMaintenanceDay) "Maint. ON" else "Maint.",
                    style = MaterialTheme.typography.labelSmall
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Default.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (state.isMaintenanceDay) MaintenanceSage else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    }
}

@Composable
private fun MacroHudCard(
    state: TodayDashboardState,
    energyUnit: EnergyUnit
) {
    val rpg = state.settings.rpgHudMode
    val remainingKcal = state.effectiveKcalTarget - state.totals.kcal
    val kcalProgress = (state.totals.kcal / state.effectiveKcalTarget.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f)
    val isOver = remainingKcal < -50.0 && !state.isMaintenanceDay

    val budgetBarColor = when {
        state.isMaintenanceDay -> MaintenanceSage
        isOver -> RoseOver
        else -> EmeraldPrimary
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.isMaintenanceDay) {
                Text(
                    text = stringResource(R.string.hud_maintenance_active),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaintenanceSage,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Primary Energy Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = if (rpg) stringResource(R.string.hud_budget_rpg) else stringResource(R.string.hud_budget_clean),
                        style = MaterialTheme.typography.labelLarge,
                        color = budgetBarColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (remainingKcal >= 0) {
                            "${UnitConverter.formatEnergy(remainingKcal, energyUnit)} ${stringResource(R.string.hud_remaining).lowercase()}"
                        } else {
                            "${UnitConverter.formatEnergy(abs(remainingKcal), energyUnit)} ${stringResource(R.string.hud_over).lowercase()}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isOver) RoseOver else MaterialTheme.colorScheme.onSurface
                    )
                }
                LinearProgressIndicator(
                    progress = { kcalProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = budgetBarColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    text = "${UnitConverter.formatEnergy(state.totals.kcal, energyUnit)} / ${UnitConverter.formatEnergy(state.effectiveKcalTarget.toDouble(), energyUnit)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Protein & Fiber Bars side by side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HudSubBar(
                    label = if (rpg) stringResource(R.string.hud_protein_rpg) else stringResource(R.string.hud_protein_clean),
                    current = state.totals.proteinG,
                    target = state.settings.proteinTargetG.toDouble(),
                    color = AmberProtein,
                    modifier = Modifier.weight(1f)
                )
                HudSubBar(
                    label = if (rpg) stringResource(R.string.hud_fiber_rpg) else stringResource(R.string.hud_fiber_clean),
                    current = state.totals.fiberG,
                    target = state.settings.fiberTargetG.toDouble(),
                    color = CyanFiber,
                    modifier = Modifier.weight(1f)
                )
            }

            // Compact Carbs / Fat / Satiety Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${stringResource(R.string.hud_carbs)}: ${state.totals.carbsG.roundToInt()}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = VioletCarbs
                )
                Text(
                    text = "${stringResource(R.string.hud_fat)}: ${state.totals.fatG.roundToInt()}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Shield: ${state.satietyScore}%",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = CyanFiber
                )
            }
        }
    }
}

@Composable
private fun HudSubBar(
    label: String,
    current: Double,
    target: Double,
    color: Color,
    modifier: Modifier = Modifier
) {
    val progress = (current / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
            Text("${current.roundToInt()}/${target.roundToInt()}g", style = MaterialTheme.typography.labelSmall)
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun WeeklyBankCard(state: TodayDashboardState, energyUnit: EnergyUnit) {
    val banked = state.weeklyBank.bankedKcal
    val isPositive = banked >= 0.0
    val formatted = UnitConverter.formatEnergy(abs(banked), energyUnit)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.hud_weekly_bank_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${state.weeklyBank.activeDays} active day(s) in window",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (isPositive) {
                    stringResource(R.string.hud_banked_fmt, "+$formatted")
                } else {
                    stringResource(R.string.hud_over_bank_fmt, "-$formatted")
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isPositive) EmeraldPrimary else RoseOver
            )
        }
    }
}

@Composable
private fun QuickAddSection(
    quickInput: String,
    onInputChange: (String) -> Unit,
    forceGrams: Boolean,
    onToggleForceGrams: () -> Unit,
    parsedQuick: com.gabagool.app.domain.ParsedQuickAdd,
    matches: List<FoodItemEntity>,
    massUnit: FoodMassUnit,
    energyUnit: EnergyUnit,
    onSubmitFood: (FoodItemEntity) -> Unit,
    onImeDone: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = quickInput,
            onValueChange = onInputChange,
            placeholder = { Text(stringResource(R.string.quick_add_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onImeDone() }),
            trailingIcon = {
                if (quickInput.isNotBlank() && parsedQuick.amount != null) {
                    TextButton(onClick = onToggleForceGrams) {
                        Text(if (forceGrams) "g" else "auto")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        if (matches.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column {
                    matches.forEachIndexed { idx, food ->
                        val effectiveParsed = if (forceGrams && parsedQuick.amount != null) {
                            parsedQuick.copy(unitHint = UnitHint.GRAMS)
                        } else {
                            parsedQuick
                        }
                        val resolved = QuickAddParser.resolveGrams(
                            parsed = effectiveParsed,
                            defaultPortionLabel = food.defaultPortionLabel,
                            defaultPortionGrams = food.defaultPortionGrams,
                            preferredMassUnit = massUnit
                        )
                        val macros = NutritionCalculator.macrosForGrams(
                            grams = resolved.canonicalGrams,
                            kcalPer100g = food.kcalPer100g,
                            proteinPer100g = food.proteinPer100g,
                            carbsPer100g = food.carbsPer100g,
                            fatPer100g = food.fatPer100g,
                            fiberPer100g = food.fiberPer100g
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSubmitFood(food) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = food.displayName(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val qtyText = if (resolved.unitLabel == "g") {
                                    UnitConverter.formatFoodMass(resolved.canonicalGrams, massUnit)
                                } else {
                                    "${formatQty(resolved.inputQuantity)} ${resolved.unitLabel} (${UnitConverter.formatFoodMass(resolved.canonicalGrams, massUnit)})"
                                }
                                Text(
                                    text = "$qtyText · ${macros.proteinG.roundToInt()}g P · ${macros.fiberG.roundToInt()}g Fib",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = UnitConverter.formatEnergy(macros.kcal, energyUnit),
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (idx < matches.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodLogRow(
    log: FoodLogEntity,
    energyUnit: EnergyUnit,
    massUnit: FoodMassUnit,
    onDelete: () -> Unit
) {
    val satiety = remember(log) {
        NutritionCalculator.satietyScore(
            com.gabagool.app.domain.MacroTotals(
                kcal = log.kcal,
                proteinG = log.proteinG,
                carbsG = log.carbsG,
                fatG = log.fatG,
                fiberG = log.fiberG,
                totalGrams = log.canonicalGrams
            )
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = log.labelSnapshot,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val portionSummary = when {
                    log.isQuickEstimate -> "Quick estimate"
                    log.unitLabel == "g" || log.unitLabel == "oz" -> UnitConverter.formatFoodMass(log.canonicalGrams, massUnit)
                    else -> "${formatQty(log.inputQuantity)} ${log.unitLabel} (${UnitConverter.formatFoodMass(log.canonicalGrams, massUnit)})"
                }
                Text(
                    text = "$portionSummary · P ${log.proteinG.roundToInt()}g · C ${log.carbsG.roundToInt()}g · F ${log.fatG.roundToInt()}g · Fib ${log.fiberG.roundToInt()}g",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = UnitConverter.formatEnergy(log.kcal, energyUnit),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldPrimary
                )
                if (!log.isQuickEstimate && satiety >= 60) {
                    Text(
                        text = "Shield $satiety",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanFiber
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickEstimateDialog(
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, Double, Double, Double) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var fiber by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.quick_estimate_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.label_name)) },
                    placeholder = { Text("e.g. Döner, Restaurant Pasta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text(stringResource(R.string.label_calories)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it },
                        label = { Text("Prot (g)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fiber,
                        onValueChange = { fiber = it },
                        label = { Text("Fiber (g)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it },
                        label = { Text("Carbs (g)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it },
                        label = { Text("Fat (g)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val k = MathExpressionParser.evaluate(kcal) ?: return@Button
                    onSave(
                        label,
                        k,
                        MathExpressionParser.evaluate(protein) ?: 0.0,
                        MathExpressionParser.evaluate(carbs) ?: 0.0,
                        MathExpressionParser.evaluate(fat) ?: 0.0,
                        MathExpressionParser.evaluate(fiber) ?: 0.0
                    )
                },
                enabled = (MathExpressionParser.evaluate(kcal) ?: 0.0) > 0.0
            ) {
                Text(stringResource(R.string.action_log))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun KitchenScaleBowlDialog(
    allFoods: List<FoodItemEntity>,
    rankFoods: (String) -> List<FoodItemEntity>,
    onDismiss: () -> Unit,
    onLogBowl: (List<Pair<FoodItemEntity, Double>>) -> Unit
) {
    var lastReading by remember { mutableDoubleStateOf(0.0) }
    var tareText by remember { mutableStateOf("0") }
    var foodQuery by remember { mutableStateOf("") }
    var readingText by remember { mutableStateOf("") }
    val bowlItems = remember { mutableStateListOf<Pair<FoodItemEntity, Double>>() }

    val matches = remember(foodQuery, allFoods) {
        if (foodQuery.isBlank()) allFoods.take(4) else rankFoods(foodQuery).take(4)
    }
    var selectedFood by remember(matches) { mutableStateOf(matches.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bowl_mode_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.bowl_mode_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (bowlItems.isEmpty()) {
                    OutlinedTextField(
                        value = tareText,
                        onValueChange = {
                            tareText = it
                            lastReading = MathExpressionParser.evaluate(it) ?: 0.0
                        },
                        label = { Text(stringResource(R.string.bowl_tare_weight)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = "Current scale weight: ${lastReading.roundToInt()} g",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldPrimary
                    )
                }

                OutlinedTextField(
                    value = foodQuery,
                    onValueChange = { foodQuery = it },
                    label = { Text("Pick next ingredient (alias or name)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    matches.forEach { food ->
                        FilterChip(
                            selected = selectedFood?.id == food.id,
                            onClick = { selectedFood = food },
                            label = { Text(food.nameEn, maxLines = 1) }
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = readingText,
                        onValueChange = { readingText = it },
                        label = { Text(stringResource(R.string.bowl_current_reading)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val newReading = MathExpressionParser.evaluate(readingText) ?: return@Button
                            val delta = newReading - lastReading
                            val food = selectedFood ?: return@Button
                            if (delta > 0.0) {
                                bowlItems.add(food to delta)
                                lastReading = newReading
                                readingText = ""
                                foodQuery = ""
                            }
                        },
                        enabled = selectedFood != null && ((MathExpressionParser.evaluate(readingText) ?: 0.0) > lastReading)
                    ) {
                        Text(stringResource(R.string.action_add))
                    }
                }

                if (bowlItems.isNotEmpty()) {
                    HorizontalDivider()
                    bowlItems.forEachIndexed { idx, (food, grams) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${food.nameEn}: +${grams.roundToInt()}g", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                bowlItems.removeAt(idx)
                                lastReading = (MathExpressionParser.evaluate(tareText) ?: 0.0) + bowlItems.sumOf { it.second }
                            }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onLogBowl(bowlItems.toList()) },
                enabled = bowlItems.isNotEmpty()
            ) {
                Text(stringResource(R.string.bowl_log_all))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun MacroSolverDialog(
    suggestions: List<SolverSuggestion>,
    energyUnit: EnergyUnit,
    onLogSuggestion: (SolverSuggestion) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.solver_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.solver_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (suggestions.isEmpty()) {
                    Text(stringResource(R.string.solver_empty))
                } else {
                    suggestions.forEach { suggestion ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                suggestion.items.forEach { pick ->
                                    Text(
                                        text = "${pick.grams.roundToInt()}g ${pick.candidate.displayName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "${UnitConverter.formatEnergy(suggestion.totals.kcal, energyUnit)} · " +
                                        "${suggestion.totals.proteinG.roundToInt()}g P · " +
                                        "${suggestion.totals.fiberG.roundToInt()}g Fib · Shield ${suggestion.satietyScore}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { onLogSuggestion(suggestion) }) {
                                        Text(stringResource(R.string.solver_log_combo))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun MealPresetsDialog(
    presets: List<MealPresetEntity>,
    hasTodayLogs: Boolean,
    onLogPreset: (MealPresetEntity, Double) -> Unit,
    onSaveTodayAsPreset: (String) -> Unit,
    onDeletePreset: (MealPresetEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var multiplier by remember { mutableDoubleStateOf(1.0) }
    var newPresetName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.foods_tab_presets)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5, 1.0, 1.5, 2.0).forEach { m ->
                        FilterChip(
                            selected = multiplier == m,
                            onClick = { multiplier = m },
                            label = { Text("${m}x") }
                        )
                    }
                }

                if (presets.isEmpty()) {
                    Text(
                        text = "No meal presets yet. Log your standard breakfast or bowl, then save it below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    presets.forEach { preset ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(preset.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                TextButton(onClick = { onLogPreset(preset, multiplier) }) {
                                    Text("Log ${multiplier}x")
                                }
                                IconButton(onClick = { onDeletePreset(preset) }) {
                                    Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                if (hasTodayLogs) {
                    HorizontalDivider()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newPresetName,
                            onValueChange = { newPresetName = it },
                            label = { Text("Save today's log as preset") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onSaveTodayAsPreset(newPresetName)
                                newPresetName = ""
                            },
                            enabled = newPresetName.isNotBlank()
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

private fun formatQty(q: Double): String {
    return if (abs(q - q.roundToInt()) < 0.05) {
        q.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", q)
    }
}
