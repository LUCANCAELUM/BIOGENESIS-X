package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.model.DOCTOR_TASKS
import com.example.ui.BiogenesisUiState
import com.example.ui.DoctorUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.components.BiogenesisDropdown
import com.example.ui.components.BiogenesisOutlinedButton
import com.example.ui.components.BiogenesisPrimaryButton
import com.example.ui.components.BiogenesisTextField
import com.example.ui.components.MarkdownText
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.LineBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import java.io.File

@Composable
fun DoctorScreen(
    state: BiogenesisUiState,
    onTaskSelected: (String) -> Unit,
    onPhotoSelected: (Uri?) -> Unit,
    onNotesChanged: (String) -> Unit,
    onAnalyze: () -> Unit
) {
    val context = LocalContext.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoSelected(uri)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCameraUri?.let { onPhotoSelected(it) }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.doctor_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        BiogenesisCard {
            BiogenesisDropdown(
                label = stringResource(R.string.label_checking),
                selectedItem = state.doctorTask,
                items = DOCTOR_TASKS,
                itemLabel = { it },
                onItemSelected = onTaskSelected,
                testTag = "doctor_task_dropdown"
            )

            Text(
                text = stringResource(R.string.label_photo),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BiogenesisOutlinedButton(
                    text = stringResource(R.string.btn_pick_photo),
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    testTag = "pick_photo_button",
                    modifier = Modifier.weight(1f)
                )
                BiogenesisOutlinedButton(
                    text = stringResource(R.string.btn_take_photo),
                    onClick = {
                        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
                        val photoFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            photoFile
                        )
                        pendingCameraUri = uri
                        takePictureLauncher.launch(uri)
                    },
                    testTag = "take_photo_button",
                    modifier = Modifier.weight(1f)
                )
            }

            state.doctorPhotoUri?.let { uri ->
                AsyncImage(
                    model = uri,
                    contentDescription = "Selected crop or insect photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, LineBorder, RoundedCornerShape(8.dp))
                )
            }

            BiogenesisTextField(
                label = stringResource(R.string.label_notes),
                value = state.doctorNotes,
                onValueChange = onNotesChanged,
                singleLine = false,
                minLines = 2,
                testTag = "doctor_notes_input"
            )

            BiogenesisPrimaryButton(
                text = stringResource(R.string.btn_analyze_ai),
                onClick = onAnalyze,
                enabled = state.doctorState !is DoctorUiState.Analyzing,
                testTag = "analyze_ai_button"
            )
        }

        BiogenesisCard(modifier = Modifier.testTag("doctor_result_card")) {
            when (val doc = state.doctorState) {
                is DoctorUiState.Idle -> {
                    Text(
                        text = stringResource(R.string.doctor_default_result),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
                is DoctorUiState.Analyzing -> {
                    Text(
                        text = stringResource(R.string.doctor_analyzing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
                is DoctorUiState.Success -> {
                    MarkdownText(markdown = doc.markdown)
                }
                is DoctorUiState.Error -> {
                    Text(
                        text = doc.message,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = CoralDanger
                    )
                    Text(
                        text = stringResource(R.string.doctor_offline_checklist),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }
    }
}
