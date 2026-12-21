package com.englishadventure.domain.srs

import com.englishadventure.domain.model.AnswerOutcome
import com.englishadventure.domain.model.BurstApplicationRecord
import com.englishadventure.domain.model.EvidenceChannel
import com.englishadventure.domain.model.ReviewEventRecord
import com.englishadventure.domain.model.SourceType
import com.englishadventure.domain.model.SrsConfig
import com.englishadventure.domain.model.SrsPhase
import com.englishadventure.domain.model.SrsRating
import com.englishadventure.domain.model.SrsScheduleState
import com.englishadventure.domain.time.TimeNormalizer
import java.security.MessageDigest
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

interface SrsScheduler {
    val algorithmId: String
    val algorithmVersion: Int

    fun replay(
        events: List<ReviewEventRecord>,
        activeHistoryEpoch: Long = 1L
    ): SrsScheduleState
}

/**
 * Strictly maps learning events to SRS eligibility and rating.
 * Non-qualifying sources (EXPOSURE, PRACTICE, GAME, SELF_REPORTED_PRONUNCIATION, AMBIGUOUS_VALID_SENSE)
 * NEVER mutate SRS state.
 */
object SrsEligibilityMapper {

    fun toEligibleRating(event: ReviewEventRecord): SrsRating? {
        val eligibleSource = when (event.evidenceChannel) {
            EvidenceChannel.EXPOSURE,
            EvidenceChannel.PRACTICE,
            EvidenceChannel.SELF_REPORTED_PRONUNCIATION -> false
            EvidenceChannel.OFFICIAL_ASSESSMENT,
            EvidenceChannel.ACTIVE_RECALL,
            EvidenceChannel.AUDIO_COMPREHENSION -> true
        }
        val sourceAllowed = when (event.sourceType) {
            SourceType.FLASHCARD,
            SourceType.TEST -> true
            SourceType.DRILL,
            SourceType.GAME,
            SourceType.VIEW -> false
        }
        if (!eligibleSource || !sourceAllowed) return null

        // Explicit rating on flashcards takes precedence unless outcome is ambiguous/non-grading.
        if (event.outcome == AnswerOutcome.AMBIGUOUS_VALID_SENSE) return null
        if (event.outcome == AnswerOutcome.WRONG || event.outcome == AnswerOutcome.WRONG_CONTEXT_SENSE) {
            return SrsRating.AGAIN
        }
        if (event.explicitRating != null) return event.explicitRating
        return when (event.outcome) {
            AnswerOutcome.CORRECT -> SrsRating.GOOD
            AnswerOutcome.SELF_GOOD -> SrsRating.GOOD
            AnswerOutcome.SELF_AGAIN -> SrsRating.AGAIN
            AnswerOutcome.WRONG,
            AnswerOutcome.WRONG_CONTEXT_SENSE -> SrsRating.AGAIN
            AnswerOutcome.AMBIGUOUS_VALID_SENSE -> null
        }
    }
}

/**
 * Groups events deterministically using an anchored window (`eventTime - burstStart <= burstWindowMs`)
 * so a burst always closes deterministically instead of chaining forever.
 */
internal object SrsBurstGrouper {

    data class EventBurst(
        val burstId: String,
        val anchorEffectiveMs: Long,
        val endEffectiveMs: Long,
        val appliedRating: SrsRating,
        val members: List<Pair<ReviewEventRecord, SrsRating>>
    ) {
        fun toAuditRecord(): BurstApplicationRecord = BurstApplicationRecord(
            burstId = burstId,
            anchorEffectiveMs = anchorEffectiveMs,
            endEffectiveMs = endEffectiveMs,
            appliedRating = appliedRating,
            memberEventIds = members.map { it.first.eventId }
        )
    }

