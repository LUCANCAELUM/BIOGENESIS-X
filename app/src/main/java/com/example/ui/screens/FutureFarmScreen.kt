package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FertilizerOption
import com.example.ui.BiogenesisUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.components.BiogenesisDropdown
import com.example.ui.components.CardHeaderWithTag
import com.example.ui.components.MetricRow
import com.example.ui.components.TrendAnalysisChart
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.LineBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlin.math.roundToInt

@Composable
fun FutureFarmScreen(
    state: BiogenesisUiState,
    onRainChange: (Int) -> Unit,
    onIrrigationChange: (Int) -> Unit,
    onFertilizerChange: (FertilizerOption) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.future_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        BiogenesisCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.label_rain_change),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Text(
                    text = "${state.rainChangePct}%",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }
            Slider(
                value = state.rainChangePct.toFloat(),
                onValueChange = { onRainChange(it.roundToInt()) },
                valueRange = -50f..30f,
                modifier = Modifier.testTag("future_rain_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = EmeraldAccent,
                    activeTrackColor = EmeraldAccent,
                    inactiveTrackColor = LineBorder
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.label_irrigation_week),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Text(
                    text = "${state.irrigationMmPerWeek} mm",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }
            Slider(
                value = state.irrigationMmPerWeek.toFloat(),
                onValueChange = { onIrrigationChange(it.roundToInt()) },
                valueRange = 0f..60f,
                modifier = Modifier.testTag("future_irrigation_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = EmeraldAccent,
                    activeTrackColor = EmeraldAccent,
                    inactiveTrackColor = LineBorder
                )
            )

            BiogenesisDropdown(
                label = stringResource(R.string.label_fertilizer),
                selectedItem = state.fertilizerOption,
                items = FertilizerOption.entries,
                itemLabel = { it.label },
                onItemSelected = onFertilizerChange,
                testTag = "future_fertilizer_dropdown"
            )
        }

        BiogenesisCard {
            CardHeaderWithTag(
                title = stringResource(R.string.future_results_title),
                tagText = stringResource(R.string.tag_simulated),
                tagColor = AmberWarning
            )

            val sim = state.futureResult
            if (sim == null) {
                Text(
                    text = "No forecast loaded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                MetricRow("Soil moisture at day 7", "${sim.soilMoistureDay7Percent}%")
                MetricRow("Water-stress days", "${sim.waterStressDays}")
                MetricRow("Crop water use", "${sim.cropWaterUseMm} mm")
                MetricRow("Rain + irrigation", "${sim.rainPlusIrrigationMm} mm")
                MetricRow("Yield index", "${sim.yieldIndex}")
                MetricRow("Cost index", "${sim.costIndex}")
            }

            Text(
                text = stringResource(R.string.future_note),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }

        TrendAnalysisChart(
            points = state.simulatedTrends,
            title = stringResource(R.string.trend_chart_title),
            badgeLabel = stringResource(R.string.tag_simulated),
            badgeColor = AmberWarning,
            cropLabel = state.settings.crops.firstOrNull()?.crop,
            footnote = stringResource(R.string.trend_chart_footnote),
            testTag = "future_trend_chart"
        )
    }
}
