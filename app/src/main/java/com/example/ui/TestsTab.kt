package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.LearningWordItem
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.englishadventure.domain.model.AnswerOutcome

@Composable
fun TestsTab(
    state: MainUiState,
    onSelectTestMode: (TestMode) -> Unit,
    onSubmitChoice: (LearningWordItem) -> Unit,
    onNextQuestion: () -> Unit,
    onSpeakWord: (LearningWordItem) -> Unit,
    onRecallInputChanged: (String) -> Unit,
    onCheckRecall: () -> Unit,
    onResetRecall: () -> Unit,
    onBackToLearn: () -> Unit
) {
    val word = state.currentTestWord ?: return
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DemoHeaderBanner()

        // 4 V1 Test Mode Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                TestMode.VOCABULARY to R.string.test_vocab,
                TestMode.IMAGE to R.string.test_image,
                TestMode.LISTENING to R.string.test_listening,
                TestMode.RECALL to R.string.test_recall
            ).forEach { (mode, labelRes) ->
                FilterChip(
                    selected = state.testMode == mode,
                    onClick = { onSelectTestMode(mode) },
                    label = { Text(stringResource(labelRes)) },
                    modifier = Modifier.testTag("test_mode_${mode.name.lowercase()}")
                )
            }
        }

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (state.testMode == TestMode.IMAGE || state.testMode == TestMode.RECALL) {
                    val resId = resolveDemoDrawable(word.drawableResName)
                    if (resId != null) {
                        Image(
                            painter = painterResource(id = resId),
                            contentDescription = stringResource(R.string.word_image_desc),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (state.testMode) {
                        TestMode.VOCABULARY -> {
                            Text(stringResource(R.string.test_vocab_prompt), style = MaterialTheme.typography.titleMedium)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = word.surfaceForm,
                                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = PlusJakartaSansFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            ContextPill(word.contextLabelAr)
                            ChoiceOptionsList(
                                options = state.testOptions,
                                feedback = state.testChoiceFeedback,
                                showArabicMeaning = true,
                                optionsEnabled = !state.isSubmittingTest,
                                onSelect = onSubmitChoice
                            )
                        }

                        TestMode.IMAGE -> {
                            Text(stringResource(R.string.test_image_prompt), style = MaterialTheme.typography.titleMedium)
                            ContextPill(word.contextLabelAr)
                            ChoiceOptionsList(
                                options = state.testOptions,
                                feedback = state.testChoiceFeedback,
                                showArabicMeaning = true,
                                optionsEnabled = !state.isSubmittingTest,
                                onSelect = onSubmitChoice
                            )
                        }

                        TestMode.LISTENING -> {
                            Text(stringResource(R.string.test_listening_prompt), style = MaterialTheme.typography.titleMedium)
                            if (!state.ttsAvailable || state.ttsErrorMessage) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.listen_unavailable),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            if (state.ttsAvailable) {
                                FilledTonalButton(
                                    onClick = { onSpeakWord(word) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("test_listen_play_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(if (state.testHasPlayedAudio) R.string.listen_again else R.string.tap_to_listen_hint))
                                }
                            }
                            if (state.ttsAvailable && !state.testHasPlayedAudio) {
                                Text(
                                    text = stringResource(R.string.listen_required_before_answer),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ContextPill(word.contextLabelAr)
                            ChoiceOptionsList(
                                options = state.testOptions,
                                feedback = state.testChoiceFeedback,
                                showArabicMeaning = false,
                                optionsEnabled = state.ttsAvailable && state.testHasPlayedAudio && !state.isSubmittingTest,
                                onSelect = onSubmitChoice
                            )
                        }

                        TestMode.RECALL -> {
                            Text(stringResource(R.string.recall_prompt_title), style = MaterialTheme.typography.titleMedium)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = word.surfaceForm,
                                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = PlusJakartaSansFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    FilledTonalButton(
                                        onClick = { onSpeakWord(word) },
                                        enabled = state.ttsAvailable
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = stringResource(R.string.listen_word))
                                    }
                                }
                            }
                            ContextPill(word.contextLabelAr)
                            OutlinedTextField(
                                value = state.recallInput,
                                onValueChange = onRecallInputChanged,
                                placeholder = { Text(stringResource(R.string.recall_input_hint)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recall_answer_input"),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { onCheckRecall() })
                            )
                            Button(
                                onClick = onCheckRecall,
                                enabled = state.recallInput.isNotBlank() && !state.isSubmittingRecall && state.lastGrade == null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("check_recall_button")
                            ) {
                                Text(stringResource(R.string.check_answer))
                            }
                            state.lastGrade?.let { grade ->
                                RecallResultCard(
                                    outcome = grade.outcome,
                                    word = word,
                                    onReset = onResetRecall,
                                    onNext = onNextQuestion
                                )
                            }
                        }
                    }

                    // Choice feedback for Vocabulary / Image / Listening
                    if (state.testMode != TestMode.RECALL) {
                        state.testChoiceFeedback?.let { fb ->
                            ChoiceResultBanner(
                                isCorrect = fb.isCorrect,
                                answerText = "${word.surfaceForm} — ${word.primaryTranslation} (${word.contextLabelAr})",
                                savedNotice = stringResource(R.string.srs_saved_notice)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricChip(stringResource(R.string.repetitions_label), "${word.repetitions}", Modifier.weight(1f))
                                MetricChip(stringResource(R.string.ease_label), "%.2f".format(word.easeFactor), Modifier.weight(1f))
                                MetricChip(stringResource(R.string.lapses_label), "${word.lapses}", Modifier.weight(1f))
                            }
                            Button(
                                onClick = onNextQuestion,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("test_next_question_button")
                            ) {
                                Text(stringResource(R.string.test_next_question))
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onBackToLearn,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.back_to_learn))
        }
    }
}

@Composable
private fun ContextPill(contextAr: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(
            text = "${stringResource(R.string.sense_context_label)}: $contextAr",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ChoiceOptionsList(
    options: List<LearningWordItem>,
    feedback: ChoiceFeedback?,
    showArabicMeaning: Boolean,
    optionsEnabled: Boolean,
    onSelect: (LearningWordItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isSelected = feedback?.selectedSenseId == option.senseId
            val isTarget = feedback?.targetSenseId == option.senseId
            val colors = when {
                feedback != null && isTarget -> ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
                feedback != null && isSelected && !feedback.isCorrect -> ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
                else -> ButtonDefaults.filledTonalButtonColors()
            }
            FilledTonalButton(
                onClick = { onSelect(option) },
                enabled = feedback == null && optionsEnabled,
                colors = colors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("choice_${option.senseId}")
            ) {
                if (showArabicMeaning) {
                    Text("${option.primaryTranslation} • ${option.contextLabelAr}")
                } else {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text("${option.surfaceForm} (${option.contextLabelAr})")
                    }
                }
            }
        }
    }
}

@Composable
fun ChoiceResultBanner(isCorrect: Boolean, answerText: String, savedNotice: String) {
    val container = if (isCorrect) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
    val content = if (isCorrect) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
    Surface(
        color = container,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = content
                )
                Text(
                    text = stringResource(if (isCorrect) R.string.result_correct else R.string.result_wrong),
                    style = MaterialTheme.typography.titleMedium,
                    color = content
                )
            }
            Text(answerText, style = MaterialTheme.typography.bodyMedium, color = content)
            Text(savedNotice, style = MaterialTheme.typography.labelMedium, color = content)
        }
    }
}

