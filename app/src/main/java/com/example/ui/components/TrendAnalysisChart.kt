package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TrendDayPoint
import com.example.ui.theme.BgForestNight
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.InferredBlue
import com.example.ui.theme.LineBorder
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlin.math.roundToInt

@Composable
fun TrendAnalysisChart(
    points: List<TrendDayPoint>,
    title: String,
    badgeLabel: String,
    badgeColor: Color,
    cropLabel: String?,
    footnote: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var showNutrients by remember { mutableStateOf(true) }
    var showGrowth by remember { mutableStateOf(true) }
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
    val textMeasurer = rememberTextMeasurer()

    BiogenesisCard(modifier = modifier.testTag(testTag)) {
        CardHeaderWithTag(
            title = title,
            tagText = badgeLabel,
            tagColor = badgeColor
        )

        if (!cropLabel.isNullOrBlank()) {
            Text(
                text = "Active crop: $cropLabel",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }

        if (points.isEmpty()) {
            Text(
                text = "No 7-day forecast loaded yet. Refresh live data to render trends.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        } else {
            // Interactive series legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SeriesToggleChip(
                    label = "Soil nutrients",
                    color = InferredBlue,
                    enabled = showNutrients,
                    onClick = {
                        if (!showNutrients || showGrowth) showNutrients = !showNutrients
                    },
                    testTag = "${testTag}_toggle_nutrients"
                )
                SeriesToggleChip(
                    label = "Crop growth",
                    color = EmeraldAccent,
                    enabled = showGrowth,
                    onClick = {
                        if (!showGrowth || showNutrients) showGrowth = !showGrowth
                    },
                    testTag = "${testTag}_toggle_growth"
                )
            }

            // Selected day tooltip callout
            val safeIdx = selectedIdx.coerceIn(0, points.lastIndex)
            val active = points[safeIdx]
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTag}_tooltip"),
                shape = RoundedCornerShape(8.dp),
                color = BgForestNight,
                border = BorderStroke(1.dp, LineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${active.dayLabel} · ${active.summaryNote}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Moisture ${active.moisturePercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (showNutrients) {
                            Text(
                                text = "Nutrients: ${active.soilNutrientScore}/100",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = InferredBlue
                            )
                        }
                        if (showGrowth) {
                            Text(
                                text = "Growth: ${active.cropGrowthProgress}%",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldAccent
                            )
                        }
                    }
                }
            }

            // Native Jetpack Compose Canvas Area + Line Chart
            val count = points.size
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val leftPad = 34.dp.toPx()
                            val rightPad = 14.dp.toPx()
                            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                            val relX = ((offset.x - leftPad) / chartW).coerceIn(0f, 1f)
                            selectedIdx = (relX * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            val leftPad = 34.dp.toPx()
                            val rightPad = 14.dp.toPx()
                            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                            val relX = ((change.position.x - leftPad) / chartW).coerceIn(0f, 1f)
                            selectedIdx = (relX * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        }
                    }
                    .testTag("${testTag}_canvas")
            ) {
                val leftPad = 34.dp.toPx()
                val rightPad = 14.dp.toPx()
                val topPad = 12.dp.toPx()
                val bottomPad = 26.dp.toPx()
                val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                val yTicks = listOf(0, 25, 50, 75, 100)
                yTicks.forEach { tick ->
                    val y = topPad + chartH * (1f - tick / 100f)
                    drawLine(
                        color = LineBorder,
                        start = Offset(leftPad, y),
                        end = Offset(leftPad + chartW, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    val labelLayout = textMeasurer.measure(
                        text = tick.toString(),
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.sp,
                            color = TextMuted
                        )
                    )
                    drawText(
                        textLayoutResult = labelLayout,
                        topLeft = Offset(
                            (leftPad - labelLayout.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                            y - labelLayout.size.height / 2f
                        )
                    )
                }

                fun xFor(index: Int): Float {
                    return if (count <= 1) leftPad + chartW / 2f
                    else leftPad + (chartW * index / (count - 1).toFloat())
                }

                fun yFor(value: Int): Float {
                    val v = value.coerceIn(0, 100) / 100f
                    return topPad + chartH * (1f - v)
                }

                // Active day vertical cursor line
                val activeX = xFor(safeIdx)
                drawLine(
                    color = TextMuted.copy(alpha = 0.45f),
                    start = Offset(activeX, topPad),
                    end = Offset(activeX, topPad + chartH),
                    strokeWidth = 1.dp.toPx()
                )

                // Helper to draw smooth line + gradient area
                fun drawSeries(values: List<Int>, strokeColor: Color) {
                    if (values.isEmpty()) return
                    val pts = values.mapIndexed { idx, v -> Offset(xFor(idx), yFor(v)) }
                    val linePath = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 0 until pts.lastIndex) {
                            val p0 = pts[i]
                            val p1 = pts[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }
                    val areaPath = Path().apply {
                        addPath(linePath)
                        lineTo(pts.last().x, topPad + chartH)
                        lineTo(pts.first().x, topPad + chartH)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                strokeColor.copy(alpha = 0.28f),
                                strokeColor.copy(alpha = 0.02f)
                            ),
                            startY = topPad,
                            endY = topPad + chartH
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = strokeColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    pts.forEachIndexed { idx, pt ->
                        val isSelected = idx == safeIdx
                        if (isSelected) {
                            drawCircle(
                                color = strokeColor.copy(alpha = 0.28f),
                                radius = 7.dp.toPx(),
                                center = pt
                            )
                        }
                        drawCircle(
                            color = BgForestNight,
                            radius = if (isSelected) 4.5.dp.toPx() else 3.2.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = strokeColor,
                            radius = if (isSelected) 3.5.dp.toPx() else 2.2.dp.toPx(),
                            center = pt
                        )
                    }
                }

                if (showNutrients) {
                    drawSeries(points.map { it.soilNutrientScore }, InferredBlue)
                }
                if (showGrowth) {
                    drawSeries(points.map { it.cropGrowthProgress }, EmeraldAccent)
                }

                // X-axis day labels
                points.forEachIndexed { idx, pt ->
                    val shortLabel = pt.dayLabel.split(" ").firstOrNull() ?: pt.dayLabel
                    val layout = textMeasurer.measure(
                        text = shortLabel,
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.sp,
                            fontWeight = if (idx == safeIdx) FontWeight.Bold else FontWeight.Normal,
                            color = if (idx == safeIdx) TextPrimary else TextMuted
                        )
                    )
                    val rawX = xFor(idx) - layout.size.width / 2f
                    val clampedX = rawX.coerceIn(leftPad, size.width - layout.size.width)
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(clampedX, topPad + chartH + 6.dp.toPx())
                    )
                }
            }

            Text(
                text = footnote,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun SeriesToggleChip(
    label: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) color.copy(alpha = 0.14f) else BgForestNight)
            .border(
                width = 1.dp,
                color = if (enabled) color else LineBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (enabled) color else TextMuted)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) TextPrimary else TextMuted
        )
    }
}
