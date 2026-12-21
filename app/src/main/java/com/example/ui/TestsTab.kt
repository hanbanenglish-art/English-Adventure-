package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.englishadventure.domain.model.AnswerOutcome

@Composable
fun TestsTab(
    uiState: MainUiState,
    onSelectMode: (TestMode) -> Unit,
    onSpeakWord: () -> Unit,
    onSubmitChoice: (com.example.data.repository.LearningWordItem) -> Unit,
    onUpdateRecallInput: (String) -> Unit,
    onCheckRecall: () -> Unit,
    onResetRecall: () -> Unit,
    onNextQuestion: () -> Unit
) {
    val target = uiState.currentTestWord ?: return
    val mode = uiState.testMode
    val listeningLocked = mode == TestMode.LISTENING && (!uiState.ttsAvailable || !uiState.testHasPlayedAudio)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 4 Test Mode Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                TestMode.VOCABULARY to stringResource(R.string.test_vocab),
                TestMode.IMAGE to stringResource(R.string.test_image),
                TestMode.LISTENING to stringResource(R.string.test_listening),
                TestMode.RECALL to stringResource(R.string.test_recall)
            ).forEach { (m, label) ->
                FilterChip(
                    selected = mode == m,
                    onClick = { onSelectMode(m) },
                    label = {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_mode_${m.name.lowercase()}")
                )
            }
        }

        // Question Prompt Card
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WordConceptHeader(word = target, compact = true)

                Text(
                    text = when (mode) {
                        TestMode.VOCABULARY -> stringResource(R.string.test_vocab_prompt)
                        TestMode.IMAGE -> stringResource(R.string.test_image_prompt)
                        TestMode.LISTENING -> stringResource(R.string.test_listening_prompt)
                        TestMode.RECALL -> stringResource(R.string.recall_prompt_title)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                when (mode) {
                    TestMode.VOCABULARY, TestMode.RECALL -> {
                        LtrText(
                            text = target.surfaceForm,
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        if (uiState.testChoiceFeedback != null || uiState.lastGrade != null) {
                            target.pronunciationAr?.let { pron ->
                                Text(
                                    text = pron,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    TestMode.IMAGE -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = target.primaryTranslation,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                if (!target.exampleAr.isNullOrBlank()) {
                                    Text(
                                        text = target.exampleAr,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    TestMode.LISTENING -> {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onSpeakWord,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("test_listen_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.ttsAvailable) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                                contentDescription = stringResource(R.string.listen_word)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (uiState.testHasPlayedAudio) stringResource(R.string.listen_again)
                                else stringResource(R.string.listen_word),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (!uiState.ttsAvailable || uiState.ttsErrorMessage) {
                            Text(
                                text = stringResource(R.string.listen_unavailable),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        } else if (!uiState.testHasPlayedAudio) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.listen_required_before_answer),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Answer Area
        if (mode == TestMode.RECALL) {
            OutlinedTextField(
                value = uiState.recallInput,
                onValueChange = onUpdateRecallInput,
                label = { Text(stringResource(R.string.recall_input_hint)) },
                singleLine = true,
                enabled = uiState.lastGrade == null,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onCheckRecall() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recall_input")
            )

            if (uiState.lastGrade == null) {
                Button(
                    onClick = onCheckRecall,
                    enabled = uiState.recallInput.isNotBlank() && !uiState.isSubmittingRecall,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("check_recall_button")
                ) {
                    Icon(Icons.Outlined.Quiz, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.check_answer))
                }
            } else {
                val grade = uiState.lastGrade
                val (bg, fg, icon, msg) = when (grade.outcome) {
                    AnswerOutcome.CORRECT -> Quad(
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                        Icons.Filled.CheckCircle,
                        stringResource(R.string.result_correct)
                    )
                    AnswerOutcome.WRONG_CONTEXT_SENSE -> Quad(
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer,
                        Icons.Outlined.Info,
                        stringResource(R.string.result_wrong_context)
                    )
                    else -> Quad(
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer,
                        Icons.Outlined.Cancel,
                        stringResource(R.string.result_wrong)
                    )
                }
                Surface(shape = RoundedCornerShape(18.dp), color = bg, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(icon, contentDescription = null, tint = fg)
                            Text(msg, style = MaterialTheme.typography.titleMedium, color = fg, modifier = Modifier.weight(1f))
                        }
                        Text(
                            text = "${stringResource(R.string.correct_answer_label)}: ${target.primaryTranslation}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                        if (!target.exampleEn.isNullOrBlank()) {
                            LtrText(
                                text = target.exampleEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = fg.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onResetRecall,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text(stringResource(R.string.try_again))
                    }
                    Button(
                        onClick = onNextQuestion,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("test_next_button")
                    ) {
                        Text(stringResource(R.string.test_next_question))
                    }
                }
            }
        } else {
            // 4 Choice Cards
            val feedback = uiState.testChoiceFeedback
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                uiState.testOptions.forEach { option ->
                    val isTarget = option.senseId == target.senseId
                    val isSelected = feedback?.selectedSenseId == option.senseId
                    val container = when {
                        feedback == null -> MaterialTheme.colorScheme.surface
                        isTarget -> MaterialTheme.colorScheme.tertiaryContainer
                        isSelected && !feedback.isCorrect -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                    val border = when {
                        feedback == null -> MaterialTheme.colorScheme.outlineVariant
                        isTarget -> MaterialTheme.colorScheme.tertiary
                        isSelected && !feedback.isCorrect -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    }
                    val contentColor = when {
                        feedback == null -> MaterialTheme.colorScheme.onSurface
                        isTarget -> MaterialTheme.colorScheme.onTertiaryContainer
                        isSelected && !feedback.isCorrect -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = container,
                        border = BorderStroke(if (feedback != null && (isTarget || isSelected)) 1.5.dp else 1.dp, border),
                        onClick = { onSubmitChoice(option) },
                        enabled = feedback == null && !listeningLocked && !uiState.isSubmittingTest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("test_option_${option.senseId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (mode == TestMode.VOCABULARY) {
                                Text(
                                    text = option.primaryTranslation,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = contentColor,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                LtrText(
                                    text = option.surfaceForm,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (feedback != null && isTarget) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            } else if (feedback != null && isSelected && !feedback.isCorrect) {
                                Icon(Icons.Outlined.Cancel, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = feedback != null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (feedback?.isCorrect == true) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (feedback?.isCorrect == true) stringResource(R.string.result_correct)
                                else "${stringResource(R.string.correct_answer_label)}: ${target.surfaceForm} — ${target.primaryTranslation}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (feedback?.isCorrect == true) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (!target.exampleEn.isNullOrBlank()) {
                                LtrText(
                                    text = target.exampleEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!target.exampleAr.isNullOrBlank()) {
                                Text(
                                    text = target.exampleAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onNextQuestion,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("test_next_button")
                    ) {
                        Text(stringResource(R.string.test_next_question))
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
