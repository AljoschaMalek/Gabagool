package com.gabagool.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.gabagool.app.R
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.data.db.FoodLogEntity
import com.gabagool.app.data.db.MealPresetEntity
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.FoodMassUnit
import com.gabagool.app.domain.MacroTotals
import com.gabagool.app.domain.MathExpressionParser
import com.gabagool.app.domain.NutritionCalculator
import com.gabagool.app.domain.ParsedQuickAdd
import com.gabagool.app.domain.QuickAddParser
import com.gabagool.app.domain.SalamiSlices
import com.gabagool.app.domain.SolverSuggestion
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.domain.UnitHint
import com.gabagool.app.ui.GabagoolViewModel
import com.gabagool.app.ui.TodayDashboardState
import com.gabagool.app.ui.components.ActionField
import com.gabagool.app.ui.components.BigFigure
import com.gabagool.app.ui.components.FactRow
import com.gabagool.app.ui.components.FactsLabel
import com.gabagool.app.ui.components.InkButton
import com.gabagool.app.ui.components.LabelDialog
import com.gabagool.app.ui.components.LedgerRow
import com.gabagool.app.ui.components.Rule
import com.gabagool.app.ui.components.SalamiBar
import com.gabagool.app.ui.components.SwipeToRemove
import com.gabagool.app.ui.components.TextAction
import com.gabagool.app.ui.theme.Ink
import com.gabagool.app.ui.theme.InkSoft
import com.gabagool.app.ui.theme.OverRed
import com.gabagool.app.ui.theme.Oxblood
import com.gabagool.app.ui.theme.Paper
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(viewModel: GabagoolViewModel) {
    val state by viewModel.dashboardState.collectAsState()
    val allFoods by viewModel.allFoods.collectAsState()
    val mealPresets by viewModel.mealPresets.collectAsState()
    val presetBaseMacros by viewModel.presetBaseMacros.collectAsState()
    val barcodeState by viewModel.barcodeState.collectAsState()

    val today by viewModel.today.collectAsState()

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

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var editingLog by remember { mutableStateOf<FoodLogEntity?>(null) }
    val logTopMatch = {
        topMatch?.let { food ->
            viewModel.logQuickAdd(quickInput, food, forceGrams)
            quickInput = ""
            forceGrams = false
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp)
    ) {
        item {
            DayHeader(
                state = state,
                today = today,
                onPrevDay = { viewModel.shiftDate(-1) },
                onNextDay = { viewModel.shiftDate(1) },
                onJumpToday = { viewModel.jumpToToday() },
                onToggleMaintenance = { viewModel.toggleMaintenanceDay() }
            )
        }

        item {
            val typing = quickInput.isNotBlank()
            ActionField(
                value = quickInput,
                onValueChange = { quickInput = it },
                placeholder = stringResource(R.string.quick_add_placeholder),
                actionLabel = stringResource(if (typing) R.string.action_log else R.string.action_scan_barcode),
                actionEnabled = !typing || topMatch != null,
                onAction = {
                    if (typing) {
                        logTopMatch()
                    } else {
                        viewModel.resetBarcodeState()
                        showBarcodeScanner = true
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { logTopMatch() }),
                trailing = if (typing && parsedQuick.amount != null) {
                    { TextAction(if (forceGrams) "grams" else "auto", onClick = { forceGrams = !forceGrams }) }
                } else null
            )
        }

        if (quickInput.isBlank()) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextAction(stringResource(R.string.action_quick_estimate), { showQuickEstimate = true })
                    TextAction(stringResource(R.string.action_bowl_mode), { showBowlMode = true })
                    TextAction(stringResource(R.string.action_macro_solver), { showMacroSolver = true })
                    TextAction(stringResource(R.string.action_copy_yesterday), { viewModel.copyYesterday() })
                    TextAction(stringResource(R.string.action_presets), { showPresets = true })
                }
            }
        } else {
            item {
                QuickAddMatches(
                    parsedQuick = parsedQuick,
                    forceGrams = forceGrams,
                    matches = matchedFoods,
                    massUnit = massUnit,
                    energyUnit = energyUnit,
                    onSubmitFood = { food ->
                        viewModel.logQuickAdd(quickInput, food, forceGrams)
                        quickInput = ""
                        forceGrams = false
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                )
            }
        }

        item { DayFacts(state = state, energyUnit = energyUnit) }

        item {
            Text(
                text = stringResource(R.string.ingredients_fmt, state.logs.size),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
            )
        }

        if (state.logs.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.ingredients_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft
                )
            }
        } else {
            items(state.logs, key = { it.id }) { log ->
                SwipeToRemove(onRemove = { viewModel.deleteLog(log) }) {
                    LedgerRow(
                        name = log.labelSnapshot,
                        detail = portionSummary(log, massUnit),
                        figure = UnitConverter.energyValue(log.kcal, energyUnit),
                        onClick = { editingLog = log },
                        clickLabel = "Change amount"
                    )
                }
            }
        }
    }

    editingLog?.let { log ->
        EditLogDialog(
            log = log,
            energyUnit = energyUnit,
            onDismiss = { editingLog = null },
            onRescale = { factor ->
                viewModel.rescaleLog(log, factor)
                editingLog = null
            },
            onRemove = {
                viewModel.deleteLog(log)
                editingLog = null
            }
        )
    }

    if (showQuickEstimate) {
        QuickEstimateDialog(
            energyUnit = energyUnit,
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
            energyUnit = energyUnit,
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
            energyUnit = energyUnit,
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
            nothingLeft = state.effectiveKcalTarget - state.totals.kcal < 40.0,
            onDismiss = { showMacroSolver = false }
        )
    }

    if (showPresets) {
        MealPresetsDialog(
            presets = mealPresets,
            presetBaseMacros = presetBaseMacros,
            energyUnit = energyUnit,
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
private fun DayHeader(
    state: TodayDashboardState,
    today: LocalDate,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToday: () -> Unit,
    onToggleMaintenance: () -> Unit
) {
    val dateText = state.selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevDay, modifier = Modifier.offset(x = (-12).dp).width(44.dp)) {
            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
        }
        Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.offset(x = (-12).dp)
        )
        IconButton(onClick = onNextDay, modifier = Modifier.offset(x = (-12).dp).width(44.dp)) {
            Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
        }
        if (state.selectedDate != today) {
            TextAction("Today", onJumpToday, Modifier.offset(x = (-12).dp), color = Oxblood)
        }
        Spacer(Modifier.weight(1f))
        TextAction(
            // Shorter while the "Today" link is there, so the row still fits a narrow phone.
            label = when {
                state.selectedDate != today && state.isMaintenanceDay -> "Maint. on"
                state.selectedDate != today -> "Maint. off"
                state.isMaintenanceDay -> stringResource(R.string.maintenance_on)
                else -> stringResource(R.string.maintenance_off)
            },
            onClick = onToggleMaintenance,
            color = if (state.isMaintenanceDay) Oxblood else InkSoft
        )
    }
}