    fun group(
        events: List<ReviewEventRecord>,
        activeHistoryEpoch: Long,
        burstWindowMs: Long
    ): List<EventBurst> {
        // Deduplicate by eventId AND (originDeviceId, originDeviceSeq) before canonical ordering.
        val byEventId = LinkedHashMap<String, ReviewEventRecord>()
        val seenOriginKeys = HashSet<Pair<String, Long>>()

        val preSorted = events
            .asSequence()
            .filter { it.historyEpoch == activeHistoryEpoch }
            .sortedWith(canonicalComparator())
            .toList()

        for (event in preSorted) {
            val originKey = event.originDeviceId to event.originDeviceSeq
            if (byEventId.containsKey(event.eventId) || !seenOriginKeys.add(originKey)) continue
            byEventId[event.eventId] = event
        }

        val eligible = byEventId.values.mapNotNull { ev ->
            val rating = SrsEligibilityMapper.toEligibleRating(ev)
            if (rating != null) ev to rating else null
        }
        if (eligible.isEmpty()) return emptyList()

        val bursts = mutableListOf<EventBurst>()
        var currentAnchorMs = eligible.first().first.effectiveReviewedAtMs
        var currentMembers = mutableListOf<Pair<ReviewEventRecord, SrsRating>>()

        fun flushBurst() {
            if (currentMembers.isEmpty()) return
            // Commutative resolution: lowest rating wins (AGAIN=1 beats HARD=2 beats GOOD=3 beats EASY=4).
            val minRating = currentMembers.minOf { it.second.value }
            val appliedRating = SrsRating.fromValue(minRating)
            val endMs = currentMembers.last().first.effectiveReviewedAtMs
            val firstEvent = currentMembers.first().first
            val memberIds = currentMembers.map { it.first.eventId }.sorted()
            val burstId = computeBurstId(
                profileId = firstEvent.localProfileId,
                pathId = firstEvent.pathId,
                senseId = firstEvent.senseId,
                scheduleGroup = firstEvent.scheduleGroup.name,
                anchorMs = currentAnchorMs,
                memberIds = memberIds
            )
            bursts += EventBurst(
                burstId = burstId,
                anchorEffectiveMs = currentAnchorMs,
                endEffectiveMs = endMs,
                appliedRating = appliedRating,
                members = currentMembers.toList()
            )
            currentMembers = mutableListOf()
        }

        for (pair in eligible) {
            val time = pair.first.effectiveReviewedAtMs
            if (currentMembers.isEmpty()) {
                currentAnchorMs = time
                currentMembers += pair
            } else if (time - currentAnchorMs <= burstWindowMs) {
                currentMembers += pair
            } else {
                flushBurst()
                currentAnchorMs = time
                currentMembers += pair
            }
        }
        flushBurst()
        return bursts
    }

    private fun canonicalComparator(): Comparator<ReviewEventRecord> =
        compareBy<ReviewEventRecord>(
            { it.effectiveReviewedAtMs },
            { it.originDeviceId },
            { it.originDeviceSeq },
            { it.eventId }
        )

    private fun computeBurstId(
        profileId: String,
        pathId: String,
        senseId: String,
        scheduleGroup: String,
        anchorMs: Long,
        memberIds: List<String>
    ): String {
        val raw = "$profileId|$pathId|$senseId|$scheduleGroup|$anchorMs|${memberIds.joinToString(",")}"
        return sha256Short(raw)
    }

    internal fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}

/**
 * Enhanced SM-2 scheduler implementing:
 * - Safe ease_floor & ease_ceiling bounds
 * - Conservative repeated HARD progression in LEARNING/RELEARNING without graduating
 * - Preservation of preLapseIntervalDays across the entire RELEARNING cycle
 * - Early review interpolation preventing interval farming
 * - Late review bounded overdue credit
 * - Order-independent, idempotent full replay from frozen ReviewEventRecord history
 */
class Sm2Scheduler(private val config: SrsConfig = SrsConfig()) : SrsScheduler {

    override val algorithmId: String = config.algorithmId
    override val algorithmVersion: Int = config.algorithmVersion

