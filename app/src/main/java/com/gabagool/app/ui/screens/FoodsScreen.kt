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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SoupKitchen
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gabagool.app.R
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.MathExpressionParser
import com.gabagool.app.domain.NutritionCalculator
import com.gabagool.app.domain.RetroactiveUnitPolicy
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.ui.GabagoolViewModel
import com.gabagool.app.ui.theme.CyanFiber
import com.gabagool.app.ui.theme.EmeraldPrimary
import kotlin.math.roundToInt

@Composable
fun FoodsScreen(viewModel: GabagoolViewModel) {
    val allFoods by viewModel.allFoods.collectAsState()
    val mealPresets by viewModel.mealPresets.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    var editingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showCreateFood by remember { mutableStateOf(false) }
    var loggingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showCreateRecipe by remember { mutableStateOf(false) }

    val energyUnit = settings.energyUnitEnum()

    val filteredFoods = remember(allFoods, searchQuery, selectedTab) {
        val ranked = viewModel.rankFoods(searchQuery)
        when (selectedTab) {
            1 -> ranked.filter { it.isRecipe }
            else -> ranked
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.foods_tab_items)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.foods_tab_recipes)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(stringResource(R.string.foods_tab_presets)) }
            )
        }

        if (selectedTab != 2) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.foods_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showCreateFood = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                        Text(" ${stringResource(R.string.food_add_new)}")
                    }
                    OutlinedButton(
                        onClick = { showCreateRecipe = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.SoupKitchen, null, Modifier.size(18.dp))
                        Text(" Batch Recipe")
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredFoods, key = { it.id }) { food ->
                    FoodListCard(
                        food = food,
                        energyUnit = energyUnit,
                        onTapToLog = { loggingFood = food },
                        onEdit = { editingFood = food }
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (mealPresets.isEmpty()) {
                    item {
                        Text(
                            text = "No meal presets yet. Open Presets on the Today tab to save a day's meal combo for 1-tap logging.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(mealPresets, key = { it.id }) { preset ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(preset.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.logPreset(preset, 1.0) }) {
                                    Text("Log 1x")
                                }
                                IconButton(onClick = { viewModel.deletePreset(preset) }) {
                                    Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                                }
                            }
                        }
                    }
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
            rankFoods = { viewModel.rankFoods(it) },
            onDismiss = { showCreateRecipe = false },
            onSaveRecipe = { name, cookedYield, ingredients ->
                viewModel.createBatchRecipe(name, cookedYield, ingredients)
                showCreateRecipe = false
            }
        )
    }
}

