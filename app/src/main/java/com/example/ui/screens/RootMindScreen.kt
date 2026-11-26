package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.BiogenesisUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.components.BiogenesisOutlinedButton
import com.example.ui.components.BiogenesisPrimaryButton
import com.example.ui.components.BiogenesisTextField
import com.example.ui.components.CardHeaderWithTag
import com.example.ui.components.MetricRow
import com.example.ui.components.ProgressBarIndicator
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.InferredBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.scoreColor
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun RootMindScreen(
    state: BiogenesisUiState,
    onRefresh: () -> Unit,
    onSaveLabValues: (ph: Double?, organicMatterPercent: Double?) -> Unit
) {
    var phInput by remember(state.settings.lab.ph) {
        mutableStateOf(state.settings.lab.ph?.toString() ?: "")
    }
    var omInput by remember(state.settings.lab.organicMatterPercent) {
        mutableStateOf(state.settings.lab.organicMatterPercent?.toString() ?: "")
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.rootmind_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        // Real-time Soil Moisture card (Ktor Open-Meteo current-hour depths)
        BiogenesisCard(modifier = Modifier.testTag("rootmind_moisture_card")) {
            CardHeaderWithTag(
                title = stringResource(R.string.realtime_soil_title),
                tagText = stringResource(R.string.tag_live_model),
                tagColor = EmeraldAccent
            )

            val soil = state.realtimeSoilMoisture
            if (soil == null) {
                Text(
                    text = "Real-time soil moisture unavailable. Refresh live data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                Text(
                    text = "Observed hour: ${soil.observationTime}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                MetricRow(
                    label = "Root-zone moisture (3–27 cm)",
                    value = "${soil.rootZoneMoisturePercent}% · ${soil.rootZoneStatus}",
                    valueColor = soilMoistureColor(soil.rootZoneMoisturePercent)
                )
                MetricRow(
                    label = "Soil temperature (6 cm)",
                    value = String.format(Locale.US, "%.1f°C", soil.soilTemp6cm)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    soil.layers.forEach { layer ->
                        val pct = (layer.moistureFraction * 100.0).roundToInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Depth ${layer.depthLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                            Text(
                                text = "$pct% · ${layer.statusLabel}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = soilMoistureColor(pct)
                            )
                        }
                        ProgressBarIndicator(
                            progressPercent = pct.coerceIn(0, 100),
                            barColor = soilMoistureColor(pct)
                        )
                    }
                }
                Text(
                    text = "Modelled in real time via Open-Meteo hourly soil moisture layers, not an in-ground probe.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        // Soil Nutrient & Fertility Levels card (Ktor ISRIC SoilGrids + Lab overrides)
        BiogenesisCard(modifier = Modifier.testTag("rootmind_nutrients_card")) {
            CardHeaderWithTag(
                title = stringResource(R.string.soil_nutrients_title),
                tagText = stringResource(R.string.tag_modelled_map),
                tagColor = InferredBlue
            )

            val profile = state.soilNutrientProfile
            if (profile == null || profile.metrics.isEmpty()) {
                Text(
                    text = stringResource(R.string.soil_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    profile.metrics.forEach { metric ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${metric.name} (${metric.sourceLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${metric.formattedValue} · ${metric.statusLabel}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = scoreColor(metric.scorePercent)
                                )
                            }
                            ProgressBarIndicator(
                                progressPercent = metric.scorePercent,
                                barColor = scoreColor(metric.scorePercent)
                            )
                        }
                    }
                }

                profile.textureSummary?.let { texture ->
                    MetricRow(
                        label = "Soil texture (0–5 cm)",
                        value = texture
                    )
                }

                profile.overallFertilityScore?.let { sh ->
                    MetricRow(
                        label = "Soil health estimate",
                        value = "$sh/100",
                        valueColor = scoreColor(sh)
                    )
                }

                Text(
                    text = stringResource(R.string.soil_model_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        BiogenesisOutlinedButton(
            text = if (state.isRefreshing) "Refreshing…" else stringResource(R.string.btn_refresh_soil),
            onClick = onRefresh,
            enabled = !state.isRefreshing,
            testTag = "refresh_soil_button"
        )

        BiogenesisCard {
            CardHeaderWithTag(title = stringResource(R.string.lab_results_title))

            BiogenesisTextField(
                label = stringResource(R.string.label_ph),
                value = phInput,
                onValueChange = { phInput = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                testTag = "lab_ph_input"
            )

            BiogenesisTextField(
                label = stringResource(R.string.label_om),
                value = omInput,
                onValueChange = { omInput = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                testTag = "lab_om_input"
            )

            BiogenesisPrimaryButton(
                text = stringResource(R.string.btn_save_lab),
                onClick = {
                    val ph = phInput.trim().toDoubleOrNull()
                    val om = omInput.trim().toDoubleOrNull()
                    onSaveLabValues(ph, om)
                },
                testTag = "save_lab_button"
            )

            Text(
                text = stringResource(R.string.microbial_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

private fun soilMoistureColor(percent: Int): Color = when {
    percent < 15 -> CoralDanger
    percent <= 35 -> EmeraldAccent
    else -> InferredBlue
}
