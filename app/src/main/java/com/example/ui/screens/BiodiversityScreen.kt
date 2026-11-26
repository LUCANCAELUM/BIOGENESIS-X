package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BiodiversityCategory
import com.example.model.BiodiversityLogEntry
import com.example.ui.BiogenesisUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.components.BiogenesisDropdown
import com.example.ui.components.BiogenesisPrimaryButton
import com.example.ui.components.BiogenesisTextField
import com.example.ui.components.CardHeaderWithTag
import com.example.ui.components.MetricRow
import com.example.ui.components.ProgressBarIndicator
import com.example.ui.components.TagBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BgForestNight
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldOnAction
import com.example.ui.theme.InferredBlue
import com.example.ui.theme.LineBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.scoreColor
import java.text.DateFormat
import java.util.Date

private val QUICK_SPECIES_BY_CATEGORY = mapOf(
    BiodiversityCategory.POLLINATOR to listOf("Honeybee", "Carpenter bee", "Stingless bee", "Hoverfly", "Monarch butterfly"),
    BiodiversityCategory.BIRD to listOf("Sunbird", "Weaver bird", "Fiscal shrike", "Swallow", "Pied wagtail"),
    BiodiversityCategory.BENEFICIAL_INSECT to listOf("Ladybird beetle", "Lacewing", "Praying mantis", "Ground beetle"),
    BiodiversityCategory.PEST to listOf("Fall armyworm", "Aphids", "Whitefly", "Thrips"),
    BiodiversityCategory.AMPHIBIAN_REPTILE to listOf("Tree frog", "Skink", "Chameleon"),
    BiodiversityCategory.SOIL_FAUNA to listOf("Earthworm", "Dung beetle", "Millipede")
)