@Composable
private fun FoodListCard(
    food: FoodItemEntity,
    energyUnit: EnergyUnit,
    onTapToLog: () -> Unit,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTapToLog() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = food.displayName(),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (food.isSolverStaple) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Macro Solver Staple",
                            tint = CyanFiber,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                val subtitleParts = buildList {
                    if (!food.nameDe.isNullOrBlank() && food.nameDe != food.nameEn) add(food.nameDe)
                    if (food.aliasesCsv.isNotBlank()) add("alias: ${food.aliasesCsv}")
                    if (!food.defaultPortionLabel.isNullOrBlank() && food.defaultPortionGrams != null) {
                        add("1 ${food.defaultPortionLabel} = ${food.defaultPortionGrams.roundToInt()}g")
                    }
                }
                if (subtitleParts.isNotEmpty()) {
                    Text(
                        text = subtitleParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "100g: ${UnitConverter.formatEnergy(food.kcalPer100g, energyUnit)} · " +
                        "P ${food.proteinPer100g.roundToInt()}g · C ${food.carbsPer100g.roundToInt()}g · " +
                        "F ${food.fatPer100g.roundToInt()}g · Fib ${food.fiberPer100g.roundToInt()}g",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldPrimary
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
            }
        }
    }
}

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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(food.displayName()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    label = { Text(if (usePortion && hasPortion) "Count (math ok: 1.5, 3/2)" else "Grams (math ok: 500/3, 120+45)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val presets = if (usePortion && hasPortion) listOf("0.5", "1", "1.5", "2") else listOf("50", "100", "200", "250")
                    presets.forEach { p ->
                        OutlinedButton(
                            onClick = { quantityText = p },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (usePortion && hasPortion) "${p}x" else "${p}g")
                        }
                    }
                }

                Text(
                    text = "${grams.roundToInt()}g → ${UnitConverter.formatEnergy(macros.kcal, energyUnit)} · " +
                        "P ${macros.proteinG.roundToInt()}g · C ${macros.carbsG.roundToInt()}g · " +
                        "F ${macros.fatG.roundToInt()}g · Fib ${macros.fiberG.roundToInt()}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldPrimary
                )
            }
        },
        confirmButton = {
            Button(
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
    var kcal by remember(initial) { mutableStateOf(initial?.kcalPer100g?.toString() ?: "") }
    var protein by remember(initial) { mutableStateOf(initial?.proteinPer100g?.toString() ?: "") }
    var carbs by remember(initial) { mutableStateOf(initial?.carbsPer100g?.toString() ?: "") }
    var fat by remember(initial) { mutableStateOf(initial?.fatPer100g?.toString() ?: "") }
    var fiber by remember(initial) { mutableStateOf(initial?.fiberPer100g?.toString() ?: "0") }
    var portionLabel by remember(initial) { mutableStateOf(initial?.defaultPortionLabel.orEmpty()) }
    var portionGrams by remember(initial) { mutableStateOf(initial?.defaultPortionGrams?.toString().orEmpty()) }
    var isSolverStaple by remember(initial) { mutableStateOf(initial?.isSolverStaple ?: false) }
    var policy by remember { mutableStateOf(RetroactiveUnitPolicy.KEEP_CANONICAL_GRAMS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) stringResource(R.string.food_add_new) else stringResource(R.string.food_edit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(stringResource(R.string.food_name_en)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameDe,
                    onValueChange = { nameDe = it },
                    label = { Text(stringResource(R.string.food_name_de)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = aliases,
                    onValueChange = { aliases = it },
                    label = { Text(stringResource(R.string.food_aliases)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text(stringResource(R.string.food_brand)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("EAN") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(stringResource(R.string.food_per_100g), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kcal,
                        onValueChange = { kcal = it },
                        label = { Text("kcal") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it },
                        label = { Text("Prot") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fiber,
                        onValueChange = { fiber = it },
                        label = { Text("Fiber") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it },
                        label = { Text("Carbs") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it },
                        label = { Text("Fat") },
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
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = portionGrams,
                        onValueChange = { portionGrams = it },
                        label = { Text("Grams / Unit") },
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
                        text = "Backwards Compatibility for Past Logs",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPrimary
                    )
                    RetroPolicyRow(
                        selected = policy == RetroactiveUnitPolicy.KEEP_CANONICAL_GRAMS,
                        title = "Keep past grams, adjust unit count & macros",
                        onClick = { policy = RetroactiveUnitPolicy.KEEP_CANONICAL_GRAMS }
                    )
                    RetroPolicyRow(
                        selected = policy == RetroactiveUnitPolicy.RECALCULATE_CANONICAL_GRAMS,
                        title = "Keep unit count (e.g. 2 scoops), recalc past grams",
                        onClick = { policy = RetroactiveUnitPolicy.RECALCULATE_CANONICAL_GRAMS }
                    )
                    RetroPolicyRow(
                        selected = policy == RetroactiveUnitPolicy.KEEP_SNAPSHOT_UNCHANGED,
                        title = "Leave historical logs untouched",
                        onClick = { policy = RetroactiveUnitPolicy.KEEP_SNAPSHOT_UNCHANGED }
                    )
                }
            }
        },
        confirmButton = {
            Button(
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
                        kcalPer100g = MathExpressionParser.evaluate(kcal) ?: 0.0,
                        proteinPer100g = MathExpressionParser.evaluate(protein) ?: 0.0,
                        carbsPer100g = MathExpressionParser.evaluate(carbs) ?: 0.0,
                        fatPer100g = MathExpressionParser.evaluate(fat) ?: 0.0,
                        fiberPer100g = MathExpressionParser.evaluate(fiber) ?: 0.0,
                        defaultPortionLabel = portionLabel.trim().takeIf { it.isNotBlank() },
                        defaultPortionGrams = MathExpressionParser.evaluate(portionGrams)?.takeIf { it > 0.0 },
                        isSolverStaple = isSolverStaple,
                        source = initial?.source ?: "USER"
                    )
                    onSave(entity, initial?.defaultPortionLabel, policy)
                },
                enabled = nameEn.isNotBlank()
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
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
    val totalKcal = ingredients.sumOf { (f, g) -> f.kcalPer100g * g / 100.0 }
    val totalProtein = ingredients.sumOf { (f, g) -> f.proteinPer100g * g / 100.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.recipe_new)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.recipe_name)) },
                    placeholder = { Text("e.g. Chicken Chili Pot") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cookedYieldText,
                    onValueChange = { cookedYieldText = it },
                    label = { Text(stringResource(R.string.recipe_cooked_weight)) },
                    supportingText = { Text(stringResource(R.string.recipe_cooked_hint)) },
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
                    Button(
                        onClick = {
                            val food = pickedFood ?: return@Button
                            val g = MathExpressionParser.evaluate(rawGramsText) ?: return@Button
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

                if (ingredients.isNotEmpty()) {
                    ingredients.forEachIndexed { idx, (food, grams) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${food.nameEn} (${grams.roundToInt()}g)", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { ingredients.removeAt(idx) }) { Text("Remove") }
                        }
                    }
                    if (yieldG > 0.0) {
                        val kcal100 = totalKcal * 100.0 / yieldG
                        val prot100 = totalProtein * 100.0 / yieldG
                        Text(
                            text = "Cooked per 100g: ${kcal100.roundToInt()} kcal · ${prot100.roundToInt()}g P (pot: ${yieldG.roundToInt()}g)",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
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
