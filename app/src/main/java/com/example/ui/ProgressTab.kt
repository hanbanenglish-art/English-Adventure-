package com.example.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.ReviewEventEntity
import com.example.data.repository.LearningWordItem
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.englishadventure.domain.model.SkillState
import com.englishadventure.domain.model.SkillType
import com.englishadventure.domain.model.SourceType

@Composable
fun ProgressTab(
    words: List<LearningWordItem>,
    recentReviews: List<ReviewEventEntity>,
    currentTimeMs: Long,
    selectedFilter: ProgressFilter,
    onSelectFilter: (ProgressFilter) -> Unit
) {
    val dueCount = words.count { it.nextDueAtMs == null || it.nextDueAtMs <= currentTimeMs }
    val masteredCount = words.count { it.overallStatus == "MASTERED" || it.overallStatus == "MASTERED_PARTIAL" }
    val inProgressCount = words.count { it.overallStatus == "IN_PROGRESS" || it.overallStatus == "REVIEWING" || it.overallStatus == "NEEDS_REINFORCEMENT" }
    val newCount = words.count { it.overallStatus == "NEW" }

    val testEvents = recentReviews.filter { it.sourceType == SourceType.TEST.name }
    val gameEvents = recentReviews.filter { it.sourceType == SourceType.GAME.name }
    val accuracyPct = if (testEvents.isNotEmpty()) {
        val correct = testEvents.count { it.outcome == "CORRECT" }
        "${(correct * 100) / testEvents.size}%"
    } else "—"

    val filteredWords = when (selectedFilter) {
        ProgressFilter.ALL -> words
        ProgressFilter.DUE -> words.filter { it.nextDueAtMs == null || it.nextDueAtMs <= currentTimeMs }
        ProgressFilter.NEEDS_WORK -> words.filter { it.overallStatus == "NEEDS_REINFORCEMENT" || it.lapses > 0 }
        ProgressFilter.MASTERED -> words.filter { it.overallStatus == "MASTERED" || it.overallStatus == "MASTERED_PARTIAL" }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DemoHeaderBanner() }

        // Overview stats grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip(stringResource(R.string.due_count_label), "$dueCount", Modifier.weight(1f))
                    MetricChip(stringResource(R.string.learned_count_label), "$inProgressCount", Modifier.weight(1f))
                    MetricChip(stringResource(R.string.mastered_count_label), "$masteredCount", Modifier.weight(1f))
                    MetricChip(stringResource(R.string.new_count_label), "$newCount", Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip(stringResource(R.string.accuracy_label), accuracyPct, Modifier.weight(1f))
                    MetricChip(stringResource(R.string.games_played_label), "${gameEvents.size}", Modifier.weight(1f))
                    MetricChip(stringResource(R.string.total_events_label), "${recentReviews.size}", Modifier.weight(1f))
                }
                val progressFraction = if (words.isNotEmpty()) {
                    words.count { it.overallStatus != "NEW" }.toFloat() / words.size.toFloat()
                } else 0f
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    ProgressFilter.ALL to R.string.filter_all,
                    ProgressFilter.DUE to R.string.filter_due,
                    ProgressFilter.NEEDS_WORK to R.string.filter_needs_work,
                    ProgressFilter.MASTERED to R.string.filter_mastered
                ).forEach { (filter, labelRes) ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(stringResource(labelRes)) },
                        modifier = Modifier.testTag("progress_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        items(filteredWords, key = { it.senseId }) { word ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = word.surfaceForm,
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = PlusJakartaSansFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "${word.primaryTranslation} • ${word.contextLabelAr}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(status = word.overallStatus)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricChip(stringResource(R.string.repetitions_label), "${word.repetitions}", Modifier.weight(1f))
                        MetricChip(stringResource(R.string.ease_label), "%.2f".format(word.easeFactor), Modifier.weight(1f))
                        MetricChip(stringResource(R.string.interval_label), "%.1f".format(word.intervalDays), Modifier.weight(1f))
                        MetricChip(stringResource(R.string.next_review_label), formatNextDue(word.nextDueAtMs), Modifier.weight(1.3f))
                    }

                    Text(stringResource(R.string.skills_section_title), style = MaterialTheme.typography.labelLarge)
                    val skillLabels = listOf(
                        SkillType.VISUAL_RECOGNITION to R.string.skill_visual,
                        SkillType.MEANING to R.string.skill_meaning,
                        SkillType.LISTENING to R.string.skill_listening,
                        SkillType.PRONUNCIATION to R.string.skill_pronunciation,
                        SkillType.SENTENCE_USAGE to R.string.skill_sentence_use,
                        SkillType.RECALL to R.string.skill_recall
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for ((type, labelRes) in skillLabels) {
                            val entity = word.skills[type]
                            val stateText = if (type == SkillType.SENTENCE_USAGE) {
                                stringResource(R.string.state_deferred_v1)
                            } else {
                                localizeSkillState(entity?.skillState ?: SkillState.NOT_ASSESSED.name)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(stringResource(labelRes), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    stateText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (type == SkillType.SENTENCE_USAGE) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.history_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (recentReviews.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.no_reviews_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(recentReviews, key = { it.eventId }) { rev ->
                val sourceLabel = when (rev.sourceType) {
                    SourceType.TEST.name -> stringResource(R.string.source_test)
                    SourceType.GAME.name -> stringResource(R.string.source_game)
                    else -> stringResource(R.string.source_flashcard)
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$sourceLabel • ${rev.senseId} • ${rev.skillType}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${rev.outcome} (${rev.clockQuality})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "#${rev.originDeviceSeq}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
