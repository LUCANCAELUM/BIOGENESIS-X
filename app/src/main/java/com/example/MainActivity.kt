package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AlertSeverity
import com.example.model.AppTab
import com.example.ui.BiogenesisViewModel
import com.example.ui.screens.BiodiversityScreen
import com.example.ui.screens.BrainScreen
import com.example.ui.screens.CommandScreen
import com.example.ui.screens.DoctorScreen
import com.example.ui.screens.FarmScreen
import com.example.ui.screens.FutureFarmScreen
import com.example.ui.screens.InsectsScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.RootMindScreen
import com.example.ui.screens.TwinScreen
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BgForestNight
import com.example.ui.theme.BiogenesisXTheme
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldOnAction
import com.example.ui.theme.LineBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(BgForestNight.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(BgForestNight.toArgb())
        )
        setContent {
            BiogenesisXTheme {
                BiogenesisApp()
            }
        }
    }
}

@Composable
fun BiogenesisApp(viewModel: BiogenesisViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.activeTab != AppTab.COMMAND) {
        BackHandler {
            viewModel.selectTab(AppTab.COMMAND)
        }
    }

    Scaffold(
        containerColor = BgForestNight,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BgForestNight)
                .padding(innerPadding)
        ) {
            // App header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = TextMuted
                )
            }

            // Sticky horizontal pill nav bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) EmeraldAccent else BgForestNight)
                            .border(
                                width = 1.dp,
                                color = if (selected) EmeraldAccent else LineBorder,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { viewModel.selectTab(tab) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("nav_${tab.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (selected) EmeraldOnAction else TextMuted
                        )
                    }
                }
            }
            HorizontalDivider(color = LineBorder, thickness = 1.dp)

            // Live status line
            if (state.statusMessage.isNotEmpty()) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberWarning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("status_banner")
                )
            }

            // Global active weather alert banner when viewing other tabs
            val urgentAlerts = state.alerts.filter {
                it.severity == AlertSeverity.HIGH || it.severity == AlertSeverity.MODERATE
            }
            if (urgentAlerts.isNotEmpty() && state.activeTab != AppTab.COMMAND) {
                val topAlert = urgentAlerts.first()
                val bannerColor = if (topAlert.severity == AlertSeverity.HIGH) CoralDanger else AmberWarning
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(bannerColor.copy(alpha = 0.14f))
                        .border(1.dp, bannerColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .clickable { viewModel.selectTab(AppTab.COMMAND) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("global_weather_alert_banner")
                ) {
                    Text(
                        text = "${topAlert.severity.label} Weather Alert (${urgentAlerts.size}): ${topAlert.title} · Tap to view",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = bannerColor
                    )
                }
            }

            // Main scrollable content centered up to 760dp for tablet/foldable ergonomics
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    when (state.activeTab) {
                        AppTab.COMMAND -> CommandScreen(
                            state = state,
                            onRefresh = viewModel::refreshLiveData,
                            onOpenSoilProfile = { viewModel.selectTab(AppTab.ROOTMIND) }
                        )
                        AppTab.FARM -> FarmScreen(
                            state = state,
                            onSaveFarm = viewModel::saveFarmLocation,
                            onGpsCoordinates = viewModel::updateGpsCoordinates,
                            onLocationError = viewModel::setStatusMessage,
                            onAddCrop = viewModel::addCrop,
                            onRemoveCrop = viewModel::removeCrop,
                            onUpdatePriorities = viewModel::updatePriorities,
                            onSaveAiSettings = viewModel::saveAiSettings
                        )
                        AppTab.TWIN -> TwinScreen(state = state)
                        AppTab.ROOTMIND -> RootMindScreen(
                            state = state,
                            onRefresh = viewModel::refreshLiveData,
                            onSaveLabValues = viewModel::saveLabValues
                        )
                        AppTab.DOCTOR -> DoctorScreen(
                            state = state,
                            onTaskSelected = viewModel::setDoctorTask,
                            onPhotoSelected = viewModel::setDoctorPhoto,
                            onNotesChanged = viewModel::setDoctorNotes,
                            onAnalyze = viewModel::analyzeWithAi
                        )
                        AppTab.RADAR -> RadarScreen(state = state)
                        AppTab.INSECTS -> InsectsScreen(state = state)
                        AppTab.BIODIVERSITY -> BiodiversityScreen(
                            state = state,
                            onLogObservation = viewModel::logBiodiversityObservation,
                            onAdjustCount = viewModel::adjustBiodiversityCount,
                            onRemoveEntry = viewModel::removeBiodiversityEntry
                        )
                        AppTab.FUTURE -> FutureFarmScreen(
                            state = state,
                            onRainChange = { viewModel.updateFutureInputs(rainChangePct = it) },
                            onIrrigationChange = { viewModel.updateFutureInputs(irrigationMm = it) },
                            onFertilizerChange = { viewModel.updateFutureInputs(fertilizer = it) }
                        )
                        AppTab.BRAIN -> BrainScreen(
                            state = state,
                            onSendQuestion = viewModel::askFarmBrain
                        )
                    }
                    Spacer(modifier = Modifier.height(36.dp))
                }
            }
        }
    }
}
