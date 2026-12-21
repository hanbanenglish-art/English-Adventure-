package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.LearningWordItem
import com.englishadventure.domain.grading.TextNormalizer
import com.englishadventure.domain.model.SkillType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressTab(
    uiState: MainUiState,
    onSetFilter: (ProgressFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onJumpToChapter: (String) -> Unit
) {
    val allWords = uiState.words
    val startedCount = allWords.count { it.overallStatus != "NEW" }
    val masteredCount = allWords.count { it.overallStatus.startsWith("MASTERED") }
    val dueCount = uiState.dueWords.size
    val overallFraction = if (allWords.isNotEmpty()) startedCount.toFloat() / allWords.size.toFloat() else 0f

    val testReviews = uiState.recentReviews.filter { it.sourceType == "TEST" }
    val accuracyPct = if (testReviews.isNotEmpty()) {
        val correct = testReviews.count { it.outcome == "CORRECT" }
        "${(correct * 100) / testReviews.size}%"
    } else "—"

    val query = uiState.progressSearchQuery.trim()
    val normQueryEn = TextNormalizer.normalize(query, "en")
    val normQueryAr = TextNormalizer.normalize(query, "ar")

    val filteredWords = remember(allWords, uiState.progressFilter, query, uiState.currentTimeMs) {
        val byFilter = when (uiState.progressFilter) {
            ProgressFilter.ALL -> allWords
            ProgressFilter.DUE -> allWords.filter { it.nextDueAtMs == null || it.nextDueAtMs <= uiState.currentTimeMs }
            ProgressFilter.NEEDS_WORK -> allWords.filter { it.overallStatus == "NEEDS_REINFORCEMENT" }
            ProgressFilter.MASTERED -> allWords.filter { it.overallStatus.startsWith("MASTERED") }
        }
        if (query.isEmpty()) byFilter
        else byFilter.filter { w ->
            w.surfaceForm.lowercase().contains(normQueryEn) ||
                TextNormalizer.normalize(w.primaryTranslation, "ar").contains(normQueryAr) ||
                (w.pronunciationAr != null && TextNormalizer.normalize(w.pronunciationAr, "ar").contains(normQueryAr))
        }
    }

    var expandedSenseId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Overall Progress Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.overall_progress_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.words_started_format, startedCount, allWords.size),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    LinearProgressIndicator(
                        progress = { overallFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    )
                }
            }
        }

        // 2x2 Summary Metrics
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip(
                        label = stringResource(R.string.due_count_label),
                        value = "$dueCount",
                        highlight = dueCount > 0,
                        modifier = Modifier.weight(1f)
                    )
                    MetricChip(
                        label = stringResource(R.string.learned_count_label),
                        value = "$startedCount",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip(
                        label = stringResource(R.string.mastered_count_label),
                        value = "$masteredCount",
                        modifier = Modifier.weight(1f)
                    )
                    MetricChip(
                        label = stringResource(R.string.accuracy_label),
                        value = accuracyPct,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Horizontal 35-Chapter Quick Progress Strip
        if (uiState.chapterSummaries.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.chapters_strip_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.chapterSummaries, key = { it.unitId }) { ch ->
                            val isSelected = uiState.selectedUnitId == ch.unitId
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                onClick = { onJumpToChapter(ch.unitId) },
                                modifier = Modifier.height(64.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${ch.orderIndex}. ${ch.titleAr}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ch.startedWords}/${ch.totalWords}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search field
        item {
            OutlinedTextField(
                value = uiState.progressSearchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_words_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.progressSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.close_sheet))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progress_search_input")
            )
        }

        // Filter Chips
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    ProgressFilter.ALL to stringResource(R.string.filter_all),
                    ProgressFilter.DUE to stringResource(R.string.filter_due),
                    ProgressFilter.NEEDS_WORK to stringResource(R.string.filter_needs_work),
                    ProgressFilter.MASTERED to stringResource(R.string.filter_mastered)
                ).forEach { (f, label) ->
                    FilterChip(
                        selected = uiState.progressFilter == f,
                        onClick = { onSetFilter(f) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("progress_filter_${f.name.lowercase()}")
                    )
                }
            }
        }

        // Word List (capped cleanly via LazyColumn — fast even with 700 items!)
        if (filteredWords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Search,
                    message = stringResource(R.string.no_search_results)
                )
            }
        } else {
            items(filteredWords, key = { it.senseId }) { word ->
                val expanded = expandedSenseId == word.senseId
                WordProgressCard(
                    word = word,
                    nowMs = uiState.currentTimeMs,
                    expanded = expanded,
                    onToggleExpand = {
                        expandedSenseId = if (expanded) null else word.senseId
                    }
                )
            }
        }

        // Recent Activity History
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        if (uiState.recentReviews.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.no_reviews_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(uiState.recentReviews.take(10), key = { it.eventId }) { ev ->
                val sourceLabel = when (ev.sourceType) {
                    "TEST" -> stringResource(R.string.source_test)
                    "FLASHCARD" -> stringResource(R.string.source_flashcard)
                    "GAME" -> stringResource(R.string.source_game)
                    else -> ev.sourceType
                }
                val wordLabel = allWords.firstOrNull { it.senseId == ev.senseId }?.surfaceForm ?: ev.senseId
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            StatusPill(
                                text = sourceLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LtrText(
                                text = wordLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (ev.outcome == "CORRECT" || ev.outcome == "SELF_GOOD") "✓" else "✕",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (ev.outcome == "CORRECT" || ev.outcome == "SELF_GOOD") MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Clean Attribution Footer
        item {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.offline_scope_note),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.book_attribution),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun WordProgressCard(
    word: LearningWordItem,
    nowMs: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val isDue = word.nextDueAtMs == null || word.nextDueAtMs <= nowMs
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleExpand)
            .testTag("progress_word_${word.senseId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LtrText(
                            text = word.surfaceForm,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!word.pronunciationAr.isNullOrBlank()) {
                            Text(
                                text = word.pronunciationAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = "${word.primaryTranslation} · ${stringResource(R.string.chapter_badge_format, word.unitOrderIndex)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    text = if (isDue) stringResource(R.string.due_now_badge) else overallStatusLabelAr(word.overallStatus),
                    containerColor = if (word.overallStatus.startsWith("MASTERED")) MaterialTheme.colorScheme.tertiaryContainer
                    else if (isDue) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (word.overallStatus.startsWith("MASTERED")) MaterialTheme.colorScheme.onTertiaryContainer
                    else if (isDue) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    Text(
                        text = stringResource(R.string.skills_section_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    val sixSkills = listOf(
                        SkillType.VISUAL_RECOGNITION to stringResource(R.string.skill_visual),
                        SkillType.MEANING to stringResource(R.string.skill_meaning),
                        SkillType.LISTENING to stringResource(R.string.skill_listening),
                        SkillType.PRONUNCIATION to stringResource(R.string.skill_pronunciation),
                        SkillType.SENTENCE_USAGE to stringResource(R.string.skill_sentence_use),
                        SkillType.RECALL to stringResource(R.string.skill_recall)
                    )
                    sixSkills.forEach { (skill, label) ->
                        val st = word.skills[skill]?.skillState
                            ?: if (skill == SkillType.SENTENCE_USAGE) "NOT_AVAILABLE" else "NOT_ASSESSED"
                        val stateText = when {
                            skill == SkillType.SENTENCE_USAGE -> stringResource(R.string.state_deferred_v1)
                            st == "MASTERED" -> stringResource(R.string.state_mastered)
                            st == "IN_PROGRESS" -> stringResource(R.string.state_in_progress)
                            st == "NEEDS_REINFORCEMENT" -> stringResource(R.string.state_needs_reinforcement)
                            st == "NOT_AVAILABLE" -> stringResource(R.string.state_not_available)
                            else -> stringResource(R.string.state_not_assessed)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = stateText,
                                style = MaterialTheme.typography.labelMedium,
                                color = when (st) {
                                    "MASTERED" -> MaterialTheme.colorScheme.tertiary
                                    "NEEDS_REINFORCEMENT" -> MaterialTheme.colorScheme.error
                                    "IN_PROGRESS" -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${stringResource(R.string.next_review_label)}: ${formatRelativeDue(word.nextDueAtMs, nowMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${stringResource(R.string.repetitions_label)}: ${word.repetitions}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