@Composable
private fun RecallResultCard(
    outcome: AnswerOutcome,
    word: LearningWordItem,
    onReset: () -> Unit,
    onNext: () -> Unit
) {
    val isCorrect = outcome == AnswerOutcome.CORRECT
    val isWrongContext = outcome == AnswerOutcome.WRONG_CONTEXT_SENSE
    val container = when {
        isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
        isWrongContext -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val content = when {
        isCorrect -> MaterialTheme.colorScheme.onTertiaryContainer
        isWrongContext -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        color = container,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recall_result_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = content
                )
                Text(
                    text = when {
                        isCorrect -> stringResource(R.string.result_correct)
                        isWrongContext -> stringResource(R.string.result_wrong_context)
                        else -> stringResource(R.string.result_wrong)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = content
                )
            }
            Text(
                text = "${stringResource(R.string.correct_answer_label)}: ${word.primaryTranslation} (${word.acceptedTranslations.joinToString(" / ")})",
                style = MaterialTheme.typography.bodyMedium,
                color = content
            )
            Text(stringResource(R.string.srs_saved_notice), style = MaterialTheme.typography.labelMedium, color = content)
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onReset, modifier = Modifier.weight(1f).testTag("try_again_button")) {
            Text(stringResource(R.string.try_again))
        }
        Button(onClick = onNext, modifier = Modifier.weight(1f).testTag("recall_next_word_button")) {
            Text(stringResource(R.string.test_next_question))
        }
    }
}
