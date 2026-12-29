package com.gabagool.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gabagool.app.R
import com.gabagool.app.domain.MathExpressionParser
import com.gabagool.app.domain.TrendPoint
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.domain.WeightUnit
import com.gabagool.app.ui.GabagoolViewModel
import com.gabagool.app.ui.components.ActionField
import com.gabagool.app.ui.components.BigFigure
import com.gabagool.app.ui.components.FactRow
import com.gabagool.app.ui.components.FactsLabel
import com.gabagool.app.ui.components.LedgerRow
import com.gabagool.app.ui.components.Rule
import com.gabagool.app.ui.components.SwipeToRemove
import com.gabagool.app.ui.theme.Hairline
import com.gabagool.app.ui.theme.Ink
import com.gabagool.app.ui.theme.InkSoft
import com.gabagool.app.ui.theme.LabelPaper
import com.gabagool.app.ui.theme.OverRed
import com.gabagool.app.ui.theme.Oxblood
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun WeightScreen(viewModel: GabagoolViewModel) {
    val analytics by viewModel.weightAnalytics.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()

    val weightUnit = settings.weightUnitEnum()
    val energyUnit = settings.energyUnitEnum()

    var weightInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val latestPoint = analytics.trendPoints.lastOrNull()
    val tdee = analytics.adaptiveTdee
    val weightKg = MathExpressionParser.evaluate(weightInput)?.let { UnitConverter.displayToKg(it, weightUnit) }
    // One slipped decimal point (825 instead of 82.5) would bend the trend for weeks.
    val isPlausible = weightKg != null && weightKg in 25.0..350.0
    val save = {
        val value = MathExpressionParser.evaluate(weightInput)
        if (value != null && isPlausible) {
            viewModel.logWeightInDisplayUnit(value, selectedDate, noteInput)
            weightInput = ""
            noteInput = ""
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp)
    ) {
        item {
            Text(
                text = "Weigh-in for ${selectedDate.format(rowDate)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = 12.dp)
            )
            ActionField(
                value = weightInput,
                onValueChange = { weightInput = it },
                placeholder = "Weight in ${weightUnit.symbol}",
                actionLabel = stringResource(R.string.action_save),
                actionEnabled = isPlausible,
                onAction = save,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() })
            )
            if (weightKg != null && !isPlausible) {
                Text(
                    text = "Out of range (${weightUnit.symbol}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = OverRed,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            if (weightInput.isNotBlank()) {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Note") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
        }

        item {
            FactsLabel(title = stringResource(R.string.facts_weight_title)) {
                Rule(10.dp, Modifier.padding(top = 6.dp))
                BigFigure(
                    name = stringResource(R.string.weight_trend_label),
                    value = latestPoint?.let { UnitConverter.formatWeight(it.trendWeightKg, weightUnit) } ?: "–",
                    size = 44
                )
                Rule(5.dp)
                FactRow(
                    name = stringResource(R.string.weight_latest_label),
                    amount = latestPoint?.let { UnitConverter.formatWeight(it.rawWeightKg, weightUnit) } ?: "–"
                )
                FactRow(
                    name = "Change per week",
                    amount = tdee.trendDeltaKgPerWeek?.let {
                        String.format(Locale.US, "%+.2f %s", UnitConverter.kgToDisplay(it, weightUnit), weightUnit.symbol)
                    } ?: "–"
                )
                FactRow(
                    name = stringResource(R.string.weight_tdee_label),
                    amount = tdee.estimatedTdeeKcal?.let { UnitConverter.formatEnergy(it.toDouble(), energyUnit) } ?: "–",
                    strong = true
                )
                FactRow(
                    name = "Average eaten",
                    amount = tdee.avgDailyIntakeKcal?.let { UnitConverter.formatEnergy(it.toDouble(), energyUnit) } ?: "–",
                    rule = false
                )
                Rule(5.dp)
                Text(
                    text = if (tdee.estimatedTdeeKcal != null) {
                        "${tdee.confidence.name.lowercase().replaceFirstChar { it.uppercase() }} confidence, " +
                            "from ${tdee.validIntakeDays} logged days over ${tdee.spanDays}."
                    } else {
                        stringResource(R.string.weight_tdee_insufficient)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (analytics.trendPoints.size >= 2) {
                    WeightTrendChart(points = analytics.trendPoints.takeLast(45), weightUnit = weightUnit)
                }
            }
        }

        item {
            Text(
                text = "Weigh-ins (${analytics.entries.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
            )
        }

        if (analytics.entries.isEmpty()) {
            item {
                Text(
                    text = "No weigh-ins yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft
                )
            }
        }
        items(analytics.entries, key = { it.id }) { entry ->
            SwipeToRemove(onRemove = { viewModel.deleteWeight(entry) }) {
                LedgerRow(
                    name = runCatching { LocalDate.parse(entry.dateIso).format(rowDate) }.getOrDefault(entry.dateIso),
                    subline = entry.note,
                    figure = UnitConverter.formatWeight(entry.weightKg, weightUnit),
                    onClick = null
                )
            }
        }
    }
}

private val rowDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)

