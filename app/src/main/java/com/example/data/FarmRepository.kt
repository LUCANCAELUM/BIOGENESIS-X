package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BiodiversityCategory
import com.example.model.BiodiversityLogEntry
import com.example.model.CachedFarmData
import com.example.model.CropEntry
import com.example.model.FarmSettings
import com.example.model.InsectSighting
import com.example.model.LabResults
import com.example.model.PriorityWeights
import com.example.model.SoilGridsData
import com.example.model.WeatherDaily
import com.example.model.WeatherData
import com.example.model.WeatherHourly
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.min
import kotlin.math.roundToInt

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "biogenesis_x_store")

data class GeminiPart(
    val text: String? = null,
    val inlineJpegBase64: String? = null
)

data class GeminiTurn(
    val role: String,
    val parts: List<GeminiPart>
)

class FarmRepository(private val context: Context) {

    private val keySettings = stringPreferencesKey("bgx2")
    private val keyCachedData = stringPreferencesKey("bgx2d")
    private val keyBiodiversityLogs = stringPreferencesKey("bgx2_biodiversity")

    private val httpClient = HttpClient(OkHttp)
    val dataModule = SoilAndWeatherDataModule(httpClient)

    suspend fun loadSettings(): FarmSettings {
        val raw = context.dataStore.data.first()[keySettings] ?: return FarmSettings()
        return try {
            decodeSettings(JSONObject(raw))
        } catch (_: Exception) {
            FarmSettings()
        }
    }

    suspend fun saveSettings(settings: FarmSettings) {
        val json = encodeSettings(settings).toString()
        context.dataStore.edit { prefs ->
            prefs[keySettings] = json
        }
    }