@Composable
private fun DayFacts(state: TodayDashboardState, energyUnit: EnergyUnit) {
    val rpg = state.settings.rpgHudMode
    val target = state.effectiveKcalTarget.toDouble()
    val remaining = target - state.totals.kcal
    // Rounds the way the figure is shown, so it never reads "0 over".
    val isOver = remaining <= -0.5
    val inKj = energyUnit == EnergyUnit.KJ

    FactsLabel(title = stringResource(R.string.facts_day_title)) {
        Rule(modifier = Modifier.padding(top = 4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${UnitConverter.formatEnergy(state.totals.kcal, energyUnit)} eaten", style = MaterialTheme.typography.bodyMedium)
            Text("${UnitConverter.formatEnergy(target, energyUnit)} budget", style = MaterialTheme.typography.bodyMedium)
        }
        Rule(10.dp)
        BigFigure(
            name = when {
                isOver && inKj -> "Energy over"
                isOver -> "Calories over"
                inKj -> "Energy left"
                else -> "Calories left"
            },
            value = UnitConverter.energyValue(abs(remaining), energyUnit),
            color = if (isOver) OverRed else Ink
        )
        SalamiBar(
            slices = SalamiSlices.forDay(targetKcal = target, eatenKcal = state.totals.kcal),
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
        )
        Rule(5.dp)
        TargetRow(
            name = stringResource(if (rpg) R.string.hud_protein_rpg else R.string.hud_protein_clean),
            current = state.totals.proteinG,
            target = state.settings.proteinTargetG
        )
        TargetRow(
            name = stringResource(if (rpg) R.string.hud_fiber_rpg else R.string.hud_fiber_clean),
            current = state.totals.fiberG,
            target = state.settings.fiberTargetG
        )
        FactRow(stringResource(R.string.hud_carbs), "${state.totals.carbsG.roundToInt()}g", figure = "")
        FactRow(stringResource(R.string.hud_fat), "${state.totals.fatG.roundToInt()}g", figure = "", rule = false)
        Rule(5.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${stringResource(R.string.hud_satiety_score)} ${state.satietyScore}/100",
                style = MaterialTheme.typography.bodyMedium
            )
            Row {
                Text("${stringResource(R.string.hud_weekly_bank_title)} ", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = bankText(state, energyUnit),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (state.weeklyBank.bankedKcal <= -0.5) OverRed else Ink
                )
            }
        }
    }
}

