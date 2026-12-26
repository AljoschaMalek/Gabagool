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
import java.time.format.DateTimeFormatter
import java.util.Locale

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

/** A snackbar line, with an optional way back. */
data class UiMessage(val text: String, val undo: (() -> Unit)? = null)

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

    private val _today = MutableStateFlow(LogicalDateCalculator.logicalDateFor())

    /** The current logging day, which changes at the rollover hour. Kept fresh by [syncToday]. */
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    private val _selectedDate = MutableStateFlow(_today.value)
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    val settings: StateFlow<AppSettingsEntity> = repo.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettingsEntity())

    val allFoods: StateFlow<List<FoodItemEntity>> = repo.observeAllFoods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mealPresets: StateFlow<List<MealPresetEntity>> = repo.observeMealPresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val presetBaseMacros: StateFlow<Map<Long, MacroTotals>> = combine(
        repo.observeAllPresetItems(),
        allFoods
    ) { items, foods ->
        val foodsById = foods.associateBy { it.id }
        items.groupBy { it.presetId }.mapValues { (_, presetItems) ->
            presetItems.fold(MacroTotals()) { acc, item ->
                val food = foodsById[item.foodId] ?: return@fold acc
                acc + NutritionCalculator.macrosForGrams(
                    grams = item.canonicalGrams,
                    kcalPer100g = food.kcalPer100g,
                    proteinPer100g = food.proteinPer100g,
                    carbsPer100g = food.carbsPer100g,
                    fatPer100g = food.fatPer100g,
                    fiberPer100g = food.fiberPer100g
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val reminders: StateFlow<List<ReminderEntity>> = repo.observeAllReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _barcodeState = MutableStateFlow<BarcodeUiState>(BarcodeUiState.Idle)
    val barcodeState: StateFlow<BarcodeUiState> = _barcodeState.asStateFlow()

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val selectedDateIso = selectedDate.map { LogicalDateCalculator.formatIso(it) }

    private val todayLogs = selectedDateIso.flatMapLatest { iso ->
        repo.observeLogsForDate(iso)
    }

    private val todayDayState = selectedDateIso.flatMapLatest { iso ->
        repo.observeDayState(iso)
    }

    private val weeklyBankFlow = combine(selectedDate, settings, today) { date, cfg, now -> Triple(date, cfg, now) }
        .flatMapLatest { (date, cfg, now) ->
            val lastFinishedDay = if (date.isBefore(now)) date else now.minusDays(1)
            val start = lastFinishedDay.minusDays(6)
            val startIso = LogicalDateCalculator.formatIso(start)
            val endIso = LogicalDateCalculator.formatIso(lastFinishedDay)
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
                NutritionCalculator.calculateWeeklyBank(entries)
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

    /**
     * Re-reads which day it is. Called while the app is visible, because Android can keep it alive
     * overnight: breakfast would otherwise land on yesterday. A day the user browsed to stays put.
     */
    suspend fun syncToday() {
        val now = LogicalDateCalculator.logicalDateFor(rolloverHour = repo.getSettingsOnce().rolloverHour)
        if (_selectedDate.value == _today.value) _selectedDate.value = now
        _today.value = now
    }

    private fun say(text: String, undo: (() -> Unit)? = null) {
        _messages.tryEmit(UiMessage(text, undo))
    }

    /** " for Dec 24" when the user is logging to a day other than today. */
    private fun dayNote(date: LocalDate): String =
        if (date == _today.value) "" else " for ${date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))}"

    private fun undoLogs(ids: List<Long>): () -> Unit = { viewModelScope.launch { repo.deleteLogs(ids) } }

    fun shiftDate(days: Long) {
        _selectedDate.value = _selectedDate.value.plusDays(days)
    }

    fun jumpToToday() {
        _selectedDate.value = _today.value
    }

    fun rankFoods(query: String): List<FoodItemEntity> =
        repo.rankFoodsForQuery(allFoods.value, query)

    fun solveRemainingMacros(): List<SolverSuggestion> {
        val state = dashboardState.value
        val remKcal = (state.effectiveKcalTarget - state.totals.kcal).coerceAtLeast(0.0)
        val remProtein = (state.settings.proteinTargetG - state.totals.proteinG).coerceAtLeast(0.0)
        val remFiber = (state.settings.fiberTargetG - state.totals.fiberG).coerceAtLeast(0.0)

        val candidates = allFoods.value.filter { it.isSolverStaple }.map { food ->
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
        val date = _selectedDate.value
        viewModelScope.launch {
            val id = repo.logFood(
                food = food,
                logicalDate = LogicalDateCalculator.formatIso(date),
                canonicalGrams = canonicalGrams,
                inputQuantity = inputQuantity,
                unitLabel = unitLabel,
                gramsPerUnit = gramsPerUnit
            )
            say("Logged ${food.displayName()}${dayNote(date)}", undoLogs(listOf(id)))
        }
    }

    private suspend fun logGrams(items: List<Pair<FoodItemEntity, Double>>, date: LocalDate): List<Long> =
        items.filter { it.second > 0.0 }.map { (food, grams) ->
            repo.logFood(food = food, logicalDate = LogicalDateCalculator.formatIso(date), canonicalGrams = grams)
        }

    fun logSolverSuggestion(suggestion: SolverSuggestion) {
        val foodsById = allFoods.value.associateBy { it.id }
        val items = suggestion.items.mapNotNull { pick -> foodsById[pick.candidate.foodId]?.let { it to pick.grams } }
        val date = _selectedDate.value
        viewModelScope.launch {
            val ids = logGrams(items, date)
            say("Logged solver combo${dayNote(date)}", undoLogs(ids))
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
        val date = _selectedDate.value
        viewModelScope.launch {
            val id = repo.logQuickEstimate(
                LogicalDateCalculator.formatIso(date), label.trim(), kcal, proteinG, carbsG, fatG, fiberG
            )
            say("Logged estimate${dayNote(date)}", undoLogs(listOf(id)))
        }
    }

    fun logBowlItems(items: List<Pair<FoodItemEntity, Double>>) {
        val date = _selectedDate.value
        viewModelScope.launch {
            val ids = logGrams(items, date)
            say("Logged ${ids.size} bowl items${dayNote(date)}", undoLogs(ids))
        }
    }

    fun copyYesterday() {
        val target = _selectedDate.value
        viewModelScope.launch {
            val ids = repo.copyLogsFromDate(
                LogicalDateCalculator.formatIso(target.minusDays(1)),
                LogicalDateCalculator.formatIso(target)
            )
            if (ids.isEmpty()) say("Nothing logged the day before")
            else say("Copied ${ids.size} items from the day before", undoLogs(ids))
        }
    }

    /** [factor] scales the amount and every nutrient: 2.0 doubles the entry. */
    fun rescaleLog(log: FoodLogEntity, factor: Double) {
        if (factor <= 0.0 || factor == 1.0) return
        viewModelScope.launch {
            repo.updateLog(log.scaledBy(factor))
            say("Updated ${log.labelSnapshot}") { viewModelScope.launch { repo.updateLog(log) } }
        }
    }

    fun deleteLog(log: FoodLogEntity) {
        viewModelScope.launch {
            repo.deleteLog(log)
            say("Removed ${log.labelSnapshot}") { viewModelScope.launch { repo.restoreLog(log) } }
        }
    }

    fun toggleMaintenanceDay() {
        val dateIso = LogicalDateCalculator.formatIso(_selectedDate.value)
        val next = !dashboardState.value.isMaintenanceDay
        viewModelScope.launch {
            repo.toggleMaintenanceDay(dateIso, next)
            say(if (next) "Maintenance day on" else "Back to daily target")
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
                say("Added ${food.displayName()}")
            } else {
                repo.updateFoodWithRetroactivePolicy(food, oldDefaultPortionLabel, policy)
                say("Updated ${food.displayName()}")
            }
        }
    }

    fun deleteFood(food: FoodItemEntity) {
        viewModelScope.launch {
            repo.deleteFood(food)
            say("Deleted ${food.displayName()}")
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
                say("Saved batch recipe: $name")
            }.onFailure {
                say(it.message ?: "Failed to save recipe")
            }
        }
    }

    fun saveTodayAsPreset(name: String) {
        val logs = dashboardState.value.logs
        viewModelScope.launch {
            runCatching {
                repo.savePresetFromLogs(name, logs)
            }.onSuccess {
                say("Saved preset: $name")
            }.onFailure {
                say(it.message ?: "No food items to save as preset")
            }
        }
    }

    fun logPreset(preset: MealPresetEntity, multiplier: Double) {
        val date = _selectedDate.value
        viewModelScope.launch {
            val expected = repo.getPresetItems(preset.id).size
            val ids = repo.logMealPreset(preset.id, LogicalDateCalculator.formatIso(date), multiplier)
            val missing = expected - ids.size
            when {
                ids.isEmpty() -> say("${preset.name} has no foods left, they were deleted")
                missing > 0 -> say("Logged ${preset.name}${dayNote(date)} without $missing deleted foods", undoLogs(ids))
                else -> say("Logged ${preset.name}${dayNote(date)}", undoLogs(ids))
            }
        }
    }

    fun deletePreset(preset: MealPresetEntity) {
        viewModelScope.launch {
            val items = repo.getPresetItems(preset.id)
            repo.deleteMealPreset(preset)
            say("Deleted preset ${preset.name}") { viewModelScope.launch { repo.restoreMealPreset(preset, items) } }
        }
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
        val date = _selectedDate.value
        viewModelScope.launch {
            val savedFood = food.copy(id = repo.saveFood(food))
            _barcodeState.value = BarcodeUiState.Idle
            if (gramsToLog > 0.0) {
                val ids = logGrams(listOf(savedFood to gramsToLog), date)
                say("Saved and logged ${savedFood.displayName()}${dayNote(date)}", undoLogs(ids))
            } else {
                say("Saved ${savedFood.displayName()}")
            }
        }
    }

    // Weight
    fun logWeightInDisplayUnit(displayValue: Double, date: LocalDate = _selectedDate.value, note: String? = null) {
        if (displayValue <= 0.0) return
        val kg = UnitConverter.displayToKg(displayValue, settings.value.weightUnitEnum())
        viewModelScope.launch {
            repo.logWeight(LogicalDateCalculator.formatIso(date), kg, note)
            say("Logged weigh-in")
        }
    }

    fun deleteWeight(entry: WeightEntryEntity) {
        viewModelScope.launch {
            repo.deleteWeight(entry)
            say("Removed weigh-in") { viewModelScope.launch { repo.restoreWeight(entry) } }
        }
    }

    // Reminders
    fun saveReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            val id = repo.saveReminder(reminder)
            val saved = reminder.copy(id = if (reminder.id == 0L) id else reminder.id)
            ReminderScheduler.schedule(app, saved)
            say("Reminder saved")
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
            say("Reminder deleted") { saveReminder(reminder) }
        }
    }

    // Settings
    fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        viewModelScope.launch {
            repo.updateSettings(transform)
            syncToday()
        }
    }

    // Backup & Restore
    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = backupManager.exportToJson()
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output stream")
                }
            }.onSuccess {
                say("Backup exported")
            }.onFailure {
                say("Export failed: ${it.message}")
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
                val oldReminders = repo.getAllRemindersOnce()
                val summary = backupManager.importFromJson(json)
                oldReminders.forEach { ReminderScheduler.cancel(app, it.id) }
                val reminders = repo.getAllRemindersOnce()
                ReminderScheduler.rescheduleAll(app, reminders)
                summary
            }.onSuccess { summary ->
                say(
                    "Restored ${summary.foodsRestored} foods, ${summary.logsRestored} logs, ${summary.weightsRestored} weigh-ins"
                )
            }.onFailure {
                say("Import failed: ${it.message}")
            }
        }
    }
}
