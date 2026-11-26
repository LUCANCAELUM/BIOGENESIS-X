package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FarmRepository
import com.example.data.GeminiPart
import com.example.data.GeminiTurn
import com.example.domain.AgronomyEngine
import com.example.model.AdvantageResult
import com.example.model.AppTab
import com.example.model.BestDayRecommendation
import com.example.model.BiodiversityCategory
import com.example.model.BiodiversityLogEntry
import com.example.model.BiodiversitySummary
import com.example.model.CachedFarmData
import com.example.model.ChatMessage
import com.example.model.CropEntry
import com.example.model.DOCTOR_TASKS
import com.example.model.DaySummary
import com.example.model.FarmSettings
import com.example.model.FertilizerOption
import com.example.model.FutureSimulationResult
import com.example.model.InsectCount
import com.example.model.LabResults
import com.example.model.PriorityWeights
import com.example.model.RealtimeSoilMoistureSnapshot
import com.example.model.SoilLayerMoisture
import com.example.model.SoilNutrientProfile
import com.example.model.SprayWindowItem
import com.example.model.TrendDayPoint
import com.example.model.WeatherAlert
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

sealed interface DoctorUiState {
    data object Idle : DoctorUiState
    data object Analyzing : DoctorUiState
    data class Success(val markdown: String) : DoctorUiState
    data class Error(val message: String) : DoctorUiState
}

data class BiogenesisUiState(
    val activeTab: AppTab = AppTab.COMMAND,
    val settings: FarmSettings = FarmSettings(),
    val cachedData: CachedFarmData? = null,
    val statusMessage: String = "",
    val isRefreshing: Boolean = false,
    val days: List<DaySummary> = emptyList(),
    val advantage: AdvantageResult? = null,
    val bestDays: List<BestDayRecommendation> = emptyList(),
    val alerts: List<WeatherAlert> = emptyList(),
    val sprayWindows: List<SprayWindowItem> = emptyList(),
    val soilHealth: Int? = null,
    val realtimeSoilMoisture: RealtimeSoilMoistureSnapshot? = null,
    val soilNutrientProfile: SoilNutrientProfile? = null,
    val insectCounts: List<InsectCount> = emptyList(),
    val biodiversityLogs: List<BiodiversityLogEntry> = emptyList(),
    val biodiversitySummary: BiodiversitySummary = BiodiversitySummary(0, 0, 0, 0, 0, 0, 0),
    val twinMoistures: List<SoilLayerMoisture> = emptyList(),
    val baselineTrends: List<TrendDayPoint> = emptyList(),
    val simulatedTrends: List<TrendDayPoint> = emptyList(),
    val rainChangePct: Int = 0,
    val irrigationMmPerWeek: Int = 0,
    val fertilizerOption: FertilizerOption = FertilizerOption.CURRENT,
    val futureResult: FutureSimulationResult? = null,
    val doctorTask: String = DOCTOR_TASKS.first(),
    val doctorPhotoUri: Uri? = null,
    val doctorNotes: String = "",
    val doctorState: DoctorUiState = DoctorUiState.Idle,
    val chatMessages: List<ChatMessage> = listOf(
        ChatMessage(
            id = 1L,
            isUser = false,
            text = "Ask anything. I know your live weather, soil and crops."
        )
    ),
    val isBrainSending: Boolean = false
)

class BiogenesisViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FarmRepository(application.applicationContext)
    private val conversationHistory = mutableListOf<GeminiTurn>()
    private var nextMessageId = 2L

    private val _uiState = MutableStateFlow(BiogenesisUiState())
    val uiState: StateFlow<BiogenesisUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val savedSettings = repository.loadSettings()
            val savedData = repository.loadCachedData()
            val savedBioLogs = repository.loadBiodiversityLogs()
            _uiState.update { state ->
                recomputeDerived(
                    state.copy(
                        settings = savedSettings,
                        cachedData = savedData,
                        biodiversityLogs = savedBioLogs
                    )
                )
            }
            refreshLiveData()
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setStatusMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun refreshLiveData() {
        viewModelScope.launch {
            val currentSettings = _uiState.value.settings
            val lat = currentSettings.lat
            val lon = currentSettings.lon

            _uiState.update {
                it.copy(
                    isRefreshing = true,
                    statusMessage = "Fetching live data…"
                )
            }

            val existing = _uiState.value.cachedData
            val baseData = if (existing != null && existing.lat == lat && existing.lon == lon) {
                existing
            } else {
                CachedFarmData(lat = lat, lon = lon)
            }

            val (weather, soilGrids, insects) = coroutineScope {
                val wDef = async { repository.fetchLiveWeather(lat, lon) }
                val sgDef = async { repository.fetchSoilGrids(lat, lon) }
                val insDef = async { repository.fetchInsects(lat, lon) }
                Triple(wDef.await(), sgDef.await(), insDef.await())
            }

            val updated = baseData.copy(
                weather = weather ?: baseData.weather,
                soilGrids = soilGrids ?: baseData.soilGrids,
                insects = insects ?: baseData.insects,
                fetchedAtMillis = if (weather != null) System.currentTimeMillis() else baseData.fetchedAtMillis
            )

            val weatherUpdated = weather != null
            if (updated.weather != null) {
                repository.saveCachedData(updated)
            }

            val finalData = if (updated.weather != null) updated else existing
            val status = when {
                weatherUpdated -> {
                    val timeStr = DateFormat.getTimeInstance(DateFormat.MEDIUM)
                        .format(Date(updated.fetchedAtMillis))
                    "Live data updated $timeStr"
                }
                finalData?.weather != null -> {
                    val dtStr = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(Date(finalData.fetchedAtMillis))
                    "Offline: showing data saved $dtStr"
                }
                else -> "No data yet. Connect to the internet."
            }

            _uiState.update { state ->
                recomputeDerived(
                    state.copy(
                        cachedData = finalData,
                        isRefreshing = false,
                        statusMessage = status
                    )
                )
            }
        }
    }

    fun saveFarmLocation(name: String, lat: Double, lon: Double) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(
                name = name.trim(),
                lat = lat,
                lon = lon
            )
            repository.saveSettings(updated)
            _uiState.update { state ->
                recomputeDerived(state.copy(settings = updated))
            }
            refreshLiveData()
        }
    }

    fun updateGpsCoordinates(lat: Double, lon: Double) {
        val roundedLat = Math.round(lat * 10000.0) / 10000.0
        val roundedLon = Math.round(lon * 10000.0) / 10000.0
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(lat = roundedLat, lon = roundedLon)
            repository.saveSettings(updated)
            _uiState.update { state ->
                recomputeDerived(state.copy(settings = updated))
            }
            refreshLiveData()
        }
    }

    fun addCrop(crop: String, plantedDate: String) {
        viewModelScope.launch {
            val updatedCrops = _uiState.value.settings.crops + CropEntry(crop, plantedDate)
            val updated = _uiState.value.settings.copy(crops = updatedCrops)
            repository.saveSettings(updated)
            _uiState.update { state ->
                recomputeDerived(state.copy(settings = updated))
            }
        }
    }

    fun removeCrop(index: Int) {
        viewModelScope.launch {
            val currentCrops = _uiState.value.settings.crops.toMutableList()
            if (index in currentCrops.indices) {
                currentCrops.removeAt(index)
                val updated = _uiState.value.settings.copy(crops = currentCrops)
                repository.saveSettings(updated)
                _uiState.update { state ->
                    recomputeDerived(state.copy(settings = updated))
                }
            }
        }
    }

    fun updatePriorities(priorities: PriorityWeights) {
        val updated = _uiState.value.settings.copy(priorities = priorities)
        _uiState.update { state ->
            recomputeDerived(state.copy(settings = updated))
        }
        viewModelScope.launch {
            repository.saveSettings(updated)
        }
    }

    fun saveAiSettings(apiKey: String, modelName: String, language: String) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(
                apiKey = apiKey.trim(),
                modelName = modelName.trim().ifEmpty { "gemini-2.5-flash" },
                aiLanguage = language
            )
            repository.saveSettings(updated)
            _uiState.update { it.copy(settings = updated, statusMessage = "AI settings saved") }
        }
    }

    fun saveLabValues(ph: Double?, organicMatterPercent: Double?) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(
                lab = LabResults(ph = ph, organicMatterPercent = organicMatterPercent)
            )
            repository.saveSettings(updated)
            _uiState.update { state ->
                recomputeDerived(
                    state.copy(
                        settings = updated,
                        statusMessage = "Lab values saved"
                    )
                )
            }
        }
    }

    fun updateFutureInputs(
        rainChangePct: Int = _uiState.value.rainChangePct,
        irrigationMm: Int = _uiState.value.irrigationMmPerWeek,
        fertilizer: FertilizerOption = _uiState.value.fertilizerOption
    ) {
        _uiState.update { state ->
            val days = state.days
            val sim = AgronomyEngine.simulateFuture(days, rainChangePct, irrigationMm, fertilizer)
            val simTrends = AgronomyEngine.computeSevenDayTrends(
                days = days,
                data = state.cachedData,
                settings = state.settings,
                rainChangePct = rainChangePct,
                irrigationMmPerWeek = irrigationMm,
                fertilizerOption = fertilizer
            )
            state.copy(
                rainChangePct = rainChangePct,
                irrigationMmPerWeek = irrigationMm,
                fertilizerOption = fertilizer,
                futureResult = sim,
                simulatedTrends = simTrends
            )
        }
    }

    fun logBiodiversityObservation(
        category: BiodiversityCategory,
        speciesName: String,
        count: Int,
        cropZone: String,
        notes: String
    ) {
        val cleanSpecies = speciesName.trim()
        if (cleanSpecies.isEmpty()) return
        val newEntry = BiodiversityLogEntry(
            id = System.currentTimeMillis(),
            category = category,
            speciesName = cleanSpecies,
            count = count.coerceAtLeast(1),
            notes = notes.trim(),
            cropZone = cropZone.trim(),
            timestampMillis = System.currentTimeMillis()
        )
        val updatedLogs = listOf(newEntry) + _uiState.value.biodiversityLogs
        _uiState.update { state ->
            recomputeDerived(
                state.copy(
                    biodiversityLogs = updatedLogs,
                    statusMessage = "Biodiversity sighting saved locally"
                )
            )
        }
        viewModelScope.launch {
            repository.saveBiodiversityLogs(updatedLogs)
        }
    }

    fun adjustBiodiversityCount(entryId: Long, delta: Int) {
        val updatedLogs = _uiState.value.biodiversityLogs.map { entry ->
            if (entry.id == entryId) {
                entry.copy(count = (entry.count + delta).coerceAtLeast(1))
            } else {
                entry
            }
        }
        _uiState.update { state ->
            recomputeDerived(state.copy(biodiversityLogs = updatedLogs))
        }
        viewModelScope.launch {
            repository.saveBiodiversityLogs(updatedLogs)
        }
    }

    fun removeBiodiversityEntry(entryId: Long) {
        val updatedLogs = _uiState.value.biodiversityLogs.filterNot { it.id == entryId }
        _uiState.update { state ->
            recomputeDerived(
                state.copy(
                    biodiversityLogs = updatedLogs,
                    statusMessage = "Biodiversity record removed"
                )
            )
        }
        viewModelScope.launch {
            repository.saveBiodiversityLogs(updatedLogs)
        }
    }

    fun setDoctorTask(task: String) {
        _uiState.update { it.copy(doctorTask = task) }
    }

    fun setDoctorPhoto(uri: Uri?) {
        _uiState.update { it.copy(doctorPhotoUri = uri) }
    }

    fun setDoctorNotes(notes: String) {
        _uiState.update { it.copy(doctorNotes = notes) }
    }

    fun analyzeWithAi() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(doctorState = DoctorUiState.Analyzing) }
            try {
                val prompt = "Task: ${state.doctorTask}. Notes: ${state.doctorNotes.ifBlank { "none" }}. " +
                    "Give: 1 probable diagnosis, 2 confidence %, 3 visible evidence, 4 alternatives, " +
                    "5 verification tests, 6 treatment (IPM then biological options with mechanism and safety), " +
                    "7 prevention. If the photo is insufficient, say what to photograph next."

                val parts = mutableListOf(GeminiPart(text = prompt))
                state.doctorPhotoUri?.let { uri ->
                    val b64 = repository.shrinkImageToBase64(uri)
                    if (b64 != null) {
                        parts.add(GeminiPart(inlineJpegBase64 = b64))
                    }
                }

                val sysPrompt = AgronomyEngine.buildSystemPrompt(
                    state.settings,
                    state.cachedData,
                    state.days,
                    state.advantage,
                    state.biodiversityLogs
                )

                val result = repository.generateGeminiContent(
                    apiKey = state.settings.apiKey,
                    modelName = state.settings.modelName,
                    systemInstruction = sysPrompt,
                    contents = listOf(GeminiTurn(role = "user", parts = parts))
                )
                _uiState.update { it.copy(doctorState = DoctorUiState.Success(result)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BiogenesisVM", "Plant doctor failed", e)
                _uiState.update {
                    it.copy(doctorState = DoctorUiState.Error(e.localizedMessage ?: "AI request failed"))
                }
            }
        }
    }

    fun askFarmBrain(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _uiState.value.isBrainSending) return

        val userMsg = ChatMessage(id = nextMessageId++, isUser = true, text = trimmed)
        val userTurn = GeminiTurn(role = "user", parts = listOf(GeminiPart(text = trimmed)))
        conversationHistory.add(userTurn)

        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userMsg,
                isBrainSending = true
            )
        }

        viewModelScope.launch {
            try {
                val state = _uiState.value
                val sysPrompt = AgronomyEngine.buildSystemPrompt(
                    state.settings,
                    state.cachedData,
                    state.days,
                    state.advantage,
                    state.biodiversityLogs
                )
                val window = conversationHistory.takeLast(8)
                val answer = repository.generateGeminiContent(
                    apiKey = state.settings.apiKey,
                    modelName = state.settings.modelName,
                    systemInstruction = sysPrompt,
                    contents = window
                )
                conversationHistory.add(
                    GeminiTurn(role = "model", parts = listOf(GeminiPart(text = answer)))
                )
                val botMsg = ChatMessage(id = nextMessageId++, isUser = false, text = answer)
                _uiState.update {
                    it.copy(
                        chatMessages = it.chatMessages + botMsg,
                        isBrainSending = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BiogenesisVM", "Farm brain failed", e)
                if (conversationHistory.isNotEmpty()) {
                    conversationHistory.removeAt(conversationHistory.lastIndex)
                }
                val errMsg = ChatMessage(
                    id = nextMessageId++,
                    isUser = false,
                    text = e.localizedMessage ?: "AI request failed"
                )
                _uiState.update {
                    it.copy(
                        chatMessages = it.chatMessages + errMsg,
                        isBrainSending = false
                    )
                }
            }
        }
    }

    private fun recomputeDerived(state: BiogenesisUiState): BiogenesisUiState {
        val data = state.cachedData
        val weather = data?.weather
        val days = if (weather != null) AgronomyEngine.buildDays(weather) else emptyList()
        val advantage = AgronomyEngine.computeAdvantage(days, data, state.settings)
        val bestDays = AgronomyEngine.computeBestDays(days, state.settings)
        val realtimeSoil = AgronomyEngine.extractRealtimeSoilMoisture(weather)
        val nutrientProfile = AgronomyEngine.buildSoilNutrientProfile(data, state.settings)
        val alerts = AgronomyEngine.computeWeatherAlerts(days, weather, realtimeSoil)
        val sprayWindows = AgronomyEngine.computeSprayWindows(days, state.settings)
        val soilHealth = AgronomyEngine.soilHealth(data, state.settings)
        val insectCounts = AgronomyEngine.computeInsectCounts(data)
        val biodiversitySummary = AgronomyEngine.computeBiodiversitySummary(state.biodiversityLogs)
        val twinMoistures = realtimeSoil?.layers ?: emptyList()
        val baselineTrends = AgronomyEngine.computeSevenDayTrends(
            days = days,
            data = data,
            settings = state.settings
        )
        val simulatedTrends = AgronomyEngine.computeSevenDayTrends(
            days = days,
            data = data,
            settings = state.settings,
            rainChangePct = state.rainChangePct,
            irrigationMmPerWeek = state.irrigationMmPerWeek,
            fertilizerOption = state.fertilizerOption
        )
        val futureSim = AgronomyEngine.simulateFuture(
            days,
            state.rainChangePct,
            state.irrigationMmPerWeek,
            state.fertilizerOption
        )
        return state.copy(
            days = days,
            advantage = advantage,
            bestDays = bestDays,
            alerts = alerts,
            sprayWindows = sprayWindows,
            soilHealth = soilHealth,
            realtimeSoilMoisture = realtimeSoil,
            soilNutrientProfile = nutrientProfile,
            insectCounts = insectCounts,
            biodiversitySummary = biodiversitySummary,
            twinMoistures = twinMoistures,
            baselineTrends = baselineTrends,
            simulatedTrends = simulatedTrends,
            futureResult = futureSim
        )
    }
}