    override fun replay(
        events: List<ReviewEventRecord>,
        activeHistoryEpoch: Long
    ): SrsScheduleState {
        val bursts = SrsBurstGrouper.group(
            events = events,
            activeHistoryEpoch = activeHistoryEpoch,
            burstWindowMs = config.burstWindowMs
        )

        var state = SrsScheduleState(easeFactor = config.defaultEase)
        val appliedBurstIds = HashSet<String>()
        val auditHistory = mutableListOf<BurstApplicationRecord>()

        for (burst in bursts) {
            // Strict idempotency guard: never apply the same burstId twice.
            if (!appliedBurstIds.add(burst.burstId)) continue
            state = applyBurst(state, burst)
            auditHistory += burst.toAuditRecord()
        }

        val digestInput = buildString {
            append(algorithmId).append(':').append(algorithmVersion).append('|')
            append(activeHistoryEpoch).append('|')
            auditHistory.forEach {
                append(it.burstId).append(':').append(it.appliedRating.value).append(';')
            }
        }

        return state.copy(
            appliedBurstHistory = auditHistory,
            recomputedDigest = SrsBurstGrouper.sha256Short(digestInput)
        )
    }

    private fun applyBurst(
        current: SrsScheduleState,
        burst: SrsBurstGrouper.EventBurst
    ): SrsScheduleState {
        val eventTimeMs = burst.anchorEffectiveMs
        val rating = burst.appliedRating
        val prevTimeMs = current.lastEffectiveReviewedAtMs

        val rawElapsedDays = if (prevTimeMs != null) {
            (eventTimeMs - prevTimeMs).coerceAtLeast(0L) / TimeNormalizer.MILLIS_PER_DAY.toDouble()
        } else {
            0.0
        }
        val wasElapsedClamped = rawElapsedDays > config.maxElapsedCapDays
        val elapsedDays = rawElapsedDays.coerceIn(0.0, config.maxElapsedCapDays)
        val clampedCount = current.elapsedClampedCount + if (wasElapsedClamped) 1 else 0

        val updated = when (current.phase) {
            SrsPhase.NEW -> applyFromNew(current, rating, eventTimeMs)
            SrsPhase.LEARNING,
            SrsPhase.RELEARNING -> applyFromLearningOrRelearning(current, rating, eventTimeMs)
            SrsPhase.REVIEW -> applyFromReview(current, rating, eventTimeMs, elapsedDays)
        }

        return updated.copy(
            lastEffectiveReviewedAtMs = eventTimeMs,
            lastAppliedBurstId = burst.burstId,
            elapsedClampedCount = clampedCount
        )
    }

    private fun applyFromNew(
        current: SrsScheduleState,
        rating: SrsRating,
        eventTimeMs: Long
    ): SrsScheduleState {
        return when (rating) {
            SrsRating.AGAIN -> {
                val intervalDays = minutesToDays(config.relearnStepMinutes)
                current.copy(
                    phase = SrsPhase.LEARNING,
                    repetitions = 0,
                    lapses = current.lapses, // Never graduated -> NOT a lapse
                    easeFactor = current.easeFactor, // Do not penalize EF on unseen word
                    intervalDays = round2(intervalDays),
                    relearnSuccessCount = 0,
                    hardStepCount = 0,
                    nextDueAtMs = eventTimeMs + config.relearnStepMinutes * TimeNormalizer.MILLIS_PER_MINUTE
                )
            }
            SrsRating.HARD -> {
                val intervalDays = round2(config.firstHardDays)
                current.copy(
                    phase = SrsPhase.REVIEW,
                    repetitions = 1,
                    intervalDays = intervalDays,
                    easeFactor = clampEase(current.easeFactor + config.deltaEfHard),
                    relearnSuccessCount = 0,
                    hardStepCount = 0,
                    nextDueAtMs = eventTimeMs + daysToMillis(intervalDays)
                )
            }
            SrsRating.GOOD -> {
                val intervalDays = round2(config.firstGoodDays)
                current.copy(
                    phase = SrsPhase.REVIEW,
                    repetitions = 1,
                    intervalDays = intervalDays,
                    easeFactor = clampEase(current.easeFactor + config.deltaEfGood),
                    relearnSuccessCount = 0,
                    hardStepCount = 0,
                    nextDueAtMs = eventTimeMs + daysToMillis(intervalDays)
                )
            }
            SrsRating.EASY -> {
                val intervalDays = round2(config.firstEasyDays)
                current.copy(
                    phase = SrsPhase.REVIEW,
                    repetitions = 1,
                    intervalDays = intervalDays,
                    easeFactor = clampEase(current.easeFactor + config.deltaEfEasy),
                    relearnSuccessCount = 0,
                    hardStepCount = 0,
                    nextDueAtMs = eventTimeMs + daysToMillis(intervalDays)
                )
            }
        }
    }

