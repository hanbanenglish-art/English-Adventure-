package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.LearningWordItem
import com.example.ui.theme.PlusJakartaSansFontFamily

@Composable
fun GamesTab(
    state: MainUiState,
    onSelectGameMode: (GameMode) -> Unit,
    onSubmitGameChoice: (LearningWordItem) -> Unit,
    onNextGameQuestion: () -> Unit,
    onSpeakWord: (LearningWordItem) -> Unit,
    onSelectMatchWord: (String) -> Unit,
    onSelectMatchImage: (LearningWordItem) -> Unit,
    onResetMatchBoard: () -> Unit
) {
    val scroll = rememberScrollState()
    val word = state.currentGameWord ?: return

    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DemoHeaderBanner()

        // Explicit PRACTICE-only banner per Revision 0.4
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(
                    text = stringResource(R.string.game_practice_notice),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricChip(stringResource(R.string.game_score_label), "${state.gameScore}", Modifier.weight(1f))
            MetricChip(stringResource(R.string.game_streak_label), "${state.gameStreak}", Modifier.weight(1f))
        }

        // 3 V1 Games selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                GameMode.PICTURE_TO_WORD to R.string.game_pic_to_word,
                GameMode.WORD_PICTURE_MATCH to R.string.game_match,
                GameMode.LISTEN_TO_WORD to R.string.game_listen_to_word
            ).forEach { (mode, labelRes) ->
                FilterChip(
                    selected = state.gameMode == mode,
                    onClick = { onSelectGameMode(mode) },
                    label = { Text(stringResource(labelRes)) },
                    modifier = Modifier.testTag("game_mode_${mode.name.lowercase()}")
                )
            }
        }

        when (state.gameMode) {
            GameMode.PICTURE_TO_WORD -> {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val resId = resolveDemoDrawable(word.drawableResName)
                        if (resId != null) {
                            Image(
                                painter = painterResource(id = resId),
                                contentDescription = stringResource(R.string.word_image_desc),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(stringResource(R.string.game_pic_to_word_prompt), style = MaterialTheme.typography.titleMedium)
                            GameChoiceButtons(
                                options = state.gameOptions,
                                feedback = state.gameChoiceFeedback,
                                optionsEnabled = !state.isSubmittingGame,
                                onSelect = onSubmitGameChoice
                            )
                            state.gameChoiceFeedback?.let { fb ->
                                ChoiceResultBanner(
                                    isCorrect = fb.isCorrect,
                                    answerText = "${word.surfaceForm} (${word.contextLabelAr})",
                                    savedNotice = stringResource(R.string.game_saved_notice)
                                )
                                Button(onClick = onNextGameQuestion, modifier = Modifier.fillMaxWidth()) {
                                    Text(stringResource(R.string.test_next_question))
                                }
                            }
                        }
                    }
                }
            }

            GameMode.LISTEN_TO_WORD -> {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(stringResource(R.string.game_listen_prompt), style = MaterialTheme.typography.titleMedium)
                        if (!state.ttsAvailable || state.ttsErrorMessage) {
                            Text(
                                text = stringResource(R.string.listen_unavailable),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (state.ttsAvailable) {
                            FilledTonalButton(
                                onClick = { onSpeakWord(word) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("game_listen_play_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(if (state.gameHasPlayedAudio) R.string.listen_again else R.string.tap_to_listen_hint))
                            }
                        }
                        if (state.ttsAvailable && !state.gameHasPlayedAudio) {
                            Text(
                                text = stringResource(R.string.listen_required_before_answer),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        GameChoiceButtons(
                            options = state.gameOptions,
                            feedback = state.gameChoiceFeedback,
                            optionsEnabled = state.ttsAvailable && state.gameHasPlayedAudio && !state.isSubmittingGame,
                            onSelect = onSubmitGameChoice
                        )
                        state.gameChoiceFeedback?.let { fb ->
                            ChoiceResultBanner(
                                isCorrect = fb.isCorrect,
                                answerText = "${word.surfaceForm} (${word.contextLabelAr})",
                                savedNotice = stringResource(R.string.game_saved_notice)
                            )
                            Button(onClick = onNextGameQuestion, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.test_next_question))
                            }
                        }
                    }
                }
            }

            GameMode.WORD_PICTURE_MATCH -> {
                val ms = state.matchState
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(stringResource(R.string.game_match_prompt), style = MaterialTheme.typography.titleMedium)
                        if (ms.wrongPairPulse) {
                            Text(
                                text = stringResource(R.string.match_wrong_feedback),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Words column
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(stringResource(R.string.match_words_column), style = MaterialTheme.typography.labelLarge)
                                ms.leftWords.forEach { item ->
                                    val matched = item.senseId in ms.matchedSenseIds
                                    val selected = item.senseId == ms.selectedWordSenseId
                                    Surface(
                                        color = when {
                                            matched -> MaterialTheme.colorScheme.tertiaryContainer
                                            selected -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 72.dp)
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable(enabled = !matched) { onSelectMatchWord(item.senseId) }
                                            .testTag("match_word_${item.senseId}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = item.surfaceForm,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = PlusJakartaSansFontFamily),
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                            Text(
                                                text = item.contextLabelAr,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }

                            // Images column
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(stringResource(R.string.match_images_column), style = MaterialTheme.typography.labelLarge)
                                ms.rightImages.forEach { item ->
                                    val matched = item.senseId in ms.matchedSenseIds
                                    val resId = resolveDemoDrawable(item.drawableResName)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 72.dp)
                                            .border(
                                                width = if (matched) 2.dp else 1.dp,
                                                color = if (matched) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable(enabled = !matched && ms.selectedWordSenseId != null) {
                                                onSelectMatchImage(item)
                                            }
                                            .testTag("match_image_${item.senseId}")
                                    ) {
                                        if (resId != null) {
                                            Image(
                                                painter = painterResource(id = resId),
                                                contentDescription = stringResource(R.string.word_image_desc),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(16f / 10f)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                contentScale = ContentScale.Crop,
                                                alpha = if (matched) 0.45f else 1f
                                            )
                                        }
                                        if (matched) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .padding(4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (ms.isComplete) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.game_match_complete),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(onClick = onResetMatchBoard) {
                                        Text(stringResource(R.string.game_play_again))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameChoiceButtons(
    options: List<LearningWordItem>,
    feedback: ChoiceFeedback?,
    optionsEnabled: Boolean,
    onSelect: (LearningWordItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isTarget = feedback?.targetSenseId == option.senseId
            val isSelected = feedback?.selectedSenseId == option.senseId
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
                    .testTag("game_choice_${option.senseId}")
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text("${option.surfaceForm} (${option.contextLabelAr})")
                }
            }
        }
    }
}