private fun bankText(state: TodayDashboardState, energyUnit: EnergyUnit): String {
    val bank = state.weeklyBank
    if (bank.activeDays == 0) return "–"
    val sign = when {
        bank.bankedKcal >= 0.5 -> "+"
        bank.bankedKcal <= -0.5 -> "−"
        else -> ""
    }
    return sign + UnitConverter.formatEnergy(abs(bank.bankedKcal), energyUnit)
}

@Composable
private fun TargetRow(name: String, current: Double, target: Int) {
    FactRow(
        name = name,
        amount = "${current.roundToInt()} / ${target}g",
        figure = "${(current / target.coerceAtLeast(1) * 100).roundToInt()}%",
        strong = true
    )
}

@Composable
private fun QuickAddMatches(
    parsedQuick: ParsedQuickAdd,
    forceGrams: Boolean,
    matches: List<FoodItemEntity>,
    massUnit: FoodMassUnit,
    energyUnit: EnergyUnit,
    onSubmitFood: (FoodItemEntity) -> Unit
) {
    Column(Modifier.padding(bottom = 14.dp)) {
        if (matches.isEmpty()) {
            Text(
                text = stringResource(R.string.quick_add_no_match, parsedQuick.query),
                style = MaterialTheme.typography.bodyMedium,
                color = InkSoft,
                modifier = Modifier.padding(vertical = 14.dp)
            )
        }
        matches.forEach { food ->
            val effective = if (forceGrams && parsedQuick.amount != null) {
                parsedQuick.copy(unitHint = UnitHint.GRAMS)
            } else {
                parsedQuick
            }
            val resolved = QuickAddParser.resolveGrams(
                parsed = effective,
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
            val mass = UnitConverter.formatFoodMass(resolved.canonicalGrams, massUnit)
            val quantity = if (resolved.unitLabel == "g" || resolved.unitLabel == "oz") mass
            else "${formatQty(resolved.inputQuantity)} × ${resolved.unitLabel} = $mass"
            LedgerRow(
                name = food.displayName(),
                subline = "$quantity, ${macros.proteinG.roundToInt()}g protein",
                figure = UnitConverter.energyValue(macros.kcal, energyUnit),
                onClick = { onSubmitFood(food) },
                clickLabel = "Log"
            )
        }
    }
}

private fun portionSummary(log: FoodLogEntity, massUnit: FoodMassUnit): String = when {
    log.isQuickEstimate -> "estimate"
    log.unitLabel == "g" || log.unitLabel == "oz" -> UnitConverter.formatFoodMass(log.canonicalGrams, massUnit)
    else -> "${formatQty(log.inputQuantity)} × ${log.unitLabel}"
}

/** Fixes a wrong amount in place. Estimates have no weight, so there the calories are edited instead. */
@Composable
private fun EditLogDialog(
    log: FoodLogEntity,
    energyUnit: EnergyUnit,
    onDismiss: () -> Unit,
    onRescale: (Double) -> Unit,
    onRemove: () -> Unit
) {
    val current = if (log.isQuickEstimate) UnitConverter.kcalToDisplay(log.kcal, energyUnit) else log.inputQuantity
    val initialText = remember(log) { formatQty(current) }
    var text by remember(log) { mutableStateOf(initialText) }
    val value = MathExpressionParser.evaluate(text)?.takeIf { it > 0.0 }
    val factor = when {
        value == null || current <= 0.0 -> null
        text == initialText -> 1.0
        else -> value / current
    }

    LabelDialog(
        onDismissRequest = onDismiss,
        title = log.labelSnapshot,
        confirmButton = {
            InkButton(onClick = { factor?.let(onRescale) }, enabled = factor != null) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onRemove) { Text(stringResource(R.string.action_remove)) }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = {
                    Text(if (log.isQuickEstimate) "Energy (${energyUnit.symbol})" else "Amount (${log.unitLabel})")
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    factor?.let(onRescale)
                }),
                singleLine = true,
                isError = value == null,
                modifier = Modifier.fillMaxWidth()
            )
            val f = factor ?: 1.0
            Column {
                Rule()
                FactRow("Energy", UnitConverter.formatEnergy(log.kcal * f, energyUnit), strong = true)
                FactRow("Protein", "${(log.proteinG * f).roundToInt()}g")
                FactRow("Carbs", "${(log.carbsG * f).roundToInt()}g")
                FactRow("Fat", "${(log.fatG * f).roundToInt()}g")
                FactRow("Fiber", "${(log.fiberG * f).roundToInt()}g", rule = false)
            }
        }
    }
}