@Composable
private fun WeightTrendChart(
    points: List<TrendPoint>,
    weightUnit: WeightUnit
) {
    val displayValues = points.flatMap {
        listOf(
            UnitConverter.kgToDisplay(it.rawWeightKg, weightUnit),
            UnitConverter.kgToDisplay(it.trendWeightKg, weightUnit)
        )
    }
    val minVal = (displayValues.minOrNull() ?: 0.0) - 0.5
    val maxVal = (displayValues.maxOrNull() ?: 1.0) + 0.5
    val valueRange = (maxVal - minVal).coerceAtLeast(1.0)

    val startDate = points.first().date
    val totalDays = ChronoUnit.DAYS.between(startDate, points.last().date).coerceAtLeast(1L).toFloat()

    val rawKg = points.map { it.rawWeightKg }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Trend & scale", style = MaterialTheme.typography.bodySmall)
        Text(
            text = "${UnitConverter.formatWeight(rawKg.min(), weightUnit)} to ${UnitConverter.formatWeight(rawKg.max(), weightUnit)}",
            style = MaterialTheme.typography.bodySmall
        )
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .padding(vertical = 8.dp)
            .semantics {
                contentDescription = "Weight from ${UnitConverter.formatWeight(points.first().trendWeightKg, weightUnit)} " +
                    "to ${UnitConverter.formatWeight(points.last().trendWeightKg, weightUnit)}"
            }
    ) {
        // Leaves room for the dots, which sit right on the edges for the first and last weigh-in.
        val inset = 4.dp.toPx()
        val w = size.width - 2 * inset
        val h = size.height
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)

        fun xFor(point: TrendPoint): Float {
            val days = ChronoUnit.DAYS.between(startDate, point.date).toFloat()
            return inset + (days / totalDays) * w
        }

        fun yFor(kg: Double): Float {
            val v = UnitConverter.kgToDisplay(kg, weightUnit)
            val norm = ((v - minVal) / valueRange).toFloat().coerceIn(0f, 1f)
            return h - (norm * h)
        }

        // Draw subtle horizontal guide lines
        for (i in 0..3) {
            val y = h * (i / 3f)
            drawLine(
                color = Hairline,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Draw trend segments (dashed when user skipped >= 4 days!)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val isLongGap = curr.gapDaysSincePrevious >= 4L
            drawLine(
                color = Oxblood,
                start = Offset(xFor(prev), yFor(prev.trendWeightKg)),
                end = Offset(xFor(curr), yFor(curr.trendWeightKg)),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = if (isLongGap) dashEffect else null
            )
        }

        points.forEach { pt ->
            drawCircle(color = LabelPaper, radius = 3.dp.toPx(), center = Offset(xFor(pt), yFor(pt.rawWeightKg)))
            drawCircle(
                color = Ink,
                radius = 3.dp.toPx(),
                center = Offset(xFor(pt), yFor(pt.rawWeightKg)),
                style = Stroke(1.5.dp.toPx())
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(points.first().date.format(rowDate), style = MaterialTheme.typography.bodySmall)
        Text(points.last().date.format(rowDate), style = MaterialTheme.typography.bodySmall)
    }
}
