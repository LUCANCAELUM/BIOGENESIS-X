package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AgronomyEngine
import com.example.ui.BiogenesisUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.components.CardHeaderWithTag
import com.example.ui.components.MetricRow
import com.example.ui.components.ProgressBarIndicator
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.scoreColor
import kotlin.math.min

@Composable
fun RadarScreen(state: BiogenesisUiState) {
    val forecastDays = state.days.drop(3)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.radar_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        BiogenesisCard {
            CardHeaderWithTag(
                title = stringResource(R.string.fungal_pressure_title),
                tagText = stringResource(R.string.tag_model_based),
                tagColor = AmberWarning
            )
            Text(
                text = stringResource(R.string.fungal_pressure_sub),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )

            if (forecastDays.isEmpty()) {
                Text(
                    text = "No forecast loaded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    forecastDays.forEach { day ->
                        val risk = min(100, day.blightHours * 9)
                        val barColor = when {
                            risk > 60 -> CoralDanger
                            risk > 35 -> AmberWarning
                            else -> EmeraldAccent
                        }
                        Text(
                            text = "${AgronomyEngine.formatDayLabel(day.date)}: ${day.blightHours} h wet · risk $risk%",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        ProgressBarIndicator(
                            progressPercent = risk,
                            barColor = barColor
                        )
                    }
                }
            }
        }

        BiogenesisCard {
            CardHeaderWithTag(title = stringResource(R.string.spray_windows_title))

            if (state.sprayWindows.isEmpty()) {
                Text(
                    text = "No forecast loaded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                state.sprayWindows.forEach { sw ->
                    MetricRow(
                        label = sw.dayLabel,
                        value = "${sw.ratingLabel} · wind ${sw.windKmh} km/h",
                        valueColor = scoreColor(sw.score)
                    )
                }
            }
        }
    }
}
