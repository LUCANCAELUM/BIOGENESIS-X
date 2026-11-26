package com.example.model

enum class AppTab(val id: String, val label: String) {
    COMMAND("command", "Command"),
    FARM("farm", "Farm"),
    TWIN("twin", "Twin"),
    ROOTMIND("rootmind", "RootMind"),
    DOCTOR("doctor", "Doctor"),
    RADAR("radar", "Radar"),
    INSECTS("insects", "Insects"),
    BIODIVERSITY("biodiversity", "Biodiversity"),
    FUTURE("future", "FutureFarm"),
    BRAIN("brain", "Brain")
}

val SUPPORTED_CROPS = listOf(
    "Maize",
    "Beans",
    "Tomatoes",
    "Potatoes",
    "Rice",
    "Bananas",
    "Coffee",
    "Tea"
)

val AI_LANGUAGES = listOf("English", "Kiswahili")

val DOCTOR_TASKS = listOf(
    "Plant disease or nutrient problem",
    "Insect identification",
    "Roots or soil problem"
)

enum class FertilizerOption(val code: String, val label: String) {
    CURRENT("0", "Current"),
    COMPOST("c", "Compost plus mycorrhizae"),
    SYNTHETIC("n", "Synthetic NPK")
}

data class CropEntry(
    val crop: String,
    val plantedDate: String
)

data class PriorityWeights(
    val yield: Int = 70,
    val water: Int = 50,
    val cost: Int = 50,
    val risk: Int = 60
)

data class LabResults(
    val ph: Double? = null,
    val organicMatterPercent: Double? = null
)

data class FarmSettings(
    val lat: Double = -1.2921,
    val lon: Double = 36.8219,
    val name: String = "",
    val crops: List<CropEntry> = emptyList(),
    val apiKey: String = "",
    val modelName: String = "gemini-2.5-flash",
    val aiLanguage: String = "English",
    val priorities: PriorityWeights = PriorityWeights(),
    val lab: LabResults = LabResults()
)

data class CurrentWeather(
    val time: String = "",
    val temperatureC: Double? = null,
    val relativeHumidityPercent: Double? = null,
    val precipitationMm: Double? = null,
    val windSpeedKmh: Double? = null,
    val windGustsKmh: Double? = null,
    val weatherCode: Int? = null
)

data class WeatherHourly(
    val time: List<String> = emptyList(),
    val temperature2m: List<Double?> = emptyList(),
    val relativeHumidity2m: List<Double?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    val windSpeed10m: List<Double?> = emptyList(),
    val windGusts10m: List<Double?> = emptyList(),
    val weatherCode: List<Int?> = emptyList(),
    val soilTemperature6cm: List<Double?> = emptyList(),
    val soilMoisture0to1cm: List<Double?> = emptyList(),
    val soilMoisture3to9cm: List<Double?> = emptyList(),
    val soilMoisture9to27cm: List<Double?> = emptyList(),
    val soilMoisture27to81cm: List<Double?> = emptyList()
)

data class WeatherDaily(
    val time: List<String> = emptyList(),
    val temperature2mMax: List<Double?> = emptyList(),
    val temperature2mMin: List<Double?> = emptyList(),
    val precipitationSum: List<Double?> = emptyList(),
    val et0Evapotranspiration: List<Double?> = emptyList(),
    val windSpeed10mMax: List<Double?> = emptyList(),
    val windGusts10mMax: List<Double?> = emptyList(),
    val uvIndexMax: List<Double?> = emptyList(),
    val weatherCode: List<Int?> = emptyList()
)

data class WeatherData(
    val current: CurrentWeather? = null,
    val hourly: WeatherHourly,
    val daily: WeatherDaily
)

data class SoilGridsData(
    val phh2o: Double? = null,
    val soc: Double? = null,
    val clay: Double? = null,
    val sand: Double? = null,
    val nitrogen: Double? = null,
    val cec: Double? = null
)

data class InsectSighting(
    val scientificName: String?,
    val commonName: String?
)