@Composable
fun BiodiversityScreen(
    state: BiogenesisUiState,
    onLogObservation: (
        category: BiodiversityCategory,
        speciesName: String,
        count: Int,
        cropZone: String,
        notes: String
    ) -> Unit,
    onAdjustCount: (entryId: Long, delta: Int) -> Unit,
    onRemoveEntry: (entryId: Long) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(BiodiversityCategory.POLLINATOR) }
    var speciesName by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(1) }
    var countText by remember { mutableStateOf("1") }
    var notes by remember { mutableStateOf("") }

    val zoneOptions = remember(state.settings.crops) {
        (state.settings.crops.map { it.crop }.distinct() +
            listOf("Field border", "Hedgerow", "Water point", "Whole farm"))
            .distinct()
    }
    var selectedZone by remember(zoneOptions) { mutableStateOf(zoneOptions.first()) }
    var activeFilter by remember { mutableStateOf<BiodiversityCategory?>(null) }

    val summary = state.biodiversitySummary
    val filteredLogs = remember(state.biodiversityLogs, activeFilter) {
        if (activeFilter == null) state.biodiversityLogs
        else state.biodiversityLogs.filter { it.category == activeFilter }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.biodiversity_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        // Biodiversity Monitoring Summary Card
        BiogenesisCard(modifier = Modifier.testTag("biodiversity_monitor_card")) {
            CardHeaderWithTag(
                title = stringResource(R.string.biodiversity_monitor_title),
                tagText = stringResource(R.string.tag_observed_local),
                tagColor = EmeraldAccent
            )

            Text(
                text = "${summary.biodiversityIndexScore}/100",
                style = MaterialTheme.typography.displaySmall,
                color = if (summary.totalIndividuals > 0) scoreColor(summary.biodiversityIndexScore) else TextPrimary
            )
            ProgressBarIndicator(
                progressPercent = summary.biodiversityIndexScore,
                barColor = scoreColor(summary.biodiversityIndexScore)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BioStatTile(
                    label = "Pollinators",
                    value = summary.pollinatorCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                BioStatTile(
                    label = "Bird sightings",
                    value = summary.birdSightingsCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                BioStatTile(
                    label = "Species",
                    value = summary.uniqueSpeciesCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            MetricRow(
                label = "Total individuals logged",
                value = summary.totalIndividuals.toString()
            )
            MetricRow(
                label = "Bird species recorded",
                value = summary.birdSpeciesCount.toString()
            )
            MetricRow(
                label = "Beneficial fauna count",
                value = summary.beneficialCount.toString(),
                valueColor = EmeraldAccent
            )
        }

        // Log Field Sighting Card (saved to DataStore)
        BiogenesisCard(modifier = Modifier.testTag("biodiversity_log_form_card")) {
            CardHeaderWithTag(title = stringResource(R.string.biodiversity_log_title))

            BiogenesisDropdown(
                label = stringResource(R.string.label_bio_category),
                selectedItem = selectedCategory,
                items = BiodiversityCategory.entries,
                itemLabel = { it.label },
                onItemSelected = { selectedCategory = it },
                testTag = "bio_category_dropdown"
            )

            // Quick-pick species chips for rapid fieldwork
            val presets = QUICK_SPECIES_BY_CATEGORY[selectedCategory].orEmpty()
            if (presets.isNotEmpty()) {
                Text(
                    text = "Quick pick",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        val active = speciesName.equals(preset, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) EmeraldAccent else BgForestNight)
                                .border(
                                    width = 1.dp,
                                    color = if (active) EmeraldAccent else LineBorder,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { speciesName = preset }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("bio_preset_${preset.lowercase().replace(' ', '_')}")
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) EmeraldOnAction else TextMuted
                            )
                        }
                    }
                }
            }

            BiogenesisTextField(
                label = stringResource(R.string.label_bio_species),
                value = speciesName,
                onValueChange = { speciesName = it },
                placeholder = "e.g. Honeybee, African Sunbird",
                testTag = "bio_species_input"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BiogenesisTextField(
                    label = stringResource(R.string.label_bio_count),
                    value = countText,
                    onValueChange = { raw ->
                        countText = raw.filter { it.isDigit() }
                        count = countText.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    testTag = "bio_count_input",
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BgForestNight,
                    border = BorderStroke(1.dp, LineBorder)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                count = (count - 1).coerceAtLeast(1)
                                countText = count.toString()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bio_count_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = "Decrease count",
                                tint = TextPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                count += 1
                                countText = count.toString()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bio_count_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Increase count",
                                tint = EmeraldAccent
                            )
                        }
                    }
                }
            }

            BiogenesisDropdown(
                label = stringResource(R.string.label_bio_zone),
                selectedItem = selectedZone,
                items = zoneOptions,
                itemLabel = { it },
                onItemSelected = { selectedZone = it },
                testTag = "bio_zone_dropdown"
            )

            BiogenesisTextField(
                label = stringResource(R.string.label_bio_notes),
                value = notes,
                onValueChange = { notes = it },
                placeholder = "Behavior, flower stage, habitat",
                singleLine = false,
                minLines = 2,
                testTag = "bio_notes_input"
            )

            BiogenesisPrimaryButton(
                text = stringResource(R.string.btn_log_biodiversity),
                onClick = {
                    val finalCount = countText.toIntOrNull()?.coerceAtLeast(1) ?: count
                    onLogObservation(
                        selectedCategory,
                        speciesName,
                        finalCount,
                        selectedZone,
                        notes
                    )
                    speciesName = ""
                    count = 1
                    countText = "1"
                    notes = ""
                },
                enabled = speciesName.isNotBlank(),
                testTag = "log_biodiversity_button"
            )
        }

        // Saved Sightings Log (Persisted in Jetpack DataStore)
        BiogenesisCard(modifier = Modifier.testTag("biodiversity_history_card")) {
            CardHeaderWithTag(
                title = stringResource(R.string.biodiversity_log_history_title),
                tagText = "${state.biodiversityLogs.size} saved",
                tagColor = InferredBlue
            )

            // Category filter pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChipItem(
                    label = "All",
                    selected = activeFilter == null,
                    onClick = { activeFilter = null },
                    testTag = "bio_filter_all"
                )
                BiodiversityCategory.entries.forEach { cat ->
                    FilterChipItem(
                        label = cat.label,
                        selected = activeFilter == cat,
                        onClick = { activeFilter = cat },
                        testTag = "bio_filter_${cat.name.lowercase()}"
                    )
                }
            }

            if (filteredLogs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pets,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = stringResource(R.string.biodiversity_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredLogs.forEach { entry ->
                        BiodiversityLogItemCard(
                            entry = entry,
                            onIncrement = { onAdjustCount(entry.id, 1) },
                            onDelete = { onRemoveEntry(entry.id) }
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.biodiversity_storage_note),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun BioStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = BgForestNight,
        border = BorderStroke(1.dp, LineBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun FilterChipItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) EmeraldAccent else BgForestNight)
            .border(
                width = 1.dp,
                color = if (selected) EmeraldAccent else LineBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) EmeraldOnAction else TextMuted
        )
    }
}

@Composable
private fun BiodiversityLogItemCard(
    entry: BiodiversityLogEntry,
    onIncrement: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (entry.category) {
        BiodiversityCategory.POLLINATOR,
        BiodiversityCategory.BENEFICIAL_INSECT,
        BiodiversityCategory.SOIL_FAUNA -> EmeraldAccent
        BiodiversityCategory.BIRD,
        BiodiversityCategory.AMPHIBIAN_REPTILE -> InferredBlue
        BiodiversityCategory.PEST -> AmberWarning
    }
    val timeLabel = remember(entry.timestampMillis) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(entry.timestampMillis))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bio_entry_${entry.id}"),
        shape = RoundedCornerShape(8.dp),
        color = BgForestNight,
        border = BorderStroke(1.dp, LineBorder)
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "${entry.speciesName} ×${entry.count}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    TagBadge(text = entry.category.label, color = badgeColor)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onIncrement,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bio_entry_plus_${entry.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add one ${entry.speciesName}",
                            tint = EmeraldAccent
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bio_entry_delete_${entry.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove ${entry.speciesName}",
                            tint = CoralDanger
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (entry.cropZone.isNotBlank()) entry.cropZone else "Whole farm",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            if (entry.notes.isNotBlank()) {
                Text(
                    text = entry.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
        }
    }
}