    private fun applyFromLearningOrRelearning(
        current: SrsScheduleState,
        rating: SrsRating,
        eventTimeMs: Long
    ): SrsScheduleState {
        val isRelearning = current.phase == SrsPhase.RELEARNING
        // Preserve preLapseIntervalDays throughout the entire RELEARNING cycle.
        val preservedPreLapse = if (isRelearning) current.preLapseIntervalDays else 0.0

        return when (rating) {
            SrsRating.AGAIN -> {
                val intervalDays = round2(minutesToDays(config.relearnStepMinutes))
                current.copy(
                    phase = current.phase,
                    repetitions = 0,
                    lapses = current.lapses, // Already counted on entry to RELEARNING
                    preLapseIntervalDays = preservedPreLapse,
                    relearnSuccessCount = 0,
                    hardStepCount = 0,
                    intervalDays = intervalDays,
                    nextDueAtMs = eventTimeMs + config.relearnStepMinutes * TimeNormalizer.MILLIS_PER_MINUTE
                )
            }
            SrsRating.HARD -> {
                // Repeated HARD escalates conservatively up to hardLearningCapMinutes and NEVER graduates.
                val nextHardCount = current.hardStepCount + 1
                val factor = 2.0.pow((nextHardCount - 1).coerceAtMost(5))
                val rawMinutes = (config.hardLearningBaseMinutes * factor).roundToLong()
                val stepMinutes = min(config.hardLearningCapMinutes, maxOf(config.relearnStepMinutes, rawMinutes))
                val intervalDays = round2(minutesToDays(stepMinutes))
                current.copy(
                    phase = current.phase,
                    repetitions = 0,
                    preLapseIntervalDays = preservedPreLapse,
                    relearnSuccessCount = current.relearnSuccessCount,
                    hardStepCount = nextHardCount,
                    intervalDays = intervalDays,
                    nextDueAtMs = eventTimeMs + stepMinutes * TimeNormalizer.MILLIS_PER_MINUTE
                )
            }
            SrsRating.GOOD, SrsRating.EASY -> {
                val nextSuccessCount = current.relearnSuccessCount + 1
                if (nextSuccessCount < config.relearnRequiredSuccesses) {
                    val stepMinutes = config.relearnStepMinutes * 2L
                    current.copy(
                        phase = current.phase,
                        preLapseIntervalDays = preservedPreLapse,
                        relearnSuccessCount = nextSuccessCount,
                        hardStepCount = 0,
                        intervalDays = round2(minutesToDays(stepMinutes)),
                        nextDueAtMs = eventTimeMs + stepMinutes * TimeNormalizer.MILLIS_PER_MINUTE
                    )
                } else {
                    val graduatedInterval = if (isRelearning) {
                        val base = (preservedPreLapse * config.lapseIntervalMultiplier)
                            .coerceAtLeast(config.minPostLapseDays)
                        val adjusted = if (rating == SrsRating.EASY) {
                            base * config.easyBonusMultiplier
                        } else {
                            base
                        }
                        round2(adjusted.coerceIn(config.minPostLapseDays, config.maxIntervalDays))
                    } else {
                        val base = if (rating == SrsRating.EASY) config.firstEasyDays else config.firstGoodDays
                        round2(base.coerceIn(1.0, config.maxIntervalDays))
                    }
                    val nextEf = if (rating == SrsRating.EASY) {
                        clampEase(current.easeFactor + config.deltaEfEasy)
                    } else {
                        current.easeFactor
                    }
                    current.copy(
                        phase = SrsPhase.REVIEW,
                        repetitions = 1,
                        easeFactor = nextEf,
                        intervalDays = graduatedInterval,
                        preLapseIntervalDays = 0.0, // Cleared only upon graduation back to REVIEW
                        relearnSuccessCount = 0,
                        hardStepCount = 0,
                        nextDueAtMs = eventTimeMs + daysToMillis(graduatedInterval)
                    )
                }
            }
        }
    }