data class CachedFarmData(
    val lat: Double,
    val lon: Double,
    val fetchedAtMillis: Long = 0L,
    val weather: WeatherData? = null,
    val soilGrids: SoilGridsData? = null,
    val insects: List<InsectSighting> = emptyList()
)

data class DaySummary(
    val date: String,
    val tempMax: Double,
    val tempMin: Double,
    val rainMm: Double,
    val et0Mm: Double,
    val avgRh: Double,
    val maxDayWindKmh: Double,
    val maxWindGustKmh: Double,
    val uvIndexMax: Double,
    val weatherCode: Int,
    val blightHours: Int,
    val soilMoisture3to9: Double,
    val soilTemp6cm: Double,
    val daytimeRainMm: Double
)

data class DayScores(
    val plant: Double,
    val spray: Double,
    val irrigate: Double,
    val harvest: Double
)

data class AdvantageFactor(
    val label: String,
    val score: Int,
    val weightPercent: Int
)

data class AdvantageResult(
    val totalScore: Int,
    val factors: List<AdvantageFactor>
)

data class BestDayRecommendation(
    val actionLabel: String,
    val bestDayLabel: String,
    val bestScore: Int,
    val todayScore: Int
)

data class SprayWindowItem(
    val dayLabel: String,
    val ratingLabel: String,
    val score: Int,
    val windKmh: Int
)

data class FutureSimulationResult(
    val soilMoistureDay7Percent: Int,
    val waterStressDays: Int,
    val cropWaterUseMm: Int,
    val rainPlusIrrigationMm: Int,
    val yieldIndex: Int,
    val costIndex: Int
)

data class InsectCount(
    val name: String,
    val count: Int
)

data class SoilLayerMoisture(
    val depthLabel: String,
    val moistureFraction: Double,
    val statusLabel: String = ""
)

data class RealtimeSoilMoistureSnapshot(
    val observationTime: String,
    val soilTemp6cm: Double,
    val rootZoneMoisturePercent: Int,
    val rootZoneStatus: String,
    val layers: List<SoilLayerMoisture>
)

data class SoilNutrientMetric(
    val name: String,
    val formattedValue: String,
    val statusLabel: String,
    val scorePercent: Int,
    val sourceLabel: String
)

data class SoilNutrientProfile(
    val metrics: List<SoilNutrientMetric>,
    val overallFertilityScore: Int?,
    val textureSummary: String?
)

enum class AlertSeverity(val label: String) {
    HIGH("High"),
    MODERATE("Moderate"),
    ADVISORY("Advisory")
}

enum class WeatherAlertCategory {
    RAIN_FLOOD,
    HEAT,
    COLD_FROST,
    WIND_STORM,
    HUMID_BLIGHT,
    DROUGHT,
    UV_EXPOSURE
}

data class WeatherAlert(
    val id: String,
    val title: String,
    val message: String,
    val severity: AlertSeverity,
    val category: WeatherAlertCategory,
    val timeframe: String
)

data class TrendDayPoint(
    val dayLabel: String,
    val soilNutrientScore: Int,
    val cropGrowthProgress: Int,
    val moisturePercent: Int,
    val summaryNote: String
)

enum class BiodiversityCategory(val label: String) {
    POLLINATOR("Pollinator"),
    BIRD("Bird"),
    BENEFICIAL_INSECT("Beneficial insect"),
    PEST("Pest"),
    AMPHIBIAN_REPTILE("Amphibian / reptile"),
    SOIL_FAUNA("Soil fauna")
}

data class BiodiversityLogEntry(
    val id: Long,
    val category: BiodiversityCategory,
    val speciesName: String,
    val count: Int,
    val notes: String,
    val cropZone: String,
    val timestampMillis: Long
)

data class BiodiversitySummary(
    val totalIndividuals: Int,
    val uniqueSpeciesCount: Int,
    val pollinatorCount: Int,
    val birdSightingsCount: Int,
    val birdSpeciesCount: Int,
    val beneficialCount: Int,
    val biodiversityIndexScore: Int
)

data class ChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String
)