@Composable
private fun QuickEstimateDialog(
    energyUnit: EnergyUnit,
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, Double, Double, Double) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var fiber by remember { mutableStateOf("") }

    LabelDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.quick_estimate_title),
        text = {
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.label_name)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("Energy (${energyUnit.symbol})") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it },
                        label = { Text("Prot (g)") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fiber,
                        onValueChange = { fiber = it },
                        label = { Text("Fiber (g)") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it },
                        label = { Text("Carbs (g)") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it },
                        label = { Text("Fat (g)") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            InkButton(
                onClick = {
                    val k = MathExpressionParser.evaluate(kcal) ?: return@InkButton
                    onSave(
                        label,
                        UnitConverter.displayToKcal(k, energyUnit),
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
    energyUnit: EnergyUnit,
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

    val pendingReading = MathExpressionParser.evaluate(readingText)
    val pendingDelta = if (pendingReading != null && pendingReading > lastReading) pendingReading - lastReading else null
    val pendingMacros = if (selectedFood != null && pendingDelta != null) {
        NutritionCalculator.macrosForGrams(
            grams = pendingDelta,
            kcalPer100g = selectedFood!!.kcalPer100g,
            proteinPer100g = selectedFood!!.proteinPer100g,
            carbsPer100g = selectedFood!!.carbsPer100g,
            fatPer100g = selectedFood!!.fatPer100g,
            fiberPer100g = selectedFood!!.fiberPer100g
        )
    } else null

    val bowlTotals = bowlItems.fold(MacroTotals()) { acc, (food, grams) ->
        acc + NutritionCalculator.macrosForGrams(
            grams = grams,
            kcalPer100g = food.kcalPer100g,
            proteinPer100g = food.proteinPer100g,
            carbsPer100g = food.carbsPer100g,
            fatPer100g = food.fatPer100g,
            fiberPer100g = food.fiberPer100g
        )
    }

    LabelDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.bowl_mode_title),
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                        text = "Scale: ${lastReading.roundToInt()} g",
                        style = MaterialTheme.typography.labelLarge,
                        color = Oxblood
                    )
                }

                OutlinedTextField(
                    value = foodQuery,
                    onValueChange = { foodQuery = it },
                    label = { Text("Ingredient") },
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
                    InkButton(
                        onClick = {
                            val newReading = pendingReading ?: return@InkButton
                            val delta = newReading - lastReading
                            val food = selectedFood ?: return@InkButton
                            if (delta > 0.0) {
                                bowlItems.add(food to delta)
                                lastReading = newReading
                                readingText = ""
                                foodQuery = ""
                            }
                        },
                        enabled = selectedFood != null && pendingDelta != null
                    ) {
                        Text(stringResource(R.string.action_add))
                    }
                }

                if (pendingDelta != null && pendingMacros != null && selectedFood != null) {
                    Text(
                        text = "+${pendingDelta.roundToInt()}g ${selectedFood!!.nameEn} → " +
                            "${UnitConverter.formatEnergy(pendingMacros.kcal, energyUnit)} · " +
                            "${pendingMacros.proteinG.roundToInt()}g P",
                        style = MaterialTheme.typography.labelMedium,
                        color = Oxblood
                    )
                }

                if (bowlItems.isNotEmpty()) {
                    HorizontalDivider()
                    bowlItems.forEachIndexed { idx, (food, grams) ->
                        val itemKcal = food.kcalPer100g * grams / 100.0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${food.nameEn}: +${grams.roundToInt()}g (${UnitConverter.formatEnergy(itemKcal, energyUnit)})",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                bowlItems.removeAt(idx)
                                lastReading = (MathExpressionParser.evaluate(tareText) ?: 0.0) + bowlItems.sumOf { it.second }
                            }) {
                                Text("Remove")
                            }
                        }
                    }
                    Column {
                        Rule(5.dp)
                        FactRow(
                            name = "Total (${bowlTotals.totalGrams.roundToInt()} g)",
                            amount = UnitConverter.formatEnergy(bowlTotals.kcal, energyUnit),
                            strong = true
                        )
                        FactRow("Protein", "${bowlTotals.proteinG.roundToInt()}g")
                        FactRow("Carbs", "${bowlTotals.carbsG.roundToInt()}g")
                        FactRow("Fat", "${bowlTotals.fatG.roundToInt()}g")
                        FactRow("Fiber", "${bowlTotals.fiberG.roundToInt()}g", rule = false)
                    }
                }
            }
        },
        confirmButton = {
            InkButton(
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
    nothingLeft: Boolean,
    energyUnit: EnergyUnit,
    onLogSuggestion: (SolverSuggestion) -> Unit,
    onDismiss: () -> Unit
) {
    LabelDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.solver_title),
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (suggestions.isEmpty()) {
                    Text(stringResource(if (nothingLeft) R.string.solver_budget_met else R.string.solver_empty))
                } else {
                    suggestions.forEach { suggestion ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Paper),
                            border = BorderStroke(1.dp, Ink)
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
                                        "${suggestion.totals.fiberG.roundToInt()}g Fib · Satiety ${suggestion.satietyScore}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Oxblood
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
    presetBaseMacros: Map<Long, MacroTotals>,
    energyUnit: EnergyUnit,
    hasTodayLogs: Boolean,
    onLogPreset: (MealPresetEntity, Double) -> Unit,
    onSaveTodayAsPreset: (String) -> Unit,
    onDeletePreset: (MealPresetEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var multiplier by remember { mutableDoubleStateOf(1.0) }
    var newPresetName by remember { mutableStateOf("") }

    LabelDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.foods_tab_presets),
        text = {
            Column(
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
                        text = "No presets yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    presets.forEach { preset ->
                        val base = presetBaseMacros[preset.id]
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Paper),
                            border = BorderStroke(1.dp, Ink)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.name, fontWeight = FontWeight.Medium)
                                    if (base != null) {
                                        Text(
                                            text = "${UnitConverter.formatEnergy(base.kcal * multiplier, energyUnit)} · " +
                                                "${(base.proteinG * multiplier).roundToInt()}g P · " +
                                                "${(base.fiberG * multiplier).roundToInt()}g Fib",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSoft
                                        )
                                    }
                                }
                                TextButton(onClick = { onLogPreset(preset, multiplier) }) {
                                    Text("Log ${multiplier}x")
                                }
                                IconButton(onClick = { onDeletePreset(preset) }) {
                                    Icon(Icons.Default.Delete, "Delete preset", Modifier.size(18.dp))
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
                            label = { Text("Preset name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        InkButton(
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
