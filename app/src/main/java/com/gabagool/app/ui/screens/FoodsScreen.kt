package com.gabagool.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gabagool.app.R
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.MacroTotals
import com.gabagool.app.domain.MathExpressionParser
import com.gabagool.app.domain.NutritionCalculator
import com.gabagool.app.domain.RetroactiveUnitPolicy
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.ui.GabagoolViewModel
import com.gabagool.app.ui.components.ActionField
import com.gabagool.app.ui.components.FactRow
import com.gabagool.app.ui.components.InkButton
import com.gabagool.app.ui.components.InkOutlineButton
import com.gabagool.app.ui.components.InkTabs
import com.gabagool.app.ui.components.LabelDialog
import com.gabagool.app.ui.components.LedgerRow
import com.gabagool.app.ui.components.Rule
import com.gabagool.app.ui.components.SwipeToRemove
import com.gabagool.app.ui.theme.InkSoft
import com.gabagool.app.ui.theme.Oxblood
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

@Composable
fun FoodsScreen(viewModel: GabagoolViewModel) {
    val allFoods by viewModel.allFoods.collectAsState()
    val mealPresets by viewModel.mealPresets.collectAsState()
    val presetBaseMacros by viewModel.presetBaseMacros.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    var editingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showCreateFood by remember { mutableStateOf(false) }
    var loggingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showCreateRecipe by remember { mutableStateOf(false) }

    val energyUnit = settings.energyUnitEnum()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val filteredFoods = remember(allFoods, searchQuery, selectedTab) {
        val ranked = viewModel.rankFoods(searchQuery)
        when (selectedTab) {
            1 -> ranked.filter { it.isRecipe }
            else -> ranked
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp)
    ) {
        item {
            InkTabs(
                labels = listOf(
                    stringResource(R.string.foods_tab_items),
                    stringResource(R.string.foods_tab_recipes),
                    stringResource(R.string.foods_tab_presets)
                ),
                selected = selectedTab,
                onSelect = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    selectedTab = it
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (selectedTab != 2) {
            item {
                ActionField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = stringResource(R.string.foods_search_hint),
                    actionLabel = stringResource(R.string.action_new),
                    onAction = { if (selectedTab == 1) showCreateRecipe = true else showCreateFood = true },
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "${filteredFoods.size} ${if (selectedTab == 1) "recipes" else "foods"}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("${energyUnit.symbol} per 100g", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                }
            }
            if (filteredFoods.isEmpty()) {
                item {
                    Text(
                        text = when {
                            searchQuery.isNotBlank() -> "No match for \"$searchQuery\"."
                            selectedTab == 1 -> "No recipes yet."
                            else -> "No foods yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSoft
                    )
                }
            }
            items(filteredFoods, key = { it.id }) { food ->
                LedgerRow(
                    name = food.displayName(),
                    subline = foodSubline(food),
                    figure = UnitConverter.energyValue(food.kcalPer100g, energyUnit),
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        loggingFood = food
                    },
                    clickLabel = "Log",
                    trailing = {
                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                editingFood = food
                            },
                            modifier = Modifier.offset(x = 12.dp)
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit ${food.nameEn}",
                                tint = InkSoft,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )
            }
        } else {
            item { Spacer(Modifier.height(18.dp)) }
            if (mealPresets.isEmpty()) {
                item {
                    Text(
                        text = "No presets yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSoft
                    )
                }
            }
            items(mealPresets, key = { it.id }) { preset ->
                val base = presetBaseMacros[preset.id]
                SwipeToRemove(onRemove = { viewModel.deletePreset(preset) }) {
                    LedgerRow(
                        name = preset.name,
                        subline = base?.let { "${it.proteinG.roundToInt()}g protein · ${it.fiberG.roundToInt()}g fiber" },
                        figure = base?.let { UnitConverter.energyValue(it.kcal, energyUnit) } ?: "Log",
                        onClick = { viewModel.logPreset(preset, 1.0) },
                        clickLabel = "Log"
                    )
                }
            }
        }
    }

    loggingFood?.let { food ->
        QuickPortionLogDialog(
            food = food,
            energyUnit = energyUnit,
            onDismiss = { loggingFood = null },
            onLog = { grams, qty, unitLabel, gramsPerUnit ->
                viewModel.logFoodDirect(food, grams, qty, unitLabel, gramsPerUnit)
                loggingFood = null
            }
        )
    }

    if (showCreateFood) {
        FoodEditorDialog(
            initial = null,
            onDismiss = { showCreateFood = false },
            onSave = { food, oldLabel, policy ->
                viewModel.saveNewOrEditedFood(food, oldLabel, policy)
                showCreateFood = false
            },
            onDelete = null
        )
    }

    editingFood?.let { food ->
        FoodEditorDialog(
            initial = food,
            onDismiss = { editingFood = null },
            onSave = { updated, oldLabel, policy ->
                viewModel.saveNewOrEditedFood(updated, oldLabel, policy)
                editingFood = null
            },
            onDelete = {
                viewModel.deleteFood(food)
                editingFood = null
            }
        )
    }

    if (showCreateRecipe) {
        BatchRecipeDialog(
            allFoods = allFoods,
            energyUnit = energyUnit,
            rankFoods = { viewModel.rankFoods(it) },
            onDismiss = { showCreateRecipe = false },
            onSaveRecipe = { name, cookedYield, ingredients ->
                viewModel.createBatchRecipe(name, cookedYield, ingredients)
                showCreateRecipe = false
            }
        )
    }
}

private fun foodSubline(food: FoodItemEntity): String = buildList {
    if (food.aliasList().isNotEmpty()) add(food.aliasList().take(2).joinToString(", "))
    add("${food.proteinPer100g.roundToInt()}g protein")
    if (food.fiberPer100g >= 0.5) add("${food.fiberPer100g.roundToInt()}g fiber")
    if (food.isSolverStaple) add("solver")
}.joinToString(" · ")

/** Plain number for a text field: at most two decimals, no trailing ".0". */
private fun fieldNumber(value: Double?): String =
    value?.let { BigDecimal(it).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() }.orEmpty()

/** Keeps the exact stored value when the field wasn't touched, so rounding for display never counts as an edit. */
private fun editedNutrient(text: String, stored: Double?): Double =
    if (stored != null && text == fieldNumber(stored)) stored else nutrientOrNull(text) ?: 0.0

/** Empty means zero. Null means the text isn't a usable number. */
private fun nutrientOrNull(text: String): Double? =
    if (text.isBlank()) 0.0 else MathExpressionParser.evaluate(text)?.takeIf { it >= 0.0 }

@Composable
private fun QuickPortionLogDialog(
    food: FoodItemEntity,
    energyUnit: EnergyUnit,
    onDismiss: () -> Unit,
    onLog: (Double, Double, String, Double) -> Unit
) {
    val hasPortion = !food.defaultPortionLabel.isNullOrBlank() && (food.defaultPortionGrams ?: 0.0) > 0.0
    var usePortion by remember { mutableStateOf(hasPortion) }
    var quantityText by remember { mutableStateOf(if (hasPortion) "1" else "100") }

    val qty = MathExpressionParser.evaluate(quantityText) ?: 0.0
    val grams = if (usePortion && hasPortion) qty * food.defaultPortionGrams!! else qty
    val macros = NutritionCalculator.macrosForGrams(
        grams = grams.coerceAtLeast(0.0),
        kcalPer100g = food.kcalPer100g,
        proteinPer100g = food.proteinPer100g,
        carbsPer100g = food.carbsPer100g,
        fatPer100g = food.fatPer100g,
        fiberPer100g = food.fiberPer100g
    )

    LabelDialog(
        onDismissRequest = onDismiss,
        title = food.displayName(),
        text = {
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasPortion) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = usePortion,
                            onClick = {
                                usePortion = true
                                quantityText = "1"
                            },
                            label = { Text("${food.defaultPortionLabel} (${food.defaultPortionGrams!!.roundToInt()}g)") }
                        )
                        FilterChip(
                            selected = !usePortion,
                            onClick = {
                                usePortion = false
                                quantityText = "100"
                            },
                            label = { Text("Grams (g)") }
                        )
                    }
                }

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text(if (usePortion && hasPortion) "Count" else "Grams") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val presets = if (usePortion && hasPortion) listOf("0.5", "1", "1.5", "2") else listOf("50", "100", "200", "250")
                    presets.forEach { p ->
                        InkOutlineButton(
                            onClick = { quantityText = p },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (usePortion && hasPortion) "${p}x" else "${p}g")
                        }
                    }
                }

                Column {
                    Rule(5.dp)
                    FactRow("${grams.roundToInt()} g", UnitConverter.formatEnergy(macros.kcal, energyUnit), strong = true)
                    FactRow("Protein", "${macros.proteinG.roundToInt()}g")
                    FactRow("Carbs", "${macros.carbsG.roundToInt()}g")
                    FactRow("Fat", "${macros.fatG.roundToInt()}g")
                    FactRow("Fiber", "${macros.fiberG.roundToInt()}g", rule = false)
                }
            }
        },
        confirmButton = {
            InkButton(
                onClick = {
                    val unitLabel = if (usePortion && hasPortion) food.defaultPortionLabel!! else "g"
                    val gpu = if (usePortion && hasPortion) food.defaultPortionGrams!! else 1.0
                    onLog(grams, qty, unitLabel, gpu)
                },
                enabled = grams > 0.0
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
private fun FoodEditorDialog(
    initial: FoodItemEntity?,
    onDismiss: () -> Unit,
    onSave: (FoodItemEntity, String?, RetroactiveUnitPolicy) -> Unit,
    onDelete: (() -> Unit)?
) {
    var nameEn by remember(initial) { mutableStateOf(initial?.nameEn.orEmpty()) }
    var nameDe by remember(initial) { mutableStateOf(initial?.nameDe.orEmpty()) }
    var aliases by remember(initial) { mutableStateOf(initial?.aliasesCsv.orEmpty()) }
    var brand by remember(initial) { mutableStateOf(initial?.brand.orEmpty()) }
    var barcode by remember(initial) { mutableStateOf(initial?.barcode.orEmpty()) }
    var kcal by remember(initial) { mutableStateOf(fieldNumber(initial?.kcalPer100g)) }
    var protein by remember(initial) { mutableStateOf(fieldNumber(initial?.proteinPer100g)) }
    var carbs by remember(initial) { mutableStateOf(fieldNumber(initial?.carbsPer100g)) }
    var fat by remember(initial) { mutableStateOf(fieldNumber(initial?.fatPer100g)) }
    var fiber by remember(initial) { mutableStateOf(fieldNumber(initial?.fiberPer100g)) }
    var portionLabel by remember(initial) { mutableStateOf(initial?.defaultPortionLabel.orEmpty()) }
    var portionGrams by remember(initial) { mutableStateOf(fieldNumber(initial?.defaultPortionGrams)) }
    var isSolverStaple by remember(initial) { mutableStateOf(initial?.isSolverStaple ?: false) }
    var policy by remember { mutableStateOf(RetroactiveUnitPolicy.KEEP_CANONICAL_GRAMS) }
    var confirmingDelete by remember(initial) { mutableStateOf(false) }

    // A typo used to be saved silently as 0, so unreadable numbers now block saving.
    val nutrients = listOf(kcal, protein, carbs, fat, fiber).map { nutrientOrNull(it) }
    val portionValid = portionGrams.isBlank() || (MathExpressionParser.evaluate(portionGrams) ?: 0.0) > 0.0

    LabelDialog(
        onDismissRequest = onDismiss,
        title = if (initial == null) stringResource(R.string.food_add_new) else stringResource(R.string.food_edit),
        text = {
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(stringResource(R.string.food_name_en)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameDe,
                    onValueChange = { nameDe = it },
                    label = { Text(stringResource(R.string.food_name_de)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = aliases,
                    onValueChange = { aliases = it },
                    label = { Text(stringResource(R.string.food_aliases)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text(stringResource(R.string.food_brand)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("EAN") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(stringResource(R.string.food_per_100g), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kcal,
                        onValueChange = { kcal = it },
                        isError = nutrientOrNull(kcal) == null,
                        label = { Text("kcal") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it },
                        isError = nutrientOrNull(protein) == null,
                        label = { Text("Prot") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fiber,
                        onValueChange = { fiber = it },
                        isError = nutrientOrNull(fiber) == null,
                        label = { Text("Fiber") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it },
                        isError = nutrientOrNull(carbs) == null,
                        label = { Text("Carbs") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it },
                        isError = nutrientOrNull(fat) == null,
                        label = { Text("Fat") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = portionLabel,
                        onValueChange = { portionLabel = it },
                        label = { Text("Default Unit") },
                        placeholder = { Text("scoop, piece") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = portionGrams,
                        onValueChange = { portionGrams = it },
                        isError = !portionValid,
                        label = { Text("Grams / Unit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.food_solver_staple), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = isSolverStaple, onCheckedChange = { isSolverStaple = it })
                }

                if (initial != null) {
                    HorizontalDivider()
                    Text(
                        text = "Past logs",
                        style = MaterialTheme.typography.labelMedium,
                        color = Oxblood
                    )
                    RetroPolicyRow(
                        selected = policy == RetroactiveUnitPolicy.KEEP_CANONICAL_GRAMS,
                        title = "Keep grams, update macros",
                        onClick = { policy = RetroactiveUnitPolicy.KEEP_CANONICAL_GRAMS }
                    )
                    RetroPolicyRow(
                        selected = policy == RetroactiveUnitPolicy.RECALCULATE_CANONICAL_GRAMS,
                        title = "Keep count, recalc grams",
                        onClick = { policy = RetroactiveUnitPolicy.RECALCULATE_CANONICAL_GRAMS }
                    )
                    RetroPolicyRow(
                        selected = policy == RetroactiveUnitPolicy.KEEP_SNAPSHOT_UNCHANGED,
                        title = "Leave unchanged",
                        onClick = { policy = RetroactiveUnitPolicy.KEEP_SNAPSHOT_UNCHANGED }
                    )
                }
            }
        },
        confirmButton = {
            InkButton(
                onClick = {
                    val entity = (initial ?: FoodItemEntity(
                        nameEn = "",
                        kcalPer100g = 0.0,
                        proteinPer100g = 0.0,
                        carbsPer100g = 0.0,
                        fatPer100g = 0.0
                    )).copy(
                        nameEn = nameEn.trim(),
                        nameDe = nameDe.trim().takeIf { it.isNotBlank() },
                        aliasesCsv = aliases.trim(),
                        brand = brand.trim().takeIf { it.isNotBlank() },
                        barcode = barcode.trim().takeIf { it.isNotBlank() },
                        kcalPer100g = editedNutrient(kcal, initial?.kcalPer100g),
                        proteinPer100g = editedNutrient(protein, initial?.proteinPer100g),
                        carbsPer100g = editedNutrient(carbs, initial?.carbsPer100g),
                        fatPer100g = editedNutrient(fat, initial?.fatPer100g),
                        fiberPer100g = editedNutrient(fiber, initial?.fiberPer100g),
                        defaultPortionLabel = portionLabel.trim().takeIf { it.isNotBlank() },
                        defaultPortionGrams = MathExpressionParser.evaluate(portionGrams)?.takeIf { it > 0.0 },
                        isSolverStaple = isSolverStaple,
                        source = initial?.source ?: "USER"
                    )
                    onSave(entity, initial?.defaultPortionLabel, policy)
                },
                enabled = nameEn.isNotBlank() && nutrients.none { it == null } && portionValid
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = { if (confirmingDelete) onDelete() else confirmingDelete = true }) {
                        Text(
                            text = stringResource(if (confirmingDelete) R.string.action_delete_confirm else R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        }
    )
}

@Composable
private fun RetroPolicyRow(selected: Boolean, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(title, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BatchRecipeDialog(
    allFoods: List<FoodItemEntity>,
    energyUnit: EnergyUnit,
    rankFoods: (String) -> List<FoodItemEntity>,
    onDismiss: () -> Unit,
    onSaveRecipe: (String, Double?, List<Pair<FoodItemEntity, Double>>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var cookedYieldText by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var rawGramsText by remember { mutableStateOf("200") }
    val ingredients = remember { mutableStateListOf<Pair<FoodItemEntity, Double>>() }

    val matches = remember(query, allFoods) {
        if (query.isBlank()) allFoods.take(4) else rankFoods(query).take(4)
    }
    var pickedFood by remember(matches) { mutableStateOf(matches.firstOrNull()) }

    val totalRawGrams = ingredients.sumOf { it.second }
    val yieldG = MathExpressionParser.evaluate(cookedYieldText)?.takeIf { it > 0.0 } ?: totalRawGrams
    val potTotals = ingredients.fold(MacroTotals()) { acc, (f, g) ->
        acc + NutritionCalculator.macrosForGrams(
            grams = g,
            kcalPer100g = f.kcalPer100g,
            proteinPer100g = f.proteinPer100g,
            carbsPer100g = f.carbsPer100g,
            fatPer100g = f.fatPer100g,
            fiberPer100g = f.fiberPer100g
        )
    }
    val pendingRawGrams = MathExpressionParser.evaluate(rawGramsText)?.takeIf { it > 0.0 }
    val pendingIngMacros = if (pickedFood != null && pendingRawGrams != null) {
        NutritionCalculator.macrosForGrams(
            grams = pendingRawGrams,
            kcalPer100g = pickedFood!!.kcalPer100g,
            proteinPer100g = pickedFood!!.proteinPer100g,
            carbsPer100g = pickedFood!!.carbsPer100g,
            fatPer100g = pickedFood!!.fatPer100g,
            fiberPer100g = pickedFood!!.fiberPer100g
        )
    } else null

    LabelDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.recipe_new),
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.recipe_name)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cookedYieldText,
                    onValueChange = { cookedYieldText = it },
                    label = { Text(stringResource(R.string.recipe_cooked_weight)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search ingredient") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    matches.forEach { food ->
                        FilterChip(
                            selected = pickedFood?.id == food.id,
                            onClick = { pickedFood = food },
                            label = { Text(food.nameEn, maxLines = 1) }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = rawGramsText,
                        onValueChange = { rawGramsText = it },
                        label = { Text("Raw (g)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    InkButton(
                        onClick = {
                            val food = pickedFood ?: return@InkButton
                            val g = MathExpressionParser.evaluate(rawGramsText) ?: return@InkButton
                            if (g > 0.0) {
                                ingredients.add(food to g)
                                query = ""
                            }
                        },
                        enabled = pickedFood != null
                    ) {
                        Text(stringResource(R.string.action_add))
                    }
                }

                if (pendingRawGrams != null && pendingIngMacros != null && pickedFood != null) {
                    Text(
                        text = "${pendingRawGrams.roundToInt()}g ${pickedFood!!.nameEn} → " +
                            "${UnitConverter.formatEnergy(pendingIngMacros.kcal, energyUnit)} · " +
                            "${pendingIngMacros.proteinG.roundToInt()}g P",
                        style = MaterialTheme.typography.labelMedium,
                        color = Oxblood
                    )
                }

                if (ingredients.isNotEmpty()) {
                    ingredients.forEachIndexed { idx, (food, grams) ->
                        val itemKcal = food.kcalPer100g * grams / 100.0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${food.nameEn} (${grams.roundToInt()}g · ${UnitConverter.formatEnergy(itemKcal, energyUnit)})",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { ingredients.removeAt(idx) }) { Text("Remove") }
                        }
                    }
                    if (yieldG > 0.0) {
                        val scale = 100.0 / yieldG
                        Column {
                            Rule(5.dp)
                            FactRow(
                                name = "Per 100g cooked",
                                amount = UnitConverter.formatEnergy(potTotals.kcal * scale, energyUnit),
                                strong = true
                            )
                            FactRow("Protein / 100g", "${(potTotals.proteinG * scale).roundToInt()}g")
                            FactRow("Carbs / 100g", "${(potTotals.carbsG * scale).roundToInt()}g")
                            FactRow("Fat / 100g", "${(potTotals.fatG * scale).roundToInt()}g")
                            FactRow("Fiber / 100g", "${(potTotals.fiberG * scale).roundToInt()}g")
                            FactRow(
                                name = "Whole pot (${yieldG.roundToInt()}g)",
                                amount = UnitConverter.formatEnergy(potTotals.kcal, energyUnit),
                                rule = false
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            InkButton(
                onClick = {
                    onSaveRecipe(
                        name,
                        MathExpressionParser.evaluate(cookedYieldText)?.takeIf { it > 0.0 },
                        ingredients.toList()
                    )
                },
                enabled = name.isNotBlank() && ingredients.isNotEmpty()
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