    private fun applyFromReview(
        current: SrsScheduleState,
        rating: SrsRating,
        eventTimeMs: Long,
        elapsedDays: Double
    ): SrsScheduleState {
        if (rating == SrsRating.AGAIN) {
            val stepDays = round2(minutesToDays(config.relearnStepMinutes))
            return current.copy(
                phase = SrsPhase.RELEARNING,
                repetitions = 0,
                lapses = current.lapses + 1,
                easeFactor = clampEase(current.easeFactor + config.deltaEfAgain),
                preLapseIntervalDays = current.intervalDays,
                intervalDays = stepDays,
                relearnSuccessCount = 0,
                hardStepCount = 0,
                nextDueAtMs = eventTimeMs + config.relearnStepMinutes * TimeNormalizer.MILLIS_PER_MINUTE
            )
        }

        val scheduledInterval = current.intervalDays.coerceAtLeast(1.0)
        val isEarlyReview = elapsedDays < scheduledInterval
        val earlyRatio = if (isEarlyReview) {
            (elapsedDays / scheduledInterval).coerceIn(0.0, 1.0)
        } else {
            1.0
        }

        val overdue = if (!isEarlyReview) {
            (elapsedDays - scheduledInterval).coerceAtMost(scheduledInterval * config.lateCreditCapRatio)
        } else {
            0.0
        }
        val lateFactor = when (rating) {
            SrsRating.HARD -> config.lateCreditFactorHard
            SrsRating.GOOD -> config.lateCreditFactorGood
            SrsRating.EASY -> config.lateCreditFactorEasy
            SrsRating.AGAIN -> 0.0
        }
        val effectiveBase = scheduledInterval + overdue * lateFactor

        val fullNextInterval = when {
            current.repetitions == 1 && rating == SrsRating.GOOD ->
                maxOf(config.secondGoodDays, effectiveBase)
            current.repetitions == 1 && rating == SrsRating.HARD ->
                maxOf(config.firstHardDays, effectiveBase * config.hardReviewMultiplier)
            current.repetitions == 1 && rating == SrsRating.EASY ->
                maxOf(config.firstEasyDays, effectiveBase * current.easeFactor * config.easyBonusMultiplier)
            rating == SrsRating.HARD ->
                effectiveBase * config.hardReviewMultiplier
            rating == SrsRating.GOOD ->
                effectiveBase * current.easeFactor
            else -> // EASY
                effectiveBase * current.easeFactor * config.easyBonusMultiplier
        }.coerceIn(1.0, config.maxIntervalDays)

        // Exact executable early review formula: interpolate growth conservatively by elapsed/scheduled ratio.
        val nextIntervalDays = if (isEarlyReview) {
            round2(
                (scheduledInterval + (fullNextInterval - scheduledInterval) * earlyRatio)
                    .coerceIn(scheduledInterval, config.maxIntervalDays)
            )
        } else {
            round2(fullNextInterval)
        }

        val efDelta = when (rating) {
            SrsRating.HARD -> config.deltaEfHard
            SrsRating.GOOD -> config.deltaEfGood
            SrsRating.EASY -> config.deltaEfEasy
            SrsRating.AGAIN -> config.deltaEfAgain
        }
        val scaledEfDelta = if (isEarlyReview) efDelta * earlyRatio else efDelta
        val nextEf = clampEase(current.easeFactor + scaledEfDelta)

        return current.copy(
            phase = SrsPhase.REVIEW,
            repetitions = current.repetitions + 1,
            easeFactor = nextEf,
            intervalDays = nextIntervalDays,
            relearnSuccessCount = 0,
            hardStepCount = 0,
            nextDueAtMs = eventTimeMs + daysToMillis(nextIntervalDays)
        )
    }

    private fun clampEase(value: Double): Double =
        round2(value.coerceIn(config.easeFloor, config.easeCeiling))

    private fun minutesToDays(minutes: Long): Double = minutes / 1440.0

    private fun daysToMillis(days: Double): Long =
        (days * TimeNormalizer.MILLIS_PER_DAY).roundToLong()

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
