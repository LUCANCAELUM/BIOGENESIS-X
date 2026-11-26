package com.example.data

import com.example.model.CurrentWeather
import com.example.model.InsectSighting
import com.example.model.SoilGridsData
import com.example.model.WeatherDaily
import com.example.model.WeatherData
import com.example.model.WeatherHourly
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Dedicated Ktor-powered data module for fetching real-time weather, multi-depth soil moisture,
 * ISRIC SoilGrids nutrient & texture profiles, and nearby insect biodiversity sightings.
 */
class SoilAndWeatherDataModule(private val httpClient: HttpClient) {

    suspend fun fetchRealtimeWeatherAndSoilMoisture(lat: Double, lon: Double): WeatherData? =
        withContext(Dispatchers.IO) {
            try {
                withTimeout(15_000L) {
                    val url = "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m,wind_gusts_10m,weather_code" +
                        "&hourly=temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m,wind_gusts_10m,weather_code,soil_temperature_6cm,soil_moisture_0_to_1cm,soil_moisture_3_to_9cm,soil_moisture_9_to_27cm,soil_moisture_27_to_81cm" +
                        "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,et0_fao_evapotranspiration,wind_speed_10m_max,wind_gusts_10m_max,uv_index_max,weather_code" +
                        "&past_days=3&forecast_days=7&timezone=auto&wind_speed_unit=kmh"
                    val response = httpClient.get(url)
                    if (!response.status.isSuccess()) return@withTimeout null
                    parseWeatherJson(JSONObject(response.bodyAsText()))
                }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun fetchSoilNutrientsAndProperties(lat: Double, lon: Double): SoilGridsData? =
        withContext(Dispatchers.IO) {
            try {
                withTimeout(25_000L) {
                    val url = "https://rest.isric.org/soilgrids/v2.0/properties/query" +
                        "?lon=$lon&lat=$lat" +
                        "&property=phh2o&property=soc&property=clay&property=sand&property=nitrogen&property=cec" +
                        "&depth=0-5cm&value=mean"
                    val response = httpClient.get(url)
                    if (!response.status.isSuccess()) return@withTimeout null
                    val json = JSONObject(response.bodyAsText())
                    val layers = json.getJSONObject("properties").getJSONArray("layers")
                    var ph: Double? = null
                    var soc: Double? = null
                    var clay: Double? = null
                    var sand: Double? = null
                    var nitrogen: Double? = null
                    var cec: Double? = null
                    for (i in 0 until layers.length()) {
                        val layer = layers.getJSONObject(i)
                        val name = layer.optString("name")
                        val meanVal = layer.optJSONArray("depths")
                            ?.optJSONObject(0)
                            ?.optJSONObject("values")
                            ?.opt("mean")
                        val numVal = (meanVal as? Number)?.toDouble()
                        when (name) {
                            "phh2o" -> ph = numVal
                            "soc" -> soc = numVal
                            "clay" -> clay = numVal
                            "sand" -> sand = numVal
                            "nitrogen" -> nitrogen = numVal
                            "cec" -> cec = numVal
                        }
                    }
                    SoilGridsData(
                        phh2o = ph,
                        soc = soc,
                        clay = clay,
                        sand = sand,
                        nitrogen = nitrogen,
                        cec = cec
                    )
                }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun fetchNearbyInsects(lat: Double, lon: Double): List<InsectSighting>? =
        withContext(Dispatchers.IO) {
            try {
                withTimeout(15_000L) {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val d1 = sdf.format(Date(System.currentTimeMillis() - 30L * 86_400_000L))
                    val url = "https://api.inaturalist.org/v1/observations" +
                        "?lat=$lat&lng=$lon&radius=25&iconic_taxa=Insecta&per_page=60&d1=$d1&quality_grade=research"
                    val response = httpClient.get(url)
                    if (!response.status.isSuccess()) return@withTimeout null
                    val json = JSONObject(response.bodyAsText())
                    val results = json.optJSONArray("results") ?: return@withTimeout emptyList()
                    val out = ArrayList<InsectSighting>(results.length())
                    for (i in 0 until results.length()) {
                        val taxon = results.optJSONObject(i)?.optJSONObject("taxon")
                        out.add(
                            InsectSighting(
                                scientificName = taxon?.optString("name")?.takeIf { it.isNotBlank() },
                                commonName = taxon?.optString("preferred_common_name")?.takeIf { it.isNotBlank() }
                            )
                        )
                    }
                    out
                }
            } catch (_: Exception) {
                null
            }
        }

    fun parseWeatherJson(o: JSONObject): WeatherData {
        val cObj = o.optJSONObject("current")
        val h = o.getJSONObject("hourly")
        val d = o.getJSONObject("daily")
        val current = cObj?.let {
            CurrentWeather(
                time = it.optString("time", ""),
                temperatureC = it.optNullableDouble("temperature_2m"),
                relativeHumidityPercent = it.optNullableDouble("relative_humidity_2m"),
                precipitationMm = it.optNullableDouble("precipitation"),
                windSpeedKmh = it.optNullableDouble("wind_speed_10m"),
                windGustsKmh = it.optNullableDouble("wind_gusts_10m"),
                weatherCode = it.optNullableInt("weather_code")
            )
        }
        return WeatherData(
            current = current,
            hourly = WeatherHourly(
                time = h.optStringList("time"),
                temperature2m = h.optDoubleList("temperature_2m"),
                relativeHumidity2m = h.optDoubleList("relative_humidity_2m"),
                precipitation = h.optDoubleList("precipitation"),
                windSpeed10m = h.optDoubleList("wind_speed_10m"),
                windGusts10m = h.optDoubleList("wind_gusts_10m"),
                weatherCode = h.optIntList("weather_code"),
                soilTemperature6cm = h.optDoubleList("soil_temperature_6cm"),
                soilMoisture0to1cm = h.optDoubleList("soil_moisture_0_to_1cm"),
                soilMoisture3to9cm = h.optDoubleList("soil_moisture_3_to_9cm"),
                soilMoisture9to27cm = h.optDoubleList("soil_moisture_9_to_27cm"),
                soilMoisture27to81cm = h.optDoubleList("soil_moisture_27_to_81cm")
            ),
            daily = WeatherDaily(
                time = d.optStringList("time"),
                temperature2mMax = d.optDoubleList("temperature_2m_max"),
                temperature2mMin = d.optDoubleList("temperature_2m_min"),
                precipitationSum = d.optDoubleList("precipitation_sum"),
                et0Evapotranspiration = d.optDoubleList("et0_fao_evapotranspiration"),
                windSpeed10mMax = d.optDoubleList("wind_speed_10m_max"),
                windGusts10mMax = d.optDoubleList("wind_gusts_10m_max"),
                uvIndexMax = d.optDoubleList("uv_index_max"),
                weatherCode = d.optIntList("weather_code")
            )
        )
    }

    fun encodeWeatherJson(w: WeatherData): JSONObject = JSONObject().apply {
        w.current?.let { c ->
            put(
                "current",
                JSONObject().apply {
                    put("time", c.time)
                    c.temperatureC?.let { put("temperature_2m", it) }
                    c.relativeHumidityPercent?.let { put("relative_humidity_2m", it) }
                    c.precipitationMm?.let { put("precipitation", it) }
                    c.windSpeedKmh?.let { put("wind_speed_10m", it) }
                    c.windGustsKmh?.let { put("wind_gusts_10m", it) }
                    c.weatherCode?.let { put("weather_code", it) }
                }
            )
        }
        put(
            "hourly",
            JSONObject().apply {
                put("time", JSONArray(w.hourly.time))
                put("temperature_2m", JSONArray(w.hourly.temperature2m))
                put("relative_humidity_2m", JSONArray(w.hourly.relativeHumidity2m))
                put("precipitation", JSONArray(w.hourly.precipitation))
                put("wind_speed_10m", JSONArray(w.hourly.windSpeed10m))
                put("wind_gusts_10m", JSONArray(w.hourly.windGusts10m))
                put("weather_code", JSONArray(w.hourly.weatherCode))
                put("soil_temperature_6cm", JSONArray(w.hourly.soilTemperature6cm))
                put("soil_moisture_0_to_1cm", JSONArray(w.hourly.soilMoisture0to1cm))
                put("soil_moisture_3_to_9cm", JSONArray(w.hourly.soilMoisture3to9cm))
                put("soil_moisture_9_to_27cm", JSONArray(w.hourly.soilMoisture9to27cm))
                put("soil_moisture_27_to_81cm", JSONArray(w.hourly.soilMoisture27to81cm))
            }
        )
        put(
            "daily",
            JSONObject().apply {
                put("time", JSONArray(w.daily.time))
                put("temperature_2m_max", JSONArray(w.daily.temperature2mMax))
                put("temperature_2m_min", JSONArray(w.daily.temperature2mMin))
                put("precipitation_sum", JSONArray(w.daily.precipitationSum))
                put("et0_fao_evapotranspiration", JSONArray(w.daily.et0Evapotranspiration))
                put("wind_speed_10m_max", JSONArray(w.daily.windSpeed10mMax))
                put("wind_gusts_10m_max", JSONArray(w.daily.windGusts10mMax))
                put("uv_index_max", JSONArray(w.daily.uvIndexMax))
                put("weather_code", JSONArray(w.daily.weatherCode))
            }
        )
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? Number)?.toDouble()
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? Number)?.toInt()
    }

    private fun JSONObject.optDoubleList(key: String): List<Double?> {
        val arr = optJSONArray(key) ?: return emptyList()
        return List(arr.length()) { idx ->
            if (arr.isNull(idx)) null else (arr.opt(idx) as? Number)?.toDouble()
        }
    }

    private fun JSONObject.optIntList(key: String): List<Int?> {
        val arr = optJSONArray(key) ?: return emptyList()
        return List(arr.length()) { idx ->
            if (arr.isNull(idx)) null else (arr.opt(idx) as? Number)?.toInt()
        }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return List(arr.length()) { idx -> arr.optString(idx, "") }
    }
}
