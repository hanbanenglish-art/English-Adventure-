package com.englishadventure.domain.srs

import com.englishadventure.domain.model.AnswerOutcome
import com.englishadventure.domain.model.ClockQuality
import com.englishadventure.domain.model.EvidenceChannel
import com.englishadventure.domain.model.ReviewEventRecord
import com.englishadventure.domain.model.ScheduleGroup
import com.englishadventure.domain.model.SkillType
import com.englishadventure.domain.model.SourceType
import com.englishadventure.domain.model.SrsConfig
import com.englishadventure.domain.model.SrsPhase
import com.englishadventure.domain.model.SrsRating
import com.englishadventure.domain.time.TimeNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Sm2SchedulerTest {

    private val config = SrsConfig()
    private val scheduler = Sm2Scheduler(config)
    private val t0 = 1_700_000_000_000L
    private val dayMs = TimeNormalizer.MILLIS_PER_DAY
    private val minMs = TimeNormalizer.MILLIS_PER_MINUTE

    private fun ev(
        id: String,
        atMs: Long,
        outcome: AnswerOutcome = AnswerOutcome.CORRECT,
        rating: SrsRating? = null,
        channel: EvidenceChannel = EvidenceChannel.ACTIVE_RECALL,
        source: SourceType = SourceType.TEST,
        device: String = "dev-a",
        seq: Long = id.hashCode().toLong(),
        epoch: Long = 1L
    ): ReviewEventRecord = ReviewEventRecord(
        eventId = id,
        localProfileId = "p1",
        pathId = "path-en-ar",
        senseId = "sense_bank_finance",
        lexemeId = "lex_en_bank",
        skillType = SkillType.RECALL,
        scheduleGroup = ScheduleGroup.PRODUCTION_RECALL,
        evidenceChannel = channel,
        sourceType = source,
        outcome = outcome,
        explicitRating = rating,
        rawClientWallTimeMs = atMs,
        clockOffsetSnapshotMs = 0L,
        effectiveReviewedAtMs = atMs,
        clockQuality = ClockQuality.UNVERIFIED_OFFLINE,
        hasSyncedOffset = false,
        originDeviceId = device,
        originDeviceSeq = seq,
        historyEpoch = epoch
    )

    @Test
    fun newWordAgain_entersLearningWithoutLapseOrEaseDrop() {
        val state = scheduler.replay(
            listOf(ev("e1", t0, outcome = AnswerOutcome.WRONG, rating = SrsRating.AGAIN, seq = 1))
        )
        assertEquals(SrsPhase.LEARNING, state.phase)
        assertEquals(0, state.repetitions)
        assertEquals(0, state.lapses)
        assertEquals(config.defaultEase, state.easeFactor, 0.001)
        assertEquals(t0 + config.relearnStepMinutes * minMs, state.nextDueAtMs)
    }

    @Test
    fun repeatedHardInLearningAndRelearning_escalatesConservativelyWithoutGraduating() {
        // LEARNING: AGAIN -> HARD -> HARD -> HARD
        val learning = scheduler.replay(
            listOf(
                ev("e1", t0, outcome = AnswerOutcome.WRONG, seq = 1),
                ev("e2", t0 + 30 * minMs, rating = SrsRating.HARD, source = SourceType.FLASHCARD, seq = 2),
                ev("e3", t0 + 60 * minMs, rating = SrsRating.HARD, source = SourceType.FLASHCARD, seq = 3),
                ev("e4", t0 + 120 * minMs, rating = SrsRating.HARD, source = SourceType.FLASHCARD, seq = 4)
            )
        )
        assertEquals(SrsPhase.LEARNING, learning.phase)
        assertEquals(0, learning.repetitions)
        assertEquals(3, learning.hardStepCount)
        assertEquals(t0 + 120 * minMs + 60 * minMs, learning.nextDueAtMs) // 15 -> 30 -> 60 min

        // RELEARNING: graduate -> build 20d interval -> AGAIN -> HARD -> HARD preserves preLapseIntervalDays
        val relearn = scheduler.replay(
            listOf(
                ev("r1", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 1),
                ev("r2", t0 + 1 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 2), // -> 4d
                ev("r3", t0 + 5 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 3), // -> 10d
                ev("r4", t0 + 15 * dayMs, outcome = AnswerOutcome.WRONG, seq = 4), // lapse! pre=10d
                ev("r5", t0 + 15 * dayMs + 30 * minMs, rating = SrsRating.HARD, source = SourceType.FLASHCARD, seq = 5),
                ev("r6", t0 + 15 * dayMs + 90 * minMs, rating = SrsRating.HARD, source = SourceType.FLASHCARD, seq = 6)
            )
        )
        assertEquals(SrsPhase.RELEARNING, relearn.phase)
        assertEquals(1, relearn.lapses)
        assertEquals(10.0, relearn.preLapseIntervalDays, 0.01)

        // Graduate from RELEARNING after repeated HARD steps -> should use preserved 10d * 0.5 = 5d!
        val graduated = scheduler.replay(
            listOf(
                ev("r1", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 1),
                ev("r2", t0 + 1 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 2),
                ev("r3", t0 + 5 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 3),
                ev("r4", t0 + 15 * dayMs, outcome = AnswerOutcome.WRONG, seq = 4),
                ev("r5", t0 + 15 * dayMs + 30 * minMs, rating = SrsRating.HARD, source = SourceType.FLASHCARD, seq = 5),
                ev("r6", t0 + 15 * dayMs + 90 * minMs, rating = SrsRating.HARD, source = SourceType.FLASHCARD, seq = 6),
                ev("r7", t0 + 15 * dayMs + 180 * minMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 7)
            )
        )
        assertEquals(SrsPhase.REVIEW, graduated.phase)
        assertEquals(1, graduated.repetitions)
        assertEquals(1, graduated.lapses)
        assertEquals(5.0, graduated.intervalDays, 0.01)
        assertEquals(0.0, graduated.preLapseIntervalDays, 0.001) // cleared upon graduation
    }

    @Test
    fun relearning_multipleAgainInsideRelearning_preservesPreLapseAndCountsSingleLapse() {
        val state = scheduler.replay(
            listOf(
                ev("e1", t0, rating = SrsRating.EASY, source = SourceType.FLASHCARD, seq = 1), // 4d
                ev("e2", t0 + 4 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 2), // 10.6d
                ev("e3", t0 + 15 * dayMs, outcome = AnswerOutcome.WRONG, seq = 3), // lapse #1
                ev("e4", t0 + 15 * dayMs + 20 * minMs, outcome = AnswerOutcome.WRONG, seq = 4), // still RELEARNING
                ev("e5", t0 + 15 * dayMs + 40 * minMs, outcome = AnswerOutcome.WRONG_CONTEXT_SENSE, seq = 5)
            )
        )
        assertEquals(SrsPhase.RELEARNING, state.phase)
        assertEquals(1, state.lapses)
        assertTrue(state.preLapseIntervalDays >= 4.0)
    }

    @Test
    fun repeatedAgainInReview_clampsEaseAtEaseFloor() {
        val events = mutableListOf<ReviewEventRecord>()
        var seq = 1L
        var now = t0
        repeat(12) {
            events += ev("g$seq", now, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = seq++)
            now += 2 * dayMs
            events += ev("a$seq", now, outcome = AnswerOutcome.WRONG, seq = seq++)
            now += 30 * minMs
        }
        val state = scheduler.replay(events)
        assertTrue("Expected EF >= ${config.easeFloor} but was ${state.easeFactor}", state.easeFactor >= config.easeFloor)
    }

    @Test
    fun lateSuccessfulReview_appliesBoundedOverdueCredit() {
        val state = scheduler.replay(
            listOf(
                ev("e1", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 1), // 1d
                ev("e2", t0 + 1 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 2), // 4d
                ev("e3", t0 + 5 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 3), // 10d
                // Scheduled at +15d, reviewed late at +65d (50d overdue; capped at 2*10=20d * 0.5 = 10d bonus)
                ev("e4", t0 + 65 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 4)
            )
        )
        // base = 10 + 10 = 20, next = 20 * 2.5 = 50.0
        assertEquals(50.0, state.intervalDays, 0.05)
    }

    @Test
    fun repeatedEarlyReviews_preventIntervalFarming() {
        // After reaching 10d interval, reviewing repeatedly every 1 hour should NOT explode interval.
        val events = listOf(
            ev("e1", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 1), // 1d
            ev("e2", t0 + 1 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 2), // 4d
            ev("e3", t0 + 5 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 3), // 10d
            ev("e4", t0 + 5 * dayMs + 60 * minMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 4),
            ev("e5", t0 + 5 * dayMs + 120 * minMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 5),
            ev("e6", t0 + 5 * dayMs + 180 * minMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 6)
        )
        val state = scheduler.replay(events)
        assertTrue("Expected conservative early interval <= 12d, got ${state.intervalDays}", state.intervalDays <= 12.0)
    }

    @Test
    fun burstCommutativity_successSuccess_successFail_failFail_areOrderIndependent() {
        // Success + Success within burst window -> single GOOD advance, no double boost
        val ss1 = scheduler.replay(
            listOf(
                ev("a1", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, device = "dev-a", seq = 1),
                ev("b1", t0 + 5 * minMs, rating = SrsRating.EASY, source = SourceType.FLASHCARD, device = "dev-b", seq = 1)
            )
        )
        val ss2 = scheduler.replay(
            listOf(
                ev("b1", t0 + 5 * minMs, rating = SrsRating.EASY, source = SourceType.FLASHCARD, device = "dev-b", seq = 1),
                ev("a1", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, device = "dev-a", seq = 1)
            )
        )
        assertEquals(ss1.recomputedDigest, ss2.recomputedDigest)
        assertEquals(1, ss1.repetitions) // NOT 2!
        assertEquals(config.firstGoodDays, ss1.intervalDays, 0.01) // MIN(GOOD, EASY) = GOOD
        assertEquals(1, ss1.appliedBurstHistory.size)
        assertEquals(2, ss1.appliedBurstHistory.first().memberEventIds.size)

        // Success + Fail within burst window -> AGAIN wins regardless of arrival order
        val sf1 = scheduler.replay(
            listOf(
                ev("g0", t0 - 2 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, device = "dev-a", seq = 0),
                ev("a2", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, device = "dev-a", seq = 1),
                ev("b2", t0 + 8 * minMs, outcome = AnswerOutcome.WRONG_CONTEXT_SENSE, device = "dev-b", seq = 1)
            )
        )
        val sf2 = scheduler.replay(
            listOf(
                ev("b2", t0 + 8 * minMs, outcome = AnswerOutcome.WRONG_CONTEXT_SENSE, device = "dev-b", seq = 1),
                ev("g0", t0 - 2 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, device = "dev-a", seq = 0),
                ev("a2", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, device = "dev-a", seq = 1)
            )
        )
        assertEquals(sf1.recomputedDigest, sf2.recomputedDigest)
        assertEquals(SrsPhase.RELEARNING, sf1.phase)
        assertEquals(1, sf1.lapses)

        // Fail + Fail within burst window -> counted as ONE lapse, single EF drop
        val ff = scheduler.replay(
            listOf(
                ev("g0", t0 - 2 * dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, device = "dev-a", seq = 0),
                ev("f1", t0, outcome = AnswerOutcome.WRONG, device = "dev-a", seq = 1),
                ev("f2", t0 + 4 * minMs, outcome = AnswerOutcome.WRONG, device = "dev-b", seq = 1)
            )
        )
        assertEquals(1, ff.lapses)
        assertEquals(config.defaultEase + config.deltaEfAgain, ff.easeFactor, 0.001)
    }

    @Test
    fun burstWindow_closesByAnchorTimeAndDoesNotChainIndefinitely() {
        // 3 events spaced 10 minutes apart with 15 min window:
        // e1 at 0m (anchor=0m), e2 at 10m (in burst 1), e3 at 20m (>15m from anchor -> burst 2!)
        val state = scheduler.replay(
            listOf(
                ev("e1", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 1),
                ev("e2", t0 + 10 * minMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 2),
                ev("e3", t0 + 20 * minMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 3)
            )
        )
        assertEquals(2, state.appliedBurstHistory.size)
        assertNotNull(state.lastAppliedBurstId)
    }

    @Test
    fun idempotency_duplicateEventsAndReplayingSameBurstGiveExactSameState() {
        val e1 = ev("dup-1", t0, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, device = "dev-a", seq = 1)
        val e1SameOrigin = ev("dup-2", t0, rating = SrsRating.EASY, source = SourceType.FLASHCARD, device = "dev-a", seq = 1)
        val single = scheduler.replay(listOf(e1))
        val duplicated = scheduler.replay(listOf(e1, e1, e1SameOrigin))
        assertEquals(single.repetitions, duplicated.repetitions)
        assertEquals(single.intervalDays, duplicated.intervalDays, 0.001)
        assertEquals(single.recomputedDigest, duplicated.recomputedDigest)
        assertEquals(1, duplicated.appliedBurstHistory.size)
    }

    @Test
    fun ineligibleSources_andPriorEpochEvents_neverMutateSrs() {
        val state = scheduler.replay(
            listOf(
                ev("v1", t0, channel = EvidenceChannel.EXPOSURE, source = SourceType.VIEW, seq = 1),
                ev("p1", t0 + 1 * minMs, channel = EvidenceChannel.PRACTICE, source = SourceType.DRILL, seq = 2),
                ev("g1", t0 + 2 * minMs, channel = EvidenceChannel.PRACTICE, source = SourceType.GAME, seq = 3),
                ev("s1", t0 + 3 * minMs, channel = EvidenceChannel.SELF_REPORTED_PRONUNCIATION, source = SourceType.FLASHCARD, seq = 4),
                ev("a1", t0 + 4 * minMs, outcome = AnswerOutcome.AMBIGUOUS_VALID_SENSE, seq = 5),
                ev("old", t0 - dayMs, rating = SrsRating.GOOD, source = SourceType.FLASHCARD, seq = 6, epoch = 0L)
            ),
            activeHistoryEpoch = 1L
        )
        assertEquals(SrsPhase.NEW, state.phase)
        assertEquals(0, state.repetitions)
        assertEquals(0, state.appliedBurstHistory.size)
    }
}
