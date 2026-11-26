package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.BiogenesisUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.components.CardHeaderWithTag
import com.example.ui.components.MetricRow
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun InsectsScreen(state: BiogenesisUiState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.insects_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        BiogenesisCard {
            CardHeaderWithTag(
                title = stringResource(R.string.insects_sub_title),
                tagText = stringResource(R.string.tag_inaturalist),
                tagColor = EmeraldAccent
            )

            if (state.insectCounts.isEmpty()) {
                Text(
                    text = stringResource(R.string.insects_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                state.insectCounts.forEach { item ->
                    MetricRow(
                        label = item.name,
                        value = item.count.toString()
                    )
                }
            }

            Text(
                text = stringResource(R.string.insects_note),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}
