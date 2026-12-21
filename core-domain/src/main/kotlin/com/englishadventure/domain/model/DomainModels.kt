package com.englishadventure.domain.model

/**
 * Pure domain models for English Adventure.
 * Zero Android, Room, Compose, or Firebase dependencies.
 */
enum class TextDirection { LTR, RTL }

enum class SkillType {
    VISUAL_RECOGNITION,
    MEANING,
    LISTENING,
    PRONUNCIATION,
    SENTENCE_USAGE,
    RECALL
}

enum class SkillState {
    NOT_AVAILABLE,
    NOT_ASSESSED,
    IN_PROGRESS,
    MASTERED,
    NEEDS_REINFORCEMENT
}

enum class OverallWordStatus {
    NEW,
    IN_PROGRESS,
    REVIEWING,
    MASTERED,
    MASTERED_PARTIAL,
    NEEDS_REINFORCEMENT
}

enum class VerificationLevel {
    ASSESSED,
    PRACTICE_ONLY,
    SELF_REPORTED,
    UNMEASURED
}

enum class ScheduleGroup {
    COMPREHENSION_VISUAL_MEANING,
    AUDIO_COMPREHENSION,
    PRODUCTION_RECALL
}

enum class EvidenceChannel {
    EXPOSURE,
    PRACTICE,
    OFFICIAL_ASSESSMENT,
    ACTIVE_RECALL,
    AUDIO_COMPREHENSION,
    SELF_REPORTED_PRONUNCIATION
}

enum class SourceType {
    FLASHCARD,
    DRILL,
    TEST,
    GAME,
    VIEW
}

enum class AnswerOutcome {
    CORRECT,
    WRONG,
    WRONG_CONTEXT_SENSE,
    AMBIGUOUS_VALID_SENSE,
    SELF_GOOD,
    SELF_AGAIN
}

enum class ContextMode {
    NO_CONTEXT_AMBIGUOUS,
    DISAMBIGUATED_SINGLE_SENSE,
    MULTI_SENSE_ACCEPTED
}

enum class SrsRating(val value: Int) {
    AGAIN(1),
    HARD(2),
    GOOD(3),
    EASY(4);

    companion object {
        fun fromValue(value: Int): SrsRating =
            entries.firstOrNull { it.value == value }
                ?: throw IllegalArgumentException("Unsupported SrsRating value: $value")
    }
}

enum class SrsPhase {
    NEW,
    LEARNING,
    REVIEW,
    RELEARNING
}

enum class ClockQuality {
    TRUSTED_SYNCED,
    UNVERIFIED_OFFLINE,
    ESTIMATED_SKEW_CLAMPED
}

/**
 * Snapshot of the device boot monotonic clock anchored to the last event captured in the SAME boot.
 * `elapsedRealtimeMs` MUST NEVER be compared across different `bootSessionId` values.
 */
data class BootClockAnchor(
    val bootSessionId: String,
    val lastElapsedRealtimeMs: Long,
    val lastEffectiveReviewedAtMs: Long,
    val lastRawWallTimeMs: Long
)

data class ClockInput(
    val rawWallTimeMs: Long,
    val elapsedRealtimeMs: Long,
    val bootSessionId: String,
    val hasSyncedOffset: Boolean,
    val serverClockOffsetMs: Long = 0L,
    val lastAnchor: BootClockAnchor? = null
)

data class NormalizedEventTime(
    val rawClientWallTimeMs: Long,
    val clockOffsetSnapshotMs: Long,
    val effectiveReviewedAtMs: Long,
    val clockQuality: ClockQuality,
    val hasSyncedOffset: Boolean,
    val isFrozen: Boolean = true,
    val skewReason: String? = null
)