    suspend fun loadCachedData(): CachedFarmData? {
        val raw = context.dataStore.data.first()[keyCachedData] ?: return null
        return try {
            decodeCachedData(JSONObject(raw))
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveCachedData(data: CachedFarmData) {
        val json = encodeCachedData(data).toString()
        context.dataStore.edit { prefs ->
            prefs[keyCachedData] = json
        }
    }

    suspend fun loadBiodiversityLogs(): List<BiodiversityLogEntry> {
        val raw = context.dataStore.data.first()[keyBiodiversityLogs] ?: return emptyList()
        return try {
            decodeBiodiversityLogs(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveBiodiversityLogs(logs: List<BiodiversityLogEntry>) {
        val json = encodeBiodiversityLogs(logs).toString()
        context.dataStore.edit { prefs ->
            prefs[keyBiodiversityLogs] = json
        }
    }

    suspend fun fetchLiveWeather(lat: Double, lon: Double): WeatherData? =
        dataModule.fetchRealtimeWeatherAndSoilMoisture(lat, lon)

    suspend fun fetchSoilGrids(lat: Double, lon: Double): SoilGridsData? =
        dataModule.fetchSoilNutrientsAndProperties(lat, lon)

    suspend fun fetchInsects(lat: Double, lon: Double): List<InsectSighting>? =
        dataModule.fetchNearbyInsects(lat, lon)

    suspend fun generateGeminiContent(
        apiKey: String,
        modelName: String,
        systemInstruction: String,
        contents: List<GeminiTurn>
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw IllegalStateException("Add your free Gemini key in Farm to use AI.")
        }
        val cleanModel = modelName.trim().ifEmpty { "gemini-2.5-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/" +
            "${URLEncoder.encode(cleanModel, "UTF-8")}:generateContent?key=${URLEncoder.encode(apiKey.trim(), "UTF-8")}"

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
            val contentsArray = JSONArray()
            contents.forEach { turn ->
                val partsArray = JSONArray()
                turn.parts.forEach { part ->
                    val partObj = JSONObject()
                    if (part.text != null) {
                        partObj.put("text", part.text)
                    }
                    if (part.inlineJpegBase64 != null) {
                        partObj.put(
                            "inlineData",
                            JSONObject()
                                .put("mimeType", "image/jpeg")
                                .put("data", part.inlineJpegBase64)
                        )
                    }
                    partsArray.put(partObj)
                }
                contentsArray.put(
                    JSONObject()
                        .put("role", turn.role)
                        .put("parts", partsArray)
                )
            }
            put("contents", contentsArray)
        }

        withTimeout(60_000L) {
            val response = httpClient.post(url) {
                contentType(ContentType.Application.Json)
                setBody(payload.toString())
            }
            val bodyText = response.bodyAsText()
            val json = JSONObject(bodyText)
            if (!response.status.isSuccess()) {
                val errMsg = json.optJSONObject("error")?.optString("message")
                throw IllegalStateException(errMsg?.takeIf { it.isNotBlank() } ?: "AI request failed")
            }
            val parts = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: throw IllegalStateException("Empty AI response")

            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val text = parts.optJSONObject(i)?.optString("text")
                if (!text.isNullOrEmpty()) sb.append(text)
            }
            sb.toString()
        }
    }

    suspend fun shrinkImageToBase64(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 2048) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return@withContext null

            val scale = min(1.0f, 1024f / maxOf(original.width, original.height).toFloat())
            val targetW = maxOf(1, (original.width * scale).roundToInt())
            val targetH = maxOf(1, (original.height * scale).roundToInt())
            val scaled = if (scale < 1.0f) {
                Bitmap.createScaledBitmap(original, targetW, targetH, true).also {
                    if (it != original) original.recycle()
                }
            } else {
                original
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            scaled.recycle()
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeSettings(s: FarmSettings): JSONObject = JSONObject().apply {
        put("lat", s.lat)
        put("lon", s.lon)
        put("name", s.name)
        put("k", s.apiKey)
        put("m", s.modelName)
        put("L", s.aiLanguage)
        put(
            "crops",
            JSONArray().apply {
                s.crops.forEach { c ->
                    put(JSONObject().put("c", c.crop).put("d", c.plantedDate))
                }
            }
        )
        put(
            "p",
            JSONObject()
                .put("yield", s.priorities.yield)
                .put("water", s.priorities.water)
                .put("cost", s.priorities.cost)
                .put("risk", s.priorities.risk)
        )
        put(
            "lab",
            JSONObject().apply {
                s.lab.ph?.let { put("ph", it) }
                s.lab.organicMatterPercent?.let { put("om", it) }
            }
        )
    }

    private fun decodeSettings(o: JSONObject): FarmSettings {
        val cropsArr = o.optJSONArray("crops")
        val crops = mutableListOf<CropEntry>()
        if (cropsArr != null) {
            for (i in 0 until cropsArr.length()) {
                val item = cropsArr.optJSONObject(i) ?: continue
                crops.add(CropEntry(item.optString("c", "Maize"), item.optString("d", "")))
            }
        }
        val pObj = o.optJSONObject("p")
        val labObj = o.optJSONObject("lab")
        return FarmSettings(
            lat = o.optDouble("lat", -1.2921),
            lon = o.optDouble("lon", 36.8219),
            name = o.optString("name", ""),
            crops = crops,
            apiKey = o.optString("k", ""),
            modelName = o.optString("m", "gemini-2.5-flash").ifBlank { "gemini-2.5-flash" },
            aiLanguage = o.optString("L", "English").ifBlank { "English" },
            priorities = PriorityWeights(
                yield = pObj?.optInt("yield", 70) ?: 70,
                water = pObj?.optInt("water", 50) ?: 50,
                cost = pObj?.optInt("cost", 50) ?: 50,
                risk = pObj?.optInt("risk", 60) ?: 60
            ),
            lab = LabResults(
                ph = labObj?.opt("ph")?.let { (it as? Number)?.toDouble() },
                organicMatterPercent = labObj?.opt("om")?.let { (it as? Number)?.toDouble() }
            )
        )
    }

    private fun encodeCachedData(d: CachedFarmData): JSONObject = JSONObject().apply {
        put("lat", d.lat)
        put("lon", d.lon)
        put("t", d.fetchedAtMillis)
        d.weather?.let { w ->
            put("w", dataModule.encodeWeatherJson(w))
        }
        d.soilGrids?.let { sg ->
            put(
                "sg",
                JSONObject().apply {
                    sg.phh2o?.let { put("phh2o", it) }
                    sg.soc?.let { put("soc", it) }
                    sg.clay?.let { put("clay", it) }
                    sg.sand?.let { put("sand", it) }
                    sg.nitrogen?.let { put("nitrogen", it) }
                    sg.cec?.let { put("cec", it) }
                }
            )
        }
        put(
            "ins",
            JSONArray().apply {
                d.insects.forEach { ins ->
                    put(JSONArray().put(ins.scientificName ?: JSONObject.NULL).put(ins.commonName ?: JSONObject.NULL))
                }
            }
        )
    }

    private fun decodeCachedData(o: JSONObject): CachedFarmData {
        val wObj = o.optJSONObject("w")
        val sgObj = o.optJSONObject("sg")
        val insArr = o.optJSONArray("ins")
        val insects = mutableListOf<InsectSighting>()
        if (insArr != null) {
            for (i in 0 until insArr.length()) {
                val pair = insArr.optJSONArray(i) ?: continue
                val sci = if (pair.isNull(0)) null else pair.optString(0)
                val com = if (pair.isNull(1)) null else pair.optString(1)
                insects.add(InsectSighting(sci, com))
            }
        }
        return CachedFarmData(
            lat = o.optDouble("lat", 0.0),
            lon = o.optDouble("lon", 0.0),
            fetchedAtMillis = o.optLong("t", 0L),
            weather = wObj?.let { dataModule.parseWeatherJson(it) },
            soilGrids = sgObj?.let {
                SoilGridsData(
                    phh2o = it.opt("phh2o")?.let { v -> (v as? Number)?.toDouble() },
                    soc = it.opt("soc")?.let { v -> (v as? Number)?.toDouble() },
                    clay = it.opt("clay")?.let { v -> (v as? Number)?.toDouble() },
                    sand = it.opt("sand")?.let { v -> (v as? Number)?.toDouble() },
                    nitrogen = it.opt("nitrogen")?.let { v -> (v as? Number)?.toDouble() },
                    cec = it.opt("cec")?.let { v -> (v as? Number)?.toDouble() }
                )
            },
            insects = insects
        )
    }

    private fun encodeBiodiversityLogs(logs: List<BiodiversityLogEntry>): JSONArray = JSONArray().apply {
        logs.forEach { entry ->
            put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("cat", entry.category.name)
                    put("sp", entry.speciesName)
                    put("cnt", entry.count)
                    put("notes", entry.notes)
                    put("zone", entry.cropZone)
                    put("ts", entry.timestampMillis)
                }
            )
        }
    }

    private fun decodeBiodiversityLogs(arr: JSONArray): List<BiodiversityLogEntry> {
        val out = ArrayList<BiodiversityLogEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val catName = o.optString("cat", BiodiversityCategory.POLLINATOR.name)
            val category = BiodiversityCategory.entries.firstOrNull { it.name == catName }
                ?: BiodiversityCategory.POLLINATOR
            out.add(
                BiodiversityLogEntry(
                    id = o.optLong("id", System.currentTimeMillis() + i),
                    category = category,
                    speciesName = o.optString("sp", "Unknown species"),
                    count = o.optInt("cnt", 1).coerceAtLeast(1),
                    notes = o.optString("notes", ""),
                    cropZone = o.optString("zone", ""),
                    timestampMillis = o.optLong("ts", 0L)
                )
            )
        }
        return out
    }
}
