package com.example.domain

import com.example.model.AdvantageFactor
import com.example.model.AdvantageResult
import com.example.model.AlertSeverity
import com.example.model.BestDayRecommendation
import com.example.model.BiodiversityCategory
import com.example.model.BiodiversityLogEntry
import com.example.model.BiodiversitySummary
import com.example.model.CachedFarmData
import com.example.model.DayScores
import com.example.model.DaySummary
import com.example.model.FarmSettings
import com.example.model.FertilizerOption
import com.example.model.FutureSimulationResult
import com.example.model.InsectCount
import com.example.model.RealtimeSoilMoistureSnapshot
import com.example.model.SoilLayerMoisture
import com.example.model.SoilNutrientMetric
import com.example.model.SoilNutrientProfile
import com.example.model.SprayWindowItem
import com.example.model.TrendDayPoint
import com.example.model.WeatherAlert
import com.example.model.WeatherAlertCategory
import com.example.model.WeatherData
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object AgronomyEngine {

    private fun clamp100(x: Double): Double = max(0.0, min(100.0, x))

    private fun avg(values: List<Double?>): Double {
        val valid = values.filterNotNull()
        return if (valid.isNotEmpty()) valid.sum() / valid.size else 0.0
    }

    fun formatDayLabel(isoDate: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(isoDate)
            if (date != null) {
                SimpleDateFormat("EEE d", Locale.getDefault()).format(date)
            } else {
                isoDate
            }
        } catch (_: Exception) {
            isoDate
        }
    }

    fun describeWeatherCode(code: Int?): String = when (code) {
        null -> "Conditions"
        0 -> "Clear sky"
        1 -> "Mainly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog / mist"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61, 63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71, 73, 75, 77 -> "Snow / sleet"
        80, 81 -> "Rain showers"
        82 -> "Violent showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm & hail"
        else -> "Mixed weather"
    }

    fun buildDays(weather: WeatherData): List<DaySummary> {
        val h = weather.hourly
        val d = weather.daily
        val result = ArrayList<DaySummary>(d.time.size)
        for (i in d.time.indices) {
            val s = i * 24
            val e = s + 24

            fun slice(list: List<Double?>, from: Int = s, to: Int = e): List<Double?> {
                if (from >= list.size) return emptyList()
                return list.subList(from, min(to, list.size))
            }

            val rh = slice(h.relativeHumidity2m)
            val temp = slice(h.temperature2m)
            val windDay = slice(h.windSpeed10m, s + 6, s + 18).map { it ?: 0.0 }
            val precipDay = slice(h.precipitation, s + 6, s + 18).sumOf { it ?: 0.0 }

            var blightHours = 0
            for (j in rh.indices) {
                val rVal = rh[j]
                val tVal = temp.getOrNull(j)
                if (rVal != null && tVal != null && rVal >= 90.0 && tVal in 10.0..25.0) {
                    blightHours++
                }
            }

            result.add(
                DaySummary(
                    date = d.time[i],
                    tempMax = d.temperature2mMax.getOrNull(i) ?: 0.0,
                    tempMin = d.temperature2mMin.getOrNull(i) ?: 0.0,
                    rainMm = d.precipitationSum.getOrNull(i) ?: 0.0,
                    et0Mm = d.et0Evapotranspiration.getOrNull(i) ?: 0.0,
                    avgRh = avg(rh),
                    maxDayWindKmh = windDay.maxOrNull() ?: 0.0,
                    maxWindGustKmh = d.windGusts10mMax.getOrNull(i) ?: 0.0,
                    uvIndexMax = d.uvIndexMax.getOrNull(i) ?: 0.0,
                    weatherCode = d.weatherCode.getOrNull(i) ?: 0,
                    blightHours = blightHours,
                    soilMoisture3to9 = avg(slice(h.soilMoisture3to9cm)),
                    soilTemp6cm = avg(slice(h.soilTemperature6cm)),
                    daytimeRainMm = precipDay
                )
            )
        }
        return result
    }

    fun scoreDay(x: DaySummary, nextDay: DaySummary, settings: FarmSettings): DayScores {
        val wYield = settings.priorities.yield / 100.0
        val wWater = settings.priorities.water / 100.0
        val wCost = settings.priorities.cost / 100.0
        val wRisk = settings.priorities.risk / 100.0
        val y = 1.0 + 0.2 * wYield

        val plant = clamp100(100.0 - abs(x.soilMoisture3to9 - 0.28) * 350.0) * 0.4 +
            clamp100((x.soilTemp6cm - 12.0) * 12.0) * 0.3 +
            clamp100(100.0 - x.rainMm * 4.0) * 0.3

        val spray = clamp100(100.0 - x.maxDayWindKmh * 7.0) * 0.4 +
            clamp100(100.0 - x.daytimeRainMm * 60.0) * 0.4 +
            clamp100(100.0 - (x.avgRh - 60.0) * 2.5) * 0.2 -
            12.0 * wCost

        val irr = clamp100(
            max(0.0, x.et0Mm - x.rainMm) * 22.0 -
                nextDay.rainMm * 6.0 -
                (if (x.soilMoisture3to9 > 0.3) 30.0 else 0.0) * (0.5 + wWater)
        ) * y - 10.0 * wCost

        val harv = clamp100(100.0 - x.rainMm * 15.0) * 0.6 +
            clamp100(100.0 - (x.avgRh - 50.0) * 2.0) * 0.4

        val rk = wRisk * clamp100(x.blightHours * 9.0) * 0.2

        return DayScores(
            plant = clamp100(plant * y - rk),
            spray = clamp100(spray - rk),
            irrigate = clamp100(irr),
            harvest = clamp100(harv - rk)
        )
    }

    fun soilHealth(data: CachedFarmData?, settings: FarmSettings): Int? {
        val g = data?.soilGrids
        val ph = settings.lab.ph ?: g?.phh2o?.div(10.0)
        val soc = settings.lab.organicMatterPercent?.times(5.8) ?: g?.soc?.div(10.0)
        val components = mutableListOf<Double>()
        if (ph != null) {
            components.add(100.0 - min(100.0, abs(ph - 6.5) * 35.0))
        }
        if (soc != null) {
            components.add(clamp100((soc - 5.0) * 4.0))
        }
        g?.nitrogen?.let { nCgKg ->
            val nGKg = nCgKg / 100.0
            components.add(clamp100((nGKg / 2.5) * 100.0))
        }
        g?.cec?.let { cecMmol ->
            val cecCmol = cecMmol / 10.0
            components.add(clamp100((cecCmol / 25.0) * 100.0))
        }
        return if (components.isNotEmpty()) components.average().roundToInt() else null
    }

    fun buildSoilNutrientProfile(data: CachedFarmData?, settings: FarmSettings): SoilNutrientProfile? {
        val g = data?.soilGrids
        val labPh = settings.lab.ph
        val labOm = settings.lab.organicMatterPercent
        if (g == null && labPh == null && labOm == null) return null

        val metrics = mutableListOf<SoilNutrientMetric>()

        val effectivePh = labPh ?: g?.phh2o?.div(10.0)
        if (effectivePh != null) {
            val phScore = (100.0 - min(100.0, abs(effectivePh - 6.5) * 35.0)).roundToInt()
            val phStatus = when {
                effectivePh < 5.5 -> "Acidic"
                effectivePh > 7.6 -> "Alkaline"
                else -> "Optimal"
            }
            metrics.add(
                SoilNutrientMetric(
                    name = "Soil pH (0–5 cm)",
                    formattedValue = String.format(Locale.US, "%.1f", effectivePh),
                    statusLabel = phStatus,
                    scorePercent = phScore,
                    sourceLabel = if (labPh != null) "Lab override" else "SoilGrids 250m"
                )
            )
        }

        val effectiveSoc = labOm?.times(5.8) ?: g?.soc?.div(10.0)
        if (effectiveSoc != null) {
            val socScore = clamp100((effectiveSoc - 5.0) * 4.0).roundToInt()
            val socStatus = when {
                effectiveSoc < 12.0 -> "Low"
                effectiveSoc < 25.0 -> "Moderate"
                else -> "Rich"
            }
            metrics.add(
                SoilNutrientMetric(
                    name = "Organic carbon (SOC)",
                    formattedValue = String.format(Locale.US, "%.1f g/kg", effectiveSoc),
                    statusLabel = socStatus,
                    scorePercent = socScore,
                    sourceLabel = if (labOm != null) "Lab OM override" else "SoilGrids 250m"
                )
            )
        }

        g?.nitrogen?.let { nRaw ->
            val nGKg = nRaw / 100.0
            val nScore = clamp100((nGKg / 2.5) * 100.0).roundToInt()
            val nStatus = when {
                nGKg < 1.0 -> "Low"
                nGKg < 2.0 -> "Moderate"
                else -> "Optimal"
            }
            metrics.add(
                SoilNutrientMetric(
                    name = "Total Nitrogen (N)",
                    formattedValue = String.format(Locale.US, "%.2f g/kg", nGKg),
                    statusLabel = nStatus,
                    scorePercent = nScore,
                    sourceLabel = "SoilGrids 250m"
                )
            )
        }

        g?.cec?.let { cecRaw ->
            val cecCmol = cecRaw / 10.0
            val cecScore = clamp100((cecCmol / 25.0) * 100.0).roundToInt()
            val cecStatus = when {
                cecCmol < 10.0 -> "Low retention"
                cecCmol < 20.0 -> "Moderate"
                else -> "High retention"
            }
            metrics.add(
                SoilNutrientMetric(
                    name = "Nutrient capacity (CEC)",
                    formattedValue = String.format(Locale.US, "%.1f cmol/kg", cecCmol),
                    statusLabel = cecStatus,
                    scorePercent = cecScore,
                    sourceLabel = "SoilGrids 250m"
                )
            )
        }

        val clayPct = g?.clay?.div(10.0)?.roundToInt()
        val sandPct = g?.sand?.div(10.0)?.roundToInt()
        val textureSummary = when {
            clayPct != null && sandPct != null -> "Clay $clayPct% · Sand $sandPct%"
            clayPct != null -> "Clay $clayPct%"
            sandPct != null -> "Sand $sandPct%"
            else -> null
        }

        return SoilNutrientProfile(
            metrics = metrics,
            overallFertilityScore = soilHealth(data, settings),
            textureSummary = textureSummary
        )
    }

    fun computeAdvantage(
        days: List<DaySummary>,
        data: CachedFarmData?,
        settings: FarmSettings
    ): AdvantageResult? {
        if (days.size <= 3) return null
        val forecast = days.drop(3)
        val wYield = settings.priorities.yield / 100.0
        val wWater = settings.priorities.water / 100.0
        val wCost = settings.priorities.cost / 100.0
        val wRisk = settings.priorities.risk / 100.0

        val bal = forecast.sumOf { it.rainMm - it.et0Mm }
        val sh = soilHealth(data, settings)
        val maxBlight = forecast.maxOfOrNull { it.blightHours } ?: 0
        val hotDays = forecast.count { it.tempMax > 32.0 }
        val pestCount = data?.insects?.size ?: 0

        val raw = listOf(
            Triple("Soil", sh?.toDouble() ?: 60.0, 0.2 + 0.15 * wYield),
            Triple("Water balance", clamp100(60.0 + bal * 2.0), 0.2 + 0.2 * wWater),
            Triple("Heat stress", clamp100(100.0 - hotDays * 20.0), 0.15),
            Triple("Disease pressure", clamp100(100.0 - maxBlight * 9.0), 0.2 + 0.15 * wRisk),
            Triple("Pest sightings", clamp100(100.0 - pestCount.toDouble()), 0.1 + 0.05 * wCost)
        )

        val totalWeight = raw.sumOf { it.third }
        val weightedTotal = (raw.sumOf { it.second * it.third } / totalWeight).roundToInt()

        return AdvantageResult(
            totalScore = weightedTotal,
            factors = raw.map {
                AdvantageFactor(
                    label = it.first,
                    score = it.second.roundToInt(),
                    weightPercent = (it.third / totalWeight * 100.0).roundToInt()
                )
            }
        )
    }

    fun computeBestDays(days: List<DaySummary>, settings: FarmSettings): List<BestDayRecommendation> {
        if (days.size <= 3) return emptyList()
        val f = days.drop(3)
        val actions = listOf(
            "Plant" to { sc: DayScores -> sc.plant },
            "Spray" to { sc: DayScores -> sc.spray },
            "Irrigate" to { sc: DayScores -> sc.irrigate },
            "Harvest" to { sc: DayScores -> sc.harvest }
        )
        val dayScores = f.mapIndexed { idx, day ->
            scoreDay(day, f.getOrElse(idx + 1) { day }, settings)
        }
        return actions.map { (name, selector) ->
            val values = dayScores.map(selector)
            var bestIdx = 0
            var bestVal = Double.NEGATIVE_INFINITY
            values.forEachIndexed { idx, value ->
                if (value > bestVal) {
                    bestVal = value
                    bestIdx = idx
                }
            }
            BestDayRecommendation(
                actionLabel = name,
                bestDayLabel = if (bestIdx == 0) "Today" else formatDayLabel(f[bestIdx].date),
                bestScore = bestVal.roundToInt(),
                todayScore = values.firstOrNull()?.roundToInt() ?: 0
            )
        }
    }

    fun computeWeatherAlerts(
        days: List<DaySummary>,
        weather: WeatherData?,
        realtimeSoil: RealtimeSoilMoistureSnapshot?
    ): List<WeatherAlert> {
        if (days.size <= 3) return emptyList()
        val f = days.drop(3)
        val alerts = mutableListOf<WeatherAlert>()

        // 1. Active storm / thunderstorm / hail from WMO weather codes
        val currentCode = weather?.current?.weatherCode
        val stormDay = f.firstOrNull { it.weatherCode >= 95 || it.weatherCode == 65 || it.weatherCode == 82 }
        if ((currentCode != null && currentCode >= 95) || stormDay != null) {
            val whenLabel = if (currentCode != null && currentCode >= 95) "Right now" else formatDayLabel(stormDay!!.date)
            alerts.add(
                WeatherAlert(
                    id = "storm_code",
                    title = "Severe storm & downpour risk",
                    message = "Thunderstorms or intense rain signalled. Pause fieldwork, secure equipment, and clear drainage channels.",
                    severity = AlertSeverity.HIGH,
                    category = WeatherAlertCategory.WIND_STORM,
                    timeframe = whenLabel
                )
            )
        }

        // 2. Heavy rain / runoff alert
        val r3 = f.take(3).sumOf { it.rainMm }
        if (r3 > 40.0) {
            alerts.add(
                WeatherAlert(
                    id = "heavy_rain",
                    title = if (r3 > 60.0) "Flood & runoff warning" else "Heavy rain ahead",
                    message = "Heavy rain (${r3.roundToInt()} mm in 3 days): hold top-dress fertilizer to avoid nutrient runoff.",
                    severity = if (r3 > 60.0) AlertSeverity.HIGH else AlertSeverity.MODERATE,
                    category = WeatherAlertCategory.RAIN_FLOOD,
                    timeframe = "Next 3 days"
                )
            )
        }

        // 3. High wind / spray drift alert
        val peakWindDay = f.maxByOrNull { max(it.maxDayWindKmh, it.maxWindGustKmh) }
        val peakGust = peakWindDay?.maxWindGustKmh ?: 0.0
        val peakWind = peakWindDay?.maxDayWindKmh ?: 0.0
        if (peakGust >= 45.0 || peakWind >= 25.0) {
            val isHigh = peakGust >= 55.0 || peakWind >= 35.0
            alerts.add(
                WeatherAlert(
                    id = "high_wind",
                    title = if (isHigh) "Damaging wind gusts" else "High wind spray advisory",
                    message = "Wind up to ${peakWind.roundToInt()} km/h" +
                        (if (peakGust > peakWind) " (gusts ${peakGust.roundToInt()} km/h)" else "") +
                        ": avoid foliar spraying and stake tall crops.",
                    severity = if (isHigh) AlertSeverity.HIGH else AlertSeverity.MODERATE,
                    category = WeatherAlertCategory.WIND_STORM,
                    timeframe = formatDayLabel(peakWindDay!!.date)
                )
            )
        }

        // 4. Extreme heat alert
        val maxTempDay = f.maxByOrNull { it.tempMax }
        if (maxTempDay != null && maxTempDay.tempMax > 32.0) {
            val isExtreme = maxTempDay.tempMax > 35.0
            alerts.add(
                WeatherAlert(
                    id = "heat_stress",
                    title = if (isExtreme) "Extreme heatwave alert" else "Heat above 32°C expected",
                    message = "Peak ${maxTempDay.tempMax.roundToInt()}°C forecast: irrigate early morning and avoid transplanting.",
                    severity = if (isExtreme) AlertSeverity.HIGH else AlertSeverity.MODERATE,
                    category = WeatherAlertCategory.HEAT,
                    timeframe = formatDayLabel(maxTempDay.date)
                )
            )
        }

        // 5. Cold / frost alert
        val minTempDay = f.minByOrNull { it.tempMin }
        if (minTempDay != null && minTempDay.tempMin <= 6.0) {
            val isFrost = minTempDay.tempMin <= 2.0
            alerts.add(
                WeatherAlert(
                    id = "cold_frost",
                    title = if (isFrost) "Frost damage warning" else "Cold night advisory",
                    message = "Low of ${minTempDay.tempMin.roundToInt()}°C expected: protect tender seedlings and warm-season crops.",
                    severity = if (isFrost) AlertSeverity.HIGH else AlertSeverity.MODERATE,
                    category = WeatherAlertCategory.COLD_FROST,
                    timeframe = formatDayLabel(minTempDay.date)
                )
            )
        }

        // 6. Long humid spells / blight alert
        val maxBlightDay = f.maxByOrNull { it.blightHours }
        if (maxBlightDay != null && maxBlightDay.blightHours >= 11) {
            alerts.add(
                WeatherAlert(
                    id = "humid_blight",
                    title = "High blight & fungal pressure",
                    message = "Up to ${maxBlightDay.blightHours} h of 90%+ humidity (10–25°C): scout tomatoes and potatoes for blight.",
                    severity = AlertSeverity.MODERATE,
                    category = WeatherAlertCategory.HUMID_BLIGHT,
                    timeframe = formatDayLabel(maxBlightDay.date)
                )
            )
        }

        // 7. Dry week / low soil moisture alert
        val weekBalance = f.sumOf { it.rainMm - it.et0Mm }
        val rootMoisturePct = realtimeSoil?.rootZoneMoisturePercent
        if (weekBalance < -15.0 || (rootMoisturePct != null && rootMoisturePct < 14)) {
            alerts.add(
                WeatherAlert(
                    id = "dry_deficit",
                    title = "Dry week & water deficit",
                    message = "Evapotranspiration exceeds rain by ${abs(weekBalance).roundToInt()} mm" +
                        (if (rootMoisturePct != null) " (root-zone moisture $rootMoisturePct%)" else "") +
                        ": plan supplemental irrigation and mulching.",
                    severity = AlertSeverity.MODERATE,
                    category = WeatherAlertCategory.DROUGHT,
                    timeframe = "Next 7 days"
                )
            )
        }

        // 8. High UV exposure advisory
        val peakUvDay = f.maxByOrNull { it.uvIndexMax }
        if (peakUvDay != null && peakUvDay.uvIndexMax >= 8.0) {
            alerts.add(
                WeatherAlert(
                    id = "high_uv",
                    title = "Very high UV index (${peakUvDay.uvIndexMax.roundToInt()})",
                    message = "Schedule heavy fieldwork before 10:00 or after 16:00 and watch exposed fruit for sunscald.",
                    severity = AlertSeverity.ADVISORY,
                    category = WeatherAlertCategory.UV_EXPOSURE,
                    timeframe = formatDayLabel(peakUvDay.date)
                )
            )
        }

        return alerts.sortedBy { it.severity.ordinal }
    }

    fun computeSprayWindows(days: List<DaySummary>, settings: FarmSettings): List<SprayWindowItem> {
        if (days.size <= 3) return emptyList()
        return days.drop(3).map { day ->
            val s = scoreDay(day, day, settings).spray.roundToInt()
            val rating = when {
                s > 66 -> "Good"
                s > 40 -> "Fair"
                else -> "Poor"
            }
            SprayWindowItem(
                dayLabel = formatDayLabel(day.date),
                ratingLabel = rating,
                score = s,
                windKmh = day.maxDayWindKmh.roundToInt()
            )
        }
    }

    fun computeInsectCounts(data: CachedFarmData?): List<InsectCount> {
        val list = data?.insects ?: return emptyList()
        val counts = LinkedHashMap<String, Int>()
        list.forEach { sighting ->
            val key = sighting.commonName?.takeIf { it.isNotBlank() }
                ?: sighting.scientificName?.takeIf { it.isNotBlank() }
                ?: "Unknown"
            counts[key] = (counts[key] ?: 0) + 1
        }
        return counts.entries
            .sortedByDescending { it.value }
            .take(12)
            .map { InsectCount(it.key, it.value) }
    }

    fun simulateFuture(
        days: List<DaySummary>,
        rainChangePct: Int,
        irrigationMm: Int,
        fertilizer: FertilizerOption
    ): FutureSimulationResult? {
        if (days.size <= 3) return null
        val f = days.drop(3)
        var sm = f.first().soilMoisture3to9 * 100.0
        var stressDays = 0
        var waterUse = 0.0
        var rain = 0.0

        f.forEach { day ->
            val rainAdj = day.rainMm * (1.0 + rainChangePct / 100.0)
            val incoming = rainAdj + irrigationMm / 7.0
            val use = day.et0Mm * 1.05
            waterUse += use
            rain += rainAdj
            sm = max(5.0, min(45.0, sm + (incoming - use) * 0.6))
            if (sm < 18.0) stressDays++
        }

        val fertYieldBonus = when (fertilizer) {
            FertilizerOption.COMPOST -> 5
            FertilizerOption.SYNTHETIC -> 3
            FertilizerOption.CURRENT -> 0
        }
        val fertCostBonus = when (fertilizer) {
            FertilizerOption.SYNTHETIC -> 25
            FertilizerOption.COMPOST -> 12
            FertilizerOption.CURRENT -> 0
        }
        val yieldIndex = (100 - stressDays * 7 + fertYieldBonus)
        val costIndex = (100 + fertCostBonus + irrigationMm * 0.3).roundToInt()

        return FutureSimulationResult(
            soilMoistureDay7Percent = sm.roundToInt(),
            waterStressDays = stressDays,
            cropWaterUseMm = waterUse.roundToInt(),
            rainPlusIrrigationMm = (rain + irrigationMm).roundToInt(),
            yieldIndex = yieldIndex,
            costIndex = costIndex
        )
    }

    private fun moistureStatus(fraction: Double): String {
        val pct = (fraction * 100.0).roundToInt()
        return when {
            pct < 15 -> "Dry"
            pct <= 32 -> "Optimal"
            pct <= 42 -> "Moist"
            else -> "Saturated"
        }
    }

    private fun resolveCurrentHourIndex(weather: WeatherData): Int {
        val times = weather.hourly.time
        val curTime = weather.current?.time
        if (times.isNotEmpty() && !curTime.isNullOrBlank()) {
            val hourPrefix = curTime.take(13) // YYYY-MM-DDTHH
            val found = times.indexOfFirst { it.startsWith(hourPrefix) }
            if (found >= 0) return found
        }
        val fallback = 3 * 24 + 12
        return if (weather.hourly.soilMoisture3to9cm.size > fallback) fallback else 0
    }

    fun extractRealtimeSoilMoisture(weather: WeatherData?): RealtimeSoilMoistureSnapshot? {
        val h = weather?.hourly ?: return null
        if (h.soilMoisture0to1cm.isEmpty() && h.soilMoisture3to9cm.isEmpty()) return null
        val idx = resolveCurrentHourIndex(weather)
        val m0 = h.soilMoisture0to1cm.getOrNull(idx) ?: 0.0
        val m3 = h.soilMoisture3to9cm.getOrNull(idx) ?: 0.0
        val m9 = h.soilMoisture9to27cm.getOrNull(idx) ?: 0.0
        val m27 = h.soilMoisture27to81cm.getOrNull(idx) ?: 0.0
        val temp6 = h.soilTemperature6cm.getOrNull(idx) ?: 0.0

        val layers = listOf(
            SoilLayerMoisture("0–1 cm", m0, moistureStatus(m0)),
            SoilLayerMoisture("3–9 cm", m3, moistureStatus(m3)),
            SoilLayerMoisture("9–27 cm", m9, moistureStatus(m9)),
            SoilLayerMoisture("27–81 cm", m27, moistureStatus(m27))
        )
        val rootFraction = (m3 + m9) / 2.0
        val rootPct = (rootFraction * 100.0).roundToInt()
        val obsTime = weather.hourly.time.getOrNull(idx)?.replace('T', ' ')
            ?: weather.current?.time?.replace('T', ' ')
            ?: "Modelled current hour"

        return RealtimeSoilMoistureSnapshot(
            observationTime = obsTime,
            soilTemp6cm = temp6,
            rootZoneMoisturePercent = rootPct,
            rootZoneStatus = moistureStatus(rootFraction),
            layers = layers
        )
    }

    fun extractTwinMoistures(weather: WeatherData?): List<SoilLayerMoisture> {
        return extractRealtimeSoilMoisture(weather)?.layers ?: emptyList()
    }

    fun cropRootDepthLevel(cropName: String?): Int {
        return when (cropName) {
            "Maize" -> 3
            "Beans" -> 2
            "Tomatoes" -> 3
            "Potatoes" -> 2
            "Rice" -> 1
            "Bananas" -> 3
            "Coffee" -> 4
            "Tea" -> 4
            else -> 3
        }
    }

    private fun cropCycleDays(cropName: String?): Int = when (cropName) {
        "Beans" -> 85
        "Tomatoes" -> 95
        "Potatoes" -> 105
        "Maize" -> 115
        "Rice" -> 125
        "Tea" -> 180
        "Coffee" -> 240
        "Bananas" -> 270
        else -> 110
    }

    fun computeSevenDayTrends(
        days: List<DaySummary>,
        data: CachedFarmData?,
        settings: FarmSettings,
        rainChangePct: Int = 0,
        irrigationMmPerWeek: Int = 0,
        fertilizerOption: FertilizerOption = FertilizerOption.CURRENT
    ): List<TrendDayPoint> {
        if (days.size <= 3) return emptyList()
        val forecast = days.drop(3).take(7)
        val baselineFertility = (soilHealth(data, settings) ?: 60).toDouble()
        val primaryCrop = settings.crops.firstOrNull()

        // Starting crop growth %: use plantedDate days elapsed if valid, else 42% mid-vegetative baseline
        val initialGrowth: Double = run {
            val dateStr = primaryCrop?.plantedDate?.trim().orEmpty()
            if (dateStr.isNotEmpty()) {
                try {
                    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val planted = parser.parse(dateStr)
                    val firstForecast = parser.parse(forecast.first().date)
                    if (planted != null && firstForecast != null) {
                        val elapsedDays = ((firstForecast.time - planted.time) / 86_400_000L).toDouble()
                        clamp100((elapsedDays / cropCycleDays(primaryCrop?.crop)) * 100.0)
                    } else 42.0
                } catch (_: Exception) {
                    42.0
                }
            } else {
                42.0
            }
        }

        val fertBoostPerDay = when (fertilizerOption) {
            FertilizerOption.COMPOST -> 1.8
            FertilizerOption.SYNTHETIC -> 2.4
            FertilizerOption.CURRENT -> 0.0
        }

        var nutrientScore = baselineFertility
        var moisturePct = forecast.first().soilMoisture3to9 * 100.0
        var growthProgress = initialGrowth

        return forecast.mapIndexed { idx, day ->
            val rainAdj = day.rainMm * (1.0 + rainChangePct / 100.0)
            val incoming = rainAdj + irrigationMmPerWeek / 7.0
            val use = day.et0Mm * 1.05
            moisturePct = max(5.0, min(45.0, moisturePct + (incoming - use) * 0.6))

            // Soil nutrient availability dynamics: moisture uptake, mineralization, and rain leaching
            val moistureFactor = when {
                moisturePct < 14.0 -> -1.6 // dry immobilization
                moisturePct in 18.0..33.0 -> 0.8 // optimal uptake/mineralization
                else -> -0.4
            }
            val leachingPenalty = if (rainAdj > 20.0) -(rainAdj - 20.0) * 0.25 else 0.0
            val tempFactor = if (day.soilTemp6cm in 16.0..28.0) 0.5 else -0.3
            nutrientScore = clamp100(nutrientScore + moistureFactor + leachingPenalty + tempFactor + fertBoostPerDay)

            // Crop growth progress dynamics: thermal time (GDD), water adequacy, nutrient support, stress
            val tMean = (day.tempMax + day.tempMin) / 2.0
            val gddFactor = max(0.0, (tMean - 10.0) / 14.0).coerceAtMost(1.4)
            val waterFactor = when {
                moisturePct < 14.0 -> 0.35
                moisturePct <= 35.0 -> 1.0
                else -> 0.75
            }
            val heatStress = if (day.tempMax > 33.0) 0.6 else 1.0
            val nutrientFactor = 0.6 + 0.4 * (nutrientScore / 100.0)
            val dailyGrowthGain = 1.6 * gddFactor * waterFactor * heatStress * nutrientFactor +
                (if (fertilizerOption != FertilizerOption.CURRENT) 0.35 else 0.0)
            growthProgress = clamp100(growthProgress + dailyGrowthGain)

            val note = when {
                rainAdj > 20.0 -> "Leaching risk"
                moisturePct < 15.0 -> "Water deficit"
                day.tempMax > 32.0 -> "Heat stress"
                day.blightHours >= 11 -> "High humidity"
                else -> "Steady growth"
            }

            TrendDayPoint(
                dayLabel = if (idx == 0) "Today" else formatDayLabel(day.date),
                soilNutrientScore = nutrientScore.roundToInt(),
                cropGrowthProgress = growthProgress.roundToInt(),
                moisturePercent = moisturePct.roundToInt(),
                summaryNote = note
            )
        }
    }

    fun computeBiodiversitySummary(logs: List<BiodiversityLogEntry>): BiodiversitySummary {
        if (logs.isEmpty()) {
            return BiodiversitySummary(
                totalIndividuals = 0,
                uniqueSpeciesCount = 0,
                pollinatorCount = 0,
                birdSightingsCount = 0,
                birdSpeciesCount = 0,
                beneficialCount = 0,
                biodiversityIndexScore = 0
            )
        }
        val total = logs.sumOf { it.count }
        val uniqueSpecies = logs.map { it.speciesName.trim().lowercase(Locale.US) }.distinct().size
        val pollinators = logs.filter { it.category == BiodiversityCategory.POLLINATOR }.sumOf { it.count }
        val birdLogs = logs.filter { it.category == BiodiversityCategory.BIRD }
        val birdSightings = birdLogs.sumOf { it.count }
        val birdSpecies = birdLogs.map { it.speciesName.trim().lowercase(Locale.US) }.distinct().size
        val beneficials = logs.filter {
            it.category == BiodiversityCategory.POLLINATOR ||
                it.category == BiodiversityCategory.BENEFICIAL_INSECT ||
                it.category == BiodiversityCategory.BIRD ||
                it.category == BiodiversityCategory.SOIL_FAUNA
        }.sumOf { it.count }
        val pests = logs.filter { it.category == BiodiversityCategory.PEST }.sumOf { it.count }

        val richnessScore = min(45.0, uniqueSpecies * 7.5)
        val pollinatorScore = min(25.0, pollinators * 2.5)
        val birdScore = min(20.0, birdSpecies * 6.5)
        val balanceBonus = if (beneficials >= pests) 10.0 else 3.0
        val index = clamp100(richnessScore + pollinatorScore + birdScore + balanceBonus).roundToInt()

        return BiodiversitySummary(
            totalIndividuals = total,
            uniqueSpeciesCount = uniqueSpecies,
            pollinatorCount = pollinators,
            birdSightingsCount = birdSightings,
            birdSpeciesCount = birdSpecies,
            beneficialCount = beneficials,
            biodiversityIndexScore = index
        )
    }

    fun buildSystemPrompt(
        settings: FarmSettings,
        data: CachedFarmData?,
        days: List<DaySummary>,
        advantage: AdvantageResult?,
        biodiversityLogs: List<BiodiversityLogEntry> = emptyList()
    ): String {
        val cropsDesc = if (settings.crops.isEmpty()) {
            "none"
        } else {
            settings.crops.joinToString("; ") { "${it.crop} planted ${it.plantedDate}" }
        }
        val sb = StringBuilder()
        sb.append(
            "You are Farm Brain, an agricultural scientist (plant pathology, soil science, entomology, microbiology, agronomy) advising a farmer. Reply in ${settings.aiLanguage}. Be concise and practical.\n"
        )
        sb.append(
            "Rules: never invent measurements; separate observed, inferred and simulated; give confidence and alternative explanations; propose verification tests; IPM first, then biological options (beneficial microbes, biocontrol) with the mechanism and safety notes; do not name microbial species as present in soil without lab data; suggest an extension officer for high-impact decisions.\n"
        )
        sb.append(
            "Context: farm ${settings.name.ifBlank { "unnamed" }} at ${settings.lat},${settings.lon}. Crops: $cropsDesc."
        )

        if (data?.weather != null && days.size > 3) {
            val f = days.drop(3).take(5)
            val forecastSummary = f.joinToString("; ") {
                "${it.date} ${it.tempMin}-${it.tempMax}C rain ${it.rainMm}mm humid-hours ${it.blightHours}"
            }
            val smPercent = (days[3].soilMoisture3to9 * 100.0).roundToInt()
            val sgJson = JSONObject().apply {
                data.soilGrids?.let { sg ->
                    sg.phh2o?.let { put("phh2o", it) }
                    sg.soc?.let { put("soc", it) }
                    sg.clay?.let { put("clay", it) }
                    sg.nitrogen?.let { put("nitrogen_cg_kg", it) }
                    sg.cec?.let { put("cec_mmol_kg", it) }
                }
            }
            val labJson = JSONObject().apply {
                settings.lab.ph?.let { put("ph", it) }
                settings.lab.organicMatterPercent?.let { put("om", it) }
            }
            sb.append(
                "\nForecast: $forecastSummary. Soil moisture 3-9cm $smPercent% (modelled). Soil: $sgJson lab: $labJson. Farm advantage ${advantage?.totalScore ?: 0}/100."
            )
        }
        if (biodiversityLogs.isNotEmpty()) {
            val bioSummary = computeBiodiversitySummary(biodiversityLogs)
            val recent = biodiversityLogs.take(5).joinToString("; ") {
                "${it.speciesName} (${it.category.label}) x${it.count}"
            }
            sb.append(
                "\nFarmer biodiversity logs (observed): ${bioSummary.uniqueSpeciesCount} species, ${bioSummary.pollinatorCount} pollinators, ${bioSummary.birdSightingsCount} birds. Recent: $recent."
            )
        }
        return sb.toString()
    }
}
