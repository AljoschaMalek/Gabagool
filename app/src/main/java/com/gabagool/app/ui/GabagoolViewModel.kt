package com.gabagool.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gabagool.app.GabagoolApp
import com.gabagool.app.data.db.AppSettingsEntity
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.data.db.FoodLogEntity
import com.gabagool.app.data.db.MealPresetEntity
import com.gabagool.app.data.db.ReminderEntity
import com.gabagool.app.data.db.WeightEntryEntity
import com.gabagool.app.data.network.BarcodeLookupResult
import com.gabagool.app.domain.AdaptiveTdeeResult
import com.gabagool.app.domain.DailyBankEntry
import com.gabagool.app.domain.LogicalDateCalculator
import com.gabagool.app.domain.MacroSolver
import com.gabagool.app.domain.MacroTotals
import com.gabagool.app.domain.NutritionCalculator
import com.gabagool.app.domain.QuickAddParser
import com.gabagool.app.domain.RetroactiveUnitPolicy
import com.gabagool.app.domain.SolverCandidate
import com.gabagool.app.domain.SolverSuggestion
import com.gabagool.app.domain.TdeeConfidence
import com.gabagool.app.domain.TrendPoint
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.domain.WeeklyBankSummary
import com.gabagool.app.domain.WeightSample
import com.gabagool.app.domain.WeightTrendEngine
import com.gabagool.app.reminders.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

sealed interface BarcodeUiState {
    data object Idle : BarcodeUiState
    data class Loading(val barcode: String) : BarcodeUiState
    data class Found(val food: FoodItemEntity, val fromLocalDb: Boolean) : BarcodeUiState
    data class NotFound(val barcode: String) : BarcodeUiState
    data class Error(val barcode: String, val message: String) : BarcodeUiState
}

