package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.englishadventure.domain.model.SrsRating

@Composable
fun LearnFlashcardsTab(
    state: MainUiState,
    onSetQueueFilter: (QueueFilter) -> Unit,
    onToggleMeaning: () -> Unit,
    onNextWord: () -> Unit,
    onPrevWord: () -> Unit,
    onSpeakWord: () -> Unit,
    onRateWord: (SrsRating) -> Unit,
    onMarkPronunciation: () -> Unit,
    onOpenTests: () -> Unit
) {
    val scroll = rememberScrollState()
    val visible = state.visibleFlashcards
    val dueCount = state.dueWords.size

    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DemoHeaderBanner()

        // Smart Review queue filter chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = state.queueFilter == QueueFilter.ALL,
                onClick = { onSetQueueFilter(QueueFilter.ALL) },
                label = { Text("${stringResource(R.string.filter_all)} (${state.words.size})") },
                modifier = Modifier.testTag("filter_all_chip")
            )
            FilterChip(
                selected = state.queueFilter == QueueFilter.DUE_ONLY,
                onClick = { onSetQueueFilter(QueueFilter.DUE_ONLY) },
                label = { Text("${stringResource(R.string.filter_due)} ($dueCount)") },
                modifier = Modifier.testTag("filter_due_chip")
            )
        }

        if (visible.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.due_queue_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = { onSetQueueFilter(QueueFilter.ALL) }) {
                        Text(stringResource(R.string.due_reset_show_all))
                    }
                }
            }
            return@Column
        }

        val word = visible.getOrNull(state.currentIndex) ?: visible.first()
        val isDueNow = word.nextDueAtMs == null || word.nextDueAtMs <= state.currentTimeMs

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${state.currentIndex + 1} / ${visible.size}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = if (isDueNow) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = stringResource(if (isDueNow) R.string.due_now_badge else R.string.due_scheduled_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isDueNow) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                StatusBadge(status = word.overallStatus)
            }
        }

        // Flashcard
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val resId = resolveDemoDrawable(word.drawableResName)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        )
                ) {
                    if (resId != null) {
                        Image(
                            painter = painterResource(id = resId),
                            contentDescription = stringResource(R.string.word_image_desc),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "${stringResource(R.string.sense_context_label)}: ${word.contextLabelAr}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = word.surfaceForm,
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = PlusJakartaSansFontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("current_word_text")
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = word.partOfSpeech,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    word.ipa?.let {
                                        Text(
                                            text = it,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = PlusJakartaSansFontFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            FilledTonalButton(
                                onClick = onSpeakWord,
                                enabled = state.ttsAvailable,
                                modifier = Modifier.testTag("speak_word_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = stringResource(R.string.listen_word),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (!state.ttsAvailable) {
                        Text(
                            text = stringResource(R.string.listen_unavailable),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    FilledTonalButton(
                        onClick = onToggleMeaning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_meaning_button")
                    ) {
                        Icon(
                            if (state.isMeaningRevealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(
                                if (state.isMeaningRevealed) R.string.hide_meaning else R.string.show_meaning
                            )
                        )
                    }

                    AnimatedVisibility(
                        visible = state.isMeaningRevealed,
                        enter = fadeIn(spring()),
                        exit = fadeOut(spring())
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = word.primaryTranslation,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${stringResource(R.string.accepted_meanings_label)}: ${word.acceptedTranslations.joinToString(" • ")}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (word.exampleEn != null) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = word.exampleEn,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = PlusJakartaSansFontFamily,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (word.exampleAr != null) {
                                Text(
                                    text = word.exampleAr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onMarkPronunciation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("self_pronunciation_button")
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.self_practice_done))
                    }
                    Text(
                        text = stringResource(R.string.self_pronunciation_note),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // SM-2 Smart Review Rating
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.rate_card_title), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RatingButton(stringResource(R.string.rate_again), "rate_again", Modifier.weight(1f), true) {
                        onRateWord(SrsRating.AGAIN)
                    }
                    RatingButton(stringResource(R.string.rate_hard), "rate_hard", Modifier.weight(1f)) {
                        onRateWord(SrsRating.HARD)
                    }
                    RatingButton(stringResource(R.string.rate_good), "rate_good", Modifier.weight(1f)) {
                        onRateWord(SrsRating.GOOD)
                    }
                    RatingButton(stringResource(R.string.rate_easy), "rate_easy", Modifier.weight(1f)) {
                        onRateWord(SrsRating.EASY)
                    }
                }
                if (state.feedbackBanner == "saved") {
                    Text(
                        text = "${stringResource(R.string.srs_saved_notice)} • ${stringResource(R.string.next_review_label)}: ${formatNextDue(word.nextDueAtMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onPrevWord,
                modifier = Modifier.testTag("prev_word_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.previous_word))
            }
            Button(
                onClick = onOpenTests,
                modifier = Modifier
                    .weight(1f)
                    .testTag("start_recall_button")
            ) {
                Text(stringResource(R.string.tab_tests))
            }
            OutlinedButton(
                onClick = onNextWord,
                modifier = Modifier.testTag("next_word_button")
            ) {
                Text(stringResource(R.string.next_word))
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        Text(
            text = stringResource(R.string.phase_one_scope_note),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        )
    }
}

@Composable
private fun RatingButton(
    label: String,
    tag: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.testTag(tag),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
        colors = if (isError) {
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        } else {
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}
