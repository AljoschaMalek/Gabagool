package com.gabagool.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gabagool.app.domain.SalamiSlices
import com.gabagool.app.ui.theme.Ink
import com.gabagool.app.ui.theme.LabelPaper
import com.gabagool.app.ui.theme.SalamiCheek
import com.gabagool.app.ui.theme.SalamiEaten
import com.gabagool.app.ui.theme.SalamiFat
import com.gabagool.app.ui.theme.SalamiMeat
import com.gabagool.app.ui.theme.SalamiRim

private val FleckY = floatArrayOf(-5f, 4f, -1f, 7f, -7f, 2f)
private val FleckRadius = floatArrayOf(2.4f, 1.8f, 2.8f, 2f, 2.2f, 1.6f)

/** The budget as a fanned salami. Little Gabe is the next slice to go; eaten slices leave outlines. */
@Composable
fun SalamiBar(slices: SalamiSlices, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .semantics { contentDescription = "${slices.left} of ${slices.total} slices left, 100 kcal each" }
    ) {
        val sliceRadius = 17.5.dp.toPx()
        val edge = 20.dp.toPx()
        val step = if (slices.total > 1) {
            ((size.width - 2 * edge) / (slices.total - 1)).coerceAtMost(sliceRadius * 1.8f)
        } else 0f
        fun center(index: Int) = Offset(edge + index * step, size.height / 2)

        for (i in slices.total - 1 downTo slices.left) {
            drawCircle(LabelPaper, 16.5.dp.toPx(), center(i))
            drawCircle(SalamiEaten, 16.5.dp.toPx(), center(i), style = Stroke(1.5.dp.toPx()))
        }
        for (i in 0 until slices.left - 1) drawSlice(center(i), sliceRadius, i)
        if (slices.left > 0) drawGabe(center(slices.left - 1))
    }
}

private fun DrawScope.drawSlice(center: Offset, radius: Float, index: Int) {
    drawCircle(SalamiMeat, radius, center)
    drawCircle(SalamiRim, radius, center, style = Stroke(2.5.dp.toPx()))
    drawCircle(
        color = SalamiFat,
        radius = FleckRadius[index % FleckRadius.size].dp.toPx(),
        center = center + Offset((-11).dp.toPx(), FleckY[index % FleckY.size].dp.toPx())
    )
}

private fun DrawScope.drawGabe(center: Offset) {
    val dp = 1.dp.toPx() * 0.97f
    withTransform({
        translate(center.x, center.y)
        scale(dp, dp, Offset.Zero)
    }) {
        drawCircle(SalamiMeat, 20f, Offset.Zero)
        drawCircle(SalamiRim, 20f, Offset.Zero, style = Stroke(2.5f))
        drawPath(
            Path().apply { moveTo(-13f, -9f); cubicTo(-8f, -13f, -4f, -8f, 1f, -13f) },
            SalamiFat,
            style = Stroke(3.5f, cap = StrokeCap.Round)
        )
        drawCircle(SalamiFat, 2.2f, Offset(10f, -10f))
        for (side in intArrayOf(-1, 1)) {
            drawCircle(Ink, 2.5f, Offset(6.5f * side, -1f))
            drawOval(SalamiCheek, Offset(11f * side - 2.6f, 2.5f), Size(5.2f, 3f))
        }
        drawPath(
            Path().apply { moveTo(-4f, 5f); cubicTo(-2f, 8.5f, 2f, 8.5f, 4f, 5f) },
            Ink,
            style = Stroke(2f, cap = StrokeCap.Round)
        )
    }
}