data class TodayDashboardState(
    val selectedDate: LocalDate = LogicalDateCalculator.logicalDateFor(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val logs: List<FoodLogEntity> = emptyList(),
    val totals: MacroTotals = MacroTotals(),
    val satietyScore: Int = 0,
    val isMaintenanceDay: Boolean = false,
    val effectiveKcalTarget: Int = 1900,
    val weeklyBank: WeeklyBankSummary = WeeklyBankSummary(0.0, 0.0, 0.0, 0)
)

data class WeightAnalyticsState(
    val entries: List<WeightEntryEntity> = emptyList(),
    val trendPoints: List<TrendPoint> = emptyList(),
    val adaptiveTdee: AdaptiveTdeeResult = AdaptiveTdeeResult(null, null, null, 0, 0, TdeeConfidence.INSUFFICIENT)
)

@OptIn(ExperimentalCoroutinesApi::class)
class GabagoolViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as GabagoolApp
    private val repo = app.repository
    private val backupManager = app.backupManager

    private val _selectedDate = MutableStateFlow(LogicalDateCalculator.logicalDateFor())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    val settings: StateFlow<AppSettingsEntity> = repo.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettingsEntity())

    val allFoods: StateFlow<List<FoodItemEntity>> = repo.observeAllFoods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val solverStaples: StateFlow<List<FoodItemEntity>> = repo.observeSolverStaples()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mealPresets: StateFlow<List<MealPresetEntity>> = repo.observeMealPresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = repo.observeAllReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _barcodeState = MutableStateFlow<BarcodeUiState>(BarcodeUiState.Idle)
    val barcodeState: StateFlow<BarcodeUiState> = _barcodeState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val selectedDateIso = selectedDate.map { LogicalDateCalculator.formatIso(it) }

    private val todayLogs = selectedDateIso.flatMapLatest { iso ->
        repo.observeLogsForDate(iso)
    }

    private val todayDayState = selectedDateIso.flatMapLatest { iso ->
        repo.observeDayState(iso)
    }

    private val weeklyBankFlow = combine(selectedDate, settings) { date, cfg -> date to cfg }
        .flatMapLatest { (date, cfg) ->
            val start = date.minusDays(6)
            val startIso = LogicalDateCalculator.formatIso(start)
            val endIso = LogicalDateCalculator.formatIso(date)
            combine(
                repo.observeDailyKcalRange(startIso, endIso),
                repo.observeDayStatesRange(startIso, endIso)
            ) { dailyKcal, dayStates ->
                val kcalMap = dailyKcal.associate { it.logicalDate to it.totalKcal }
                val maintenanceSet = dayStates.filter { it.isMaintenanceDay }.map { it.logicalDate }.toSet()
                val entries = (0L..6L).map { offset ->
                    val d = start.plusDays(offset)
                    val iso = LogicalDateCalculator.formatIso(d)
                    val logged = kcalMap[iso] ?: 0.0
                    val target = if (iso in maintenanceSet) cfg.maintenanceKcal else cfg.dailyTargetKcal
                    DailyBankEntry(
                        logicalDate = iso,
                        loggedKcal = logged,
                        targetKcal = target.toDouble(),
                        hasLogs = logged > 0.0
                    )
                }
                NutritionCalculator.calculateWeeklyBank(entries, endIso)
            }
        }

    val dashboardState: StateFlow<TodayDashboardState> = combine(
        selectedDate,
        settings,
        todayLogs,
        todayDayState,
        weeklyBankFlow
    ) { date, cfg, logs, dayState, bank ->
        val totals = logs.fold(MacroTotals()) { acc, item ->
            acc + MacroTotals(
                kcal = item.kcal,
                proteinG = item.proteinG,
                carbsG = item.carbsG,
                fatG = item.fatG,
                fiberG = item.fiberG,
                totalGrams = item.canonicalGrams
            )
        }
        val isMaint = dayState?.isMaintenanceDay == true
        val effectiveTarget = if (isMaint) cfg.maintenanceKcal else cfg.dailyTargetKcal
        TodayDashboardState(
            selectedDate = date,
            settings = cfg,
            logs = logs,
            totals = totals,
            satietyScore = NutritionCalculator.satietyScore(totals),
            isMaintenanceDay = isMaint,
            effectiveKcalTarget = effectiveTarget,
            weeklyBank = bank
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayDashboardState())

    val weightAnalytics: StateFlow<WeightAnalyticsState> = combine(
        repo.observeAllWeights(),
        repo.observeAllDailyKcal()
    ) { entries, dailyKcalRows ->
        val samples = entries.mapNotNull { entry ->
            runCatching { WeightSample(LocalDate.parse(entry.dateIso), entry.weightKg) }.getOrNull()
        }
        val trendPoints = WeightTrendEngine.computeTrend(samples)
        val kcalByDate = dailyKcalRows.mapNotNull { row ->
            runCatching { LocalDate.parse(row.logicalDate) to row.totalKcal }.getOrNull()
        }.toMap()
        val tdee = WeightTrendEngine.estimateAdaptiveTdee(trendPoints, kcalByDate)
        WeightAnalyticsState(
            entries = entries.sortedByDescending { it.dateIso },
            trendPoints = trendPoints,
            adaptiveTdee = tdee
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightAnalyticsState())

    init {
        viewModelScope.launch {
            val cfg = repo.getSettingsOnce()
            _selectedDate.value = LogicalDateCalculator.logicalDateFor(rolloverHour = cfg.rolloverHour)
        }
    }

    fun shiftDate(days: Long) {
        _selectedDate.value = _selectedDate.value.plusDays(days)
    }

    fun jumpToToday() {
        val rollover = settings.value.rolloverHour
        _selectedDate.value = LogicalDateCalculator.logicalDateFor(rolloverHour = rollover)
    }

    fun rankFoods(query: String): List<FoodItemEntity> =
        repo.rankFoodsForQuery(allFoods.value, query)

    fun solveRemainingMacros(): List<SolverSuggestion> {
        val state = dashboardState.value
        val remKcal = (state.effectiveKcalTarget - state.totals.kcal).coerceAtLeast(0.0)
        val remProtein = (state.settings.proteinTargetG - state.totals.proteinG).coerceAtLeast(0.0)
        val remFiber = (state.settings.fiberTargetG - state.totals.fiberG).coerceAtLeast(0.0)

        val candidates = solverStaples.value.map { food ->
            val step = when {
                food.defaultPortionGrams != null && food.defaultPortionGrams in 5.0..60.0 -> food.defaultPortionGrams
                food.kcalPer100g >= 300.0 -> 15.0
                else -> 25.0
            }
            val maxG = if (food.fiberPer100g >= 40.0) 20.0 else 400.0
            SolverCandidate(
                foodId = food.id,
                displayName = food.displayName(),
                kcalPer100g = food.kcalPer100g,
                proteinPer100g = food.proteinPer100g,
                carbsPer100g = food.carbsPer100g,
                fatPer100g = food.fatPer100g,
                fiberPer100g = food.fiberPer100g,
                stepGrams = step,
                maxGrams = maxG
            )
        }
        return MacroSolver.solve(remKcal, remProtein, remFiber, candidates)
    }

    fun logQuickAdd(rawInput: String, matchedFood: FoodItemEntity?, forceGrams: Boolean = false) {
        val food = matchedFood ?: return
        val parsed = QuickAddParser.parse(rawInput)
        val effectiveParsed = if (forceGrams && parsed.amount != null) {
            parsed.copy(unitHint = com.gabagool.app.domain.UnitHint.GRAMS)
        } else {
            parsed
        }
        val resolved = QuickAddParser.resolveGrams(
            parsed = effectiveParsed,
            defaultPortionLabel = food.defaultPortionLabel,
            defaultPortionGrams = food.defaultPortionGrams,
            preferredMassUnit = settings.value.foodMassUnitEnum()
        )
        logFoodDirect(
            food = food,
            canonicalGrams = resolved.canonicalGrams,
            inputQuantity = resolved.inputQuantity,
            unitLabel = resolved.unitLabel,
            gramsPerUnit = resolved.gramsPerUnit
        )
    }

    fun logFoodDirect(
        food: FoodItemEntity,
        canonicalGrams: Double,
        inputQuantity: Double = canonicalGrams,
        unitLabel: String = "g",
        gramsPerUnit: Double = 1.0
    ) {
        if (canonicalGrams <= 0.0) return
        val dateIso = LogicalDateCalculator.formatIso(_selectedDate.value)
        viewModelScope.launch {
            repo.logFood(
                food = food,
                logicalDate = dateIso,
                canonicalGrams = canonicalGrams,
                inputQuantity = inputQuantity,
                unitLabel = unitLabel,
                gramsPerUnit = gramsPerUnit
            )
            _messages.tryEmit("Logged ${food.displayName()}")
        }
    }

    fun logSolverSuggestion(suggestion: SolverSuggestion) {
        val foodsById = allFoods.value.associateBy { it.id }
        val dateIso = LogicalDateCalculator.formatIso(_selectedDate.value)
        viewModelScope.launch {
            suggestion.items.forEach { pick ->
                val food = foodsById[pick.candidate.foodId] ?: return@forEach
                repo.logFood(
                    food = food,
                    logicalDate = dateIso,
                    canonicalGrams = pick.grams,
                    inputQuantity = pick.grams,
                    unitLabel = "g",
                    gramsPerUnit = 1.0
                )
            }
            _messages.tryEmit("Logged macro solver combo")
        }
    }

    fun logQuickEstimate(
        label: String,
        kcal: Double,
        proteinG: Double,
        carbsG: Double,
        fatG: Double,
        fiberG: Double
    ) {
        val dateIso = LogicalDateCalculator.formatIso(_selectedDate.value)
        viewModelScope.launch {
            repo.logQuickEstimate(dateIso, label, kcal, proteinG, carbsG, fatG, fiberG)
            _messages.tryEmit("Logged quick estimate")
        }
    }

    fun logBowlItems(items: List<Pair<FoodItemEntity, Double>>) {
        val dateIso = LogicalDateCalculator.formatIso(_selectedDate.value)
        viewModelScope.launch {
            items.filter { it.second > 0.0 }.forEach { (food, grams) ->
                repo.logFood(
                    food = food,
                    logicalDate = dateIso,
                    canonicalGrams = grams,
                    inputQuantity = grams,
                    unitLabel = "g",
                    gramsPerUnit = 1.0
                )
            }
            _messages.tryEmit("Logged ${items.size} bowl items")
        }
    }

    fun copyYesterday() {
        val target = _selectedDate.value
        val source = target.minusDays(1)
        viewModelScope.launch {
            val count = repo.copyLogsFromDate(
                LogicalDateCalculator.formatIso(source),
                LogicalDateCalculator.formatIso(target)
            )
            if (count > 0) {
                _messages.tryEmit("Copied $count items from yesterday")
            } else {
                _messages.tryEmit("No entries logged yesterday")
            }
        }
    }

    fun deleteLog(log: FoodLogEntity) {
        viewModelScope.launch {
            repo.deleteLog(log)
        }
    }

    fun toggleMaintenanceDay() {
        val dateIso = LogicalDateCalculator.formatIso(_selectedDate.value)
        val next = !dashboardState.value.isMaintenanceDay
        viewModelScope.launch {
            repo.toggleMaintenanceDay(dateIso, next)
            _messages.tryEmit(if (next) "Maintenance Day active — no guilt!" else "Back to daily target")
        }
    }

    fun saveNewOrEditedFood(
        food: FoodItemEntity,
        oldDefaultPortionLabel: String?,
        policy: RetroactiveUnitPolicy
    ) {
        viewModelScope.launch {
            if (food.id == 0L) {
                repo.saveFood(food)
                _messages.tryEmit("Added ${food.displayName()}")
            } else {
                repo.updateFoodWithRetroactivePolicy(food, oldDefaultPortionLabel, policy)
                _messages.tryEmit("Updated ${food.displayName()}")
            }
        }
    }

    fun deleteFood(food: FoodItemEntity) {
        viewModelScope.launch {
            repo.deleteFood(food)
            _messages.tryEmit("Deleted ${food.displayName()}")
        }
    }

    fun createBatchRecipe(
        name: String,
        cookedYieldGrams: Double?,
        ingredients: List<Pair<FoodItemEntity, Double>>
    ) {
        viewModelScope.launch {
            runCatching {
                repo.createBatchCookRecipe(name, cookedYieldGrams, ingredients)
            }.onSuccess {
                _messages.tryEmit("Saved batch recipe: $name")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Failed to save recipe")
            }
        }
    }

    fun saveTodayAsPreset(name: String) {
        val logs = dashboardState.value.logs
        viewModelScope.launch {
            runCatching {
                repo.savePresetFromLogs(name, logs)
            }.onSuccess {
                _messages.tryEmit("Saved preset: $name")
            }.onFailure {
                _messages.tryEmit(it.message ?: "No food items to save as preset")
            }
        }
    }

    fun logPreset(preset: MealPresetEntity, multiplier: Double) {
        val dateIso = LogicalDateCalculator.formatIso(_selectedDate.value)
        viewModelScope.launch {
            repo.logMealPreset(preset.id, dateIso, multiplier)
            _messages.tryEmit("Logged ${preset.name} (${multiplier}x)")
        }
    }

    fun deletePreset(preset: MealPresetEntity) {
        viewModelScope.launch { repo.deleteMealPreset(preset) }
    }

    // Barcode scanning
    fun resetBarcodeState() {
        _barcodeState.value = BarcodeUiState.Idle
    }

    fun lookupBarcode(barcode: String) {
        val cleaned = barcode.trim()
        if (cleaned.isEmpty()) return
        if (_barcodeState.value is BarcodeUiState.Loading) return
        _barcodeState.value = BarcodeUiState.Loading(cleaned)
        viewModelScope.launch {
            when (val result = repo.lookupBarcode(cleaned)) {
                is BarcodeLookupResult.Found -> {
                    _barcodeState.value = BarcodeUiState.Found(result.food, result.fromLocalDb)
                }
                BarcodeLookupResult.NotFound -> {
                    _barcodeState.value = BarcodeUiState.NotFound(cleaned)
                }
                is BarcodeLookupResult.Error -> {
                    _barcodeState.value = BarcodeUiState.Error(cleaned, result.message)
                }
            }
        }
    }

    fun saveScannedFoodAndLog(food: FoodItemEntity, gramsToLog: Double) {
        val dateIso = LogicalDateCalculator.formatIso(_selectedDate.value)
        viewModelScope.launch {
            val savedId = if (food.id == 0L) repo.saveFood(food) else {
                repo.saveFood(food)
                food.id
            }
            val savedFood = food.copy(id = savedId)
            if (gramsToLog > 0.0) {
                repo.logFood(
                    food = savedFood,
                    logicalDate = dateIso,
                    canonicalGrams = gramsToLog,
                    inputQuantity = gramsToLog,
                    unitLabel = "g",
                    gramsPerUnit = 1.0
                )
            }
            _messages.tryEmit("Saved & logged ${savedFood.displayName()}")
            _barcodeState.value = BarcodeUiState.Idle
        }
    }

    // Weight
    fun logWeightInDisplayUnit(displayValue: Double, date: LocalDate = _selectedDate.value, note: String? = null) {
        if (displayValue <= 0.0) return
        val kg = UnitConverter.displayToKg(displayValue, settings.value.weightUnitEnum())
        viewModelScope.launch {
            repo.logWeight(LogicalDateCalculator.formatIso(date), kg, note)
            _messages.tryEmit("Logged weigh-in")
        }
    }

    fun deleteWeight(entry: WeightEntryEntity) {
        viewModelScope.launch { repo.deleteWeight(entry) }
    }

    // Reminders
    fun saveReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            val id = repo.saveReminder(reminder)
            val saved = reminder.copy(id = if (reminder.id == 0L) id else reminder.id)
            ReminderScheduler.schedule(app, saved)
            _messages.tryEmit("Reminder saved")
        }
    }

    fun toggleReminder(reminder: ReminderEntity, enabled: Boolean) {
        viewModelScope.launch {
            val updated = reminder.copy(enabled = enabled)
            repo.updateReminder(updated)
            if (enabled) ReminderScheduler.schedule(app, updated)
            else ReminderScheduler.cancel(app, updated.id)
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            ReminderScheduler.cancel(app, reminder.id)
            repo.deleteReminder(reminder)
            _messages.tryEmit("Reminder deleted")
        }
    }

    // Settings
    fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        val next = transform(settings.value)
        viewModelScope.launch {
            repo.saveSettings(next)
        }
    }

    // Backup & Restore
    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = backupManager.exportToJson()
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output stream")
                }
            }.onSuccess {
                _messages.tryEmit("Backup exported successfully")
            }.onFailure {
                _messages.tryEmit("Export failed: ${it.message}")
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Cannot read backup file")
                }
                val summary = backupManager.importFromJson(json)
                val reminders = repo.getAllRemindersOnce()
                ReminderScheduler.rescheduleAll(app, reminders)
                summary
            }.onSuccess { summary ->
                _messages.tryEmit(
                    "Restored ${summary.foodsRestored} foods, ${summary.logsRestored} logs, ${summary.weightsRestored} weigh-ins"
                )
            }.onFailure {
                _messages.tryEmit("Import failed: ${it.message}")
            }
        }
    }
}
