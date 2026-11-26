package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AI_LANGUAGES
import com.example.model.PriorityWeights
import com.example.model.SUPPORTED_CROPS
import com.example.ui.BiogenesisUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.components.BiogenesisDropdown
import com.example.ui.components.BiogenesisOutlinedButton
import com.example.ui.components.BiogenesisPrimaryButton
import com.example.ui.components.BiogenesisTextField
import com.example.ui.components.CardHeaderWithTag
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.LineBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmScreen(
    state: BiogenesisUiState,
    onSaveFarm: (name: String, lat: Double, lon: Double) -> Unit,
    onGpsCoordinates: (lat: Double, lon: Double) -> Unit,
    onLocationError: (String) -> Unit,
    onAddCrop: (crop: String, plantedDate: String) -> Unit,
    onRemoveCrop: (Int) -> Unit,
    onUpdatePriorities: (PriorityWeights) -> Unit,
    onSaveAiSettings: (key: String, model: String, language: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var farmName by remember(state.settings.name) { mutableStateOf(state.settings.name) }
    var latText by remember(state.settings.lat) { mutableStateOf(state.settings.lat.toString()) }
    var lonText by remember(state.settings.lon) { mutableStateOf(state.settings.lon.toString()) }

    var selectedCrop by remember { mutableStateOf(SUPPORTED_CROPS.first()) }
    var plantedDate by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    var apiKeyText by remember(state.settings.apiKey) { mutableStateOf(state.settings.apiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var modelText by remember(state.settings.modelName) { mutableStateOf(state.settings.modelName) }
    var selectedLanguage by remember(state.settings.aiLanguage) { mutableStateOf(state.settings.aiLanguage) }

    @SuppressLint("MissingPermission")
    fun fetchCurrentGps() {
        scope.launch {
            try {
                val client = LocationServices.getFusedLocationProviderClient(context)
                val cts = CancellationTokenSource()
                val loc = client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
                    ?: client.lastLocation.await()
                if (loc != null) {
                    val lat = Math.round(loc.latitude * 10000.0) / 10000.0
                    val lon = Math.round(loc.longitude * 10000.0) / 10000.0
                    latText = lat.toString()
                    lonText = lon.toString()
                    onGpsCoordinates(lat, lon)
                } else {
                    onLocationError("Location blocked. Type latitude and longitude.")
                }
            } catch (_: Exception) {
                onLocationError("Location blocked. Type latitude and longitude.")
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentGps()
        } else {
            onLocationError("Location blocked. Type latitude and longitude.")
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.farm_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        BiogenesisCard {
            CardHeaderWithTag(title = stringResource(R.string.farm_location_title))

            BiogenesisTextField(
                label = stringResource(R.string.label_farm_name),
                value = farmName,
                onValueChange = { farmName = it },
                testTag = "farm_name_input"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BiogenesisTextField(
                    label = stringResource(R.string.label_latitude),
                    value = latText,
                    onValueChange = { latText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    testTag = "latitude_input",
                    modifier = Modifier.weight(1f)
                )
                BiogenesisTextField(
                    label = stringResource(R.string.label_longitude),
                    value = lonText,
                    onValueChange = { lonText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    testTag = "longitude_input",
                    modifier = Modifier.weight(1f)
                )
            }

            BiogenesisOutlinedButton(
                text = stringResource(R.string.btn_use_location),
                onClick = {
                    val hasFine = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        fetchCurrentGps()
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                testTag = "use_location_button"
            )

            BiogenesisPrimaryButton(
                text = stringResource(R.string.btn_save_fetch),
                onClick = {
                    val parsedLat = latText.toDoubleOrNull() ?: state.settings.lat
                    val parsedLon = lonText.toDoubleOrNull() ?: state.settings.lon
                    onSaveFarm(farmName, parsedLat, parsedLon)
                },
                testTag = "save_farm_button"
            )
        }

        BiogenesisCard {
            CardHeaderWithTag(title = stringResource(R.string.crops_title))

            BiogenesisDropdown(
                label = "",
                selectedItem = selectedCrop,
                items = SUPPORTED_CROPS,
                itemLabel = { it },
                onItemSelected = { selectedCrop = it },
                testTag = "crop_selector"
            )

            BiogenesisTextField(
                label = stringResource(R.string.label_planting_date),
                value = plantedDate,
                onValueChange = { plantedDate = it },
                placeholder = "YYYY-MM-DD",
                testTag = "planting_date_input",
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = "Pick planting date",
                            tint = EmeraldAccent
                        )
                    }
                }
            )

            BiogenesisPrimaryButton(
                text = stringResource(R.string.btn_add_crop),
                onClick = { onAddCrop(selectedCrop, plantedDate.trim()) },
                testTag = "add_crop_button"
            )

            if (state.settings.crops.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    state.settings.crops.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${entry.crop} · planted ${entry.plantedDate.ifBlank { "?" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "remove",
                                style = MaterialTheme.typography.labelLarge,
                                color = CoralDanger,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { onRemoveCrop(idx) }
                                    .padding(horizontal = 8.dp, vertical = 12.dp)
                                    .testTag("remove_crop_$idx")
                            )
                        }
                        HorizontalDivider(color = LineBorder, thickness = 1.dp)
                    }
                }
            }
        }

        BiogenesisCard {
            CardHeaderWithTag(title = stringResource(R.string.priorities_title))
            Text(
                text = stringResource(R.string.priorities_sub),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )

            val p = state.settings.priorities
            PrioritySliderRow(
                label = stringResource(R.string.priority_yield),
                value = p.yield,
                onValueChange = { onUpdatePriorities(p.copy(yield = it)) },
                testTag = "slider_yield"
            )
            PrioritySliderRow(
                label = stringResource(R.string.priority_water),
                value = p.water,
                onValueChange = { onUpdatePriorities(p.copy(water = it)) },
                testTag = "slider_water"
            )
            PrioritySliderRow(
                label = stringResource(R.string.priority_cost),
                value = p.cost,
                onValueChange = { onUpdatePriorities(p.copy(cost = it)) },
                testTag = "slider_cost"
            )
            PrioritySliderRow(
                label = stringResource(R.string.priority_risk),
                value = p.risk,
                onValueChange = { onUpdatePriorities(p.copy(risk = it)) },
                testTag = "slider_risk"
            )
        }

        BiogenesisCard {
            CardHeaderWithTag(title = stringResource(R.string.ai_settings_title))

            BiogenesisTextField(
                label = stringResource(R.string.label_gemini_key),
                value = apiKeyText,
                onValueChange = { apiKeyText = it },
                placeholder = stringResource(R.string.placeholder_gemini_key),
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showApiKey = !showApiKey }) {
                        Icon(
                            imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showApiKey) "Hide API key" else "Show API key",
                            tint = TextMuted
                        )
                    }
                },
                testTag = "gemini_key_input"
            )

            BiogenesisTextField(
                label = stringResource(R.string.label_model),
                value = modelText,
                onValueChange = { modelText = it },
                testTag = "gemini_model_input"
            )

            BiogenesisDropdown(
                label = stringResource(R.string.label_ai_language),
                selectedItem = selectedLanguage,
                items = AI_LANGUAGES,
                itemLabel = { it },
                onItemSelected = { selectedLanguage = it },
                testTag = "ai_language_selector"
            )

            BiogenesisPrimaryButton(
                text = stringResource(R.string.btn_save),
                onClick = { onSaveAiSettings(apiKeyText, modelText, selectedLanguage) },
                testTag = "save_ai_button"
            )
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        plantedDate = sdf.format(Date(millis))
                    }
                    showDatePicker = false
                }) {
                    Text("OK", color = EmeraldAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun PrioritySliderRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = EmeraldAccent,
                activeTrackColor = EmeraldAccent,
                inactiveTrackColor = LineBorder
            )
        )
    }
}