data class ReviewEventRecord(
    val eventId: String,
    val localProfileId: String,
    val pathId: String,
    val senseId: String,
    val lexemeId: String,
    val skillType: SkillType,
    val scheduleGroup: ScheduleGroup,
    val evidenceChannel: EvidenceChannel,
    val sourceType: SourceType,
    val outcome: AnswerOutcome,
    val explicitRating: SrsRating? = null,
    val rawClientWallTimeMs: Long,
    val clockOffsetSnapshotMs: Long,
    val effectiveReviewedAtMs: Long,
    val clockQuality: ClockQuality,
    val hasSyncedOffset: Boolean,
    val originDeviceId: String,
    val originDeviceSeq: Long,
    val historyEpoch: Long = 1L,
    val isFrozen: Boolean = true
)

data class BurstApplicationRecord(
    val burstId: String,
    val anchorEffectiveMs: Long,
    val endEffectiveMs: Long,
    val appliedRating: SrsRating,
    val memberEventIds: List<String>
)

data class SrsScheduleState(
    val phase: SrsPhase = SrsPhase.NEW,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val easeFactor: Double = 2.50,
    val intervalDays: Double = 0.0,
    val preLapseIntervalDays: Double = 0.0,
    val relearnSuccessCount: Int = 0,
    val hardStepCount: Int = 0,
    val lastEffectiveReviewedAtMs: Long? = null,
    val nextDueAtMs: Long? = null,
    val lastAppliedBurstId: String? = null,
    val elapsedClampedCount: Int = 0,
    val appliedBurstHistory: List<BurstApplicationRecord> = emptyList(),
    val recomputedDigest: String = ""
)

/**
 * Experimental heuristic defaults — NOT scientifically proven constants.
 * All values are configurable for testing and future calibration.
 */
data class SrsConfig(
    val defaultEase: Double = 2.50,
    val easeFloor: Double = 1.30,
    val easeCeiling: Double = 3.00,
    val deltaEfAgain: Double = -0.20,
    val deltaEfHard: Double = -0.15,
    val deltaEfGood: Double = 0.00,
    val deltaEfEasy: Double = 0.15,
    val relearnStepMinutes: Long = 10L,
    val hardLearningBaseMinutes: Long = 15L,
    val hardLearningCapMinutes: Long = 240L,
    val relearnRequiredSuccesses: Int = 1,
    val firstHardDays: Double = 1.0,
    val firstGoodDays: Double = 1.0,
    val firstEasyDays: Double = 4.0,
    val secondGoodDays: Double = 4.0,
    val hardReviewMultiplier: Double = 1.20,
    val easyBonusMultiplier: Double = 1.30,
    val lapseIntervalMultiplier: Double = 0.50,
    val minPostLapseDays: Double = 1.0,
    val maxIntervalDays: Double = 365.0,
    val maxElapsedCapDays: Double = 365.0,
    val lateCreditCapRatio: Double = 2.0,
    val lateCreditFactorHard: Double = 0.25,
    val lateCreditFactorGood: Double = 0.50,
    val lateCreditFactorEasy: Double = 1.00,
    val burstWindowMs: Long = 15L * 60L * 1000L,
    val maxMonotonicDriftMs: Long = 5L * 60L * 1000L,
    val maxOfflineForwardJumpDays: Long = 180L,
    val algorithmId: String = "SM2_ENHANCED",
    val algorithmVersion: Int = 1
)

/**
 * Experimental configurable mastery defaults — NOT proven scientific thresholds.
 */
data class MasteryPolicyConfig(
    val policyVersion: Int = 1,
    val minCoreSkillScore: Double = 80.0,
    val minDistinctDaysForMastery: Int = 2,
    val minAssessedAttemptsPerSkill: Int = 2,
    val minIntervalDaysForMastery: Double = 4.0
)

data class SkillMasterySnapshot(
    val skillType: SkillType,
    val state: SkillState,
    val verificationLevel: VerificationLevel,
    val score: Double?,
    val evidenceCount: Int,
    val totalCorrect: Int,
    val totalAttempts: Int,
    val distinctDays: Int
)

data class WordMasteryEvaluation(
    val overallStatus: OverallWordStatus,
    val coreReadinessIndex: Double,
    val missingConditionalSkills: Set<SkillType>
)
