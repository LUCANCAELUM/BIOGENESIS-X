package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AgronomyEngine
import com.example.model.AlertSeverity
import com.example.model.WeatherAlert
import com.example.model.WeatherAlertCategory
import com.example.ui.BiogenesisUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.components.BiogenesisOutlinedButton
import com.example.ui.components.CardHeaderWithTag
import com.example.ui.components.MetricRow
import com.example.ui.components.ProgressBarIndicator
import com.example.ui.components.TagBadge
import com.example.ui.components.TrendAnalysisChart
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BgForestNight
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.InferredBlue
import com.example.ui.theme.LineBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.scoreColor
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CommandScreen(
    state: BiogenesisUiState,
    onRefresh: () -> Unit,
    onOpenSoilProfile: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.command_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        // Live conditions card from Ktor Open-Meteo current feed
        state.cachedData?.weather?.current?.let { current ->
            BiogenesisCard(modifier = Modifier.testTag("live_conditions_card")) {
                CardHeaderWithTag(
                    title = stringResource(R.string.current_weather_title),
                    tagText = AgronomyEngine.describeWeatherCode(current.weatherCode),
                    tagColor = EmeraldAccent
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QuickStat(
                        label = "Temp",
                        value = current.temperatureC?.let { "${it.roundToInt()}°C" } ?: "–",
                        modifier = Modifier.weight(1f)
                    )
                    QuickStat(
                        label = "Humidity",
                        value = current.relativeHumidityPercent?.let { "${it.roundToInt()}%" } ?: "–",
                        modifier = Modifier.weight(1f)
                    )
                    QuickStat(
                        label = "Wind",
                        value = current.windSpeedKmh?.let { "${it.roundToInt()} km/h" } ?: "–",
                        modifier = Modifier.weight(1f)
                    )
                    QuickStat(
                        label = "Rain",
                        value = current.precipitationMm?.let {
                            String.format(Locale.US, "%.1f mm", it)
                        } ?: "–",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Weather Alerts Card
        BiogenesisCard(modifier = Modifier.testTag("weather_alerts_card")) {
            val highCount = state.alerts.count { it.severity == AlertSeverity.HIGH }
            CardHeaderWithTag(
                title = stringResource(R.string.alerts_title),
                tagText = if (state.alerts.isNotEmpty()) "${state.alerts.size} active" else null,
                tagColor = if (highCount > 0) CoralDanger else AmberWarning
            )

            if (state.alerts.isEmpty()) {
                Text(
                    text = stringResource(R.string.alerts_steady),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.alerts.forEach { alert ->
                        WeatherAlertItem(alert = alert)
                    }
                }
            }
        }

        // Real-time Soil Moisture & Nutrients Quick Card
        BiogenesisCard(modifier = Modifier.testTag("realtime_soil_summary_card")) {
            CardHeaderWithTag(
                title = stringResource(R.string.realtime_soil_title),
                tagText = stringResource(R.string.tag_live_model),
                tagColor = InferredBlue
            )

            val soil = state.realtimeSoilMoisture
            val nutrients = state.soilNutrientProfile

            if (soil == null && nutrients == null) {
                Text(
                    text = "No soil telemetry loaded yet. Refresh live data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                if (soil != null) {
                    MetricRow(
                        label = "Root-zone moisture (3–27 cm)",
                        value = "${soil.rootZoneMoisturePercent}% · ${soil.rootZoneStatus}",
                        valueColor = moistureTint(soil.rootZoneMoisturePercent)
                    )
                    MetricRow(
                        label = "Soil temperature (6 cm)",
                        value = String.format(Locale.US, "%.1f°C", soil.soilTemp6cm)
                    )
                    soil.layers.forEach { layer ->
                        val pct = (layer.moistureFraction * 100.0).roundToInt()
                        Text(
                            text = "${layer.depthLabel}: $pct% (${layer.statusLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        ProgressBarIndicator(
                            progressPercent = pct.coerceIn(0, 100),
                            barColor = moistureTint(pct)
                        )
                    }
                }

                if (nutrients != null && nutrients.metrics.isNotEmpty()) {
                    HorizontalDivider(
                        color = LineBorder,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    nutrients.metrics.take(3).forEach { metric ->
                        MetricRow(
                            label = metric.name,
                            value = metric.formattedValue,
                            valueColor = scoreColor(metric.scorePercent),
                            trailingHint = metric.statusLabel
                        )
                    }
                }

                BiogenesisOutlinedButton(
                    text = stringResource(R.string.btn_inspect_soil),
                    onClick = onOpenSoilProfile,
                    testTag = "open_soil_profile_button"
                )
            }
        }

        // 7-day soil nutrient & crop growth trend analysis chart
        TrendAnalysisChart(
            points = state.baselineTrends,
            title = stringResource(R.string.trend_chart_title),
            badgeLabel = stringResource(R.string.tag_inferred),
            badgeColor = InferredBlue,
            cropLabel = state.settings.crops.firstOrNull()?.crop,
            footnote = stringResource(R.string.trend_chart_footnote),
            testTag = "command_trend_chart"
        )

        // Farm advantage score card
        BiogenesisCard {
            CardHeaderWithTag(
                title = stringResource(R.string.farm_advantage_label),
                tagText = stringResource(R.string.tag_inferred),
                tagColor = InferredBlue,
                isSubtitleHeader = true
            )

            val adv = state.advantage
            Text(
                text = if (adv != null) "${adv.totalScore}/100" else if (state.cachedData?.weather == null) "No data" else "–",
                style = MaterialTheme.typography.displaySmall,
                color = if (adv != null) scoreColor(adv.totalScore) else TextPrimary
            )

            if (adv != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    adv.factors.forEach { factor ->
                        Text(
                            text = "${factor.label}: ${factor.score} (weight ${factor.weightPercent}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        ProgressBarIndicator(
                            progressPercent = factor.score,
                            barColor = scoreColor(factor.score)
                        )
                    }
                }
            }
        }

        // Best days card
        BiogenesisCard {
            CardHeaderWithTag(title = stringResource(R.string.best_days_title))

            if (state.bestDays.isEmpty()) {
                Text(
                    text = "No forecast loaded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                state.bestDays.forEach { rec ->
                    MetricRow(
                        label = rec.actionLabel,
                        value = "${rec.bestDayLabel} · ${rec.bestScore}/100",
                        trailingHint = "(today ${rec.todayScore})"
                    )
                }
            }

            Text(
                text = stringResource(R.string.best_days_sub),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }

        BiogenesisOutlinedButton(
            text = if (state.isRefreshing) "Refreshing…" else stringResource(R.string.btn_refresh_live),
            onClick = onRefresh,
            enabled = !state.isRefreshing,
            testTag = "refresh_live_button"
        )
    }
}

@Composable
private fun QuickStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
    }
}

@Composable
private fun WeatherAlertItem(alert: WeatherAlert) {
    val accent = when (alert.severity) {
        AlertSeverity.HIGH -> CoralDanger
        AlertSeverity.MODERATE -> AmberWarning
        AlertSeverity.ADVISORY -> InferredBlue
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("alert_item_${alert.id}"),
        shape = RoundedCornerShape(8.dp),
        color = BgForestNight,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = alertIcon(alert.category),
                        contentDescription = alert.title,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = alert.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = accent
                    )
                }
                TagBadge(text = "${alert.severity.label} · ${alert.timeframe}", color = accent)
            }
            Text(
                text = alert.message,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }
    }
}

private fun alertIcon(category: WeatherAlertCategory): ImageVector = when (category) {
    WeatherAlertCategory.RAIN_FLOOD -> Icons.Filled.WaterDrop
    WeatherAlertCategory.HEAT -> Icons.Filled.Thermostat
    WeatherAlertCategory.COLD_FROST -> Icons.Filled.AcUnit
    WeatherAlertCategory.WIND_STORM -> Icons.Filled.Air
    WeatherAlertCategory.HUMID_BLIGHT -> Icons.Filled.Eco
    WeatherAlertCategory.DROUGHT -> Icons.Filled.WbSunny
    WeatherAlertCategory.UV_EXPOSURE -> Icons.Filled.WbSunny
}

private fun moistureTint(percent: Int): Color = when {
    percent < 15 -> CoralDanger
    percent <= 35 -> EmeraldAccent
    else -> InferredBlue
}
