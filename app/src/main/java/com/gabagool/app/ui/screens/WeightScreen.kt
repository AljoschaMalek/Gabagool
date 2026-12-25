package com.gabagool.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gabagool.app.R
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.MathExpressionParser
import com.gabagool.app.domain.TdeeConfidence
import com.gabagool.app.domain.TrendPoint
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.domain.WeightUnit
import com.gabagool.app.ui.GabagoolViewModel
import com.gabagool.app.ui.theme.AmberProtein
import com.gabagool.app.ui.theme.CyanFiber
import com.gabagool.app.ui.theme.EmeraldPrimary
import com.gabagool.app.ui.theme.TextSecondary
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

    val latestPoint = analytics.trendPoints.lastOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.weight_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // Quick Weigh-In Card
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
                        text = "${stringResource(R.string.weight_log_entry)} ($selectedDate)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = weightInput,
                            onValueChange = { weightInput = it },
                            label = { Text("Weight (${weightUnit.symbol})") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val value = MathExpressionParser.evaluate(weightInput) ?: return@Button
                                viewModel.logWeightInDisplayUnit(value, selectedDate, noteInput)
                                weightInput = ""
                                noteInput = ""
                            },
                            enabled = (MathExpressionParser.evaluate(weightInput) ?: 0.0) > 0.0
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Optional note (e.g. salty dinner, post-run)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Metrics Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = stringResource(R.string.weight_trend_label),
                    value = latestPoint?.let { UnitConverter.formatWeight(it.trendWeightKg, weightUnit) } ?: "—",
                    accent = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = stringResource(R.string.weight_latest_label),
                    value = latestPoint?.let { UnitConverter.formatWeight(it.rawWeightKg, weightUnit) } ?: "—",
                    accent = CyanFiber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Adaptive TDEE Card
        item {
            val tdee = analytics.adaptiveTdee
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.weight_tdee_label),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (tdee.confidence != TdeeConfidence.INSUFFICIENT) {
                            Text(
                                text = "${tdee.confidence.name} confidence",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberProtein
                            )
                        }
                    }

                    if (tdee.estimatedTdeeKcal != null) {
                        Text(
                            text = UnitConverter.formatEnergy(tdee.estimatedTdeeKcal.toDouble(), energyUnit) + " / day",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                        val deltaDisplay = tdee.trendDeltaKgPerWeek?.let { kgPerWk ->
                            val converted = UnitConverter.kgToDisplay(kgPerWk, weightUnit)
                            String.format(Locale.US, "%+.2f %s/wk", converted, weightUnit.symbol)
                        } ?: ""
                        Text(
                            text = "Trend: $deltaDisplay · Avg intake: ${tdee.avgDailyIntakeKcal} kcal (${tdee.validIntakeDays} logged days / ${tdee.spanDays}d span)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.weight_tdee_insufficient),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Gap-Safe Trend Chart
        if (analytics.trendPoints.size >= 2) {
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
                            text = "Smoothed Trend (solid) vs. Raw Scale (dots)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        WeightTrendChart(
                            points = analytics.trendPoints.takeLast(45),
                            weightUnit = weightUnit
                        )
                        Text(
                            text = stringResource(R.string.weight_gap_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // History Header
        item {
            Text(
                text = "History (${analytics.entries.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (analytics.entries.isEmpty()) {
            item {
                Text(
                    text = "No weigh-ins logged yet. Skipped days are completely fine—log whenever you step on the scale.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(analytics.entries, key = { it.id }) { entry ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.dateIso, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = UnitConverter.formatWeight(entry.weightKg, weightUnit),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (!entry.note.isNullOrBlank()) {
                                Text(entry.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteWeight(entry) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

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

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .padding(vertical = 8.dp)
    ) {
        val w = size.width
        val h = size.height
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)

        fun xFor(point: TrendPoint): Float {
            val days = ChronoUnit.DAYS.between(startDate, point.date).toFloat()
            return (days / totalDays) * w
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
                color = TextSecondary.copy(alpha = 0.15f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.5f
            )
        }

        // Draw trend segments (dashed when user skipped >= 4 days!)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val isLongGap = curr.gapDaysSincePrevious >= 4L
            drawLine(
                color = EmeraldPrimary,
                start = Offset(xFor(prev), yFor(prev.trendWeightKg)),
                end = Offset(xFor(curr), yFor(curr.trendWeightKg)),
                strokeWidth = 5f,
                cap = StrokeCap.Round,
                pathEffect = if (isLongGap) dashEffect else null
            )
        }

        // Draw dimmed raw weigh-in dots and small trend nodes
        points.forEach { pt ->
            val x = xFor(pt)
            drawCircle(
                color = TextSecondary.copy(alpha = 0.45f),
                radius = 5.5f,
                center = Offset(x, yFor(pt.rawWeightKg))
            )
            drawCircle(
                color = EmeraldPrimary,
                radius = 4f,
                center = Offset(x, yFor(pt.trendWeightKg))
            )
        }
    }
}
