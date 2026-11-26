package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.BiogenesisUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.components.BiogenesisPrimaryButton
import com.example.ui.components.BiogenesisTextField
import com.example.ui.components.MarkdownText
import com.example.ui.theme.LineBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun BrainScreen(
    state: BiogenesisUiState,
    onSendQuestion: (String) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val chatScrollState = rememberScrollState()

    LaunchedEffect(state.chatMessages.size) {
        chatScrollState.animateScrollTo(chatScrollState.maxValue)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.brain_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        BiogenesisCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 320.dp)
                    .verticalScroll(chatScrollState)
                    .testTag("brain_chat_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.chatMessages.forEach { msg ->
                    val bubbleModifier = if (msg.isUser) {
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LineBorder)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .padding(end = 24.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, LineBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    }
                    Box(modifier = bubbleModifier) {
                        MarkdownText(markdown = msg.text)
                    }
                }
                if (state.isBrainSending) {
                    Text(
                        text = "Thinking…",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            BiogenesisTextField(
                label = "",
                value = question,
                onValueChange = { question = it },
                placeholder = stringResource(R.string.brain_placeholder),
                testTag = "brain_question_input"
            )

            BiogenesisPrimaryButton(
                text = if (state.isBrainSending) "Sending…" else stringResource(R.string.btn_ask),
                onClick = {
                    if (question.isNotBlank()) {
                        onSendQuestion(question)
                        question = ""
                    }
                },
                enabled = !state.isBrainSending && question.isNotBlank(),
                testTag = "brain_ask_button"
            )
        }
    }
}
